package fractalcipher.network.crypto;

/**
 * Контракт для ECDH-сервиса.
 */
public interface ECDHService {

    /** Генерирует новую пару ключей (P-256). */
    ECDHKeyPair generateKeyPair();

    /** Сериализует публичный ключ в байты (0x04 || X || Y). */
    byte[] serializePublicKey(ECDHKeyPair keyPair);

    /** Сериализует публичный ключ из координат (0x04 || X || Y). */
    byte[] serializePoint(java.math.BigInteger x, java.math.BigInteger y);

    /** Десериализует точку из байтов в {@code [X, Y]}. */
    java.math.BigInteger[] deserializePoint(byte[] encoded);

    /** Вычисляет общий секрет и сохраняет в {@code keyPair.sharedSecret}. */
    byte[] computeSharedSecret(ECDHKeyPair ownKeyPair, byte[] otherPublicKeyBytes);
}