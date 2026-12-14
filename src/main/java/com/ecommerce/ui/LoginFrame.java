package com.ecommerce.ui;

import com.ecommerce.exception.EcommerceException;
import com.ecommerce.model.User;
import com.ecommerce.service.AuthService;
import com.ecommerce.util.UITheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Entry window using CardLayout to host:
 *  - Screen 1: Welcome Screen
 *  - Screen 2: Login Screen
 */
public class LoginFrame extends JFrame {

    private static final String CARD_WELCOME = "WELCOME";
    private static final String CARD_LOGIN = "LOGIN";

    private final AuthService authService;
    private final CardLayout cardLayout;
    private final JPanel mainContainer;

    private JTextField emailField;
    private JPasswordField passwordField;
    private JLabel statusLabel;

    public LoginFrame() {
        this.authService = new AuthService();
        this.cardLayout = new CardLayout();
        this.mainContainer = new JPanel(cardLayout);

        setTitle("ShopSphere - E-Commerce Shopping Management System");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(520, 480);
        setLocationRelativeTo(null);
        setResizable(false);

        mainContainer.add(buildWelcomePanel(), CARD_WELCOME);
        mainContainer.add(buildLoginPanel(), CARD_LOGIN);
        add(mainContainer);

        cardLayout.show(mainContainer, CARD_WELCOME);
    }

    public void showLoginCard() {
        cardLayout.show(mainContainer, CARD_LOGIN);
    }

    private JPanel buildWelcomePanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(UITheme.SECONDARY);
        panel.setBorder(new EmptyBorder(40, 40, 40, 40));

        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));

        JLabel badge = new JLabel("JAVA 17 + SWING + JDBC + MYSQL 8");
        badge.setFont(UITheme.FONT_SMALL);
        badge.setForeground(new Color(147, 197, 253));
        badge.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel title = new JLabel("ShopSphere");
        title.setFont(new Font("Segoe UI", Font.BOLD, 34));
        title.setForeground(Color.WHITE);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel subtitle = new JLabel("<html><div style='text-align:center;'>E-Commerce Shopping Management System<br/>Browse products, manage your cart, and track orders securely.</div></html>");
        subtitle.setFont(UITheme.FONT_BODY);
        subtitle.setForeground(new Color(203, 213, 225));
        subtitle.setHorizontalAlignment(SwingConstants.CENTER);
        subtitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        JButton loginBtn = UITheme.createPrimaryButton("Sign In to Your Account");
        loginBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        loginBtn.setMaximumSize(new Dimension(280, 44));
        loginBtn.addActionListener(e -> cardLayout.show(mainContainer, CARD_LOGIN));

        JButton registerBtn = UITheme.createSecondaryButton("Create Customer Account");
        registerBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        registerBtn.setMaximumSize(new Dimension(280, 44));
        registerBtn.addActionListener(e -> {
            RegisterFrame registerFrame = new RegisterFrame(this);
            registerFrame.setVisible(true);
            setVisible(false);
        });

        center.add(Box.createVerticalGlue());
        center.add(badge);
        center.add(Box.createVerticalStrut(12));
        center.add(title);
        center.add(Box.createVerticalStrut(14));
        center.add(subtitle);
        center.add(Box.createVerticalStrut(36));
        center.add(loginBtn);
        center.add(Box.createVerticalStrut(12));
        center.add(registerBtn);
        center.add(Box.createVerticalGlue());

        panel.add(center, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildLoginPanel() {
        JPanel outer = new JPanel(new BorderLayout());
        outer.setBackground(UITheme.BG_LIGHT);
        outer.setBorder(new EmptyBorder(28, 36, 28, 36));

        JPanel card = UITheme.createCardPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("Sign In");
        title.setFont(UITheme.FONT_TITLE);
        title.setForeground(UITheme.TEXT_PRIMARY);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel desc = new JLabel("Enter your Customer or Admin credentials to continue.");
        desc.setFont(UITheme.FONT_SMALL);
        desc.setForeground(UITheme.TEXT_MUTED);
        desc.setAlignmentX(Component.LEFT_ALIGNMENT);

        emailField = UITheme.createTextField(24);
        emailField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        emailField.setAlignmentX(Component.LEFT_ALIGNMENT);

        passwordField = UITheme.createPasswordField(24);
        passwordField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        passwordField.setAlignmentX(Component.LEFT_ALIGNMENT);

        statusLabel = new JLabel(" ");
        statusLabel.setFont(UITheme.FONT_SMALL);
        statusLabel.setForeground(UITheme.DANGER);
        statusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton signInBtn = UITheme.createPrimaryButton("Login");
        signInBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        signInBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        signInBtn.addActionListener(e -> handleLogin());

        JPanel footerLinks = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        footerLinks.setOpaque(false);
        footerLinks.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton backBtn = UITheme.createSecondaryButton("Back");
        backBtn.addActionListener(e -> cardLayout.show(mainContainer, CARD_WELCOME));

        JButton registerBtn = UITheme.createSecondaryButton("Register New Account");
        registerBtn.addActionListener(e -> {
            RegisterFrame registerFrame = new RegisterFrame(this);
            registerFrame.setVisible(true);
            setVisible(false);
        });

        footerLinks.add(backBtn);
        footerLinks.add(registerBtn);

        card.add(title);
        card.add(Box.createVerticalStrut(4));
        card.add(desc);
        card.add(Box.createVerticalStrut(20));
        card.add(createFieldLabel("Email Address"));
        card.add(Box.createVerticalStrut(6));
        card.add(emailField);
        card.add(Box.createVerticalStrut(14));
        card.add(createFieldLabel("Password"));
        card.add(Box.createVerticalStrut(6));
        card.add(passwordField);
        card.add(Box.createVerticalStrut(10));
        card.add(statusLabel);
        card.add(Box.createVerticalStrut(10));
        card.add(signInBtn);
        card.add(Box.createVerticalStrut(16));
        card.add(footerLinks);

        outer.add(card, BorderLayout.CENTER);
        getRootPane().setDefaultButton(signInBtn);
        return outer;
    }

    private JLabel createFieldLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(UITheme.FONT_BODY_BOLD);
        label.setForeground(UITheme.TEXT_PRIMARY);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private void handleLogin() {
        String email = emailField.getText();
        String password = new String(passwordField.getPassword());
        statusLabel.setText(" ");

        try {
            User authenticatedUser = authService.login(email, password);
            dispose();
            if (authenticatedUser.isAdmin()) {
                new AdminDashboard(authenticatedUser).setVisible(true);
            } else {
                new CustomerDashboard(authenticatedUser).setVisible(true);
            }
        } catch (EcommerceException ex) {
            statusLabel.setText(ex.getMessage());
        }
    }
}
