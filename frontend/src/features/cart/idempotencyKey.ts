/**
 * A new random key for one checkout attempt: 32 hex characters (128 random bits),
 * inside the backend's pattern `^[A-Za-z0-9_-]{1,64}$`. `getRandomValues` is used
 * instead of `randomUUID` because it also works on pages that are not served over
 * HTTPS (for example the app opened by a LAN address in development).
 */
export function newIdempotencyKey(): string {
  const bytes = crypto.getRandomValues(new Uint8Array(16))
  return Array.from(bytes, (byte) => byte.toString(16).padStart(2, '0')).join('')
}
