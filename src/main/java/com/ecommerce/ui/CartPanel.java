package com.ecommerce.ui;

import com.ecommerce.exception.EcommerceException;
import com.ecommerce.model.Cart;
import com.ecommerce.model.CartItem;
import com.ecommerce.model.Order;
import com.ecommerce.model.User;
import com.ecommerce.service.CartService;
import com.ecommerce.service.OrderService;
import com.ecommerce.util.ReceiptExporter;
import com.ecommerce.util.UITheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Screens 8, 9 & 10:
 *  - Shopping Cart Screen (JTable, +/- quantity, remove, BigDecimal grand total)
 *  - Checkout JDialog (shipping address, payment method, transactional submit)
 *  - Order Confirmation JDialog (summary + export .txt receipt)
 */
public class CartPanel extends JPanel {

    private final User currentUser;
    private final CartService cartService;
    private final OrderService orderService;
    private final Runnable onOrderPlaced;

    private final DefaultTableModel tableModel;
    private final JTable cartTable;
    private final JLabel totalLabel;
    private Cart currentCart;

    public CartPanel(User currentUser, CartService cartService,
                     OrderService orderService, Runnable onOrderPlaced) {
        this.currentUser = currentUser;
        this.cartService = cartService;
        this.orderService = orderService;
        this.onOrderPlaced = onOrderPlaced;

        setLayout(new BorderLayout(0, 16));
        setBackground(UITheme.BG_LIGHT);
        setBorder(new EmptyBorder(24, 24, 24, 24));

        JLabel title = new JLabel("Shopping Cart");
        title.setFont(UITheme.FONT_TITLE);
        title.setForeground(UITheme.TEXT_PRIMARY);
        add(title, BorderLayout.NORTH);

        tableModel = new DefaultTableModel(
                new String[]{"Product ID", "Product Name", "Unit Price (Rs.)", "Qty", "Available Stock", "Subtotal (Rs.)"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        cartTable = new JTable(tableModel);
        UITheme.styleTable(cartTable);
        cartTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        add(new JScrollPane(cartTable), BorderLayout.CENTER);

        JPanel footer = UITheme.createCardPanel();
        footer.setLayout(new BorderLayout(16, 0));

        JPanel leftActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftActions.setOpaque(false);

        JButton incBtn = UITheme.createSecondaryButton("+ Increase Qty");
        incBtn.addActionListener(e -> adjustSelectedQuantity(1));

        JButton decBtn = UITheme.createSecondaryButton("- Decrease Qty");
        decBtn.addActionListener(e -> adjustSelectedQuantity(-1));

        JButton removeBtn = UITheme.createDangerButton("Remove Item");
        removeBtn.addActionListener(e -> removeSelectedItem());

        leftActions.add(incBtn);
        leftActions.add(decBtn);
        leftActions.add(removeBtn);

        JPanel rightCheckout = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 0));
        rightCheckout.setOpaque(false);

        totalLabel = new JLabel("Grand Total: Rs. 0.00");
        totalLabel.setFont(UITheme.FONT_TITLE);
        totalLabel.setForeground(UITheme.TEXT_PRIMARY);

        JButton checkoutBtn = UITheme.createPrimaryButton("Proceed to Checkout");
        checkoutBtn.addActionListener(e -> showCheckoutDialog());

        rightCheckout.add(totalLabel);
        rightCheckout.add(checkoutBtn);

        footer.add(leftActions, BorderLayout.WEST);
        footer.add(rightCheckout, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);

        refreshCart();
    }

