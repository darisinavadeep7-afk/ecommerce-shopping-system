import express from 'express';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { withTransaction } from './db.js';
import { formatOrderReceipt } from './receipt.js';
import {
  HttpError,
  getOrCreateSessionSecret,
  hashPassword,
  parseCookies,
  requireNonBlank,
  sanitizeUser,
  signSessionToken,
  validateEmail,
  validatePassword,
  validatePhone,
  validatePrice,
  validateStock,
  verifyPassword,
  verifySessionToken,
} from './security.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const SESSION_COOKIE = 'shopsphere_session';
const SESSION_TTL_MS = 7 * 24 * 60 * 60 * 1000;
const LOW_STOCK_THRESHOLD = 10;
const VALID_ORDER_STATUSES = new Set(['PENDING', 'CONFIRMED', 'SHIPPED', 'DELIVERED', 'CANCELLED']);
const VALID_PAYMENT_METHODS = new Set(['CARD', 'UPI', 'NET_BANKING', 'COD']);

const round2 = (n) => Math.round(Number(n) * 100) / 100;

export function createApp({ db, sessionSecret = getOrCreateSessionSecret(), distDir = path.resolve(__dirname, '../dist') }) {
  const app = express();
  app.use(express.json({ limit: '1mb' }));

  // Attach authenticated user from signed HttpOnly cookie if valid
  app.use((req, _res, next) => {
    const cookies = parseCookies(req.headers.cookie);
    const token = cookies[SESSION_COOKIE];
    const payload = verifySessionToken(token, sessionSecret);
    if (payload) {
      const row = db
        .prepare('SELECT user_id, full_name, email, phone, address, role, is_active, created_at FROM users WHERE user_id = ?')
        .get(payload.userId);
      if (row && row.is_active) {
        req.user = sanitizeUser(row);
      }
    }
    next();
  });

  function setSessionCookie(res, userId) {
    const token = signSessionToken({ userId, exp: Date.now() + SESSION_TTL_MS }, sessionSecret);
    res.cookie(SESSION_COOKIE, token, {
      httpOnly: true,
      sameSite: 'lax',
      path: '/',
      maxAge: SESSION_TTL_MS,
    });
  }

  function requireAuth(req, _res, next) {
    if (!req.user) {
      return next(new HttpError(401, 'Authentication required. Please sign in.', 'UNAUTHORIZED'));
    }
    next();
  }

  function requireCustomer(req, res, next) {
    requireAuth(req, res, (err) => {
      if (err) return next(err);
      if (req.user.role !== 'CUSTOMER') {
        return next(new HttpError(403, 'Customer account required for shopping cart and checkout.', 'FORBIDDEN'));
      }
      next();
    });
  }

  function requireAdmin(req, res, next) {
    requireAuth(req, res, (err) => {
      if (err) return next(err);
      if (req.user.role !== 'ADMIN') {
        return next(new HttpError(403, 'Access denied: Administrator privileges are required.', 'FORBIDDEN'));
      }
      next();
    });
  }

  // ---- Health ----
  app.get('/api/health', (_req, res) => {
    res.json({ ok: true, service: 'ShopSphere API' });
  });

  // ---- Auth ----
  app.get('/api/auth/bootstrap-status', (_req, res) => {
    const { count } = db.prepare("SELECT COUNT(*) AS count FROM users WHERE role = 'ADMIN'").get();
    res.json({ hasAdmin: count > 0 });
  });

  app.post('/api/auth/bootstrap-admin', (req, res) => {
    const fullName = requireNonBlank(req.body?.fullName, 'Full name', 100);
    const email = validateEmail(req.body?.email);
    const password = validatePassword(req.body?.password);

    const created = withTransaction(db, () => {
      const { count } = db.prepare("SELECT COUNT(*) AS count FROM users WHERE role = 'ADMIN'").get();
      if (count > 0) {
        throw new HttpError(403, 'An administrator account already exists. Please sign in or use the CLI tool.', 'ADMIN_EXISTS');
      }
      const existing = db.prepare('SELECT user_id FROM users WHERE email = ?').get(email);
      if (existing) {
        throw new HttpError(409, `An account with email '${email}' already exists.`, 'EMAIL_EXISTS');
      }
      const info = db
        .prepare(
          `INSERT INTO users (full_name, email, password_hash, address, role, is_active)
           VALUES (?, ?, ?, 'Headquarters', 'ADMIN', 1)`
        )
        .run(fullName, email, hashPassword(password));
      return db
        .prepare('SELECT user_id, full_name, email, phone, address, role, is_active, created_at FROM users WHERE user_id = ?')
        .get(info.lastInsertRowid);
    });

    const user = sanitizeUser(created);
    setSessionCookie(res, user.id);
    res.status(201).json({ user });
  });

  app.post('/api/auth/register', (req, res) => {
    const fullName = requireNonBlank(req.body?.fullName, 'Full name', 100);
    const email = validateEmail(req.body?.email);
    const password = validatePassword(req.body?.password);
    const phone = validatePhone(req.body?.phone);
    const address = req.body?.address ? requireNonBlank(String(req.body.address), 'Address', 255) : null;

    const existing = db.prepare('SELECT user_id FROM users WHERE email = ?').get(email);
    if (existing) {
      throw new HttpError(409, `An account with email '${email}' already exists.`, 'EMAIL_EXISTS');
    }

    const info = db
      .prepare(
        `INSERT INTO users (full_name, email, password_hash, phone, address, role, is_active)
         VALUES (?, ?, ?, ?, ?, 'CUSTOMER', 1)`
      )
      .run(fullName, email, hashPassword(password), phone, address);

    const row = db
      .prepare('SELECT user_id, full_name, email, phone, address, role, is_active, created_at FROM users WHERE user_id = ?')
      .get(info.lastInsertRowid);

    const user = sanitizeUser(row);
    setSessionCookie(res, user.id);
    res.status(201).json({ user });
  });

  app.post('/api/auth/login', (req, res) => {
    const email = validateEmail(req.body?.email);
    const password = requireNonBlank(req.body?.password, 'Password', 128);

    const row = db
      .prepare('SELECT user_id, full_name, email, password_hash, phone, address, role, is_active, created_at FROM users WHERE email = ?')
      .get(email);

    if (!row || !verifyPassword(password, row.password_hash)) {
      throw new HttpError(401, 'Invalid email or password.', 'INVALID_CREDENTIALS');
    }
    if (!row.is_active) {
      throw new HttpError(403, 'This account has been deactivated. Please contact support.', 'ACCOUNT_DISABLED');
    }

    const user = sanitizeUser(row);
    setSessionCookie(res, user.id);
    res.json({ user });
  });

  app.post('/api/auth/logout', (_req, res) => {
    res.clearCookie(SESSION_COOKIE, { path: '/' });
    res.json({ ok: true });
  });

  app.get('/api/auth/me', (req, res) => {
    res.json({ user: req.user || null });
  });

  // ---- Catalog ----
  app.get('/api/categories', (_req, res) => {
    const categories = db
      .prepare(
        `SELECT c.category_id AS id, c.name, c.description,
                COUNT(CASE WHEN p.is_active = 1 THEN 1 END) AS activeProductCount
         FROM categories c
         LEFT JOIN products p ON p.category_id = c.category_id
         GROUP BY c.category_id
         ORDER BY c.category_id ASC`
      )
      .all();
    res.json({ categories });
  });

  app.get('/api/products', (req, res) => {
    const { categoryId, q, sort } = req.query;
    const conditions = ['p.is_active = 1'];
    const params = [];

    if (categoryId && categoryId !== 'all') {
      const parsedId = Number(categoryId);
      if (!Number.isInteger(parsedId) || parsedId <= 0) {
        throw new HttpError(400, 'Invalid categoryId parameter.', 'VALIDATION_ERROR');
      }
      conditions.push('p.category_id = ?');
      params.push(parsedId);
    }

    if (q && String(q).trim()) {
      const term = `%${String(q).trim().toLowerCase()}%`;
      conditions.push('(LOWER(p.name) LIKE ? OR LOWER(COALESCE(p.description, \'\')) LIKE ? OR LOWER(c.name) LIKE ?)');
      params.push(term, term, term);
    }

    let orderBy = 'p.product_id ASC';
    if (sort === 'price_asc') orderBy = 'p.price ASC, p.product_id ASC';
    else if (sort === 'price_desc') orderBy = 'p.price DESC, p.product_id ASC';
    else if (sort === 'name_asc') orderBy = 'p.name ASC';

    const rows = db
      .prepare(
        `SELECT p.product_id AS id, p.category_id AS categoryId, c.name AS categoryName,
                p.name, p.description, p.price, p.stock_quantity AS stockQuantity,
                p.image_path AS imagePath, p.is_active AS isActive, p.created_at AS createdAt
         FROM products p
         JOIN categories c ON c.category_id = p.category_id
         WHERE ${conditions.join(' AND ')}
         ORDER BY ${orderBy}`
      )
      .all(...params)
      .map(mapProductRow);

    res.json({ products: rows });
  });

  app.get('/api/products/:id', (req, res) => {
    const id = Number(req.params.id);
    if (!Number.isInteger(id) || id <= 0) {
      throw new HttpError(400, 'Invalid product ID.', 'VALIDATION_ERROR');
    }
    const row = db
      .prepare(
        `SELECT p.product_id AS id, p.category_id AS categoryId, c.name AS categoryName,
                p.name, p.description, p.price, p.stock_quantity AS stockQuantity,
                p.image_path AS imagePath, p.is_active AS isActive, p.created_at AS createdAt
         FROM products p
         JOIN categories c ON c.category_id = p.category_id
         WHERE p.product_id = ? AND p.is_active = 1`
      )
      .get(id);

    if (!row) {
      throw new HttpError(404, 'Product not found.', 'NOT_FOUND');
    }
    res.json({ product: mapProductRow(row) });
  });

  // ---- Customer Cart ----
  app.get('/api/cart', requireCustomer, (req, res) => {
    res.json({ cart: loadCart(db, req.user.id) });
  });

  app.post('/api/cart/items', requireCustomer, (req, res) => {
    const productId = Number(req.body?.productId);
    const quantity = Number(req.body?.quantity ?? 1);
    if (!Number.isInteger(productId) || productId <= 0) {
      throw new HttpError(400, 'Valid productId is required.', 'VALIDATION_ERROR');
    }
    if (!Number.isInteger(quantity) || quantity <= 0) {
      throw new HttpError(400, 'Quantity must be at least 1.', 'VALIDATION_ERROR');
    }

    withTransaction(db, () => {
      const product = db
        .prepare('SELECT product_id, name, stock_quantity, is_active FROM products WHERE product_id = ?')
        .get(productId);
      if (!product || !product.is_active) {
        throw new HttpError(404, 'Product is unavailable.', 'NOT_FOUND');
      }

      const cartId = getOrCreateCartId(db, req.user.id);
      const existing = db
        .prepare('SELECT cart_item_id, quantity FROM cart_items WHERE cart_id = ? AND product_id = ?')
        .get(cartId, productId);

      const newQty = (existing ? existing.quantity : 0) + quantity;
      if (newQty > product.stock_quantity) {
        throw new HttpError(
          409,
          `Only ${product.stock_quantity} unit(s) of '${product.name}' available in stock.`,
          'INSUFFICIENT_STOCK'
        );
      }

      if (existing) {
        db.prepare('UPDATE cart_items SET quantity = ? WHERE cart_item_id = ?').run(newQty, existing.cart_item_id);
      } else {
        db.prepare('INSERT INTO cart_items (cart_id, product_id, quantity) VALUES (?, ?, ?)').run(
          cartId,
          productId,
          newQty
        );
      }
      db.prepare("UPDATE cart SET updated_at = datetime('now') WHERE cart_id = ?").run(cartId);
    });

    res.json({ cart: loadCart(db, req.user.id) });
  });

  app.patch('/api/cart/items/:productId', requireCustomer, (req, res) => {
    const productId = Number(req.params.productId);
    const quantity = Number(req.body?.quantity);
    if (!Number.isInteger(productId) || productId <= 0) {
      throw new HttpError(400, 'Invalid productId.', 'VALIDATION_ERROR');
    }
    if (!Number.isInteger(quantity) || quantity < 0) {
      throw new HttpError(400, 'Quantity must be a non-negative integer.', 'VALIDATION_ERROR');
    }

    withTransaction(db, () => {
      const cartId = getOrCreateCartId(db, req.user.id);
      if (quantity === 0) {
        db.prepare('DELETE FROM cart_items WHERE cart_id = ? AND product_id = ?').run(cartId, productId);
      } else {
        const product = db
          .prepare('SELECT product_id, name, stock_quantity, is_active FROM products WHERE product_id = ?')
          .get(productId);
        if (!product || !product.is_active) {
          throw new HttpError(404, 'Product is unavailable.', 'NOT_FOUND');
        }
        if (quantity > product.stock_quantity) {
          throw new HttpError(
            409,
            `Only ${product.stock_quantity} unit(s) of '${product.name}' available in stock.`,
            'INSUFFICIENT_STOCK'
          );
        }
        const result = db
          .prepare('UPDATE cart_items SET quantity = ? WHERE cart_id = ? AND product_id = ?')
          .run(quantity, cartId, productId);
        if (result.changes === 0) {
          db.prepare('INSERT INTO cart_items (cart_id, product_id, quantity) VALUES (?, ?, ?)').run(
            cartId,
            productId,
            quantity
          );
        }
      }
      db.prepare("UPDATE cart SET updated_at = datetime('now') WHERE cart_id = ?").run(cartId);
    });

    res.json({ cart: loadCart(db, req.user.id) });
  });

  app.delete('/api/cart/items/:productId', requireCustomer, (req, res) => {
    const productId = Number(req.params.productId);
    if (!Number.isInteger(productId) || productId <= 0) {
      throw new HttpError(400, 'Invalid productId.', 'VALIDATION_ERROR');
    }
    const cartId = getOrCreateCartId(db, req.user.id);
    db.prepare('DELETE FROM cart_items WHERE cart_id = ? AND product_id = ?').run(cartId, productId);
    res.json({ cart: loadCart(db, req.user.id) });
  });

  // ---- Customer Orders & Atomic Transactional Checkout ----
  app.post('/api/orders/checkout', requireCustomer, (req, res) => {
    const shippingAddress = requireNonBlank(req.body?.shippingAddress, 'Shipping address', 255);
    const paymentMethod = requireNonBlank(req.body?.paymentMethod || 'CARD', 'Payment method', 50).toUpperCase();
    if (!VALID_PAYMENT_METHODS.has(paymentMethod)) {
      throw new HttpError(400, 'Unsupported payment method.', 'VALIDATION_ERROR');
    }

    const createdOrder = withTransaction(db, () => {
      const cartId = getOrCreateCartId(db, req.user.id);
      const cartItems = db
        .prepare('SELECT product_id, quantity FROM cart_items WHERE cart_id = ? ORDER BY cart_item_id ASC')
        .all(cartId);

      if (cartItems.length === 0) {
        throw new HttpError(400, 'Your shopping cart is empty.', 'EMPTY_CART');
      }

      let grandTotal = 0;
      const verifiedItems = [];

      for (const item of cartItems) {
        const product = db
          .prepare('SELECT product_id, name, price, stock_quantity, is_active FROM products WHERE product_id = ?')
          .get(item.product_id);

        if (!product) {
          throw new HttpError(404, `Product #${item.product_id} is no longer available.`, 'NOT_FOUND');
        }
        if (!product.is_active) {
          throw new HttpError(400, `Product '${product.name}' has been deactivated and cannot be purchased.`, 'INACTIVE_PRODUCT');
        }
        if (product.stock_quantity < item.quantity) {
          throw new HttpError(
            409,
            `Insufficient stock for '${product.name}': requested ${item.quantity}, available ${product.stock_quantity}.`,
            'INSUFFICIENT_STOCK'
          );
        }

        const unitPrice = round2(product.price);
        const subtotal = round2(unitPrice * item.quantity);
        grandTotal = round2(grandTotal + subtotal);

        verifiedItems.push({
          productId: product.product_id,
          productName: product.name,
          quantity: item.quantity,
          unitPrice,
          subtotal,
        });
      }

      const orderInfo = db
        .prepare(
          `INSERT INTO orders (user_id, total_amount, status, shipping_address, payment_method)
           VALUES (?, ?, 'CONFIRMED', ?, ?)`
        )
        .run(req.user.id, grandTotal, shippingAddress, paymentMethod);

      const orderId = Number(orderInfo.lastInsertRowid);
      const insertOrderItem = db.prepare(
        `INSERT INTO order_items (order_id, product_id, quantity, unit_price, subtotal)
         VALUES (?, ?, ?, ?, ?)`
      );
      const deductStock = db.prepare(
        `UPDATE products
         SET stock_quantity = stock_quantity - ?, updated_at = datetime('now')
         WHERE product_id = ? AND stock_quantity >= ?`
      );

      for (const item of verifiedItems) {
        insertOrderItem.run(orderId, item.productId, item.quantity, item.unitPrice, item.subtotal);
        const stockRes = deductStock.run(item.quantity, item.productId, item.quantity);
        if (stockRes.changes !== 1) {
          throw new HttpError(409, `Concurrent stock change detected for '${item.productName}'.`, 'INSUFFICIENT_STOCK');
        }
      }

      db.prepare('DELETE FROM cart_items WHERE cart_id = ?').run(cartId);
      db.prepare("UPDATE cart SET updated_at = datetime('now') WHERE cart_id = ?").run(cartId);

      return loadOrderById(db, orderId);
    });

    res.status(201).json({ order: createdOrder });
  });

  app.get('/api/orders', requireCustomer, (req, res) => {
    const orders = loadOrders(db, { userId: req.user.id });
    res.json({ orders });
  });

  app.get('/api/orders/:id/receipt', requireAuth, (req, res) => {
    const orderId = Number(req.params.id);
    if (!Number.isInteger(orderId) || orderId <= 0) {
      throw new HttpError(400, 'Invalid order ID.', 'VALIDATION_ERROR');
    }
    const order = loadOrderById(db, orderId);
    if (!order) {
      throw new HttpError(404, 'Order not found.', 'NOT_FOUND');
    }
    if (req.user.role !== 'ADMIN' && order.userId !== req.user.id) {
      throw new HttpError(403, 'You are not authorized to view this receipt.', 'FORBIDDEN');
    }

    const receiptText = formatOrderReceipt(order);
    res.setHeader('Content-Type', 'text/plain; charset=utf-8');
    res.setHeader('Content-Disposition', `attachment; filename="order_${order.id}_receipt.txt"`);
    res.send(receiptText);
  });

  // ---- Admin APIs ----
  app.get('/api/admin/stats', requireAdmin, (_req, res) => {
    const prodStats = db
      .prepare(
        `SELECT COUNT(*) AS totalProducts,
                SUM(CASE WHEN is_active = 1 THEN 1 ELSE 0 END) AS activeProducts,
                SUM(CASE WHEN is_active = 1 AND stock_quantity <= ? THEN 1 ELSE 0 END) AS lowStockProducts
         FROM products`
      )
      .get(LOW_STOCK_THRESHOLD);

    const orderStats = db
      .prepare(
        `SELECT COUNT(*) AS totalOrders,
                SUM(CASE WHEN status IN ('PENDING', 'CONFIRMED') THEN 1 ELSE 0 END) AS pendingOrders,
                COALESCE(SUM(CASE WHEN status != 'CANCELLED' THEN total_amount ELSE 0 END), 0) AS totalRevenue
         FROM orders`
      )
      .get();

    const custStats = db.prepare("SELECT COUNT(*) AS totalCustomers FROM users WHERE role = 'CUSTOMER'").get();

    res.json({
      stats: {
        totalProducts: Number(prodStats.totalProducts || 0),
        activeProducts: Number(prodStats.activeProducts || 0),
        lowStockProducts: Number(prodStats.lowStockProducts || 0),
        totalCustomers: Number(custStats.totalCustomers || 0),
        totalOrders: Number(orderStats.totalOrders || 0),
        pendingOrders: Number(orderStats.pendingOrders || 0),
        totalRevenue: round2(orderStats.totalRevenue || 0),
      },
    });
  });

  app.get('/api/admin/products', requireAdmin, (_req, res) => {
    const products = db
      .prepare(
        `SELECT p.product_id AS id, p.category_id AS categoryId, c.name AS categoryName,
                p.name, p.description, p.price, p.stock_quantity AS stockQuantity,
                p.image_path AS imagePath, p.is_active AS isActive, p.created_at AS createdAt
         FROM products p
         JOIN categories c ON c.category_id = p.category_id
         ORDER BY p.product_id ASC`
      )
      .all()
      .map(mapProductRow);

    res.json({ products });
  });

  app.post('/api/admin/products', requireAdmin, (req, res) => {
    const categoryId = Number(req.body?.categoryId);
    const name = requireNonBlank(req.body?.name, 'Product name', 150);
    const description = req.body?.description ? String(req.body.description).trim() : '';
    const price = validatePrice(req.body?.price);
    const stockQuantity = validateStock(req.body?.stockQuantity);
    const imagePath = req.body?.imagePath ? String(req.body.imagePath).trim() : '';

    const cat = db.prepare('SELECT category_id FROM categories WHERE category_id = ?').get(categoryId);
    if (!cat) {
      throw new HttpError(404, `Invalid category ID: ${categoryId}`, 'NOT_FOUND');
    }

    const info = db
      .prepare(
        `INSERT INTO products (category_id, name, description, price, stock_quantity, image_path, is_active)
         VALUES (?, ?, ?, ?, ?, ?, 1)`
      )
      .run(categoryId, name, description, price, stockQuantity, imagePath);

    const row = db
      .prepare(
        `SELECT p.product_id AS id, p.category_id AS categoryId, c.name AS categoryName,
                p.name, p.description, p.price, p.stock_quantity AS stockQuantity,
                p.image_path AS imagePath, p.is_active AS isActive, p.created_at AS createdAt
         FROM products p
         JOIN categories c ON c.category_id = p.category_id
         WHERE p.product_id = ?`
      )
      .get(info.lastInsertRowid);

    res.status(201).json({ product: mapProductRow(row) });
  });

  app.put('/api/admin/products/:id', requireAdmin, (req, res) => {
    const id = Number(req.params.id);
    if (!Number.isInteger(id) || id <= 0) {
      throw new HttpError(400, 'Invalid product ID.', 'VALIDATION_ERROR');
    }
    const existing = db.prepare('SELECT product_id FROM products WHERE product_id = ?').get(id);
    if (!existing) {
      throw new HttpError(404, 'Product not found.', 'NOT_FOUND');
    }

    const categoryId = Number(req.body?.categoryId);
    const name = requireNonBlank(req.body?.name, 'Product name', 150);
    const description = req.body?.description ? String(req.body.description).trim() : '';
    const price = validatePrice(req.body?.price);
    const stockQuantity = validateStock(req.body?.stockQuantity);
    const imagePath = req.body?.imagePath ? String(req.body.imagePath).trim() : '';

    const cat = db.prepare('SELECT category_id FROM categories WHERE category_id = ?').get(categoryId);
    if (!cat) {
      throw new HttpError(404, `Invalid category ID: ${categoryId}`, 'NOT_FOUND');
    }

    db.prepare(
      `UPDATE products
       SET category_id = ?, name = ?, description = ?, price = ?, stock_quantity = ?, image_path = ?, updated_at = datetime('now')
       WHERE product_id = ?`
    ).run(categoryId, name, description, price, stockQuantity, imagePath, id);

    const row = db
      .prepare(
        `SELECT p.product_id AS id, p.category_id AS categoryId, c.name AS categoryName,
                p.name, p.description, p.price, p.stock_quantity AS stockQuantity,
                p.image_path AS imagePath, p.is_active AS isActive, p.created_at AS createdAt
         FROM products p
         JOIN categories c ON c.category_id = p.category_id
         WHERE p.product_id = ?`
      )
      .get(id);

    res.json({ product: mapProductRow(row) });
  });

  app.patch('/api/admin/products/:id/status', requireAdmin, (req, res) => {
    const id = Number(req.params.id);
    if (!Number.isInteger(id) || id <= 0) {
      throw new HttpError(400, 'Invalid product ID.', 'VALIDATION_ERROR');
    }
    const isActive = Boolean(req.body?.isActive) ? 1 : 0;
    const result = db
      .prepare("UPDATE products SET is_active = ?, updated_at = datetime('now') WHERE product_id = ?")
      .run(isActive, id);
    if (result.changes === 0) {
      throw new HttpError(404, 'Product not found.', 'NOT_FOUND');
    }
    res.json({ id, isActive: Boolean(isActive) });
  });

  app.patch('/api/admin/products/:id/stock', requireAdmin, (req, res) => {
    const id = Number(req.params.id);
    if (!Number.isInteger(id) || id <= 0) {
      throw new HttpError(400, 'Invalid product ID.', 'VALIDATION_ERROR');
    }
    const stockQuantity = validateStock(req.body?.stockQuantity);
    const result = db
      .prepare("UPDATE products SET stock_quantity = ?, updated_at = datetime('now') WHERE product_id = ?")
      .run(stockQuantity, id);
    if (result.changes === 0) {
      throw new HttpError(404, 'Product not found.', 'NOT_FOUND');
    }
    res.json({ id, stockQuantity });
  });

  app.get('/api/admin/orders', requireAdmin, (_req, res) => {
    res.json({ orders: loadOrders(db) });
  });

  app.patch('/api/admin/orders/:id/status', requireAdmin, (req, res) => {
    const id = Number(req.params.id);
    if (!Number.isInteger(id) || id <= 0) {
      throw new HttpError(400, 'Invalid order ID.', 'VALIDATION_ERROR');
    }
    const nextStatus = requireNonBlank(req.body?.status, 'Status', 30).toUpperCase();
    if (!VALID_ORDER_STATUSES.has(nextStatus)) {
      throw new HttpError(400, `Invalid status '${nextStatus}'.`, 'VALIDATION_ERROR');
    }

    const updated = withTransaction(db, () => {
      const order = db.prepare('SELECT order_id, status FROM orders WHERE order_id = ?').get(id);
      if (!order) {
        throw new HttpError(404, 'Order not found.', 'NOT_FOUND');
      }
      if (order.status === 'CANCELLED' && nextStatus !== 'CANCELLED') {
        throw new HttpError(400, 'Cancelled orders cannot be reopened.', 'INVALID_STATUS_TRANSITION');
      }
      if (order.status !== 'CANCELLED' && nextStatus === 'CANCELLED') {
        const items = db.prepare('SELECT product_id, quantity FROM order_items WHERE order_id = ?').all(id);
        const restore = db.prepare(
          "UPDATE products SET stock_quantity = stock_quantity + ?, updated_at = datetime('now') WHERE product_id = ?"
        );
        for (const item of items) {
          restore.run(item.quantity, item.product_id);
        }
      }
      db.prepare("UPDATE orders SET status = ?, updated_at = datetime('now') WHERE order_id = ?").run(nextStatus, id);
      return loadOrderById(db, id);
    });

    res.json({ order: updated });
  });

  // ---- Production static frontend ----
  if (fs.existsSync(distDir)) {
    app.use(express.static(distDir));
    app.get(/^\/(?!api\/).*/, (_req, res) => {
      res.sendFile(path.join(distDir, 'index.html'));
    });
  }

  // ---- Central error handler ----
  app.use((err, _req, res, _next) => {
    if (err instanceof HttpError) {
      return res.status(err.status).json({ error: err.message, code: err.code });
    }
    console.error('[ShopSphere API Error]', err);
    res.status(500).json({ error: 'An unexpected server error occurred.', code: 'INTERNAL_ERROR' });
  });

  return app;
}

