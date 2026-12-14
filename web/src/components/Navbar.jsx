import React from 'react';
import { ShoppingBag, Search, X, ShoppingCart, PackageCheck, ShieldCheck, LogOut, User } from 'lucide-react';

export default function Navbar({
  user,
  view,
  onNavigate,
  searchQuery,
  onSearchChange,
  cartCount,
  onOpenCart,
  onOpenAuth,
  onLogout,
}) {
  return (
    <header className="site-header">
      <div className="container header-inner">
        <button
          type="button"
          className="brand-btn"
          onClick={() => onNavigate('store')}
          aria-label="ShopSphere Home"
        >
          <span className="brand-mark" aria-hidden="true">
            <ShoppingBag size={20} />
          </span>
          <span className="brand-text">
            <span className="brand-name">ShopSphere</span>
            <span className="brand-tag">Smart Storefront &amp; Ops</span>
          </span>
        </button>

        {view === 'store' && (
          <form
            className="header-search"
            role="search"
            onSubmit={(e) => e.preventDefault()}
          >
            <label htmlFor="catalog-search" className="sr-only">
              Search products
            </label>
            <Search size={18} className="header-search__icon" aria-hidden="true" />
            <input
              id="catalog-search"
              type="search"
              placeholder="Search electronics, books, apparel..."
              value={searchQuery}
              onChange={(e) => onSearchChange(e.target.value)}
            />
            {searchQuery && (
              <button
                type="button"
                className="header-search__clear"
                onClick={() => onSearchChange('')}
                aria-label="Clear search"
              >
                <X size={16} />
              </button>
            )}
          </form>
        )}

        <nav className="header-nav" aria-label="Main navigation">
          <button
            type="button"
            className={`btn btn-ghost ${view === 'store' ? 'is-active' : ''}`}
            onClick={() => onNavigate('store')}
          >
            Catalog
          </button>

          {user?.role === 'CUSTOMER' && (
            <>
              <button
                type="button"
                className={`btn btn-ghost ${view === 'orders' ? 'is-active' : ''}`}
                onClick={() => onNavigate('orders')}
              >
                <PackageCheck size={18} aria-hidden="true" />
                Orders
              </button>
              <button
                type="button"
                className="btn btn-secondary"
                onClick={onOpenCart}
                aria-label={`Open shopping cart with ${cartCount} ${cartCount === 1 ? 'item' : 'items'}`}
              >
                <ShoppingCart size={18} aria-hidden="true" />
                <span>Cart</span>
                <span className="cart-badge">{cartCount}</span>
              </button>
            </>
          )}

          {user?.role === 'ADMIN' && (
            <button
              type="button"
              className={`btn btn-ghost ${view === 'admin' ? 'is-active' : ''}`}
              onClick={() => onNavigate('admin')}
            >
              <ShieldCheck size={18} aria-hidden="true" />
              Admin Console
            </button>
          )}

          {!user ? (
            <button type="button" className="btn btn-primary" onClick={() => onOpenAuth('login')}>
              <User size={18} aria-hidden="true" />
              Sign In
            </button>
          ) : (
            <div style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}>
              <span
                className="status-badge status-badge--info"
                title={user.email}
              >
                {user.fullName} ({user.role})
              </span>
              <button
                type="button"
                className="btn btn-ghost"
                onClick={onLogout}
                aria-label="Sign out"
              >
                <LogOut size={18} aria-hidden="true" />
                <span className="sr-only">Sign out</span>
              </button>
            </div>
          )}
        </nav>
      </div>
    </header>
  );
}
