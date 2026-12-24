#!/usr/bin/env bash
# Uses a freshly set-up site as a visitor would: pages, an account, an upload, processing and
# playback. For the throwaway test machine of the pipeline only: it creates an account and a video.
set -euo pipefail
[ "${REHEARSAL:-}" = yes ] || { echo "Only for the pipeline's test machine."; exit 1; }

base=http://127.0.0.1
field() { python3 -c "import json,sys; print(json.load(sys.stdin)['$1'])"; }
ok() { echo "ok: $1"; }
status() { curl -s -o /dev/null -w '%{http_code}' "$@"; }
trap 'echo "::error::Rehearsal failed at line $LINENO: $BASH_COMMAND"' ERR

page=$(curl -fsS "$base/")
[[ $page == *'<title>MiniTube</title>'* ]]; ok "home page"
page=$(curl -fsS "$base/watch/1")
[[ $page == *'id="root"'* ]]; ok "a link to a video opens the app"
headers=$(curl -fsSI "$base/sw.js")
grep -qi '^cache-control: no-cache' <<< "$headers"; ok "service worker is not cached"
curl -fsS "$base/api/videos" | field totalItems > /dev/null; ok "API through Nginx"

# Origin is what a browser sends; the site must accept its own
token=$(curl -fsS -H "Origin: $base" -H 'Content-Type: application/json' \
  -d '{"name":"Rehearsal","email":"rehearsal@example.invalid","password":"password123"}' \
  "$base/api/auth/register" | field token)
ok "registration"

clip=$(mktemp --suffix=.mp4)
ffmpeg -v error -y -f lavfi -i testsrc=size=640x360:rate=25 -f lavfi -i sine -t 4 \
  -c:v libx264 -pix_fmt yuv420p -c:a aac "$clip"
id=$(curl -fsS -H "Authorization: Bearer $token" -F title=Rehearsal -F "file=@$clip;type=video/mp4" \
  "$base/api/videos/upload" | field id)
ok "upload"

state=PENDING
for _ in $(seq 1 90); do
  video=$(curl -fsS -H "Authorization: Bearer $token" "$base/api/videos/$id")
  state=$(field processingStatus <<< "$video")
  [[ $state == READY || $state == FAILED ]] && break
  sleep 2
done
[ "$state" = READY ] || { echo "$video"; false; }
ok "FFmpeg processing"

[ "$(status -H 'Range: bytes=0-99' "$base$(field streamUrl <<< "$video")")" = 206 ]; ok "MP4 range request"
[ "$(status "$base$(field hlsUrl <<< "$video")")" = 200 ]; ok "HLS playlist"
[ "$(status "$base$(field thumbnailUrl <<< "$video")")" = 200 ]; ok "thumbnail"
