# ShopSphere Web Application

Modern React + Vite + Node.js (`Express` + built-in `node:sqlite`) web version of the **ShopSphere E-Commerce Shopping Management System**.

## Features
- **Customer Storefront**: Browse 16 seeded products across 5 categories, filter by category, live search, sort, inspect product details in a modal, and manage a persistent cart.
- **Atomic Transactional Checkout**: Validates product status and stock inside a SQLite `BEGIN IMMEDIATE` write transaction, creates `orders` and `order_items`, deducts stock atomically, clears the cart, and generates downloadable `.txt` order receipts.
- **Role-Based Authentication**: Scrypt-hashed passwords + HMAC-SHA256 signed `HttpOnly` session cookies (`CUSTOMER` and `ADMIN` roles).
- **Safe Admin Provisioning**: No hardcoded admin credentials. Use the first-run **Setup First Admin** flow in the UI (available only when zero admins exist) or run `npm run create-admin`.
- **Admin Operations Console**: KPI dashboard, product CRUD, inline stock adjustment, active/inactive toggle, and order status workflow (`PENDING` → `CONFIRMED` → `SHIPPED` → `DELIVERED` / `CANCELLED`, with automatic stock restoration on cancellation).

## Quick Start

```powershell
cd web
npm install
npm run build
npm start
```

Open `http://localhost:3001` (or run `npm run dev` for Vite HMR on `http://localhost:5173` + API server on `http://localhost:3001`).

## Run API Tests

```powershell
npm test
```
