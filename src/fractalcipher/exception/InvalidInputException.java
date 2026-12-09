package fractalcipher.exception;

import fractalcipher.exception.ErrorHandler.ErrorCategory;

public class InvalidInputException extends FractalCipherException {

    public InvalidInputException(String message) {
        super(ErrorCategory.USER_INPUT, message);
    }

    public InvalidInputException(String message, Throwable cause) {
        super(ErrorCategory.USER_INPUT, message, cause);
    }
}
