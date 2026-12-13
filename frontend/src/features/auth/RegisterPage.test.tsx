import { screen, waitFor } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { authResponse, renderApp } from '../../test/render'
import { apiUrl, server } from '../../test/server'

async function fill(user: ReturnType<typeof renderApp>['user'], values: Record<string, string>) {
  for (const [label, value] of Object.entries(values)) {
    await user.type(screen.getByLabelText(label), value)
  }
}

const VALID = { 'Full name': 'Jane Doe', Email: 'jane@example.com', Password: 'Secret123!', 'Confirm password': 'Secret123!' }

describe('RegisterPage', () => {
  it('validates every field like the backend before sending anything', async () => {
    const { user } = renderApp('/register')

    await fill(user, { Email: 'nope', Password: 'short', 'Confirm password': 'other' })
    await user.click(screen.getByRole('button', { name: 'Create account' }))

    expect(await screen.findByText('Enter your full name.')).toBeInTheDocument()
    expect(screen.getByText('Enter a valid email address.')).toBeInTheDocument()
    expect(screen.getByText('Use 8 to 72 characters (at most 72 bytes).')).toBeInTheDocument()
    expect(screen.getByText('The passwords do not match.')).toBeInTheDocument()
  })

  it('creates the account, signs in and sends only the API fields', async () => {
    let sent: unknown
    server.use(
      http.post(apiUrl('/auth/register'), async ({ request }) => {
        sent = await request.json()
        return HttpResponse.json(authResponse(), { status: 201 })
      }),
    )
    const { user, store, router } = renderApp('/register')

    await fill(user, VALID)
    await user.click(screen.getByRole('button', { name: 'Create account' }))

    await waitFor(() => expect(router.state.location.pathname).toBe('/'))
    expect(sent).toEqual({ fullName: 'Jane Doe', email: 'jane@example.com', password: 'Secret123!' })
    expect(store.getState().auth.user?.fullName).toBe('Jane Doe')
  })

  it('shows a taken email next to the email field', async () => {
    server.use(
      http.post(apiUrl('/auth/register'), () =>
        HttpResponse.json({ status: 409, detail: 'An account with this email already exists.' }, { status: 409 }),
      ),
    )
    const { user } = renderApp('/register')

    await fill(user, VALID)
    await user.click(screen.getByRole('button', { name: 'Create account' }))

    expect(await screen.findByText('An account with this email already exists.')).toBeInTheDocument()
    expect(screen.getByLabelText('Email')).toHaveAttribute('aria-invalid', 'true')
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('puts the server field errors on the matching fields', async () => {
    server.use(
      http.post(apiUrl('/auth/register'), () =>
        HttpResponse.json(
          { status: 400, detail: 'The request has invalid fields.', errors: [{ field: 'fullName', message: 'size must be between 0 and 100' }] },
          { status: 400 },
        ),
      ),
    )
    const { user } = renderApp('/register')

    await fill(user, VALID)
    await user.click(screen.getByRole('button', { name: 'Create account' }))

    expect(await screen.findByText('Size must be between 0 and 100.')).toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('shows field errors it cannot place above the form', async () => {
    server.use(
      http.post(apiUrl('/auth/register'), () =>
        HttpResponse.json(
          { status: 400, detail: 'The request body is missing, malformed or contains fields that are not accepted.', errors: [{ field: 'role', message: 'Unknown field.' }] },
          { status: 400 },
        ),
      ),
    )
    const { user } = renderApp('/register')

    await fill(user, VALID)
    await user.click(screen.getByRole('button', { name: 'Create account' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('The request body is missing')
  })

  it('reports a server failure with its reference', async () => {
    server.use(
      http.post(apiUrl('/auth/register'), () => HttpResponse.json({ status: 500, traceId: 'trace-1' }, { status: 500 })),
    )
    const { user } = renderApp('/register')

    await fill(user, VALID)
    await user.click(screen.getByRole('button', { name: 'Create account' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('(reference trace-1)')
  })
})
