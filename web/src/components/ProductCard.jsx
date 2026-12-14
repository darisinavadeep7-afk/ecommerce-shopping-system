import React from 'react';
import { ShoppingCart, Eye } from 'lucide-react';
import { formatINR } from '../lib/api';
import ProductVisual from './ProductVisual';

export default function ProductCard({ product, onInspect, onAddToCart, canShop, busy }) {
  const outOfStock = product.stockQuantity <= 0;
  const lowStock = !outOfStock && product.stockQuantity <= 10;

  return (
    <article className="product-card">
      <ProductVisual product={product} size="card" />

      <div className="product-card__body">
        <h2 className="product-card__title">{product.name}</h2>
        <p className="product-card__desc">{product.description}</p>

        <div className="product-card__meta">
          <span className="price-tag">{formatINR(product.price)}</span>
          {outOfStock ? (
            <span className="status-badge status-badge--danger">Out of stock</span>
          ) : lowStock ? (
            <span className="status-badge status-badge--warn">Only {product.stockQuantity} left</span>
          ) : (
            <span className="status-badge status-badge--ok">In stock ({product.stockQuantity})</span>
          )}
        </div>

        <div className="product-card__actions">
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={() => onInspect(product)}
          >
            <Eye size={16} aria-hidden="true" />
            Details
          </button>
          <button
            type="button"
            className="btn btn-primary btn-sm"
            disabled={outOfStock || busy}
            onClick={() => onAddToCart(product, 1)}
          >
            <ShoppingCart size={16} aria-hidden="true" />
            {outOfStock ? 'Unavailable' : canShop ? 'Add' : 'Buy'}
          </button>
        </div>
      </div>
    </article>
  );
}
