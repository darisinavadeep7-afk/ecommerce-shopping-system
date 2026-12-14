package com.ecommerce.ui;

import com.ecommerce.exception.EcommerceException;
import com.ecommerce.model.Category;
import com.ecommerce.model.Product;
import com.ecommerce.model.User;
import com.ecommerce.service.CartService;
import com.ecommerce.service.ProductService;
import com.ecommerce.util.UITheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;

/**
 * Screens 5, 6 & 7:
 *  - Product Catalogue (card grid)
 *  - Product Search & Category Filter bar
 *  - Product Details JDialog
 */
public class ProductPanel extends JPanel {

    private final User currentUser;
    private final ProductService productService;
    private final CartService cartService;
    private final Runnable onCartUpdated;

    private JTextField searchField;
    private JComboBox<CategoryItem> categoryCombo;
    private JPanel gridPanel;
    private JLabel countLabel;

    public ProductPanel(User currentUser, ProductService productService,
                        CartService cartService, Runnable onCartUpdated) {
        this.currentUser = currentUser;
        this.productService = productService;
        this.cartService = cartService;
        this.onCartUpdated = onCartUpdated;

        setLayout(new BorderLayout(0, 16));
        setBackground(UITheme.BG_LIGHT);
        setBorder(new EmptyBorder(24, 24, 24, 24));

        add(buildHeaderAndSearchBar(), BorderLayout.NORTH);

        gridPanel = new JPanel(new GridLayout(0, 3, 16, 16));
        gridPanel.setBackground(UITheme.BG_LIGHT);

        JPanel gridWrapper = new JPanel(new BorderLayout());
        gridWrapper.setBackground(UITheme.BG_LIGHT);
        gridWrapper.add(gridPanel, BorderLayout.NORTH);

        JScrollPane scrollPane = new JScrollPane(gridWrapper);
        scrollPane.setBorder(null);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        add(scrollPane, BorderLayout.CENTER);

        loadCategories();
        loadProductsAsync();
    }

    private JPanel buildHeaderAndSearchBar() {
        JPanel top = new JPanel(new BorderLayout(0, 12));
        top.setOpaque(false);

        JPanel titleRow = new JPanel(new BorderLayout());
        titleRow.setOpaque(false);
        JLabel title = new JLabel("Product Catalogue");
        title.setFont(UITheme.FONT_TITLE);
        title.setForeground(UITheme.TEXT_PRIMARY);

        countLabel = new JLabel("Loading products...");
        countLabel.setFont(UITheme.FONT_SMALL);
        countLabel.setForeground(UITheme.TEXT_MUTED);

        titleRow.add(title, BorderLayout.WEST);
        titleRow.add(countLabel, BorderLayout.EAST);

        JPanel searchRow = new JPanel(new BorderLayout(10, 0));
        searchRow.setOpaque(false);

        searchField = UITheme.createTextField(25);
        searchField.setToolTipText("Search by product name or description...");
        searchField.addActionListener(e -> loadProductsAsync());

        categoryCombo = new JComboBox<>();
        categoryCombo.setFont(UITheme.FONT_BODY);
        categoryCombo.setPreferredSize(new Dimension(200, 38));
        categoryCombo.addActionListener(e -> loadProductsAsync());

        JButton searchBtn = UITheme.createPrimaryButton("Search");
        searchBtn.addActionListener(e -> loadProductsAsync());

        JButton resetBtn = UITheme.createSecondaryButton("Reset");
        resetBtn.addActionListener(e -> {
            searchField.setText("");
            if (categoryCombo.getItemCount() > 0) {
                categoryCombo.setSelectedIndex(0);
            }
            loadProductsAsync();
        });

        JPanel rightControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightControls.setOpaque(false);
        rightControls.add(categoryCombo);
        rightControls.add(searchBtn);
        rightControls.add(resetBtn);

        searchRow.add(searchField, BorderLayout.CENTER);
        searchRow.add(rightControls, BorderLayout.EAST);

        top.add(titleRow, BorderLayout.NORTH);
        top.add(searchRow, BorderLayout.SOUTH);
        return top;
    }

