package com.ecommerce.model;

import java.math.BigDecimal;

/**
 * Aggregated metrics displayed on the Admin Dashboard.
 */
public class DashboardStats {
    private final int totalProducts;
    private final int activeProducts;
    private final int lowStockProducts;
    private final int totalCustomers;
    private final int totalOrders;
    private final int pendingOrders;
    private final BigDecimal totalRevenue;

    public DashboardStats(int totalProducts, int activeProducts, int lowStockProducts,
                          int totalCustomers, int totalOrders, int pendingOrders, BigDecimal totalRevenue) {
        this.totalProducts = totalProducts;
        this.activeProducts = activeProducts;
        this.lowStockProducts = lowStockProducts;
        this.totalCustomers = totalCustomers;
        this.totalOrders = totalOrders;
        this.pendingOrders = pendingOrders;
        this.totalRevenue = totalRevenue != null ? totalRevenue : BigDecimal.ZERO;
    }

    public int getTotalProducts() { return totalProducts; }
    public int getActiveProducts() { return activeProducts; }
    public int getLowStockProducts() { return lowStockProducts; }
    public int getTotalCustomers() { return totalCustomers; }
    public int getTotalOrders() { return totalOrders; }
    public int getPendingOrders() { return pendingOrders; }
    public BigDecimal getTotalRevenue() { return totalRevenue; }
}
