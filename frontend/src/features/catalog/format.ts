const currency = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' })

/** A price for display; amounts are never computed from it. */
export function formatPrice(price: number): string {
  return currency.format(price)
}

/** What the shopper needs to know about stock, without revealing exact large numbers. */
export function stockLabel(stock: number): { text: string; color: 'success' | 'warning' | 'error' } {
  if (stock <= 0) {
    return { text: 'Out of stock', color: 'error' }
  }
  if (stock <= 5) {
    return { text: `Only ${stock} left`, color: 'warning' }
  }
  return { text: 'In stock', color: 'success' }
}
