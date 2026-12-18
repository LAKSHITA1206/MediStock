package utils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;

/**
 * Centralized input validation utilities for forms, models, and business rules.
 */
public final class ValidationUtils {
    private static final DateTimeFormatter STRICT_DATE_FORMATTER =
            DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE_PATTERN =
            Pattern.compile("^[+]?[0-9\\s\\-()]{7,20}$");

    private ValidationUtils() {
    }

    /**
     * Validates that a required text field is non-null and non-blank.
     */
    public static String requireNonEmpty(String value, String fieldName) throws MediStockException {
        if (value == null || value.trim().isEmpty()) {
            throw new MediStockException(fieldName + " is required and cannot be empty.");
        }
        return value.trim();
    }

    /**
     * Parses and validates a non-negative double price.
     */
    public static double parseValidPrice(String text, String fieldName) throws MediStockException {
        String clean = requireNonEmpty(text, fieldName);
        try {
            double price = Double.parseDouble(clean);
            if (Double.isNaN(price) || Double.isInfinite(price) || price <= 0) {
                throw new MediStockException(fieldName + " must be greater than 0.");
            }
            return Math.round(price * 100.0) / 100.0;
        } catch (NumberFormatException e) {
            throw new MediStockException(fieldName + " must be a valid decimal number (e.g., 12.50).");
        }
    }

    /**
     * Parses and validates an integer quantity with an optional minimum bound.
     */
    public static int parseValidQuantity(String text, String fieldName, int minAllowed) throws MediStockException {
        String clean = requireNonEmpty(text, fieldName);
        try {
            int qty = Integer.parseInt(clean);
            if (qty < minAllowed) {
                throw new MediStockException(fieldName + " must be at least " + minAllowed + ".");
            }
            return qty;
        } catch (NumberFormatException e) {
            throw new MediStockException(fieldName + " must be a valid whole number.");
        }
    }

    /**
     * Parses an ISO date string (YYYY-MM-DD) strictly.
     */
    public static LocalDate parseStrictDate(String text, String fieldName) throws MediStockException {
        String clean = requireNonEmpty(text, fieldName);
        try {
            return LocalDate.parse(clean, STRICT_DATE_FORMATTER);
        } catch (DateTimeParseException e) {
            throw new MediStockException(fieldName + " must be a valid date in YYYY-MM-DD format (e.g., 2027-06-30).");
        }
    }

    /**
     * Validates an email address.
     */
    public static String validateEmail(String email) throws MediStockException {
        String clean = requireNonEmpty(email, "Email");
        if (!EMAIL_PATTERN.matcher(clean).matches()) {
            throw new MediStockException("Please enter a valid email address (e.g., orders@supplier.com).");
        }
        return clean;
    }

    /**
     * Validates a contact phone number.
     */
    public static String validatePhone(String phone) throws MediStockException {
        String clean = requireNonEmpty(phone, "Contact Number");
        if (!PHONE_PATTERN.matcher(clean).matches()) {
            throw new MediStockException("Contact number must be 7-20 characters containing digits, spaces, +, -, or parentheses.");
        }
        return clean;
    }
}
