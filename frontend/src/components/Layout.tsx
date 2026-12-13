import AccountCircleIcon from '@mui/icons-material/AccountCircle'
import ShoppingCartIcon from '@mui/icons-material/ShoppingCart'
import AppBar from '@mui/material/AppBar'
import Badge from '@mui/material/Badge'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Container from '@mui/material/Container'
import Divider from '@mui/material/Divider'
import IconButton from '@mui/material/IconButton'
import ListItemText from '@mui/material/ListItemText'
import Menu from '@mui/material/Menu'
import MenuItem from '@mui/material/MenuItem'
import Toolbar from '@mui/material/Toolbar'
import Typography from '@mui/material/Typography'
import { useEffect, useState } from 'react'
import { Outlet, Link as RouterLink, useNavigate } from 'react-router'

import { useAppDispatch, useAppSelector } from '../app/hooks'
import { loggedOut, selectCurrentUser, selectIsAuthenticated } from '../features/auth/authSlice'
import { selectCartCount } from '../features/cart/cartSlice'

/** App bar (brand, cart with its item count, account menu) above every page. */
export function Layout() {
  useSessionExpiry()
  return (
    <Box sx={{ minHeight: '100vh', display: 'flex', flexDirection: 'column' }}>
      <AppBar position="sticky" color="primary">
        <Toolbar sx={{ gap: 1 }}>
          <Typography
            component={RouterLink}
            to="/"
            variant="h6"
            sx={{ color: 'inherit', textDecoration: 'none', fontWeight: 700, flexGrow: 1 }}
          >
            Shop
          </Typography>
          <CartButton />
          <AccountMenu />
        </Toolbar>
      </AppBar>
      <Container component="main" maxWidth="lg" sx={{ py: { xs: 2, sm: 4 }, flexGrow: 1 }}>
        <Outlet />
      </Container>
    </Box>
  )
}

function CartButton() {
  const count = useAppSelector(selectCartCount)
  const label = count === 1 ? 'Cart, 1 item' : `Cart, ${count} items`
  return (
    <IconButton color="inherit" component={RouterLink} to="/cart" aria-label={label}>
      <Badge badgeContent={count} color="secondary" max={99}>
        <ShoppingCartIcon />
      </Badge>
    </IconButton>
  )
}

function AccountMenu() {
  const authenticated = useAppSelector((state) => selectIsAuthenticated(state))
  const user = useAppSelector(selectCurrentUser)
  const dispatch = useAppDispatch()
  const navigate = useNavigate()
  const [anchor, setAnchor] = useState<HTMLElement | null>(null)

  if (!authenticated || !user) {
    // Both stay visible at every width; on small screens they only get more compact.
    const compact = { px: { xs: 1, sm: 2 }, minWidth: 0, whiteSpace: 'nowrap' } as const
    return (
      <>
        <Button color="inherit" component={RouterLink} to="/login" sx={compact}>
          Log in
        </Button>
        <Button color="inherit" variant="outlined" component={RouterLink} to="/register" sx={compact}>
          Sign up
        </Button>
      </>
    )
  }

  const close = () => setAnchor(null)
  return (
    <>
      <IconButton
        color="inherit"
        aria-label="Account menu"
        aria-controls={anchor ? 'account-menu' : undefined}
        aria-haspopup="true"
        aria-expanded={anchor ? 'true' : undefined}
        onClick={(event) => setAnchor(event.currentTarget)}
      >
        <AccountCircleIcon />
      </IconButton>
      <Menu id="account-menu" anchorEl={anchor} open={Boolean(anchor)} onClose={close}>
        <MenuItem disabled>
          <ListItemText primary={user.fullName} secondary={user.email} />
        </MenuItem>
        <Divider />
        <MenuItem
          onClick={() => {
            close()
            navigate('/account')
          }}
        >
          My account
        </MenuItem>
        {user.role === 'CUSTOMER' && (
          <MenuItem
            onClick={() => {
              close()
              navigate('/orders')
            }}
          >
            My orders
          </MenuItem>
        )}
        <MenuItem
          onClick={() => {
            close()
            dispatch(loggedOut())
            navigate('/')
          }}
        >
          Log out
        </MenuItem>
      </Menu>
    </>
  )
}

/** Ends the session when the token's lifetime is over, even if no request fails. */
function useSessionExpiry() {
  const expiresAt = useAppSelector((state) => state.auth.expiresAt)
  const dispatch = useAppDispatch()
  useEffect(() => {
    if (expiresAt === null) {
      return
    }
    const timer = setTimeout(() => dispatch(loggedOut({ expired: true })), Math.max(0, expiresAt - Date.now()))
    return () => clearTimeout(timer)
  }, [expiresAt, dispatch])
}
