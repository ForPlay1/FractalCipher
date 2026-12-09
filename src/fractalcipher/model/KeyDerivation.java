package fractalcipher.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Random;

public class KeyDerivation {

    public static long deriveLong(byte[] masterKey, String domain) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(masterKey);
            md.update(domain.getBytes(StandardCharsets.UTF_8));
            byte[] hash = md.digest();

            long result = 0;
            for (int i = 0; i < 8; i++) {
                result = (result << 8) | (hash[i] & 0xFF);
            }
            return result;
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }

    public static double deriveDouble(byte[] masterKey, String domain) {
        long v = deriveLong(masterKey, domain);
        double d = (Math.abs(v) % 1_000_000_000L) / 1_000_000_000.0;
        if (d <= 0.0) d = 0.1;
        if (d >= 1.0) d = 0.9;
        return d;
    }

    public static int[] deriveSBox(byte[] masterKey, String domain) {
        long seed = deriveLong(masterKey, domain);
        int[] sbox = new int[256];
        for (int i = 0; i < 256; i++) sbox[i] = i;

        Random rnd = new Random(seed);
        for (int i = 255; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int tmp = sbox[i];
            sbox[i] = sbox[j];
            sbox[j] = tmp;
        }
        return sbox;
    }
}
