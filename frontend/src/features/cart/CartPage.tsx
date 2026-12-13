import DeleteOutlineIcon from '@mui/icons-material/DeleteOutlined'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import CircularProgress from '@mui/material/CircularProgress'
import Divider from '@mui/material/Divider'
import Grid from '@mui/material/Grid'
import IconButton from '@mui/material/IconButton'
import Link from '@mui/material/Link'
import Paper from '@mui/material/Paper'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { useRef } from 'react'
import { shallowEqual } from 'react-redux'
import { Link as RouterLink, useLocation, useNavigate } from 'react-router'

import { useAppDispatch, useAppSelector } from '../../app/hooks'
import { errorMessage, isApiError } from '../../api/problem'
import { QuantityPicker } from '../../components/QuantityPicker'
import { selectCurrentUser, selectIsAuthenticated } from '../auth/authSlice'
import { catalogApi, useGetProductQuery, type Product } from '../catalog/catalogApi'
import { formatPrice } from '../catalog/format'
import { ProductImage } from '../catalog/ProductImage'
import { itemCount } from '../orders/format'
import { usePlaceOrderMutation } from '../orders/ordersApi'
import {
  checkoutStarted,
  MAX_QUANTITY_PER_PRODUCT,
  quantityChanged,
  removedFromCart,
  selectCartLines,
  type CartLine,
} from './cartSlice'
import { newIdempotencyKey } from './idempotencyKey'

/** `/cart`: open to guests too; placing the order needs a customer account. */
export function CartPage() {
  const lines = useAppSelector(selectCartLines)
  return (
    <Stack spacing={3}>
      <Typography component="h1" variant="h4" sx={{ fontWeight: 700 }}>
        Your cart
      </Typography>
      {lines.length === 0 ? <EmptyCart /> : <CartContents lines={lines} />}
    </Stack>
  )
}

/** Whether a line can be ordered, from what the API says about its product now. */
type LineStatus =
  | { kind: 'loading' }
  | { kind: 'missing' }
  | { kind: 'error' }
  | { kind: 'unavailable'; product: Product }
  | { kind: 'short'; product: Product }
  | { kind: 'ok'; product: Product }

type ProductResult = { data?: Product; error?: unknown }

function lineStatus(line: CartLine, result: ProductResult): LineStatus {
  const product = result.data
  if (product) {
    if (!product.active) {
      return { kind: 'unavailable', product }
    }
    return product.stock < line.quantity ? { kind: 'short', product } : { kind: 'ok', product }
  }
  if (result.error) {
    return isApiError(result.error) && result.error.status === 404 ? { kind: 'missing' } : { kind: 'error' }
  }
  return { kind: 'loading' }
}

function CartContents({ lines }: { lines: CartLine[] }) {
  // Each line subscribes to its product; the summary reads the same cache entries.
  const results = useAppSelector(
    (state) => lines.map((line) => catalogApi.endpoints.getProduct.select(line.productId)(state)),
    shallowEqual,
  )
  const statuses = lines.map((line, index) => lineStatus(line, results[index] ?? {}))

  const checkout = useCheckout(lines, statuses)

  return (
    <Grid container spacing={3}>
      <Grid size={{ xs: 12, md: 8 }}>
        <Stack spacing={2} component="ul" aria-label="Products in your cart" sx={{ listStyle: 'none', m: 0, p: 0 }}>
          {lines.map((line, index) => (
            <CartLineRow key={line.productId} line={line} status={statuses[index]!} locked={checkout.placing} />
          ))}
        </Stack>
      </Grid>
      <Grid size={{ xs: 12, md: 4 }}>
        <OrderSummary lines={lines} statuses={statuses} checkout={checkout} />
      </Grid>
    </Grid>
  )
}

/**
 * Placing the order. One `Idempotency-Key` per checkout attempt, kept in the cart
 * state (and so across a reload) until the cart changes: if the first request timed
 * out after the server created the order, the retry gets that same order back.
 */
function useCheckout(lines: CartLine[], statuses: LineStatus[]) {
  const dispatch = useAppDispatch()
  const navigate = useNavigate()
  const checkoutKey = useAppSelector((state) => state.cart.checkoutKey)
  const [placeOrder, { isLoading, error, originalArgs }] = usePlaceOrderMutation()
  // The button is disabled while the request runs, but two clicks can arrive before
  // React renders it disabled: this flag drops the second one synchronously.
  const inFlight = useRef(false)

  const ready = statuses.every((status) => status.kind === 'ok')
  // An error belongs to the attempt that failed; once the cart changes it is stale.
  const shownError = error && originalArgs?.idempotencyKey === checkoutKey ? error : undefined

  const place = async () => {
    if (inFlight.current || !ready) {
      return
    }
    inFlight.current = true
    const key = checkoutKey ?? newIdempotencyKey()
    if (key !== checkoutKey) {
      dispatch(checkoutStarted(key))
    }
    try {
      const { order, replayed } = await placeOrder({
        items: lines.map(({ productId, quantity }) => ({ productId, quantity })),
        idempotencyKey: key,
      }).unwrap()
      // The cart was already emptied by the reducer when the order was confirmed.
      navigate(`/orders/${order.id}`, { state: { placed: true, replayed } })
    } catch {
      // Shown from the mutation state.
    } finally {
      inFlight.current = false
    }
  }

  return { place, placing: isLoading, ready, error: shownError }
}

