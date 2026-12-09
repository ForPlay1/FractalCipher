package fractalcipher.config;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.prefs.Preferences;

public final class AppSettings {

    private static final Preferences PREFS = Preferences.userNodeForPackage(AppSettings.class);

    private static final String KEY_CSV_DIR  = "default_csv_dir";
    private static final String KEY_KEYS_DIR = "default_keys_dir";
    private static final String KEY_LOGS_DIR = "default_logs_dir";

    private AppSettings() {}

    public static Path getCsvDir() {
        return getPath(KEY_CSV_DIR, Path.of("benchmarks"));
    }

    public static void setCsvDir(Path path) {
        setPath(KEY_CSV_DIR, path);
    }

    public static Path getKeysDir() {
        return getPath(KEY_KEYS_DIR, null);
    }

    public static void setKeysDir(Path path) {
        setPath(KEY_KEYS_DIR, path);
    }

    public static Path getLogsDir() {
        return getPath(KEY_LOGS_DIR, Path.of("logs"));
    }

    public static void setLogsDir(Path path) {
        setPath(KEY_LOGS_DIR, path);
    }

    public static File ensureDir(Path path) {
        try {
            Files.createDirectories(path);
        } catch (IOException ignored) {
        }
        return path.toFile();
    }

    private static Path getPath(String key, Path defaultValue) {
        String val = PREFS.get(key, "");
        return val.isBlank() ? defaultValue : Path.of(val);
    }

    private static void setPath(String key, Path path) {
        if (path == null) {
            PREFS.remove(key);
        } else {
            PREFS.put(key, path.toAbsolutePath().toString());
        }
    }
}
