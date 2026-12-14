package com.ecommerce.model;

import java.time.LocalDateTime;

public class Category extends BaseEntity {
    private String name;
    private String description;

    public Category() {
        super();
    }

    public Category(int id, String name, String description, LocalDateTime createdAt) {
        super(id, createdAt);
        this.name = name;
        this.description = description;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    @Override
    public String toString() {
        return name;
    }
}
