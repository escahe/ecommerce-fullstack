import Card from '@mui/material/Card'
import CardActionArea from '@mui/material/CardActionArea'
import CardContent from '@mui/material/CardContent'
import Chip from '@mui/material/Chip'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { Link as RouterLink, useLocation } from 'react-router'

import type { Product } from './catalogApi'
import { formatPrice, stockLabel } from './format'
import { ProductImage } from './ProductImage'

/** A product in the list; the whole card opens its detail page. */
export function ProductCard({ product }: { product: Product }) {
  const location = useLocation()
  const stock = stockLabel(product.stock)
  return (
    <Card variant="outlined" sx={{ height: '100%' }} component="article" aria-labelledby={`product-${product.id}`}>
      <CardActionArea
        component={RouterLink}
        to={`/products/${product.id}`}
        // The detail page links back to this exact search.
        state={{ catalogSearch: location.search }}
        sx={{ height: '100%', display: 'flex', flexDirection: 'column', alignItems: 'stretch' }}
      >
        <ProductImage src={product.imageUrl} alt={product.name} />
        <CardContent sx={{ flexGrow: 1, display: 'flex', flexDirection: 'column', gap: 1 }}>
          <Typography variant="caption" color="text.secondary">
            {product.category.name}
          </Typography>
          <Typography id={`product-${product.id}`} component="h2" variant="subtitle1" sx={{ fontWeight: 600, lineHeight: 1.3 }}>
            {product.name}
          </Typography>
          <Stack direction="row" sx={{ mt: 'auto', alignItems: 'center', justifyContent: 'space-between', gap: 1 }}>
            <Typography variant="h6" component="p">
              {formatPrice(product.price)}
            </Typography>
            <Chip size="small" variant="outlined" color={stock.color} label={stock.text} />
          </Stack>
        </CardContent>
      </CardActionArea>
    </Card>
  )
}

/** The shape of a card while the first page loads. */
export function ProductCardSkeleton() {
  return (
    <Card variant="outlined" sx={{ height: '100%' }}>
      <Skeleton variant="rectangular" sx={{ aspectRatio: '3 / 2', height: 'auto' }} />
      <CardContent>
        <Skeleton width="40%" />
        <Skeleton width="80%" height={28} />
        <Skeleton width="30%" height={36} />
      </CardContent>
    </Card>
  )
}
