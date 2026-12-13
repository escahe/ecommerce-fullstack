import Button from '@mui/material/Button'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { useRouteError } from 'react-router'

/** Shown when a page crashes. The error is logged for developers, never shown to users. */
export function ErrorPage() {
  const error = useRouteError()
  console.error(error)
  return (
    <Stack spacing={2} sx={{ py: 8, px: 2, alignItems: 'center', textAlign: 'center' }}>
      <Typography component="h1" variant="h4">
        Something went wrong
      </Typography>
      <Typography color="text.secondary">Reload the page or try again in a moment.</Typography>
      <Button variant="contained" href="/">
        Go to the home page
      </Button>
    </Stack>
  )
}
