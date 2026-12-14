package com.ecommerce.exception;

/**
 * Thrown when requested quantity exceeds available product inventory.
 */
public class InsufficientStockException extends EcommerceException {
    private final int productId;
    private final int requestedQuantity;
    private final int availableStock;

    public InsufficientStockException(String productName, int productId, int requestedQuantity, int availableStock) {
        super(String.format("Insufficient stock for '%s': requested %d, available %d.",
                productName, requestedQuantity, availableStock));
        this.productId = productId;
        this.requestedQuantity = requestedQuantity;
        this.availableStock = availableStock;
    }

    public int getProductId() {
        return productId;
    }

    public int getRequestedQuantity() {
        return requestedQuantity;
    }

    public int getAvailableStock() {
        return availableStock;
    }
}
