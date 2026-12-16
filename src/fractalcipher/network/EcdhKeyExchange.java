package fractalcipher.network;

import fractalcipher.exception.EncryptionFailedException;
import fractalcipher.network.crypto.ECDHKeyPair;
import fractalcipher.network.crypto.ECDHServiceImpl;

import java.security.MessageDigest;

/**
 * Адаптер для сетевого слоя. Скрывает BigInteger-реализацию ECDH
 * за простым API с {@code byte[]}.
 * <p>
 * Используется классическая схема ECDH без аутентификации сторон —
 * такая же, как в {@code mandelbrot-encryption-core}. Защита от MITM
 * в текущей версии не реализована (требуется ECDSA или PKI, которые
 * вынесены за рамки учебного проекта).
 * </p>
 * <p>
 * Публичный ключ передаётся как {@code byte[65]} в формате SEC1
 * (0x04 || X || Y). Общий секрет хешируется SHA-256, чтобы получить
 * ровно 32 байта мастер-ключа.
 * </p>
 */
public class EcdhKeyExchange {

    private final ECDHServiceImpl service = new ECDHServiceImpl();
    private final ECDHKeyPair keyPair;
    private final byte[] publicKeyBytes;

    public EcdhKeyExchange() {
        try {
            this.keyPair = service.generateKeyPair();
            this.publicKeyBytes = service.serializePublicKey(keyPair);
        }
        catch (EncryptionFailedException e) {
            throw e;
        } catch (Exception e) {
            throw new EncryptionFailedException("Ошибка инициализации ECDH: " + e.getMessage(), e);
        }
    }

    /**
     * @return сериализованный публичный ключ (65 байт, 0x04 || X || Y)
     */
    public byte[] getPublicKey() {
        return publicKeyBytes;
    }

    /**
     * Вычисляет общий секрет и возвращает 32-байтный мастер-ключ (SHA-256).
     *
     * @param otherPublicKeyBytes публичный ключ собеседника (65 байт)
     * @return SHA-256 от X-координаты общего секрета
     */
    public byte[] generateSharedSecret(byte[] otherPublicKeyBytes) {
        try {
            byte[] rawSecret = service.computeSharedSecret(keyPair, otherPublicKeyBytes);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return digest.digest(rawSecret);
        } catch (EncryptionFailedException e) {
            throw e;                      // пробрасываем как есть
        } catch (Exception e) {
            throw new EncryptionFailedException(
                    "Ошибка вычисления общего секрета: " + e.getMessage(), e);
        }
    }
}