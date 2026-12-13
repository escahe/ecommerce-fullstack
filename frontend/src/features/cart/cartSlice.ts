import { createSlice } from '@reduxjs/toolkit'

export interface CartLine {
  productId: number
  quantity: number
}

export interface CartState {
  lines: CartLine[]
}

const initialState: CartState = { lines: [] }

/** The cart's state and selectors; adding and removing products comes with the cart page. */
const cartSlice = createSlice({
  name: 'cart',
  initialState,
  reducers: {},
})

export const cartReducer = cartSlice.reducer

export const selectCartCount = (state: { cart: CartState }) =>
  state.cart.lines.reduce((total, line) => total + line.quantity, 0)
