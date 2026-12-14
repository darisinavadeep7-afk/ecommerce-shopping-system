package com.ecommerce.model;

import java.time.LocalDateTime;

/**
 * Abstract base entity encapsulating common primary key and timestamp attributes.
 * Demonstrates OOP Abstraction, Inheritance, and Encapsulation.
 */
public abstract class BaseEntity {
    private int id;
    private LocalDateTime createdAt;

    protected BaseEntity() {
        this.createdAt = LocalDateTime.now();
    }

    protected BaseEntity(int id, LocalDateTime createdAt) {
        this.id = id;
        this.createdAt = createdAt;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
