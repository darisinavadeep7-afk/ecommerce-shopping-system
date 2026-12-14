package com.ecommerce.ui;

import com.ecommerce.model.User;
import com.ecommerce.service.CartService;
import com.ecommerce.service.OrderService;
import com.ecommerce.service.ProductService;
import com.ecommerce.util.UITheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Screen 4: Main Customer Dashboard featuring sidebar navigation and CardLayout
 * switching between Product Catalogue/Search, Shopping Cart, and Order History.
 */
public class CustomerDashboard extends JFrame {

    private static final String CARD_PRODUCTS = "PRODUCTS";
    private static final String CARD_CART = "CART";
    private static final String CARD_ORDERS = "ORDERS";

    private final User currentUser;
    private final ProductService productService;
    private final CartService cartService;
    private final OrderService orderService;

    private final CardLayout cardLayout;
    private final JPanel contentPanel;

    private final ProductPanel productPanel;
    private final CartPanel cartPanel;
    private final OrderPanel orderPanel;
    private JButton cartNavBtn;

    public CustomerDashboard(User currentUser) {
        this.currentUser = currentUser;
        this.productService = new ProductService();
        this.cartService = new CartService();
        this.orderService = new OrderService();

        setTitle("ShopSphere Customer - Welcome, " + currentUser.getFullName());
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1180, 740);
        setMinimumSize(new Dimension(960, 620));
        setLocationRelativeTo(null);

        this.cardLayout = new CardLayout();
        this.contentPanel = new JPanel(cardLayout);

        this.productPanel = new ProductPanel(currentUser, productService, cartService, this::refreshCartBadge);
        this.cartPanel = new CartPanel(currentUser, cartService, orderService, this::onOrderPlaced);
        this.orderPanel = new OrderPanel(currentUser, orderService);

        contentPanel.add(productPanel, CARD_PRODUCTS);
        contentPanel.add(cartPanel, CARD_CART);
        contentPanel.add(orderPanel, CARD_ORDERS);

        setLayout(new BorderLayout());
        add(buildSidebar(), BorderLayout.WEST);
        add(contentPanel, BorderLayout.CENTER);

        refreshCartBadge();
        showCard(CARD_PRODUCTS);
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel();
        sidebar.setBackground(UITheme.SIDEBAR_BG);
        sidebar.setPreferredSize(new Dimension(235, 0));
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBorder(new EmptyBorder(24, 16, 24, 16));

        JLabel brand = new JLabel("ShopSphere");
        brand.setFont(new Font("Segoe UI", Font.BOLD, 24));
        brand.setForeground(Color.WHITE);
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel userLabel = new JLabel("<html><span style='color:#94a3b8;'>Signed in as</span><br/><b>" +
                currentUser.getFullName() + "</b></html>");
        userLabel.setFont(UITheme.FONT_SMALL);
        userLabel.setForeground(Color.WHITE);
        userLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton productsBtn = UITheme.createNavButton("Browse & Search Products");
        productsBtn.addActionListener(e -> {
            productPanel.loadProductsAsync();
            showCard(CARD_PRODUCTS);
        });

        cartNavBtn = UITheme.createNavButton("Shopping Cart (0)");
        cartNavBtn.addActionListener(e -> {
            cartPanel.refreshCart();
            showCard(CARD_CART);
        });

        JButton ordersBtn = UITheme.createNavButton("My Orders & Status");
        ordersBtn.addActionListener(e -> {
            orderPanel.refreshOrders();
            showCard(CARD_ORDERS);
        });

        JButton logoutBtn = UITheme.createDangerButton("Logout");
        logoutBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        logoutBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        logoutBtn.addActionListener(e -> {
            dispose();
            LoginFrame loginFrame = new LoginFrame();
            loginFrame.showLoginCard();
            loginFrame.setVisible(true);
        });

        sidebar.add(brand);
        sidebar.add(Box.createVerticalStrut(10));
        sidebar.add(userLabel);
        sidebar.add(Box.createVerticalStrut(28));
        sidebar.add(productsBtn);
        sidebar.add(Box.createVerticalStrut(8));
        sidebar.add(cartNavBtn);
        sidebar.add(Box.createVerticalStrut(8));
        sidebar.add(ordersBtn);
        sidebar.add(Box.createVerticalGlue());
        sidebar.add(logoutBtn);

        return sidebar;
    }

    private void showCard(String cardName) {
        cardLayout.show(contentPanel, cardName);
    }

    /**
     * Uses SwingWorker (multithreading basics) to update cart count off the EDT.
     */
    private void refreshCartBadge() {
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws Exception {
                return cartService.getCart(currentUser).getTotalItemCount();
            }

            @Override
            protected void done() {
                try {
                    int count = get();
                    cartNavBtn.setText("Shopping Cart (" + count + ")");
                } catch (Exception ignored) {
                }
            }
        }.execute();
    }

    private void onOrderPlaced() {
        refreshCartBadge();
        productPanel.loadProductsAsync();
        orderPanel.refreshOrders();
        showCard(CARD_ORDERS);
    }
}
