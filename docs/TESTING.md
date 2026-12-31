# Testing report

Tested on 23 and 24 December 2026, Windows 11, Java 25, PostgreSQL 17, FFmpeg 9.1, Microsoft Edge. The admin panel, permissions and guest accounts were added and tested on 30 December 2026. Docker was tried on 31 December 2026 on Ubuntu (virtual machine).

## Automated tests
`cd backend`, then `.\mvnw test`: **75 tests, 0 failures**.

| Class | Tests | Covers |
|---|---|---|
| `ApiTests` | 4 | Register, login, ownership, edit, delete, views, API description |
| `SecurityTests` | 8 | Picture code, login lock, rate limits, cross-origin, paths, watched time |
| `UploadTests` | 7 | Single and chunked upload, invalid files, size limits, categories, shorts |
| `StreamTests` | 5 | Range requests, signed links |
| `AccountTests` | 6 | Channel name, photo, email, password, paused history, account deletion |
| `CommunityTests` | 6 | Comments and replies, emoji and stickers, private videos, reports and admin, playlists, own thumbnail |
| `PasswordResetTests` | 3 | Emailed code, 5 wrong tries, expiry, old sign-ins ended |
| `MailerTests` | 2 | Sending through a stand-in mail server |
| `LibraryTests` | 6 | Likes, watch later, history, subscriptions, trending order, channel analytics, feedback, watch positions |
| `AssistantTests` | 2 | Built-in answers in English and Roman Urdu, refused requests |
| `AssistantServiceTests` | 3 | What is sent to Claude, guests kept off it, refusals and errors (stand-in server, no real calls) |
| `ProcessingTests` | 3 | HLS renditions, failure and retry |
| `ThumbnailTests` | 2 | Thumbnail and duration |
| `DatabaseTests` | 2 | Constraints |
| `AdminPanelTests` | 8 | Admin-only pages, blocking and deleting users, activity log, tickets, announcements, assistant settings, closed registration, every role switch enforced, admin powers for one account, guest accounts, what the server tells the website each person may do |
| `AdminOwnerTests`, `SiteContentTests` | see files | The owner account from `.env`, editable website texts |
| `VideoPlatformApplicationTests` | 1 | Application class |

Browser checks were run with Playwright scripts driving Edge. Those scripts are not part of the
repository.

## Required test cases
| Test case | Result | How it was checked |
|---|---|---|
| Upload valid MP4 | Pass | Browser upload by drag and drop; processing reached Ready |
| Upload invalid file | Pass | `415` with a clear message, see below |
| Upload large file | Pass | 600 MB in 10 MB chunks; backend memory 307 MB before, 321 MB at most |
| Play uploaded video | Pass | Playback started with 2 of 4 segments downloaded |
| Seek video | Pass | Seek bar jumps to the chosen second |
| Pause and resume | Pass | Button, Space and K keys |
| Change quality | Pass | Switched to 360p and 720p; picture height followed |
| Slow network | Pass | 1.2 Mbit/s and 150 ms delay: started after 6.8 s, stayed at 360p, no error |
| Lost connection | Pass | 30 s offline during playback: it stopped at 18 s, then continued by itself |
| Restart containers | Pass | Ubuntu with Docker Compose: `docker compose down`, then `docker compose up -d`; all four services came back healthy (backend in 22 s) and the website worked as before. The database and the videos are on the volumes `pgdata` and `media`, which `down` keeps |
| Concurrent viewers | Pass | Two separate browser sessions played the same video at the same time |
| Delete video | Pass | `204`, then `404`; files removed |
| Processing failure | Pass | A broken 600 MB file was marked Failed with a message; owner can retry |

## Categories and shorts
| Check | Result |
|---|---|
| A video of 59 s is a short; 60 s, or an unknown length, is not | Pass |
| Category chips filter shorts and videos, on Home and in search | Pass |
| Category chosen on upload and changed in My Videos | Pass |
| Phone: the chips scroll sideways and the page does not | Pass |

## Home page and library
| Check | Result |
|---|---|
| Banner, chips, Recommended, Trending (most viewed first) and Shorts on Home | Pass |
| Banner slides, See All pages, sidebar links, collapsing the sidebar, search | Pass |
| Like, Watch later and Subscribe stay after a reload; a guest is sent to login | Pass |
| History, Liked Videos, Watch Later and Subscriptions list the videos; clear history | Pass |
| The bell shows new videos from subscribed channels | Pass |
| Feedback, Help, light and dark theme | Pass |
| Phone and tablet widths: no sideways page scroll, bottom bar, menu drawer | Pass |

## Settings
| Check | Result |
|---|---|
| Channel name, description and photo appear on the channel page and video cards | Pass |
| Email change and account deletion are refused with a wrong password | Pass |
| A password change keeps this device signed in and signs the other one out | Pass |
| Autoplay and normal speed apply in the player; paused history stays empty | Pass |
| Dark, light and same-as-device themes; guests see only browser settings | Pass |
| All settings tabs fit a phone screen | Pass |
| Deleting the account also removes its video and channel | Pass |

## Channel analytics
| Check | Result |
|---|---|
| Totals and the daily counts match the views and likes that were made | Pass |
| 7 and 30 days; top videos in the right order; a video not watched in those days is left out | Pass |
| Tooltips and dates of the 30 day graph stay on screen and do not overlap | Pass |
| A channel without views shows an empty graph | Pass |
| Hovering (or tapping) a bar shows its day and views; a table lists every day | Pass |
| Other accounts and guests do not see the panel; the API needs a login | Pass |
| Desktop, 360 px phone width and light theme | Pass |

