import { createApi } from '@reduxjs/toolkit/query/react'

import { axiosBaseQuery } from './axiosBaseQuery'

/**
 * The one RTK Query API of the app. Each feature adds its endpoints with
 * `api.injectEndpoints`, so they share the cache, the base query and the tags.
 */
export const api = createApi({
  reducerPath: 'api',
  baseQuery: axiosBaseQuery(),
  tagTypes: ['Me', 'Product', 'Order'],
  endpoints: () => ({}),
})
