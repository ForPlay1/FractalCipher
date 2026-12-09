package fractalcipher.network;

import javax.crypto.KeyAgreement;
import java.security.*;
import java.security.spec.ECGenParameterSpec;

public class EcdhKeyExchange {

    private final KeyPair keyPair;
    private final KeyAgreement keyAgreement;

    public EcdhKeyExchange() {
        try {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
            kpg.initialize(new ECGenParameterSpec("secp256r1"));
            this.keyPair = kpg.generateKeyPair();

            this.keyAgreement = KeyAgreement.getInstance("ECDH");
            this.keyAgreement.init(keyPair.getPrivate());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Не удалось инициализировать ECDH (secp256r1)", e);
        }
    }

    public PublicKey getPublicKey() {
        return keyPair.getPublic();
    }

    public byte[] generateSharedSecret(PublicKey otherPublicKey) {
        try {
            keyAgreement.doPhase(otherPublicKey, true);
            byte[] rawSecret = keyAgreement.generateSecret();
            return MessageDigest.getInstance("SHA-256").digest(rawSecret);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Ошибка вычисления общего секрета ECDH", e);
        }
    }
}

