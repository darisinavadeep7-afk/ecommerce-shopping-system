package com.ecommerce.service;

import com.ecommerce.dao.UserDAO;
import com.ecommerce.exception.AuthenticationException;
import com.ecommerce.exception.EcommerceException;
import com.ecommerce.exception.UnauthorizedException;
import com.ecommerce.exception.ValidationException;
import com.ecommerce.model.User;
import com.ecommerce.util.PasswordUtil;
import com.ecommerce.util.ValidationUtil;

import java.sql.SQLException;
import java.util.Optional;

public class AuthService {

    private final UserDAO userDAO;

    public AuthService() {
        this(new UserDAO());
    }

    public AuthService(UserDAO userDAO) {
        this.userDAO = userDAO;
    }

    public User registerCustomer(String fullName, String email, String plainPassword,
                                 String phone, String address) throws EcommerceException {
        return registerUser(fullName, email, plainPassword, phone, address, User.Role.CUSTOMER);
    }

    /**
     * Used exclusively by the local CLI bootstrapper (--create-admin) to create an Admin account
     * safely without hardcoding any credentials in source code.
     */
    public User createAdminAccount(String fullName, String email, String plainPassword) throws EcommerceException {
        return registerUser(fullName, email, plainPassword, null, "Headquarters", User.Role.ADMIN);
    }

    private User registerUser(String fullName, String email, String plainPassword,
                              String phone, String address, User.Role role) throws EcommerceException {
        ValidationUtil.requireNonBlank(fullName, "Full name", 100);
        ValidationUtil.validateEmail(email);
        ValidationUtil.validatePassword(plainPassword);
        ValidationUtil.validatePhone(phone);

        String normalizedEmail = email.trim().toLowerCase();
        try {
            if (userDAO.existsByEmail(normalizedEmail)) {
                throw new ValidationException("An account with email '" + normalizedEmail + "' already exists.");
            }

            User user = new User();
            user.setFullName(fullName.trim());
            user.setEmail(normalizedEmail);
            user.setPasswordHash(PasswordUtil.hashPassword(plainPassword));
            user.setPhone(phone != null ? phone.trim() : null);
            user.setAddress(address != null ? address.trim() : null);
            user.setRole(role);
            user.setActive(true);

            return userDAO.create(user);
        } catch (SQLException e) {
            throw new EcommerceException("Failed to register account: " + e.getMessage(), e);
        }
    }

    public User login(String email, String plainPassword) throws EcommerceException {
        ValidationUtil.validateEmail(email);
        ValidationUtil.requireNonBlank(plainPassword, "Password");

        try {
            Optional<User> optUser = userDAO.findByEmail(email.trim().toLowerCase());
            if (optUser.isEmpty()) {
                throw new AuthenticationException("Invalid email or password.");
            }

            User user = optUser.get();
            if (!user.isActive()) {
                throw new AuthenticationException("This account has been deactivated. Please contact support.");
            }

            if (!PasswordUtil.verifyPassword(plainPassword, user.getPasswordHash())) {
                throw new AuthenticationException("Invalid email or password.");
            }

            return user;
        } catch (SQLException e) {
            throw new EcommerceException("Login failed due to a database error: " + e.getMessage(), e);
        }
    }

    public static void requireAuthenticated(User actor) throws UnauthorizedException {
        if (actor == null || !actor.isActive()) {
            throw new UnauthorizedException("Authentication required.");
        }
    }

    public static void requireAdmin(User actor) throws UnauthorizedException {
        requireAuthenticated(actor);
        if (!actor.isAdmin()) {
            throw new UnauthorizedException("Access denied: Administrator privileges are required.");
        }
    }

    public static void requireCustomer(User actor) throws UnauthorizedException {
        requireAuthenticated(actor);
        if (actor.getRole() != User.Role.CUSTOMER) {
            throw new UnauthorizedException("Access denied: Customer account is required for this operation.");
        }
    }
}
