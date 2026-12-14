package com.ecommerce.service;

import com.ecommerce.dao.CartDAO;
import com.ecommerce.dao.OrderDAO;
import com.ecommerce.dao.ProductDAO;
import com.ecommerce.exception.EcommerceException;
import com.ecommerce.exception.InsufficientStockException;
import com.ecommerce.exception.ResourceNotFoundException;
import com.ecommerce.exception.ValidationException;
import com.ecommerce.model.*;
import com.ecommerce.util.DBConnection;
import com.ecommerce.util.ValidationUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Handles transactional checkout with pessimistic row locking (SELECT ... FOR UPDATE)
 * and full JDBC rollback on any failure.
 */
public class OrderService {

    @FunctionalInterface
    public interface ConnectionSupplier {
        Connection get() throws SQLException;
    }

    private final CartDAO cartDAO;
    private final ProductDAO productDAO;
    private final OrderDAO orderDAO;
    private final ConnectionSupplier connectionSupplier;

    public OrderService() {
        this(new CartDAO(), new ProductDAO(), new OrderDAO(), DBConnection::getConnection);
    }

    public OrderService(CartDAO cartDAO, ProductDAO productDAO, OrderDAO orderDAO,
                        ConnectionSupplier connectionSupplier) {
        this.cartDAO = cartDAO;
        this.productDAO = productDAO;
        this.orderDAO = orderDAO;
        this.connectionSupplier = connectionSupplier;
    }

    /**
     * Executes an atomic checkout transaction:
     * 1. Loads customer cart
     * 2. Locks each product row (FOR UPDATE) to prevent concurrent overselling
     * 3. Re-validates product availability and stock
     * 4. Creates order and order_items using BigDecimal
     * 5. Deducts stock
     * 6. Clears customer cart
     * 7. Commits only if all steps succeed; otherwise rolls back completely.
     */
    public Order checkout(User customer, String shippingAddress, String paymentMethod) throws EcommerceException {
        AuthService.requireCustomer(customer);
        ValidationUtil.requireNonBlank(shippingAddress, "Shipping address", 255);
        ValidationUtil.requireNonBlank(paymentMethod, "Payment method", 50);

        Connection conn = null;
        try {
            conn = connectionSupplier.get();
            conn.setAutoCommit(false);

            Cart cart = cartDAO.getOrCreateCart(conn, customer.getId());
            if (cart.getItems().isEmpty()) {
                throw new ValidationException("Your shopping cart is empty.");
            }

            BigDecimal grandTotal = BigDecimal.ZERO;
            List<OrderItem> orderItems = new ArrayList<>();

            // Re-validate every product under a row-level lock (SELECT ... FOR UPDATE)
            for (CartItem cartItem : cart.getItems()) {
                Product lockedProduct = productDAO.findByIdForUpdate(conn, cartItem.getProductId())
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "Product '" + cartItem.getProductName() + "' is no longer available."));

                if (!lockedProduct.isActive()) {
                    throw new ValidationException(
                            "Product '" + lockedProduct.getName() + "' has been deactivated and cannot be purchased.");
                }

                if (lockedProduct.getStockQuantity() < cartItem.getQuantity()) {
                    throw new InsufficientStockException(
                            lockedProduct.getName(),
                            lockedProduct.getId(),
                            cartItem.getQuantity(),
                            lockedProduct.getStockQuantity()
                    );
                }

                BigDecimal unitPrice = lockedProduct.getPrice();
                BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(cartItem.getQuantity()));
                grandTotal = grandTotal.add(subtotal);

                OrderItem oi = new OrderItem();
                oi.setProductId(lockedProduct.getId());
                oi.setProductName(lockedProduct.getName());
                oi.setQuantity(cartItem.getQuantity());
                oi.setUnitPrice(unitPrice);
                oi.setSubtotal(subtotal);
                orderItems.add(oi);
            }

            // Create order header
            Order order = new Order();
            order.setUserId(customer.getId());
            order.setCustomerName(customer.getFullName());
            order.setCustomerEmail(customer.getEmail());
            order.setTotalAmount(grandTotal);
            order.setStatus(Order.OrderStatus.CONFIRMED);
            order.setShippingAddress(shippingAddress.trim());
            order.setPaymentMethod(paymentMethod.trim());

            orderDAO.createOrder(conn, order);

            // Insert order items and deduct stock atomically
            for (OrderItem oi : orderItems) {
                oi.setOrderId(order.getId());
                orderDAO.createOrderItem(conn, oi);

                boolean deducted = productDAO.deductStock(conn, oi.getProductId(), oi.getQuantity());
                if (!deducted) {
                    throw new InsufficientStockException(
                            oi.getProductName(), oi.getProductId(), oi.getQuantity(), 0);
                }
            }
            order.setItems(orderItems);

            // Clear customer's cart
            cartDAO.clearCart(conn, cart.getId());

            // Commit transaction only after all operations succeed
            conn.commit();
            return order;

        } catch (EcommerceException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new EcommerceException("Checkout failed and all changes were rolled back: " + e.getMessage(), e);
        } finally {
            closeQuietly(conn);
        }
    }

    public List<Order> getCustomerOrders(User customer) throws EcommerceException {
        AuthService.requireCustomer(customer);
        try {
            return orderDAO.findByUserId(customer.getId());
        } catch (SQLException e) {
            throw new EcommerceException("Failed to load order history: " + e.getMessage(), e);
        }
    }

    private void rollbackQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
                // Suppress secondary rollback failure so original cause is preserved
            }
        }
    }

    private void closeQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.setAutoCommit(true);
                conn.close();
            } catch (SQLException ignored) {
            }
        }
    }
}
