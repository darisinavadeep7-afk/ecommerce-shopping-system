package com.ecommerce.dao;

import com.ecommerce.model.Cart;
import com.ecommerce.model.CartItem;
import com.ecommerce.util.DBConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CartDAO {

    public Cart getOrCreateCart(int userId) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            return getOrCreateCart(conn, userId);
        }
    }

    public Cart getOrCreateCart(Connection conn, int userId) throws SQLException {
        String selectSql = "SELECT cart_id, user_id, created_at, updated_at FROM cart WHERE user_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Cart cart = mapCart(rs);
                    cart.setItems(findCartItems(conn, cart.getId()));
                    return cart;
                }
            }
        }

        String insertSql = "INSERT INTO cart (user_id) VALUES (?)";
        try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, userId);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    Cart cart = new Cart();
                    cart.setId(keys.getInt(1));
                    cart.setUserId(userId);
                    return cart;
                }
            }
        }
        throw new SQLException("Failed to create shopping cart for user ID: " + userId);
    }

    public List<CartItem> findCartItems(Connection conn, int cartId) throws SQLException {
        String sql = "SELECT ci.cart_item_id, ci.cart_id, ci.product_id, p.name AS product_name, " +
                     "p.price AS unit_price, p.stock_quantity AS available_stock, ci.quantity, ci.created_at " +
                     "FROM cart_items ci " +
                     "JOIN products p ON ci.product_id = p.product_id " +
                     "WHERE ci.cart_id = ? ORDER BY ci.created_at ASC";
        List<CartItem> items = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cartId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("created_at");
                    items.add(new CartItem(
                            rs.getInt("cart_item_id"),
                            rs.getInt("cart_id"),
                            rs.getInt("product_id"),
                            rs.getString("product_name"),
                            rs.getBigDecimal("unit_price"),
                            rs.getInt("available_stock"),
                            rs.getInt("quantity"),
                            ts != null ? ts.toLocalDateTime() : null
                    ));
                }
            }
        }
        return items;
    }

    public Optional<CartItem> findCartItem(int cartId, int productId) throws SQLException {
        String sql = "SELECT ci.cart_item_id, ci.cart_id, ci.product_id, p.name AS product_name, " +
                     "p.price AS unit_price, p.stock_quantity AS available_stock, ci.quantity, ci.created_at " +
                     "FROM cart_items ci " +
                     "JOIN products p ON ci.product_id = p.product_id " +
                     "WHERE ci.cart_id = ? AND ci.product_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cartId);
            ps.setInt(2, productId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Timestamp ts = rs.getTimestamp("created_at");
                    return Optional.of(new CartItem(
                            rs.getInt("cart_item_id"),
                            rs.getInt("cart_id"),
                            rs.getInt("product_id"),
                            rs.getString("product_name"),
                            rs.getBigDecimal("unit_price"),
                            rs.getInt("available_stock"),
                            rs.getInt("quantity"),
                            ts != null ? ts.toLocalDateTime() : null
                    ));
                }
            }
        }
        return Optional.empty();
    }

    public void upsertCartItem(int cartId, int productId, int quantity) throws SQLException {
        String sql = "INSERT INTO cart_items (cart_id, product_id, quantity) VALUES (?, ?, ?) " +
                     "ON DUPLICATE KEY UPDATE quantity = VALUES(quantity)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cartId);
            ps.setInt(2, productId);
            ps.setInt(3, quantity);
            ps.executeUpdate();
        }
    }

    public void removeCartItem(int cartId, int productId) throws SQLException {
        String sql = "DELETE FROM cart_items WHERE cart_id = ? AND product_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cartId);
            ps.setInt(2, productId);
            ps.executeUpdate();
        }
    }

    public void clearCart(Connection conn, int cartId) throws SQLException {
        String sql = "DELETE FROM cart_items WHERE cart_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cartId);
            ps.executeUpdate();
        }
    }

    private Cart mapCart(ResultSet rs) throws SQLException {
        Timestamp createdTs = rs.getTimestamp("created_at");
        Timestamp updatedTs = rs.getTimestamp("updated_at");
        return new Cart(
                rs.getInt("cart_id"),
                rs.getInt("user_id"),
                createdTs != null ? createdTs.toLocalDateTime() : null,
                updatedTs != null ? updatedTs.toLocalDateTime() : null
        );
    }
}
