import { createSlice, type PayloadAction } from '@reduxjs/toolkit'

import { loggedOut } from '../auth/authSlice'
import { ordersApi } from '../orders/ordersApi'

export interface CartLine {
  productId: number
  quantity: number
}

export interface CartState {
  lines: CartLine[]
  /**
   * The `Idempotency-Key` of the checkout attempt in progress, or null when there is
   * none. A retry of the same cart (after a timeout or a reload) sends the same key,
   * so the server returns the first order instead of placing a second one. Any change
   * to the cart starts a new attempt.
   */
  checkoutKey: string | null
}

/** The backend accepts at most 100 units of one product per order. */
export const MAX_QUANTITY_PER_PRODUCT = 100

/** The backend accepts at most 50 different products per order. */
export const MAX_CART_LINES = 50

export const emptyCart: CartState = { lines: [], checkoutKey: null }

/**
 * The products the user is about to order. Only ids and quantities are kept: names,
 * prices and stock are read from the API, and the server checks them again when the
 * order is placed.
 */
const cartSlice = createSlice({
  name: 'cart',
  initialState: emptyCart,
  reducers: {
    /**
     * Adds `quantity` units, merged into the product's line, never above `available`
     * (the stock the page saw) or {@link MAX_QUANTITY_PER_PRODUCT}. A new product is
     * ignored once the cart has {@link MAX_CART_LINES} lines.
     */
    addedToCart(state, action: PayloadAction<{ productId: number; quantity: number; available: number }>) {
      const { productId, quantity, available } = action.payload
      const limit = Math.min(available, MAX_QUANTITY_PER_PRODUCT)
      const line = state.lines.find((item) => item.productId === productId)
      const wanted = Math.min((line?.quantity ?? 0) + Math.max(0, Math.trunc(quantity)), limit)
      if (line) {
        if (wanted > line.quantity) {
          line.quantity = wanted
          state.checkoutKey = null
        }
      } else if (wanted > 0 && state.lines.length < MAX_CART_LINES) {
        state.lines.push({ productId, quantity: wanted })
        state.checkoutKey = null
      }
    },
    /** Sets a line's quantity, kept between 1 and {@link MAX_QUANTITY_PER_PRODUCT}. */
    quantityChanged(state, action: PayloadAction<{ productId: number; quantity: number }>) {
      const line = state.lines.find((item) => item.productId === action.payload.productId)
      const quantity = Math.max(1, Math.min(Math.trunc(action.payload.quantity) || 1, MAX_QUANTITY_PER_PRODUCT))
      if (line && line.quantity !== quantity) {
        line.quantity = quantity
        state.checkoutKey = null
      }
    },
    removedFromCart(state, action: PayloadAction<number>) {
      const lines = state.lines.filter((line) => line.productId !== action.payload)
      if (lines.length !== state.lines.length) {
        state.lines = lines
        state.checkoutKey = null
      }
    },
    /** Remembers the key of the checkout attempt that is about to be sent. */
    checkoutStarted(state, action: PayloadAction<string>) {
      state.checkoutKey = action.payload
    },
  },
  extraReducers: (builder) => {
    builder
      // Signing out on purpose empties the cart, so the next person on this browser
      // starts with their own. An expired session keeps it: the user signs in again
      // and finishes the checkout.
      .addCase(loggedOut, (state, action) => (action.payload?.expired ? state : emptyCart))
      // The cart is emptied when its order is placed, even if the user already left
      // the page. Only the cart the order came from: the key says which one it was.
      .addMatcher(ordersApi.endpoints.placeOrder.matchFulfilled, (state, action) =>
        action.meta.arg.originalArgs.idempotencyKey === state.checkoutKey ? emptyCart : state,
      )
  },
})

export const { addedToCart, quantityChanged, removedFromCart, checkoutStarted } = cartSlice.actions
export const cartReducer = cartSlice.reducer

type WithCart = { cart: CartState }

export const selectCartLines = (state: WithCart) => state.cart.lines

export const selectCartCount = (state: WithCart) => state.cart.lines.reduce((total, line) => total + line.quantity, 0)

export const selectQuantityInCart = (state: WithCart, productId: number) =>
  state.cart.lines.find((line) => line.productId === productId)?.quantity ?? 0
