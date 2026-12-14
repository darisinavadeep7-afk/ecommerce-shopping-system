-- ============================================================================
-- E-Commerce Shopping Management System - MySQL 8 Database Schema & Seed Data
-- Database: ecommerce_shop
-- ============================================================================

CREATE DATABASE IF NOT EXISTS ecommerce_shop
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE ecommerce_shop;

-- Drop tables in reverse dependency order for clean re-initialization
DROP TABLE IF EXISTS order_items;
DROP TABLE IF EXISTS orders;
DROP TABLE IF EXISTS cart_items;
DROP TABLE IF EXISTS cart;
DROP TABLE IF EXISTS products;
DROP TABLE IF EXISTS categories;
DROP TABLE IF EXISTS users;

-- ----------------------------------------------------------------------------
-- 1. users
-- ----------------------------------------------------------------------------
CREATE TABLE users (
    user_id       INT AUTO_INCREMENT PRIMARY KEY,
    full_name     VARCHAR(100) NOT NULL,
    email         VARCHAR(150) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    phone         VARCHAR(20)  NULL,
    address       VARCHAR(255) NULL,
    role          ENUM('CUSTOMER', 'ADMIN') NOT NULL DEFAULT 'CUSTOMER',
    is_active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_users_email UNIQUE (email)
) ENGINE=InnoDB;

CREATE INDEX idx_users_role ON users(role);

