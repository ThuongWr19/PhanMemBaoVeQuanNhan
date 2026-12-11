# Stage 1: Build ứng dụng React
FROM node:20-alpine AS build
WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
# Vite sẽ tự động đọc biến môi trường VITE_* từ Render ở bước này
RUN npm run build

# Stage 2: Serve bằng Nginx
FROM nginx:1.27-alpine
# Copy file build từ stage 1
COPY --from=build /app/dist /usr/share/nginx/html
# Copy file cấu hình Nginx tùy chỉnh
COPY nginx.conf /etc/nginx/conf.d/default.conf

# Render yêu cầu expose port (thường là 80 hoặc 10000)
EXPOSE 80

# Chạy Nginx ở chế độ foreground (bắt buộc để Web Service không bị tắt)
CMD ["nginx", "-g", "daemon off;"]