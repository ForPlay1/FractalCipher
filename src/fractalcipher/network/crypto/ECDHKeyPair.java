package fractalcipher.network.crypto;

import java.math.BigInteger;

/**
 * Модель пары ключей ECDH.
 * <p>
 * Содержит:
 * </p>
 * <ul>
 *   <li>{@link #privateKey} — секретный скаляр {@code d} в диапазоне {@code [1, N-1]};</li>
 *   <li>{@link #publicKeyX} / {@link #publicKeyY} — координаты точки {@code Q = d·G};</li>
 *   <li>{@link #sharedSecret} — вычисленный общий секрет {@code S = d·Q_other} (заполняется позже).</li>
 * </ul>
 */
public class ECDHKeyPair {

    private BigInteger privateKey;
    private BigInteger publicKeyX;
    private BigInteger publicKeyY;
    private byte[] sharedSecret;

    public ECDHKeyPair() {}

    public BigInteger getPrivateKey() { return privateKey; }
    public void setPrivateKey(BigInteger privateKey) { this.privateKey = privateKey; }

    public BigInteger getPublicKeyX() { return publicKeyX; }
    public void setPublicKeyX(BigInteger publicKeyX) { this.publicKeyX = publicKeyX; }

    public BigInteger getPublicKeyY() { return publicKeyY; }
    public void setPublicKeyY(BigInteger publicKeyY) { this.publicKeyY = publicKeyY; }

    public byte[] getSharedSecret() { return sharedSecret; }
    public void setSharedSecret(byte[] sharedSecret) { this.sharedSecret = sharedSecret; }
}