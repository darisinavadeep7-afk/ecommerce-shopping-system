package com.ecommerce.ui;

import com.ecommerce.exception.EcommerceException;
import com.ecommerce.model.*;
import com.ecommerce.service.AdminService;
import com.ecommerce.util.UITheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Screens 12, 13, 14, 15 & 16:
 *  - Screen 12: Admin Dashboard Statistics
 *  - Screen 13: Add Product Screen
 *  - Screen 14: Update Product Dialog
 *  - Screen 15: Inventory Management Screen (stock update + activate/deactivate)
 *  - Screen 16: Order Management Screen (view customer orders + update order status)
 */
public class AdminDashboard extends JFrame {

    private static final String CARD_OVERVIEW = "OVERVIEW";
    private static final String CARD_ADD_PRODUCT = "ADD_PRODUCT";
    private static final String CARD_INVENTORY = "INVENTORY";
    private static final String CARD_ORDERS = "ORDERS";
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final User adminUser;
    private final AdminService adminService;

    private final CardLayout cardLayout;
    private final JPanel contentPanel;

    // Overview KPI labels
    private JLabel revenueVal, ordersVal, pendingOrdersVal, customersVal, activeProductsVal, lowStockVal;

    // Inventory table
    private DefaultTableModel inventoryModel;
    private JTable inventoryTable;
    private final Map<Integer, Product> productCache = new HashMap<>();

    // Orders table
    private DefaultTableModel ordersModel;
    private JTable ordersTable;
    private JComboBox<Order.OrderStatus> statusCombo;

    // Add product fields
    private JComboBox<Category> addCategoryCombo;
    private JTextField addNameField, addPriceField, addStockField, addImageField;
    private JTextArea addDescArea;

    public AdminDashboard(User adminUser) {
        this.adminUser = adminUser;
        this.adminService = new AdminService();
        this.cardLayout = new CardLayout();
        this.contentPanel = new JPanel(cardLayout);

        setTitle("ShopSphere Admin Console - " + adminUser.getFullName());
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1200, 750);
        setMinimumSize(new Dimension(980, 640));
        setLocationRelativeTo(null);

        contentPanel.add(buildOverviewPanel(), CARD_OVERVIEW);
        contentPanel.add(buildAddProductPanel(), CARD_ADD_PRODUCT);
        contentPanel.add(buildInventoryPanel(), CARD_INVENTORY);
        contentPanel.add(buildOrderManagementPanel(), CARD_ORDERS);

        setLayout(new BorderLayout());
        add(buildSidebar(), BorderLayout.WEST);
        add(contentPanel, BorderLayout.CENTER);

        refreshAll();
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel();
        sidebar.setBackground(UITheme.SECONDARY);
        sidebar.setPreferredSize(new Dimension(240, 0));
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBorder(new EmptyBorder(24, 16, 24, 16));

        JLabel brand = new JLabel("ShopSphere Admin");
        brand.setFont(new Font("Segoe UI", Font.BOLD, 20));
        brand.setForeground(Color.WHITE);

        JLabel roleTag = new JLabel("Role: ADMINISTRATOR");
        roleTag.setFont(UITheme.FONT_SMALL);
        roleTag.setForeground(new Color(147, 197, 253));

        JButton overviewBtn = UITheme.createNavButton("Dashboard Statistics");
        overviewBtn.addActionListener(e -> {
            refreshStats();
            cardLayout.show(contentPanel, CARD_OVERVIEW);
        });

        JButton inventoryBtn = UITheme.createNavButton("Inventory Management");
        inventoryBtn.addActionListener(e -> {
            refreshInventory();
            cardLayout.show(contentPanel, CARD_INVENTORY);
        });

        JButton addProdBtn = UITheme.createNavButton("Add New Product");
        addProdBtn.addActionListener(e -> {
            loadAddCategories();
            cardLayout.show(contentPanel, CARD_ADD_PRODUCT);
        });

        JButton ordersBtn = UITheme.createNavButton("Order Management");
        ordersBtn.addActionListener(e -> {
            refreshOrders();
            cardLayout.show(contentPanel, CARD_ORDERS);
        });

        JButton logoutBtn = UITheme.createDangerButton("Logout");
        logoutBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        logoutBtn.addActionListener(e -> {
            dispose();
            LoginFrame loginFrame = new LoginFrame();
            loginFrame.showLoginCard();
            loginFrame.setVisible(true);
        });

        sidebar.add(brand);
        sidebar.add(Box.createVerticalStrut(4));
        sidebar.add(roleTag);
        sidebar.add(Box.createVerticalStrut(28));
        sidebar.add(overviewBtn);
        sidebar.add(Box.createVerticalStrut(8));
        sidebar.add(inventoryBtn);
        sidebar.add(Box.createVerticalStrut(8));
        sidebar.add(addProdBtn);
        sidebar.add(Box.createVerticalStrut(8));
        sidebar.add(ordersBtn);
        sidebar.add(Box.createVerticalGlue());
        sidebar.add(logoutBtn);

