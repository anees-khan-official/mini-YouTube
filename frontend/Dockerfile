# Frontend image: builds the React application, then serves the built files with Nginx

# ---- build ----
FROM node:22-alpine AS build
WORKDIR /build
ENV NODE_OPTIONS="--max-old-space-size=450"
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

# ---- serve ----
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /build/dist /usr/share/nginx/html
EXPOSE 80
HEALTHCHECK --interval=15s --timeout=3s --retries=3 \
    CMD wget -qO- http://127.0.0.1/ >/dev/null || exit 1
