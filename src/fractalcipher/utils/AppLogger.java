package fractalcipher.utils;

import fractalcipher.config.AppSettings;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.logging.*;

public class AppLogger {

    private static final Logger LOGGER = Logger.getLogger("FractalCipher");
    private static volatile boolean initialized = false;

    public static boolean isInitialized() {
        return initialized;
    }

    static {
        Path initialDir = null;
        try {
            initialDir = AppSettings.getLogsDir();
        } catch (Throwable t) {
            System.err.println("[AppLogger] AppSettings.getLogsDir() failed: " + t);
        }
        configureHandlers(initialDir != null ? initialDir : fallbackLogsDir());

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            for (Handler h : LOGGER.getHandlers()) {
                try {
                    h.flush();
                    h.close();
                } catch (Exception ignored) {}
            }
        }));
    }

    private static Path fallbackLogsDir() {
        String localAppData = System.getenv("LOCALAPPDATA");
        if (localAppData != null && !localAppData.isBlank()) {
            return Path.of(localAppData, "FractalCipher", "logs");
        }
        String userHome = System.getProperty("user.home");
        if (userHome != null && !userHome.isBlank()) {
            return Path.of(userHome, ".fractalcipher", "logs");
        }
        return Path.of(System.getProperty("java.io.tmpdir"), "FractalCipher", "logs");
    }

    public static synchronized void reconfigure(Path logDir) {
        for (Handler h : LOGGER.getHandlers()) {
            LOGGER.removeHandler(h);
            try {
                h.flush();
                h.close();
            } catch (Exception ignored) {}
        }
        initialized = false;
        configureHandlers(logDir != null ? logDir : fallbackLogsDir());
    }

    private static void configureHandlers(Path logDir) {
        try {
            Files.createDirectories(logDir);
            createHandlers(logDir);
        } catch (Throwable first) {
            System.err.println("[AppLogger] Не удалось открыть " + logDir + ": " + first);
            Path fallback = fallbackLogsDir();
            try {
                Files.createDirectories(fallback);
                createHandlers(fallback);
            } catch (Throwable second) {
                System.err.println("[AppLogger] Fallback " + fallback + " тоже недоступен: " + second);
            }
        }
    }

    private static void createHandlers(Path logDir) throws IOException {
        FileHandler fileHandler = new FileHandler(
                logDir.resolve("app-%g.log").toString(),
                5 * 1024 * 1024,
                5,
                true
        );
        fileHandler.setFormatter(new LogFormatter());
        fileHandler.setLevel(Level.INFO);

        FileHandler criticalHandler = new FileHandler(
                logDir.resolve("critical.log").toString(),
                true
        );
        criticalHandler.setFormatter(new LogFormatter());
        criticalHandler.setLevel(Level.SEVERE);

        LOGGER.addHandler(fileHandler);
        LOGGER.addHandler(criticalHandler);
        LOGGER.setLevel(Level.ALL);
        LOGGER.setUseParentHandlers(false);

        if (System.console() != null) {
            ConsoleHandler consoleHandler = new ConsoleHandler();
            consoleHandler.setFormatter(new LogFormatter());
            consoleHandler.setLevel(Level.INFO);
            LOGGER.addHandler(consoleHandler);
        }

        initialized = true;
        LOGGER.info("Logger initialized, dir=" + logDir.toAbsolutePath());
    }

    public static void info(String message) {
        if (initialized) {
            LOGGER.log(Level.INFO, message);
        } else {
            System.out.println("[INFO] " + message);
        }
    }

    public static void warning(String message) {
        if (initialized) {
            LOGGER.log(Level.WARNING, message);
        } else {
            System.out.println("[WARNING] " + message);
        }
    }

    public static void error(String message, Throwable t) {
        if (initialized) {
            LOGGER.log(Level.SEVERE, message, t);
        } else {
            System.err.println("[ERROR] " + message);
            if (t != null) t.printStackTrace(System.err);
        }
    }

    private static class LogFormatter extends Formatter {

        private static final DateTimeFormatter TIME_FMT =
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

        @Override
        public String format(LogRecord record) {
            String time = TIME_FMT.format(Instant.ofEpochMilli(record.getMillis()));
            String className = "Unknown";
            if (record.getSourceClassName() != null) {
                int lastDot = record.getSourceClassName().lastIndexOf('.');
                className = record.getSourceClassName().substring(lastDot + 1);
            }

            StringBuilder sb = new StringBuilder();
            sb.append(String.format("[%s] [%-7s] [%s] %s%n",
                    time, record.getLevel().getName(), className, record.getMessage()));

            if (record.getThrown() != null) {
                StringWriter sw = new StringWriter();
                record.getThrown().printStackTrace(new PrintWriter(sw));
                sb.append(sw);
            }
            return sb.toString();
        }
    }
}