# Third-party components

This app bundles, at build time, the following components. Their sources are
fetched (pinned by tag and commit) by `scripts/fetch-deps.sh` and are **not**
checked into this repository.

## ByeDPI (ciadpi)
- Source: https://github.com/hufrea/byedpi — pinned tag `v0.17.3`
- License: MIT
- Role: local SOCKS5 DPI-bypass proxy, listening only on 127.0.0.1.

## hev-socks5-tunnel
- Source: https://github.com/heiher/hev-socks5-tunnel — pinned tag `2.20.0`
- License: MIT
- Includes submodules by the same author: hev-task-system, yaml, lwip,
  hev-socks5-core (see that repo's licenses).
- Role: in-process tun2socks forwarding the VpnService tun device to the
  local proxy.

No traffic is routed to any server operated by this project; the "VPN"
interface is used only as the OS-sanctioned, root-free way to intercept
packets locally.
