package com.ecommerce.exception;

/**
 * Thrown when login credentials are invalid or an account is inactive.
 */
public class AuthenticationException extends EcommerceException {
    public AuthenticationException(String message) {
        super(message);
    }
}
