import { screen, waitFor, within } from '@testing-library/react'
import { delay, http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { authResponse, JANE, renderApp, signedIn } from '../../test/render'
import { apiUrl, order, ORDER_ID, product, server } from '../../test/server'
import type { Product } from '../catalog/catalogApi'
import type { CartLine } from './cartSlice'
import { CART_STORAGE_KEY } from './cartStorage'

const HEADPHONES = product()
const NOVEL = product({ id: 2, name: 'Paperback Novel', price: 9.99, stock: 40, category: { id: 1, name: 'Books' } })

/** Serves `GET /products/:id` from `catalog`; unknown ids are a 404. */
function serveProducts(...catalog: Product[]) {
  server.use(
    http.get(apiUrl('/products/:id'), ({ params }) => {
      const found = catalog.find((item) => String(item.id) === params.id)
      return found ? HttpResponse.json(found) : HttpResponse.json({ status: 404, detail: 'Not found.' }, { status: 404 })
    }),
  )
}

interface PlacedRequest {
  key: string | null
  body: unknown
}

/** Records every `POST /orders` and answers with `respond` (a 201 with the order by default). */
function serveCheckout(respond: (call: number) => Promise<Response> | Response = () => HttpResponse.json(order(), { status: 201 })) {
  const requests: PlacedRequest[] = []
  server.use(
    http.post(apiUrl('/orders'), async ({ request }) => {
      requests.push({ key: request.headers.get('Idempotency-Key'), body: await request.json() })
      return respond(requests.length)
    }),
    http.get(apiUrl(`/orders/${ORDER_ID}`), () => HttpResponse.json(order())),
  )
  return requests
}

const cart = (...lines: CartLine[]) => ({ cart: { lines, checkoutKey: null } })
const twoProducts = cart({ productId: 1, quantity: 2 }, { productId: 2, quantity: 1 })
const placeOrder = () => screen.getByRole('button', { name: 'Place order' })
const line = (name: string) => within(screen.getByRole('listitem', { name }))

describe('CartPage', () => {
  it('says when the cart is empty', async () => {
    const { user, router } = renderApp('/cart')

    expect(screen.getByRole('heading', { name: 'Your cart is empty' })).toBeInTheDocument()
    await user.click(screen.getByRole('link', { name: 'Browse products' }))

    expect(router.state.location.pathname).toBe('/')
  })

  it('lists each product with its subtotal and an estimated total in whole cents', async () => {
    serveProducts(HEADPHONES, NOVEL)
    renderApp('/cart', signedIn(), twoProducts)

    expect(await screen.findByRole('link', { name: 'Wireless Headphones' })).toHaveAttribute('href', '/products/1')
    expect(line('Wireless Headphones').getByText('$179.98')).toBeInTheDocument()
    expect(line('Paperback Novel').getByText('$9.99')).toBeInTheDocument()
    expect(screen.getByText('3 items')).toBeInTheDocument()
    expect(screen.getAllByText('$189.97')).toHaveLength(2)
    expect(placeOrder()).toBeEnabled()
  })

  it('changes quantities and removes products', async () => {
    serveProducts(HEADPHONES, NOVEL)
    const { user, store } = renderApp('/cart', signedIn(), twoProducts)
    await screen.findByRole('link', { name: 'Paperback Novel' })

    await user.click(line('Paperback Novel').getByRole('button', { name: 'Increase quantity' }))
    expect(line('Paperback Novel').getByText('$19.98')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Remove Wireless Headphones' }))

    expect(store.getState().cart.lines).toEqual([{ productId: 2, quantity: 2 }])
    expect(screen.queryByRole('listitem', { name: 'Wireless Headphones' })).not.toBeInTheDocument()
    expect(JSON.parse(localStorage.getItem(CART_STORAGE_KEY) ?? '{}')).toEqual({ lines: [{ productId: 2, quantity: 2 }], checkoutKey: null })
  })

  it('places the order with only ids and quantities, then shows it and empties the cart', async () => {
    serveProducts(HEADPHONES, NOVEL)
    const requests = serveCheckout()
    const { user, store, router } = renderApp('/cart', signedIn(), twoProducts)
    await screen.findByRole('link', { name: 'Paperback Novel' })

    await user.click(placeOrder())

    expect(await screen.findByText('Thank you! Your order has been placed.')).toBeInTheDocument()
    expect(router.state.location.pathname).toBe(`/orders/${ORDER_ID}`)
    expect(requests).toHaveLength(1)
    expect(requests[0]?.key).toMatch(/^[0-9a-f]{32}$/)
    expect(requests[0]?.body).toEqual({
      items: [
        { productId: 1, quantity: 2 },
        { productId: 2, quantity: 1 },
      ],
    })
    expect(store.getState().cart).toEqual({ lines: [], checkoutKey: null })
    expect(localStorage.getItem(CART_STORAGE_KEY)).toBeNull()
  })

  it('sends one request however fast the button is clicked, and locks the cart meanwhile', async () => {
    serveProducts(HEADPHONES)
    const requests = serveCheckout(async () => {
      await delay(100)
      return HttpResponse.json(order(), { status: 201 })
    })
    const { user } = renderApp('/cart', signedIn(), cart({ productId: 1, quantity: 2 }))
    await screen.findByRole('link', { name: 'Wireless Headphones' })

    await user.dblClick(placeOrder())

    expect(screen.getByRole('button', { name: /Placing order/ })).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Remove Wireless Headphones' })).toBeDisabled()
    expect(await screen.findByText('Thank you! Your order has been placed.')).toBeInTheDocument()
    expect(requests).toHaveLength(1)
  })

  it('retries with the same key after a network failure, so the order is never placed twice', async () => {
    serveProducts(HEADPHONES)
    const requests = serveCheckout((call) => (call === 1 ? HttpResponse.error() : HttpResponse.json(order(), { status: 201 })))
    const { user } = renderApp('/cart', signedIn(), cart({ productId: 1, quantity: 2 }))
    await screen.findByRole('link', { name: 'Wireless Headphones' })

    await user.click(placeOrder())
    expect(await screen.findByText(/Cannot reach the server\..*Trying again will not place a second order\./)).toBeInTheDocument()
    await user.click(placeOrder())

    expect(await screen.findByText('Thank you! Your order has been placed.')).toBeInTheDocument()
    expect(requests).toHaveLength(2)
    expect(requests[1]?.key).toBe(requests[0]?.key)
  })

  it('keeps the key across a reload, but starts a new attempt when the cart changes', async () => {
    serveProducts(HEADPHONES)
    const requests = serveCheckout(() => HttpResponse.json({ status: 503, detail: 'Busy.' }, { status: 503 }))
    const first = renderApp('/cart', signedIn(), cart({ productId: 1, quantity: 2 }))
    await screen.findByRole('link', { name: 'Wireless Headphones' })
    await first.user.click(placeOrder())
    expect(await screen.findByText(/Something went wrong on our side/)).toBeInTheDocument()
    const savedKey = first.store.getState().cart.checkoutKey
    expect(savedKey).toBe(requests[0]?.key)

    await first.user.click(line('Wireless Headphones').getByRole('button', { name: 'Increase quantity' }))

    expect(first.store.getState().cart.checkoutKey).toBeNull()
    expect(screen.queryByText(/Something went wrong on our side/)).not.toBeInTheDocument()
    await first.user.click(placeOrder())
    await waitFor(() => expect(requests).toHaveLength(2))
    expect(requests[1]?.key).not.toBe(savedKey)
  })

  it('says when the order had already been placed by an earlier attempt', async () => {
    serveProducts(HEADPHONES)
    serveCheckout(() => HttpResponse.json(order(), { status: 200, headers: { 'Idempotent-Replayed': 'true' } }))
    const { user } = renderApp('/cart', signedIn(), cart({ productId: 1, quantity: 2 }))
    await screen.findByRole('link', { name: 'Wireless Headphones' })

    await user.click(placeOrder())

    expect(await screen.findByText('Your order had already been placed; it was not placed twice.')).toBeInTheDocument()
  })

  it('reads the stock again when the server says there is not enough, and blocks the order', async () => {
    let stock = 25
    server.use(http.get(apiUrl('/products/1'), () => HttpResponse.json(product({ stock }))))
    serveCheckout(() => {
      stock = 1
      return HttpResponse.json({ status: 409, detail: 'Not enough stock for product 1.' }, { status: 409 })
    })
    const { user, store } = renderApp('/cart', signedIn(), cart({ productId: 1, quantity: 2 }))
    await screen.findByRole('link', { name: 'Wireless Headphones' })

    await user.click(placeOrder())

    expect(await screen.findByText('Only 1 left; you have 2. Lower the quantity to continue.')).toBeInTheDocument()
    expect(screen.getByText(/do not have enough stock any more/)).toBeInTheDocument()
    expect(placeOrder()).toBeDisabled()
    expect(store.getState().cart.lines).toEqual([{ productId: 1, quantity: 2 }])
  })

  it('explains a product that can no longer be ordered', async () => {
    serveProducts(HEADPHONES)
    serveCheckout(() => HttpResponse.json({ status: 422, detail: 'Product 1 is no longer available.' }, { status: 422 }))
    const { user } = renderApp('/cart', signedIn(), cart({ productId: 1, quantity: 2 }))
    await screen.findByRole('link', { name: 'Wireless Headphones' })

    await user.click(placeOrder())

    expect(await screen.findByText('Some products can no longer be ordered. Remove them to continue.')).toBeInTheDocument()
  })

  it('blocks the order while a product is gone, inactive or out of stock, until it is removed', async () => {
    serveProducts(
      HEADPHONES,
      product({ id: 3, name: 'Old Lamp', active: false }),
      product({ id: 4, name: 'Sold Out Mug', stock: 0 }),
    )
    const { user } = renderApp(
      '/cart',
      signedIn(),
      cart({ productId: 1, quantity: 1 }, { productId: 3, quantity: 1 }, { productId: 4, quantity: 1 }, { productId: 99, quantity: 1 }),
    )

    expect(await screen.findByText('This product does not exist any more. Remove it to continue.')).toBeInTheDocument()
    expect(await screen.findByText('This product is no longer sold. Remove it to continue.')).toBeInTheDocument()
    expect(screen.getByText('Out of stock. Remove it to continue.')).toBeInTheDocument()
    expect(placeOrder()).toBeDisabled()
    expect(screen.getByText('Fix the products marked above to place your order.')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Remove Product 99' }))
    await user.click(screen.getByRole('button', { name: 'Remove Old Lamp' }))
    await user.click(screen.getByRole('button', { name: 'Remove Sold Out Mug' }))

    expect(placeOrder()).toBeEnabled()
  })

  it('offers a retry when a product cannot be loaded', async () => {
    let calls = 0
    server.use(
      http.get(apiUrl('/products/1'), () => {
        calls += 1
        return calls === 1 ? HttpResponse.error() : HttpResponse.json(HEADPHONES)
      }),
    )
    const { user } = renderApp('/cart', signedIn(), cart({ productId: 1, quantity: 1 }))

    await user.click(await screen.findByRole('button', { name: 'Retry' }))

    expect(await screen.findByRole('link', { name: 'Wireless Headphones' })).toBeInTheDocument()
    expect(placeOrder()).toBeEnabled()
  })

  it('asks a guest to log in and brings them back to the cart', async () => {
    serveProducts(HEADPHONES)
    server.use(http.post(apiUrl('/auth/login'), () => HttpResponse.json(authResponse())))
    const { user, router } = renderApp('/cart', undefined, cart({ productId: 1, quantity: 1 }))
    await screen.findByRole('link', { name: 'Wireless Headphones' })
    expect(screen.queryByRole('button', { name: 'Place order' })).not.toBeInTheDocument()

    await user.click(screen.getByRole('link', { name: 'Log in to place your order' }))
    await user.type(screen.getByLabelText(/email/i), 'jane@example.com')
    await user.type(screen.getByLabelText(/password/i), 'Secret123!')
    await user.click(screen.getByRole('button', { name: 'Log in' }))

    await waitFor(() => expect(router.state.location.pathname).toBe('/cart'))
    expect(await screen.findByRole('button', { name: 'Place order' })).toBeEnabled()
  })

  it('does not let an administrator place orders', async () => {
    serveProducts(HEADPHONES)
    renderApp('/cart', signedIn({ ...JANE, role: 'ADMIN' }), cart({ productId: 1, quantity: 1 }))

    expect(await screen.findByText('Administrators manage the catalog and cannot place orders.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Place order' })).not.toBeInTheDocument()
  })
})
