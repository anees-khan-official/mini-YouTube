#!/usr/bin/env bash
# Sends the build in ./release (app.jar and web/) to the server and switches to it.
# Used by the pipeline. Needs DEPLOY_HOST, DEPLOY_USER, SSH_KEY_FILE and KNOWN_HOSTS_FILE.
set -euo pipefail

: "${DEPLOY_HOST:?Set the repository variable DEPLOY_HOST}"
: "${DEPLOY_USER:?Set the repository variable DEPLOY_USER}"
: "${SSH_KEY_FILE:?}" "${KNOWN_HOSTS_FILE:?}"

# the server has to be the one in KNOWN_HOSTS_FILE, and there is nobody to type a password
options=(-i "$SSH_KEY_FILE" -o "UserKnownHostsFile=$KNOWN_HOSTS_FILE" -o StrictHostKeyChecking=yes -o BatchMode=yes)
server="$DEPLOY_USER@$DEPLOY_HOST"

ssh "${options[@]}" "$server" 'rm -rf /opt/minitube/incoming && mkdir /opt/minitube/incoming'
scp -q -r "${options[@]}" release/app.jar release/web "$server:/opt/minitube/incoming/"
ssh "${options[@]}" "$server" 'bash -s' < "$(dirname "$0")/activate.sh"