function CartLineRow({ line, status, locked }: { line: CartLine; status: LineStatus; locked: boolean }) {
  const dispatch = useAppDispatch()
  // Stock is read again every time the cart opens: it may have changed since the product was added.
  const { refetch } = useGetProductQuery(line.productId, { refetchOnMountOrArgChange: true })
  const product = 'product' in status ? status.product : undefined
  const name = product?.name ?? `Product ${line.productId}`
  const remove = () => dispatch(removedFromCart(line.productId))

  return (
    <Paper component="li" variant="outlined" sx={{ p: 2, ...LINE_GRID }} aria-label={name}>
      <Box sx={{ gridArea: 'image', width: { xs: 72, sm: 96 }, borderRadius: 1, overflow: 'hidden' }}>
        {status.kind === 'loading' ? (
          <Skeleton variant="rectangular" sx={{ aspectRatio: '3 / 2', height: 'auto' }} />
        ) : (
          <ProductImage src={product?.imageUrl ?? null} alt={name} />
        )}
      </Box>
      <Stack spacing={0.5} sx={{ gridArea: 'info', minWidth: 0 }}>
        {status.kind === 'loading' ? (
          <>
            <Skeleton width={160} aria-label="Loading product" />
            <Skeleton width={80} />
          </>
        ) : (
          <>
            {product ? (
              <Link component={RouterLink} to={`/products/${line.productId}`} sx={{ fontWeight: 600, overflowWrap: 'anywhere' }}>
                {product.name}
              </Link>
            ) : (
              <Typography sx={{ fontWeight: 600 }}>{name}</Typography>
            )}
            {product && (
              <Typography variant="body2" color="text.secondary">
                {formatPrice(product.price)} each
              </Typography>
            )}
          </>
        )}
        <LineProblem status={status} quantity={line.quantity} onRetry={() => refetch()} />
      </Stack>
      <Box sx={{ gridArea: 'quantity' }}>
        <QuantityPicker
          value={line.quantity}
          max={product ? Math.min(product.stock, MAX_QUANTITY_PER_PRODUCT) : line.quantity}
          onChange={(quantity) => dispatch(quantityChanged({ productId: line.productId, quantity }))}
          disabled={locked || !product || !product.active}
        />
      </Box>
      <Typography sx={{ gridArea: 'subtotal', textAlign: 'right', fontWeight: 600, whiteSpace: 'nowrap', minWidth: { sm: 80 } }}>
        {status.kind === 'ok' || status.kind === 'short' ? formatPrice(subtotalCents(status.product.price, line.quantity) / 100) : ''}
      </Typography>
      <IconButton
        aria-label={`Remove ${name}`}
        onClick={remove}
        disabled={locked}
        sx={{ gridArea: 'remove', justifySelf: 'end', alignSelf: { xs: 'start', sm: 'center' } }}
      >
        <DeleteOutlineIcon />
      </IconButton>
    </Paper>
  )
}

/**
 * One cart line. On a phone the remove button sits next to the name and the quantity
 * gets its own row, so nothing overflows at 320 px; from `sm` up it is a single row.
 */
const LINE_GRID = {
  display: 'grid',
  columnGap: 2,
  rowGap: 1.5,
  alignItems: 'center',
  gridTemplateColumns: { xs: 'auto minmax(0, 1fr) auto', sm: 'auto minmax(0, 1fr) auto auto auto' },
  gridTemplateAreas: {
    xs: '"image info remove" "quantity quantity subtotal"',
    sm: '"image info quantity subtotal remove"',
  },
} as const

