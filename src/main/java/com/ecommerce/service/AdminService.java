package com.ecommerce.service;

import com.ecommerce.dao.CategoryDAO;
import com.ecommerce.dao.OrderDAO;
import com.ecommerce.dao.ProductDAO;
import com.ecommerce.dao.UserDAO;
import com.ecommerce.exception.EcommerceException;
import com.ecommerce.exception.ResourceNotFoundException;
import com.ecommerce.model.*;
import com.ecommerce.util.ValidationUtil;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

/**
 * Service layer for all Administrator operations.
 * Enforces role-based authorization via AuthService.requireAdmin(actor) on every method.
 */
public class AdminService {

    private static final int LOW_STOCK_THRESHOLD = 10;

    private final ProductDAO productDAO;
    private final CategoryDAO categoryDAO;
    private final OrderDAO orderDAO;
    private final UserDAO userDAO;

    public AdminService() {
        this(new ProductDAO(), new CategoryDAO(), new OrderDAO(), new UserDAO());
    }

    public AdminService(ProductDAO productDAO, CategoryDAO categoryDAO, OrderDAO orderDAO, UserDAO userDAO) {
        this.productDAO = productDAO;
        this.categoryDAO = categoryDAO;
        this.orderDAO = orderDAO;
        this.userDAO = userDAO;
    }

    public DashboardStats getDashboardStats(User actor) throws EcommerceException {
        AuthService.requireAdmin(actor);
        try {
            List<Product> products = productDAO.findAll();
            List<Order> orders = orderDAO.findAll();
            int totalCustomers = userDAO.countCustomers();
            BigDecimal totalRevenue = orderDAO.calculateTotalRevenue();

            int activeProducts = 0;
            int lowStockProducts = 0;
            for (Product p : products) {
                if (p.isActive()) {
                    activeProducts++;
                    if (p.getStockQuantity() <= LOW_STOCK_THRESHOLD) {
                        lowStockProducts++;
                    }
                }
            }

            int pendingOrders = 0;
            for (Order o : orders) {
                if (o.getStatus() == Order.OrderStatus.PENDING || o.getStatus() == Order.OrderStatus.CONFIRMED) {
                    pendingOrders++;
                }
            }

            return new DashboardStats(
                    products.size(),
                    activeProducts,
                    lowStockProducts,
                    totalCustomers,
                    orders.size(),
                    pendingOrders,
                    totalRevenue
            );
        } catch (SQLException e) {
            throw new EcommerceException("Failed to load dashboard statistics: " + e.getMessage(), e);
        }
    }

    public List<Product> getFullInventory(User actor) throws EcommerceException {
        AuthService.requireAdmin(actor);
        try {
            return productDAO.findAll();
        } catch (SQLException e) {
            throw new EcommerceException("Failed to load inventory: " + e.getMessage(), e);
        }
    }

    public List<Category> getAllCategories(User actor) throws EcommerceException {
        AuthService.requireAdmin(actor);
        try {
            return categoryDAO.findAll();
        } catch (SQLException e) {
            throw new EcommerceException("Failed to load categories: " + e.getMessage(), e);
        }
    }

    public Product addProduct(User actor, int categoryId, String name, String description,
                              BigDecimal price, int stockQuantity, String imagePath) throws EcommerceException {
        AuthService.requireAdmin(actor);
        ValidationUtil.requireNonBlank(name, "Product name", 150);
        ValidationUtil.validatePrice(price);
        ValidationUtil.validateStock(stockQuantity);

        try {
            categoryDAO.findById(categoryId)
                    .orElseThrow(() -> new ResourceNotFoundException("Invalid category ID: " + categoryId));

            Product product = new Product();
            product.setCategoryId(categoryId);
            product.setName(name.trim());
            product.setDescription(description != null ? description.trim() : "");
            product.setPrice(price);
            product.setStockQuantity(stockQuantity);
            product.setImagePath(imagePath != null ? imagePath.trim() : "");
            product.setActive(true);

            return productDAO.create(product);
        } catch (SQLException e) {
            throw new EcommerceException("Failed to add product: " + e.getMessage(), e);
        }
    }

    public void updateProduct(User actor, Product product) throws EcommerceException {
        AuthService.requireAdmin(actor);
        ValidationUtil.requireNonBlank(product.getName(), "Product name", 150);
        ValidationUtil.validatePrice(product.getPrice());
        ValidationUtil.validateStock(product.getStockQuantity());

        try {
            boolean updated = productDAO.update(product);
            if (!updated) {
                throw new ResourceNotFoundException("Product not found (ID: " + product.getId() + ").");
            }
        } catch (SQLException e) {
            throw new EcommerceException("Failed to update product: " + e.getMessage(), e);
        }
    }

    public void updateStock(User actor, int productId, int newStock) throws EcommerceException {
        AuthService.requireAdmin(actor);
        ValidationUtil.validateStock(newStock);
        try {
            boolean updated = productDAO.updateStock(productId, newStock);
            if (!updated) {
                throw new ResourceNotFoundException("Product not found (ID: " + productId + ").");
            }
        } catch (SQLException e) {
            throw new EcommerceException("Failed to update stock: " + e.getMessage(), e);
        }
    }

    public void setProductActive(User actor, int productId, boolean active) throws EcommerceException {
        AuthService.requireAdmin(actor);
        try {
            boolean updated = productDAO.setActiveStatus(productId, active);
            if (!updated) {
                throw new ResourceNotFoundException("Product not found (ID: " + productId + ").");
            }
        } catch (SQLException e) {
            throw new EcommerceException("Failed to update product status: " + e.getMessage(), e);
        }
    }

    public List<Order> getAllOrders(User actor) throws EcommerceException {
        AuthService.requireAdmin(actor);
        try {
            return orderDAO.findAll();
        } catch (SQLException e) {
            throw new EcommerceException("Failed to load customer orders: " + e.getMessage(), e);
        }
    }

    public void updateOrderStatus(User actor, int orderId, Order.OrderStatus newStatus) throws EcommerceException {
        AuthService.requireAdmin(actor);
        if (newStatus == null) {
            throw new EcommerceException("Order status cannot be null.");
        }
        try {
            boolean updated = orderDAO.updateStatus(orderId, newStatus);
            if (!updated) {
                throw new ResourceNotFoundException("Order not found (ID: " + orderId + ").");
            }
        } catch (SQLException e) {
            throw new EcommerceException("Failed to update order status: " + e.getMessage(), e);
        }
    }
}
