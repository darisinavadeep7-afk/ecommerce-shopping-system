package com.ecommerce.util;

import com.ecommerce.model.Order;
import com.ecommerce.model.OrderItem;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.format.DateTimeFormatter;

/**
 * Demonstrates Java NIO File Handling and Date/Time API by exporting formatted order receipts.
 */
public final class ReceiptExporter {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private ReceiptExporter() {
    }

    public static Path exportReceipt(Order order) throws IOException {
        Path dir = Paths.get("receipts");
        Files.createDirectories(dir);

        Path receiptPath = dir.resolve("order_" + order.getId() + "_receipt.txt");
        StringBuilder sb = new StringBuilder();
        sb.append("=====================================================
");
        sb.append("          E-COMMERCE SHOPPING MANAGEMENT SYSTEM      
");
        sb.append("                    ORDER RECEIPT                    
");
        sb.append("=====================================================
");
        sb.append(String.format("Order ID        : #%d%n", order.getId()));
        sb.append(String.format("Order Date      : %s%n",
                order.getCreatedAt() != null ? order.getCreatedAt().format(FORMATTER) : "N/A"));
        sb.append(String.format("Status          : %s%n", order.getStatus()));
        sb.append(String.format("Payment Method  : %s%n", order.getPaymentMethod()));
        sb.append(String.format("Shipping Address: %s%n", order.getShippingAddress()));
        sb.append("-----------------------------------------------------
");
        sb.append(String.format("%-28s %5s %10s %10s%n", "Product", "Qty", "Price", "Subtotal"));
        sb.append("-----------------------------------------------------
");
        for (OrderItem item : order.getItems()) {
            String name = item.getProductName() != null ? item.getProductName() : ("Product #" + item.getProductId());
            if (name.length() > 27) {
                name = name.substring(0, 24) + "...";
            }
            sb.append(String.format("%-28s %5d %10.2f %10.2f%n",
                    name, item.getQuantity(), item.getUnitPrice(), item.getSubtotal()));
        }
        sb.append("-----------------------------------------------------
");
        sb.append(String.format("GRAND TOTAL     : Rs. %.2f%n", order.getTotalAmount()));
        sb.append("=====================================================
");
        sb.append("Thank you for shopping with us!
");

        Files.writeString(receiptPath, sb.toString(), StandardCharsets.UTF_8);
        return receiptPath;
    }
}
