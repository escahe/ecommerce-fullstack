import type { UseFormRegisterReturn } from 'react-hook-form'

/**
 * Adapts react-hook-form's `register` to MUI's TextField: the ref must reach the
 * <input> (inputRef), not the outer element, so that focusing the first invalid
 * field on submit works.
 */
export function muiRegister({ ref, ...field }: UseFormRegisterReturn) {
  return { ...field, inputRef: ref }
}
