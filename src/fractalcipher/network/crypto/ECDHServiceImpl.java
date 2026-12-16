package fractalcipher.network.crypto;

import fractalcipher.exception.EncryptionFailedException;

import java.math.BigInteger;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

/**
 * Чистая реализация ECDH на эллиптической кривой P-256, адаптированная
 * для использования с фрактальным шифром {@code FractalChaosCipher}.
 * <p>
 * Все операции (сложение, удвоение, скалярное умножение точек) выполнены
 * вручную над {@link BigInteger}. Это гарантирует одинаковый результат
 * на любой JVM, независимо от установленных JCA-провайдеров.
 * </p>
 * <p>
 * <b>Формат точки:</b> несжатая точка SEC1 — {@code 0x04 || X(32) || Y(32)},
 * всего 65 байт. Перед сериализацией и после десериализации выполняется
 * проверка, что точка лежит на кривой P-256 (защита от invalid curve attack).
 * </p>
 * <p>
 * <b>Пайплайн использования:</b>
 * </p>
 * <ol>
 *   <li>{@link #generateKeyPair()} → пара (d, Q).</li>
 *   <li>{@link #serializePublicKey(ECDHKeyPair)} → 65 байт для передачи по сети.</li>
 *   <li>{@link #computeMasterKey(ECDHKeyPair, byte[])} → 32-байтный мастер-ключ,
 *       который затем передаётся в
 *       {@link fractalcipher.utils.CipherUtils#buildPermParams(byte[], String)}
 *       и {@link fractalcipher.utils.CipherUtils#buildDiffParams(byte[], String)}
 *       для деривации seed-ов, S-боксов и параметров хаотических карт.</li>
 * </ol>
 */
public class ECDHServiceImpl implements ECDHService {

    private static final BigInteger THREE = BigInteger.valueOf(3);

    private final SecureRandom random = new SecureRandom();

    @Override
    public ECDHKeyPair generateKeyPair() {
        // Приватный ключ d ∈ [1, N-1]
        BigInteger d;
        do {
            d = new BigInteger(ECDHCryptoParams.N.bitLength(), random);
        } while (d.signum() == 0 || d.compareTo(ECDHCryptoParams.N) >= 0);

        // Q = d·G
        BigInteger[] Q = scalarMultiply(d,
                new BigInteger[]{ECDHCryptoParams.GX, ECDHCryptoParams.GY});

        ECDHKeyPair pair = new ECDHKeyPair();
        pair.setPrivateKey(d);
        pair.setPublicKeyX(Q[0]);
        pair.setPublicKeyY(Q[1]);
        return pair;
    }

    @Override
    public byte[] serializePublicKey(ECDHKeyPair keyPair) {
        return serializePoint(keyPair.getPublicKeyX(), keyPair.getPublicKeyY());
    }

    @Override
    public byte[] serializePoint(BigInteger x, BigInteger y) {
        // Проверка, что точка лежит на кривой (защита от некорректных ключей)
        if (!isOnCurve(x, y)) {
            throw new EncryptionFailedException("Точка не принадлежит кривой P-256");
        }
        byte[] result = new byte[ECDHCryptoParams.POINT_SIZE];
        result[0] = 0x04;
        byte[] xb = toFixedLength(x.toByteArray(), ECDHCryptoParams.COORDINATE_SIZE);
        byte[] yb = toFixedLength(y.toByteArray(), ECDHCryptoParams.COORDINATE_SIZE);
        System.arraycopy(xb, 0, result, 1, ECDHCryptoParams.COORDINATE_SIZE);
        System.arraycopy(yb, 0, result, 1 + ECDHCryptoParams.COORDINATE_SIZE,
                ECDHCryptoParams.COORDINATE_SIZE);
        return result;
    }

    @Override
    public BigInteger[] deserializePoint(byte[] encoded) {
        if (encoded == null || encoded.length != ECDHCryptoParams.POINT_SIZE || encoded[0] != 0x04) {
            throw new EncryptionFailedException(
                    "Некорректный формат публичного ключа (ожидалось 65 байт, 0x04 || X || Y)");
        }
        byte[] xb = new byte[ECDHCryptoParams.COORDINATE_SIZE];
        byte[] yb = new byte[ECDHCryptoParams.COORDINATE_SIZE];
        System.arraycopy(encoded, 1, xb, 0, ECDHCryptoParams.COORDINATE_SIZE);
        System.arraycopy(encoded, 1 + ECDHCryptoParams.COORDINATE_SIZE, yb, 0,
                ECDHCryptoParams.COORDINATE_SIZE);
        BigInteger x = new BigInteger(1, xb);
        BigInteger y = new BigInteger(1, yb);

        // === КРИТИЧЕСКАЯ ПРОВЕРКА БЕЗОПАСНОСТИ ===
        // Точка ОБЯЗАНА лежать на кривой, иначе ECDH можно сломать.
        if (!isOnCurve(x, y)) {
            throw new EncryptionFailedException(
                    "Публичный ключ не является точкой на кривой P-256 (возможна атака)");
        }
        return new BigInteger[]{x, y};
    }

    @Override
    public byte[] computeSharedSecret(ECDHKeyPair ownKeyPair, byte[] otherPublicKeyBytes) {
        BigInteger[] other = deserializePoint(otherPublicKeyBytes);

        // S = d · Q_other
        BigInteger[] S = scalarMultiply(ownKeyPair.getPrivateKey(), other);
        if (S == null) {
            throw new EncryptionFailedException(
                    "Точка на бесконечности — некорректный публичный ключ");
        }

        // В качестве общего секрета берём X-координату (стандарт ECDH)
        byte[] secret = toFixedLength(S[0].toByteArray(), ECDHCryptoParams.COORDINATE_SIZE);
        ownKeyPair.setSharedSecret(secret);
        return secret;
    }

