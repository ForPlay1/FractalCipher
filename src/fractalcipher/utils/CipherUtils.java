package fractalcipher.utils;

import fractalcipher.domain.Image;
import fractalcipher.model.KeyDerivation;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.*;

public final class CipherUtils {

    public static final String ENCRYPTED_SUFFIX = "_encrypted";
    public static final List<String> IMAGE_EXTENSIONS = Image.getImageExtensions();

    private CipherUtils() {}

    public static Map<String, Double> buildPermParams(byte[] masterKey, String permName) {
        Map<String, Double> map = new HashMap<>();          // ← именно HashMap
        map.put("seed", (double) KeyDerivation.deriveLong(masterKey, "perm:" + permName));
        return map;
    }

    public static Map<String, Double> buildDiffParams(byte[] masterKey, String diffName) {
        Map<String, Double> map = new HashMap<>();          // ← именно HashMap
        map.put("seed",      (double) KeyDerivation.deriveLong(masterKey, "diff:" + diffName));
        map.put("x0",        KeyDerivation.deriveDouble(masterKey, "x0:" + diffName));
        map.put("sboxSeed",  (double) KeyDerivation.deriveLong(masterKey, "sbox:" + diffName));
        map.put("sboxCbc1",  (double) KeyDerivation.deriveLong(masterKey, "cbc1:" + diffName));
        map.put("sboxCbc2",  (double) KeyDerivation.deriveLong(masterKey, "cbc2:" + diffName));
        return map;
    }

    public static boolean isImageToEncrypt(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot == -1) return false;
        String ext = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
        return IMAGE_EXTENSIONS.contains(ext) && !baseName(fileName).endsWith(ENCRYPTED_SUFFIX);
    }

    public static String baseName(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot == -1 ? fileName : fileName.substring(0, dot);
    }

    public static String safeStem(String fileName) {
        return fileName.replace('.', '_');
    }

    public static String getLocalIpAddress() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface iface = interfaces.nextElement();
                if (iface.isLoopback() || !iface.isUp() || iface.isVirtual()) continue;

                Enumeration<InetAddress> addresses = iface.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    if (addr instanceof Inet4Address && addr.isSiteLocalAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Exception e) {
            AppLogger.warning("Не удалось определить локальный IP: " + e.getMessage());
        }
        return "127.0.0.1";
    }
}
