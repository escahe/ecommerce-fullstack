import { zodResolver } from '@hookform/resolvers/zod'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Link from '@mui/material/Link'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link as RouterLink, useNavigate } from 'react-router'

import { useAppSelector } from '../../app/hooks'
import { AuthCard } from '../../components/AuthCard'
import { muiRegister } from '../../components/muiRegister'
import { applyServerErrors } from '../../components/serverErrors'
import { useLoginMutation } from './authApi'
import { loginSchema, type LoginForm } from './schemas'
import { useRedirectTarget } from './useRedirectTarget'

export function LoginPage() {
  const [login, { isLoading }] = useLoginMutation()
  const sessionExpired = useAppSelector((state) => state.auth.sessionExpired)
  const navigate = useNavigate()
  const target = useRedirectTarget()
  const [formError, setFormError] = useState<string | null>(null)
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<LoginForm>({ resolver: zodResolver(loginSchema), defaultValues: { email: '', password: '' } })

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null)
    try {
      await login(loginSchema.parse(values)).unwrap()
      navigate(target, { replace: true })
    } catch (error) {
      setFormError(applyServerErrors(error, setError, ['email', 'password']))
    }
  })

  return (
    <AuthCard title="Log in">
      <Stack component="form" spacing={2} noValidate onSubmit={onSubmit} aria-label="Log in">
        {sessionExpired && !formError && <Alert severity="info">Your session expired. Log in again.</Alert>}
        {formError && <Alert severity="error">{formError}</Alert>}
        <TextField
          {...muiRegister(register('email'))}
          label="Email"
          type="email"
          autoComplete="email"
          autoFocus
          error={Boolean(errors.email)}
          helperText={errors.email?.message}
          fullWidth
        />
        <TextField
          {...muiRegister(register('password'))}
          label="Password"
          type="password"
          autoComplete="current-password"
          error={Boolean(errors.password)}
          helperText={errors.password?.message}
          fullWidth
        />
        <Button type="submit" variant="contained" size="large" loading={isLoading} fullWidth>
          Log in
        </Button>
        <Typography variant="body2" sx={{ textAlign: 'center' }}>
          New here?{' '}
          <Link component={RouterLink} to="/register" state={{ from: { pathname: target } }}>
            Create an account
          </Link>
        </Typography>
      </Stack>
    </AuthCard>
  )
}
