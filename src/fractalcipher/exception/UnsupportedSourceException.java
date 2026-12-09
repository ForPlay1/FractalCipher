package fractalcipher.exception;

import fractalcipher.exception.ErrorHandler.ErrorCategory;

public class UnsupportedSourceException extends FractalCipherException {

    public UnsupportedSourceException(String message) {
        super(ErrorCategory.CONFIGURATION, message);
    }
}