    private void loadCategories() {
        categoryCombo.removeAllItems();
        categoryCombo.addItem(new CategoryItem(null, "All Categories"));
        try {
            for (Category c : productService.getAllCategories()) {
                categoryCombo.addItem(new CategoryItem(c.getId(), c.getName()));
            }
        } catch (EcommerceException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public void loadProductsAsync() {
        String keyword = searchField.getText();
        CategoryItem selectedCat = (CategoryItem) categoryCombo.getSelectedItem();
        Integer categoryId = selectedCat != null ? selectedCat.id : null;

        new SwingWorker<List<Product>, Void>() {
            @Override
            protected List<Product> doInBackground() throws Exception {
                return productService.searchProducts(keyword, categoryId);
            }

            @Override
            protected void done() {
                try {
                    renderProducts(get());
                } catch (Exception ex) {
                    countLabel.setText("Error loading products.");
                    JOptionPane.showMessageDialog(ProductPanel.this,
                            "Could not load products: " + ex.getMessage(),
                            "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void renderProducts(List<Product> products) {
        gridPanel.removeAll();
        countLabel.setText(products.size() + " product(s) found");

        if (products.isEmpty()) {
            JLabel empty = new JLabel("No products match your search criteria.");
            empty.setFont(UITheme.FONT_SUBTITLE);
            empty.setForeground(UITheme.TEXT_MUTED);
            gridPanel.add(empty);
        } else {
            for (Product product : products) {
                gridPanel.add(createProductCard(product));
            }
        }
        gridPanel.revalidate();
        gridPanel.repaint();
    }

    private JPanel createProductCard(Product product) {
        JPanel card = UITheme.createCardPanel();
        card.setLayout(new BorderLayout(0, 10));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);

        JLabel catBadge = new JLabel(product.getCategoryName() != null ? product.getCategoryName() : "General");
        catBadge.setFont(UITheme.FONT_SMALL);
        catBadge.setForeground(UITheme.PRIMARY);

        JLabel stockBadge = new JLabel(product.getStockQuantity() > 0
                ? "In Stock (" + product.getStockQuantity() + ")"
                : "Out of Stock");
        stockBadge.setFont(UITheme.FONT_SMALL);
        stockBadge.setForeground(product.getStockQuantity() > 0 ? UITheme.SUCCESS : UITheme.DANGER);

        header.add(catBadge, BorderLayout.WEST);
        header.add(stockBadge, BorderLayout.EAST);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        JLabel nameLabel = new JLabel("<html><b>" + product.getName() + "</b></html>");
        nameLabel.setFont(UITheme.FONT_SUBTITLE);
        nameLabel.setForeground(UITheme.TEXT_PRIMARY);

        String shortDesc = product.getDescription() != null && product.getDescription().length() > 75
                ? product.getDescription().substring(0, 72) + "..."
                : (product.getDescription() != null ? product.getDescription() : "");
        JLabel descLabel = new JLabel("<html><div style='color:#64748b;'>" + shortDesc + "</div></html>");
        descLabel.setFont(UITheme.FONT_SMALL);

        JLabel priceLabel = new JLabel(String.format("Rs. %.2f", product.getPrice()));
        priceLabel.setFont(new Font("Segoe UI", Font.BOLD, 18));
        priceLabel.setForeground(UITheme.TEXT_PRIMARY);

        body.add(nameLabel);
        body.add(Box.createVerticalStrut(6));
        body.add(descLabel);
        body.add(Box.createVerticalStrut(10));
        body.add(priceLabel);

        JPanel actions = new JPanel(new GridLayout(1, 2, 8, 0));
        actions.setOpaque(false);

        JButton detailsBtn = UITheme.createSecondaryButton("Details");
        detailsBtn.addActionListener(e -> showProductDetailsDialog(product));

        JButton addCartBtn = UITheme.createPrimaryButton("Add to Cart");
        addCartBtn.setEnabled(product.getStockQuantity() > 0);
        addCartBtn.addActionListener(e -> addToCart(product, 1));

        actions.add(detailsBtn);
        actions.add(addCartBtn);

        card.add(header, BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        card.add(actions, BorderLayout.SOUTH);
        return card;
    }

    /**
     * Screen 7: Product Details Dialog
     */
    private void showProductDetailsDialog(Product product) {
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this),
                "Product Details", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(460, 360);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel();
        panel.setBackground(Color.WHITE);
        panel.setBorder(new EmptyBorder(24, 24, 24, 24));
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        JLabel cat = new JLabel(product.getCategoryName());
        cat.setFont(UITheme.FONT_SMALL);
        cat.setForeground(UITheme.PRIMARY);

        JLabel name = new JLabel("<html><h2>" + product.getName() + "</h2></html>");
        name.setForeground(UITheme.TEXT_PRIMARY);

        JLabel price = new JLabel(String.format("Price: Rs. %.2f", product.getPrice()));
        price.setFont(UITheme.FONT_SUBTITLE);

        JLabel stock = new JLabel("Available Stock: " + product.getStockQuantity());
        stock.setFont(UITheme.FONT_BODY);
        stock.setForeground(product.getStockQuantity() > 0 ? UITheme.SUCCESS : UITheme.DANGER);

        JTextArea desc = new JTextArea(product.getDescription());
        desc.setFont(UITheme.FONT_BODY);
        desc.setLineWrap(true);
        desc.setWrapStyleWord(true);
        desc.setEditable(false);
        desc.setOpaque(false);

        JPanel qtyRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        qtyRow.setOpaque(false);
        qtyRow.add(new JLabel("Quantity:"));
        int maxQty = Math.max(1, product.getStockQuantity());
        JSpinner qtySpinner = new JSpinner(new SpinnerNumberModel(1, 1, maxQty, 1));
        qtyRow.add(qtySpinner);

        JButton addBtn = UITheme.createPrimaryButton("Add to Cart");
        addBtn.setEnabled(product.getStockQuantity() > 0);
        addBtn.addActionListener(e -> {
            int qty = (Integer) qtySpinner.getValue();
            addToCart(product, qty);
            dialog.dispose();
        });
        qtyRow.add(addBtn);

        panel.add(cat);
        panel.add(name);
        panel.add(Box.createVerticalStrut(6));
        panel.add(price);
        panel.add(Box.createVerticalStrut(4));
        panel.add(stock);
        panel.add(Box.createVerticalStrut(12));
        panel.add(desc);
        panel.add(Box.createVerticalGlue());
        panel.add(qtyRow);

        dialog.add(panel);
        dialog.setVisible(true);
    }

    private void addToCart(Product product, int quantity) {
        try {
            cartService.addToCart(currentUser, product.getId(), quantity);
            onCartUpdated.run();
            JOptionPane.showMessageDialog(this,
                    "Added " + quantity + " x '" + product.getName() + "' to your cart.",
                    "Added to Cart", JOptionPane.INFORMATION_MESSAGE);
        } catch (EcommerceException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Cart Error", JOptionPane.WARNING_MESSAGE);
        }
    }

    private static class CategoryItem {
        final Integer id;
        final String name;

        CategoryItem(Integer id, String name) {
            this.id = id;
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }
}