        return sidebar;
    }

    /**
     * Screen 12: Admin Dashboard Statistics
     */
    private JPanel buildOverviewPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 20));
        panel.setBackground(UITheme.BG_LIGHT);
        panel.setBorder(new EmptyBorder(24, 24, 24, 24));

        JLabel title = new JLabel("Admin Dashboard Overview");
        title.setFont(UITheme.FONT_TITLE);
        panel.add(title, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(2, 3, 16, 16));
        grid.setOpaque(false);

        revenueVal = new JLabel("Rs. 0.00");
        ordersVal = new JLabel("0");
        pendingOrdersVal = new JLabel("0");
        customersVal = new JLabel("0");
        activeProductsVal = new JLabel("0");
        lowStockVal = new JLabel("0");

        grid.add(createStatCard("Total Revenue", revenueVal, UITheme.SUCCESS));
        grid.add(createStatCard("Total Orders", ordersVal, UITheme.PRIMARY));
        grid.add(createStatCard("Pending / Confirmed Orders", pendingOrdersVal, UITheme.WARNING));
        grid.add(createStatCard("Registered Customers", customersVal, UITheme.PRIMARY));
        grid.add(createStatCard("Active Products", activeProductsVal, UITheme.TEXT_PRIMARY));
        grid.add(createStatCard("Low Stock Alerts (<= 10)", lowStockVal, UITheme.DANGER));

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.add(grid, BorderLayout.NORTH);
        panel.add(wrapper, BorderLayout.CENTER);
        return panel;
    }

    private JPanel createStatCard(String label, JLabel valueLabel, Color accent) {
        JPanel card = UITheme.createCardPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JLabel lbl = new JLabel(label);
        lbl.setFont(UITheme.FONT_SMALL);
        lbl.setForeground(UITheme.TEXT_MUTED);

        valueLabel.setFont(new Font("Segoe UI", Font.BOLD, 28));
        valueLabel.setForeground(accent);

        card.add(lbl);
        card.add(Box.createVerticalStrut(10));
        card.add(valueLabel);
        return card;
    }

    /**
     * Screen 13: Add New Product Screen
     */
    private JPanel buildAddProductPanel() {
        JPanel outer = new JPanel(new BorderLayout(0, 16));
        outer.setBackground(UITheme.BG_LIGHT);
        outer.setBorder(new EmptyBorder(24, 24, 24, 24));

        JLabel title = new JLabel("Add New Product");
        title.setFont(UITheme.FONT_TITLE);
        outer.add(title, BorderLayout.NORTH);

        JPanel form = UITheme.createCardPanel();
        form.setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        addCategoryCombo = new JComboBox<>();
        addNameField = UITheme.createTextField(28);
        addPriceField = UITheme.createTextField(14);
        addStockField = UITheme.createTextField(14);
        addImageField = UITheme.createTextField(28);
        addDescArea = new JTextArea(4, 28);
        addDescArea.setFont(UITheme.FONT_BODY);
        addDescArea.setLineWrap(true);
        addDescArea.setWrapStyleWord(true);

        int row = 0;
        addFormRow(form, gbc, row++, "Category *", addCategoryCombo);
        addFormRow(form, gbc, row++, "Product Name *", addNameField);
        addFormRow(form, gbc, row++, "Price (Rs.) *", addPriceField);
        addFormRow(form, gbc, row++, "Initial Stock *", addStockField);
        addFormRow(form, gbc, row++, "Image Path", addImageField);
        addFormRow(form, gbc, row++, "Description", new JScrollPane(addDescArea));

        JButton saveBtn = UITheme.createPrimaryButton("Create Product");
        saveBtn.addActionListener(e -> handleCreateProduct());
        gbc.gridx = 1;
        gbc.gridy = row;
        form.add(saveBtn, gbc);

        outer.add(form, BorderLayout.CENTER);
        return outer;
    }

    private void addFormRow(JPanel form, GridBagConstraints gbc, int row, String label, Component comp) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.25;
        JLabel lbl = new JLabel(label);
        lbl.setFont(UITheme.FONT_BODY_BOLD);
        form.add(lbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.75;
        form.add(comp, gbc);
    }

    /**
     * Screen 15: Inventory Management Screen
     */
    private JPanel buildInventoryPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 16));
        panel.setBackground(UITheme.BG_LIGHT);
        panel.setBorder(new EmptyBorder(24, 24, 24, 24));

        JLabel title = new JLabel("Inventory Management");
        title.setFont(UITheme.FONT_TITLE);
        panel.add(title, BorderLayout.NORTH);

        inventoryModel = new DefaultTableModel(
                new String[]{"ID", "Name", "Category", "Price (Rs.)", "Stock", "Status"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        inventoryTable = new JTable(inventoryModel);
        UITheme.styleTable(inventoryTable);
        panel.add(new JScrollPane(inventoryTable), BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);

        JButton editBtn = UITheme.createSecondaryButton("Update Product");
        editBtn.addActionListener(e -> showUpdateProductDialog());

        JButton stockBtn = UITheme.createPrimaryButton("Update Stock");
        stockBtn.addActionListener(e -> handleQuickStockUpdate());

        JButton toggleBtn = UITheme.createDangerButton("Toggle Active / Deactivate");
        toggleBtn.addActionListener(e -> handleToggleActive());

        actions.add(editBtn);
        actions.add(stockBtn);
        actions.add(toggleBtn);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    /**
     * Screen 16: Order Management Screen
     */
    private JPanel buildOrderManagementPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 16));
        panel.setBackground(UITheme.BG_LIGHT);
        panel.setBorder(new EmptyBorder(24, 24, 24, 24));

        JLabel title = new JLabel("Customer Order Management");
        title.setFont(UITheme.FONT_TITLE);
        panel.add(title, BorderLayout.NORTH);

        ordersModel = new DefaultTableModel(
                new String[]{"Order ID", "Customer", "Email", "Date", "Total (Rs.)", "Payment", "Status"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        ordersTable = new JTable(ordersModel);
        UITheme.styleTable(ordersTable);
        panel.add(new JScrollPane(ordersTable), BorderLayout.CENTER);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        controls.setOpaque(false);

        controls.add(new JLabel("New Status:"));
        statusCombo = new JComboBox<>(Order.OrderStatus.values());
        statusCombo.setFont(UITheme.FONT_BODY);
        controls.add(statusCombo);

        JButton updateStatusBtn = UITheme.createPrimaryButton("Update Order Status");
        updateStatusBtn.addActionListener(e -> handleUpdateOrderStatus());
        controls.add(updateStatusBtn);

        panel.add(controls, BorderLayout.SOUTH);
        return panel;
    }

    /**
     * Screen 14: Update Product Dialog
     */
    private void showUpdateProductDialog() {
        int row = inventoryTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Please select a product from the inventory table.");
            return;
        }
        int productId = (Integer) inventoryModel.getValueAt(row, 0);
        Product product = productCache.get(productId);
        if (product == null) return;

        JDialog dialog = new JDialog(this, "Update Product #" + product.getId(), Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(460, 420);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel();
        panel.setBackground(Color.WHITE);
        panel.setBorder(new EmptyBorder(20, 20, 20, 20));
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        JTextField nameField = UITheme.createTextField(24);
        nameField.setText(product.getName());
        JTextField priceField = UITheme.createTextField(14);
        priceField.setText(product.getPrice().toPlainString());
        JTextField stockField = UITheme.createTextField(14);
        stockField.setText(String.valueOf(product.getStockQuantity()));
        JTextArea descArea = new JTextArea(product.getDescription(), 4, 24);
        descArea.setLineWrap(true);
        descArea.setWrapStyleWord(true);

        JButton saveBtn = UITheme.createPrimaryButton("Save Changes");
        saveBtn.addActionListener(e -> {
            try {
                product.setName(nameField.getText());
                product.setPrice(new BigDecimal(priceField.getText().trim()));
                product.setStockQuantity(Integer.parseInt(stockField.getText().trim()));
                product.setDescription(descArea.getText());
                adminService.updateProduct(adminUser, product);
                dialog.dispose();
                refreshInventory();
                refreshStats();
                JOptionPane.showMessageDialog(this, "Product updated successfully.");
            } catch (NumberFormatException nfe) {
                JOptionPane.showMessageDialog(dialog, "Enter valid numeric values for price and stock.",
                        "Validation Error", JOptionPane.WARNING_MESSAGE);
            } catch (EcommerceException ex) {
                JOptionPane.showMessageDialog(dialog, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        panel.add(new JLabel("Product Name"));
        panel.add(nameField);
        panel.add(Box.createVerticalStrut(10));
        panel.add(new JLabel("Price (Rs.)"));
        panel.add(priceField);
        panel.add(Box.createVerticalStrut(10));
        panel.add(new JLabel("Stock Quantity"));
        panel.add(stockField);
        panel.add(Box.createVerticalStrut(10));
        panel.add(new JLabel("Description"));
        panel.add(new JScrollPane(descArea));
        panel.add(Box.createVerticalStrut(14));
        panel.add(saveBtn);

        dialog.add(panel);
        dialog.setVisible(true);
    }

    private void handleCreateProduct() {
        try {
            Category cat = (Category) addCategoryCombo.getSelectedItem();
            if (cat == null) {
                JOptionPane.showMessageDialog(this, "Please select a category.");
                return;
            }
            BigDecimal price = new BigDecimal(addPriceField.getText().trim());
            int stock = Integer.parseInt(addStockField.getText().trim());

            adminService.addProduct(adminUser, cat.getId(), addNameField.getText(),
                    addDescArea.getText(), price, stock, addImageField.getText());

            addNameField.setText("");
            addPriceField.setText("");
            addStockField.setText("");
            addImageField.setText("");
            addDescArea.setText("");

            refreshInventory();
            refreshStats();
            JOptionPane.showMessageDialog(this, "Product created successfully!");
            cardLayout.show(contentPanel, CARD_INVENTORY);
        } catch (NumberFormatException nfe) {
            JOptionPane.showMessageDialog(this, "Price and Stock must be valid numbers.",
                    "Validation Error", JOptionPane.WARNING_MESSAGE);
        } catch (EcommerceException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleQuickStockUpdate() {
        int row = inventoryTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a product to update stock.");
            return;
        }
        int productId = (Integer) inventoryModel.getValueAt(row, 0);
        String input = JOptionPane.showInputDialog(this, "Enter new stock quantity:", inventoryModel.getValueAt(row, 4));
        if (input == null) return;
        try {
            int newStock = Integer.parseInt(input.trim());
            adminService.updateStock(adminUser, productId, newStock);
            refreshInventory();
            refreshStats();
        } catch (NumberFormatException nfe) {
            JOptionPane.showMessageDialog(this, "Stock must be a valid integer.", "Validation Error", JOptionPane.WARNING_MESSAGE);
        } catch (EcommerceException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleToggleActive() {
        int row = inventoryTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a product first.");
            return;
        }
        int productId = (Integer) inventoryModel.getValueAt(row, 0);
        Product p = productCache.get(productId);
        if (p == null) return;
        try {
            adminService.setProductActive(adminUser, productId, !p.isActive());
            refreshInventory();
            refreshStats();
        } catch (EcommerceException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleUpdateOrderStatus() {
        int row = ordersTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select an order to update.");
            return;
        }
        int orderId = (Integer) ordersModel.getValueAt(row, 0);
        Order.OrderStatus newStatus = (Order.OrderStatus) statusCombo.getSelectedItem();
        try {
            adminService.updateOrderStatus(adminUser, orderId, newStatus);
            refreshOrders();
            refreshStats();
            JOptionPane.showMessageDialog(this, "Order #" + orderId + " status updated to " + newStatus + ".");
        } catch (EcommerceException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void refreshAll() {
        refreshStats();
        loadAddCategories();
        refreshInventory();
        refreshOrders();
    }

    private void refreshStats() {
        try {
            DashboardStats stats = adminService.getDashboardStats(adminUser);
            revenueVal.setText(String.format("Rs. %.2f", stats.getTotalRevenue()));
            ordersVal.setText(String.valueOf(stats.getTotalOrders()));
            pendingOrdersVal.setText(String.valueOf(stats.getPendingOrders()));
            customersVal.setText(String.valueOf(stats.getTotalCustomers()));
            activeProductsVal.setText(stats.getActiveProducts() + " / " + stats.getTotalProducts());
            lowStockVal.setText(String.valueOf(stats.getLowStockProducts()));
        } catch (EcommerceException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void loadAddCategories() {
        addCategoryCombo.removeAllItems();
        try {
            for (Category c : adminService.getAllCategories(adminUser)) {
                addCategoryCombo.addItem(c);
            }
        } catch (EcommerceException ignored) {
        }
    }

    private void refreshInventory() {
        try {
            List<Product> products = adminService.getFullInventory(adminUser);
            inventoryModel.setRowCount(0);
            productCache.clear();
            for (Product p : products) {
                productCache.put(p.getId(), p);
                inventoryModel.addRow(new Object[]{
                        p.getId(),
                        p.getName(),
                        p.getCategoryName(),
                        String.format("%.2f", p.getPrice()),
                        p.getStockQuantity(),
                        p.isActive() ? "ACTIVE" : "INACTIVE"
                });
            }
        } catch (EcommerceException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void refreshOrders() {
        try {
            List<Order> orders = adminService.getAllOrders(adminUser);
            ordersModel.setRowCount(0);
            for (Order o : orders) {
                ordersModel.addRow(new Object[]{
                        o.getId(),
                        o.getCustomerName(),
                        o.getCustomerEmail(),
                        o.getCreatedAt() != null ? o.getCreatedAt().format(FORMATTER) : "-",
                        String.format("%.2f", o.getTotalAmount()),
                        o.getPaymentMethod(),
                        o.getStatus().name()
                });
            }
        } catch (EcommerceException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
