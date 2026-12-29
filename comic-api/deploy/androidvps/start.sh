#!/usr/bin/env bash
# Menjalankan comic-api di Linux container Android (AndroidVPS / proot / chroot).
# Pemakaian:  bash start.sh
# Port default 4100; ubah lewat .env (PORT=...) atau  PORT=4200 bash start.sh
set -euo pipefail

cd "$(dirname "$0")"

export PATH="$HOME/.local/bin:$PATH"

NODE_VERSION="${NODE_VERSION:-22.12.0}"

if [ -f /etc/alpine-release ]; then
  # Rootfs Alpine (musl): tarball resmi nodejs.org tidak jalan, pakai paket apk.
  if ! command -v node >/dev/null 2>&1; then
    echo "Rootfs Alpine terdeteksi, memasang nodejs & npm via apk..."
    apk add --no-cache nodejs npm
  fi
elif ! command -v node >/dev/null 2>&1; then
  case "$(uname -m)" in
    aarch64|arm64) node_arch="arm64" ;;
    armv7l|armv8l) node_arch="armv7l" ;;
    x86_64|amd64)  node_arch="x64" ;;
    *) echo "Arsitektur tidak didukung: $(uname -m)" >&2; exit 1 ;;
  esac

  echo "Mengunduh Node.js v${NODE_VERSION} (${node_arch})..."
  tarball="node-v${NODE_VERSION}-linux-${node_arch}.tar.gz"
  tmp="/tmp/${tarball}"
  curl -fsSL "https://nodejs.org/dist/v${NODE_VERSION}/${tarball}" -o "$tmp"

  mkdir -p "$HOME/.local"
  rm -rf "$HOME/.local/node-v${NODE_VERSION}-linux-${node_arch}"
  tar -xzf "$tmp" -C "$HOME/.local"
  rm -f "$tmp"

  mkdir -p "$HOME/.local/bin"
  bindir="$HOME/.local/node-v${NODE_VERSION}-linux-${node_arch}/bin"
  ln -sf "$bindir/node" "$HOME/.local/bin/node"
  ln -sf "$bindir/npm"  "$HOME/.local/bin/npm"
  ln -sf "$bindir/npx"  "$HOME/.local/bin/npx"
  export PATH="$HOME/.local/bin:$PATH"

  # Supaya node/npm tetap ada di PATH pada sesi shell berikutnya.
  for rc in "$HOME/.bashrc" "$HOME/.profile"; do
    if [ -f "$rc" ] && ! grep -q 'HOME/.local/bin' "$rc"; then
      echo 'export PATH="$HOME/.local/bin:$PATH"' >> "$rc"
    fi
  done
fi

echo "Node $(node -v) / npm $(npm -v)"

if [ ! -d node_modules ]; then
  echo "Memasang dependency produksi (tanpa TypeScript/vitest)..."
  npm install --omit=dev --no-audit --no-fund
fi

if [ ! -f dist/server.js ]; then
  echo "dist/server.js tidak ditemukan. Pastikan folder dist ikut diekstrak." >&2
  exit 1
fi

port_display="${PORT:-}"
if [ -z "$port_display" ] && [ -f .env ]; then
  port_display="$(grep -E '^PORT=' .env | head -n1 | cut -d= -f2 | tr -d '[:space:]' || true)"
fi
port_display="${port_display:-4100}"
echo "Menjalankan comic-api di port ${port_display}..."
echo "Cek lokal:  curl http://127.0.0.1:${port_display}/health"
echo "Dari perangkat lain di tailnet:  http://<IP-Tailscale-HP-ini>:${port_display}"
exec npm start
