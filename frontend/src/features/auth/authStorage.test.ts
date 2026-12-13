import { describe, expect, it } from 'vitest'

import { authReducer, credentialsReceived, loggedOut, selectIsAuthenticated, signedOut } from './authSlice'
import { loadAuth, saveAuth, STORAGE_KEY } from './authStorage'

const user = { email: 'jane@example.com', fullName: 'Jane', role: 'CUSTOMER' as const }

describe('auth slice', () => {
  it('stores the token with its expiry and clears it on logout', () => {
    const state = authReducer(
      signedOut,
      credentialsReceived({ accessToken: 't', tokenType: 'Bearer', expiresIn: 900, user }),
    )
    expect(state.token).toBe('t')
    expect(state.expiresAt).toBeGreaterThan(Date.now() + 899_000)
    expect(selectIsAuthenticated({ auth: state })).toBe(true)
    expect(selectIsAuthenticated({ auth: state }, state.expiresAt!)).toBe(false)

    const out = authReducer(state, loggedOut({ expired: true }))
    expect(out).toEqual({ ...signedOut, sessionExpired: true })
    expect(authReducer(state, loggedOut()).sessionExpired).toBe(false)
  })
})

describe('session storage', () => {
  it('round-trips a valid session without the transient flag', () => {
    const session = { token: 't', expiresAt: Date.now() + 60_000, user, sessionExpired: true }
    saveAuth(session)
    expect(loadAuth()).toEqual({ ...session, sessionExpired: false })
  })

  it('drops an expired session', () => {
    saveAuth({ token: 't', expiresAt: Date.now() - 1, user, sessionExpired: false })
    expect(loadAuth()).toEqual(signedOut)
    expect(localStorage.getItem(STORAGE_KEY)).toBeNull()
  })

  it.each([
    'not json',
    JSON.stringify({ token: 't' }),
    JSON.stringify({ token: 't', expiresAt: Date.now() + 60_000, user: { ...user, role: 'ROOT' } }),
    JSON.stringify(null),
  ])('ignores a stored value that is not a session: %s', (raw) => {
    localStorage.setItem(STORAGE_KEY, raw)
    expect(loadAuth()).toEqual(signedOut)
  })

  it('removes the entry when signed out', () => {
    saveAuth({ token: 't', expiresAt: Date.now() + 60_000, user, sessionExpired: false })
    saveAuth(signedOut)
    expect(localStorage.getItem(STORAGE_KEY)).toBeNull()
  })

  it('survives storage that throws', () => {
    const broken = {
      getItem: () => {
        throw new Error('denied')
      },
      setItem: () => {
        throw new Error('full')
      },
    } as unknown as Storage
    expect(loadAuth(broken)).toEqual(signedOut)
    expect(() => saveAuth({ token: 't', expiresAt: 1, user, sessionExpired: false }, broken)).not.toThrow()
  })
})
