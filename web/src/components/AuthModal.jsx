import React, { useEffect, useRef, useState } from 'react';
import { X } from 'lucide-react';
import { apiRequest } from '../lib/api';

export default function AuthModal({ initialTab = 'login', hasAdmin, onClose, onAuthenticated }) {
  const [tab, setTab] = useState(initialTab);
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [phone, setPhone] = useState('');
  const [address, setAddress] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const closeRef = useRef(null);

  useEffect(() => {
    setTab(initialTab);
    setError('');
  }, [initialTab]);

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
    setSubmitting(true);
    try {
      let data;
      if (tab === 'login') {
        data = await apiRequest('/auth/login', {
          method: 'POST',
          body: { email, password },
        });
      } else if (tab === 'register') {
        data = await apiRequest('/auth/register', {
          method: 'POST',
          body: { fullName, email, password, phone, address },
        });
      } else {
        data = await apiRequest('/auth/bootstrap-admin', {
          method: 'POST',
          body: { fullName, email, password },
        });
      }
      onAuthenticated(data.user);
      onClose();
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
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
        aria-labelledby="auth-modal-title"
      >
        <div className="modal-header">
          <h2 id="auth-modal-title">
            {tab === 'login'
              ? 'Sign in to ShopSphere'
              : tab === 'register'
              ? 'Create Customer Account'
              : 'Initialize First Admin'}
          </h2>
          <button
            ref={closeRef}
            type="button"
            className="icon-btn"
            onClick={onClose}
            aria-label="Close authentication modal"
          >
            <X size={20} />
          </button>
        </div>

        <div className="tab-row" role="tablist" aria-label="Account actions">
          <button
            type="button"
            role="tab"
            aria-selected={tab === 'login'}
            className={`pill-btn ${tab === 'login' ? 'is-active' : ''}`}
            onClick={() => {
              setTab('login');
              setError('');
            }}
          >
            Sign In
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={tab === 'register'}
            className={`pill-btn ${tab === 'register' ? 'is-active' : ''}`}
            onClick={() => {
              setTab('register');
              setError('');
            }}
          >
            Register
          </button>
          {!hasAdmin && (
            <button
              type="button"
              role="tab"
              aria-selected={tab === 'admin-setup'}
              className={`pill-btn ${tab === 'admin-setup' ? 'is-active' : ''}`}
              onClick={() => {
                setTab('admin-setup');
                setError('');
              }}
            >
              Setup Admin
            </button>
          )}
        </div>

        {error && (
          <div className="alert alert--error" role="alert">
            {error}
          </div>
        )}

        <form className="form-stack" onSubmit={handleSubmit}>
          {tab !== 'login' && (
            <div className="form-field">
              <label htmlFor="auth-name">Full Name</label>
              <input
                id="auth-name"
                className="text-input"
                type="text"
                required
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                placeholder="e.g. Aarav Sharma"
              />
            </div>
          )}

          <div className="form-field">
            <label htmlFor="auth-email">Email Address</label>
            <input
              id="auth-email"
              className="text-input"
              type="email"
              required
              autoComplete="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@example.com"
            />
          </div>

          <div className="form-field">
            <label htmlFor="auth-password">Password</label>
            <input
              id="auth-password"
              className="text-input"
              type="password"
              required
              minLength={6}
              autoComplete={tab === 'login' ? 'current-password' : 'new-password'}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Minimum 6 characters"
            />
          </div>

          {tab === 'register' && (
            <>
              <div className="form-field">
                <label htmlFor="auth-phone">Phone (optional)</label>
                <input
                  id="auth-phone"
                  className="text-input"
                  type="tel"
                  value={phone}
                  onChange={(e) => setPhone(e.target.value)}
                  placeholder="+91 9876543210"
                />
              </div>
              <div className="form-field">
                <label htmlFor="auth-address">Default Shipping Address (optional)</label>
                <input
                  id="auth-address"
                  className="text-input"
                  type="text"
                  value={address}
                  onChange={(e) => setAddress(e.target.value)}
                  placeholder="42 MG Road, Bengaluru"
                />
              </div>
            </>
          )}

          {tab === 'admin-setup' && (
            <p style={{ margin: 0, fontSize: '0.85rem', color: 'var(--muted)' }}>
              One-time setup: creates the first Administrator account for inventory &amp; order management. Once created, this tab locks automatically.
            </p>
          )}

          <button type="submit" className="btn btn-primary" disabled={submitting}>
            {submitting
              ? 'Please wait...'
              : tab === 'login'
              ? 'Sign In'
              : tab === 'register'
              ? 'Create Account'
              : 'Create Admin Account'}
          </button>
        </form>
      </div>
    </div>
  );
}
