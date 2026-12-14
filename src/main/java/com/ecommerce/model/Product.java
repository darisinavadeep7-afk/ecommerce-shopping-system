package com.ecommerce.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Product extends BaseEntity {
    private int categoryId;
    private String categoryName;
    private String name;
    private String description;
    private BigDecimal price;
    private int stockQuantity;
    private String imagePath;
    private boolean active;
    private LocalDateTime updatedAt;

    public Product() {
        super();
        this.price = BigDecimal.ZERO;
        this.active = true;
    }

    public Product(int id, int categoryId, String categoryName, String name, String description,
                   BigDecimal price, int stockQuantity, String imagePath, boolean active,
                   LocalDateTime createdAt, LocalDateTime updatedAt) {
        super(id, createdAt);
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.name = name;
        this.description = description;
        this.price = price != null ? price : BigDecimal.ZERO;
        this.stockQuantity = stockQuantity;
        this.imagePath = imagePath;
        this.active = active;
        this.updatedAt = updatedAt;
    }

    public int getCategoryId() { return categoryId; }
    public void setCategoryId(int categoryId) { this.categoryId = categoryId; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public int getStockQuantity() { return stockQuantity; }
    public void setStockQuantity(int stockQuantity) { this.stockQuantity = stockQuantity; }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public boolean isInStock() {
        return active && stockQuantity > 0;
    }

    @Override
    public String toString() {
        return name + " (Rs. " + price + ")";
    }
}
