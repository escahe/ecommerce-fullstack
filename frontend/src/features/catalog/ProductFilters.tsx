import SearchIcon from '@mui/icons-material/Search'
import Button from '@mui/material/Button'
import Grid from '@mui/material/Grid'
import InputAdornment from '@mui/material/InputAdornment'
import MenuItem from '@mui/material/MenuItem'
import Paper from '@mui/material/Paper'
import TextField from '@mui/material/TextField'
import { useEffect, useState, type FormEvent } from 'react'

import type { Category } from './catalogApi'
import {
  hasFilters,
  MAX_NAME_LENGTH,
  priceError,
  rangeError,
  SORT_OPTIONS,
  type CatalogFilters,
  type SortValue,
} from './searchParams'

/** Typing pauses this long before the list is searched, so each key press does not send a request. */
export const SEARCH_DEBOUNCE_MS = 400

export type FilterChange = Partial<Omit<CatalogFilters, 'page'>>

interface Props {
  filters: CatalogFilters
  categories: Category[] | undefined
  categoriesFailed: boolean
  onChange: (change: FilterChange) => void
  onClear: () => void
}

/**
 * The catalog filters. Name and prices are edited as drafts and applied after a short
 * pause (or at once with Enter); category and sort apply at once. Invalid prices stay
 * in the field with a message and are never sent.
 */
export function ProductFilters({ filters, categories, categoriesFailed, onChange, onClear }: Props) {
  const [name, setName] = useDraft(filters.name)
  const [minPrice, setMinPrice] = useDraft(filters.minPrice)
  const [maxPrice, setMaxPrice] = useDraft(filters.maxPrice)

  const minError = priceError(minPrice)
  const maxError = priceError(maxPrice)
  const inverted = !minError && !maxError ? rangeError(minPrice.trim(), maxPrice.trim()) : null
  const pricesValid = !minError && !maxError && !inverted

  const nameValue = name.trim()
  const minValue = minPrice.trim()
  const maxValue = maxPrice.trim()

  useEffect(() => {
    if (nameValue === filters.name) {
      return
    }
    const timer = setTimeout(() => onChange({ name: nameValue }), SEARCH_DEBOUNCE_MS)
    return () => clearTimeout(timer)
  }, [nameValue, filters.name, onChange])

  useEffect(() => {
    if (!pricesValid || (minValue === filters.minPrice && maxValue === filters.maxPrice)) {
      return
    }
    const timer = setTimeout(() => onChange({ minPrice: minValue, maxPrice: maxValue }), SEARCH_DEBOUNCE_MS)
    return () => clearTimeout(timer)
  }, [pricesValid, minValue, maxValue, filters.minPrice, filters.maxPrice, onChange])

  const applyNow = (event: FormEvent) => {
    event.preventDefault()
    onChange(pricesValid ? { name: nameValue, minPrice: minValue, maxPrice: maxValue } : { name: nameValue })
  }

  const dirty = hasFilters(filters) || name !== '' || minPrice !== '' || maxPrice !== ''

  return (
    <Paper variant="outlined" component="form" role="search" aria-label="Filter products" onSubmit={applyNow} noValidate sx={{ p: 2 }}>
      <Grid container spacing={2} sx={{ alignItems: 'flex-start' }}>
        <Grid size={{ xs: 12, md: 5 }}>
          <TextField
            label="Search by name"
            type="search"
            value={name}
            onChange={(event) => setName(event.target.value)}
            fullWidth
            size="small"
            slotProps={{
              htmlInput: { maxLength: MAX_NAME_LENGTH, enterKeyHint: 'search' },
              input: {
                startAdornment: (
                  <InputAdornment position="start">
                    <SearchIcon fontSize="small" />
                  </InputAdornment>
                ),
              },
            }}
          />
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <TextField
            select
            label="Category"
            value={filters.categoryId === null ? '' : String(filters.categoryId)}
            onChange={(event) => onChange({ categoryId: event.target.value === '' ? null : Number(event.target.value) })}
            disabled={!categories}
            error={categoriesFailed}
            helperText={categoriesFailed ? 'Categories could not be loaded.' : undefined}
            fullWidth
            size="small"
            slotProps={{ select: { displayEmpty: true }, inputLabel: { shrink: true } }}
          >
            <MenuItem value="">All categories</MenuItem>
            {categories?.map((category) => (
              <MenuItem key={category.id} value={String(category.id)}>
                {category.name}
              </MenuItem>
            ))}
          </TextField>
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 4 }}>
          <TextField
            select
            label="Sort by"
            value={filters.sort}
            onChange={(event) => onChange({ sort: event.target.value as SortValue })}
            fullWidth
            size="small"
          >
            {SORT_OPTIONS.map((option) => (
              <MenuItem key={option.value} value={option.value}>
                {option.label}
              </MenuItem>
            ))}
          </TextField>
        </Grid>
        <Grid size={{ xs: 6, md: 3 }}>
          <PriceField label="Min price" value={minPrice} onChange={setMinPrice} error={minError ?? inverted} />
        </Grid>
        <Grid size={{ xs: 6, md: 3 }}>
          <PriceField label="Max price" value={maxPrice} onChange={setMaxPrice} error={maxError} />
        </Grid>
        <Grid size={{ xs: 12, md: 'auto' }} sx={{ ml: { md: 'auto' } }}>
          <Button variant="text" onClick={onClear} disabled={!dirty} fullWidth>
            Clear filters
          </Button>
        </Grid>
      </Grid>
      {/* Lets Enter apply the filters on every browser, without a visible button. */}
      <button type="submit" hidden aria-hidden="true" tabIndex={-1} />
    </Paper>
  )
}

function PriceField({ label, value, onChange, error }: { label: string; value: string; onChange: (value: string) => void; error: string | null }) {
  return (
    <TextField
      label={label}
      value={value}
      onChange={(event) => onChange(event.target.value)}
      error={Boolean(error)}
      helperText={error ?? undefined}
      fullWidth
      size="small"
      slotProps={{
        htmlInput: { inputMode: 'decimal', maxLength: 13 },
        input: { startAdornment: <InputAdornment position="start">$</InputAdornment> },
      }}
    />
  )
}

/**
 * Text the user edits before it is applied. When the applied value changes from
 * outside (back button, a link, a cleared filter) the draft follows it, unless it
 * already says the same thing (so a trailing space being typed is kept).
 */
function useDraft(applied: string): [string, (value: string) => void] {
  const [draft, setDraft] = useState(applied)
  const [seen, setSeen] = useState(applied)
  if (applied !== seen) {
    setSeen(applied)
    if (draft.trim() !== applied) {
      setDraft(applied)
    }
  }
  return [draft, setDraft]
}
