import { render, screen } from '@testing-library/react'
import { Provider } from 'react-redux'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { describe, expect, it } from 'vitest'

import { setupStore } from '../app/store'
import { JANE, signedIn } from '../test/render'
import { RequireAuth } from './RouteGuards'

function renderAdminPage(auth = signedIn(JANE)) {
  const router = createMemoryRouter(
    [
      { path: '/login', element: <p>Login</p> },
      { element: <RequireAuth role="ADMIN" />, children: [{ path: '/admin', element: <p>Admin area</p> }] },
    ],
    { initialEntries: ['/admin'] },
  )
  render(
    <Provider store={setupStore({ auth })}>
      <RouterProvider router={router} />
    </Provider>,
  )
}

describe('RequireAuth with a role', () => {
  it('does not show a page meant for another role', () => {
    renderAdminPage()

    expect(screen.getByText('This page is not available for your account.')).toBeInTheDocument()
    expect(screen.queryByText('Admin area')).not.toBeInTheDocument()
  })

  it('shows it to that role', () => {
    renderAdminPage(signedIn({ ...JANE, role: 'ADMIN' }))

    expect(screen.getByText('Admin area')).toBeInTheDocument()
  })

  it('treats an expired session as signed out', () => {
    renderAdminPage(signedIn(JANE, -1))

    expect(screen.getByText('Login')).toBeInTheDocument()
  })
})
