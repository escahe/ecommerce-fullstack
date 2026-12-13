import { fireEvent, screen, within } from '@testing-library/react'
import { delay, http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { JANE, renderApp, signedIn } from '../../test/render'
import { apiUrl, product, server } from '../../test/server'
import type { Product } from './catalogApi'

function serve(item: Product) {
  server.use(http.get(apiUrl(`/products/${item.id}`), () => HttpResponse.json(item)))
}

const cartBadge = () => within(screen.getByRole('banner')).getByRole('link', { name: /^Cart/ })

describe('ProductDetailPage', () => {
  it('shows a placeholder while loading, then the product', async () => {
    server.use(
      http.get(apiUrl('/products/1'), async () => {
        await delay(50)
        return HttpResponse.json(product({ description: 'Line one.\nLine two.' }))
      }),
    )
    renderApp('/products/1')

    expect(screen.getByLabelText('Loading product')).toBeInTheDocument()
    expect(await screen.findByRole('heading', { level: 1, name: 'Wireless Headphones' })).toBeInTheDocument()
    expect(screen.getByText('$89.99')).toBeInTheDocument()
    expect(screen.getByText('Electronics')).toBeInTheDocument()
    expect(screen.getByText('In stock')).toBeInTheDocument()
    expect(screen.getByText(/Line one\./)).toBeInTheDocument()
  })

  it('adds the chosen quantity to the cart, for a guest too', async () => {
    serve(product())
    const { user, store } = renderApp('/products/1')
    await screen.findByRole('heading', { level: 1, name: 'Wireless Headphones' })

    await user.click(screen.getByRole('button', { name: 'Increase quantity' }))
    await user.click(screen.getByRole('button', { name: 'Increase quantity' }))
    await user.click(screen.getByRole('button', { name: 'Decrease quantity' }))
    await user.click(screen.getByRole('button', { name: 'Add to cart' }))

    expect(store.getState().cart.lines).toEqual([{ productId: 1, quantity: 2 }])
    expect(cartBadge()).toHaveAccessibleName('Cart, 2 items')
    expect(await screen.findByText('Added 2 units to your cart.')).toBeInTheDocument()
    expect(screen.getByText('2 units are already in your cart.')).toBeInTheDocument()
    expect(screen.getByLabelText('Quantity')).toHaveValue('1')
  })

  it('limits the quantity to the stock left, counting what is already in the cart', async () => {
    serve(product({ stock: 4 }))
    const { user, store } = renderApp('/products/1', signedIn(), { cart: { lines: [{ productId: 1, quantity: 1 }], checkoutKey: null } })
    await screen.findByRole('heading', { level: 1, name: 'Wireless Headphones' })
    expect(screen.getByText('Only 4 left')).toBeInTheDocument()
    expect(screen.getByText('1 unit is already in your cart.')).toBeInTheDocument()

    const quantity = screen.getByLabelText('Quantity')
    await user.clear(quantity)
    await user.type(quantity, '9')
    expect(quantity).toHaveValue('3')
    expect(screen.getByRole('button', { name: 'Increase quantity' })).toBeDisabled()
    await user.click(screen.getByRole('button', { name: 'Add to cart' }))

    expect(store.getState().cart.lines).toEqual([{ productId: 1, quantity: 4 }])
    expect(screen.getByRole('button', { name: 'Maximum quantity in your cart' })).toBeDisabled()
  })

  it('ignores letters in the quantity and restores a valid one when the field is left empty', async () => {
    serve(product())
    const { user } = renderApp('/products/1')
    const quantity = await screen.findByLabelText('Quantity')

    await user.clear(quantity)
    await user.type(quantity, 'a5b')
    expect(quantity).toHaveValue('5')
    await user.clear(quantity)
    fireEvent.blur(quantity)
    expect(quantity).toHaveValue('1')
  })

  it('cannot add a product that is out of stock', async () => {
    serve(product({ stock: 0 }))
    renderApp('/products/1')

    expect(await screen.findByRole('button', { name: 'Out of stock' })).toBeDisabled()
    expect(screen.queryByRole('button', { name: 'Add to cart' })).not.toBeInTheDocument()
  })

  it('says when a product is no longer sold', async () => {
    serve(product({ active: false }))
    renderApp('/products/1')

    expect(await screen.findByText('This product is no longer sold.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Add to cart' })).not.toBeInTheDocument()
  })

  it('does not offer the cart to an administrator, who cannot order', async () => {
    serve(product())
    renderApp('/products/1', signedIn({ ...JANE, role: 'ADMIN' }))

    expect(await screen.findByText('Administrators manage the catalog and cannot place orders.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Add to cart' })).not.toBeInTheDocument()
  })

  it('shows "not found" for an unknown product', async () => {
    server.use(http.get(apiUrl('/products/99'), () => HttpResponse.json({ status: 404, detail: 'Product 99 was not found.' }, { status: 404 })))
    renderApp('/products/99')

    expect(await screen.findByRole('heading', { name: 'Product not found' })).toBeInTheDocument()
  })

  it.each(['abc', '0', '-1', '1.5', '12345678901234567890'])('does not ask the server for the id %s', (id) => {
    // No handler for these paths: a request would fail the test.
    renderApp(`/products/${id}`)

    expect(screen.getByRole('heading', { name: 'Product not found' })).toBeInTheDocument()
  })

  it('shows other errors with a retry', async () => {
    let calls = 0
    server.use(
      http.get(apiUrl('/products/1'), () => {
        calls += 1
        return calls === 1 ? HttpResponse.error() : HttpResponse.json(product())
      }),
    )
    const { user } = renderApp('/products/1')

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Cannot reach the server.')
    await user.click(within(alert).getByRole('button', { name: 'Retry' }))

    expect(await screen.findByRole('heading', { level: 1, name: 'Wireless Headphones' })).toBeInTheDocument()
  })

  it('shows a placeholder when the image does not load', async () => {
    serve(product())
    renderApp('/products/1')

    fireEvent.error(await screen.findByRole('img', { name: 'Wireless Headphones' }))

    expect(screen.getByRole('img', { name: 'No image for Wireless Headphones' })).toBeInTheDocument()
  })

  it('links back to the whole catalog when opened directly', async () => {
    serve(product())
    const { user, router } = renderApp('/products/1')
    await screen.findByRole('heading', { level: 1, name: 'Wireless Headphones' })

    await user.click(screen.getByRole('link', { name: 'Back to products' }))

    expect(router.state.location.pathname).toBe('/')
    expect(router.state.location.search).toBe('')
  })
})
