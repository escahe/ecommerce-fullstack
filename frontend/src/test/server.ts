import { http, HttpResponse } from 'msw'
import { setupServer } from 'msw/node'

import type { Category, Page, Product } from '../features/catalog/catalogApi'
import type { Order } from '../features/orders/ordersApi'

/** Matches the API path on whatever origin the test environment uses. */
export const apiUrl = (path: string) => `*/api${path}`

export const BOOKS: Category = { id: 1, name: 'Books' }
export const ELECTRONICS: Category = { id: 2, name: 'Electronics' }
export const CATEGORIES: Category[] = [BOOKS, ELECTRONICS]

/** A product as the API returns it; override what a test cares about. */
export function product(overrides: Partial<Product> = {}): Product {
  return {
    id: 1,
    name: 'Wireless Headphones',
    description: 'Over-ear, noise cancelling.',
    price: 89.99,
    stock: 25,
    imageUrl: 'https://images.unsplash.com/photo-1505740420928-5e560c06d30e?w=900&h=600&fit=crop&auto=format&q=80',
    active: true,
    category: ELECTRONICS,
    version: 0,
    ...overrides,
  }
}

export const ORDER_ID = '3f2c1a9e-7b4d-4e21-9c55-0d8e6f1a2b3c'

/** An order as the API returns it; override what a test cares about. */
export function order(overrides: Partial<Order> = {}): Order {
  return {
    id: ORDER_ID,
    status: 'PLACED',
    total: 189.97,
    createdAt: '2026-12-13T15:30:00Z',
    items: [
      { productId: 1, productName: 'Wireless Headphones', unitPrice: 89.99, quantity: 2, subtotal: 179.98 },
      { productId: 2, productName: 'Paperback Novel', unitPrice: 9.99, quantity: 1, subtotal: 9.99 },
    ],
    ...overrides,
  }
}

export function page<T>(content: T[], { page: number = 0, size = 12, totalElements = content.length } = {}): Page<T> {
  return { content, page: number, size, totalElements, totalPages: Math.ceil(totalElements / size) }
}

/**
 * The public catalog, answered by default because the home page shows it: an empty
 * list and two categories. Tests that look at the catalog register their own answers.
 */
const defaultHandlers = [
  http.get(apiUrl('/products'), () => HttpResponse.json(page<Product>([]))),
  http.get(apiUrl('/categories'), () => HttpResponse.json(CATEGORIES)),
]

/** The API as tests see it: each test registers the responses it needs. */
export const server = setupServer(...defaultHandlers)