function LineProblem({ status, quantity, onRetry }: { status: LineStatus; quantity: number; onRetry: () => void }) {
  switch (status.kind) {
    case 'missing':
      return <InlineAlert severity="error">This product does not exist any more. Remove it to continue.</InlineAlert>
    case 'unavailable':
      return <InlineAlert severity="error">This product is no longer sold. Remove it to continue.</InlineAlert>
    case 'short':
      return (
        <InlineAlert severity="warning">
          {status.product.stock === 0
            ? 'Out of stock. Remove it to continue.'
            : `Only ${status.product.stock} left; you have ${quantity}. Lower the quantity to continue.`}
        </InlineAlert>
      )
    case 'error':
      return (
        <InlineAlert
          severity="error"
          action={
            <Button color="inherit" size="small" onClick={onRetry}>
              Retry
            </Button>
          }
        >
          Could not load this product.
        </InlineAlert>
      )
    default:
      return null
  }
}

function InlineAlert(props: React.ComponentProps<typeof Alert>) {
  return <Alert variant="outlined" sx={{ py: 0, mt: 0.5 }} {...props} />
}

function OrderSummary({
  lines,
  statuses,
  checkout,
}: {
  lines: CartLine[]
  statuses: LineStatus[]
  checkout: ReturnType<typeof useCheckout>
}) {
  const units = lines.reduce((total, line) => total + line.quantity, 0)
  const known = statuses.every((status) => 'product' in status)
  // Whole cents, so the estimate has no float rounding; the server's total is the real one.
  const totalCents = statuses.reduce(
    (total, status, index) => total + ('product' in status ? subtotalCents(status.product.price, lines[index]!.quantity) : 0),
    0,
  )

  return (
    <Paper variant="outlined" sx={{ p: { xs: 2, sm: 3 }, position: { md: 'sticky' }, top: { md: 88 } }}>
      <Stack spacing={2}>
        <Typography component="h2" variant="h6">
          Order summary
        </Typography>
        <Stack direction="row" sx={{ justifyContent: 'space-between' }}>
          <Typography color="text.secondary">{itemCount(units)}</Typography>
          <Typography>{known ? formatPrice(totalCents / 100) : '…'}</Typography>
        </Stack>
        <Divider />
        <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'baseline' }}>
          <Typography sx={{ fontWeight: 600 }}>Estimated total</Typography>
          <Typography variant="h6" component="p">
            {known ? formatPrice(totalCents / 100) : '…'}
          </Typography>
        </Stack>
        <Typography variant="body2" color="text.secondary">
          The final total is calculated with current prices when the order is placed.
        </Typography>
        <CheckoutAction checkout={checkout} />
      </Stack>
    </Paper>
  )
}

function CheckoutAction({ checkout }: { checkout: ReturnType<typeof useCheckout> }) {
  const authenticated = useAppSelector((state) => selectIsAuthenticated(state))
  const user = useAppSelector(selectCurrentUser)
  const location = useLocation()

  if (!authenticated) {
    return (
      <Button variant="contained" size="large" component={RouterLink} to="/login" state={{ from: location }}>
        Log in to place your order
      </Button>
    )
  }
  if (user?.role === 'ADMIN') {
    return <Alert severity="info">Administrators manage the catalog and cannot place orders.</Alert>
  }
  return (
    <Stack spacing={2}>
      {checkout.error !== undefined && <Alert severity="error">{checkoutError(checkout.error)}</Alert>}
      <Button
        variant="contained"
        size="large"
        onClick={() => void checkout.place()}
        disabled={checkout.placing || !checkout.ready}
        startIcon={checkout.placing ? <CircularProgress size={20} color="inherit" /> : undefined}
      >
        {checkout.placing ? 'Placing order…' : 'Place order'}
      </Button>
      {!checkout.ready && !checkout.placing && (
        <Typography variant="body2" color="text.secondary">
          Fix the products marked above to place your order.
        </Typography>
      )}
    </Stack>
  )
}

/** What went wrong, and whether trying again is safe. */
function checkoutError(error: unknown): string {
  if (isApiError(error)) {
    if (error.status === 409) {
      return 'Some products do not have enough stock any more. The cart now shows what is left.'
    }
    if (error.status === 422) {
      return 'Some products can no longer be ordered. Remove them to continue.'
    }
    if (error.status === 'NETWORK_ERROR' || error.status >= 500) {
      // The order may have been created before the connection dropped; the retry
      // sends the same Idempotency-Key, so the server returns it instead of a second one.
      return `${errorMessage(error)} Trying again will not place a second order.`
    }
  }
  return errorMessage(error)
}

function EmptyCart() {
  return (
    <Stack spacing={2} sx={{ py: 6, alignItems: 'center', textAlign: 'center' }}>
      <Typography component="h2" variant="h6">
        Your cart is empty
      </Typography>
      <Typography color="text.secondary">Add products from the catalog to place an order.</Typography>
      <Button variant="contained" component={RouterLink} to="/">
        Browse products
      </Button>
    </Stack>
  )
}

function subtotalCents(price: number, quantity: number): number {
  return Math.round(price * 100) * quantity
}
