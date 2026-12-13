import type { OrderStatus } from './ordersApi'

const dateTime = new Intl.DateTimeFormat('en-US', { dateStyle: 'medium', timeStyle: 'short' })

/** When an order was placed, in the browser's time zone. */
export function formatOrderDate(isoInstant: string): string {
  const date = new Date(isoInstant)
  return Number.isNaN(date.getTime()) ? '' : dateTime.format(date)
}

/** A short, readable reference: the first block of the public UUID. */
export function orderNumber(id: string): string {
  return id.slice(0, 8).toUpperCase()
}

export function statusLabel(status: OrderStatus): { text: string; color: 'success' | 'default' } {
  return status === 'PLACED' ? { text: 'Placed', color: 'success' } : { text: 'Cancelled', color: 'default' }
}

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i

/** Order ids are UUIDs: anything else is "not found" without asking the server. */
export function isOrderId(value: string | undefined): value is string {
  return value !== undefined && UUID.test(value)
}

export function itemCount(quantity: number): string {
  return quantity === 1 ? '1 item' : `${quantity} items`
}
