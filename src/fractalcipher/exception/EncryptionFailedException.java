package fractalcipher.exception;

import fractalcipher.exception.ErrorHandler.ErrorCategory;

public class EncryptionFailedException extends FractalCipherException {

    public EncryptionFailedException(String message) {
        super(ErrorCategory.ENCRYPTION, message);
    }

    public EncryptionFailedException(String message, Throwable cause) {
        super(ErrorCategory.ENCRYPTION, message, cause);
    }
}
