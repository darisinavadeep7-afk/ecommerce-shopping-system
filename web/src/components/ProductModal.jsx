import React, { useEffect, useRef, useState } from 'react';
import { X, ShoppingCart } from 'lucide-react';
import { formatINR } from '../lib/api';
import ProductVisual from './ProductVisual';

export default function ProductModal({ product, onClose, onAddToCart, user }) {
  const [qty, setQty] = useState(1);
  const closeBtnRef = useRef(null);

  useEffect(() => {
    setQty(1);
    closeBtnRef.current?.focus();
    const onKeyDown = (e) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [product, onClose]);

  if (!product) return null;

  const outOfStock = product.stockQuantity <= 0;

  return (
    <div
      className="overlay-backdrop"
      role="presentation"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div
        className="modal-panel"
        role="dialog"
        aria-modal="true"
        aria-labelledby="product-modal-title"
      >
        <div className="modal-header">
          <h2 id="product-modal-title">{product.name}</h2>
          <button
            ref={closeBtnRef}
            type="button"
            className="icon-btn"
            onClick={onClose}
            aria-label="Close product details"
          >
            <X size={20} />
          </button>
        </div>

        <div className="detail-grid">
          <ProductVisual product={product} size="modal" />

          <div className="form-stack">
            <div>
              <span className="status-badge status-badge--info">{product.categoryName}</span>
            </div>

            <div className="price-tag" style={{ fontSize: '1.5rem' }}>
              {formatINR(product.price)}
            </div>

            <p style={{ margin: 0, color: 'var(--ink-secondary)' }}>
              {product.description || 'No description provided.'}
            </p>

            <div>
              {outOfStock ? (
                <span className="status-badge status-badge--danger">Out of stock</span>
              ) : (
                <span className="status-badge status-badge--ok">
                  {product.stockQuantity} units ready to ship
                </span>
              )}
            </div>

            {!outOfStock && user?.role !== 'ADMIN' && (
              <div style={{ display: 'flex', alignItems: 'center', gap: 12, marginTop: 8, flexWrap: 'wrap' }}>
                <div className="qty-stepper" aria-label="Quantity selector">
                  <button
                    type="button"
                    aria-label="Decrease quantity"
                    onClick={() => setQty((q) => Math.max(1, q - 1))}
                  >
                    −
                  </button>
                  <span>{qty}</span>
                  <button
                    type="button"
                    aria-label="Increase quantity"
                    onClick={() => setQty((q) => Math.min(product.stockQuantity, q + 1))}
                  >
                    +
                  </button>
                </div>

                <button
                  type="button"
                  className="btn btn-primary"
                  onClick={() => {
                    onAddToCart(product, qty);
                    onClose();
                  }}
                >
                  <ShoppingCart size={18} aria-hidden="true" />
                  Add {qty} to Cart
                </button>
              </div>
            )}

            {user?.role === 'ADMIN' && (
              <p style={{ margin: 0, fontSize: '0.88rem', color: 'var(--muted)' }}>
                Signed in as Admin. Switch to a Customer account to place orders.
              </p>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
