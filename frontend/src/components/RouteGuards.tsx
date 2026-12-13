import Alert from '@mui/material/Alert'
import { Navigate, Outlet, useLocation } from 'react-router'

import { useAppSelector } from '../app/hooks'
import { selectIsAuthenticated, type Role } from '../features/auth/authSlice'

/**
 * Pages for signed-in users. A guest is sent to the login page and comes back
 * afterwards. This only shapes the UI: the server enforces every rule itself.
 */
export function RequireAuth({ role }: { role?: Role }) {
  const authenticated = useAppSelector((state) => selectIsAuthenticated(state))
  const user = useAppSelector((state) => state.auth.user)
  const location = useLocation()

  if (!authenticated) {
    return <Navigate to="/login" replace state={{ from: location }} />
  }
  if (role && user?.role !== role) {
    return <Alert severity="warning">This page is not available for your account.</Alert>
  }
  return <Outlet />
}

/** Login and registration: a signed-in user goes straight home. */
export function GuestOnly() {
  const authenticated = useAppSelector((state) => selectIsAuthenticated(state))
  return authenticated ? <Navigate to="/" replace /> : <Outlet />
}
