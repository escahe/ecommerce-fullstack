import { signedOut, type AuthState, type Role } from './authSlice'

export const STORAGE_KEY = 'ecommerce.auth'

/**
 * The session is kept in localStorage so a reload does not sign the user out.
 * Trade-off (documented in the README): a script running on the page could read
 * it, which the strict CSP and the 15-minute token lifetime limit. The alternative
 * is a refresh token in an httpOnly cookie plus an in-memory access token.
 */
export function loadAuth(storage: Storage = localStorage, now: number = Date.now()): AuthState {
  try {
    const raw = storage.getItem(STORAGE_KEY)
    if (!raw) {
      return signedOut
    }
    const value: unknown = JSON.parse(raw)
    if (!isStoredSession(value) || value.expiresAt <= now) {
      storage.removeItem(STORAGE_KEY)
      return signedOut
    }
    return { token: value.token, expiresAt: value.expiresAt, user: value.user, sessionExpired: false }
  } catch {
    // Corrupt or inaccessible storage: start signed out.
    return signedOut
  }
}

export function saveAuth(auth: AuthState, storage: Storage = localStorage): void {
  try {
    if (auth.token && auth.expiresAt && auth.user) {
      storage.setItem(
        STORAGE_KEY,
        JSON.stringify({ token: auth.token, expiresAt: auth.expiresAt, user: auth.user }),
      )
    } else {
      storage.removeItem(STORAGE_KEY)
    }
  } catch {
    // Storage full or disabled (private mode): the session lasts until the tab closes.
  }
}

interface StoredSession {
  token: string
  expiresAt: number
  user: { email: string; fullName: string; role: Role }
}

function isStoredSession(value: unknown): value is StoredSession {
  if (typeof value !== 'object' || value === null) {
    return false
  }
  const session = value as Record<string, unknown>
  const user = session.user as Record<string, unknown> | null | undefined
  return (
    typeof session.token === 'string' &&
    typeof session.expiresAt === 'number' &&
    typeof user === 'object' &&
    user !== null &&
    typeof user.email === 'string' &&
    typeof user.fullName === 'string' &&
    (user.role === 'CUSTOMER' || user.role === 'ADMIN')
  )
}
