package utils;

/**
 * Application-level exception used to translate validation, business rule,
 * and database errors into clear, user-friendly messages for the GUI.
 */
public class MediStockException extends Exception {
    public MediStockException(String message) {
        super(message);
    }

    public MediStockException(String message, Throwable cause) {
        super(message, cause);
    }
}
