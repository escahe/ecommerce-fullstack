#!/usr/bin/env bash
# Checks the running Docker Compose stack: HTTPS with TLS 1.3 only and hybrid
# post-quantum key exchange, security headers, HTTP redirect, the /api proxy,
# non-root containers and the rate limit behind nginx. Used by CI and locally:
#   docker compose up -d --build --wait && bash scripts/smoke-test.sh
# Ports follow the same variables as docker-compose.yml.
set -uo pipefail

HTTPS_URL="https://localhost:${FRONTEND_HTTPS_PORT:-3443}"
HTTP_URL="http://localhost:${FRONTEND_HTTP_PORT:-3000}"
BACKEND_URL="http://localhost:${BACKEND_PORT:-8080}"
compose=(docker compose ${COMPOSE_PROJECT_NAME:+-p "$COMPOSE_PROJECT_NAME"})
failures=0

pass() { echo "PASS  $1"; }
fail() { echo "FAIL  $1"; failures=$((failures + 1)); }
expect() { # description, actual, expected
  if [[ "$2" == "$3" ]]; then pass "$1"; else fail "$1 (expected '$3', got '$2')"; fi
}

# OpenSSL 3.5 inside the nginx image: the CI runner's OpenSSL has no ML-KEM.
tls_group() { # client groups
  "${compose[@]}" exec -T frontend sh -c \
    "openssl s_client -connect 127.0.0.1:8443 -servername localhost -groups $1 </dev/null 2>/dev/null" \
    | sed -n 's/^Negotiated TLS1.3 group: //p' | tr -d '\r'
}

echo "== TLS"
expect "hybrid X25519MLKEM768 negotiated" "$(tls_group X25519MLKEM768)" "X25519MLKEM768"
expect "hybrid SecP384r1MLKEM1024 negotiated" "$(tls_group SecP384r1MLKEM1024)" "SecP384r1MLKEM1024"
expect "a default OpenSSL 3.5 client gets the hybrid group" "$(tls_group X25519MLKEM768:X25519)" "X25519MLKEM768"
if "${compose[@]}" exec -T frontend sh -c \
  "openssl s_client -connect 127.0.0.1:8443 -tls1_2 </dev/null >/dev/null 2>&1"; then
  fail "TLS 1.2 is refused"
else
  pass "TLS 1.2 is refused"
fi

echo "== HTTP"
headers=$(curl -sk -D - -o /dev/null "$HTTPS_URL/" | tr -d '\r')
header() { grep -i "^$1:" <<<"$headers" | head -1 | cut -d' ' -f2-; }
expect "app served over HTTPS" "$(head -1 <<<"$headers" | cut -d' ' -f2)" "200"
csp=$(header Content-Security-Policy)
[[ "$csp" == *"script-src 'self';"* && "$csp" == *"frame-ancestors 'none'"* && "$csp" == *"object-src 'none'"* ]] \
  && pass "Content-Security-Policy blocks inline scripts and framing" || fail "Content-Security-Policy: '$csp'"
expect "X-Content-Type-Options" "$(header X-Content-Type-Options)" "nosniff"
expect "Referrer-Policy" "$(header Referrer-Policy)" "no-referrer"
expect "X-Frame-Options" "$(header X-Frame-Options)" "DENY"
expect "nginx version hidden" "$(header Server)" "nginx"
expect "index.html is not cached" "$(header Cache-Control)" "no-cache"
expect "HTTP redirects to HTTPS" \
  "$(curl -s -o /dev/null -w '%{http_code} %{redirect_url}' "$HTTP_URL/orders?page=2")" \
  "301 $HTTPS_URL/orders?page=2"
expect "client-side route serves the app" "$(curl -sk -o /dev/null -w '%{http_code}' "$HTTPS_URL/orders/123")" "200"
expect "API proxied by nginx" "$(curl -sk -o /dev/null -w '%{http_code}' "$HTTPS_URL/api/products?size=1")" "200"
expect "API errors are ProblemDetail" \
  "$(curl -sk -o /dev/null -w '%{http_code} %{content_type}' "$HTTPS_URL/api/orders")" "401 application/problem+json"
expect "actuator not exposed through nginx" \
  "$(curl -sk "$HTTPS_URL/actuator/health" | grep -c '"status"')" "0"
# Browsers send an Origin header on POST; the backend must see it as same-origin.
expect "login from the app's origin (demo customer)" \
  "$(curl -sk -o /dev/null -w '%{http_code}' -H "Origin: $HTTPS_URL" -H 'Content-Type: application/json' \
    -d '{"email":"customer@ecommerce.local","password":"Customer123!demo"}' "$HTTPS_URL/api/auth/login")" "200"
expect "another origin is still refused by CORS" \
  "$(curl -sk -o /dev/null -w '%{http_code}' -H 'Origin: https://evil.example' -H 'Content-Type: application/json' \
    -d '{"email":"customer@ecommerce.local","password":"Customer123!demo"}' "$HTTPS_URL/api/auth/login")" "403"
expect "Swagger UI on the backend port" "$(curl -s -o /dev/null -w '%{http_code}' "$BACKEND_URL/v3/api-docs")" "200"

echo "== Containers"
expect "backend runs as non-root" "$("${compose[@]}" exec -T backend id -u | tr -d '\r')" "10001"
expect "frontend runs as non-root" "$("${compose[@]}" exec -T frontend id -u | tr -d '\r')" "101"

echo "== Rate limit behind the proxy"
# A forged X-Forwarded-For must not give each request a new client address.
# Runs last: it uses up this client's login attempts for the next minute.
codes=""
for i in $(seq 1 12); do
  codes+="$(curl -sk -o /dev/null -w '%{http_code}' -H "X-Forwarded-For: 203.0.113.$i" \
    -H 'Content-Type: application/json' -d '{"email":"nobody@example.com","password":"not-the-password"}' \
    "$HTTPS_URL/api/auth/login") "
done
[[ "$codes" == *429* ]] && pass "login rate limit holds with forged X-Forwarded-For" \
  || fail "login rate limit bypassed: $codes"

echo
if ((failures > 0)); then
  echo "$failures check(s) failed"
  exit 1
fi
echo "All checks passed"