-- ----------------------------------------------------------------------------
-- 2. categories
-- ----------------------------------------------------------------------------
CREATE TABLE categories (
    category_id   INT AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(80)  NOT NULL,
    description   VARCHAR(255) NULL,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_categories_name UNIQUE (name)
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- 3. products
-- ----------------------------------------------------------------------------
CREATE TABLE products (
    product_id     INT AUTO_INCREMENT PRIMARY KEY,
    category_id    INT            NOT NULL,
    name           VARCHAR(150)   NOT NULL,
    description    TEXT           NULL,
    price          DECIMAL(10, 2) NOT NULL,
    stock_quantity INT            NOT NULL DEFAULT 0,
    image_path     VARCHAR(255)   NULL,
    is_active      BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_products_category
        FOREIGN KEY (category_id) REFERENCES categories(category_id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT,
    CONSTRAINT chk_products_price CHECK (price >= 0.00),
    CONSTRAINT chk_products_stock CHECK (stock_quantity >= 0)
) ENGINE=InnoDB;

CREATE INDEX idx_products_category ON products(category_id);
CREATE INDEX idx_products_name ON products(name);
CREATE INDEX idx_products_active ON products(is_active);

-- ----------------------------------------------------------------------------
-- 4. cart
-- ----------------------------------------------------------------------------
CREATE TABLE cart (
    cart_id    INT AUTO_INCREMENT PRIMARY KEY,
    user_id    INT       NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_cart_user UNIQUE (user_id),
    CONSTRAINT fk_cart_user
        FOREIGN KEY (user_id) REFERENCES users(user_id)
        ON DELETE CASCADE
) ENGINE=InnoDB;

-- ----------------------------------------------------------------------------
-- 5. cart_items
-- ----------------------------------------------------------------------------
CREATE TABLE cart_items (
    cart_item_id INT AUTO_INCREMENT PRIMARY KEY,
    cart_id      INT       NOT NULL,
    product_id   INT       NOT NULL,
    quantity     INT       NOT NULL,
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_cart_product UNIQUE (cart_id, product_id),
    CONSTRAINT fk_cart_items_cart
        FOREIGN KEY (cart_id) REFERENCES cart(cart_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_cart_items_product
        FOREIGN KEY (product_id) REFERENCES products(product_id)
        ON DELETE RESTRICT,
    CONSTRAINT chk_cart_items_qty CHECK (quantity > 0)
) ENGINE=InnoDB;

CREATE INDEX idx_cart_items_cart ON cart_items(cart_id);

-- ----------------------------------------------------------------------------
-- 6. orders
-- ----------------------------------------------------------------------------
CREATE TABLE orders (
    order_id         INT AUTO_INCREMENT PRIMARY KEY,
    user_id          INT            NOT NULL,
    total_amount     DECIMAL(12, 2) NOT NULL,
    status           ENUM('PENDING', 'CONFIRMED', 'SHIPPED', 'DELIVERED', 'CANCELLED') NOT NULL DEFAULT 'PENDING',
    shipping_address VARCHAR(255)   NOT NULL,
    payment_method   VARCHAR(50)    NOT NULL DEFAULT 'CARD',
    created_at       TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_orders_user
        FOREIGN KEY (user_id) REFERENCES users(user_id)
        ON DELETE RESTRICT,
    CONSTRAINT chk_orders_total CHECK (total_amount >= 0.00)
) ENGINE=InnoDB;

CREATE INDEX idx_orders_user ON orders(user_id);
CREATE INDEX idx_orders_status ON orders(status);
CREATE INDEX idx_orders_created_at ON orders(created_at);

-- ----------------------------------------------------------------------------
-- 7. order_items
-- ----------------------------------------------------------------------------
CREATE TABLE order_items (
    order_item_id INT AUTO_INCREMENT PRIMARY KEY,
    order_id      INT            NOT NULL,
    product_id    INT            NOT NULL,
    quantity      INT            NOT NULL,
    unit_price    DECIMAL(10, 2) NOT NULL,
    subtotal      DECIMAL(12, 2) NOT NULL,
    created_at    TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_order_items_order
        FOREIGN KEY (order_id) REFERENCES orders(order_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_order_items_product
        FOREIGN KEY (product_id) REFERENCES products(product_id)
        ON DELETE RESTRICT,
    CONSTRAINT chk_order_items_qty CHECK (quantity > 0),
    CONSTRAINT chk_order_items_price CHECK (unit_price >= 0.00),
    CONSTRAINT chk_order_items_subtotal CHECK (subtotal >= 0.00)
) ENGINE=InnoDB;

CREATE INDEX idx_order_items_order ON order_items(order_id);

-- ============================================================================
-- SEED DATA: Categories (5) and Products (16)
-- Note: Admin accounts are NEVER seeded with hardcoded passwords.
-- Create a local admin securely via CLI:
--   mvn exec:java -Dexec.args="--create-admin"
-- ============================================================================

INSERT INTO categories (name, description) VALUES
('Electronics', 'Smartphones, laptops, audio gear, and everyday tech essentials.'),
('Clothing', 'Comfortable, durable casual and formal apparel for all seasons.'),
('Books', 'Programming, software architecture, and personal growth titles.'),
('Home Appliances', 'Energy-efficient kitchen and home utility appliances.'),
('Accessories', 'Backpacks, watches, wallets, and everyday carry essentials.');

INSERT INTO products (category_id, name, description, price, stock_quantity, image_path, is_active) VALUES
-- Electronics (category_id = 1)
(1, 'Sony WH-1000XM5 Wireless Headphones', 'Industry-leading active noise cancellation, 30-hour battery life, multipoint Bluetooth.', 29990.00, 18, 'images/headphones.png', TRUE),
(1, 'Logitech MX Master 3S Mouse', 'Ergonomic wireless mouse with 8K DPI sensor, quiet clicks, and MagSpeed scroll wheel.', 8995.00, 35, 'images/mouse.png', TRUE),
(1, 'Keychron K2 Mechanical Keyboard', 'Compact 75% wireless mechanical keyboard with hot-swappable tactile brown switches.', 7499.00, 24, 'images/keyboard.png', TRUE),
(1, 'Samsung 27-inch QHD IPS Monitor', '2560x1440 resolution, 75Hz refresh rate, USB-C connectivity, and eye-saver mode.', 21499.00, 12, 'images/monitor.png', TRUE),

-- Clothing (category_id = 2)
(2, 'Classic Oxford Cotton Shirt', 'Breathable 100% combed cotton slim-fit button-down shirt in navy blue.', 1899.00, 50, 'images/shirt.png', TRUE),
(2, 'All-Weather Tech Fleece Hoodie', 'Lightweight thermal fleece zip hoodie with zippered side pockets.', 2799.00, 40, 'images/hoodie.png', TRUE),
(2, 'Stretch Chino Trousers', 'Tailored straight-fit khaki chinos crafted with 2% elastane for daily comfort.', 2299.00, 32, 'images/chinos.png', TRUE),

-- Books (category_id = 3)
(3, 'Effective Java (3rd Edition)', 'Joshua Bloch''s definitive guide to 90 best practices for modern Java development.', 1250.00, 45, 'images/effective_java.png', TRUE),
(3, 'Clean Code by Robert C. Martin', 'Practical handbook of agile software craftsmanship and maintainable code design.', 950.00, 60, 'images/clean_code.png', TRUE),
(3, 'Designing Data-Intensive Applications', 'Martin Kleppmann''s deep dive into reliable, scalable, and maintainable data systems.', 1650.00, 28, 'images/ddia.png', TRUE),

-- Home Appliances (category_id = 4)
(4, 'Philips Digital Air Fryer 4.1L', 'Rapid Air technology for crispy frying with up to 90% less fat and 7 presets.', 7999.00, 15, 'images/airfryer.png', TRUE),
(4, 'DeLonghi Espresso Coffee Maker', '15-bar pump pressure espresso machine with manual milk frother wand.', 14999.00, 10, 'images/espresso.png', TRUE),
(4, 'Bosch 750W Smart Mixer Grinder', 'Heavy-duty copper motor with 3 stainless steel jars and overload protection.', 5499.00, 22, 'images/mixer.png', TRUE),

-- Accessories (category_id = 5)
(5, 'Samsonite 15.6-inch Laptop Backpack', 'Water-resistant ballistic nylon backpack with padded laptop compartment and USB port.', 3899.00, 30, 'images/backpack.png', TRUE),
(5, 'Casio Edifice Chronograph Watch', 'Stainless steel case, 100m water resistance, and precision chronograph movement.', 9495.00, 14, 'images/watch.png', TRUE),
(5, 'Minimalist RFID Leather Wallet', 'Full-grain vegetable-tanned leather bifold wallet with RFID-blocking lining.', 1299.00, 55, 'images/wallet.png', TRUE);
