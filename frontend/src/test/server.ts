import { setupServer } from 'msw/node'

/** The API as tests see it: each test registers the responses it needs. */
export const server = setupServer()

/** Matches the API path on whatever origin the test environment uses. */
export const apiUrl = (path: string) => `*/api${path}`
