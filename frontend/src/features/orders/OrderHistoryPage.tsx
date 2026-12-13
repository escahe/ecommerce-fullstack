import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import CardActionArea from '@mui/material/CardActionArea'
import CardContent from '@mui/material/CardContent'
import Chip from '@mui/material/Chip'
import Pagination from '@mui/material/Pagination'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { Link as RouterLink, useSearchParams } from 'react-router'

import { errorMessage } from '../../api/problem'
import { formatPrice } from '../catalog/format'
import { formatOrderDate, itemCount, orderNumber, statusLabel } from './format'
import { ORDERS_PAGE_SIZE, useListOrdersQuery, type Order } from './ordersApi'

/** The server accepts pages 0 to 10 000; anything else in the address means the first page. */
const MAX_PAGE = 10_001

/** `/orders`: the signed-in customer's orders, newest first. The page number lives in the address. */
export function OrderHistoryPage() {
  const [params, setParams] = useSearchParams()
  const page = readPage(params.get('page'))
  const { data, error, isLoading, isFetching, refetch } = useListOrdersQuery({ page: page - 1, size: ORDERS_PAGE_SIZE })

  const goToPage = (next: number) => {
    setParams(next > 1 ? { page: String(next) } : {})
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  return (
    <Stack spacing={3}>
      <Typography component="h1" variant="h4" sx={{ fontWeight: 700 }}>
        My orders
      </Typography>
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
        <Stack spacing={2} aria-busy="true" aria-label="Loading orders">
          {Array.from({ length: 3 }, (_, index) => (
            <Skeleton key={index} variant="rounded" height={96} />
          ))}
        </Stack>
      ) : data.content.length === 0 ? (
        <NoOrders pastTheEnd={data.totalElements > 0} onFirstPage={() => goToPage(1)} />
      ) : (
        <Box aria-busy={isFetching} sx={{ opacity: isFetching ? 0.6 : 1, transition: 'opacity 150ms' }}>
          <Stack spacing={2} component="ul" sx={{ listStyle: 'none', m: 0, p: 0 }}>
            {data.content.map((order) => (
              <li key={order.id}>
                <OrderCard order={order} />
              </li>
            ))}
          </Stack>
          {data.totalPages > 1 && (
            <Pagination
              count={data.totalPages}
              page={data.page + 1}
              onChange={(_event, next) => goToPage(next)}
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

function OrderCard({ order }: { order: Order }) {
  const status = statusLabel(order.status)
  const units = order.items.reduce((total, item) => total + item.quantity, 0)
  return (
    <Card variant="outlined">
      <CardActionArea component={RouterLink} to={`/orders/${order.id}`} aria-label={`Order ${orderNumber(order.id)}`}>
        <CardContent>
          <Stack
            direction={{ xs: 'column', sm: 'row' }}
            spacing={1}
            sx={{ justifyContent: 'space-between', alignItems: { sm: 'center' } }}
          >
            <Stack spacing={0.5}>
              <Stack direction="row" spacing={1} sx={{ alignItems: 'center', flexWrap: 'wrap' }}>
                <Typography component="h2" variant="subtitle1" sx={{ fontWeight: 600 }}>
                  Order {orderNumber(order.id)}
                </Typography>
                <Chip size="small" variant="outlined" color={status.color} label={status.text} />
              </Stack>
              <Typography variant="body2" color="text.secondary">
                {formatOrderDate(order.createdAt)} · {itemCount(units)}
              </Typography>
            </Stack>
            <Typography variant="h6" component="p">
              {formatPrice(order.total)}
            </Typography>
          </Stack>
        </CardContent>
      </CardActionArea>
    </Card>
  )
}

function NoOrders({ pastTheEnd, onFirstPage }: { pastTheEnd: boolean; onFirstPage: () => void }) {
  return (
    <Stack spacing={2} sx={{ py: 6, alignItems: 'center', textAlign: 'center' }}>
      <Typography component="h2" variant="h6">
        {pastTheEnd ? 'There are no orders on this page' : 'You have not placed any orders yet'}
      </Typography>
      {pastTheEnd ? (
        <Button variant="contained" onClick={onFirstPage}>
          Go to the first page
        </Button>
      ) : (
        <Button variant="contained" component={RouterLink} to="/">
          Browse products
        </Button>
      )}
    </Stack>
  )
}

function readPage(value: string | null): number {
  if (value === null || !/^\d{1,6}$/.test(value)) {
    return 1
  }
  const page = Number(value)
  return page >= 1 && page <= MAX_PAGE ? page : 1
}
