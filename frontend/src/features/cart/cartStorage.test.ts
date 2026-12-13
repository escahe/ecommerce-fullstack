import { describe, expect, it } from 'vitest'

import { setupStore } from '../../app/store'
import { addedToCart, checkoutStarted, emptyCart, MAX_CART_LINES } from './cartSlice'
import { CART_STORAGE_KEY, loadCart, saveCart } from './cartStorage'
import { newIdempotencyKey } from './idempotencyKey'

const store = (value: unknown) => {
  localStorage.setItem(CART_STORAGE_KEY, typeof value === 'string' ? value : JSON.stringify(value))
}

describe('cart storage', () => {
  it('restores a saved cart with its checkout key', () => {
    store({ lines: [{ productId: 7, quantity: 2 }], checkoutKey: 'abc-123' })

    expect(loadCart()).toEqual({ lines: [{ productId: 7, quantity: 2 }], checkoutKey: 'abc-123' })
  })

  it('starts empty without a saved cart, or with one that is not a cart', () => {
    expect(loadCart()).toEqual(emptyCart)
    store('not json')
    expect(loadCart()).toEqual(emptyCart)
    store({ lines: 'nope' })
    expect(loadCart()).toEqual(emptyCart)
    expect(localStorage.getItem(CART_STORAGE_KEY)).toBeNull()
  })

  it('drops invalid and repeated lines, and then the key, which belonged to the whole cart', () => {
    store({
      lines: [
        { productId: 7, quantity: 2 },
        { productId: 7, quantity: 5 },
        { productId: -1, quantity: 1 },
        { productId: 8, quantity: 101 },
        { productId: 9, quantity: 1.5 },
        { productId: '10', quantity: 1 },
        null,
      ],
      checkoutKey: 'abc-123',
    })

    expect(loadCart()).toEqual({ lines: [{ productId: 7, quantity: 2 }], checkoutKey: null })
  })

  it('ignores a checkout key the server would reject', () => {
    store({ lines: [{ productId: 7, quantity: 2 }], checkoutKey: 'not a valid key!' })

    expect(loadCart().checkoutKey).toBeNull()
  })

  it(`keeps at most ${MAX_CART_LINES} lines`, () => {
    store({ lines: Array.from({ length: 60 }, (_, index) => ({ productId: index + 1, quantity: 1 })) })

    expect(loadCart().lines).toHaveLength(MAX_CART_LINES)
  })

  it('removes the saved cart once it is empty', () => {
    saveCart({ lines: [{ productId: 7, quantity: 2 }], checkoutKey: null })
    expect(localStorage.getItem(CART_STORAGE_KEY)).not.toBeNull()

    saveCart(emptyCart)
    expect(localStorage.getItem(CART_STORAGE_KEY)).toBeNull()
  })

  it('survives a storage that throws', () => {
    const broken = {
      getItem: () => {
        throw new Error('denied')
      },
      setItem: () => {
        throw new Error('full')
      },
      removeItem: () => {},
    } as unknown as Storage

    expect(loadCart(broken)).toEqual(emptyCart)
    expect(() => saveCart({ lines: [{ productId: 1, quantity: 1 }], checkoutKey: null }, broken)).not.toThrow()
  })

  it('is kept by the store across a reload', () => {
    const first = setupStore()
    first.dispatch(addedToCart({ productId: 7, quantity: 2, available: 10 }))
    first.dispatch(checkoutStarted('abc-123'))

    expect(setupStore().getState().cart).toEqual({ lines: [{ productId: 7, quantity: 2 }], checkoutKey: 'abc-123' })
  })
})

describe('idempotency key', () => {
  it('is a new value the server accepts every time', () => {
    const keys = new Set(Array.from({ length: 50 }, newIdempotencyKey))

    expect(keys.size).toBe(50)
    for (const key of keys) {
      expect(key).toMatch(/^[0-9a-f]{32}$/)
    }
  })
})
