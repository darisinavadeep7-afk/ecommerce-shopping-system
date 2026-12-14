import fs from 'node:fs';
import path from 'node:path';
import { DatabaseSync } from 'node:sqlite';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
export const DEFAULT_DB_PATH = path.join(__dirname, 'data', 'shopsphere.db');

const SEED_CATEGORIES = [
  ['Electronics', 'Smartphones, laptops, audio gear, and everyday tech essentials.'],
  ['Clothing', 'Comfortable, durable casual and formal apparel for all seasons.'],
  ['Books', 'Programming, software architecture, and personal growth titles.'],
  ['Home Appliances', 'Energy-efficient kitchen and home utility appliances.'],
  ['Accessories', 'Backpacks, watches, wallets, and everyday carry essentials.'],
];

const SEED_PRODUCTS = [
  [1, 'Sony WH-1000XM5 Wireless Headphones', 'Industry-leading active noise cancellation, 30-hour battery life, multipoint Bluetooth.', 29990.00, 18, 'images/headphones.png', 1],
  [1, 'Logitech MX Master 3S Mouse', 'Ergonomic wireless mouse with 8K DPI sensor, quiet clicks, and MagSpeed scroll wheel.', 8995.00, 35, 'images/mouse.png', 1],
  [1, 'Keychron K2 Mechanical Keyboard', 'Compact 75% wireless mechanical keyboard with hot-swappable tactile brown switches.', 7499.00, 24, 'images/keyboard.png', 1],
  [1, 'Samsung 27-inch QHD IPS Monitor', '2560x1440 resolution, 75Hz refresh rate, USB-C connectivity, and eye-saver mode.', 21499.00, 12, 'images/monitor.png', 1],
  [2, 'Classic Oxford Cotton Shirt', 'Breathable 100% combed cotton slim-fit button-down shirt in navy blue.', 1899.00, 50, 'images/shirt.png', 1],
  [2, 'All-Weather Tech Fleece Hoodie', 'Lightweight thermal fleece zip hoodie with zippered side pockets.', 2799.00, 40, 'images/hoodie.png', 1],
  [2, 'Stretch Chino Trousers', 'Tailored straight-fit khaki chinos crafted with 2% elastane for daily comfort.', 2299.00, 32, 'images/chinos.png', 1],
  [3, 'Effective Java (3rd Edition)', "Joshua Bloch's definitive guide to 90 best practices for modern Java development.", 1250.00, 45, 'images/effective_java.png', 1],
  [3, 'Clean Code by Robert C. Martin', 'Practical handbook of agile software craftsmanship and maintainable code design.', 950.00, 60, 'images/clean_code.png', 1],
  [3, 'Designing Data-Intensive Applications', "Martin Kleppmann's deep dive into reliable, scalable, and maintainable data systems.", 1650.00, 28, 'images/ddia.png', 1],
  [4, 'Philips Digital Air Fryer 4.1L', 'Rapid Air technology for crispy frying with up to 90% less fat and 7 presets.', 7999.00, 15, 'images/airfryer.png', 1],
  [4, 'DeLonghi Espresso Coffee Maker', '15-bar pump pressure espresso machine with manual milk frother wand.', 14999.00, 10, 'images/espresso.png', 1],
  [4, 'Bosch 750W Smart Mixer Grinder', 'Heavy-duty copper motor with 3 stainless steel jars and overload protection.', 5499.00, 22, 'images/mixer.png', 1],
  [5, 'Samsonite 15.6-inch Laptop Backpack', 'Water-resistant ballistic nylon backpack with padded laptop compartment and USB port.', 3899.00, 30, 'images/backpack.png', 1],
  [5, 'Casio Edifice Chronograph Watch', 'Stainless steel case, 100m water resistance, and precision chronograph movement.', 9495.00, 14, 'images/watch.png', 1],
  [5, 'Minimalist RFID Leather Wallet', 'Full-grain vegetable-tanned leather bifold wallet with RFID-blocking lining.', 1299.00, 55, 'images/wallet.png', 1],
];

/**
 * Opens the SQLite database, initializes all 7 ShopSphere tables, and seeds initial catalog data.
 */
export function openDatabase(dbPath = process.env.SHOPSPHERE_DB_PATH || DEFAULT_DB_PATH) {
  if (dbPath !== ':memory:') {
    fs.mkdirSync(path.dirname(dbPath), { recursive: true });
  }

  const db = new DatabaseSync(dbPath);
  db.exec('PRAGMA foreign_keys = ON;');
  if (dbPath !== ':memory:') {
    db.exec('PRAGMA journal_mode = WAL;');
  }

  initSchema(db);
  seedIfEmpty(db);
  return db;
}

