import Button from '@mui/material/Button'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { Link as RouterLink } from 'react-router'

import { useAppSelector } from '../app/hooks'
import { selectCurrentUser, selectIsAuthenticated } from '../features/auth/authSlice'

export function HomePage() {
  const authenticated = useAppSelector((state) => selectIsAuthenticated(state))
  const user = useAppSelector(selectCurrentUser)
  return (
    <Stack spacing={2} sx={{ py: { xs: 4, sm: 8 }, textAlign: 'center', alignItems: 'center' }}>
      <Typography component="h1" variant="h3" sx={{ fontWeight: 700 }}>
        {authenticated && user ? `Welcome back, ${user.fullName}` : 'Welcome to the shop'}
      </Typography>
      <Typography color="text.secondary" sx={{ maxWidth: 560 }}>
        Electronics, books, kitchen, sports and clothing, with prices and stock always checked when you order.
      </Typography>
      {!authenticated && (
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
          <Button variant="contained" size="large" component={RouterLink} to="/register">
            Create an account
          </Button>
          <Button variant="outlined" size="large" component={RouterLink} to="/login">
            Log in
          </Button>
        </Stack>
      )}
    </Stack>
  )
}
