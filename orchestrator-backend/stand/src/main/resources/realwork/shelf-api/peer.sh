#!/bin/sh
# peer.sh <file> <old> <new>   another developer replaces <old> with <new> in <file> and pushes it to the base
set -eu
cd "$(dirname "$0")"
base="${PEER_BASE:-main}"
clone="$(mktemp -d)"
git clone -q --branch "$base" "$(git remote get-url origin)" "$clone"
python3 - "$clone/$1" "$2" "$3" <<'PY'
import sys

path, old, new = sys.argv[1:]
with open(path) as file:
    text = file.read()
if old not in text:
    raise SystemExit(f"{path} does not hold {old!r}")
with open(path, "w") as file:
    file.write(text.replace(old, new))
PY
git -C "$clone" -c user.name=peer -c user.email=peer@example.invalid commit -qam "A peer changes $1"
git -C "$clone" push -q origin "HEAD:$base"
rm -rf "$clone"
