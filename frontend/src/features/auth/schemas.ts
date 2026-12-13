import { z } from 'zod'

/**
 * The same rules as the backend's request DTOs, so most mistakes are caught before
 * a request is sent. The backend still validates everything.
 */
const email = z
  .string()
  .trim()
  .toLowerCase()
  .min(1, 'Enter your email.')
  .max(254, 'Use at most 254 characters.')
  .pipe(z.email('Enter a valid email address.'))

/** BCrypt reads at most 72 bytes, so the limit is in UTF-8 bytes as well as characters. */
export const PASSWORD_MESSAGE = 'Use 8 to 72 characters (at most 72 bytes).'

const newPassword = z
  .string()
  .refine((value) => [...value].length >= 8, PASSWORD_MESSAGE)
  .refine((value) => new TextEncoder().encode(value).length <= 72, PASSWORD_MESSAGE)

export const loginSchema = z.object({
  email,
  password: z.string().min(1, 'Enter your password.').max(72, 'Use at most 72 characters.'),
})

export const registerSchema = z
  .object({
    fullName: z.string().trim().min(1, 'Enter your full name.').max(100, 'Use at most 100 characters.'),
    email,
    password: newPassword,
    confirmPassword: z.string(),
  })
  .refine((values) => values.password === values.confirmPassword, {
    message: 'The passwords do not match.',
    path: ['confirmPassword'],
  })

export type LoginForm = z.input<typeof loginSchema>
export type RegisterForm = z.input<typeof registerSchema>
