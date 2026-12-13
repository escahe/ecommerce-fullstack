import { screen, waitFor } from '@testing-library/react'
import { delay, http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { authResponse, JANE, renderApp } from '../../test/render'
import { apiUrl, server } from '../../test/server'
import { STORAGE_KEY } from './authStorage'

async function fillAndSubmit(user: ReturnType<typeof renderApp>['user'], email: string, password: string) {
  if (email) await user.type(screen.getByLabelText(/email/i), email)
  if (password) await user.type(screen.getByLabelText(/password/i), password)
  await user.click(screen.getByRole('button', { name: 'Log in' }))
}

describe('LoginPage', () => {
  it('shows what is missing without calling the server', async () => {
    const { user } = renderApp('/login')

    await fillAndSubmit(user, '', '')

    expect(await screen.findByText('Enter your email.')).toBeInTheDocument()
    expect(screen.getByText('Enter your password.')).toBeInTheDocument()
    expect(screen.getByLabelText(/email/i)).toHaveFocus()
  })

  it('rejects a malformed email', async () => {
    const { user } = renderApp('/login')

    await fillAndSubmit(user, 'jane@', 'secret')

    expect(await screen.findByText('Enter a valid email address.')).toBeInTheDocument()
  })

  it('signs in with a normalized email, saves the session and goes to the catalog', async () => {
    let sent: unknown
    server.use(
      http.post(apiUrl('/auth/login'), async ({ request }) => {
        sent = await request.json()
        return HttpResponse.json(authResponse())
      }),
    )
    const { user, store, router } = renderApp('/login')

    await fillAndSubmit(user, '  Jane@Example.com ', 'Secret123!')

    await waitFor(() => expect(router.state.location.pathname).toBe('/'))
    expect(sent).toEqual({ email: 'jane@example.com', password: 'Secret123!' })
    expect(store.getState().auth.token).toBe('new-token')
    expect(JSON.parse(localStorage.getItem(STORAGE_KEY)!)).toMatchObject({ token: 'new-token', user: JANE })
    expect(await screen.findByRole('heading', { name: 'Products' })).toBeInTheDocument()
  })

  it('shows the generic message for wrong credentials and keeps the user here', async () => {
    server.use(
      http.post(apiUrl('/auth/login'), () =>
        HttpResponse.json({ status: 401, detail: 'Invalid email or password.' }, { status: 401 }),
      ),
    )
    const { user, router } = renderApp('/login')

    await fillAndSubmit(user, 'jane@example.com', 'wrong')

    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid email or password.')
    expect(router.state.location.pathname).toBe('/login')
  })

  it('tells the user when to retry after too many attempts', async () => {
    server.use(
      http.post(apiUrl('/auth/login'), () =>
        HttpResponse.json({ status: 429 }, { status: 429, headers: { 'Retry-After': '30' } }),
      ),
    )
    const { user } = renderApp('/login')

    await fillAndSubmit(user, 'jane@example.com', 'secret')

    expect(await screen.findByRole('alert')).toHaveTextContent('Too many attempts. Try again in 30 seconds.')
  })

  it('disables the button while the request is in flight', async () => {
    server.use(
      http.post(apiUrl('/auth/login'), async () => {
        await delay(200)
        return HttpResponse.json(authResponse())
      }),
    )
    const { user } = renderApp('/login')

    await fillAndSubmit(user, 'jane@example.com', 'Secret123!')

    expect(screen.getByRole('button', { name: /log in/i })).toBeDisabled()
  })

  it('says why the user is here when the session expired', () => {
    renderApp('/login', { token: null, expiresAt: null, user: null, sessionExpired: true })

    expect(screen.getByText('Your session expired. Log in again.')).toBeInTheDocument()
  })
})
