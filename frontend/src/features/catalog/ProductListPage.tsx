import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Grid from '@mui/material/Grid'
import LinearProgress from '@mui/material/LinearProgress'
import Pagination from '@mui/material/Pagination'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { useCallback, useMemo, useState } from 'react'
import { useSearchParams } from 'react-router'

import { errorMessage } from '../../api/problem'
import { useListCategoriesQuery, useSearchProductsQuery } from './catalogApi'
import { ProductCard, ProductCardSkeleton } from './ProductCard'
import { ProductFilters, type FilterChange } from './ProductFilters'
import { NO_FILTERS, readFilters, toProductSearch, writeFilters } from './searchParams'

/** Two rows of placeholders on wide screens, enough to fill a phone screen. */
const SKELETON_CARDS = 8
const GRID_ITEM = { xs: 12, sm: 6, md: 4, lg: 3 } as const

/** The catalog: filters, results and pages. The filters live in the address bar. */
export function ProductListPage() {
  const [params, setParams] = useSearchParams()
  const filters = useMemo(() => readFilters(params), [params])
  // Remounting the filters on "clear" also drops drafts that were never applied (an invalid price).
  const [filtersKey, setFiltersKey] = useState(0)

  const categories = useListCategoriesQuery()
  const { data, error, isLoading, isFetching, refetch } = useSearchProductsQuery(toProductSearch(filters))

  const changeFilters = useCallback(
    (change: FilterChange) => setParams((current) => writeFilters({ ...readFilters(current), ...change, page: 1 })),
    [setParams],
  )
  const clearFilters = useCallback(() => {
    setParams((current) => writeFilters({ ...NO_FILTERS, sort: readFilters(current).sort }))
    setFiltersKey((key) => key + 1)
  }, [setParams])
  const goToPage = (page: number) => {
    setParams(writeFilters({ ...filters, page }))
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  return (
    <Stack spacing={3}>
      <Stack direction="row" sx={{ alignItems: 'baseline', justifyContent: 'space-between', flexWrap: 'wrap', gap: 1 }}>
        <Typography component="h1" variant="h4" sx={{ fontWeight: 700 }}>
          Products
        </Typography>
        <Typography color="text.secondary" role="status" aria-live="polite">
          {data && !error ? resultCount(data.totalElements) : ''}
        </Typography>
      </Stack>

      <ProductFilters
        key={filtersKey}
        filters={filters}
        categories={categories.data}
        categoriesFailed={categories.isError}
        onChange={changeFilters}
        onClear={clearFilters}
      />

      {error ? (
        <Alert
          severity="error"
          action={
            <Button color="inherit" size="small" onClick={() => refetch()}>
              Retry
            </Button>
          }
        >
          {errorMessage(error)}
        </Alert>
      ) : isLoading || !data ? (
        <Grid container spacing={2} aria-busy="true" aria-label="Loading products">
          {Array.from({ length: SKELETON_CARDS }, (_, index) => (
            <Grid key={index} size={GRID_ITEM}>
              <ProductCardSkeleton />
            </Grid>
          ))}
        </Grid>
      ) : data.content.length === 0 ? (
        <EmptyResults
          pastTheEnd={data.totalElements > 0}
          onFirstPage={() => goToPage(1)}
          onClear={clearFilters}
        />
      ) : (
        <Box sx={{ position: 'relative' }} aria-busy={isFetching}>
          {isFetching && <LinearProgress sx={{ position: 'absolute', top: -12, left: 0, right: 0 }} aria-label="Updating results" />}
          <Grid container spacing={2} sx={{ opacity: isFetching ? 0.6 : 1, transition: 'opacity 150ms' }}>
            {data.content.map((product) => (
              <Grid key={product.id} size={GRID_ITEM}>
                <ProductCard product={product} />
              </Grid>
            ))}
          </Grid>
          {data.totalPages > 1 && (
            <Pagination
              count={data.totalPages}
              page={data.page + 1}
              onChange={(_event, page) => goToPage(page)}
              color="primary"
              siblingCount={0}
              sx={{ mt: 3, display: 'flex', justifyContent: 'center' }}
            />
          )}
        </Box>
      )}
    </Stack>
  )
}

function EmptyResults({ pastTheEnd, onFirstPage, onClear }: { pastTheEnd: boolean; onFirstPage: () => void; onClear: () => void }) {
  return (
    <Stack spacing={2} sx={{ py: 6, alignItems: 'center', textAlign: 'center' }}>
      <Typography component="h2" variant="h6">
        {pastTheEnd ? 'There are no products on this page' : 'No products match your search'}
      </Typography>
      <Typography color="text.secondary">
        {pastTheEnd ? 'The results have fewer pages now.' : 'Try another name or category, or widen the price range.'}
      </Typography>
      {pastTheEnd ? (
        <Button variant="contained" onClick={onFirstPage}>
          Go to the first page
        </Button>
      ) : (
        <Button variant="contained" onClick={onClear}>
          Show all products
        </Button>
      )}
    </Stack>
  )
}

function resultCount(total: number): string {
  return total === 1 ? '1 product' : `${total} products`
}
