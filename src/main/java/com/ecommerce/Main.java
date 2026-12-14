package com.ecommerce;

import com.ecommerce.exception.EcommerceException;
import com.ecommerce.model.User;
import com.ecommerce.service.AuthService;
import com.ecommerce.ui.LoginFrame;
import com.ecommerce.util.DBConnection;

import javax.swing.*;
import java.io.Console;
import java.util.Scanner;

/**
 * Application entry point.
 * - Default mode: launches the Java Swing desktop UI on the Event Dispatch Thread (EDT).
 * - CLI mode (--create-admin): safely provisions a local Admin account interactively
 *   without ever hardcoding admin passwords in source code.
 */
public class Main {

    public static void main(String[] args) {
        if (args.length > 0 && "--create-admin".equalsIgnoreCase(args[0])) {
            runAdminSetupCli();
            return;
        }

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
            }

            if (!DBConnection.testConnection()) {
                JOptionPane.showMessageDialog(
                        null,
                        "Could not connect to MySQL database 'ecommerce_shop'.

" +
                        "Please verify:
" +
                        "1. MySQL 8 is running and sql/schema.sql has been imported.
" +
                        "2. config.properties (copied from config.properties.example) or
" +
                        "   ECOMMERCE_DB_USER / ECOMMERCE_DB_PASSWORD env vars are configured.",
                        "Database Connection Error",
                        JOptionPane.ERROR_MESSAGE
                );
            }

            LoginFrame loginFrame = new LoginFrame();
            loginFrame.setVisible(true);
        });
    }

    private static void runAdminSetupCli() {
        System.out.println("=== Local Admin Account Provisioning ===");
        Scanner scanner = new Scanner(System.in);
        Console console = System.console();

        System.out.print("Admin Full Name: ");
        String fullName = scanner.nextLine().trim();

        System.out.print("Admin Email: ");
        String email = scanner.nextLine().trim();

        String password;
        if (console != null) {
            char[] pwdChars = console.readPassword("Admin Password (min 8 chars, letters + digits): ");
            password = pwdChars != null ? new String(pwdChars) : "";
        } else {
            System.out.print("Admin Password (min 8 chars, letters + digits): ");
            password = scanner.nextLine();
        }

        AuthService authService = new AuthService();
        try {
            User admin = authService.createAdminAccount(fullName, email, password);
            System.out.println("Admin account created successfully! ID: " + admin.getId() + ", Email: " + admin.getEmail());
        } catch (EcommerceException e) {
            System.err.println("Failed to create admin account: " + e.getMessage());
            System.exit(1);
        }
    }
}
