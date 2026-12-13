import { screen, waitFor, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { STORAGE_KEY } from '../features/auth/authStorage'
import { authResponse, JANE, renderApp, signedIn } from '../test/render'
import { apiUrl, page, server } from '../test/server'

describe('navigation and session', () => {
  it('sends a guest from a protected page to login and back after signing in', async () => {
    server.use(
      http.post(apiUrl('/auth/login'), () => HttpResponse.json(authResponse())),
      http.get(apiUrl('/auth/me'), () => HttpResponse.json(JANE)),
    )
    const { user, router } = renderApp('/account')

    expect(await screen.findByRole('heading', { name: 'Log in' })).toBeInTheDocument()
    await user.type(screen.getByLabelText(/email/i), 'jane@example.com')
    await user.type(screen.getByLabelText(/password/i), 'Secret123!')
    await user.click(screen.getByRole('button', { name: 'Log in' }))

    await waitFor(() => expect(router.state.location.pathname).toBe('/account'))
    expect(await screen.findByText('jane@example.com')).toBeInTheDocument()
  })

  it('offers a guest both log in and sign up in the app bar', async () => {
    const { user, router } = renderApp('/')
    const appBar = within(screen.getByRole('banner'))

    expect(appBar.getByRole('link', { name: 'Log in' })).toHaveAttribute('href', '/login')
    await user.click(appBar.getByRole('link', { name: 'Sign up' }))

    expect(router.state.location.pathname).toBe('/register')
  })

  it('keeps a signed-in user away from the login page', async () => {
    const { router } = renderApp('/login', signedIn())

    await waitFor(() => expect(router.state.location.pathname).toBe('/'))
  })

  it('shows the account menu with the user and logs out', async () => {
    const { user, store } = renderApp('/', signedIn())
    localStorage.setItem(STORAGE_KEY, 'something')

    await user.click(screen.getByRole('button', { name: 'Account menu' }))
    const menu = screen.getByRole('menu')
    expect(within(menu).getByText('Jane Doe')).toBeInTheDocument()
    await user.click(within(menu).getByText('Log out'))

    expect(store.getState().auth.token).toBeNull()
    expect(localStorage.getItem(STORAGE_KEY)).toBeNull()
    expect(within(screen.getByRole('banner')).getByRole('link', { name: 'Log in' })).toBeInTheDocument()
  })

  it('opens the account page from the menu', async () => {
    server.use(http.get(apiUrl('/auth/me'), () => HttpResponse.json({ ...JANE, role: 'ADMIN' })))
    const { user, router } = renderApp('/', signedIn())

    await user.click(screen.getByRole('button', { name: 'Account menu' }))
    await user.click(screen.getByText('My account'))

    expect(router.state.location.pathname).toBe('/account')
    expect(await screen.findByText('Administrator')).toBeInTheDocument()
  })

  it('opens the order history from the menu, for customers only', async () => {
    server.use(http.get(apiUrl('/orders'), () => HttpResponse.json(page([]))))
    const { user, router } = renderApp('/', signedIn())

    await user.click(screen.getByRole('button', { name: 'Account menu' }))
    await user.click(within(screen.getByRole('menu')).getByText('My orders'))

    expect(router.state.location.pathname).toBe('/orders')
    expect(await screen.findByRole('heading', { name: 'My orders' })).toBeInTheDocument()
  })

  it('has no order history in an administrator menu', async () => {
    const { user } = renderApp('/', signedIn({ ...JANE, role: 'ADMIN' }))

    await user.click(screen.getByRole('button', { name: 'Account menu' }))

    expect(within(screen.getByRole('menu')).queryByText('My orders')).not.toBeInTheDocument()
  })

  it('empties the cart on log out, so the next person on this browser starts with their own', async () => {
    const { user, store } = renderApp('/', signedIn(), { cart: { lines: [{ productId: 1, quantity: 2 }], checkoutKey: null } })

    await user.click(screen.getByRole('button', { name: 'Account menu' }))
    await user.click(within(screen.getByRole('menu')).getByText('Log out'))

    expect(store.getState().cart.lines).toEqual([])
    expect(screen.getByRole('link', { name: 'Cart, 0 items' })).toBeInTheDocument()
  })

  it('shows an error when the account cannot be loaded', async () => {
    server.use(http.get(apiUrl('/auth/me'), () => HttpResponse.json({ status: 404, detail: 'User was not found.' }, { status: 404 })))
    renderApp('/account', signedIn())

    expect(await screen.findByRole('alert')).toHaveTextContent('User was not found.')
  })

  it('ends the session when the token expires, without waiting for a request', async () => {
    const { store } = renderApp('/', signedIn(JANE, 50))

    await waitFor(() => expect(store.getState().auth.sessionExpired).toBe(true))
    expect(within(screen.getByRole('banner')).getByRole('link', { name: 'Log in' })).toBeInTheDocument()
  })

  it('shows the cart with its item count', () => {
    renderApp('/', signedIn(), { cart: { lines: [{ productId: 1, quantity: 2 }, { productId: 2, quantity: 1 }], checkoutKey: null } })

    expect(screen.getByRole('link', { name: 'Cart, 3 items' })).toBeInTheDocument()
  })

  it('has a page for unknown addresses', () => {
    renderApp('/no/such/page')

    expect(screen.getByRole('heading', { name: 'Page not found' })).toBeInTheDocument()
  })
})
