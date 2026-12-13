import { render, screen } from '@testing-library/react'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { describe, expect, it } from 'vitest'

import { useRedirectTarget } from './useRedirectTarget'

function Target() {
  return <p>{useRedirectTarget()}</p>
}

function targetFor(state: unknown) {
  const router = createMemoryRouter([{ path: '/login', element: <Target /> }], {
    initialEntries: [{ pathname: '/login', state }],
  })
  render(<RouterProvider router={router} />)
  return screen.getByRole('paragraph').textContent
}

describe('useRedirectTarget', () => {
  it('returns to the page that required the login', () => {
    expect(targetFor({ from: { pathname: '/account' } })).toBe('/account')
  })

  it.each([null, {}, { from: { pathname: 'https://evil.example' } }, { from: { pathname: '//evil.example' } }])(
    'goes home for anything else (%j)',
    (state) => {
      expect(targetFor(state)).toBe('/')
    },
  )
})
