// Catalog search under load: anonymous users browsing and filtering the catalog
// through nginx (HTTPS, same path as the browser).
//   docker compose --profile loadtest run --rm k6 run /scripts/catalog.js
import http from 'k6/http'
import { check } from 'k6'

const BASE_URL = __ENV.BASE_URL || 'https://localhost:3443'

export const options = {
  // The local stack uses a self-signed certificate.
  insecureSkipTLSVerify: true,
  scenarios: {
    browse: {
      executor: 'ramping-vus',
      stages: [
        { duration: '15s', target: 50 },
        { duration: '45s', target: 50 },
        { duration: '10s', target: 0 },
      ],
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<500'],
  },
}

const NAMES = ['', '', 'book', 'shoe', 'monitor', 'a', 'wool']
const SORTS = ['name,asc', 'price,asc', 'price,desc', 'createdAt,desc']

function pick(list) {
  return list[Math.floor(Math.random() * list.length)]
}

export function setup() {
  const categories = http.get(`${BASE_URL}/api/categories`).json()
  return { categoryIds: categories.map((category) => category.id) }
}

export default function ({ categoryIds }) {
  const params = [`size=12`, `sort=${encodeURIComponent(pick(SORTS))}`]
  const name = pick(NAMES)
  if (name) params.push(`name=${name}`)
  if (Math.random() < 0.4) params.push(`categoryId=${pick(categoryIds)}`)
  if (Math.random() < 0.3) params.push('minPrice=20.00', 'maxPrice=150.00')

  const list = http.get(`${BASE_URL}/api/products?${params.join('&')}`, { tags: { name: 'search' } })
  check(list, { 'search 200': (r) => r.status === 200 })

  const products = list.json('content') || []
  if (products.length > 0) {
    const detail = http.get(`${BASE_URL}/api/products/${pick(products).id}`, { tags: { name: 'detail' } })
    check(detail, { 'detail 200': (r) => r.status === 200 })
  }
}
