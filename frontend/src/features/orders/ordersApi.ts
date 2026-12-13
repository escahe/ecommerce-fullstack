import { api } from '../../api/api'
import type { Page } from '../catalog/catalogApi'

export type OrderStatus = 'PLACED' | 'CANCELLED'

/** One line of an order, with the name and unit price the product had when it was bought. */
export interface OrderItem {
  productId: number
  productName: string
  unitPrice: number
  quantity: number
  subtotal: number
}

export interface Order {
  /** Public UUID; the database key never leaves the server. */
  id: string
  status: OrderStatus
  /** Computed by the server from its own prices. */
  total: number
  /** ISO-8601 instant. */
  createdAt: string
  items: OrderItem[]
}

export interface PlaceOrderArgs {
  items: { productId: number; quantity: number }[]
  /** One per checkout attempt: a retry of the same attempt sends the same key. */
  idempotencyKey: string
}

export interface PlacedOrder {
  order: Order
  /** True when the server returned the order an earlier request with this key created. */
  replayed: boolean
}

/** History page size: small enough for a phone screen, well under the server maximum (100). */
export const ORDERS_PAGE_SIZE = 10

export const ordersApi = api.injectEndpoints({
  endpoints: (build) => ({
    placeOrder: build.mutation<PlacedOrder, PlaceOrderArgs>({
      query: ({ items, idempotencyKey }) => ({
        url: '/orders',
        method: 'POST',
        data: { items },
        headers: { 'Idempotency-Key': idempotencyKey },
      }),
      transformResponse: (order: Order, meta) => ({
        order,
        replayed: String(meta?.headers['idempotent-replayed'] ?? '') === 'true',
      }),
      // Success or failure, the stock of these products may have changed (a 409 means
      // it did): the cart and the catalog read it again. The history gets the new order.
      invalidatesTags: (_result, _error, { items }) => [
        { type: 'Product', id: 'LIST' },
        ...items.map((item) => ({ type: 'Product' as const, id: item.productId })),
        { type: 'Order', id: 'LIST' },
      ],
    }),
    listOrders: build.query<Page<Order>, { page: number; size: number }>({
      query: (params) => ({ url: '/orders', params }),
      providesTags: [{ type: 'Order', id: 'LIST' }],
    }),
    getOrder: build.query<Order, string>({
      query: (id) => ({ url: `/orders/${id}` }),
      providesTags: (_result, _error, id) => [{ type: 'Order', id }],
    }),
  }),
})

export const { usePlaceOrderMutation, useListOrdersQuery, useGetOrderQuery } = ordersApi
