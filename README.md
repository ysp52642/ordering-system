# 餐飲點餐系統（Ordering System）

本專案為前後端分離 Monorepo 餐飲掃碼點餐與廚房出餐管理系統。

## 技術架構

- **資料庫**：PostgreSQL 16（透過 Docker Compose 啟動，含 Healthcheck）
- **資料庫遷移**：Flyway（`V1__init.sql` 建立資料表、`V2__seed_data.sql` 建立預設資料）
- **後端**：Spring Boot 4 + Java 21 + Maven + Spring Boot Starter JDBC（`JdbcClient` / `NamedParameterJdbcTemplate` 原生 SQL，無 JPA/Hibernate）+ Jackson 3 `ObjectMapper` 與 PostgreSQL `PGobject`（`jsonb`）雙向映射 + Spring Security JWT + SpringDoc OpenAPI 3
- **前端**：Vue 3 (`<script setup lang="ts">`) + TypeScript (`strict: true`) + Vite + Pinia + Vue Router 4 + Axios + 模組化 SCSS（無 Tailwind CSS）

## 目錄結構

```text
ordering-system/
├── docker-compose.yml     # PostgreSQL 16 容器與健康檢查
├── README.md              # 專案說明與本機啟動指引
├── backend/               # Spring Boot 4 + JDBC 後端服務
└── frontend/              # Vue 3 + TypeScript + SCSS 前端應用
```

## 預設測試資料

- **管理員帳號**：`admin` / `admin123`（BCrypt 加密儲存於 `admin_users`）
- **餐桌**：4 組（`T01`、`T02`、`T03`、`T04`）
- **餐點**：4 個分類、8 道完整含客製化規格（JSONB）的測試餐點

## 本機啟動步驟

### 1. 啟動 PostgreSQL 16 資料庫

```bash
cd ordering-system
docker compose up -d
```

### 2. 啟動後端服務（Port 8080）

```bash
cd ordering-system/backend
mvn spring-boot:run
```

啟動後會自動執行 Flyway 遷移，可透過以下位置檢視 OpenAPI 文件：
- Swagger UI：`http://localhost:8080/swagger-ui/index.html`

### 3. 啟動前端服務（Port 5173）

```bash
cd ordering-system/frontend
npm install
npm run dev
```

- 顧客點餐頁面：`http://localhost:5173/menu?table=T01`
- 管理員登入頁面：`http://localhost:5173/admin/login`
