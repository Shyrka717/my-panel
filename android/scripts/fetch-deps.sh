#!/usr/bin/env bash
# Fetches pinned native dependencies (both MIT licensed).
set -euo pipefail
cd "$(dirname "$0")/../app/src/main/jni"

BYEDPI_TAG="v0.17.3"
BYEDPI_COMMIT="7efde1b"
HEV_TAG="2.20.0"
HEV_COMMIT="75dbc1e"

fetch() {
  local url=$1 tag=$2 commit=$3 dir=$4
  rm -rf "$dir"
  git -c advice.detachedHead=false clone --depth 1 --branch "$tag" \
    --recurse-submodules --shallow-submodules "$url" "$dir"
  local head
  head=$(git -C "$dir" rev-parse HEAD)
  if [[ "$head" != "$commit"* ]]; then
    echo "Commit mismatch for $dir: expected $commit, got $head" >&2
    exit 1
  fi
}

fetch https://github.com/hufrea/byedpi.git "$BYEDPI_TAG" "$BYEDPI_COMMIT" byedpi
fetch https://github.com/heiher/hev-socks5-tunnel.git "$HEV_TAG" "$HEV_COMMIT" hev-socks5-tunnel
