import ArrowBackIcon from '@mui/icons-material/ArrowBack'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Chip from '@mui/material/Chip'
import Divider from '@mui/material/Divider'
import Link from '@mui/material/Link'
import Paper from '@mui/material/Paper'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { Link as RouterLink, useLocation, useParams } from 'react-router'

import { errorMessage, isApiError } from '../../api/problem'
import { formatPrice } from '../catalog/format'
import { formatOrderDate, isOrderId, orderNumber, statusLabel } from './format'
import { useGetOrderQuery, type Order } from './ordersApi'

/** `/orders/:id`. Another customer's order is a 404 from the server, shown as "not found". */
export function OrderDetailPage() {
  const { id } = useParams()
  return (
    <Stack spacing={2}>
      <div>
        <Button component={RouterLink} to="/orders" startIcon={<ArrowBackIcon />}>
          My orders
        </Button>
      </div>
      {isOrderId(id) ? <OrderDetail id={id} /> : <OrderNotFound />}
    </Stack>
  )
}

function OrderDetail({ id }: { id: string }) {
  const { data: order, error, isLoading, refetch } = useGetOrderQuery(id)
  const location = useLocation()
  const state = location.state as { placed?: unknown; replayed?: unknown } | null

  if (isLoading) {
    return (
      <Stack spacing={1} aria-busy="true" aria-label="Loading order">
        <Skeleton width="40%" height={48} />
        <Skeleton variant="rounded" height={160} />
      </Stack>
    )
  }
  if (error) {
    if (isApiError(error) && error.status === 404) {
      return <OrderNotFound />
    }
    return (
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
    )
  }
  if (!order) {
    return null
  }

  return (
    <Stack spacing={2}>
      {state?.placed === true && (
        <Alert severity="success">
          {state.replayed === true
            ? 'Your order had already been placed; it was not placed twice.'
            : 'Thank you! Your order has been placed.'}
        </Alert>
      )}
      <OrderHeader order={order} />
      <Paper variant="outlined" sx={{ p: { xs: 2, sm: 3 } }}>
        <Stack spacing={2} divider={<Divider flexItem />} component="ul" aria-label="Products" sx={{ listStyle: 'none', m: 0, p: 0 }}>
          {order.items.map((item) => (
            <Stack
              key={item.productId}
              component="li"
              direction="row"
              spacing={2}
              sx={{ justifyContent: 'space-between', alignItems: 'baseline' }}
            >
              <Stack spacing={0.5} sx={{ minWidth: 0 }}>
                <Link component={RouterLink} to={`/products/${item.productId}`} sx={{ fontWeight: 600, overflowWrap: 'anywhere' }}>
                  {item.productName}
                </Link>
                <Typography variant="body2" color="text.secondary">
                  {item.quantity} × {formatPrice(item.unitPrice)}
                </Typography>
              </Stack>
              <Typography sx={{ fontWeight: 600, whiteSpace: 'nowrap' }}>{formatPrice(item.subtotal)}</Typography>
            </Stack>
          ))}
        </Stack>
        <Divider sx={{ my: 2 }} />
        <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'baseline' }}>
          <Typography sx={{ fontWeight: 600 }}>Total</Typography>
          <Typography variant="h6" component="p">
            {formatPrice(order.total)}
          </Typography>
        </Stack>
      </Paper>
    </Stack>
  )
}

function OrderHeader({ order }: { order: Order }) {
  const status = statusLabel(order.status)
  return (
    <Stack spacing={0.5}>
      <Stack direction="row" spacing={1} sx={{ alignItems: 'center', flexWrap: 'wrap' }}>
        <Typography component="h1" variant="h4" sx={{ fontWeight: 700 }}>
          Order {orderNumber(order.id)}
        </Typography>
        <Chip variant="outlined" color={status.color} label={status.text} />
      </Stack>
      <Typography color="text.secondary">Placed on {formatOrderDate(order.createdAt)}</Typography>
      <Typography variant="body2" color="text.secondary" sx={{ overflowWrap: 'anywhere' }}>
        Reference {order.id}
      </Typography>
    </Stack>
  )
}

function OrderNotFound() {
  return (
    <Stack spacing={1} sx={{ py: 6, alignItems: 'center', textAlign: 'center' }}>
      <Typography component="h1" variant="h5">
        Order not found
      </Typography>
      <Typography color="text.secondary">Check the address, or open the order from your order history.</Typography>
    </Stack>
  )
}
