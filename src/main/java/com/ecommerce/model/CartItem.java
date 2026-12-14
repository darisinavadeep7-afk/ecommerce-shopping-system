package com.ecommerce.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class CartItem extends BaseEntity {
    private int cartId;
    private int productId;
    private String productName;
    private BigDecimal unitPrice;
    private int availableStock;
    private int quantity;

    public CartItem() {
        super();
        this.unitPrice = BigDecimal.ZERO;
    }

    public CartItem(int id, int cartId, int productId, String productName,
                    BigDecimal unitPrice, int availableStock, int quantity, LocalDateTime createdAt) {
        super(id, createdAt);
        this.cartId = cartId;
        this.productId = productId;
        this.productName = productName;
        this.unitPrice = unitPrice != null ? unitPrice : BigDecimal.ZERO;
        this.availableStock = availableStock;
        this.quantity = quantity;
    }

    public int getCartId() { return cartId; }
    public void setCartId(int cartId) { this.cartId = cartId; }

    public int getProductId() { return productId; }
    public void setProductId(int productId) { this.productId = productId; }

    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }

    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }

    public int getAvailableStock() { return availableStock; }
    public void setAvailableStock(int availableStock) { this.availableStock = availableStock; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public BigDecimal getSubtotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
