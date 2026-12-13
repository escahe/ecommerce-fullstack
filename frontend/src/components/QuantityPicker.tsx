import AddIcon from '@mui/icons-material/Add'
import RemoveIcon from '@mui/icons-material/Remove'
import IconButton from '@mui/material/IconButton'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import { useState } from 'react'

interface Props {
  value: number
  max: number
  onChange: (value: number) => void
  disabled?: boolean
  label?: string
}

/**
 * A whole number from 1 to `max`, with buttons for touch screens. Typed text is
 * kept while editing and clamped into range when the field loses focus.
 */
export function QuantityPicker({ value, max, onChange, disabled = false, label = 'Quantity' }: Props) {
  const [text, setText] = useState(String(value))
  const [shown, setShown] = useState(value)
  if (value !== shown) {
    setShown(value)
    setText(String(value))
  }
  const commit = (next: number) => {
    const clamped = clamp(next, max)
    setText(String(clamped))
    onChange(clamped)
  }

  return (
    <Stack direction="row" spacing={0.5} sx={{ alignItems: 'center' }}>
      <IconButton aria-label="Decrease quantity" onClick={() => commit(value - 1)} disabled={disabled || value <= 1}>
        <RemoveIcon />
      </IconButton>
      <TextField
        label={label}
        value={text}
        disabled={disabled}
        size="small"
        onChange={(event) => {
          const digits = event.target.value.replace(/\D/g, '').slice(0, 3)
          setText(digits)
          if (digits !== '') {
            onChange(clamp(Number(digits), max))
          }
        }}
        onBlur={() => commit(text === '' ? 1 : Number(text))}
        slotProps={{ htmlInput: { inputMode: 'numeric', style: { textAlign: 'center' } } }}
        sx={{ width: 80 }}
      />
      <IconButton aria-label="Increase quantity" onClick={() => commit(value + 1)} disabled={disabled || value >= max}>
        <AddIcon />
      </IconButton>
    </Stack>
  )
}

function clamp(value: number, max: number): number {
  return Math.max(1, Math.min(Math.trunc(value) || 1, Math.max(1, max)))
}
