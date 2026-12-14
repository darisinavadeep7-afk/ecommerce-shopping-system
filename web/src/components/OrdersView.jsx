import React from 'react';
import { Download, Package } from 'lucide-react';
import { downloadReceiptUrl, formatDate, formatINR } from '../lib/api';

const STATUS_BADGE = {
  PENDING: 'status-badge--warn',
  CONFIRMED: 'status-badge--info',
  SHIPPED: 'status-badge--info',
  DELIVERED: 'status-badge--ok',
  CANCELLED: 'status-badge--danger',
};

export default function OrdersView({ orders, loading, onBrowseStore }) {
  return (
    <section aria-labelledby="orders-heading">
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 20, flexWrap: 'wrap', gap: 12 }}>
        <div>
          <h1 id="orders-heading" style={{ margin: '0 0 4px', fontSize: '1.6rem' }}>
            Order History
          </h1>
          <p style={{ margin: 0, color: 'var(--muted)' }}>
            Track order status and download formatted plain-text receipts.
          </p>
        </div>
        <button type="button" className="btn btn-secondary" onClick={onBrowseStore}>
          Back to Catalog
        </button>
      </div>

      {loading ? (
        <div className="panel-card">Loading your orders...</div>
      ) : orders.length === 0 ? (
        <div className="empty-state">
          <Package size={40} strokeWidth={1.5} aria-hidden="true" />
          <p style={{ fontWeight: 700, color: 'var(--ink)' }}>No orders placed yet</p>
          <p style={{ marginBottom: 16 }}>Items you purchase will appear here with downloadable receipts.</p>
          <button type="button" className="btn btn-primary" onClick={onBrowseStore}>
            Explore Catalog
          </button>
        </div>
      ) : (
        <div className="orders-list">
          {orders.map((order) => (
            <article key={order.id} className="order-card">
              <div className="order-card__head">
                <div>
                  <strong style={{ fontSize: '1.05rem' }}>Order #{order.id}</strong>
                  <div style={{ fontSize: '0.85rem', color: 'var(--muted)' }}>
                    Placed {formatDate(order.createdAt)} · {order.paymentMethod}
                  </div>
                </div>
                <div style={{ display: 'flex', alignItems: 'center', gap: 10, flexWrap: 'wrap' }}>
                  <span className={`status-badge ${STATUS_BADGE[order.status] || 'status-badge--info'}`}>
                    {order.status}
                  </span>
                  <a
                    href={downloadReceiptUrl(order.id)}
                    className="btn btn-secondary btn-sm"
                    download={`order_${order.id}_receipt.txt`}
                  >
                    <Download size={16} aria-hidden="true" />
                    Receipt (.txt)
                  </a>
                </div>
              </div>

              <div className="table-wrap">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>Product</th>
                      <th>Qty</th>
                      <th>Unit Price</th>
                      <th>Subtotal</th>
                    </tr>
                  </thead>
                  <tbody>
                    {order.items.map((item) => (
                      <tr key={item.id}>
                        <td style={{ fontWeight: 600 }}>{item.productName}</td>
                        <td>{item.quantity}</td>
                        <td>{formatINR(item.unitPrice)}</td>
                        <td style={{ fontWeight: 700 }}>{formatINR(item.subtotal)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              <div
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  marginTop: 12,
                  flexWrap: 'wrap',
                  gap: 10,
                }}
              >
                <span style={{ fontSize: '0.88rem', color: 'var(--muted)' }}>
                  <strong>Shipping to:</strong> {order.shippingAddress}
                </span>
                <span style={{ fontSize: '1.05rem', fontWeight: 800 }}>
                  Total: {formatINR(order.totalAmount)}
                </span>
              </div>
            </article>
          ))}
        </div>
      )}
    </section>
  );
}
