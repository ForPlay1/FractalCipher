package fractalcipher.exception;

import fractalcipher.utils.AppLogger;

import java.io.IOException;
import java.util.function.Consumer;

public final class ErrorHandler {

    private static volatile boolean verbose = false;
    private static volatile Consumer<String> errorListener;

    private ErrorHandler() {}

    public static void setVerbose(boolean v) {
        verbose = v;
    }

    public static void setErrorListener(Consumer<String> listener) {
        errorListener = listener;
    }

    public static String handle(Throwable t) {
        if (t == null) {
            String msg = "Неизвестная ошибка.";
            notifyUi(msg);
            return msg;
        }
        ErrorCategory category = classify(t);
        log(t, category);
        String msg = safeMessage(t, category);
        notifyUi(msg);
        return msg;
    }

    public static void handle(String contextMessage, Throwable t) {
        if (t == null) {
            AppLogger.error(contextMessage, null);
            notifyUi(contextMessage);
            return;
        }
        ErrorCategory category = classify(t);
        AppLogger.error(contextMessage + " [" + category.name() + "]", t);
        String msg = contextMessage + "\n" + safeMessage(t, category);
        notifyUi(msg);
    }

    private static void notifyUi(String message) {
        Consumer<String> listener = errorListener;
        if (listener != null && message != null && !message.isBlank()) {
            listener.accept(message);
        }
    }

    public enum ErrorCategory {
        USER_INPUT("Ошибка ввода"),
        CONFIGURATION("Ошибка конфигурации"),
        ENCRYPTION("Ошибка шифрования"),
        IO("Ошибка ввода-вывода"),
        INTERNAL("Внутренняя ошибка");

        private final String displayName;

        ErrorCategory(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    private static ErrorCategory classify(Throwable t) {
        if (t instanceof FractalCipherException fce) return fce.getCategory();
        if (t instanceof IOException) return ErrorCategory.IO;
        if (t instanceof IllegalArgumentException) return ErrorCategory.USER_INPUT;
        if (t instanceof UnsupportedOperationException) return ErrorCategory.CONFIGURATION;
        if (t instanceof SecurityException) return ErrorCategory.ENCRYPTION;
        return ErrorCategory.INTERNAL;
    }

    private static void log(Throwable t, ErrorCategory category) {
        String message = "[" + category.name() + "] " + t.getClass().getSimpleName() + ": " + t.getMessage();

        if (category == ErrorCategory.INTERNAL || category == ErrorCategory.ENCRYPTION || verbose) {
            AppLogger.error(message, t);
        } else {
            AppLogger.warning(message);
        }
    }

    private static String safeMessage(Throwable t, ErrorCategory category) {
        return switch (category) {
            case USER_INPUT -> "Некорректный ввод: " + t.getMessage();
            case CONFIGURATION -> "Ошибка конфигурации: " + t.getMessage();
            case ENCRYPTION -> "Шифрование не удалось. Проверьте ключ и входные данные.";
            case IO -> "Ошибка ввода-вывода: " + t.getMessage();
            case INTERNAL -> "Внутренняя ошибка. Обратитесь к администратору.";
        };
    }
}
