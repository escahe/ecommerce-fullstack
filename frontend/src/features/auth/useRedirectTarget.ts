import { useLocation } from 'react-router'

/** Where to go after signing in: the protected page that sent the user here, or home. */
export function useRedirectTarget(): string {
  const location = useLocation()
  const from = (location.state as { from?: { pathname?: string } } | null)?.from?.pathname
  // Only in-app paths: never an absolute or protocol-relative URL taken from navigation state.
  return from && from.startsWith('/') && !from.startsWith('//') ? from : '/'
}
