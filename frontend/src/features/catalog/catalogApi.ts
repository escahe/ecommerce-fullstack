import { api } from '../../api/api'

export interface Category {
  id: number
  name: string
}

export interface Product {
  id: number
  name: string
  description: string | null
  /** JSON number with at most two decimals; display only: the server computes every total. */
  price: number
  stock: number
  imageUrl: string | null
  /** False once an administrator removed it from the catalog: it can no longer be ordered. */
  active: boolean
  category: Category
  version: number
}

/** One page of a list, as the backend's `PageResponse` sends it. */
export interface Page<T> {
  content: T[]
  /** Zero-based. */
  page: number
  size: number
  totalElements: number
  totalPages: number
}

/** Query parameters of `GET /api/products`, already validated (see `searchParams.ts`). */
export interface ProductSearch {
  name?: string
  categoryId?: number
  /** Kept as the text the user typed, so no float rounding reaches the server. */
  minPrice?: string
  maxPrice?: string
  sort?: string
  /** Zero-based. */
  page: number
  size: number
}

export const catalogApi = api.injectEndpoints({
  endpoints: (build) => ({
    searchProducts: build.query<Page<Product>, ProductSearch>({
      query: (params) => ({ url: '/products', params }),
      // Placing an order changes stock, so it refreshes the lists and the products it held.
      providesTags: [{ type: 'Product', id: 'LIST' }],
    }),
    getProduct: build.query<Product, number>({
      query: (id) => ({ url: `/products/${id}` }),
      providesTags: (_result, _error, id) => [{ type: 'Product', id }],
    }),
    listCategories: build.query<Category[], void>({
      query: () => ({ url: '/categories' }),
      // Categories change only with a release (the server caches them for 5 minutes too).
      keepUnusedDataFor: 300,
    }),
  }),
})

export const { useSearchProductsQuery, useGetProductQuery, useListCategoriesQuery } = catalogApi