function mapProductRow(row) {
  return {
    id: row.id,
    categoryId: row.categoryId,
    categoryName: row.categoryName,
    name: row.name,
    description: row.description || '',
    price: round2(row.price),
    stockQuantity: Number(row.stockQuantity),
    imagePath: row.imagePath || '',
    isActive: Boolean(row.isActive),
    createdAt: row.createdAt,
  };
}

function getOrCreateCartId(db, userId) {
  const existing = db.prepare('SELECT cart_id FROM cart WHERE user_id = ?').get(userId);
  if (existing) return existing.cart_id;
  const info = db.prepare('INSERT INTO cart (user_id) VALUES (?)').run(userId);
  return Number(info.lastInsertRowid);
}

function loadCart(db, userId) {
  const cartId = getOrCreateCartId(db, userId);
  const rows = db
    .prepare(
      `SELECT ci.product_id AS productId, p.name AS productName, c.name AS categoryName,
              p.price AS unitPrice, ci.quantity, p.stock_quantity AS stockQuantity,
              p.is_active AS isActive, p.image_path AS imagePath
       FROM cart_items ci
       JOIN products p ON p.product_id = ci.product_id
       JOIN categories c ON c.category_id = p.category_id
       WHERE ci.cart_id = ?
       ORDER BY ci.cart_item_id ASC`
    )
    .all(cartId);

  let subtotal = 0;
  let itemCount = 0;
  const items = rows.map((row) => {
    const unitPrice = round2(row.unitPrice);
    const lineTotal = round2(unitPrice * row.quantity);
    subtotal = round2(subtotal + lineTotal);
    itemCount += row.quantity;
    return {
      productId: row.productId,
      productName: row.productName,
      categoryName: row.categoryName,
      unitPrice,
      quantity: row.quantity,
      stockQuantity: row.stockQuantity,
      isActive: Boolean(row.isActive),
      imagePath: row.imagePath || '',
      lineTotal,
    };
  });

  return {
    cartId,
    items,
    itemCount,
    subtotal,
    grandTotal: subtotal,
  };
}

