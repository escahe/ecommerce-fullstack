import type { FieldValues, Path, UseFormSetError } from 'react-hook-form'

import { errorMessage, isApiError } from '../api/problem'

/**
 * Puts the backend's field errors (400) next to the matching form fields and
 * returns the message for the rest, to show above the form.
 *
 * @param fields the form's field names; errors for other fields go to the form message
 */
export function applyServerErrors<T extends FieldValues>(
  error: unknown,
  setError: UseFormSetError<T>,
  fields: readonly Path<T>[],
): string | null {
  if (isApiError(error) && error.status === 400 && error.problem?.errors?.length) {
    const unmatched = error.problem.errors.filter((invalid) => {
      const field = fields.find((name) => name === invalid.field)
      if (field) {
        setError(field, { type: 'server', message: capitalize(invalid.message) })
      }
      return !field
    })
    return unmatched.length > 0 ? errorMessage(error) : null
  }
  return errorMessage(error)
}

function capitalize(message: string): string {
  const text = message.endsWith('.') ? message : `${message}.`
  return text.charAt(0).toUpperCase() + text.slice(1)
}
