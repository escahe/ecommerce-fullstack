import { describe, expect, it } from 'vitest'

import { loginSchema, PASSWORD_MESSAGE, registerSchema } from './schemas'

const valid = { fullName: ' Jane Doe ', email: ' Jane@Example.COM ', password: 'Secret123!', confirmPassword: 'Secret123!' }

function messages(result: { success: boolean; error?: { issues: { path: PropertyKey[]; message: string }[] } }) {
  return Object.fromEntries((result.error?.issues ?? []).map((issue) => [String(issue.path[0]), issue.message]))
}

describe('registerSchema', () => {
  it('trims the name and normalizes the email like the backend', () => {
    expect(registerSchema.parse(valid)).toMatchObject({ fullName: 'Jane Doe', email: 'jane@example.com' })
  })

  it('reports every invalid field', () => {
    const result = registerSchema.safeParse({ fullName: ' ', email: 'not-an-email', password: 'short', confirmPassword: 'other' })
    expect(messages(result)).toEqual({
      fullName: 'Enter your full name.',
      email: 'Enter a valid email address.',
      password: PASSWORD_MESSAGE,
      confirmPassword: 'The passwords do not match.',
    })
  })

  it('accepts 8 to 72 characters and counts the 72-byte BCrypt limit in UTF-8', () => {
    const ok = (password: string) => registerSchema.safeParse({ ...valid, password, confirmPassword: password }).success
    expect(ok('a'.repeat(8))).toBe(true)
    expect(ok('a'.repeat(72))).toBe(true)
    expect(ok('a'.repeat(7))).toBe(false)
    expect(ok('a'.repeat(73))).toBe(false)
    // 36 two-byte characters are 72 bytes; 37 are 74.
    expect(ok('é'.repeat(36))).toBe(true)
    expect(ok('é'.repeat(37))).toBe(false)
  })

  it('limits the email to 254 characters', () => {
    const email = `${'a'.repeat(246)}@test.com`
    expect(registerSchema.safeParse({ ...valid, email }).success).toBe(false)
  })
})

describe('loginSchema', () => {
  it('only requires a password, without the policy for new ones', () => {
    expect(loginSchema.safeParse({ email: 'jane@example.com', password: 'x' }).success).toBe(true)
    expect(messages(loginSchema.safeParse({ email: '', password: '' }))).toEqual({
      email: 'Enter your email.',
      password: 'Enter your password.',
    })
  })
})
