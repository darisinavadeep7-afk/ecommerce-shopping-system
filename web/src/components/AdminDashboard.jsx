import React, { useCallback, useEffect, useRef, useState } from 'react';
import { Plus, Edit3, RefreshCw, Download, X } from 'lucide-react';
import { apiRequest, downloadReceiptUrl, formatDate, formatINR } from '../lib/api';

const ORDER_STATUSES = ['PENDING', 'CONFIRMED', 'SHIPPED', 'DELIVERED', 'CANCELLED'];

function ProductEditorModal({ product, categories, onClose, onSaved }) {
  const isEdit = Boolean(product?.id);
  const [name, setName] = useState(product?.name || '');
  const [categoryId, setCategoryId] = useState(product?.categoryId || categories[0]?.id || 1);
  const [description, setDescription] = useState(product?.description || '');
  const [price, setPrice] = useState(product?.price ?? '');
  const [stockQuantity, setStockQuantity] = useState(product?.stockQuantity ?? 10);
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const closeRef = useRef(null);

  useEffect(() => {
    closeRef.current?.focus();
    const onKeyDown = (e) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [onClose]);

  async function handleSubmit(e) {
    e.preventDefault();
    setError('');
    setSaving(true);
    try {
      const payload = {
        categoryId: Number(categoryId),
        name,
        description,
        price: Number(price),
        stockQuantity: Number(stockQuantity),
      };
      if (isEdit) {
        await apiRequest(`/admin/products/${product.id}`, { method: 'PUT', body: payload });
      } else {
        await apiRequest('/admin/products', { method: 'POST', body: payload });
      }
      onSaved(isEdit ? 'Product updated.' : 'Product added.');
      onClose();
    } catch (err) {
      setError(err.message);
    } finally {
      setSaving(false);
    }
  }

  return (
    <div
      className="overlay-backdrop"
      role="presentation"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div
        className="modal-panel modal-panel--narrow"
        role="dialog"
        aria-modal="true"
        aria-labelledby="prod-editor-title"
      >
        <div className="modal-header">
          <h2 id="prod-editor-title">{isEdit ? `Edit Product #${product.id}` : 'Add New Product'}</h2>
          <button
            ref={closeRef}
            type="button"
            className="icon-btn"
            onClick={onClose}
            aria-label="Close product form"
          >
            <X size={20} />
          </button>
        </div>

        {error && (
          <div className="alert alert--error" role="alert">
            {error}
          </div>
        )}

        <form className="form-stack" onSubmit={handleSubmit}>
          <div className="form-field">
            <label htmlFor="pe-name">Product Name</label>
            <input
              id="pe-name"
              className="text-input"
              type="text"
              required
              maxLength={150}
              value={name}
              onChange={(e) => setName(e.target.value)}
            />
          </div>

          <div className="form-field">
            <label htmlFor="pe-category">Category</label>
            <select
              id="pe-category"
              className="select-input"
              value={categoryId}
              onChange={(e) => setCategoryId(Number(e.target.value))}
            >
              {categories.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
          </div>

          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
            <div className="form-field">
              <label htmlFor="pe-price">Price (INR)</label>
              <input
                id="pe-price"
                className="text-input"
                type="number"
                min="0"
                step="0.01"
                required
                value={price}
                onChange={(e) => setPrice(e.target.value)}
              />
            </div>
            <div className="form-field">
              <label htmlFor="pe-stock">Stock Quantity</label>
              <input
                id="pe-stock"
                className="text-input"
                type="number"
                min="0"
                step="1"
                required
                value={stockQuantity}
                onChange={(e) => setStockQuantity(e.target.value)}
              />
            </div>
          </div>

          <div className="form-field">
            <label htmlFor="pe-desc">Description</label>
            <textarea
              id="pe-desc"
              className="textarea-input"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
            />
          </div>

          <button type="submit" className="btn btn-primary" disabled={saving}>
            {saving ? 'Saving...' : isEdit ? 'Save Changes' : 'Create Product'}
          </button>
        </form>
      </div>
    </div>
  );
}

export default function AdminDashboard({ categories, onCatalogMutated, onNotify }) {
  const [tab, setTab] = useState('inventory');
  const [stats, setStats] = useState(null);
  const [products, setProducts] = useState([]);
  const [orders, setOrders] = useState([]);
  const [invSearch, setInvSearch] = useState('');
  const [lowStockOnly, setLowStockOnly] = useState(false);
  const [orderStatusFilter, setOrderStatusFilter] = useState('ALL');
  const [editorTarget, setEditorTarget] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadAdminData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [statsRes, prodRes, ordRes] = await Promise.all([
        apiRequest('/admin/stats'),
        apiRequest('/admin/products'),
        apiRequest('/admin/orders'),
      ]);
      setStats(statsRes.stats);
      setProducts(prodRes.products);
      setOrders(ordRes.orders);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadAdminData();
  }, [loadAdminData]);

  async function toggleProductActive(p) {
    try {
      await apiRequest(`/admin/products/${p.id}/status`, {
        method: 'PATCH',
        body: { isActive: !p.isActive },
      });
      onNotify(`${p.name} ${p.isActive ? 'deactivated' : 'activated'}.`);
      await loadAdminData();
      onCatalogMutated();
    } catch (err) {
      onNotify(err.message);
    }
  }

  async function adjustStock(p, delta) {
    const next = Math.max(0, p.stockQuantity + delta);
    try {
      await apiRequest(`/admin/products/${p.id}/stock`, {
        method: 'PATCH',
        body: { stockQuantity: next },
      });
      await loadAdminData();
      onCatalogMutated();
    } catch (err) {
      onNotify(err.message);
    }
  }

  async function handleOrderStatusChange(orderId, status) {
    try {
      await apiRequest(`/admin/orders/${orderId}/status`, {
        method: 'PATCH',
        body: { status },
      });
      onNotify(`Order #${orderId} updated to ${status}.`);
      await loadAdminData();
      onCatalogMutated();
    } catch (err) {
      onNotify(err.message);
    }
  }

  const filteredProducts = products.filter((p) => {
    if (lowStockOnly && p.stockQuantity > 10) return false;
    if (invSearch.trim()) {
      const q = invSearch.trim().toLowerCase();
      return (
        p.name.toLowerCase().includes(q) ||
        p.categoryName.toLowerCase().includes(q)
      );
    }
    return true;
  });

  const filteredOrders = orders.filter((o) =>
    orderStatusFilter === 'ALL' ? true : o.status === orderStatusFilter
  );

  return (
    <section aria-labelledby="admin-heading">
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 20, flexWrap: 'wrap', gap: 12 }}>
        <div>
          <h1 id="admin-heading" style={{ margin: '0 0 4px', fontSize: '1.65rem' }}>
            Admin Operations Console
          </h1>
          <p style={{ margin: 0, color: 'var(--muted)' }}>
            Manage catalog inventory, stock thresholds, and customer order fulfillment.
          </p>
        </div>
        <button type="button" className="btn btn-secondary" onClick={loadAdminData}>
          <RefreshCw size={17} aria-hidden="true" />
          Refresh
        </button>
      </div>

      {error && (
        <div className="alert alert--error" role="alert">
          {error}
        </div>
      )}

      {stats && (
        <div className="kpi-grid" aria-label="Dashboard statistics">
          <div className="kpi-card">
            <div className="kpi-card__label">Total Revenue</div>
            <div className="kpi-card__value">{formatINR(stats.totalRevenue)}</div>
          </div>
          <div className="kpi-card">
            <div className="kpi-card__label">Total Orders</div>
            <div className="kpi-card__value">{stats.totalOrders}</div>
          </div>
          <div className="kpi-card">
            <div className="kpi-card__label">Pending / Confirmed</div>
            <div className="kpi-card__value">{stats.pendingOrders}</div>
          </div>
          <div className="kpi-card">
            <div className="kpi-card__label">Active Products</div>
            <div className="kpi-card__value">
              {stats.activeProducts} / {stats.totalProducts}
            </div>
          </div>
          <div className="kpi-card">
            <div className="kpi-card__label">Low Stock Alerts (&le;10)</div>
            <div
              className="kpi-card__value"
              style={{ color: stats.lowStockProducts > 0 ? 'var(--warning)' : 'var(--success)' }}
            >
              {stats.lowStockProducts}
            </div>
          </div>
          <div className="kpi-card">
            <div className="kpi-card__label">Registered Customers</div>
            <div className="kpi-card__value">{stats.totalCustomers}</div>
          </div>
        </div>
      )}

      <div className="tab-row" role="tablist" aria-label="Admin sections">
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'inventory'}
          className={`pill-btn ${tab === 'inventory' ? 'is-active' : ''}`}
          onClick={() => setTab('inventory')}
        >
          Inventory ({products.length})
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'orders'}
          className={`pill-btn ${tab === 'orders' ? 'is-active' : ''}`}
          onClick={() => setTab('orders')}
        >
          Orders ({orders.length})
        </button>
      </div>

      {loading ? (
        <div className="panel-card">Loading operations data...</div>
      ) : tab === 'inventory' ? (
        <div className="panel-card">
          <div className="catalog-toolbar">
            <div style={{ display: 'flex', gap: 10, alignItems: 'center', flexWrap: 'wrap', flex: 1 }}>
              <label htmlFor="admin-inv-search" className="sr-only">
                Search inventory
              </label>
              <input
                id="admin-inv-search"
                className="text-input"
                type="search"
                placeholder="Filter by product or category..."
                value={invSearch}
                onChange={(e) => setInvSearch(e.target.value)}
                style={{ minWidth: 240 }}
              />
              <button
                type="button"
                className={`pill-btn ${lowStockOnly ? 'is-active' : ''}`}
                onClick={() => setLowStockOnly((v) => !v)}
              >
                Low Stock Only
              </button>
            </div>

            <button
              type="button"
              className="btn btn-primary"
              onClick={() => setEditorTarget({})}
            >
              <Plus size={18} aria-hidden="true" />
              Add Product
            </button>
          </div>

          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Product</th>
                  <th>Category</th>
                  <th>Price</th>
                  <th>Stock</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {filteredProducts.map((p) => (
                  <tr key={p.id}>
                    <td>#{p.id}</td>
                    <td style={{ fontWeight: 700 }}>{p.name}</td>
                    <td>{p.categoryName}</td>
                    <td style={{ fontVariantNumeric: 'tabular-nums' }}>{formatINR(p.price)}</td>
                    <td>
                      <div style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                        <button
                          type="button"
                          className="icon-btn"
                          aria-label={`Decrease stock of ${p.name}`}
                          onClick={() => adjustStock(p, -1)}
                        >
                          −
                        </button>
                        <span
                          className={`status-badge ${
                            p.stockQuantity === 0
                              ? 'status-badge--danger'
                              : p.stockQuantity <= 10
                              ? 'status-badge--warn'
                              : 'status-badge--ok'
                          }`}
                        >
                          {p.stockQuantity}
                        </span>
                        <button
                          type="button"
                          className="icon-btn"
                          aria-label={`Increase stock of ${p.name}`}
                          onClick={() => adjustStock(p, 1)}
                        >
                          +
                        </button>
                      </div>
                    </td>
                    <td>
                      <span className={`status-badge ${p.isActive ? 'status-badge--ok' : 'status-badge--danger'}`}>
                        {p.isActive ? 'Active' : 'Inactive'}
                      </span>
                    </td>
                    <td>
                      <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                        <button
                          type="button"
                          className="btn btn-secondary btn-sm"
                          onClick={() => setEditorTarget(p)}
                        >
                          <Edit3 size={15} aria-hidden="true" />
                          Edit
                        </button>
                        <button
                          type="button"
                          className="btn btn-ghost btn-sm"
                          onClick={() => toggleProductActive(p)}
                        >
                          {p.isActive ? 'Deactivate' : 'Activate'}
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      ) : (
        <div className="panel-card">
          <div className="catalog-toolbar">
            <div className="sort-group">
              <label htmlFor="admin-order-filter">Filter status</label>
              <select
                id="admin-order-filter"
                className="select-input"
                value={orderStatusFilter}
                onChange={(e) => setOrderStatusFilter(e.target.value)}
              >
                <option value="ALL">All Orders</option>
                {ORDER_STATUSES.map((s) => (
                  <option key={s} value={s}>
                    {s}
                  </option>
                ))}
              </select>
            </div>
          </div>

          {filteredOrders.length === 0 ? (
            <div className="empty-state">No orders match the selected filter.</div>
          ) : (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Order</th>
                    <th>Customer</th>
                    <th>Items</th>
                    <th>Total</th>
                    <th>Placed</th>
                    <th>Status</th>
                    <th>Receipt</th>
                  </tr>
                </thead>
                <tbody>
                  {filteredOrders.map((o) => (
                    <tr key={o.id}>
                      <td style={{ fontWeight: 700 }}>#{o.id}</td>
                      <td>
                        <div style={{ fontWeight: 600 }}>{o.customerName}</div>
                        <div style={{ fontSize: '0.8rem', color: 'var(--muted)' }}>{o.customerEmail}</div>
                      </td>
                      <td>
                        {o.items.map((it) => `${it.productName} ×${it.quantity}`).join(', ')}
                      </td>
                      <td style={{ fontWeight: 700 }}>{formatINR(o.totalAmount)}</td>
                      <td style={{ fontSize: '0.84rem' }}>{formatDate(o.createdAt)}</td>
                      <td>
                        <label htmlFor={`order-status-${o.id}`} className="sr-only">
                          Status for Order #{o.id}
                        </label>
                        <select
                          id={`order-status-${o.id}`}
                          className="select-input"
                          value={o.status}
                          disabled={o.status === 'CANCELLED'}
                          onChange={(e) => handleOrderStatusChange(o.id, e.target.value)}
                        >
                          {ORDER_STATUSES.map((s) => (
                            <option key={s} value={s}>
                              {s}
                            </option>
                          ))}
                        </select>
                      </td>
                      <td>
                        <a
                          href={downloadReceiptUrl(o.id)}
                          className="btn btn-secondary btn-sm"
                          download={`order_${o.id}_receipt.txt`}
                        >
                          <Download size={15} aria-hidden="true" />
                          .txt
                        </a>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {editorTarget !== null && (
        <ProductEditorModal
          product={editorTarget.id ? editorTarget : null}
          categories={categories}
          onClose={() => setEditorTarget(null)}
          onSaved={async (msg) => {
            onNotify(msg);
            await loadAdminData();
            onCatalogMutated();
          }}
        />
      )}
    </section>
  );
}
