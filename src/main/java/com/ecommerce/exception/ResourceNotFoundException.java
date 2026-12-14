package com.ecommerce.exception;

/**
 * Thrown when a requested database entity cannot be found.
 */
public class ResourceNotFoundException extends EcommerceException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
