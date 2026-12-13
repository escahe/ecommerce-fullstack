import { ThemeProvider } from '@mui/material/styles'
import { render } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Provider } from 'react-redux'
import { createMemoryRouter, RouterProvider } from 'react-router'

import { routes } from '../app/routes'
import { setupStore, type RootState } from '../app/store'
import { theme } from '../app/theme'
import { signedOut, type AuthResponse, type AuthState, type SessionUser } from '../features/auth/authSlice'

export const JANE: SessionUser = { email: 'jane@example.com', fullName: 'Jane Doe', role: 'CUSTOMER' }

/** A session as the store holds it after login, valid for `validForMs`. */
export function signedIn(user: SessionUser = JANE, validForMs = 15 * 60_000): AuthState {
  return { token: 'test-token', expiresAt: Date.now() + validForMs, user, sessionExpired: false }
}

export function authResponse(user: SessionUser = JANE): AuthResponse {
  return { accessToken: 'new-token', tokenType: 'Bearer', expiresIn: 900, user }
}

/** Renders the whole app (store, theme, every route) at `path`. */
export function renderApp(path = '/', auth: AuthState = signedOut, state: Partial<RootState> = {}) {
  const store = setupStore({ auth, ...state })
  const router = createMemoryRouter(routes, { initialEntries: [path] })
  const user = userEvent.setup()
  const view = render(
    <Provider store={store}>
      <ThemeProvider theme={theme}>
        <RouterProvider router={router} />
      </ThemeProvider>
    </Provider>,
  )
  return { store, router, user, ...view }
}
