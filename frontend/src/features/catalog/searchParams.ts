import type { ProductSearch } from './catalogApi'

/** Products per page: 12 fills rows of 1, 2, 3 and 4 columns. The server allows up to 100. */
export const PAGE_SIZE = 12

/** The backend's limits (`ProductSearchRequest`), checked here so a request it would reject is never sent. */
export const MAX_NAME_LENGTH = 120
const MAX_PAGE = 10_000
/** Like `@DecimalMin("0.00") @Digits(integer = 10, fraction = 2)`. */
const PRICE = /^\d{1,10}(\.\d{1,2})?$/

/** The sort orders offered in the list, from the backend's allow-list. */
export const SORT_OPTIONS = [
  { value: 'name,asc', label: 'Name (A–Z)' },
  { value: 'price,asc', label: 'Price: low to high' },
  { value: 'price,desc', label: 'Price: high to low' },
  { value: 'createdAt,desc', label: 'Newest first' },
] as const

export type SortValue = (typeof SORT_OPTIONS)[number]['value']
export const DEFAULT_SORT: SortValue = 'name,asc'

/**
 * The catalog filters as they live in the address bar, so a search can be bookmarked,
 * shared and reached with the back button. Empty strings mean "no filter".
 */
export interface CatalogFilters {
  name: string
  categoryId: number | null
  minPrice: string
  maxPrice: string
  sort: SortValue
  /** One-based, as shown to users. */
  page: number
}

export const NO_FILTERS: CatalogFilters = {
  name: '',
  categoryId: null,
  minPrice: '',
  maxPrice: '',
  sort: DEFAULT_SORT,
  page: 1,
}

/**
 * Reads the filters from the query string. Anything invalid (an edited or old link)
 * is dropped instead of being sent, so a bad address shows the catalog, not an error.
 */
export function readFilters(params: URLSearchParams): CatalogFilters {
  const name = (params.get('name') ?? '').trim().slice(0, MAX_NAME_LENGTH)
  const categoryId = positiveInt(params.get('categoryId'))
  let minPrice = validPrice(params.get('minPrice'))
  let maxPrice = validPrice(params.get('maxPrice'))
  if (rangeError(minPrice, maxPrice)) {
    minPrice = ''
    maxPrice = ''
  }
  const sortParam = params.get('sort')
  const sort = SORT_OPTIONS.find((option) => option.value === sortParam)?.value ?? DEFAULT_SORT
  const page = Math.min(positiveInt(params.get('page')) ?? 1, MAX_PAGE)
  return { name, categoryId, minPrice, maxPrice, sort, page }
}

/** The query string for `filters`, without the defaults, so links stay short. */
export function writeFilters(filters: CatalogFilters): URLSearchParams {
  const params = new URLSearchParams()
  if (filters.name) params.set('name', filters.name)
  if (filters.categoryId !== null) params.set('categoryId', String(filters.categoryId))
  if (filters.minPrice) params.set('minPrice', filters.minPrice)
  if (filters.maxPrice) params.set('maxPrice', filters.maxPrice)
  if (filters.sort !== DEFAULT_SORT) params.set('sort', filters.sort)
  if (filters.page > 1) params.set('page', String(filters.page))
  return params
}

/** The API request for `filters`; the API counts pages from zero. */
export function toProductSearch(filters: CatalogFilters): ProductSearch {
  return {
    name: filters.name || undefined,
    categoryId: filters.categoryId ?? undefined,
    minPrice: filters.minPrice || undefined,
    maxPrice: filters.maxPrice || undefined,
    sort: filters.sort === DEFAULT_SORT ? undefined : filters.sort,
    page: filters.page - 1,
    size: PAGE_SIZE,
  }
}

export function hasFilters(filters: CatalogFilters): boolean {
  return Boolean(filters.name || filters.categoryId !== null || filters.minPrice || filters.maxPrice)
}

/** The message for a price the user typed, or null when it is empty or valid. */
export function priceError(text: string): string | null {
  const value = text.trim()
  return value === '' || PRICE.test(value) ? null : 'Enter an amount like 25 or 25.99.'
}

/** The message for an inverted range, or null. Both prices must already be valid. */
export function rangeError(minPrice: string, maxPrice: string): string | null {
  if (minPrice === '' || maxPrice === '') {
    return null
  }
  return Number(minPrice) > Number(maxPrice) ? 'Must not be more than the maximum.' : null
}

function validPrice(text: string | null): string {
  const value = (text ?? '').trim()
  return PRICE.test(value) ? value : ''
}

function positiveInt(text: string | null): number | null {
  if (text === null || !/^\d{1,9}$/.test(text)) {
    return null
  }
  const value = Number(text)
  return value > 0 ? value : null
}
