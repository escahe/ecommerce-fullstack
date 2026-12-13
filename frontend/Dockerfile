# syntax=docker/dockerfile:1

# ---- Build: installs from the lockfile and bundles the app ----
FROM node:24.24.0-alpine3.24 AS build
WORKDIR /app
COPY package.json package-lock.json ./
# Exactly what the lockfile pins, without install scripts of dependencies.
RUN --mount=type=cache,target=/root/.npm npm ci --ignore-scripts --no-audit --no-fund
COPY . .
RUN npm run build

# ---- Runtime: nginx on OpenSSL 3.5 (ML-KEM), non-root ----
FROM nginxinc/nginx-unprivileged:1.31.7-alpine3.24

USER root
# openssl CLI for the self-signed certificate; the default site is replaced by ours.
RUN apk add --no-cache openssl \
    && rm /etc/nginx/conf.d/default.conf \
    && mkdir -p /etc/nginx/certs \
    && chown nginx:nginx /etc/nginx/certs
COPY --chmod=755 nginx/05-generate-certificate.sh /docker-entrypoint.d/
COPY nginx/default.conf.template /etc/nginx/templates/
COPY --from=build /app/dist /usr/share/nginx/html
USER nginx

# Template values (see nginx/default.conf.template).
ENV BACKEND_ADDRESS=backend:8080 \
    HTTPS_PUBLIC_PORT=443 \
    CSP_IMG_SRC_EXTRA="" \
    HSTS_HEADER=""

EXPOSE 8080 8443

HEALTHCHECK --interval=10s --timeout=3s --start-period=10s --retries=5 \
    CMD curl -fsk -o /dev/null https://127.0.0.1:8443/ || exit 1
