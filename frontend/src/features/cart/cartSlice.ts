import { createSlice, type PayloadAction } from '@reduxjs/toolkit'

export interface CartLine {
  productId: number
  quantity: number
}

export interface CartState {
  lines: CartLine[]
}

/** The backend accepts at most 100 units of one product per order. */
export const MAX_QUANTITY_PER_PRODUCT = 100

const initialState: CartState = { lines: [] }

/**
 * The products the user is about to order. Only ids and quantities are kept: names,
 * prices and stock are read from the API, and the server checks them again when the
 * order is placed.
 */
const cartSlice = createSlice({
  name: 'cart',
  initialState,
  reducers: {
    /**
     * Adds `quantity` units, merged into the product's line, never above `available`
     * (the stock the page saw) or {@link MAX_QUANTITY_PER_PRODUCT}.
     */
    addedToCart(state, action: PayloadAction<{ productId: number; quantity: number; available: number }>) {
      const { productId, quantity, available } = action.payload
      const limit = Math.min(available, MAX_QUANTITY_PER_PRODUCT)
      const line = state.lines.find((item) => item.productId === productId)
      const wanted = Math.min((line?.quantity ?? 0) + Math.max(0, Math.trunc(quantity)), limit)
      if (line) {
        line.quantity = Math.max(line.quantity, wanted)
      } else if (wanted > 0) {
        state.lines.push({ productId, quantity: wanted })
      }
    },
  },
})

export const { addedToCart } = cartSlice.actions
export const cartReducer = cartSlice.reducer

export const selectCartCount = (state: { cart: CartState }) =>
  state.cart.lines.reduce((total, line) => total + line.quantity, 0)

export const selectQuantityInCart = (state: { cart: CartState }, productId: number) =>
  state.cart.lines.find((line) => line.productId === productId)?.quantity ?? 0
