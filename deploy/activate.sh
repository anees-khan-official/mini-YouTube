#!/usr/bin/env bash
# Runs on the server: switches to the build in /opt/minitube/incoming, and goes back to the one
# before it if the new one does not start.
set -euo pipefail
cd /opt/minitube

test -f incoming/app.jar
test -f incoming/web/index.html

rm -rf previous
mkdir previous
if [ -f app.jar ]; then
  cp app.jar previous/app.jar
  cp -r web previous/web
fi

cp incoming/app.jar app.jar
rm -rf web
mv incoming/web web

healthy() {
  for _ in $(seq 1 60); do
    curl -fsS -o /dev/null http://127.0.0.1:8090/actuator/health 2> /dev/null && return 0
    sleep 2
  done
  return 1
}

sudo -n /usr/bin/systemctl restart minitube
if healthy; then
  echo "The new version is running."
  exit 0
fi

echo "The new version did not start. See: sudo journalctl -u minitube -n 100"
if [ -f previous/app.jar ]; then
  cp previous/app.jar app.jar
  rm -rf web
  cp -r previous/web web
  sudo -n /usr/bin/systemctl restart minitube
  healthy && echo "Went back to the previous version."
fi
exit 1