    public void refreshCart() {
        try {
            currentCart = cartService.getCart(currentUser);
            tableModel.setRowCount(0);
            List<CartItem> items = currentCart.getItems();
            for (CartItem item : items) {
                tableModel.addRow(new Object[]{
                        item.getProductId(),
                        item.getProductName(),
                        String.format("%.2f", item.getUnitPrice()),
                        item.getQuantity(),
                        item.getAvailableStock(),
                        String.format("%.2f", item.getSubtotal())
                });
            }
            totalLabel.setText(String.format("Grand Total: Rs. %.2f", currentCart.getGrandTotal()));
        } catch (EcommerceException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void adjustSelectedQuantity(int delta) {
        int row = cartTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Please select an item in the cart first.");
            return;
        }
        int productId = (Integer) tableModel.getValueAt(row, 0);
        int currentQty = (Integer) tableModel.getValueAt(row, 3);
        try {
            cartService.updateItemQuantity(currentUser, productId, currentQty + delta);
            refreshCart();
        } catch (EcommerceException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Stock Validation", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void removeSelectedItem() {
        int row = cartTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Please select an item to remove.");
            return;
        }
        int productId = (Integer) tableModel.getValueAt(row, 0);
        try {
            cartService.removeItem(currentUser, productId);
            refreshCart();
        } catch (EcommerceException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Screen 9: Checkout Dialog
     */
    private void showCheckoutDialog() {
        if (currentCart == null || currentCart.getItems().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Your cart is empty. Add products before checking out.");
            return;
        }

        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this),
                "Checkout & Payment", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(480, 360);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel();
        panel.setBackground(Color.WHITE);
        panel.setBorder(new EmptyBorder(24, 24, 24, 24));
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("Confirm Your Order");
        title.setFont(UITheme.FONT_TITLE);

        JLabel summary = new JLabel(String.format("Items: %d   |   Total Payable: Rs. %.2f",
                currentCart.getTotalItemCount(), currentCart.getGrandTotal()));
        summary.setFont(UITheme.FONT_SUBTITLE);
        summary.setForeground(UITheme.PRIMARY);

        JTextField addressField = UITheme.createTextField(28);
        addressField.setText(currentUser.getAddress() != null ? currentUser.getAddress() : "");
        addressField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));

        JComboBox<String> paymentBox = new JComboBox<>(new String[]{
                "CREDIT_CARD", "DEBIT_CARD", "UPI", "NET_BANKING", "CASH_ON_DELIVERY"
        });
        paymentBox.setFont(UITheme.FONT_BODY);
        paymentBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));

        JButton placeOrderBtn = UITheme.createPrimaryButton("Place Order (Transactional Checkout)");
        placeOrderBtn.addActionListener(e -> {
            try {
                Order order = orderService.checkout(
                        currentUser,
                        addressField.getText(),
                        (String) paymentBox.getSelectedItem()
                );
                dialog.dispose();
                refreshCart();
                showOrderConfirmationDialog(order);
                onOrderPlaced.run();
            } catch (EcommerceException ex) {
                JOptionPane.showMessageDialog(dialog, ex.getMessage(),
                        "Checkout Failed (Rolled Back)", JOptionPane.ERROR_MESSAGE);
            }
        });

        panel.add(title);
        panel.add(Box.createVerticalStrut(8));
        panel.add(summary);
        panel.add(Box.createVerticalStrut(18));
        panel.add(new JLabel("Shipping Address *"));
        panel.add(Box.createVerticalStrut(6));
        panel.add(addressField);
        panel.add(Box.createVerticalStrut(14));
        panel.add(new JLabel("Payment Method *"));
        panel.add(Box.createVerticalStrut(6));
        panel.add(paymentBox);
        panel.add(Box.createVerticalStrut(22));
        panel.add(placeOrderBtn);

        dialog.add(panel);
        dialog.setVisible(true);
    }

    /**
     * Screen 10: Order Confirmation Dialog with File Export (.txt receipt)
     */
    private void showOrderConfirmationDialog(Order order) {
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this),
                "Order Confirmed", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(480, 340);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel();
        panel.setBackground(Color.WHITE);
        panel.setBorder(new EmptyBorder(24, 24, 24, 24));
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        JLabel success = new JLabel("Order Placed Successfully!");
        success.setFont(UITheme.FONT_TITLE);
        success.setForeground(UITheme.SUCCESS);

        JLabel details = new JLabel(String.format(
                "<html>Order ID: <b>#%d</b><br/>Status: <b>%s</b><br/>Total Paid: <b>Rs. %.2f</b><br/>" +
                "Payment: %s<br/>Shipping To: %s</html>",
                order.getId(), order.getStatus(), order.getTotalAmount(),
                order.getPaymentMethod(), order.getShippingAddress()));
        details.setFont(UITheme.FONT_BODY);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        btnRow.setOpaque(false);

        JButton exportBtn = UITheme.createSecondaryButton("Export Receipt (.txt)");
        exportBtn.addActionListener(e -> {
            try {
                Path path = ReceiptExporter.exportReceipt(order);
                JOptionPane.showMessageDialog(dialog, "Receipt saved to: " + path.toAbsolutePath());
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(dialog, "Failed to export receipt: " + ex.getMessage(),
                        "File Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        JButton closeBtn = UITheme.createPrimaryButton("View Order History");
        closeBtn.addActionListener(e -> dialog.dispose());

        btnRow.add(exportBtn);
        btnRow.add(closeBtn);

        panel.add(success);
        panel.add(Box.createVerticalStrut(14));
        panel.add(details);
        panel.add(Box.createVerticalGlue());
        panel.add(btnRow);

        dialog.add(panel);
        dialog.setVisible(true);
    }
}
