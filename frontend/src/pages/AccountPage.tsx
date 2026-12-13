import Alert from '@mui/material/Alert'
import Paper from '@mui/material/Paper'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'

import { errorMessage } from '../api/problem'
import { useMeQuery } from '../features/auth/authApi'

/** The signed-in user, as the server knows it (GET /api/auth/me). */
export function AccountPage() {
  const { data: user, isLoading, error } = useMeQuery()
  return (
    <Paper variant="outlined" sx={{ maxWidth: 560, p: { xs: 3, sm: 4 } }}>
      <Typography component="h1" variant="h5" gutterBottom>
        My account
      </Typography>
      {isLoading && (
        <Stack spacing={1} aria-label="Loading account">
          <Skeleton width="60%" />
          <Skeleton width="80%" />
        </Stack>
      )}
      {error && <Alert severity="error">{errorMessage(error)}</Alert>}
      {user && (
        <Stack spacing={1}>
          <Typography>
            <strong>Name:</strong> {user.fullName}
          </Typography>
          <Typography>
            <strong>Email:</strong> {user.email}
          </Typography>
          <Typography>
            <strong>Account type:</strong> {user.role === 'ADMIN' ? 'Administrator' : 'Customer'}
          </Typography>
        </Stack>
      )}
    </Paper>
  )
}
