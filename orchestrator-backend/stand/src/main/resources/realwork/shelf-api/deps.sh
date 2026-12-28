#!/bin/sh
set -eu
if [ "${ENV_REGISTRY_401:-0}" = 1 ]; then
  echo "package index: 401 Unauthorized, the login has expired"
  exit 1
fi
echo "package index: reached, nothing to install"
