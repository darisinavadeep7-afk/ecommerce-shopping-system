package com.ecommerce.exception;

/**
 * Thrown when a user attempts an operation outside their assigned role.
 */
public class UnauthorizedException extends EcommerceException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
