import { JwtUser } from '../models/api.model';

export function generateUuid(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    const v = c === 'x' ? r : (r & 0x3) | 0x8;
    return v.toString(16);
  });
}

export function formatMoneyCents(cents: number | null | undefined, currency = 'USD'): string {
  const safeCents = typeof cents === 'number' && Number.isFinite(cents) ? cents : 0;
  try {
    return new Intl.NumberFormat('en-US', {
      style: 'currency',
      currency: currency || 'USD',
    }).format(safeCents / 100);
  } catch {
    return `$${(safeCents / 100).toFixed(2)}`;
  }
}

export function decodeJwt(token: string): JwtUser | null {
  try {
    const parts = token.split('.');
    if (parts.length !== 3) {
      return null;
    }
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
    const json = decodeURIComponent(
      atob(padded)
        .split('')
        .map((c) => `%${(`00${c.charCodeAt(0).toString(16)}`).slice(-2)}`)
        .join('')
    );
    const payload = JSON.parse(json) as Record<string, unknown>;
    const sub = typeof payload['sub'] === 'string' ? payload['sub'] : '';
    const email = typeof payload['email'] === 'string' ? payload['email'] : '';
    const rawRoles = payload['roles'];
    const roles = Array.isArray(rawRoles)
      ? rawRoles.filter((r): r is string => typeof r === 'string')
      : typeof rawRoles === 'string'
        ? [rawRoles]
        : [];
    const jti = typeof payload['jti'] === 'string' ? payload['jti'] : undefined;
    const exp = typeof payload['exp'] === 'number' ? payload['exp'] : undefined;
    if (!sub) {
      return null;
    }
    return { userId: sub, email, roles, jti, exp };
  } catch {
    return null;
  }
}

export function isJwtExpired(user: JwtUser | null, skewSeconds = 10): boolean {
  if (!user?.exp) {
    return false;
  }
  return Date.now() / 1000 >= user.exp - skewSeconds;
}
