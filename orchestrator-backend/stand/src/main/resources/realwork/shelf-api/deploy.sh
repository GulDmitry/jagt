#!/bin/sh
# deploy.sh        deploys this commit to $DEPLOY_ROOT/shelf-api and restarts the server on $SHELF_PORT
# deploy.sh stop   stops the deployed server
set -eu
cd "$(dirname "$0")"
target="${DEPLOY_ROOT:-$PWD/../deployed}/shelf-api"
port="${SHELF_PORT:-8451}"

if [ -f "$target/server.pid" ]; then
  kill "$(cat "$target/server.pid")" 2>/dev/null || true
  rm -f "$target/server.pid"
fi
if [ "${1:-deploy}" = stop ]; then
  exit 0
fi

mkdir -p "$target"
git archive HEAD | tar -x -C "$target"
if [ "${ENV_DOWN:-0}" = 1 ]; then
  echo "deployed shelf-api, the server stays down"
  exit 0
fi

cd "$target"
SHELF_PORT="$port" SHELF_TOKEN="${SHELF_TOKEN:-shelf-local}" SHELF_DB="$target/data/shelf.db" \
  nohup python3 -m shelf.server >server.log 2>&1 &
echo $! >server.pid

tries=0
until python3 -c "import urllib.request; urllib.request.urlopen('http://127.0.0.1:$port/health', timeout=1)" 2>/dev/null; do
  tries=$((tries + 1))
  if [ "$tries" -ge 50 ]; then
    echo "shelf-api did not answer /health on port $port"
    exit 1
  fi
  sleep 0.2
done
echo "deployed shelf-api on port $port"
