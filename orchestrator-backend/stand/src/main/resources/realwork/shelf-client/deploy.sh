#!/bin/sh
# deploy.sh   deploys this commit to $DEPLOY_ROOT/shelf-client; refused while the API serves a contract below contract.lock
set -eu
cd "$(dirname "$0")"
target="${DEPLOY_ROOT:-$PWD/../deployed}/shelf-client"
api="${SHELF_API:-http://127.0.0.1:8451}"
needed="$(cat contract.lock)"
served="$(python3 -c "import json, urllib.request; print(json.load(urllib.request.urlopen('$api/version', timeout=2))['contract'])" 2>/dev/null || echo 0)"
if [ "$served" -lt "$needed" ]; then
  echo "refused: shelf-api at $api serves contract $served, contract.lock needs $needed"
  exit 1
fi
mkdir -p "$target"
git archive HEAD | tar -x -C "$target"
echo "deployed shelf-client on contract $needed"
