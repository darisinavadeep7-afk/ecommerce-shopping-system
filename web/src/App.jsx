import React, { useCallback, useEffect, useState } from 'react';
import { apiRequest } from './lib/api';
import Navbar from './components/Navbar';
import ProductCard from './components/ProductCard';
import ProductModal from './components/ProductModal';
import CartDrawer from './components/CartDrawer';
import AuthModal from './components/AuthModal';
import OrdersView from './components/OrdersView';
import AdminDashboard from './components/AdminDashboard';

export default function App() {
  const [user, setUser] = useState(null);
  const [hasAdmin, setHasAdmin] = useState(true);
  const [view, setView] = useState('store'); // 'store' | 'orders' | 'admin'
  const [categories, setCategories] = useState([]);
  const [products, setProducts] = useState([]);
  const [selectedCategory, setSelectedCategory] = useState('all');
  const [searchQuery, setSearchQuery] = useState('');
  const [sortBy, setSortBy] = useState('featured');
  const [loadingCatalog, setLoadingCatalog] = useState(true);

  const [cart, setCart] = useState({ items: [], itemCount: 0, subtotal: 0, grandTotal: 0 });
  const [cartOpen, setCartOpen] = useState(false);
  const [orders, setOrders] = useState([]);
  const [loadingOrders, setLoadingOrders] = useState(false);

  const [inspectProduct, setInspectProduct] = useState(null);
  const [authModalTab, setAuthModalTab] = useState(null);
  const [pendingCartAction, setPendingCartAction] = useState(null);
  const [addingProductId, setAddingProductId] = useState(null);
  const [toast, setToast] = useState('');

  const showToast = useCallback((msg) => {
    setToast(msg);
  }, []);

  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(() => setToast(''), 3500);
    return () => clearTimeout(t);
  }, [toast]);

  const loadCatalog = useCallback(async () => {
    setLoadingCatalog(true);
    try {
      const params = new URLSearchParams();
      if (selectedCategory !== 'all') params.set('categoryId', String(selectedCategory));
      if (searchQuery.trim()) params.set('q', searchQuery.trim());
      if (sortBy !== 'featured') params.set('sort', sortBy);

      const [catsRes, prodsRes] = await Promise.all([
        apiRequest('/categories'),
        apiRequest(`/products?${params.toString()}`),
      ]);
      setCategories(catsRes.categories);
      setProducts(prodsRes.products);
    } catch (err) {
      showToast(err.message);
    } finally {
      setLoadingCatalog(false);
    }
  }, [selectedCategory, searchQuery, sortBy, showToast]);

  const loadCart = useCallback(async () => {
    try {
      const data = await apiRequest('/cart');
      setCart(data.cart);
    } catch {
      setCart({ items: [], itemCount: 0, subtotal: 0, grandTotal: 0 });
    }
  }, []);

  const loadOrders = useCallback(async () => {
    setLoadingOrders(true);
    try {
      const data = await apiRequest('/orders');
      setOrders(data.orders);
    } catch (err) {
      showToast(err.message);
    } finally {
      setLoadingOrders(false);
    }
  }, [showToast]);

  useEffect(() => {
    async function bootstrapSession() {
      try {
        const [meRes, bootRes] = await Promise.all([
          apiRequest('/auth/me'),
          apiRequest('/auth/bootstrap-status'),
        ]);
        setUser(meRes.user);
        setHasAdmin(bootRes.hasAdmin);
        if (meRes.user?.role === 'CUSTOMER') {
          loadCart();
        }
      } catch {
        // ignore startup error
      }
    }
    bootstrapSession();
  }, [loadCart]);

  useEffect(() => {
    loadCatalog();
  }, [loadCatalog]);

  useEffect(() => {
    if (view === 'orders' && user?.role === 'CUSTOMER') {
      loadOrders();
    }
  }, [view, user, loadOrders]);

  async function addToCart(product, quantity = 1) {
    if (!user) {
      setPendingCartAction({ product, quantity });
      setAuthModalTab('login');
      showToast('Sign in or create a customer account to add items to your cart.');
      return;
    }
    if (user.role !== 'CUSTOMER') {
      showToast('Admin accounts cannot place customer orders.');
      return;
    }

    setAddingProductId(product.id);
    try {
      const data = await apiRequest('/cart/items', {
        method: 'POST',
        body: { productId: product.id, quantity },
      });
      setCart(data.cart);
      showToast(`Added ${quantity} × ${product.name} to cart.`);
    } catch (err) {
      showToast(err.message);
    } finally {
      setAddingProductId(null);
    }
  }

  async function handleAuthenticated(loggedInUser) {
    setUser(loggedInUser);
    if (loggedInUser.role === 'ADMIN') {
      setHasAdmin(true);
      setCart({ items: [], itemCount: 0, subtotal: 0, grandTotal: 0 });
      setView('admin');
      setPendingCartAction(null);
      showToast(`Welcome back, ${loggedInUser.fullName}.`);
      return;
    }

    await loadCart();
    if (pendingCartAction) {
      const { product, quantity } = pendingCartAction;
      setPendingCartAction(null);
      try {
        const data = await apiRequest('/cart/items', {
          method: 'POST',
          body: { productId: product.id, quantity },
        });
        setCart(data.cart);
        setCartOpen(true);
        showToast(`Added ${product.name} to your cart.`);
      } catch (err) {
        showToast(err.message);
      }
    } else {
      showToast(`Signed in as ${loggedInUser.fullName}.`);
    }
  }

  async function handleLogout() {
    await apiRequest('/auth/logout', { method: 'POST' });
    setUser(null);
    setCart({ items: [], itemCount: 0, subtotal: 0, grandTotal: 0 });
    setOrders([]);
    setView('store');
    showToast('Signed out.');
  }

  return (
    <>
      <a href="#main-content" className="skip-link">
        Skip to main content
      </a>

      <Navbar
        user={user}
        view={view}
        onNavigate={(next) => setView(next)}
        searchQuery={searchQuery}
        onSearchChange={setSearchQuery}
        cartCount={cart.itemCount}
        onOpenCart={() => setCartOpen(true)}
        onOpenAuth={(tab) => setAuthModalTab(tab)}
        onLogout={handleLogout}
      />

      <main id="main-content" className="main-content container">
        {!hasAdmin && !user && (
          <div className="setup-banner" role="region" aria-label="First-run admin setup">
            <div className="setup-banner__text">
              <strong>First-time setup:</strong> No administrator account exists yet. Initialize an Admin account to manage inventory &amp; orders.
            </div>
            <button
              type="button"
              className="btn btn-primary btn-sm"
              onClick={() => setAuthModalTab('admin-setup')}
            >
              Setup First Admin
            </button>
          </div>
        )}

        {view === 'store' && (
          <>
            <section className="hero-strip" aria-labelledby="store-heading">
              <div>
                <h1 id="store-heading">ShopSphere Curated Storefront</h1>
                <p>
                  Electronics, apparel, software engineering books, appliances, and everyday carry — backed by atomic inventory locking and instant plain-text receipts.
                </p>
              </div>
              <div className="hero-pills" aria-hidden="true">
                <span className="hero-pill">5 Categories</span>
                <span className="hero-pill">Atomic Checkout</span>
                <span className="hero-pill">Live Stock Sync</span>
              </div>
            </section>

            <div className="catalog-toolbar">
              <div className="category-pills" role="group" aria-label="Filter by category">
                <button
                  type="button"
                  className={`pill-btn ${selectedCategory === 'all' ? 'is-active' : ''}`}
                  onClick={() => setSelectedCategory('all')}
                >
                  All Products
                </button>
                {categories.map((cat) => (
                  <button
                    key={cat.id}
                    type="button"
                    className={`pill-btn ${selectedCategory === cat.id ? 'is-active' : ''}`}
                    onClick={() => setSelectedCategory(cat.id)}
                  >
                    {cat.name}
                  </button>
                ))}
              </div>

              <div className="sort-group">
                <label htmlFor="catalog-sort">Sort by</label>
                <select
                  id="catalog-sort"
                  className="select-input"
                  value={sortBy}
                  onChange={(e) => setSortBy(e.target.value)}
                >
                  <option value="featured">Featured</option>
                  <option value="price_asc">Price: Low to High</option>
                  <option value="price_desc">Price: High to Low</option>
                  <option value="name_asc">Name: A to Z</option>
                </select>
              </div>
            </div>

            {loadingCatalog ? (
              <div className="panel-card">Loading catalog...</div>
            ) : products.length === 0 ? (
              <div className="empty-state">
                <p style={{ fontWeight: 700, color: 'var(--ink)' }}>No matching products</p>
                <p style={{ marginBottom: 16 }}>Try clearing your search or choosing another category.</p>
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => {
                    setSelectedCategory('all');
                    setSearchQuery('');
                  }}
                >
                  Reset Filters
                </button>
              </div>
            ) : (
              <div className="product-grid">
                {products.map((product) => (
                  <ProductCard
                    key={product.id}
                    product={product}
                    canShop={user?.role === 'CUSTOMER'}
                    busy={addingProductId === product.id}
                    onInspect={setInspectProduct}
                    onAddToCart={addToCart}
                  />
                ))}
              </div>
            )}
          </>
        )}

        {view === 'orders' && user?.role === 'CUSTOMER' && (
          <OrdersView
            orders={orders}
            loading={loadingOrders}
            onBrowseStore={() => setView('store')}
          />
        )}

        {view === 'admin' && user?.role === 'ADMIN' && (
          <AdminDashboard
            categories={categories}
            onCatalogMutated={loadCatalog}
            onNotify={showToast}
          />
        )}
      </main>

      <ProductModal
        product={inspectProduct}
        user={user}
        onClose={() => setInspectProduct(null)}
        onAddToCart={addToCart}
      />

      <CartDrawer
        open={cartOpen}
        cart={cart}
        user={user}
        onClose={() => setCartOpen(false)}
        onCartUpdated={setCart}
        onOrderPlaced={async () => {
          setCart({ items: [], itemCount: 0, subtotal: 0, grandTotal: 0 });
          await loadCatalog();
          showToast('Order confirmed!');
        }}
      />

      {authModalTab && (
        <AuthModal
          initialTab={authModalTab}
          hasAdmin={hasAdmin}
          onClose={() => {
            setAuthModalTab(null);
            setPendingCartAction(null);
          }}
          onAuthenticated={handleAuthenticated}
        />
      )}

      <div className="toast-region" aria-live="polite" aria-atomic="true">
        {toast && <div className="toast">{toast}</div>}
      </div>
    </>
  );
}
