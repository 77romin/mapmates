# 프론트 이미지. 화면을 빌드해서 Caddy 가 내보낸다.
# Caddy 는 /api 와 /images 요청을 백엔드로 넘기고, 도메인을 주면 HTTPS 인증서를 알아서 받는다.

FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
# 화면이 부를 API 주소. 빌드할 때 굳어진다 (예: https://mapmates.example.com)
ARG VITE_API_BASE
ENV VITE_API_BASE=$VITE_API_BASE
RUN test -n "$VITE_API_BASE" || (echo "VITE_API_BASE 가 비어 있다" && exit 1)
RUN npm run build

FROM caddy:2-alpine
COPY Caddyfile /etc/caddy/Caddyfile
COPY --from=build /app/dist /srv
