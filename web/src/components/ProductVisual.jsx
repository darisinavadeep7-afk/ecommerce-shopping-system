import React from 'react';
import {
  Headphones,
  Mouse,
  Keyboard,
  Monitor,
  Shirt,
  BookOpen,
  Coffee,
  Flame,
  Blend,
  Backpack,
  Watch,
  Wallet,
  Package,
} from 'lucide-react';

const CATEGORY_THEMES = {
  Electronics: { bg: '#EFF6FF', accent: '#1D4ED8', ring: '#BFDBFE' },
  Clothing: { bg: '#F0FDF4', accent: '#15803D', ring: '#BBF7D0' },
  Books: { bg: '#FFFBEB', accent: '#B45309', ring: '#FDE68A' },
  'Home Appliances': { bg: '#FEF2F2', accent: '#B91C1C', ring: '#FECACA' },
  Accessories: { bg: '#F5F3FF', accent: '#6D28D9', ring: '#DDD6FE' },
};

function pickIcon(name = '', categoryName = '') {
  const n = name.toLowerCase();
  if (n.includes('headphone')) return Headphones;
  if (n.includes('mouse')) return Mouse;
  if (n.includes('keyboard')) return Keyboard;
  if (n.includes('monitor')) return Monitor;
  if (n.includes('shirt') || n.includes('hoodie') || n.includes('chino') || categoryName === 'Clothing') return Shirt;
  if (n.includes('java') || n.includes('clean code') || n.includes('designing') || categoryName === 'Books') return BookOpen;
  if (n.includes('espresso') || n.includes('coffee')) return Coffee;
  if (n.includes('air fryer')) return Flame;
  if (n.includes('mixer')) return Blend;
  if (n.includes('backpack')) return Backpack;
  if (n.includes('watch')) return Watch;
  if (n.includes('wallet')) return Wallet;
  return Package;
}

export default function ProductVisual({ product, size = 'card' }) {
  const theme = CATEGORY_THEMES[product.categoryName] || {
    bg: '#F1F5F9',
    accent: '#334155',
    ring: '#CBD5E1',
  };
  const Icon = pickIcon(product.name, product.categoryName);
  const iconSize = size === 'modal' ? 72 : 48;

  return (
    <div
      className={`product-visual product-visual--${size}`}
      style={{ '--pv-bg': theme.bg, '--pv-accent': theme.accent, '--pv-ring': theme.ring }}
      aria-hidden="true"
    >
      <div className="product-visual__badge-ring">
        <Icon size={iconSize} strokeWidth={1.65} />
      </div>
      <span className="product-visual__cat">{product.categoryName}</span>
    </div>
  );
}
