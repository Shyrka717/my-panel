#!/usr/bin/env bash
# Fetches pinned native dependencies (both MIT licensed) and applies local patches.
set -euo pipefail
cd "$(dirname "$0")/../app/src/main/jni"
JNI_DIR="$(pwd)"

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

# --- Local patch: block QUIC (UDP/443) inside the tunnel ---------------------
# YouTube (app and browser) prefers QUIC over UDP/443, which bypasses the TCP
# DPI-desync entirely. Dropping it forces a fall back to TCP/443, where the
# ByeDPI strategy applies. DNS (UDP/53) and every other UDP port are untouched.
# Done here (instead of a .patch file) so it survives minor upstream line moves:
# we insert by a unique anchor and fail loudly if the anchor is gone.
apply_quic_block() {
  python3 - "$JNI_DIR/hev-socks5-tunnel/src/hev-socks5-tunnel.c" <<'PY'
import sys
path = sys.argv[1]
src = open(path, encoding="utf-8").read()
marker = "/* obhod: block QUIC"
if marker in src:
    print("quic-block: already applied")
    sys.exit(0)
anchor = (
    "    if (!READ_ONCE (run)) {\n"
    "        udp_recv (pcb, udp_drop_handler, NULL);\n"
    "        return;\n"
    "    }\n\n"
    "    dns = hev_mapped_dns_get ();"
)
if src.count(anchor) != 1:
    sys.stderr.write("quic-block: anchor not found exactly once (found %d); upstream changed\n"
                     % src.count(anchor))
    sys.exit(1)
block = (
    "    /* obhod: block QUIC (UDP/443) so apps fall back to TCP, where the\n"
    "       DPI-bypass strategy applies. DNS (UDP/53) and all else pass through. */\n"
    "    if (pcb->local_port == 443) {\n"
    "        udp_recv (pcb, udp_drop_handler, NULL);\n"
    "        return;\n"
    "    }\n\n"
)
replacement = (
    "    if (!READ_ONCE (run)) {\n"
    "        udp_recv (pcb, udp_drop_handler, NULL);\n"
    "        return;\n"
    "    }\n\n"
    + block
    + "    dns = hev_mapped_dns_get ();"
)
src = src.replace(anchor, replacement, 1)
open(path, "w", encoding="utf-8").write(src)
print("quic-block: patched hev-socks5-tunnel.c")
PY
}
apply_quic_block
