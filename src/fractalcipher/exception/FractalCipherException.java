package fractalcipher.exception;

import fractalcipher.exception.ErrorHandler.ErrorCategory;

public class FractalCipherException extends RuntimeException {

    private final ErrorCategory category;

    public FractalCipherException(ErrorCategory category, String message) {
        super(message);
        this.category = category;
    }

    public FractalCipherException(ErrorCategory category, String message, Throwable cause) {
        super(message, cause);
        this.category = category;
    }

    public ErrorCategory getCategory() {
        return category;
    }
}