function initSchema(db) {
  db.exec(`
    CREATE TABLE IF NOT EXISTS users (
      user_id       INTEGER PRIMARY KEY AUTOINCREMENT,
      full_name     TEXT NOT NULL,
      email         TEXT NOT NULL UNIQUE,
      password_hash TEXT NOT NULL,
      phone         TEXT NULL,
      address       TEXT NULL,
      role          TEXT NOT NULL DEFAULT 'CUSTOMER' CHECK (role IN ('CUSTOMER', 'ADMIN')),
      is_active     INTEGER NOT NULL DEFAULT 1,
      created_at    TEXT NOT NULL DEFAULT (datetime('now'))
    );
    CREATE INDEX IF NOT EXISTS idx_users_role ON users(role);

    CREATE TABLE IF NOT EXISTS categories (
      category_id   INTEGER PRIMARY KEY AUTOINCREMENT,
      name          TEXT NOT NULL UNIQUE,
      description   TEXT NULL,
      created_at    TEXT NOT NULL DEFAULT (datetime('now'))
    );

    CREATE TABLE IF NOT EXISTS products (
      product_id     INTEGER PRIMARY KEY AUTOINCREMENT,
      category_id    INTEGER NOT NULL REFERENCES categories(category_id) ON UPDATE CASCADE ON DELETE RESTRICT,
      name           TEXT NOT NULL,
      description    TEXT NULL,
      price          REAL NOT NULL CHECK (price >= 0),
      stock_quantity INTEGER NOT NULL DEFAULT 0 CHECK (stock_quantity >= 0),
      image_path     TEXT NULL,
      is_active      INTEGER NOT NULL DEFAULT 1,
      created_at     TEXT NOT NULL DEFAULT (datetime('now')),
      updated_at     TEXT NOT NULL DEFAULT (datetime('now'))
    );
    CREATE INDEX IF NOT EXISTS idx_products_category ON products(category_id);
    CREATE INDEX IF NOT EXISTS idx_products_name ON products(name);
    CREATE INDEX IF NOT EXISTS idx_products_active ON products(is_active);

    CREATE TABLE IF NOT EXISTS cart (
      cart_id    INTEGER PRIMARY KEY AUTOINCREMENT,
      user_id    INTEGER NOT NULL UNIQUE REFERENCES users(user_id) ON DELETE CASCADE,
      created_at TEXT NOT NULL DEFAULT (datetime('now')),
      updated_at TEXT NOT NULL DEFAULT (datetime('now'))
    );

    CREATE TABLE IF NOT EXISTS cart_items (
      cart_item_id INTEGER PRIMARY KEY AUTOINCREMENT,
      cart_id      INTEGER NOT NULL REFERENCES cart(cart_id) ON DELETE CASCADE,
      product_id   INTEGER NOT NULL REFERENCES products(product_id) ON DELETE RESTRICT,
      quantity     INTEGER NOT NULL CHECK (quantity > 0),
      created_at   TEXT NOT NULL DEFAULT (datetime('now')),
      UNIQUE (cart_id, product_id)
    );
    CREATE INDEX IF NOT EXISTS idx_cart_items_cart ON cart_items(cart_id);

    CREATE TABLE IF NOT EXISTS orders (
      order_id         INTEGER PRIMARY KEY AUTOINCREMENT,
      user_id          INTEGER NOT NULL REFERENCES users(user_id) ON DELETE RESTRICT,
      total_amount     REAL NOT NULL CHECK (total_amount >= 0),
      status           TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'CONFIRMED', 'SHIPPED', 'DELIVERED', 'CANCELLED')),
      shipping_address TEXT NOT NULL,
      payment_method   TEXT NOT NULL DEFAULT 'CARD',
      created_at       TEXT NOT NULL DEFAULT (datetime('now')),
      updated_at       TEXT NOT NULL DEFAULT (datetime('now'))
    );
    CREATE INDEX IF NOT EXISTS idx_orders_user ON orders(user_id);
    CREATE INDEX IF NOT EXISTS idx_orders_status ON orders(status);
    CREATE INDEX IF NOT EXISTS idx_orders_created_at ON orders(created_at);

    CREATE TABLE IF NOT EXISTS order_items (
      order_item_id INTEGER PRIMARY KEY AUTOINCREMENT,
      order_id      INTEGER NOT NULL REFERENCES orders(order_id) ON DELETE CASCADE,
      product_id    INTEGER NOT NULL REFERENCES products(product_id) ON DELETE RESTRICT,
      quantity      INTEGER NOT NULL CHECK (quantity > 0),
      unit_price    REAL NOT NULL CHECK (unit_price >= 0),
      subtotal      REAL NOT NULL CHECK (subtotal >= 0),
      created_at    TEXT NOT NULL DEFAULT (datetime('now'))
    );
    CREATE INDEX IF NOT EXISTS idx_order_items_order ON order_items(order_id);
  `);
}

function seedIfEmpty(db) {
  const { count } = db.prepare('SELECT COUNT(*) AS count FROM categories').get();
  if (count > 0) return;

  withTransaction(db, () => {
    const insertCat = db.prepare('INSERT INTO categories (name, description) VALUES (?, ?)');
    for (const [name, description] of SEED_CATEGORIES) {
      insertCat.run(name, description);
    }

    const insertProd = db.prepare(
      `INSERT INTO products (category_id, name, description, price, stock_quantity, image_path, is_active)
       VALUES (?, ?, ?, ?, ?, ?, ?)`
    );
    for (const row of SEED_PRODUCTS) {
      insertProd.run(...row);
    }
  });
}

/**
 * Executes fn inside an immediate write transaction, rolling back on error.
 */
export function withTransaction(db, fn) {
  db.exec('BEGIN IMMEDIATE');
  try {
    const result = fn();
    db.exec('COMMIT');
    return result;
  } catch (err) {
    try {
      db.exec('ROLLBACK');
    } catch {
      // Ignore rollback errors if connection already closed
    }
    throw err;
  }
}
