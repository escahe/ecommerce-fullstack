import { screen, waitFor, within } from '@testing-library/react'
import { delay, http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { renderApp } from '../../test/render'
import { apiUrl, BOOKS, page, product, server } from '../../test/server'
import type { Product } from './catalogApi'

const HEADPHONES = product()
const NOVEL = product({ id: 2, name: 'The Long Novel', price: 12.5, stock: 3, category: BOOKS, imageUrl: null })

/** Answers the search with `respond` and records the query string of every request. */
function catalog(respond: (params: URLSearchParams) => ReturnType<typeof page<Product>> = () => page([HEADPHONES, NOVEL])) {
  const requests: URLSearchParams[] = []
  server.use(
    http.get(apiUrl('/products'), ({ request }) => {
      const params = new URL(request.url).searchParams
      requests.push(params)
      return HttpResponse.json(respond(params))
    }),
  )
  return requests
}

async function chooseOption(user: ReturnType<typeof renderApp>['user'], field: string, option: string) {
  await user.click(screen.getByRole('combobox', { name: field }))
  await user.click(within(screen.getByRole('listbox')).getByRole('option', { name: option }))
}

describe('ProductListPage', () => {
  it('shows placeholders while loading, then the products', async () => {
    server.use(
      http.get(apiUrl('/products'), async () => {
        await delay(50)
        return HttpResponse.json(page([HEADPHONES, NOVEL]))
      }),
    )
    renderApp('/')

    expect(screen.getByLabelText('Loading products')).toHaveAttribute('aria-busy', 'true')
    const card = await screen.findByRole('article', { name: 'Wireless Headphones' })
    expect(within(card).getByText('$89.99')).toBeInTheDocument()
    expect(within(card).getByText('Electronics')).toBeInTheDocument()
    expect(within(card).getByText('In stock')).toBeInTheDocument()
    expect(within(card).getByRole('img', { name: 'Wireless Headphones' })).toHaveAttribute('src', HEADPHONES.imageUrl)
    const novel = screen.getByRole('article', { name: 'The Long Novel' })
    expect(within(novel).getByText('Only 3 left')).toBeInTheDocument()
    expect(within(novel).getByRole('img', { name: 'No image for The Long Novel' })).toBeInTheDocument()
    expect(screen.getByRole('status')).toHaveTextContent('2 products')
  })

  it('opens a search from its address, with the fields filled in', async () => {
    const requests = catalog()
    renderApp('/?name=head&categoryId=2&minPrice=10&maxPrice=100&sort=price,desc&page=2')

    await screen.findByRole('article', { name: 'Wireless Headphones' })
    expect(Object.fromEntries(requests[0] ?? [])).toEqual({
      name: 'head',
      categoryId: '2',
      minPrice: '10',
      maxPrice: '100',
      sort: 'price,desc',
      page: '1',
      size: '12',
    })
    expect(screen.getByRole('searchbox', { name: 'Search by name' })).toHaveValue('head')
    expect(screen.getByLabelText('Min price')).toHaveValue('10')
    expect(screen.getByLabelText('Max price')).toHaveValue('100')
    await waitFor(() => expect(screen.getByRole('combobox', { name: 'Category' })).toHaveTextContent('Electronics'))
    expect(screen.getByRole('combobox', { name: 'Sort by' })).toHaveTextContent('Price: high to low')
  })

  it('searches by name once the user stops typing, from the first page', async () => {
    const requests = catalog()
    const { user, router } = renderApp('/?page=3')
    await screen.findByRole('article', { name: 'Wireless Headphones' })

    await user.type(screen.getByRole('searchbox', { name: 'Search by name' }), 'lamp')

    await waitFor(() => expect(router.state.location.search).toBe('?name=lamp'))
    await waitFor(() => expect(requests.at(-1)?.get('name')).toBe('lamp'))
    expect(requests.filter((params) => params.has('name'))).toHaveLength(1)
    expect(requests.at(-1)?.get('page')).toBe('0')
  })

  it('applies the typed filters at once with Enter', async () => {
    const requests = catalog()
    const { user, router } = renderApp('/')
    await screen.findByRole('article', { name: 'Wireless Headphones' })

    await user.type(screen.getByLabelText('Max price'), '50')
    await user.type(screen.getByRole('searchbox', { name: 'Search by name' }), 'novel{Enter}')

    expect(router.state.location.search).toBe('?name=novel&maxPrice=50')
    await waitFor(() => expect(requests.at(-1)?.get('maxPrice')).toBe('50'))
  })

  it('filters by category and sorts', async () => {
    const requests = catalog()
    const { user } = renderApp('/')
    await screen.findByRole('article', { name: 'Wireless Headphones' })

    await chooseOption(user, 'Category', 'Books')
    await waitFor(() => expect(requests.at(-1)?.get('categoryId')).toBe('1'))
    await chooseOption(user, 'Sort by', 'Price: low to high')
    await waitFor(() => expect(requests.at(-1)?.get('sort')).toBe('price,asc'))
    expect(requests.at(-1)?.get('categoryId')).toBe('1')

    await chooseOption(user, 'Category', 'All categories')
    await waitFor(() => expect(requests.at(-1)?.has('categoryId')).toBe(false))
  })

  it('filters by a price range', async () => {
    const requests = catalog()
    const { user, router } = renderApp('/')
    await screen.findByRole('article', { name: 'Wireless Headphones' })

    await user.type(screen.getByLabelText('Min price'), '10')
    await user.type(screen.getByLabelText('Max price'), '99.99')

    await waitFor(() => expect(router.state.location.search).toBe('?minPrice=10&maxPrice=99.99'))
    await waitFor(() => expect(requests.at(-1)?.get('maxPrice')).toBe('99.99'))
  })

  it('explains an invalid price and does not send it', async () => {
    const requests = catalog()
    const { user, router } = renderApp('/')
    await screen.findByRole('article', { name: 'Wireless Headphones' })

    await user.type(screen.getByLabelText('Min price'), '10.999')
    expect(screen.getByText('Enter an amount like 25 or 25.99.')).toBeInTheDocument()

    await user.clear(screen.getByLabelText('Min price'))
    await user.type(screen.getByLabelText('Min price'), '80')
    await user.type(screen.getByLabelText('Max price'), '20{Enter}')
    expect(screen.getByText('Must not be more than the maximum.')).toBeInTheDocument()

    await new Promise((resolve) => setTimeout(resolve, 600))
    expect(router.state.location.search).toBe('')
    expect(requests.some((params) => params.has('minPrice') || params.has('maxPrice'))).toBe(false)
  })

  it('says when nothing matches and clears the filters', async () => {
    catalog((params) => (params.has('name') ? page([]) : page([HEADPHONES])))
    const { user, router } = renderApp('/?name=zzz&minPrice=abc')

    expect(await screen.findByRole('heading', { name: 'No products match your search' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Show all products' }))

    expect(router.state.location.search).toBe('')
    expect(await screen.findByRole('article', { name: 'Wireless Headphones' })).toBeInTheDocument()
    expect(screen.getByRole('searchbox', { name: 'Search by name' })).toHaveValue('')
  })

  it('clears a price draft that was never applied', async () => {
    catalog()
    const { user } = renderApp('/?sort=price,asc')
    await screen.findByRole('article', { name: 'Wireless Headphones' })

    await user.type(screen.getByLabelText('Min price'), 'abc')
    await user.click(screen.getByRole('button', { name: 'Clear filters' }))

    expect(screen.getByLabelText('Min price')).toHaveValue('')
    expect(screen.getByRole('combobox', { name: 'Sort by' })).toHaveTextContent('Price: low to high')
  })

  it('moves between pages', async () => {
    const requests = catalog((params) => page([params.get('page') === '1' ? NOVEL : HEADPHONES], { page: Number(params.get('page')), totalElements: 30 }))
    const { user, router } = renderApp('/?name=e')
    await screen.findByRole('article', { name: 'Wireless Headphones' })
    expect(screen.getByRole('status')).toHaveTextContent('30 products')

    await user.click(screen.getByRole('button', { name: 'Go to page 2' }))

    expect(await screen.findByRole('article', { name: 'The Long Novel' })).toBeInTheDocument()
    expect(router.state.location.search).toBe('?name=e&page=2')
    expect(requests.at(-1)?.get('page')).toBe('1')
    expect(screen.getByRole('button', { name: 'page 2' })).toHaveAttribute('aria-current', 'page')
  })

  it('offers the first page when the address points past the last one', async () => {
    catalog((params) => (params.get('page') === '0' ? page([HEADPHONES], { totalElements: 1 }) : page([], { page: 4, totalElements: 1 })))
    const { user, router } = renderApp('/?page=5')

    await user.click(await screen.findByRole('button', { name: 'Go to the first page' }))

    expect(router.state.location.search).toBe('')
    expect(await screen.findByRole('article', { name: 'Wireless Headphones' })).toBeInTheDocument()
  })

  it('shows a server error with its reference and retries', async () => {
    let calls = 0
    server.use(
      http.get(apiUrl('/products'), () => {
        calls += 1
        return calls === 1
          ? HttpResponse.json({ status: 500, detail: 'internal', traceId: 'abc123' }, { status: 500 })
          : HttpResponse.json(page([HEADPHONES]))
      }),
    )
    const { user } = renderApp('/')

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Something went wrong on our side. Try again later (reference abc123).')
    expect(alert).not.toHaveTextContent('internal')
    await user.click(within(alert).getByRole('button', { name: 'Retry' }))

    expect(await screen.findByRole('article', { name: 'Wireless Headphones' })).toBeInTheDocument()
  })

  it('still lists products when the categories cannot be loaded', async () => {
    catalog()
    server.use(http.get(apiUrl('/categories'), () => HttpResponse.json({ status: 503 }, { status: 503 })))
    renderApp('/')

    expect(await screen.findByRole('article', { name: 'Wireless Headphones' })).toBeInTheDocument()
    expect(await screen.findByText('Categories could not be loaded.')).toBeInTheDocument()
  })

  it('opens a product, and its page links back to the same search', async () => {
    catalog()
    server.use(http.get(apiUrl('/products/1'), () => HttpResponse.json(HEADPHONES)))
    const { user, router } = renderApp('/?categoryId=2')

    await user.click(await screen.findByRole('link', { name: /Wireless Headphones/ }))
    expect(router.state.location.pathname).toBe('/products/1')
    expect(await screen.findByRole('heading', { level: 1, name: 'Wireless Headphones' })).toBeInTheDocument()

    await user.click(screen.getByRole('link', { name: 'Back to products' }))
    expect(router.state.location.pathname).toBe('/')
    expect(router.state.location.search).toBe('?categoryId=2')
  })
})
