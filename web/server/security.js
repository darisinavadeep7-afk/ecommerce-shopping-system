import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;
const PHONE_REGEX = /^[0-9+\-\s()]{7,20}$/;

export class HttpError extends Error {
  constructor(status, message, code = 'ERROR') {
    super(message);
    this.status = status;
    this.code = code;
  }
}

export function getOrCreateSessionSecret() {
  if (process.env.SHOPSPHERE_SESSION_SECRET) {
    return process.env.SHOPSPHERE_SESSION_SECRET;
  }
  const dataDir = process.env.SHOPSPHERE_DB_PATH
    ? path.dirname(process.env.SHOPSPHERE_DB_PATH)
    : path.join(__dirname, 'data');
  const secretPath = path.join(dataDir, '.session-secret');
  fs.mkdirSync(path.dirname(secretPath), { recursive: true });
  if (fs.existsSync(secretPath)) {
    return fs.readFileSync(secretPath, 'utf8').trim();
  }
  const generated = crypto.randomBytes(32).toString('hex');
  fs.writeFileSync(secretPath, generated, { encoding: 'utf8', mode: 0o600 });
  return generated;
}

export function hashPassword(plainPassword) {
  const salt = crypto.randomBytes(16).toString('hex');
  const derived = crypto.scryptSync(plainPassword, salt, 64).toString('hex');
  return `scrypt$${salt}$${derived}`;
}

export function verifyPassword(plainPassword, storedHash) {
  if (!storedHash || typeof storedHash !== 'string') return false;
  const parts = storedHash.split('$');
  if (parts.length !== 3 || parts[0] !== 'scrypt') return false;
  const [, salt, expectedHex] = parts;
  const actualBuf = crypto.scryptSync(plainPassword, salt, 64);
  const expectedBuf = Buffer.from(expectedHex, 'hex');
  if (actualBuf.length !== expectedBuf.length) return false;
  return crypto.timingSafeEqual(actualBuf, expectedBuf);
}

export function signSessionToken(payload, secret) {
  const data = Buffer.from(JSON.stringify(payload), 'utf8').toString('base64url');
  const sig = crypto.createHmac('sha256', secret).update(data).digest('base64url');
  return `${data}.${sig}`;
}

export function verifySessionToken(token, secret) {
  if (!token || typeof token !== 'string') return null;
  const dotIdx = token.indexOf('.');
  if (dotIdx <= 0) return null;
  const data = token.slice(0, dotIdx);
  const sig = token.slice(dotIdx + 1);
  const expectedSig = crypto.createHmac('sha256', secret).update(data).digest('base64url');
  const sigBuf = Buffer.from(sig);
  const expectedBuf = Buffer.from(expectedSig);
  if (sigBuf.length !== expectedBuf.length || !crypto.timingSafeEqual(sigBuf, expectedBuf)) {
    return null;
  }
  try {
    const parsed = JSON.parse(Buffer.from(data, 'base64url').toString('utf8'));
    if (!parsed || typeof parsed.userId !== 'number' || (parsed.exp && Date.now() > parsed.exp)) {
      return null;
    }
    return parsed;
  } catch {
    return null;
  }
}

export function parseCookies(cookieHeader) {
  const out = {};
  if (!cookieHeader) return out;
  for (const part of cookieHeader.split(';')) {
    const idx = part.indexOf('=');
    if (idx <= 0) continue;
    const k = part.slice(0, idx).trim();
    const v = part.slice(idx + 1).trim();
    try {
      out[k] = decodeURIComponent(v);
    } catch {
      out[k] = v;
    }
  }
  return out;
}

export function requireNonBlank(value, fieldName, maxLength = 255) {
  if (typeof value !== 'string' || value.trim().length === 0) {
    throw new HttpError(400, `${fieldName} is required.`, 'VALIDATION_ERROR');
  }
  const trimmed = value.trim();
  if (trimmed.length > maxLength) {
    throw new HttpError(400, `${fieldName} must be at most ${maxLength} characters.`, 'VALIDATION_ERROR');
  }
  return trimmed;
}

export function validateEmail(email) {
  const trimmed = requireNonBlank(email, 'Email', 150).toLowerCase();
  if (!EMAIL_REGEX.test(trimmed)) {
    throw new HttpError(400, 'Please enter a valid email address.', 'VALIDATION_ERROR');
  }
  return trimmed;
}

export function validatePassword(password) {
  if (typeof password !== 'string' || password.length < 6 || password.length > 128) {
    throw new HttpError(400, 'Password must be between 6 and 128 characters.', 'VALIDATION_ERROR');
  }
  return password;
}

export function validatePhone(phone) {
  if (phone == null || String(phone).trim() === '') return null;
  const trimmed = String(phone).trim();
  if (!PHONE_REGEX.test(trimmed)) {
    throw new HttpError(400, 'Phone number must be 7-20 valid characters.', 'VALIDATION_ERROR');
  }
  return trimmed;
}

export function validatePrice(price) {
  const num = Number(price);
  if (!Number.isFinite(num) || num < 0) {
    throw new HttpError(400, 'Price must be a valid non-negative number.', 'VALIDATION_ERROR');
  }
  return Math.round(num * 100) / 100;
}

export function validateStock(stock) {
  const num = Number(stock);
  if (!Number.isInteger(num) || num < 0) {
    throw new HttpError(400, 'Stock quantity must be a non-negative integer.', 'VALIDATION_ERROR');
  }
  return num;
}

export function sanitizeUser(row) {
  if (!row) return null;
  return {
    id: row.user_id,
    fullName: row.full_name,
    email: row.email,
    phone: row.phone,
    address: row.address,
    role: row.role,
    isActive: Boolean(row.is_active),
    createdAt: row.created_at,
  };
}
