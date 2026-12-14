import assert from 'node:assert/strict';
import { after, before, describe, it } from 'node:test';
import { createApp } from '../app.js';
import { openDatabase } from '../db.js';

async function request(baseUrl, path, { method = 'GET', body, cookie } = {}) {
  const headers = { 'Content-Type': 'application/json' };
  if (cookie) headers.Cookie = cookie;
  const res = await fetch(`${baseUrl}${path}`, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });
  const setCookie = res.headers.get('set-cookie');
  const nextCookie = setCookie ? setCookie.split(';')[0] : cookie;
  const contentType = res.headers.get('content-type') || '';
  const data = contentType.includes('application/json') ? await res.json() : await res.text();
  return { status: res.status, data, cookie: nextCookie };
}

describe('ShopSphere API', () => {
  let db;
  let server;
  let baseUrl;

  before(async () => {
    db = openDatabase(':memory:');
    const app = createApp({ db, sessionSecret: 'test-secret-key' });
    await new Promise((resolve) => {
      server = app.listen(0, () => {
        const addr = server.address();
        baseUrl = `http://127.0.0.1:${addr.port}`;
        resolve();
      });
    });
  });

  after(async () => {
    await new Promise((resolve) => server.close(resolve));
    db.close();
  });

  it('seeds 5 categories and 16 active products', async () => {
    const cats = await request(baseUrl, '/api/categories');
    assert.equal(cats.status, 200);
    assert.equal(cats.data.categories.length, 5);

    const prods = await request(baseUrl, '/api/products');
    assert.equal(prods.status, 200);
    assert.equal(prods.data.products.length, 16);
  });

  it('supports bootstrap admin once, customer registration, RBAC, cart, checkout, receipt, and admin order workflow', async () => {
    const bootStatus1 = await request(baseUrl, '/api/auth/bootstrap-status');
    assert.equal(bootStatus1.data.hasAdmin, false);

    // Bootstrap first admin
    const adminRes = await request(baseUrl, '/api/auth/bootstrap-admin', {
      method: 'POST',
      body: { fullName: 'Admin User', email: 'admin@shopsphere.test', password: 'Password123!' },
    });
    assert.equal(adminRes.status, 201);
    assert.equal(adminRes.data.user.role, 'ADMIN');
    const adminCookie = adminRes.cookie;

    // Second bootstrap is rejected
    const secondBoot = await request(baseUrl, '/api/auth/bootstrap-admin', {
      method: 'POST',
      body: { fullName: 'Other Admin', email: 'admin2@shopsphere.test', password: 'Password123!' },
    });
    assert.equal(secondBoot.status, 403);

    // Register customer
    const custRes = await request(baseUrl, '/api/auth/register', {
      method: 'POST',
      body: {
        fullName: 'Aarav Sharma',
        email: 'aarav@example.com',
        password: 'Customer123!',
        phone: '+91 9876543210',
        address: '42 MG Road, Bengaluru',
      },
    });
    assert.equal(custRes.status, 201);
    assert.equal(custRes.data.user.role, 'CUSTOMER');
    const custCookie = custRes.cookie;

    // RBAC checks
    const custHitsAdmin = await request(baseUrl, '/api/admin/stats', { cookie: custCookie });
    assert.equal(custHitsAdmin.status, 403);

    const adminHitsCart = await request(baseUrl, '/api/cart', { cookie: adminCookie });
    assert.equal(adminHitsCart.status, 403);

    // Add product #1 (Sony Headphones, stock 18) qty 2 to cart
    const addCart = await request(baseUrl, '/api/cart/items', {
      method: 'POST',
      cookie: custCookie,
      body: { productId: 1, quantity: 2 },
    });
    assert.equal(addCart.status, 200);
    assert.equal(addCart.data.cart.itemCount, 2);
    assert.equal(addCart.data.cart.grandTotal, 59980);

    // Reject exceeding stock
    const overStock = await request(baseUrl, '/api/cart/items', {
      method: 'POST',
      cookie: custCookie,
      body: { productId: 1, quantity: 50 },
    });
    assert.equal(overStock.status, 409);

    // Atomic checkout
    const checkout = await request(baseUrl, '/api/orders/checkout', {
      method: 'POST',
      cookie: custCookie,
      body: { shippingAddress: '42 MG Road, Bengaluru', paymentMethod: 'UPI' },
    });
    assert.equal(checkout.status, 201);
    assert.equal(checkout.data.order.status, 'CONFIRMED');
    assert.equal(checkout.data.order.totalAmount, 59980);
    const orderId = checkout.data.order.id;

    // Verify stock deducted from 18 -> 16 and cart cleared
    const prodAfter = await request(baseUrl, '/api/products/1');
    assert.equal(prodAfter.data.product.stockQuantity, 16);

    const cartAfter = await request(baseUrl, '/api/cart', { cookie: custCookie });
    assert.equal(cartAfter.data.cart.items.length, 0);

    // Download receipt
    const receipt = await request(baseUrl, `/api/orders/${orderId}/receipt`, { cookie: custCookie });
    assert.equal(receipt.status, 200);
    assert.match(receipt.data, /SHOPSPHERE E-COMMERCE MANAGEMENT/);
    assert.match(receipt.data, /Sony WH-1000XM5/);

    // Admin updates order status to CANCELLED -> restores stock 16 -> 18
    const cancelRes = await request(baseUrl, `/api/admin/orders/${orderId}/status`, {
      method: 'PATCH',
      cookie: adminCookie,
      body: { status: 'CANCELLED' },
    });
    assert.equal(cancelRes.status, 200);
    assert.equal(cancelRes.data.order.status, 'CANCELLED');

    const prodRestored = await request(baseUrl, '/api/products/1');
    assert.equal(prodRestored.data.product.stockQuantity, 18);

    // Admin stats check
    const stats = await request(baseUrl, '/api/admin/stats', { cookie: adminCookie });
    assert.equal(stats.status, 200);
    assert.equal(stats.data.stats.totalProducts, 16);
    assert.equal(stats.data.stats.totalCustomers, 1);
  });
});