![Analytics](screenshots/analytics.png)

## Shorts feed
Checked with touch on a 360 px phone screen and with mouse and keys on a desktop screen.

| Check | Result |
|---|---|
| Opening Shorts or a short card starts playing; only the video on screen plays | Pass |
| Swipe up, wheel, buttons and arrow keys move one video at a time | Pass |
| The list never ends and every short in it plays | Pass |
| Tap or K pauses; the sound button mutes | Pass |
| Like and subscribe work; views are counted; back from a channel returns to the short | Pass |

![Shorts](screenshots/shorts.png)

## AI assistant
Checked in the browser at desktop and 360 px phone widths, without an AI key.

| Check | Result |
|---|---|
| Opens from the corner button and the Help page; Escape and close button work | Pass |
| English and Roman Urdu questions are answered in the same language | Pass |
| The chat is kept after closing and can be cleared | Pass |
| A real answer from Claude | Not tested (no key) |

![Assistant](screenshots/assistant.png)

## Comments, playlists, reports, thumbnails, forgot password
Checked in the browser with demo accounts, desktop and 360 px phone widths.

| Check | Result |
|---|---|
| Comment, reply, delete; guests can read and are asked to log in to write | Pass |
| Create, rename and delete a playlist; add and remove videos; another account cannot open it | Pass |
| Report from the watch page and a short; admin keeps or deletes; users cannot open `/admin` | Pass |
| Comments, save and report beside a short on a 360 x 640 phone | Pass |
| Thumbnail while uploading and in Your Videos, and back to the picture from the video | Pass |
| Forgot password with the code from the backend log; wrong code refused; old sign-in ended | Pass |
| A real email through an SMTP account | Not tested (no account set up) |
| Emoji go where the cursor is; stickers are sent as comments and replies and stay after a reload | Pass |
| Emoji and stickers beside a short on a 360 px phone; Escape closes the panel first | Pass |

| ![Admin panel](screenshots/admin.png) | ![Save to playlist](screenshots/playlist.png) | ![Comments on a short](screenshots/comments-phone.png) |
|---|---|---|

## Autoplay next, continue watching, install
Checked in the browser with demo accounts.

| Check | Result |
|---|---|
| The next video is offered at the end, starts after the countdown; Cancel and the switch stop it | Pass |
| Play all follows the playlist in order and stops after the last video | Pass |
| A video goes on where it was left after a pause, a reload or leaving the page; also for a guest | Pass |
| Start over goes to the beginning; a finished video starts at the beginning | Pass |
| The manifest loads and the browser finds the site installable | Pass |
| Without a connection the offline page shows | Pass |
| Installing on a real Android phone or iPhone | Not tested |

## API responses

### Range requests (`GET /api/videos/{id}/stream`, 17,946,316 byte video)
```
Range: bytes=0-1048575  -> 206  Content-Range: bytes 0-1048575/17946316  Content-Length: 1048576  Accept-Ranges: bytes
HEAD, no Range          -> 200  Content-Length: 17946316
Range: bytes=17946326-  -> 416  Content-Range: bytes */17946316
```

### Invalid files (`POST /api/videos/upload`)
```
notes.txt         -> 415  Only video files are allowed
renamed-text.mp4  -> 415  The file is not a valid video
```

### Processing failure
```
processing: FAILED | streaming: UNAVAILABLE | message: The file could not be read as a video
DELETE -> 204 | GET afterwards -> 404
```

### Health and cross-origin
```
GET /actuator/health            -> {"status":"UP", ...}
Origin: https://other.example   -> no Access-Control-Allow-Origin header
```

### Two viewers
Both sessions loaded `360p/segment_000.ts` first and then moved up to `720p/segment_001.ts`
onwards, which shows the player adapting to the connection.

## Log excerpt
```
INFO UploadService          : Video 254 uploaded by user 219
WARN VideoProcessingService : Video 254 is not playable: exit 1: [...] moov atom not found
```

## Screenshots and recording
[Demo recording](demo.webm): register, upload, processing, playback, quality change, search, My Videos.
It shows the earlier design, from before categories, Shorts and the MiniTube look.

| | |
|---|---|
| ![Register](screenshots/register.png) | ![Login](screenshots/login.png) |
| ![Home](screenshots/home-dark.png) | ![Light theme](screenshots/home-light.png) |
| ![Upload](screenshots/upload.png) | ![My Videos](screenshots/my-videos.png) |
| ![Watch](screenshots/watch.png) | ![Quality menu](screenshots/watch-quality-menu.png) |
| ![Search](screenshots/search.png) | ![Channel](screenshots/channel.png) |
| ![Shorts](screenshots/shorts.png) | ![A short](screenshots/watch-short.png) |
| ![Subscriptions](screenshots/subscriptions.png) | ![Settings](screenshots/settings.png) |
| ![Phone home](screenshots/phone-home.png) | ![Phone watch](screenshots/phone-watch.png) |

## Not tested
- Docker Compose and Nginx (not built yet).
- A real phone, Safari and Firefox. Phone layout was checked in Edge with a phone-sized screen.
