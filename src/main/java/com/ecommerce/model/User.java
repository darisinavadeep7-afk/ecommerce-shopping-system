package com.ecommerce.model;

import java.time.LocalDateTime;

public class User extends BaseEntity {

    public enum Role {
        CUSTOMER,
        ADMIN
    }

    private String fullName;
    private String email;
    private String passwordHash;
    private String phone;
    private String address;
    private Role role;
    private boolean active;

    public User() {
        super();
        this.role = Role.CUSTOMER;
        this.active = true;
    }

    public User(int id, String fullName, String email, String passwordHash,
                String phone, String address, Role role, boolean active, LocalDateTime createdAt) {
        super(id, createdAt);
        this.fullName = fullName;
        this.email = email;
        this.passwordHash = passwordHash;
        this.phone = phone;
        this.address = address;
        this.role = role;
        this.active = active;
    }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public boolean isAdmin() {
        return Role.ADMIN.equals(this.role);
    }

    @Override
    public String toString() {
        return "User{id=" + getId() + ", fullName='" + fullName + "', email='" + email + "', role=" + role + "}";
    }
}