    /**
     * Вычисляет 32-байтный мастер-ключ для фрактального шифра.
     * <p>
     * <b>Зачем нужен SHA-256.</b> X-координата ECDH-секрета — это не
     * равномерно распределённое случайное число: у неё есть структура
     * (старшие биты примерно равны нулю, младшие — неслучайны).
     * Если подать её напрямую в {@code KeyDerivation.deriveLong} (который
     * внутри делает SHA-256), всё будет корректно, но правильнее
     * «отбелить» секрет сразу, чтобы он был похож на нормальный
     * 256-битный ключ. Это нужно для совместимости с
     * {@link fractalcipher.utils.CipherUtils} и стандартными практиками.
     * </p>
     * <p>
     * <b>Пайплайн:</b> ECDH secret (X-координат, 32 байта) → SHA-256 →
     * 32 байта мастер-ключа → {@code CipherUtils.buildPermParams} /
     * {@code buildDiffParams} → seed-ы фрактала и S-боксы.
     * </p>
     *
     * @param ownKeyPair         своя пара ключей
     * @param otherPublicKeyBytes публичный ключ собеседника (65 байт)
     * @return 32-байтный мастер-ключ (SHA-256 от общего секрета)
     */
    public byte[] computeMasterKey(ECDHKeyPair ownKeyPair, byte[] otherPublicKeyBytes) {
        byte[] rawSecret = computeSharedSecret(ownKeyPair, otherPublicKeyBytes);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return digest.digest(rawSecret);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 гарантированно есть в любой JVM
            throw new EncryptionFailedException("SHA-256 недоступен", e);
        }
    }

    // ==========================================================
    //  АРИФМЕТИКА НА ЭЛЛИПТИЧЕСКОЙ КРИВОЙ
    // ==========================================================

    /**
     * Проверяет, что точка {@code (x, y)} лежит на кривой P-256.
     * <p>
     * Уравнение короткой формы Вейерштрасса: {@code y² = x³ + ax + b (mod p)}.
     * Эта проверка обязательна перед любой операцией над чужой точкой —
     * иначе злоумышленник может использовать invalid curve attack
     * (подсунуть точку на другой кривой с маленьким порядком и подобрать
     * секрет перебором).
     * </p>
     */
    private static boolean isOnCurve(BigInteger x, BigInteger y) {
        if (x == null || y == null) return false;
        if (x.signum() < 0 || x.compareTo(ECDHCryptoParams.P) >= 0) return false;
        if (y.signum() < 0 || y.compareTo(ECDHCryptoParams.P) >= 0) return false;

        BigInteger left = y.multiply(y).mod(ECDHCryptoParams.P);
        BigInteger right = x.multiply(x).multiply(x)
                .add(ECDHCryptoParams.A.multiply(x))
                .add(ECDHCryptoParams.B)
                .mod(ECDHCryptoParams.P);
        return left.equals(right);
    }

    /** Удвоение точки: 2·P. */
    private BigInteger[] pointDouble(BigInteger[] point) {
        if (point == null) return null;
        BigInteger x = point[0], y = point[1];
        if (y.signum() == 0) return null; // точка на бесконечности

        BigInteger lambda = x.multiply(x).multiply(THREE)
                .add(ECDHCryptoParams.A)
                .multiply(y.shiftLeft(1).modInverse(ECDHCryptoParams.P))
                .mod(ECDHCryptoParams.P);

        BigInteger x3 = lambda.multiply(lambda).subtract(x.shiftLeft(1)).mod(ECDHCryptoParams.P);
        BigInteger y3 = lambda.multiply(x.subtract(x3)).subtract(y).mod(ECDHCryptoParams.P);
        return new BigInteger[]{x3, y3};
    }

    /** Сложение точек: P + Q. */
    private BigInteger[] pointAdd(BigInteger[] p1, BigInteger[] p2) {
        if (p1 == null) return p2;
        if (p2 == null) return p1;
        if (p1[0].equals(p2[0])) {
            return p1[1].equals(p2[1]) ? pointDouble(p1) : null;
        }
        BigInteger lambda = p2[1].subtract(p1[1])
                .multiply(p2[0].subtract(p1[0]).modInverse(ECDHCryptoParams.P))
                .mod(ECDHCryptoParams.P);
        BigInteger x3 = lambda.multiply(lambda).subtract(p1[0]).subtract(p2[0]).mod(ECDHCryptoParams.P);
        BigInteger y3 = lambda.multiply(p1[0].subtract(x3)).subtract(p1[1]).mod(ECDHCryptoParams.P);
        return new BigInteger[]{x3, y3};
    }

    /** Скалярное умножение: k·P (double-and-add). */
    private BigInteger[] scalarMultiply(BigInteger k, BigInteger[] point) {
        BigInteger[] result = null;
        BigInteger[] addend = point;
        while (k.signum() > 0) {
            if (k.testBit(0)) {
                result = pointAdd(result, addend);
            }
            addend = pointDouble(addend);
            k = k.shiftRight(1);
        }
        return result;
    }

    /** Дополняет байтовый массив нулями слева до фиксированной длины. */
    private static byte[] toFixedLength(byte[] src, int length) {
        if (src.length == length) return src;
        byte[] result = new byte[length];
        if (src.length > length) {
            // BigInteger.toByteArray может добавить знаковый 0x00 — срезаем
            System.arraycopy(src, src.length - length, result, 0, length);
        } else {
            System.arraycopy(src, 0, result, length - src.length, src.length);
        }
        return result;
    }
}