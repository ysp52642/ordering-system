#!/usr/bin/env bash
set -euo pipefail

APP_DIR="${APP_DIR:-/opt/ordering-system}"
SERVICE_NAME="ordering-backend"

echo "==> [1/4] 拉取 GitHub 最新程式碼 ($APP_DIR)"
cd "$APP_DIR"
git pull --ff-only origin main

echo "==> [2/4] 打包 Spring Boot 後端 JAR"
cd "$APP_DIR/backend"
mvn clean package -DskipTests

echo "==> [3/4] 建置 Vue 3 前端靜態檔"
cd "$APP_DIR/frontend"
npm ci
npm run build

echo "==> [4/4] 重啟後端服務並重載 Nginx"
sudo systemctl restart "$SERVICE_NAME"
sudo nginx -t
sudo systemctl reload nginx

echo "✅ 部署更新完成！查看後端狀態："
sudo systemctl --no-pager status "$SERVICE_NAME" | head -n 15
