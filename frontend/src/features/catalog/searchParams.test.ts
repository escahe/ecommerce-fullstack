import { describe, expect, it } from 'vitest'

import {
  hasFilters,
  NO_FILTERS,
  PAGE_SIZE,
  priceError,
  rangeError,
  readFilters,
  toProductSearch,
  writeFilters,
} from './searchParams'

const read = (query: string) => readFilters(new URLSearchParams(query))

describe('catalog search parameters', () => {
  it('reads every filter from the address', () => {
    expect(read('name=lamp&categoryId=3&minPrice=10&maxPrice=99.5&sort=price,desc&page=2')).toEqual({
      name: 'lamp',
      categoryId: 3,
      minPrice: '10',
      maxPrice: '99.5',
      sort: 'price,desc',
      page: 2,
    })
  })

  it('has no filters for an empty address', () => {
    expect(read('')).toEqual(NO_FILTERS)
    expect(hasFilters(NO_FILTERS)).toBe(false)
  })

  it.each([
    ['categoryId=abc', { categoryId: null }],
    ['categoryId=0', { categoryId: null }],
    ['categoryId=-4', { categoryId: null }],
    ['minPrice=-1', { minPrice: '' }],
    ['maxPrice=1e3', { maxPrice: '' }],
    ['minPrice=10.999', { minPrice: '' }],
    ['minPrice=12345678901', { minPrice: '' }],
    ['sort=password,asc', { sort: 'name,asc' }],
    ["sort=name;drop table products", { sort: 'name,asc' }],
    ['page=0', { page: 1 }],
    ['page=x', { page: 1 }],
    ['page=99999', { page: 10_000 }],
  ])('drops the invalid value in %s', (query, expected) => {
    expect(read(query)).toMatchObject(expected)
  })

  it('drops an inverted price range instead of sending a request the server rejects', () => {
    expect(read('minPrice=50&maxPrice=10')).toMatchObject({ minPrice: '', maxPrice: '' })
  })

  it('trims the name and cuts it to the server limit', () => {
    expect(read(`name=${encodeURIComponent('  lamp  ')}`).name).toBe('lamp')
    expect(read(`name=${'a'.repeat(200)}`).name).toHaveLength(120)
  })

  it('writes only what differs from the defaults', () => {
    expect(writeFilters(NO_FILTERS).toString()).toBe('')
    expect(writeFilters({ ...NO_FILTERS, name: 'usb c', categoryId: 2, sort: 'price,asc', page: 3 }).toString()).toBe(
      'name=usb+c&categoryId=2&sort=price%2Casc&page=3',
    )
  })

  it('survives a round trip through the address', () => {
    const filters = { name: 'desk', categoryId: 5, minPrice: '1.5', maxPrice: '20', sort: 'createdAt,desc' as const, page: 4 }
    expect(readFilters(writeFilters(filters))).toEqual(filters)
  })

  it('builds the API request with zero-based pages and no empty parameters', () => {
    expect(toProductSearch(NO_FILTERS)).toEqual({
      name: undefined,
      categoryId: undefined,
      minPrice: undefined,
      maxPrice: undefined,
      sort: undefined,
      page: 0,
      size: PAGE_SIZE,
    })
    expect(toProductSearch({ ...NO_FILTERS, minPrice: '5', sort: 'price,desc', page: 2 })).toMatchObject({
      minPrice: '5',
      sort: 'price,desc',
      page: 1,
    })
  })

  it('validates prices like the backend', () => {
    expect(priceError('')).toBeNull()
    expect(priceError(' 25 ')).toBeNull()
    expect(priceError('25.99')).toBeNull()
    expect(priceError('25.999')).toBe('Enter an amount like 25 or 25.99.')
    expect(priceError('-3')).not.toBeNull()
    expect(priceError('abc')).not.toBeNull()
    expect(rangeError('10', '9.99')).toBe('Must not be more than the maximum.')
    expect(rangeError('10', '10')).toBeNull()
    expect(rangeError('', '1')).toBeNull()
  })
})
