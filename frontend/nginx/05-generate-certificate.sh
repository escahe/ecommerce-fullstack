#!/bin/sh
# Creates a self-signed ECDSA P-384 certificate for local use on the first start.
# The certificate lives in a volume, so the browser exception survives restarts.
# A real certificate mounted at the same paths is used as it is.
set -eu

dir=/etc/nginx/certs
if [ -s "$dir/tls.crt" ] && [ -s "$dir/tls.key" ]; then
  exit 0
fi

echo "$0: generating a self-signed ECDSA P-384 certificate for localhost"
openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-384 -sha384 -nodes -days 397 \
  -subj "/CN=localhost" \
  -addext "subjectAltName=DNS:localhost,DNS:frontend,IP:127.0.0.1,IP:::1" \
  -addext "keyUsage=critical,digitalSignature" \
  -addext "extendedKeyUsage=serverAuth" \
  -keyout "$dir/tls.key" -out "$dir/tls.crt" 2>/dev/null
chmod 600 "$dir/tls.key"
