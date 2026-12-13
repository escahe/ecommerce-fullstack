import type { BaseQueryFn } from '@reduxjs/toolkit/query'
import axios, { type AxiosRequestConfig, type AxiosResponse } from 'axios'

import { loggedOut, type AuthState } from '../features/auth/authSlice'
import type { ApiError, ProblemDetail } from './problem'

/** Same-origin API: Vite proxies /api in development, nginx in the Docker image. */
export const http = axios.create({
  baseURL: '/api',
  timeout: 15_000,
  headers: { Accept: 'application/json' },
})

export interface RequestArgs {
  url: string
  method?: AxiosRequestConfig['method']
  data?: unknown
  params?: AxiosRequestConfig['params']
  headers?: Record<string, string>
}

/** What a query sees of a successful response besides its body. */
export interface ResponseMeta {
  headers: AxiosResponse['headers']
}

/**
 * RTK Query base query on axios. It adds the bearer token, turns every failure into
 * an {@link ApiError}, and ends the session when the server rejects the token.
 */
export function axiosBaseQuery(): BaseQueryFn<RequestArgs, unknown, ApiError, object, ResponseMeta> {
  return async (args, api) => {
    const token = (api.getState() as { auth: AuthState }).auth.token
    try {
      const response = await http.request({
        url: args.url,
        method: args.method ?? 'GET',
        data: args.data,
        params: args.params,
        headers: { ...args.headers, ...(token ? { Authorization: `Bearer ${token}` } : {}) },
        signal: api.signal,
      })
      return { data: response.data, meta: { headers: response.headers } }
    } catch (cause) {
      if (!axios.isAxiosError(cause) || !cause.response) {
        return { error: { status: 'NETWORK_ERROR' } }
      }
      const { status, data, headers } = cause.response
      // A 401 with a token means it expired or was revoked. Without a token it is
      // an answer about the request itself (wrong credentials), not about the session.
      if (status === 401 && token) {
        api.dispatch(loggedOut({ expired: true }))
      }
      const retryAfter = Number.parseInt(String(headers['retry-after'] ?? ''), 10)
      const error: ApiError = {
        status,
        problem: isProblem(data) ? data : undefined,
        retryAfterSeconds: Number.isFinite(retryAfter) ? retryAfter : undefined,
      }
      return { error }
    }
  }
}

function isProblem(data: unknown): data is ProblemDetail {
  return typeof data === 'object' && data !== null && !Array.isArray(data)
}
