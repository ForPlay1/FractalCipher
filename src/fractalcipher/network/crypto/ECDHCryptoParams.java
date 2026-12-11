package fractalcipher.network.crypto;

import java.math.BigInteger;

/**
 * Константы эллиптической кривой NIST P-256 (secp256r1).
 * <p>
 * Взяты из стандарта <b>SEC 2: Recommended Elliptic Curve Domain Parameters, v2.0</b>
 * (сертификат, рекомендованный NIST). Используются в {@link ECDHServiceImpl}
 * для всех операций над полем Галуа {@code GF(P)} и над группой точек.
 * </p>
 * <p>
 * <b>Почему именно P-256.</b> Эта кривая:
 * </p>
 * <ul>
 *   <li>обеспечивает 128-битную криптостойкость (эквивалент симметричного AES-128);</li>
 *   <li>рекомендована в статье коллег как наиболее эффективная;</li>
 *   <li>используется по умолчанию в TLS 1.3, Signal, SSH (ecdsa-sha2-nistp256);</li>
 *   <li>даёт компактные 32-байтные координаты (по 256 бит), что удобно для сериализации.</li>
 * </ul>
 * <p>
 * <b>Уравнение кривой</b> (короткая форма Вейерштрасса):
 * </p>
 * <pre>
 *   y² ≡ x³ + A·x + B (mod P)
 * </pre>
 * <p>
 * Все константы записаны в шестнадцатеричном виде в точности так, как
 * в стандарте SEC 2, чтобы их можно было сверить с официальным документом.
 * </p>
 */
public final class ECDHCryptoParams {

    /**
     * Простое число, задающее поле Галуа {@code GF(P)}.
     * <p>
     * Модуль для всех операций сложения/умножения в координатах точек.
     * Это число вида {@code 2^256 − 2^224 + 2^192 + 2^96 − 1}
     * (псевдо-число Мерсенна, что даёт быструю арифметику).
     * </p>
     */
    public static final BigInteger P = new BigInteger(
            "FFFFFFFF00000001000000000000000000000000FFFFFFFFFFFFFFFFFFFFFFFF", 16);

    /**
     * Коэффициент {@code A} кривой.
     * <p>
     * Для P-256 он равен {@code P − 3}, то есть {@code -3 mod P}. Это
     * оптимизация: {@code x·A} можно считать как {@code -3x}, что даёт
     * ускорение при удвоении точки.
     * </p>
     */
    public static final BigInteger A = new BigInteger(
            "FFFFFFFF00000001000000000000000000000000FFFFFFFFFFFFFFFFFFFFFFFC", 16);

    /**
     * Коэффициент {@code B} кривой.
     * <p>
     * Определяет «форму» кривой. Вместе с {@code A} фигурирует в уравнении
     * {@code y² = x³ + Ax + B}. Изменить его нельзя — иначе получится
     * другая кривая, несовместимая со стандартом.
     * </p>
     */
    public static final BigInteger B = new BigInteger(
            "5AC635D8AA3A93E7B3EBBD55769886BC651D06B0CC53B0F63BCE3C3E27D2604B", 16);

    /**
     * X-координата базовой (генераторной) точки {@code G}.
     * <p>
     * Все публичные ключи в ECDH — это точки вида {@code Q = d·G}, где
     * {@code d} — приватный скаляр. {@code G} должна быть точкой на кривой,
     * у которой порядок равен {@link #N}.
     * </p>
     */
    public static final BigInteger GX = new BigInteger(
            "6B17D1F2E12C4247F8BCE6E563A440F277037D812DEB33A0F4A13945D898C296", 16);

    /**
     * Y-координата базовой точки {@code G}.
     */
    public static final BigInteger GY = new BigInteger(
            "4FE342E2FE1A7F9B8EE7EB4A7C0F9E162BCE33576B315ECECBB6406837BF51F5", 16);

    /**
     * Порядок подгруппы, порождённой точкой {@code G}.
     * <p>
     * Это простое число. Приватный ключ {@code d} должен лежать в диапазоне
     * {@code [1, N−1]}, иначе ECDH вырождается (например, при {@code d = N}
     * получится точка на бесконечности).
     * </p>
     */
    public static final BigInteger N = new BigInteger(
            "FFFFFFFF00000000FFFFFFFFFFFFFFFFBCE6FAADA7179E84F3B9CAC2FC632551", 16);

    /**
     * Кофактор кривой.
     * <p>
     * Для P-256 равен {@code 1}. Это означает, что вся группа точек имеет
     * порядок {@link #N} (порядок подгруппы совпадает с порядком всей группы),
     * и атаки по малой подгруппе (small subgroup attacks) невозможны.
     * </p>
     */
    public static final int H = 1;

    /**
     * Размер одной координаты в байтах (32 байта = 256 бит).
     * <p>
     * Используется для сериализации точек в формат SEC1.
     * </p>
     */
    public static final int COORDINATE_SIZE = 32;

    /**
     * Размер сериализованной несжатой точки в байтах.
     * <p>
     * Формат SEC1 для несжатой точки: {@code 0x04 || X(32) || Y(32)},
     * итого {@code 1 + 32 + 32 = 65} байт. Именно этот формат передаётся
     * по сети в {@link fractalcipher.network.NetworkTransferManager}.
     * </p>
     */
    public static final int POINT_SIZE = 1 + 2 * COORDINATE_SIZE;

    /** Утилитарный класс — инстанцирование не нужно. */
    private ECDHCryptoParams() {}
}