function loadOrders(db, { userId = null } = {}) {
  const where = userId ? 'WHERE o.user_id = ?' : '';
  const params = userId ? [userId] : [];
  const orders = db
    .prepare(
      `SELECT o.order_id AS id, o.user_id AS userId, u.full_name AS customerName, u.email AS customerEmail,
              o.total_amount AS totalAmount, o.status, o.shipping_address AS shippingAddress,
              o.payment_method AS paymentMethod, o.created_at AS createdAt, o.updated_at AS updatedAt
       FROM orders o
       JOIN users u ON u.user_id = o.user_id
       ${where}
       ORDER BY o.order_id DESC`
    )
    .all(...params);

  if (orders.length === 0) return [];

  const itemsStmt = db.prepare(
    `SELECT oi.order_item_id AS id, oi.product_id AS productId, p.name AS productName,
            oi.quantity, oi.unit_price AS unitPrice, oi.subtotal
     FROM order_items oi
     JOIN products p ON p.product_id = oi.product_id
     WHERE oi.order_id = ?
     ORDER BY oi.order_item_id ASC`
  );

  return orders.map((o) => ({
    ...o,
    totalAmount: round2(o.totalAmount),
    items: itemsStmt.all(o.id).map((it) => ({
      ...it,
      unitPrice: round2(it.unitPrice),
      subtotal: round2(it.subtotal),
    })),
  }));
}

function loadOrderById(db, orderId) {
  const order = db
    .prepare(
      `SELECT o.order_id AS id, o.user_id AS userId, u.full_name AS customerName, u.email AS customerEmail,
              o.total_amount AS totalAmount, o.status, o.shipping_address AS shippingAddress,
              o.payment_method AS paymentMethod, o.created_at AS createdAt, o.updated_at AS updatedAt
       FROM orders o
       JOIN users u ON u.user_id = o.user_id
       WHERE o.order_id = ?`
    )
    .get(orderId);

  if (!order) return null;

  const items = db
    .prepare(
      `SELECT oi.order_item_id AS id, oi.product_id AS productId, p.name AS productName,
              oi.quantity, oi.unit_price AS unitPrice, oi.subtotal
       FROM order_items oi
       JOIN products p ON p.product_id = oi.product_id
       WHERE oi.order_id = ?
       ORDER BY oi.order_item_id ASC`
    )
    .all(orderId)
    .map((it) => ({
      ...it,
      unitPrice: round2(it.unitPrice),
      subtotal: round2(it.subtotal),
    }));

  return {
    ...order,
    totalAmount: round2(order.totalAmount),
    items,
  };
}
