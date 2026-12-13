import ImageNotSupportedOutlinedIcon from '@mui/icons-material/ImageNotSupportedOutlined'
import Box from '@mui/material/Box'
import { useState } from 'react'

/**
 * A product picture in a fixed 3:2 frame, so the grid does not jump while images
 * load. A missing or broken image shows a neutral placeholder. The URL comes from
 * the API, which only accepts http(s) URLs for it.
 */
export function ProductImage({ src, alt, eager = false }: { src: string | null; alt: string; eager?: boolean }) {
  const [failedSrc, setFailedSrc] = useState<string | null>(null)
  const showImage = src !== null && failedSrc !== src
  return (
    <Box
      sx={{
        aspectRatio: '3 / 2',
        width: '100%',
        bgcolor: 'grey.100',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        overflow: 'hidden',
      }}
    >
      {showImage ? (
        <Box
          component="img"
          src={src}
          alt={alt}
          loading={eager ? 'eager' : 'lazy'}
          decoding="async"
          referrerPolicy="no-referrer"
          onError={() => setFailedSrc(src)}
          sx={{ width: '100%', height: '100%', objectFit: 'cover', display: 'block' }}
        />
      ) : (
        <ImageNotSupportedOutlinedIcon titleAccess={`No image for ${alt}`} sx={{ fontSize: 48, color: 'grey.400' }} />
      )}
    </Box>
  )
}
