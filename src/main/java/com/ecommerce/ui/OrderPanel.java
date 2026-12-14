package com.ecommerce.ui;

import com.ecommerce.exception.EcommerceException;
import com.ecommerce.model.Order;
import com.ecommerce.model.OrderItem;
import com.ecommerce.model.User;
import com.ecommerce.service.OrderService;
import com.ecommerce.util.ReceiptExporter;
import com.ecommerce.util.UITheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Screen 11: Customer Order History and Order Status screen.
 * Demonstrates HashMap usage for fast O(1) order lookup by Order ID.
 */
public class OrderPanel extends JPanel {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final User currentUser;
    private final OrderService orderService;
    private final DefaultTableModel tableModel;
    private final JTable orderTable;
    private final Map<Integer, Order> orderCache = new HashMap<>();

    public OrderPanel(User currentUser, OrderService orderService) {
        this.currentUser = currentUser;
        this.orderService = orderService;

        setLayout(new BorderLayout(0, 16));
        setBackground(UITheme.BG_LIGHT);
        setBorder(new EmptyBorder(24, 24, 24, 24));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel title = new JLabel("My Order History");
        title.setFont(UITheme.FONT_TITLE);

        JButton refreshBtn = UITheme.createSecondaryButton("Refresh");
        refreshBtn.addActionListener(e -> refreshOrders());

        top.add(title, BorderLayout.WEST);
        top.add(refreshBtn, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        tableModel = new DefaultTableModel(
                new String[]{"Order ID", "Date", "Items", "Total (Rs.)", "Payment", "Status", "Shipping Address"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        orderTable = new JTable(tableModel);
        UITheme.styleTable(orderTable);
        add(new JScrollPane(orderTable), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        bottom.setOpaque(false);

        JButton detailsBtn = UITheme.createPrimaryButton("View Order Items");
        detailsBtn.addActionListener(e -> viewSelectedOrder());

        JButton exportBtn = UITheme.createSecondaryButton("Export Receipt (.txt)");
        exportBtn.addActionListener(e -> exportSelectedReceipt());

        bottom.add(exportBtn);
        bottom.add(detailsBtn);
        add(bottom, BorderLayout.SOUTH);

        refreshOrders();
    }

    public void refreshOrders() {
        try {
            List<Order> orders = orderService.getCustomerOrders(currentUser);
            tableModel.setRowCount(0);
            orderCache.clear();
            for (Order o : orders) {
                orderCache.put(o.getId(), o);
                tableModel.addRow(new Object[]{
                        o.getId(),
                        o.getCreatedAt() != null ? o.getCreatedAt().format(FORMATTER) : "-",
                        o.getItems().size(),
                        String.format("%.2f", o.getTotalAmount()),
                        o.getPaymentMethod(),
                        o.getStatus().name(),
                        o.getShippingAddress()
                });
            }
        } catch (EcommerceException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private Order getSelectedOrder() {
        int row = orderTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Please select an order first.");
            return null;
        }
        int orderId = (Integer) tableModel.getValueAt(row, 0);
        return orderCache.get(orderId);
    }

    private void viewSelectedOrder() {
        Order order = getSelectedOrder();
        if (order == null) return;

        DefaultTableModel itemModel = new DefaultTableModel(
                new String[]{"Product", "Qty", "Unit Price (Rs.)", "Subtotal (Rs.)"}, 0);
        for (OrderItem oi : order.getItems()) {
            itemModel.addRow(new Object[]{
                    oi.getProductName(),
                    oi.getQuantity(),
                    String.format("%.2f", oi.getUnitPrice()),
                    String.format("%.2f", oi.getSubtotal())
            });
        }
        JTable table = new JTable(itemModel);
        UITheme.styleTable(table);

        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this),
                "Order #" + order.getId() + " Details", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(540, 340);
        dialog.setLocationRelativeTo(this);
        dialog.add(new JScrollPane(table));
        dialog.setVisible(true);
    }

    private void exportSelectedReceipt() {
        Order order = getSelectedOrder();
        if (order == null) return;
        try {
            Path p = ReceiptExporter.exportReceipt(order);
            JOptionPane.showMessageDialog(this, "Receipt exported to:
" + p.toAbsolutePath());
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
