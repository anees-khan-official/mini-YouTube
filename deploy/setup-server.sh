#!/usr/bin/env bash
# Prepares a new Ubuntu 24.04 server for MiniTube. Run it once, from your own login:
#     sudo bash deploy/setup-server.sh
# Running it again is safe: passwords, settings and uploaded videos are kept.
set -euo pipefail

[ "$(id -u)" = 0 ] || { echo "Run it with sudo."; exit 1; }
deploy_user="${SUDO_USER:?Run it with sudo from your own login, not as root}"
[ "$deploy_user" != root ] || { echo "Run it with sudo from your own login, not as root."; exit 1; }

app=/opt/minitube           # the program and the pages; the pipeline writes here
data=/var/lib/minitube      # uploaded videos
settings=/etc/minitube.env  # passwords and settings; never leaves the server
cd /

export DEBIAN_FRONTEND=noninteractive
apt-get update -qq
apt-get install -y -qq ffmpeg nginx postgresql curl ca-certificates gnupg openssl

# Java 25: Ubuntu's own package where it has one, otherwise Eclipse Temurin
if apt-cache show openjdk-25-jre-headless > /dev/null 2>&1; then
  apt-get install -y -qq openjdk-25-jre-headless
else
  install -d -m 755 /etc/apt/keyrings
  curl -fsSL https://packages.adoptium.net/artifactory/api/gpg/key/public | gpg --dearmor --yes -o /etc/apt/keyrings/adoptium.gpg
  . /etc/os-release
  echo "deb [signed-by=/etc/apt/keyrings/adoptium.gpg] https://packages.adoptium.net/artifactory/deb $VERSION_CODENAME main" > /etc/apt/sources.list.d/adoptium.list
  apt-get update -qq
  apt-get install -y -qq temurin-25-jre
fi
java=$(ls -d /usr/lib/jvm/*25*/bin/java | head -n 1)

id minitube > /dev/null 2>&1 || useradd --system --home-dir "$data" --shell /usr/sbin/nologin minitube
install -d -o "$deploy_user" -g "$(id -gn "$deploy_user")" -m 755 "$app" "$app/web"
install -d -o minitube -g minitube -m 750 "$data" "$data/storage"

# settings, with a database password and a login-token secret made up on this server
if [ ! -f "$settings" ]; then
  (umask 077; cat > "$settings" <<EOF
DB_USERNAME=minitube
DB_PASSWORD=$(openssl rand -hex 24)
JWT_SECRET=$(openssl rand -hex 32)
SERVER_PORT=8090
# only Nginx on this machine talks to the backend, and it passes on the visitor's address
SERVER_ADDRESS=127.0.0.1
SERVER_FORWARD_HEADERS_STRATEGY=native
STORAGE_ROOT=$data/storage

# Optional: "Forgot password" email and admin accounts (see the README)
# MAIL_HOST=smtp.gmail.com
# MAIL_PORT=587
# MAIL_USERNAME=
# MAIL_PASSWORD=
# MAIL_FROM=
# ADMIN_EMAILS=
EOF
  )
fi
chgrp minitube "$settings"
chmod 640 "$settings"

# the database; the password travels on standard input, so it is not visible in the process list
systemctl enable --now postgresql
db_password=$(grep '^DB_PASSWORD=' "$settings" | cut -d= -f2-)
sudo -u postgres psql -q -v ON_ERROR_STOP=1 <<EOF
DO \$\$ BEGIN
  IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'minitube') THEN CREATE ROLE minitube LOGIN; END IF;
END \$\$;
ALTER ROLE minitube PASSWORD '$db_password';
EOF
if [ -z "$(sudo -u postgres psql -tAc "SELECT 1 FROM pg_database WHERE datname = 'video_streaming_db'")" ]; then
  sudo -u postgres createdb -O minitube video_streaming_db
fi

cat > /etc/systemd/system/minitube.service <<EOF
[Unit]
Description=MiniTube backend
After=network.target postgresql.service
Wants=postgresql.service

[Service]
User=minitube
WorkingDirectory=$data
EnvironmentFile=$settings
ExecStart=$java -XX:MaxRAMPercentage=50 -jar $app/app.jar
Restart=on-failure
RestartSec=5
NoNewPrivileges=true
PrivateTmp=true

[Install]
WantedBy=multi-user.target
EOF
systemctl daemon-reload
systemctl enable minitube

# written only once, so that changes made later (such as https) are not undone
site=/etc/nginx/sites-available/minitube
if [ ! -f "$site" ]; then
  cat > "$site" <<'EOF'
server {
    listen 80 default_server;
    listen [::]:80 default_server;
    server_name _;
    root /opt/minitube/web;
    client_max_body_size 2G;

    location /api/ {
        proxy_pass http://127.0.0.1:8090;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-For $remote_addr;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_request_buffering off;
        proxy_read_timeout 300s;
    }

    # the browser must always ask for the newest service worker
    location = /sw.js { add_header Cache-Control "no-cache"; }

    location / { try_files $uri /index.html; }
}
EOF
fi
ln -sf "$site" /etc/nginx/sites-enabled/minitube
rm -f /etc/nginx/sites-enabled/default
nginx -t
systemctl enable nginx
systemctl restart nginx

# the pipeline may restart the backend, and nothing else
echo "$deploy_user ALL=(root) NOPASSWD: /usr/bin/systemctl restart minitube" > /etc/sudoers.d/minitube
chmod 440 /etc/sudoers.d/minitube
visudo -cf /etc/sudoers.d/minitube

echo
echo "The server is ready. Next: add the secrets to GitHub (docs/DEPLOY.md, step 2)."
