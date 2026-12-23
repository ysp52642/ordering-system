# Ubuntu 原生部署指南（免 Docker）

本目錄提供 **一畝田手工拉麵點餐系統** 在 Ubuntu 伺服器上免 Docker 的正式部署範本（`systemd` + `Nginx`）。

## 首次部署步驟

### 1. 安裝環境（Java 21、Maven、Node.js 22、Nginx、Git）

```bash
sudo apt update
sudo apt install -y git nginx openjdk-21-jdk maven curl
curl -fsSL https://deb.nodesource.com/setup_22.x | sudo -E bash -
sudo apt install -y nodejs
```

### 2. 拉取專案至 `/opt/ordering-system`

```bash
sudo mkdir -p /opt/ordering-system
sudo chown -R "$USER:$USER" /opt/ordering-system
git clone https://github.com/ysp52642/ordering-system.git /opt/ordering-system
```

### 3. 設定環境變數檔

```bash
sudo cp /opt/ordering-system/deploy/ubuntu/ordering-backend.env.example /etc/ordering-backend.env
sudo nano /etc/ordering-backend.env
sudo chmod 600 /etc/ordering-backend.env
```

請務必填入正確的 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`、`JWT_SECRET` 與 `CORS_ALLOWED_ORIGINS`。

### 4. 安裝 `systemd` 服務與 Nginx 站台

```bash
sudo cp /opt/ordering-system/deploy/ubuntu/ordering-backend.service /etc/systemd/system/
sudo systemctl daemon-reload
sudo systemctl enable ordering-backend

sudo cp /opt/ordering-system/deploy/ubuntu/nginx-ordering.conf /etc/nginx/sites-available/ordering-system
sudo ln -sf /etc/nginx/sites-available/ordering-system /etc/nginx/sites-enabled/ordering-system
sudo rm -f /etc/nginx/sites-enabled/default
```

### 5. 執行首次建置與啟動

```bash
chmod +x /opt/ordering-system/deploy/ubuntu/deploy.sh
/opt/ordering-system/deploy/ubuntu/deploy.sh
```

## 日後一鍵更新

只要在 Ubuntu 執行：

```bash
/opt/ordering-system/deploy/ubuntu/deploy.sh
```

## 常用維運指令

- 查看後端即時日誌：`sudo journalctl -u ordering-backend -f`
- 查看後端狀態：`sudo systemctl status ordering-backend`
- 查看 Nginx 錯誤日誌：`sudo tail -f /var/log/nginx/error.log`
