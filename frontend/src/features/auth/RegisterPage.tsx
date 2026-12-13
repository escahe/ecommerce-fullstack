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

import { isApiError } from '../../api/problem'
import { AuthCard } from '../../components/AuthCard'
import { muiRegister } from '../../components/muiRegister'
import { applyServerErrors } from '../../components/serverErrors'
import { useRegisterMutation } from './authApi'
import { registerSchema, type RegisterForm } from './schemas'
import { useRedirectTarget } from './useRedirectTarget'

export function RegisterPage() {
  const [registerAccount, { isLoading }] = useRegisterMutation()
  const navigate = useNavigate()
  const target = useRedirectTarget()
  const [formError, setFormError] = useState<string | null>(null)
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<RegisterForm>({
    resolver: zodResolver(registerSchema),
    defaultValues: { fullName: '', email: '', password: '', confirmPassword: '' },
  })

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null)
    const { fullName, email, password } = registerSchema.parse(values)
    try {
      await registerAccount({ fullName, email, password }).unwrap()
      navigate(target, { replace: true })
    } catch (error) {
      if (isApiError(error) && error.status === 409) {
        setError('email', { type: 'server', message: error.problem?.detail ?? 'This email is already registered.' })
        return
      }
      setFormError(applyServerErrors(error, setError, ['fullName', 'email', 'password']))
    }
  })

  const field = (name: keyof RegisterForm) => ({
    ...muiRegister(register(name)),
    error: Boolean(errors[name]),
    helperText: errors[name]?.message,
    fullWidth: true,
  })

  return (
    <AuthCard title="Create an account">
      <Stack component="form" spacing={2} noValidate onSubmit={onSubmit} aria-label="Create an account">
        {formError && <Alert severity="error">{formError}</Alert>}
        <TextField {...field('fullName')} label="Full name" autoComplete="name" autoFocus />
        <TextField {...field('email')} label="Email" type="email" autoComplete="email" />
        <TextField
          {...field('password')}
          label="Password"
          type="password"
          autoComplete="new-password"
          helperText={errors.password?.message ?? '8 to 72 characters.'}
        />
        <TextField {...field('confirmPassword')} label="Confirm password" type="password" autoComplete="new-password" />
        <Button type="submit" variant="contained" size="large" loading={isLoading} fullWidth>
          Create account
        </Button>
        <Typography variant="body2" sx={{ textAlign: 'center' }}>
          Already have an account?{' '}
          <Link component={RouterLink} to="/login" state={{ from: { pathname: target } }}>
            Log in
          </Link>
        </Typography>
      </Stack>
    </AuthCard>
  )
}
