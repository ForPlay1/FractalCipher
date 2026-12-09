package fractalcipher.model;

import java.io.Serializable;
import java.util.Arrays;

public class EncryptionKey implements Serializable {

    private static final long serialVersionUID = 2L;

    public final byte[] masterKey;
    public final String permutationSourceName;
    public final String diffusionSourceName;

    public EncryptionKey(byte[] masterKey, String permutationSourceName, String diffusionSourceName) {
        this.masterKey = masterKey;
        this.permutationSourceName = permutationSourceName;
        this.diffusionSourceName = diffusionSourceName;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EncryptionKey that = (EncryptionKey) o;
        return Arrays.equals(masterKey, that.masterKey) &&
                permutationSourceName.equals(that.permutationSourceName) &&
                diffusionSourceName.equals(that.diffusionSourceName);
    }

    @Override
    public int hashCode() {
        int result = Arrays.hashCode(masterKey);
        result = 31 * result + permutationSourceName.hashCode();
        result = 31 * result + diffusionSourceName.hashCode();
        return result;
    }
}
