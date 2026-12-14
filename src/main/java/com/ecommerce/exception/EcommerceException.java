package com.ecommerce.exception;

/**
 * Base checked exception for all domain and persistence errors in the application.
 */
public class EcommerceException extends Exception {
    public EcommerceException(String message) {
        super(message);
    }

    public EcommerceException(String message, Throwable cause) {
        super(message, cause);
    }
}
