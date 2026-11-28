# syntax=docker/dockerfile:1.7
# RecipeHub frontend: build the Vite app, then serve static files with unprivileged Nginx.

# ---- Build stage -------------------------------------------------------------
FROM node:22-alpine AS build
WORKDIR /app
# Optional secret "extra_ca": PEM CA for TLS-inspecting proxies (build step only, not stored).
# npm reads the standard HTTPS_PROXY build arg on its own.
COPY package.json package-lock.json ./
RUN --mount=type=secret,id=extra_ca,required=false \
    --mount=type=cache,target=/root/.npm \
    if [ -s /run/secrets/extra_ca ]; then export NODE_EXTRA_CA_CERTS=/run/secrets/extra_ca; fi && \
    npm ci --no-audit --no-fund
COPY . .
RUN npm run build

# ---- Runtime stage -----------------------------------------------------------
FROM nginxinc/nginx-unprivileged:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=10s --retries=5 \
  CMD wget -qO- http://127.0.0.1:8080/healthz >/dev/null 2>&1 || exit 1
