package fractalcipher.config;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.prefs.Preferences;

public final class AppSettings {

    private static final Preferences PREFS = initPrefs();

    private static final String KEY_CSV_DIR  = "default_csv_dir";
    private static final String KEY_KEYS_DIR = "default_keys_dir";
    private static final String KEY_LOGS_DIR = "default_logs_dir";

    private static volatile boolean csvResolved = false;
    private static volatile boolean keysResolved = false;
    private static volatile boolean logsResolved = false;

    private static volatile Path cachedCsvDir;
    private static volatile Path cachedKeysDir;
    private static volatile Path cachedLogsDir;

    private AppSettings() {}

    public static Path getDefaultDataRoot() {
        String localAppData = System.getenv("LOCALAPPDATA");
        if (localAppData != null && !localAppData.isBlank()) {
            return Path.of(localAppData, "FractalCipher");
        }
        String appData = System.getenv("APPDATA");
        if (appData != null && !appData.isBlank()) {
            return Path.of(appData, "FractalCipher");
        }
        String userHome = System.getProperty("user.home");
        if (userHome != null && !userHome.isBlank()) {
            return Path.of(userHome, ".fractalcipher");
        }
        return Path.of(System.getProperty("java.io.tmpdir"), "FractalCipher");
    }

    public static Path getCsvDir() {
        if (!csvResolved) {
            cachedCsvDir = resolveWritableDir(
                    KEY_CSV_DIR,
                    getDefaultDataRoot().resolve("benchmarks"),
                    false
            );
            csvResolved = true;
        }
        return cachedCsvDir;
    }

    public static void setCsvDir(Path path) {
        setPath(KEY_CSV_DIR, path);
        csvResolved = false;
        cachedCsvDir = null;
    }

    public static Path getKeysDir() {
        if (!keysResolved) {
            cachedKeysDir = resolveWritableDir(
                    KEY_KEYS_DIR,
                    getDefaultDataRoot().resolve("keys"),
                    true
            );
            keysResolved = true;
        }
        return cachedKeysDir;
    }

    public static void setKeysDir(Path path) {
        setPath(KEY_KEYS_DIR, path);
        keysResolved = false;
        cachedKeysDir = null;
    }

    public static Path getLogsDir() {
        if (!logsResolved) {
            cachedLogsDir = resolveWritableDir(
                    KEY_LOGS_DIR,
                    getDefaultDataRoot().resolve("logs"),
                    false
            );
            logsResolved = true;
        }
        return cachedLogsDir;
    }

    public static void setLogsDir(Path path) {
        setPath(KEY_LOGS_DIR, path);
        logsResolved = false;
        cachedLogsDir = null;
    }

    public static File ensureDir(Path path) {
        if (path == null) return null;
        try {
            Files.createDirectories(path);
        } catch (IOException | SecurityException e) {
            System.err.println("[AppSettings] Не удалось создать папку " + path + ": " + e);
        }
        return path.toFile();
    }

    private static Path resolveWritableDir(String key, Path fallback, boolean nullWhenUnset) {
        String val = readPref(key);
        if (val == null || val.isBlank()) {
            return nullWhenUnset ? null : ensureWritable(fallback);
        }

        Path stored;
        try {
            stored = Path.of(val);
        } catch (InvalidPathException e) {
            System.err.println("[AppSettings] Некорректный путь в настройке " + key + ": " + val);
            return nullWhenUnset ? null : ensureWritable(fallback);
        }

        if (isWritableDirectory(stored)) {
            return stored;
        }

        System.err.println("[AppSettings] Путь недоступен для записи: " + stored
                + ". Использую " + fallback);
        return ensureWritable(fallback);
    }

    private static boolean isWritableDirectory(Path dir) {
        try {
            if (Files.exists(dir)) {
                return Files.isDirectory(dir) && Files.isWritable(dir);
            }
            Files.createDirectories(dir);
            return Files.isDirectory(dir) && Files.isWritable(dir);
        } catch (IOException | SecurityException e) {
            return false;
        }
    }

    private static Path ensureWritable(Path dir) {
        try {
            Files.createDirectories(dir);
            if (isWritableDirectory(dir)) {
                return dir;
            }
        } catch (IOException | SecurityException e) {
            System.err.println("[AppSettings] Не удалось создать " + dir + ": " + e);
        }
        Path tmp = Path.of(System.getProperty("java.io.tmpdir"), "FractalCipher");
        try {
            Files.createDirectories(tmp);
        } catch (Exception ignored) {
        }
        return tmp;
    }

    private static String readPref(String key) {
        if (PREFS == null) return "";
        try {
            return PREFS.get(key, "");
        } catch (Exception e) {
            System.err.println("[AppSettings] Не удалось прочитать настройку " + key + ": " + e);
            return "";
        }
    }

    private static void setPath(String key, Path path) {
        if (PREFS == null) return;
        try {
            if (path == null) {
                PREFS.remove(key);
            } else {
                PREFS.put(key, path.toAbsolutePath().toString());
            }
        } catch (Exception e) {
            System.err.println("[AppSettings] Не удалось сохранить настройку " + key + ": " + e);
        }
    }

    private static Preferences initPrefs() {
        try {
            return Preferences.userNodeForPackage(AppSettings.class);
        } catch (Throwable t) {
            System.err.println("[AppSettings] Preferences недоступны: " + t);
            return null;
        }
    }
}