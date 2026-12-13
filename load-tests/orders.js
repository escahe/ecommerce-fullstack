// Order creation under contention: many concurrent checkouts of one product with
// limited stock. Proves the stock never oversells and every accepted order took
// exactly one unit, while measuring the order endpoint.
//   docker compose --profile loadtest run --rm k6 run /scripts/orders.js
// Uses the demo admin (Docker profile) to create its own product, and registers its
// own customer: the demo catalog and the demo customer are not touched. The product
// is deactivated at the end.
import http from 'k6/http'
import { check, fail } from 'k6'
import { Counter } from 'k6/metrics'

const BASE_URL = __ENV.BASE_URL || 'https://localhost:3443'
const STOCK = Number(__ENV.STOCK || 1000)
const ATTEMPTS = Number(__ENV.ATTEMPTS || 1500)
// Latency goal for the order endpoint. CI raises it: there the run checks correctness.
const P95_MS = Number(__ENV.P95_MS || 1000)

const created = new Counter('orders_created')
const rejected = new Counter('orders_out_of_stock')

// 409 (sold out) is an expected answer here, not a failed request.
http.setResponseCallback(http.expectedStatuses(200, 201, 204, 409))

export const options = {
  insecureSkipTLSVerify: true,
  scenarios: {
    checkout: {
      executor: 'shared-iterations',
      vus: 50,
      iterations: ATTEMPTS,
      maxDuration: '2m',
    },
  },
  thresholds: {
    // Only 201 (order placed) and 409 (sold out) are valid answers.
    checks: ['rate==1'],
    'http_req_duration{name:place-order}': [`p(95)<${P95_MS}`],
  },
}

function login(email, password) {
  const response = http.post(`${BASE_URL}/api/auth/login`, JSON.stringify({ email, password }), {
    headers: { 'Content-Type': 'application/json' },
  })
  if (response.status !== 200) fail(`login failed for ${email}: ${response.status}`)
  return { Authorization: `Bearer ${response.json('accessToken')}`, 'Content-Type': 'application/json' }
}

function orderCount(headers) {
  return http.get(`${BASE_URL}/api/orders?size=1`, { headers }).json('totalElements')
}

export function setup() {
  const admin = login('admin@ecommerce.local', 'Admin123!demo')
  const registered = http.post(
    `${BASE_URL}/api/auth/register`,
    JSON.stringify({ email: `load-${Date.now()}@example.com`, password: 'LoadTest123!', fullName: 'Load Test' }),
    { headers: { 'Content-Type': 'application/json' } },
  )
  if (registered.status !== 201) fail(`could not register the test customer: ${registered.status}`)
  const customer = { Authorization: `Bearer ${registered.json('accessToken')}`, 'Content-Type': 'application/json' }
  const categoryId = http.get(`${BASE_URL}/api/categories`).json('0.id')
  const product = http.post(
    `${BASE_URL}/api/products`,
    JSON.stringify({ name: `Load test ${Date.now()}`, price: '9.99', stock: STOCK, categoryId }),
    { headers: admin },
  )
  if (product.status !== 201) fail(`could not create the test product: ${product.status}`)
  return { admin, customer, productId: product.json('id'), ordersBefore: orderCount(customer) }
}

export default function ({ customer, productId }) {
  const response = http.post(
    `${BASE_URL}/api/orders`,
    JSON.stringify({ items: [{ productId, quantity: 1 }] }),
    { headers: { ...customer, 'Idempotency-Key': crypto.randomUUID() }, tags: { name: 'place-order' } },
  )
  check(response, { 'placed (201) or sold out (409)': (r) => r.status === 201 || r.status === 409 })
  if (response.status === 201) created.add(1)
  if (response.status === 409) rejected.add(1)
}

export function teardown({ admin, customer, productId, ordersBefore }) {
  const stockLeft = http.get(`${BASE_URL}/api/products/${productId}`).json('stock')
  const ordersPlaced = orderCount(customer) - ordersBefore
  const sold = STOCK - stockLeft
  console.log(`stock ${STOCK} -> ${stockLeft}, units sold ${sold}, orders placed ${ordersPlaced}`)
  check(null, {
    'stock never negative': () => stockLeft >= 0,
    'one unit per order (no lost or extra decrement)': () => sold === ordersPlaced,
    'sold out when demand exceeds stock': () => ATTEMPTS < STOCK || stockLeft === 0,
  })
  http.del(`${BASE_URL}/api/products/${productId}`, null, { headers: admin })
}
