import { screen, waitFor, within } from '@testing-library/react'
import { delay, http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { JANE, renderApp, signedIn } from '../../test/render'
import { apiUrl, order, ORDER_ID, page, server } from '../../test/server'
import type { Order } from './ordersApi'

const OTHER_ID = '9a8b7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d'

/** Serves the history from `orders`, honouring `page` and `size`, and records the queries. */
function serveHistory(orders: Order[]) {
  const queries: URLSearchParams[] = []
  server.use(
    http.get(apiUrl('/orders'), ({ request }) => {
      const params = new URL(request.url).searchParams
      queries.push(params)
      const number = Number(params.get('page'))
      const size = Number(params.get('size'))
      return HttpResponse.json(
        page(orders.slice(number * size, (number + 1) * size), { page: number, size, totalElements: orders.length }),
      )
    }),
  )
  return queries
}

const manyOrders = (count: number) =>
  Array.from({ length: count }, (_, index) =>
    order({ id: `${String(index).padStart(8, '0')}-0000-4000-8000-000000000000`, total: 10 + index }),
  )

describe('OrderHistoryPage', () => {
  it('lists the orders with their number, date, status, item count and total', async () => {
    serveHistory([order(), order({ id: OTHER_ID, status: 'CANCELLED', total: 5, items: [] })])
    renderApp('/orders', signedIn())

    const first = await screen.findByRole('link', { name: 'Order 3F2C1A9E' })
    expect(first).toHaveAttribute('href', `/orders/${ORDER_ID}`)
    expect(within(first).getByText('Placed')).toBeInTheDocument()
    expect(within(first).getByText(/Dec 13, 2026.*3 items/)).toBeInTheDocument()
    expect(within(first).getByText('$189.97')).toBeInTheDocument()
    expect(within(screen.getByRole('link', { name: 'Order 9A8B7C6D' })).getByText('Cancelled')).toBeInTheDocument()
  })

  it('pages through the history with the page number in the address', async () => {
    const queries = serveHistory(manyOrders(12))
    const { user, router } = renderApp('/orders', signedIn())
    expect(await screen.findByRole('link', { name: 'Order 00000000' })).toBeInTheDocument()
    expect(queries[0]?.get('page')).toBe('0')
    expect(queries[0]?.get('size')).toBe('10')

    await user.click(screen.getByRole('button', { name: 'Go to page 2' }))

    expect(await screen.findByRole('link', { name: 'Order 00000011' })).toBeInTheDocument()
    expect(router.state.location.search).toBe('?page=2')
  })

  it.each(['abc', '0', '-1', '99999999'])('reads the invalid page %s as the first page', async (value) => {
    const queries = serveHistory([order()])
    renderApp(`/orders?page=${value}`, signedIn())

    await screen.findByRole('link', { name: 'Order 3F2C1A9E' })
    expect(queries[0]?.get('page')).toBe('0')
  })

  it('invites a new customer to shop', async () => {
    serveHistory([])
    renderApp('/orders', signedIn())

    expect(await screen.findByRole('heading', { name: 'You have not placed any orders yet' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Browse products' })).toHaveAttribute('href', '/')
  })

  it('offers the first page when the address points past the end', async () => {
    serveHistory(manyOrders(3))
    const { user } = renderApp('/orders?page=4', signedIn())

    await user.click(await screen.findByRole('button', { name: 'Go to the first page' }))

    expect(await screen.findByRole('link', { name: 'Order 00000000' })).toBeInTheDocument()
  })

  it('shows a placeholder while loading and errors with a retry', async () => {
    let calls = 0
    server.use(
      http.get(apiUrl('/orders'), async () => {
        calls += 1
        await delay(20)
        return calls === 1 ? HttpResponse.error() : HttpResponse.json(page([order()]))
      }),
    )
    const { user } = renderApp('/orders', signedIn())

    expect(screen.getByLabelText('Loading orders')).toBeInTheDocument()
    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Cannot reach the server.')
    await user.click(within(alert).getByRole('button', { name: 'Retry' }))

    expect(await screen.findByRole('link', { name: 'Order 3F2C1A9E' })).toBeInTheDocument()
  })

  it('sends a guest to log in', async () => {
    const { router } = renderApp('/orders')

    await waitFor(() => expect(router.state.location.pathname).toBe('/login'))
  })

  it('is not offered to an administrator, who has no orders', () => {
    // No handler for /orders: a request would fail the test.
    renderApp('/orders', signedIn({ ...JANE, role: 'ADMIN' }))

    expect(screen.getByText('This page is not available for your account.')).toBeInTheDocument()
  })
})

describe('OrderDetailPage', () => {
  it('shows each product at the price it was bought for, and the total from the server', async () => {
    server.use(http.get(apiUrl(`/orders/${ORDER_ID}`), () => HttpResponse.json(order())))
    renderApp(`/orders/${ORDER_ID}`, signedIn())

    expect(await screen.findByRole('heading', { level: 1, name: 'Order 3F2C1A9E' })).toBeInTheDocument()
    expect(screen.getByText(`Reference ${ORDER_ID}`)).toBeInTheDocument()
    expect(screen.getByText(/Placed on Dec 13, 2026/)).toBeInTheDocument()
    const products = within(screen.getByRole('list', { name: 'Products' }))
    expect(products.getByRole('link', { name: 'Wireless Headphones' })).toHaveAttribute('href', '/products/1')
    expect(products.getByText('2 × $89.99')).toBeInTheDocument()
    expect(products.getByText('$179.98')).toBeInTheDocument()
    expect(screen.getByText('$189.97')).toBeInTheDocument()
    // Opened from the history, not right after checkout.
    expect(screen.queryByText(/Your order has been placed/)).not.toBeInTheDocument()
  })

  it('shows "not found" for an order that is not the customer\'s', async () => {
    server.use(
      http.get(apiUrl(`/orders/${OTHER_ID}`), () => HttpResponse.json({ status: 404, detail: 'Order not found.' }, { status: 404 })),
    )
    renderApp(`/orders/${OTHER_ID}`, signedIn())

    expect(await screen.findByRole('heading', { name: 'Order not found' })).toBeInTheDocument()
  })

  it.each(['abc', '123', `${ORDER_ID}x`])('does not ask the server for the id %s', (id) => {
    // No handler for these paths: a request would fail the test.
    renderApp(`/orders/${id}`, signedIn())

    expect(screen.getByRole('heading', { name: 'Order not found' })).toBeInTheDocument()
  })

  it('shows other errors with a retry', async () => {
    let calls = 0
    server.use(
      http.get(apiUrl(`/orders/${ORDER_ID}`), () => {
        calls += 1
        return calls === 1
          ? HttpResponse.json({ status: 500, traceId: 'abc123' }, { status: 500 })
          : HttpResponse.json(order())
      }),
    )
    const { user } = renderApp(`/orders/${ORDER_ID}`, signedIn())

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('reference abc123')
    await user.click(within(alert).getByRole('button', { name: 'Retry' }))

    expect(await screen.findByRole('heading', { level: 1, name: 'Order 3F2C1A9E' })).toBeInTheDocument()
  })

  it('links back to the history', async () => {
    server.use(http.get(apiUrl(`/orders/${ORDER_ID}`), () => HttpResponse.json(order())))
    serveHistory([order()])
    const { user, router } = renderApp(`/orders/${ORDER_ID}`, signedIn())
    await screen.findByRole('heading', { level: 1, name: 'Order 3F2C1A9E' })

    await user.click(screen.getByRole('link', { name: 'My orders' }))

    expect(router.state.location.pathname).toBe('/orders')
  })
})
