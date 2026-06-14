package common;

import java.util.regex.Pattern;

/**
 * Shared validation for email and phone fields (client + server).
 */
public final class InputValidation {

    private static final Pattern EMAIL =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^\\d{10}$");

    private InputValidation() {}

    /** @return null if valid, otherwise a human-readable error message */
    public static String validateEmail(String email) {
        if (email == null || email.isBlank()) {
            return "Email is required";
        }
        String trimmed = email.trim();
        if (!EMAIL.matcher(trimmed).matches()) {
            return "Enter a valid email address (e.g. name@example.com)";
        }
        return null;
    }

    /** @return null if valid, otherwise a human-readable error message */
    public static String validatePhone(String phone, boolean required) {
        if (phone == null || phone.isBlank()) {
            return required ? "Phone number is required (exactly 10 digits)" : null;
        }
        String trimmed = phone.trim();
        if (!PHONE.matcher(trimmed).matches()) {
            return "Phone number must be exactly 10 digits (numbers only, no spaces or dashes)";
        }
        return null;
    }
}
