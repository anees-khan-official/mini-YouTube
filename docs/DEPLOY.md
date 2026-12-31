# Docker server (Azure): automatic update on every push to `main`

If the website runs with Docker Compose (see the Docker section of the README), a push to `main`
updates it as follows: the tests run, and when they pass, GitHub connects to the server with ssh,
runs `git pull` and [deploy/docker-update.sh](../deploy/docker-update.sh) (builds the images one
after the other, starts them, waits until the backend is healthy). The older steps below, with
their own scripts and no Docker, are the other way to run the site; use one of the two.

Set once in GitHub (Settings, Secrets and variables, Actions):

| Where | Name | Value |
|---|---|---|
| Secret | `SSH_PRIVATE_KEY` | a **separate** key made only for this (never your own key) |
| Secret | `SSH_KNOWN_HOSTS` | the output of `ssh-keyscan -t ed25519 <server name>` |
| Variable | `DEPLOY_HOST` | the server's name or address |
| Variable | `DEPLOY_USER` | `azureuser` |
| Variable | `DEPLOY_ENABLED` | `true` (until then the last step is skipped) |

Port 22 must stay open to the internet in the server's firewall, as GitHub's addresses change.
There is no automatic rollback: if the new version does not become healthy the step fails and its
log lines show why.

# Putting MiniTube online (CI/CD)

## What happens on a push

| Where you push | What GitHub Actions does |
|---|---|
| Another branch, or a pull request | Backend tests, frontend lint and build, deployment rehearsal |
| `main` | The same, and if all of it passes, sends the new version to the live server |

If a test fails, nothing is sent: the live site stays as it was. If the new version does not
start on the server, the previous one is put back.

The workflows are in [.github/workflows](../.github/workflows), the server scripts in
[deploy](../deploy). The live step is skipped until you finish the steps below.

## What you need

- A server with **Ubuntu 24.04** that you can reach with SSH (any provider), with a public IP
  address. Take at least 2 GB of memory, and enough disk for the videos.
- Port 22 (SSH) and port 80 (the site) open in the provider's firewall; 443 too for https.

GitHub Pages cannot run this application: it needs Java, PostgreSQL, FFmpeg and disk space.

## 1. Prepare the server (once)

Log in to the server with SSH, then:

```bash
git clone https://github.com/anees-khan-official/mini-YouTube.git
cd mini-YouTube
sudo bash deploy/setup-server.sh
```

It installs Java, PostgreSQL, FFmpeg and Nginx, creates the database with a random password and
sets up the backend as a service. Running it again keeps your data and settings.

## 2. Let GitHub reach the server (once)

On your own computer, **in your home folder, not inside the project** (a private key must never
be committed). Press Enter when asked for a passphrase.

```powershell
cd ~
ssh-keygen -t ed25519 -f minitube_deploy
type minitube_deploy.pub | ssh USER@SERVER_IP "cat >> ~/.ssh/authorized_keys"
ssh-keyscan -t ed25519 SERVER_IP
```

In the repository on GitHub open **Settings → Secrets and variables → Actions**.

Under **Secrets**, add:

| Name | Value |
|---|---|
| `SSH_PRIVATE_KEY` | The whole content of the file `minitube_deploy` |
| `SSH_KNOWN_HOSTS` | The line printed by `ssh-keyscan` |

Under **Variables**, add:

| Name | Value |
|---|---|
| `DEPLOY_HOST` | The server's IP address or domain (the same as given to `ssh-keyscan`) |
| `DEPLOY_USER` | The user you ran the setup with |
| `DEPLOY_ENABLED` | `true` |

## 3. First deployment

On GitHub open **Actions → CI/CD → Run workflow**. When it is green, open `http://SERVER_IP`.
From then on, every push to `main` updates the site after a few minutes.

## Before you share the address

- **Use https.** Without it, passwords travel unprotected. With a domain pointing at the server:
  ```bash
  sudo apt install certbot python3-certbot-nginx
  sudo certbot --nginx -d your-domain.example
  ```
  "Install app" also needs https.
- **Anyone can register and upload.** Make yourself an admin (below) to handle reported videos.
- The server starts empty: accounts and videos from your computer are not copied.

## On the server

| Task | Command or file |
|---|---|
| Settings (email, admins) | `sudo nano /etc/minitube.env`, then `sudo systemctl restart minitube` |
| Log | `sudo journalctl -u minitube -f` |
| Database backup | `sudo -u postgres pg_dump -Fc video_streaming_db > video_db.backup` |
| Videos | `/var/lib/minitube/storage` (back it up separately) |

To become an admin, register on the site, set `ADMIN_EMAILS=your@address` in the settings file
and restart. Without the `MAIL_` settings, "Forgot password" codes only appear in the log.
