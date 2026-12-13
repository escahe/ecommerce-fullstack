import { describe, expect, it } from 'vitest'

import { addedToCart, cartReducer, MAX_QUANTITY_PER_PRODUCT, selectCartCount, selectQuantityInCart, type CartState } from './cartSlice'

const empty: CartState = { lines: [] }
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
