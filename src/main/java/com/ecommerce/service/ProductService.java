package com.ecommerce.service;

import com.ecommerce.dao.CategoryDAO;
import com.ecommerce.dao.ProductDAO;
import com.ecommerce.exception.EcommerceException;
import com.ecommerce.exception.ResourceNotFoundException;
import com.ecommerce.model.Category;
import com.ecommerce.model.Product;

import java.sql.SQLException;
import java.util.List;

public class ProductService {

    private final ProductDAO productDAO;
    private final CategoryDAO categoryDAO;

    public ProductService() {
        this(new ProductDAO(), new CategoryDAO());
    }

    public ProductService(ProductDAO productDAO, CategoryDAO categoryDAO) {
        this.productDAO = productDAO;
        this.categoryDAO = categoryDAO;
    }

    public List<Product> getAvailableProducts() throws EcommerceException {
        try {
            return productDAO.findAllActive();
        } catch (SQLException e) {
            throw new EcommerceException("Could not load products: " + e.getMessage(), e);
        }
    }

    /**
     * Method overloading: search by keyword across all categories.
     */
    public List<Product> searchProducts(String keyword) throws EcommerceException {
        return searchProducts(keyword, null);
    }

    /**
     * Method overloading: search by keyword and optional category filter.
     */
    public List<Product> searchProducts(String keyword, Integer categoryId) throws EcommerceException {
        try {
            return productDAO.searchActive(keyword, categoryId);
        } catch (SQLException e) {
            throw new EcommerceException("Product search failed: " + e.getMessage(), e);
        }
    }

    public Product getProductById(int productId) throws EcommerceException {
        try {
            return productDAO.findById(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found (ID: " + productId + ")."));
        } catch (SQLException e) {
            throw new EcommerceException("Failed to load product details: " + e.getMessage(), e);
        }
    }

    public List<Category> getAllCategories() throws EcommerceException {
        try {
            return categoryDAO.findAll();
        } catch (SQLException e) {
            throw new EcommerceException("Could not load categories: " + e.getMessage(), e);
        }
    }
}
