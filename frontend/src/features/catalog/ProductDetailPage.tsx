import AddShoppingCartIcon from '@mui/icons-material/AddShoppingCart'
import ArrowBackIcon from '@mui/icons-material/ArrowBack'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Chip from '@mui/material/Chip'
import Grid from '@mui/material/Grid'
import Paper from '@mui/material/Paper'
import Skeleton from '@mui/material/Skeleton'
import Snackbar from '@mui/material/Snackbar'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { useState } from 'react'
import { Link as RouterLink, useLocation, useParams } from 'react-router'

import { useAppDispatch, useAppSelector } from '../../app/hooks'
import { errorMessage, isApiError } from '../../api/problem'
import { QuantityPicker } from '../../components/QuantityPicker'
import { selectCurrentUser } from '../auth/authSlice'
import { addedToCart, MAX_QUANTITY_PER_PRODUCT, selectQuantityInCart } from '../cart/cartSlice'
import { useGetProductQuery, type Product } from './catalogApi'
import { formatPrice, stockLabel } from './format'
import { ProductImage } from './ProductImage'

/** `/products/:id`. An id that is not a positive whole number is "not found" without asking the server. */
export function ProductDetailPage() {
  const { id } = useParams()
  const productId = id !== undefined && /^\d{1,15}$/.test(id) && Number(id) > 0 ? Number(id) : null
  return (
    <Stack spacing={2}>
      <BackToCatalog />
      {productId === null ? <ProductNotFound /> : <ProductDetail productId={productId} />}
    </Stack>
  )
}

function ProductDetail({ productId }: { productId: number }) {
  const { data: product, error, isLoading, refetch } = useGetProductQuery(productId)

  if (isLoading) {
    return <DetailSkeleton />
  }
  if (error) {
    if (isApiError(error) && error.status === 404) {
      return <ProductNotFound />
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
  if (!product) {
    return null
  }

  const stock = stockLabel(product.stock)
  return (
    <Grid container spacing={{ xs: 2, md: 4 }}>
      <Grid size={{ xs: 12, md: 6 }}>
        <Paper variant="outlined" sx={{ overflow: 'hidden' }}>
          <ProductImage src={product.imageUrl} alt={product.name} eager />
        </Paper>
      </Grid>
      <Grid size={{ xs: 12, md: 6 }}>
        <Stack spacing={2}>
          <Typography variant="overline" color="text.secondary" sx={{ lineHeight: 1.5 }}>
            {product.category.name}
          </Typography>
          <Typography component="h1" variant="h4" sx={{ fontWeight: 700, overflowWrap: 'anywhere' }}>
            {product.name}
          </Typography>
          <Stack direction="row" spacing={2} sx={{ alignItems: 'center', flexWrap: 'wrap' }}>
            <Typography variant="h5" component="p">
              {formatPrice(product.price)}
            </Typography>
            {product.active && <Chip variant="outlined" color={stock.color} label={stock.text} />}
          </Stack>
          {product.description && (
            <Typography color="text.secondary" sx={{ whiteSpace: 'pre-line', overflowWrap: 'anywhere' }}>
              {product.description}
            </Typography>
          )}
          <PurchaseBox product={product} />
        </Stack>
      </Grid>
    </Grid>
  )
}

/** Quantity and "Add to cart", or the reason the product cannot be bought. */
function PurchaseBox({ product }: { product: Product }) {
  const dispatch = useAppDispatch()
  const user = useAppSelector(selectCurrentUser)
  const inCart = useAppSelector((state) => selectQuantityInCart(state, product.id))
  const [quantity, setQuantity] = useState(1)
  const [added, setAdded] = useState<number | null>(null)

  if (user?.role === 'ADMIN') {
    return <Alert severity="info">Administrators manage the catalog and cannot place orders.</Alert>
  }
  if (!product.active) {
    return <Alert severity="warning">This product is no longer sold.</Alert>
  }

  const remaining = Math.max(0, Math.min(product.stock, MAX_QUANTITY_PER_PRODUCT) - inCart)
  const amount = Math.min(quantity, Math.max(1, remaining))
  const add = () => {
    dispatch(addedToCart({ productId: product.id, quantity: amount, available: product.stock }))
    setAdded(amount)
    setQuantity(1)
  }

  return (
    <Stack spacing={2}>
      {inCart > 0 && (
        <Typography variant="body2" color="text.secondary">
          {inCart === 1 ? '1 unit is already in your cart.' : `${inCart} units are already in your cart.`}
        </Typography>
      )}
      {product.stock > 0 && remaining > 0 ? (
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ alignItems: { xs: 'stretch', sm: 'center' } }}>
          <QuantityPicker value={amount} max={remaining} onChange={setQuantity} />
          <Button variant="contained" size="large" startIcon={<AddShoppingCartIcon />} onClick={add}>
            Add to cart
          </Button>
        </Stack>
      ) : (
        <Button variant="contained" size="large" disabled>
          {product.stock > 0 ? 'Maximum quantity in your cart' : 'Out of stock'}
        </Button>
      )}
      <Snackbar
        open={added !== null}
        autoHideDuration={4000}
        onClose={() => setAdded(null)}
        message={added === 1 ? 'Added 1 unit to your cart.' : `Added ${added} units to your cart.`}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }}
      />
    </Stack>
  )
}

/** Back to the list, with the search the user came from when there was one. */
function BackToCatalog() {
  const location = useLocation()
  const state = location.state as { catalogSearch?: unknown } | null
  // Only a query string is accepted, so the link always stays on the catalog page.
  const search = typeof state?.catalogSearch === 'string' && state.catalogSearch.startsWith('?') ? state.catalogSearch : ''
  return (
    <div>
      <Button component={RouterLink} to={{ pathname: '/', search }} startIcon={<ArrowBackIcon />}>
        Back to products
      </Button>
    </div>
  )
}

function ProductNotFound() {
  return (
    <Stack spacing={1} sx={{ py: 6, alignItems: 'center', textAlign: 'center' }}>
      <Typography component="h1" variant="h5">
        Product not found
      </Typography>
      <Typography color="text.secondary">It may have been removed, or the address is wrong.</Typography>
    </Stack>
  )
}

function DetailSkeleton() {
  return (
    <Grid container spacing={{ xs: 2, md: 4 }} aria-busy="true" aria-label="Loading product">
      <Grid size={{ xs: 12, md: 6 }}>
        <Skeleton variant="rectangular" sx={{ aspectRatio: '3 / 2', height: 'auto', borderRadius: 1 }} />
      </Grid>
      <Grid size={{ xs: 12, md: 6 }}>
        <Skeleton width="30%" />
        <Skeleton width="80%" height={48} />
        <Skeleton width="25%" height={40} />
        <Skeleton height={96} />
      </Grid>
    </Grid>
  )
}
