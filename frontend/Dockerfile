FROM node:22-alpine AS build
WORKDIR /workspace
COPY package*.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginx:1.27-alpine
ENV NGINX_ENVSUBST_FILTER=^(PORT|BACKEND_URL)$
COPY nginx.conf /etc/nginx/templates/default.conf.template
COPY --from=build /workspace/dist/bolsa_trabajo_web/browser /usr/share/nginx/html
EXPOSE 80
