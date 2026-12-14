package com.ecommerce.service;

import com.ecommerce.dao.CartDAO;
import com.ecommerce.dao.ProductDAO;
import com.ecommerce.exception.EcommerceException;
import com.ecommerce.exception.InsufficientStockException;
import com.ecommerce.exception.ResourceNotFoundException;
import com.ecommerce.model.Cart;
import com.ecommerce.model.CartItem;
import com.ecommerce.model.Product;
import com.ecommerce.model.User;
import com.ecommerce.util.ValidationUtil;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Optional;

public class CartService {

    private final CartDAO cartDAO;
    private final ProductDAO productDAO;

    public CartService() {
        this(new CartDAO(), new ProductDAO());
    }

    public CartService(CartDAO cartDAO, ProductDAO productDAO) {
        this.cartDAO = cartDAO;
        this.productDAO = productDAO;
    }

    public Cart getCart(User customer) throws EcommerceException {
        AuthService.requireCustomer(customer);
        try {
            return cartDAO.getOrCreateCart(customer.getId());
        } catch (SQLException e) {
            throw new EcommerceException("Failed to load shopping cart: " + e.getMessage(), e);
        }
    }

    public Cart addToCart(User customer, int productId, int quantityToAdd) throws EcommerceException {
        AuthService.requireCustomer(customer);
        ValidationUtil.validatePositiveQuantity(quantityToAdd);

        try {
            Product product = productDAO.findById(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found."));

            if (!product.isActive()) {
                throw new EcommerceException("This product is currently unavailable.");
            }

            Cart cart = cartDAO.getOrCreateCart(customer.getId());
            Optional<CartItem> existing = cartDAO.findCartItem(cart.getId(), productId);
            int targetQuantity = existing.map(item -> item.getQuantity() + quantityToAdd).orElse(quantityToAdd);

            if (targetQuantity > product.getStockQuantity()) {
                throw new InsufficientStockException(
                        product.getName(), product.getId(), targetQuantity, product.getStockQuantity());
            }

            cartDAO.upsertCartItem(cart.getId(), productId, targetQuantity);
            return cartDAO.getOrCreateCart(customer.getId());
        } catch (SQLException e) {
            throw new EcommerceException("Failed to add item to cart: " + e.getMessage(), e);
        }
    }

    public Cart updateItemQuantity(User customer, int productId, int newQuantity) throws EcommerceException {
        AuthService.requireCustomer(customer);
        if (newQuantity <= 0) {
            return removeItem(customer, productId);
        }

        try {
            Product product = productDAO.findById(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found."));

            if (newQuantity > product.getStockQuantity()) {
                throw new InsufficientStockException(
                        product.getName(), product.getId(), newQuantity, product.getStockQuantity());
            }

            Cart cart = cartDAO.getOrCreateCart(customer.getId());
            cartDAO.upsertCartItem(cart.getId(), productId, newQuantity);
            return cartDAO.getOrCreateCart(customer.getId());
        } catch (SQLException e) {
            throw new EcommerceException("Failed to update cart quantity: " + e.getMessage(), e);
        }
    }

    public Cart removeItem(User customer, int productId) throws EcommerceException {
        AuthService.requireCustomer(customer);
        try {
            Cart cart = cartDAO.getOrCreateCart(customer.getId());
            cartDAO.removeCartItem(cart.getId(), productId);
            return cartDAO.getOrCreateCart(customer.getId());
        } catch (SQLException e) {
            throw new EcommerceException("Failed to remove item from cart: " + e.getMessage(), e);
        }
    }

    public BigDecimal calculateGrandTotal(User customer) throws EcommerceException {
        return getCart(customer).getGrandTotal();
    }
}
