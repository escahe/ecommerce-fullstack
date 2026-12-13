import { emptyCart, MAX_CART_LINES, MAX_QUANTITY_PER_PRODUCT, type CartLine, type CartState } from './cartSlice'

export const CART_STORAGE_KEY = 'ecommerce.cart'

const KEY_PATTERN = /^[A-Za-z0-9_-]{1,64}$/

/**
 * The cart survives a reload. Storage is input like any other: a value that is
 * not a well-formed cart is dropped, and the server checks every line again.
 */
export function loadCart(storage: Storage = localStorage): CartState {
  try {
    const raw = storage.getItem(CART_STORAGE_KEY)
    if (!raw) {
      return emptyCart
    }
    const value: unknown = JSON.parse(raw)
    if (typeof value !== 'object' || value === null || !Array.isArray((value as { lines?: unknown }).lines)) {
      storage.removeItem(CART_STORAGE_KEY)
      return emptyCart
    }
    const { lines, checkoutKey } = value as { lines: unknown[]; checkoutKey?: unknown }
    const valid = lines.filter(isCartLine)
    const unique = valid.filter((line, index) => valid.findIndex((other) => other.productId === line.productId) === index)
    return {
      lines: unique.slice(0, MAX_CART_LINES),
      // A key only belongs to the exact cart it was created for.
      checkoutKey:
        unique.length === lines.length && typeof checkoutKey === 'string' && KEY_PATTERN.test(checkoutKey)
          ? checkoutKey
          : null,
    }
  } catch {
    // Corrupt or inaccessible storage: start with an empty cart.
    return emptyCart
  }
}

export function saveCart(cart: CartState, storage: Storage = localStorage): void {
  try {
    if (cart.lines.length === 0) {
      storage.removeItem(CART_STORAGE_KEY)
    } else {
      storage.setItem(CART_STORAGE_KEY, JSON.stringify({ lines: cart.lines, checkoutKey: cart.checkoutKey }))
    }
  } catch {
    // Storage full or disabled (private mode): the cart lasts until the tab closes.
  }
}

function isCartLine(value: unknown): value is CartLine {
  if (typeof value !== 'object' || value === null) {
    return false
  }
  const { productId, quantity } = value as Record<string, unknown>
  return (
    Number.isSafeInteger(productId) &&
    (productId as number) > 0 &&
    Number.isInteger(quantity) &&
    (quantity as number) >= 1 &&
    (quantity as number) <= MAX_QUANTITY_PER_PRODUCT
  )
}
