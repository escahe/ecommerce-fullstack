import { createSlice, type PayloadAction } from '@reduxjs/toolkit'

export type Role = 'CUSTOMER' | 'ADMIN'

export interface SessionUser {
  email: string
  fullName: string
  role: Role
}

/** The body of a successful login or registration. */
export interface AuthResponse {
  accessToken: string
  tokenType: 'Bearer'
  expiresIn: number
  user: SessionUser
}

export interface AuthState {
  token: string | null
  /** Epoch milliseconds; the token is not used after this moment. */
  expiresAt: number | null
  user: SessionUser | null
  /** Set when the session ended on its own, so the login page can say why. */
  sessionExpired: boolean
}

export const signedOut: AuthState = { token: null, expiresAt: null, user: null, sessionExpired: false }

const authSlice = createSlice({
  name: 'auth',
  initialState: signedOut,
  reducers: {
    credentialsReceived: {
      reducer(_state, action: PayloadAction<{ response: AuthResponse; receivedAt: number }>) {
        const { response, receivedAt } = action.payload
        return {
          token: response.accessToken,
          expiresAt: receivedAt + response.expiresIn * 1000,
          user: response.user,
          sessionExpired: false,
        }
      },
      prepare(response: AuthResponse) {
        return { payload: { response, receivedAt: Date.now() } }
      },
    },
    loggedOut(_state, action: PayloadAction<{ expired?: boolean } | undefined>) {
      return { ...signedOut, sessionExpired: action.payload?.expired ?? false }
    },
  },
})

export const { credentialsReceived, loggedOut } = authSlice.actions
export const authReducer = authSlice.reducer

type WithAuth = { auth: AuthState }

export function selectIsAuthenticated(state: WithAuth, now: number = Date.now()): boolean {
  return state.auth.token !== null && state.auth.expiresAt !== null && state.auth.expiresAt > now
}

export const selectCurrentUser = (state: WithAuth) => state.auth.user
