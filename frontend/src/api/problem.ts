/** One invalid field in a 400 response, as the backend sends it. */
export interface InvalidField {
  field: string
  message: string
}

/** RFC 9457 problem details, the body of every error response of the API. */
export interface ProblemDetail {
  type?: string
  title?: string
  status?: number
  detail?: string
  instance?: string
  traceId?: string
  errors?: InvalidField[]
}

/** What a failed request looks like to components, whatever the cause. */
export interface ApiError {
  /** HTTP status, or NETWORK_ERROR when no response arrived (offline, timeout, server down). */
  status: number | 'NETWORK_ERROR'
  problem?: ProblemDetail
  /** From the Retry-After header of a 429 or 503. */
  retryAfterSeconds?: number
}

export function isApiError(error: unknown): error is ApiError {
  return (
    typeof error === 'object' &&
    error !== null &&
    'status' in error &&
    (typeof error.status === 'number' || error.status === 'NETWORK_ERROR')
  )
}

/**
 * A message a user can act on. The backend's `detail` is written for clients
 * (it never holds internals), so it is shown as is for 4xx responses.
 */
export function errorMessage(error: unknown): string {
  if (!isApiError(error)) {
    return 'Something went wrong. Try again.'
  }
  if (error.status === 'NETWORK_ERROR') {
    return 'Cannot reach the server. Check your connection and try again.'
  }
  if (error.status === 429) {
    return `Too many attempts. Try again in ${error.retryAfterSeconds ?? 60} seconds.`
  }
  if (error.status >= 500) {
    const reference = error.problem?.traceId ? ` (reference ${error.problem.traceId})` : ''
    return `Something went wrong on our side. Try again later${reference}.`
  }
  return error.problem?.detail ?? 'The request could not be completed.'
}
