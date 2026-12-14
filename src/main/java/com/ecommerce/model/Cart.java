package com.ecommerce.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Cart extends BaseEntity {
    private int userId;
    private LocalDateTime updatedAt;
    private List<CartItem> items;

    public Cart() {
        super();
        this.items = new ArrayList<>();
    }

    public Cart(int id, int userId, LocalDateTime createdAt, LocalDateTime updatedAt) {
        super(id, createdAt);
        this.userId = userId;
        this.updatedAt = updatedAt;
        this.items = new ArrayList<>();
    }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public List<CartItem> getItems() { return items; }
    public void setItems(List<CartItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }

    public BigDecimal getGrandTotal() {
        BigDecimal total = BigDecimal.ZERO;
        for (CartItem item : items) {
            total = total.add(item.getSubtotal());
        }
        return total;
    }

    public int getTotalItemCount() {
        int count = 0;
        for (CartItem item : items) {
            count += item.getQuantity();
        }
        return count;
    }
}
