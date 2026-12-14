package com.ecommerce.ui;

import com.ecommerce.exception.EcommerceException;
import com.ecommerce.service.AuthService;
import com.ecommerce.util.UITheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Screen 3: Customer Registration screen with input validation and BCrypt password hashing.
 */
public class RegisterFrame extends JFrame {

    private final LoginFrame parentLoginFrame;
    private final AuthService authService;

    private JTextField fullNameField;
    private JTextField emailField;
    private JPasswordField passwordField;
    private JPasswordField confirmPasswordField;
    private JTextField phoneField;
    private JTextField addressField;
    private JLabel messageLabel;

    public RegisterFrame(LoginFrame parentLoginFrame) {
        this.parentLoginFrame = parentLoginFrame;
        this.authService = new AuthService();

        setTitle("Create Customer Account - ShopSphere");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(520, 620);
        setLocationRelativeTo(null);
        setResizable(false);

        initUI();
    }

    private void initUI() {
        JPanel outer = new JPanel(new BorderLayout());
        outer.setBackground(UITheme.BG_LIGHT);
        outer.setBorder(new EmptyBorder(24, 32, 24, 32));

        JPanel card = UITheme.createCardPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("Create Customer Account");
        title.setFont(UITheme.FONT_TITLE);
        title.setForeground(UITheme.TEXT_PRIMARY);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        fullNameField = UITheme.createTextField(24);
        emailField = UITheme.createTextField(24);
        passwordField = UITheme.createPasswordField(24);
        confirmPasswordField = UITheme.createPasswordField(24);
        phoneField = UITheme.createTextField(24);
        addressField = UITheme.createTextField(24);

        messageLabel = new JLabel(" ");
        messageLabel.setFont(UITheme.FONT_SMALL);
        messageLabel.setForeground(UITheme.DANGER);
        messageLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton registerBtn = UITheme.createPrimaryButton("Register Account");
        registerBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        registerBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        registerBtn.addActionListener(e -> handleRegister());

        JButton backToLoginBtn = UITheme.createSecondaryButton("Back to Login");
        backToLoginBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        backToLoginBtn.addActionListener(e -> returnToLogin());

        card.add(title);
        card.add(Box.createVerticalStrut(14));
        addField(card, "Full Name *", fullNameField);
        addField(card, "Email Address *", emailField);
        addField(card, "Password * (min 8 chars, letters + numbers)", passwordField);
        addField(card, "Confirm Password *", confirmPasswordField);
        addField(card, "Phone Number", phoneField);
        addField(card, "Default Shipping Address", addressField);

        card.add(messageLabel);
        card.add(Box.createVerticalStrut(8));
        card.add(registerBtn);
        card.add(Box.createVerticalStrut(10));
        card.add(backToLoginBtn);

        outer.add(card, BorderLayout.CENTER);
        add(outer);
    }

    private void addField(JPanel container, String labelText, JComponent field) {
        JLabel lbl = new JLabel(labelText);
        lbl.setFont(UITheme.FONT_BODY_BOLD);
        lbl.setForeground(UITheme.TEXT_PRIMARY);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);

        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);

        container.add(lbl);
        container.add(Box.createVerticalStrut(4));
        container.add(field);
        container.add(Box.createVerticalStrut(10));
    }

    private void handleRegister() {
        String password = new String(passwordField.getPassword());
        String confirm = new String(confirmPasswordField.getPassword());

        if (!password.equals(confirm)) {
            messageLabel.setForeground(UITheme.DANGER);
            messageLabel.setText("Passwords do not match.");
            return;
        }

        try {
            authService.registerCustomer(
                    fullNameField.getText(),
                    emailField.getText(),
                    password,
                    phoneField.getText(),
                    addressField.getText()
            );
            JOptionPane.showMessageDialog(
                    this,
                    "Registration successful! You can now sign in with your email and password.",
                    "Account Created",
                    JOptionPane.INFORMATION_MESSAGE
            );
            returnToLogin();
        } catch (EcommerceException ex) {
            messageLabel.setForeground(UITheme.DANGER);
            messageLabel.setText(ex.getMessage());
        }
    }

    private void returnToLogin() {
        dispose();
        parentLoginFrame.showLoginCard();
        parentLoginFrame.setVisible(true);
    }
}
