# ---- Stage 1: build the static files ----
FROM --platform=$BUILDPLATFORM node:24-alpine AS build
WORKDIR /app

# Install dependencies first: this layer is reused until package-lock.json changes.
COPY package.json package-lock.json ./
RUN npm ci

# Build the production bundle into /app/dist
COPY . .
RUN npm run build

# ---- Stage 2: serve them with Nginx ----
FROM nginx:stable-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80