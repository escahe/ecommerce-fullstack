import { describe, expect, it } from 'vitest'

import { loggedOut } from '../auth/authSlice'
import {
  addedToCart,
  cartReducer,
  checkoutStarted,
  emptyCart,
  MAX_CART_LINES,
  MAX_QUANTITY_PER_PRODUCT,
  quantityChanged,
  removedFromCart,
  selectCartCount,
  selectQuantityInCart,
  type CartState,
} from './cartSlice'

const empty: CartState = emptyCart
const add = (state: CartState, productId: number, quantity: number, available = 50) =>
  cartReducer(state, addedToCart({ productId, quantity, available }))

describe('cart', () => {
  it('adds a product as a new line', () => {
    expect(add(empty, 7, 2).lines).toEqual([{ productId: 7, quantity: 2 }])
  })

  it('merges units of the same product into one line', () => {
    const state = add(add(add(empty, 7, 2), 8, 1), 7, 3)

    expect(state.lines).toEqual([
      { productId: 7, quantity: 5 },
      { productId: 8, quantity: 1 },
    ])
    expect(selectCartCount({ cart: state })).toBe(6)
    expect(selectQuantityInCart({ cart: state }, 7)).toBe(5)
    expect(selectQuantityInCart({ cart: state }, 99)).toBe(0)
  })

  it('never goes above the stock the page saw', () => {
    expect(add(add(empty, 7, 3, 4), 7, 3, 4).lines).toEqual([{ productId: 7, quantity: 4 }])
  })

  it('never goes above the per-order limit of the backend', () => {
    expect(add(empty, 7, 500, 10_000).lines[0]?.quantity).toBe(MAX_QUANTITY_PER_PRODUCT)
  })

  it('ignores zero, negative and out-of-stock additions', () => {
    expect(add(empty, 7, 0).lines).toEqual([])
    expect(add(empty, 7, -2).lines).toEqual([])
    expect(add(empty, 7, 1, 0).lines).toEqual([])
  })

  it('keeps what is in the cart when the stock dropped meanwhile', () => {
    const state = add(empty, 7, 5, 10)

    expect(add(state, 7, 1, 2).lines).toEqual([{ productId: 7, quantity: 5 }])
  })
})

describe('cart editing', () => {
  const twoLines = add(add(empty, 7, 2), 8, 1)

  it('changes a quantity within 1 and the per-order limit', () => {
    const change = (quantity: number) => cartReducer(twoLines, quantityChanged({ productId: 7, quantity })).lines[0]?.quantity

    expect(change(5)).toBe(5)
    expect(change(0)).toBe(1)
    expect(change(-3)).toBe(1)
    expect(change(2.7)).toBe(2)
    expect(change(1000)).toBe(MAX_QUANTITY_PER_PRODUCT)
  })

  it('ignores a quantity change for a product that is not in the cart', () => {
    expect(cartReducer(twoLines, quantityChanged({ productId: 99, quantity: 3 }))).toBe(twoLines)
  })

  it('removes a line', () => {
    expect(cartReducer(twoLines, removedFromCart(7)).lines).toEqual([{ productId: 8, quantity: 1 }])
    expect(cartReducer(twoLines, removedFromCart(99))).toBe(twoLines)
  })

  it(`holds at most ${MAX_CART_LINES} different products, like the backend`, () => {
    let state = empty
    for (let id = 1; id <= MAX_CART_LINES + 1; id += 1) {
      state = add(state, id, 1)
    }

    expect(state.lines).toHaveLength(MAX_CART_LINES)
    expect(add(state, 1, 1).lines[0]?.quantity).toBe(2)
  })
})

describe('checkout key', () => {
  const started = cartReducer(add(empty, 7, 2), checkoutStarted('key-1'))

  it('is kept while the cart stays the same, so a retry sends the same key', () => {
    expect(started.checkoutKey).toBe('key-1')
    expect(cartReducer(started, quantityChanged({ productId: 7, quantity: 2 })).checkoutKey).toBe('key-1')
    expect(add(started, 7, 0).checkoutKey).toBe('key-1')
  })

  it('is dropped by any change to the cart, which is a new attempt', () => {
    expect(add(started, 7, 1).checkoutKey).toBeNull()
    expect(add(started, 8, 1).checkoutKey).toBeNull()
    expect(cartReducer(started, quantityChanged({ productId: 7, quantity: 3 })).checkoutKey).toBeNull()
    expect(cartReducer(started, removedFromCart(7)).checkoutKey).toBeNull()
  })

  it('empties the cart when its order is placed, but not a cart that changed since', () => {
    const placed = (key: string) => ({
      type: 'api/executeMutation/fulfilled',
      payload: { order: {}, replayed: false },
      meta: {
        arg: { type: 'mutation', endpointName: 'placeOrder', originalArgs: { items: [], idempotencyKey: key } },
        requestId: 'r1',
        requestStatus: 'fulfilled',
        fulfilledTimeStamp: 0,
        baseQueryMeta: {},
        RTK_autoBatch: true,
      },
    })

    expect(cartReducer(started, placed('key-1'))).toEqual(emptyCart)
    expect(cartReducer(started, placed('key-0'))).toBe(started)
  })
})

describe('signing out', () => {
  const cart = add(empty, 7, 2)

  it('empties the cart when the user logs out', () => {
    expect(cartReducer(cart, loggedOut())).toEqual(emptyCart)
  })

  it('keeps the cart when the session expired, so the user can sign in and finish', () => {
    expect(cartReducer(cart, loggedOut({ expired: true }))).toBe(cart)
  })
})
