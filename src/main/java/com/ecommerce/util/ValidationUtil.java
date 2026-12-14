package com.ecommerce.util;

import com.ecommerce.exception.ValidationException;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/**
 * Input validation helpers with method overloading for clean service-layer checks.
 */
public final class ValidationUtil {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$");
    private static final Pattern PHONE_PATTERN =
            Pattern.compile("^[0-9+\-()\s]{7,20}$");

    private ValidationUtil() {
    }

    public static void requireNonBlank(String value, String fieldName) throws ValidationException {
        if (value == null || value.trim().isEmpty()) {
            throw new ValidationException(fieldName + " is required.");
        }
    }

    /**
     * Overloaded validation checking both non-blank and maximum length.
     */
    public static void requireNonBlank(String value, String fieldName, int maxLength) throws ValidationException {
        requireNonBlank(value, fieldName);
        if (value.trim().length() > maxLength) {
            throw new ValidationException(fieldName + " must not exceed " + maxLength + " characters.");
        }
    }

    public static void validateEmail(String email) throws ValidationException {
        requireNonBlank(email, "Email", 150);
        if (!EMAIL_PATTERN.matcher(email.trim()).matches()) {
            throw new ValidationException("Please enter a valid email address.");
        }
    }

    public static void validatePassword(String password) throws ValidationException {
        if (password == null || password.length() < 8) {
            throw new ValidationException("Password must be at least 8 characters long.");
        }
        boolean hasLetter = password.chars().anyMatch(Character::isLetter);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        if (!hasLetter || !hasDigit) {
            throw new ValidationException("Password must contain at least one letter and one number.");
        }
    }

    public static void validatePhone(String phone) throws ValidationException {
        if (phone != null && !phone.isBlank() && !PHONE_PATTERN.matcher(phone.trim()).matches()) {
            throw new ValidationException("Please enter a valid phone number.");
        }
    }

    public static void validatePrice(BigDecimal price) throws ValidationException {
        if (price == null || price.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("Price must be a non-negative amount.");
        }
    }

    public static void validateStock(int stockQuantity) throws ValidationException {
        if (stockQuantity < 0) {
            throw new ValidationException("Stock quantity cannot be negative.");
        }
    }

    public static void validatePositiveQuantity(int quantity) throws ValidationException {
        if (quantity <= 0) {
            throw new ValidationException("Quantity must be at least 1.");
        }
    }
}
