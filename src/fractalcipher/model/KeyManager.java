package fractalcipher.model;

import java.io.*;

public class KeyManager {

    public static File getKeyFile(File imageFile) {
        String name = imageFile.getName();
        int dot = name.lastIndexOf('.');
        String baseName = (dot == -1) ? name : name.substring(0, dot);
        return new File(imageFile.getParentFile(), baseName + ".key");
    }

    public static void saveKey(EncryptionKey key, File keyFile) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(keyFile))) {
            oos.writeObject(key);
        }
    }

    public static EncryptionKey loadKey(File keyFile) throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(keyFile))) {
            return (EncryptionKey) ois.readObject();
        }
    }
}
