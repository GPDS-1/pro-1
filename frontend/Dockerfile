# ---- build ----
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
# Ruta donde se publica el sitio. Por defecto prod (/pro-1/); el compose de test manda /test/pro-1/
ARG VITE_BASE=/pro-1/
ARG VITE_API_BASE=/pro-1-api
ARG VITE_TOKEN_KEY=pro1.token
ENV VITE_BASE=$VITE_BASE VITE_API_BASE=$VITE_API_BASE VITE_TOKEN_KEY=$VITE_TOKEN_KEY
RUN npm run build

# ---- runtime ----
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
