import { http as mswHttp, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { setupStore } from '../app/store'
import { authApi } from '../features/auth/authApi'
import { signedOut } from '../features/auth/authSlice'
import { signedIn } from '../test/render'
import { apiUrl, server } from '../test/server'
import { errorMessage, isApiError } from './problem'

describe('axiosBaseQuery', () => {
  it('sends the bearer token of the session', async () => {
    let authorization: string | null = null
    server.use(
      mswHttp.get(apiUrl('/auth/me'), ({ request }) => {
        authorization = request.headers.get('Authorization')
        return HttpResponse.json({ email: 'jane@example.com', fullName: 'Jane', role: 'CUSTOMER' })
      }),
    )
    const store = setupStore({ auth: signedIn() })

    const result = await store.dispatch(authApi.endpoints.me.initiate())

    expect(authorization).toBe('Bearer test-token')
    expect(result.data?.fullName).toBe('Jane')
  })

  it('sends no Authorization header without a session', async () => {
    let authorization: string | null = 'unset'
    server.use(
      mswHttp.post(apiUrl('/auth/login'), ({ request }) => {
        authorization = request.headers.get('Authorization')
        return HttpResponse.json({}, { status: 401 })
      }),
    )
    const store = setupStore({ auth: signedOut })

    await store.dispatch(authApi.endpoints.login.initiate({ email: 'a@b.co', password: 'x' }))

    expect(authorization).toBeNull()
  })

  it('ends the session and drops cached data when the server rejects the token', async () => {
    server.use(mswHttp.get(apiUrl('/auth/me'), () => HttpResponse.json({ status: 401 }, { status: 401 })))
    const store = setupStore({ auth: signedIn() })

    // Resetting the cache also aborts this very request, so only the state is checked.
    await store.dispatch(authApi.endpoints.me.initiate())

    expect(store.getState().auth).toEqual({ ...signedOut, sessionExpired: true })
    expect(store.getState().api.queries).toEqual({})
  })

  it('does not end the session on a 401 for a request sent without a token', async () => {
    server.use(
      mswHttp.post(apiUrl('/auth/login'), () =>
        HttpResponse.json({ status: 401, detail: 'Invalid email or password.' }, { status: 401 }),
      ),
    )
    const store = setupStore({ auth: signedOut })

    const result = await store.dispatch(authApi.endpoints.login.initiate({ email: 'a@b.co', password: 'x' }))

    expect(errorMessage(result.error)).toBe('Invalid email or password.')
    expect(store.getState().auth.sessionExpired).toBe(false)
  })

  it('reads Retry-After from a 429', async () => {
    server.use(
      mswHttp.post(apiUrl('/auth/login'), () =>
        HttpResponse.json({ status: 429 }, { status: 429, headers: { 'Retry-After': '42' } }),
      ),
    )
    const store = setupStore({ auth: signedOut })

    const result = await store.dispatch(authApi.endpoints.login.initiate({ email: 'a@b.co', password: 'x' }))

    expect(result.error).toMatchObject({ status: 429, retryAfterSeconds: 42 })
    expect(errorMessage(result.error)).toBe('Too many attempts. Try again in 42 seconds.')
  })

  it('reports a network failure as NETWORK_ERROR', async () => {
    server.use(mswHttp.get(apiUrl('/auth/me'), () => HttpResponse.error()))
    const store = setupStore({ auth: signedIn() })

    const result = await store.dispatch(authApi.endpoints.me.initiate())

    expect(result.error).toEqual({ status: 'NETWORK_ERROR' })
    expect(errorMessage(result.error)).toBe('Cannot reach the server. Check your connection and try again.')
  })

  it('keeps the status of an error without a problem body', async () => {
    server.use(mswHttp.get(apiUrl('/auth/me'), () => new HttpResponse('Bad gateway', { status: 502 })))
    const store = setupStore({ auth: signedIn() })

    const result = await store.dispatch(authApi.endpoints.me.initiate())

    expect(result.error).toMatchObject({ status: 502, problem: undefined })
    expect(errorMessage(result.error)).toBe('Something went wrong on our side. Try again later.')
  })
})

describe('errorMessage', () => {
  it('quotes the trace id of a server error, so support can find the log line', () => {
    expect(errorMessage({ status: 500, problem: { traceId: 'abc-123' } })).toBe(
      'Something went wrong on our side. Try again later (reference abc-123).',
    )
  })

  it('has a fallback for anything that is not an API error', () => {
    expect(isApiError(new Error('boom'))).toBe(false)
    expect(errorMessage(new Error('boom'))).toBe('Something went wrong. Try again.')
    expect(errorMessage({ status: 404 })).toBe('The request could not be completed.')
    expect(errorMessage({ status: 429 })).toBe('Too many attempts. Try again in 60 seconds.')
  })
})
