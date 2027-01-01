#!/usr/bin/env bash
# Runs ON THE SERVER (called over ssh by .github/workflows/deploy.yml, after "git pull"):
# builds the new images one after the other (a small server has little memory), starts them,
# and waits until the backend is healthy.
set -euo pipefail
cd "$(dirname "$0")/.."

# with a DOMAIN in .env the website runs behind Caddy (HTTPS)
if grep -q '^DOMAIN=.' .env; then
  export COMPOSE_FILE=docker-compose.yml:docker-compose.https.yml
fi

docker compose build backend
docker compose build frontend
docker compose up -d --remove-orphans
# nginx.conf is mounted as a single file: git replaces the file, and a running container would keep
# the old copy, so Nginx is started again (a second of waiting) to read the new one
docker compose up -d --force-recreate --no-deps nginx

echo "Waiting for the backend to be healthy ..."
for _ in $(seq 1 60); do
  state=$(docker inspect -f '{{.State.Health.Status}}' "$(docker compose ps -q backend)" 2>/dev/null || echo none)
  if [ "$state" = healthy ]; then
    echo "Backend is healthy."
    docker image prune -f >/dev/null
    docker compose ps
    exit 0
  fi
  sleep 5
done

echo "The backend did not become healthy in 5 minutes. Its last log lines:" >&2
docker compose logs --tail 50 backend >&2
exit 1
