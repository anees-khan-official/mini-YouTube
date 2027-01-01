# MiniTube

[![CI/CD](https://github.com/anees-khan-official/mini-YouTube/actions/workflows/deploy.yml/badge.svg)](https://github.com/anees-khan-official/mini-YouTube/actions/workflows/deploy.yml)

Mini YouTube, shown in the app as **MiniTube**: a video uploading and streaming platform (student assignment): upload a video, FFmpeg converts it
in the background, and it plays with adaptive quality while it is still downloading.

**Stack:** React 19 (Vite, Tailwind CSS, hls.js), Java 25 / Spring Boot 4, PostgreSQL 17,
Flyway, FFmpeg.

**Status:** the website (frontend and backend) is complete, and it runs with Docker Compose
(frontend, backend, PostgreSQL and Nginx): see [Docker](#docker).

![Home page](docs/screenshots/home-dark.png)

## Folders
| Folder | Contents |
|---|---|
| `backend/` | Spring Boot REST API (controller, service, repository, entity, dto, security) |
| `frontend/` | React application |
| `nginx/` | Nginx reverse proxy config (`nginx.conf`) |
| `storage/` | Original videos, thumbnails, HLS output (not committed) |
| `docs/` | [Testing report](docs/TESTING.md), API description, screenshots, demo recording |
| `docker-compose.yml` | Starts the whole application: database, backend, frontend and Nginx |
| `deploy/` | Server setup and deployment scripts |
| `.github/workflows/` | CI/CD: tests on every push, deployment from `main` |

## CI/CD
GitHub Actions tests every push. A push to `main` also updates the live server, once one is set
up: [docs/DEPLOY.md](docs/DEPLOY.md).

## Setup
You need Java 25, Node.js, PostgreSQL 17 and FFmpeg (Windows: `winget install Gyan.FFmpeg`).

1. Create a PostgreSQL database named `video_streaming_db`.
2. Copy `.env.example` to `.env` and set `DB_PASSWORD` and `JWT_SECRET`. If `ffmpeg` is not on
   the `PATH`, set `FFMPEG_PATH` and `FFPROBE_PATH`.
3. Backend: `cd backend`, then `.\mvnw spring-boot:run` (port 8090).
4. Frontend: `cd frontend`, then `npm install` and `npm run dev`.
5. Open http://localhost:5190 and register.

Stop either one with `Ctrl+C`. The backend prints its log in the terminal.

## Environment variables
| Name | Default | Meaning |
|---|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME` | `localhost`, `5432`, `video_streaming_db`, `postgres` | Database |
| `DB_PASSWORD` | none, required | Database password |
| `JWT_SECRET` | none, required | Signs login tokens and media links; 32+ random characters |
| `SERVER_PORT` | `8090` | Backend port |
| `STORAGE_ROOT` | `../storage` | Folder for videos |
| `MAX_UPLOAD_SIZE` | `2GB` | Largest video |
| `MIN_FREE_SPACE` | `500MB` | Disk space always kept free |
| `FFMPEG_PATH`, `FFPROBE_PATH` | `ffmpeg`, `ffprobe` | FFmpeg programs |
| `PROCESSING_TIMEOUT` | `2h` | Time limit per rendition |
| `JWT_EXPIRY` | `12h` | How long a login lasts |
| `CAPTCHA_ENABLED` | `true` | Picture code on register and login |
| `RATE_LIMIT_ENABLED` | `true` | Request limits |
| `UPLOADS_PER_HOUR` | `30` | New uploads per account per hour |
| `ANTHROPIC_API_KEY` | none | Turns on AI answers in the assistant |
| `ASSISTANT_USE_SIGN_IN` | `false` | Turns on AI answers with an `ant auth login` sign-in instead of a key |
| `MAIL_HOST`, `MAIL_PORT` | none, `587` | SMTP server for "Forgot password" emails |
| `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` | none | SMTP sign-in and sender address |
| `ADMIN_EMAILS` | none | Accounts that become admins at startup (comma separated) |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `ADMIN_NAME` | none, none, `Admin` | The owner account, created at startup when missing, and an admin |
| `HTTP_PORT` | `80` | Docker only: the port the website listens on |
| `JAVA_OPTS` | `-XX:MaxRAMPercentage=50` | Docker only: Java memory of the backend container |

## Database
Flyway creates and updates the tables when the backend starts; the scripts are in
`backend/src/main/resources/db/migration`. Tables: `users`, `videos`, `video_streams`,
`video_views`, `upload_sessions`, `video_likes`, `watch_later`, `subscriptions`, `feedback`,
`comments`, `reports`, `playlists`, `playlist_videos`, `password_resets`, `watch_positions`,
`site_settings` (the editable website texts and the permissions table), `announcements`,
`activity_logs`.

Changes from the assignment's baseline schema:
- Timestamps use `TIMESTAMPTZ` so times are unambiguous across time zones.
- Email uniqueness ignores upper/lower case.
- `streaming_status` values are `UNAVAILABLE` and `AVAILABLE`.
- `videos.processing_error` keeps the reason a conversion failed.
- `video_streams` allows one row per video and resolution.
- `upload_sessions` tracks chunked uploads.
- `videos.category` groups videos.
- `video_likes`, `watch_later`, `subscriptions` and `feedback` hold what accounts keep and send.
- `users` also has `about`, `avatar_path`, `save_history` and `token_version` (for Settings), and
  `blocked` and `guest` (a temporary account for a visitor).
- `comments`, `reports`, `playlists` and `password_resets` hold what their names say.
- `videos.custom_thumbnail_path` is a picture chosen by the owner.
- `watch_positions` is where each account stopped in a video.
- The `pg_trgm` extension indexes title search.

New accounts get the `USER` role. See [Admins](#admins) to make one an admin.

### Backup and restore
Back up the database and the video folder separately.

```
pg_dump -h localhost -U postgres -Fc video_streaming_db -f video_db.backup
pg_restore -h localhost -U postgres -d video_streaming_db --clean video_db.backup
robocopy storage D:\backup\storage /E
```

## API
Swagger UI: http://localhost:8090/swagger-ui.html (live: https://vistora-anees.koreacentral.cloudapp.azure.com/swagger-ui.html).
The same description is saved in
[docs/api/openapi.json](docs/api/openapi.json); Postman can import that file as a collection.

To call protected endpoints from Swagger:
1. Run `GET /api/auth/captcha`. It shows a picture; copy the `x-captcha-id` response header.
2. Run `POST /api/auth/register` or `/api/auth/login` with that `captchaId` and the digits as
   `captchaAnswer`, and copy the `token`.
3. Click **Authorize** and paste the token.

Errors use the problem-detail format: `{"status": 404, "detail": "..."}`.

## Features
| Path | Page |
|---|---|
| `/` | Banner, category chips, Recommended, Trending, Shorts; search (`?q=`) for titles and accounts |
| `/recommended`, `/trending` | Full lists, newest first or most viewed first |
| `/shorts`, `/shorts/:id` | Full-screen feed of videos under one minute, one swipe per video |
| `/login`, `/register` | Accounts, with a picture code |
| `/upload` | Drag and drop, chunked upload with progress, cancel and retry |
| `/watch/:id` | Player, views, like, watch later, playlist, report, comments, related videos |
| `/channel/:id` | An account's public videos, subscribe; analytics on your own channel |
| `/my-videos` | Your videos: processing status, edit, thumbnail, delete, process again |
| `/playlists`, `/playlists/:id` | Your playlists (login needed) |
| `/forgot-password` | A 6 digit code by email, then a new password |
| `/admin/:section` | The admin panel: 23 pages for admins only (see [Admins](#admins)) |
| `/subscriptions`, `/history`, `/liked`, `/watch-later` | What the account keeps (login needed) |
| `/settings` | Channel, account, playback, privacy and appearance |
| `/install` | How to put MiniTube on a phone or computer |
| `/help`, `/feedback`, `/you` | Questions, feedback, the phone menu |

- **Categories:** chosen when uploading (or later in Your Videos) and filtered with the chips under
  the banner; less common ones are under **More**. `GET /api/videos?category=TECH`.
- **Shorts:** videos under one minute are listed separately (`?length=SHORT` or `LONG`), so
  Recommended and Trending show videos of a minute or more.
- **Shorts feed:** the video on screen plays; swipe up, scroll or press the arrow keys for the next
  one (Space or K pauses, M mutes). Like, comment, save, share, report and subscribe beside it. At the end of the
  list it starts again from the newest, which brings in videos uploaded in the meantime.
- **Autoplay next:** when a video ends, the next one starts after 5 seconds; **Cancel** stops it. It is
  the next video of the open playlist (**Play all**), otherwise a related video that has not played
  yet. Turn it off above the related videos or in Settings.
- **Continue watching:** a video starts where it was left, with **Start over** beside it. Signed in,
  the place is kept with the account (`GET`/`PUT /api/me/positions/{videoId}`) unless watch history
  is paused, and clearing the history forgets it; guests keep it in the browser. The first 5 seconds
  and the very end are not kept.
- **Comments:** on the watch page and on Shorts, with replies (one level). The author, the
  video's owner and admins can delete a comment; its replies go with it.
- **Emoji and stickers:** the smiley in the comment box adds emoji where the cursor is, or sends one
  of MiniTube's own stickers (`frontend/public/stickers`). A sticker is stored as a comment holding
  its code, such as `[sticker:wah]`.
- **Playlists:** private to the account. Add from the watch page, a short, or a card menu on
  phones (`/api/me/playlists`).
- **Own thumbnail:** while uploading or in Your Videos; JPEG or PNG up to 2 MB, saved as a new
  JPEG. It can be removed again (`PUT`/`DELETE /api/videos/{id}/thumbnail`).
- **Report:** any signed-in viewer can report a video once; admins delete it or keep it.
- **Trending** is ordered by view count (`?sort=TRENDING`).
- **Likes, Watch later, History, Subscriptions:** `PUT`/`DELETE /api/videos/{id}/like` and
  `/watch-later`, `PUT`/`DELETE /api/users/{id}/subscription`, `GET /api/me/...`. Clearing history
  keeps the view counts.
- **Notifications:** the bell lists new videos from subscribed channels. Which ones were seen is
  remembered in the browser.
- **Channel analytics:** on your own channel, total views, likes, subscribers, videos, a graph of
  the views and likes in the last 7 or 30 days, and the 5 videos watched most in those days
  (`GET /api/me/analytics?zone=Asia/Karachi&days=30`; days follow your time zone). Other visitors
  do not see it.
- **Verified tick:** shown for `ADMIN` accounts.
- **Phones:** Trending first, full-width cards with a menu (watch later, share, go to channel), and
  every category in one scrolling row.
- **Install app:** see [Install on a phone](#install-on-a-phone).
- **Settings:** channel name, description and photo; email and password (both ask for the current
  password); sign out other devices; delete the account with its videos; autoplay, normal speed
  and data saver; save or clear watch history; dark, light or the device's theme.
- A profile photo is cut to a square in the browser and saved by the server as a new 256 px JPEG,
  so camera details such as location are not kept.
- A password change, "sign out other devices" and account deletion end the old login tokens at once.
- Dark (default) and light theme; a collapsible sidebar, and bottom navigation on phones.
- **AI Assistant:** the round button in the corner (also on the Help page) answers questions
  about using the site; see [AI assistant](#ai-assistant).
- **Back** button on every page except Home.
- **Refresh:** at the top of a page, pull down (touch) or keep scrolling up (mouse wheel). Only
  the data is fetched again, so sign-in and a running upload are not lost.
- **Volume:** a slider in the player (on phones the speaker button opens it); the level is
  remembered for the next video.
- **Player keys:** Space/K play, arrows seek and volume, F full screen, M mute.
- A message appears when the connection is lost, and the page reloads its data when it returns.

## Install on a phone
MiniTube can be added to the home screen, where it opens without the browser around it. Choose
**Install app** in the menu for the steps.

- On the computer that runs it (http://localhost:5190), Chrome and Edge offer the installation.
- On a phone, start the frontend with `npm run dev -- --host` and open `http://<computer's IP>:5190`
  on the same Wi-Fi. Over plain http an iPhone can add it to the Home Screen; Android makes only a
  shortcut.
- A real installation on Android needs the site on an **https** address.

Videos are not stored on the device; without a connection the app shows "You are offline".

## Forgot password
The Login page has **Forgot password?**: the account gets a 6 digit code by email, which works for
15 minutes and 5 tries. Setting the new password signs out every other device.

To send real emails, set the `MAIL_*` variables in `.env` and restart the backend. With Gmail, turn
on 2-step verification, create an "app password" and use that as `MAIL_PASSWORD`
(`MAIL_HOST=smtp.gmail.com`, `MAIL_PORT=587`). Without `MAIL_HOST` no email is sent: the code is
written to the backend log, which is only meant for running on your own computer.

## Admins
Register the account first, then add its email to `.env` and restart the backend:

```
ADMIN_EMAILS=someone@example.com
```

An admin has the **admin panel** only: signing in as an admin opens `/admin`, a dashboard with its
own menu (the normal website is not shown to admins). It has 23 pages: Dashboard; Video, Category,
Comments and Playlist management; Reported content; All, Active and Blocked users; Analytics, Video
views, Trending and Reports; Support tickets, FAQ and AI assistant management, Contact messages;
Notifications, Announcements, Website settings, Roles & permissions, Activity logs, Admin profile.
Admins also get the verified tick. Removing the email from the list does not take the role away;
for that, run `UPDATE users SET role = 'USER' WHERE email = '...';`

**The owner account:** set `ADMIN_EMAIL`, `ADMIN_PASSWORD` and `ADMIN_NAME` in `.env`. The account
is created at startup when it is missing, and is an admin. It signs in with the normal login form.
Use a long password of your own and change it before the website goes online.

**Roles & permissions:** a table of 10 permissions (watch, like and subscribe, comment, playlists,
upload, report, edit any content, users, website texts, dashboard) for Guest, User and Admin. Each
cell is a switch an admin can turn on or off, and the server enforces it at once for everybody
(`GET /api/admin/permissions`, `PUT /api/admin/permissions/{key}`). The website asks the server
what the person in front of it may do (`GET /api/permissions`) and only hides what would be
refused. When guests are allowed more than watching, a visitor gets a temporary guest account on
its own (deleted after 30 days without use).

## AI assistant
`POST /api/assistant` needs no AI. It answers, in this order: (1) the questions and answers the admin
writes under **Admin > AI Assistant** (up to 200; different wording, Roman Urdu and small spelling
mistakes are understood, see `AnswerMatcher`), (2) the built-in help texts (English and Roman Urdu).
Nothing leaves the server. It can optionally use Claude (`claude-opus-5-6`) for questions that are in
neither list:

```
ant auth login    # then set ASSISTANT_USE_SIGN_IN=true in .env
                  # or set ANTHROPIC_API_KEY in .env
                  # ant CLI: https://platform.claude.com/docs/en/cli-sdks-libraries/cli/quickstart
```

- Every AI answer is billed to that account, so set a spending limit in the Claude Console.
- Only signed-in users get AI answers; guests always get the built-in texts.
- Only the typed chat messages are sent, not the account's name or email. The AI has no access to
  the database or files.
- If Claude declines, the service retries on another Claude model (`fallbacks`); if it cannot be
  reached, the built-in text answers.
- This model needs 30-day data retention on the Claude account.
- The facts it answers from are in `service/HelpTexts.java`; update them when features change.

## Uploading
MP4, MOV, WebM, MKV, AVI, WMV, FLV, MPEG, TS, 3GP and OGV. The server checks the file header,
not just the name. MP4 and WebM are public as soon as they are uploaded; other formats become
public once converted.

- **One request:** `POST /api/videos/upload` (form fields `file`, `title`, `description`).
- **Chunked / resumable:** `POST /api/videos/upload/sessions`, then `PUT .../sessions/{id}?offset=N`
  with up to 10MB of raw bytes each time, then `POST .../sessions/{id}/complete`. After an
  interruption, `GET .../sessions/{id}` returns `receivedBytes`, the next offset. Unfinished
  uploads are removed after 24 hours; an account can have 5 open at once.

## Streaming
**Original file:** `GET /api/videos/{id}/stream` supports HTTP Range requests: `206` for a byte
range, `200` for the whole file, `416` for a range that cannot be served. Several ranges in one
request are ignored. The file is copied in 1MB blocks, never loaded into memory.

**HLS:** after an upload a background job converts one video at a time:
`PENDING` -> `PROCESSING` -> `READY` or `FAILED`.

- Renditions 360p, 480p and 720p (the shorter side), never larger than the source. A video
  smaller than 360p gets one rendition, which is not adaptive.
- H.264/AAC, 6 second segments, key frames aligned across renditions.
- A failed conversion is tried twice, then recorded; the owner can use **Process again**.
  Videos interrupted by a restart are processed again on startup.
- `GET /api/videos/{id}/playlist.m3u8`, with renditions at `/api/videos/{id}/360p/...`.
- A thumbnail and the duration are read from every video.

Videos that are not public yet can be played by the owner or an admin, through links signed for
that one video and valid for 6 hours.

## Views
Each play-through counts as one view, for guests too. Pausing does not add views; reloading or
replaying after the end does. The one exception is the account that uploaded the video: its first
play is counted and its replays are not (this is recognised while the account's watch history is
on). The player reports how many seconds were really played
(`video_views.watched_duration`); skipped parts are not counted.

## Security
- Passwords are hashed with BCrypt; the API uses signed JWT tokens, no cookies.
- Picture code on register and login. It stops simple scripts, not a determined attacker; the
  limits below are the main protection.
- Limits per minute or hour: login 10/min, register 20/hour, picture code 30/min, new uploads
  30/hour per account, views 60/min, assistant 30/hour, comments 15/min, reports 20/hour, new
  thumbnails 30/hour, password codes 5/hour per address and per email. Over the limit the answer is `429` with `Retry-After`.
- 5 wrong passwords lock that email for that address for 15 minutes.
- A password code is stored only as a keyed hash, and asking for one gives the same answer whether
  or not the address has an account.
- JSON requests over 64KB are refused.
- No cross-origin (CORS) permission is given to other websites.
- Stored file names are generated, and file access cannot leave the storage folder.
- FFmpeg gets its arguments as a list, never through a shell.

The limits and codes are kept in memory, which suits one backend instance.

## Monitoring
`GET /actuator/health` reports `DOWN` when the database is unreachable or the video disk has less
than `MIN_FREE_SPACE`. Requests slower than one second, failed logins and failed conversions are
written to the log.

## Tests
`cd backend`, then `.\mvnw test`. The tests use the configured database and roll back their
changes. Results and browser tests are in [docs/TESTING.md](docs/TESTING.md).

## Troubleshooting
| Problem | What to check |
|---|---|
| Backend does not start: password authentication failed | `DB_PASSWORD` in `.env` |
| `JWT_SECRET must be at least 32 characters` | Make the secret longer |
| Port already in use | Change `SERVER_PORT`; change the proxy in `frontend/vite.config.js` too |
| Videos stay "Processing failed" | Is FFmpeg installed? Set `FFMPEG_PATH` and `FFPROBE_PATH`, then **Process again** |
| "Too many requests" while testing | Wait, or set `RATE_LIMIT_ENABLED=false` |
| "Not enough disk space" | Free space, or lower `MIN_FREE_SPACE` |

## Docker
One command starts everything: Nginx (port 80), the React files, the Spring Boot backend with
FFmpeg inside, and PostgreSQL. Only Nginx is open to the outside.

| Service | Image | Job |
|---|---|---|
| `nginx` | `nginx:1.27-alpine` | Reverse proxy: `/api/` to the backend, everything else to the frontend; `client_max_body_size 2g`, video bytes not buffered |
| `frontend` | `frontend/Dockerfile` | Builds the React app and serves the files |
| `backend` | `backend/Dockerfile` | Spring Boot API, upload coordination, FFmpeg processing |
| `db` | `postgres:17` | The database, on the volume `pgdata` |

Videos, thumbnails and HLS output live on the volume `media` (`/app/storage` in the backend), so
recreating a container deletes nothing.

**On a new Ubuntu server**
```
# 1. Docker (once)
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER        # then log out and in again

# 2. The project
git clone https://github.com/anees-khan-official/mini-YouTube.git
cd mini-YouTube

# 3. Settings: copy the example and set DB_PASSWORD and JWT_SECRET (openssl rand -hex 32)
cp .env.example .env
nano .env

# 4. Build and start
docker compose up -d --build
```
Open `http://<server address>/`. The first build takes a few minutes.

**A small server (1 GB of memory):** it works, but only with a swap file, and the images must be built
one after the other:
```
sudo fallocate -l 4G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
docker compose build backend && docker compose build frontend && docker compose up -d
```
With 4 GB of memory none of this is needed.

**HTTPS (a real website with a name)**: Caddy gets and renews a certificate by itself. You need a
name that points at the server: a domain, or on Azure the free DNS name of the public IP address
(Public IP, Configuration, DNS name label). Ports 80 and 443 must be open.
```
echo "DOMAIN=myname.koreacentral.cloudapp.azure.com" >> .env
docker compose -f docker-compose.yml -f docker-compose.https.yml up -d
```
Then open `https://myname.koreacentral.cloudapp.azure.com/`. Use the same two `-f` files for every
later `docker compose` command (or `export COMPOSE_FILE=docker-compose.yml:docker-compose.https.yml`).

**Everyday commands**
```
docker compose ps                    # state and health of the four services
docker compose logs -f backend       # the backend log (use db, nginx, frontend for the others)
docker compose restart backend       # restart one service
docker compose stop                  # stop, keep everything
docker compose up -d                 # start again
docker compose up -d --build         # after pulling new code
docker compose down                  # remove the containers; the volumes (data, videos) stay
```
Never use `docker compose down -v` unless you want to delete the database and all videos.

**Migrations:** Flyway runs by itself when the backend starts (`docker compose logs backend`).

**Backup and restore** (database and videos separately)
```
docker compose exec -T db pg_dump -U postgres -Fc video_streaming_db > video_db.backup
docker compose exec -T db pg_restore -U postgres -d video_streaming_db --clean < video_db.backup

docker run --rm -v mini-youtube_media:/data -v "$PWD":/backup alpine tar czf /backup/media.tar.gz -C /data .
docker run --rm -v mini-youtube_media:/data -v "$PWD":/backup alpine tar xzf /backup/media.tar.gz -C /data
```
The volume is named after the folder: `docker volume ls` shows its exact name.

**Restart test** (the assignment's last step): upload a video, run `docker compose down`, then
`docker compose up -d`. The video and its database record are still there.

**Notes**
- Health checks: backend `/actuator/health` (also at `http://<server>/actuator/health`), database
  `pg_isready`, Nginx and frontend by request. Every service restarts itself (`unless-stopped`).
- For https and **Install app**, put a certificate in front (for example Caddy or certbot); `sw.js`
  is already sent with `Cache-Control: no-cache`.
- The older way (`deploy/` scripts, no Docker) and this one are two ways to run the same site:
  use one of them on a server, not both, as both want port 80.
