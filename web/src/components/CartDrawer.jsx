import React, { useEffect, useRef, useState } from 'react';
import { X, Trash2, CheckCircle2, Download, ShoppingBag } from 'lucide-react';
import { apiRequest, downloadReceiptUrl, formatINR } from '../lib/api';

export default function CartDrawer({
  open,
  cart,
  user,
  onClose,
  onCartUpdated,
  onOrderPlaced,
}) {
  const [shippingAddress, setShippingAddress] = useState(user?.address || '');
  const [paymentMethod, setPaymentMethod] = useState('CARD');
  const [busyId, setBusyId] = useState(null);
  const [checkingOut, setCheckingOut] = useState(false);
  const [error, setError] = useState('');
  const [confirmedOrder, setConfirmedOrder] = useState(null);
  const closeRef = useRef(null);

  useEffect(() => {
    if (user?.address && !shippingAddress) {
      setShippingAddress(user.address);
    }
  }, [user, shippingAddress]);

  useEffect(() => {
    if (!open) {
      setError('');
      return;
    }
    closeRef.current?.focus();
    const onKeyDown = (e) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [open, onClose]);

  if (!open) return null;

  async function updateQty(productId, quantity) {
    setError('');
    setBusyId(productId);
    try {
      const data = await apiRequest(`/cart/items/${productId}`, {
        method: 'PATCH',
        body: { quantity },
      });
      onCartUpdated(data.cart);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusyId(null);
    }
  }

  async function removeItem(productId) {
    setError('');
    setBusyId(productId);
    try {
      const data = await apiRequest(`/cart/items/${productId}`, { method: 'DELETE' });
      onCartUpdated(data.cart);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusyId(null);
    }
  }

  async function handleCheckout(e) {
    e.preventDefault();
    setError('');
    setCheckingOut(true);
    try {
      const data = await apiRequest('/orders/checkout', {
        method: 'POST',
        body: { shippingAddress, paymentMethod },
      });
      setConfirmedOrder(data.order);
      onOrderPlaced(data.order);
    } catch (err) {
      setError(err.message);
    } finally {
      setCheckingOut(false);
    }
  }

  return (
    <div
      className="overlay-backdrop overlay-backdrop--drawer"
      role="presentation"
      onClick={(e) => {
        if (e.target === e.currentTarget) {
          setConfirmedOrder(null);
          onClose();
        }
      }}
    >
      <div
        className="drawer-panel"
        role="dialog"
        aria-modal="true"
        aria-labelledby="cart-drawer-title"
      >
        <div className="drawer-header">
          <h2 id="cart-drawer-title">
            {confirmedOrder ? `Order #${confirmedOrder.id} Confirmed` : `Your Cart (${cart?.itemCount || 0})`}
          </h2>
          <button
            ref={closeRef}
            type="button"
            className="icon-btn"
            onClick={() => {
              setConfirmedOrder(null);
              onClose();
            }}
            aria-label="Close shopping cart"
          >
            <X size={20} />
          </button>
        </div>

        <div className="drawer-body">
          {error && (
            <div className="alert alert--error" role="alert">
              {error}
            </div>
          )}

          {confirmedOrder ? (
            <div className="form-stack">
              <div className="alert alert--success" style={{ display: 'flex', gap: 10, alignItems: 'center' }}>
                <CheckCircle2 size={22} aria-hidden="true" />
                <div>
                  <strong>Order #{confirmedOrder.id} confirmed!</strong>
                  <div style={{ fontSize: '0.84rem' }}>
                    Inventory reserved &amp; deducted atomically.
                  </div>
                </div>
              </div>

              <div className="panel-card">
                <p style={{ margin: '0 0 8px' }}>
                  <strong>Total Paid:</strong> {formatINR(confirmedOrder.totalAmount)}
                </p>
                <p style={{ margin: '0 0 8px' }}>
                  <strong>Payment:</strong> {confirmedOrder.paymentMethod}
                </p>
                <p style={{ margin: 0 }}>
                  <strong>Ship To:</strong> {confirmedOrder.shippingAddress}
                </p>
              </div>

              <a
                href={downloadReceiptUrl(confirmedOrder.id)}
                className="btn btn-primary"
                download={`order_${confirmedOrder.id}_receipt.txt`}
              >
                <Download size={18} aria-hidden="true" />
                Download Receipt (.txt)
              </a>

              <button
                type="button"
                className="btn btn-secondary"
                onClick={() => {
                  setConfirmedOrder(null);
                  onClose();
                }}
              >
                Continue Shopping
              </button>
            </div>
          ) : !cart || cart.items.length === 0 ? (
            <div className="empty-state">
              <ShoppingBag size={40} strokeWidth={1.5} aria-hidden="true" />
              <p style={{ marginBottom: 4, fontWeight: 700, color: 'var(--ink)' }}>
                Your cart is empty
              </p>
              <p style={{ margin: 0, fontSize: '0.9rem' }}>
                Explore the catalog and add items to begin checkout.
              </p>
            </div>
          ) : (
            <div>
              {cart.items.map((item) => (
                <div key={item.productId} className="cart-item">
                  <div className="cart-item__top">
                    <div>
                      <div style={{ fontWeight: 700 }}>{item.productName}</div>
                      <div style={{ fontSize: '0.84rem', color: 'var(--muted)' }}>
                        {formatINR(item.unitPrice)} each · {item.stockQuantity} in stock
                      </div>
                    </div>
                    <div style={{ fontWeight: 800, fontVariantNumeric: 'tabular-nums' }}>
                      {formatINR(item.lineTotal)}
                    </div>
                  </div>

                  <div className="cart-item__controls">
                    <div className="qty-stepper">
                      <button
                        type="button"
                        disabled={busyId === item.productId}
                        aria-label={`Decrease quantity of ${item.productName}`}
                        onClick={() => updateQty(item.productId, item.quantity - 1)}
                      >
                        −
                      </button>
                      <span>{item.quantity}</span>
                      <button
                        type="button"
                        disabled={busyId === item.productId || item.quantity >= item.stockQuantity}
                        aria-label={`Increase quantity of ${item.productName}`}
                        onClick={() => updateQty(item.productId, item.quantity + 1)}
                      >
                        +
                      </button>
                    </div>

                    <button
                      type="button"
                      className="btn btn-ghost btn-sm"
                      disabled={busyId === item.productId}
                      onClick={() => removeItem(item.productId)}
                      aria-label={`Remove ${item.productName} from cart`}
                    >
                      <Trash2 size={16} aria-hidden="true" />
                      Remove
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>

        {!confirmedOrder && cart && cart.items.length > 0 && (
          <form className="drawer-footer form-stack" onSubmit={handleCheckout}>
            <div style={{ display: 'flex', justifyContent: 'space-between', fontWeight: 800, fontSize: '1.1rem' }}>
              <span>Grand Total</span>
              <span>{formatINR(cart.grandTotal)}</span>
            </div>

            <div className="form-field">
              <label htmlFor="checkout-address">Shipping Address</label>
              <input
                id="checkout-address"
                className="text-input"
                type="text"
                required
                maxLength={255}
                value={shippingAddress}
                onChange={(e) => setShippingAddress(e.target.value)}
                placeholder="Street, City, PIN Code"
              />
            </div>

            <div className="form-field">
              <label htmlFor="checkout-payment">Payment Method</label>
              <select
                id="checkout-payment"
                className="select-input"
                value={paymentMethod}
                onChange={(e) => setPaymentMethod(e.target.value)}
              >
                <option value="CARD">Credit / Debit Card</option>
                <option value="UPI">UPI Instant Pay</option>
                <option value="NET_BANKING">Net Banking</option>
                <option value="COD">Cash on Delivery</option>
              </select>
            </div>

            <button type="submit" className="btn btn-primary" disabled={checkingOut}>
              {checkingOut ? 'Processing Checkout...' : `Place Order · ${formatINR(cart.grandTotal)}`}
            </button>
          </form>
        )}
      </div>
    </div>
  );
}
