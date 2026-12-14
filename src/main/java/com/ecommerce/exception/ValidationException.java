package com.ecommerce.exception;

/**
 * Thrown when user input violates domain validation rules.
 */
public class ValidationException extends EcommerceException {
    public ValidationException(String message) {
        super(message);
    }
}
