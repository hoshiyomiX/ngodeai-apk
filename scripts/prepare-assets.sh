#!/usr/bin/env bash
# =============================================================================
# prepare-assets.sh — unduh & siapkan runtime untuk app/src/main/assets/runtime
#   1. rootfs Ubuntu 24.04 arm64        (cdimage.ubuntu.com)
#   2. ngodeai-cli v0.6.0 linux_arm64   (github release)
#   3. proot static arm64               (proot-me release, fallback deb Termux)
# Dijalankan lokal sebelum build, dan otomatis di CI (build-apk.yml).
# =============================================================================
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEST="$REPO_ROOT/app/src/main/assets/runtime"
CACHE="${RUNTIME_CACHE:-$REPO_ROOT/runtime-cache}"
mkdir -p "$DEST" "$CACHE"

NGODEAI_VERSION="0.6.0"
NGODEAI_URL="https://github.com/fikriaf/ngodeai-cli/releases/download/v${NGODEAI_VERSION}/ngodeai_${NGODEAI_VERSION}_linux_arm64.tar.gz"
UBUNTU_URL="https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.5-base-arm64.tar.gz"
PROOT_RELEASE_URL="https://github.com/proot-me/proot/releases/download/v5.5.0/proot"
TERMUX_PROOT_URL="https://packages-cf.termux.dev/apt/termux-main/pool/main/p/proot/proot_5.1.107.104_aarch64.deb"

log() { printf '\n[prepare-assets] %s\n' "$*"; }

# ---------- 1. rootfs Ubuntu ----------
ROOTFS="$DEST/ubuntu-rootfs.tar.gz"
if [[ -s "$ROOTFS" ]]; then
  log "rootfs sudah ada, lewati"
else
  log "mengunduh rootfs Ubuntu 24.04 arm64…"
  curl -fSL --retry 3 -o "$CACHE/ubuntu-rootfs.tar.gz" "$UBUNTU_URL"
  cp "$CACHE/ubuntu-rootfs.tar.gz" "$ROOTFS"
fi
tar -tzf "$ROOTFS" >/dev/null             # sanity: uji arsip penuh (hindari SIGPIPE dari head)
log "rootfs OK: $(du -h "$ROOTFS" | cut -f1)"

# ---------- 2. ngodeai ----------
if [[ -x "$DEST/ngodeai" ]]; then
  log "ngodeai sudah ada, lewati"
else
  log "mengunduh ngodeai v${NGODEAI_VERSION} linux_arm64…"
  curl -fSL --retry 3 -o "$CACHE/ngodeai.tar.gz" "$NGODEAI_URL"
  tar -xzf "$CACHE/ngodeai.tar.gz" -C "$CACHE"
  BIN="$(find "$CACHE" -maxdepth 2 -type f -name "ngodeai*" | head -1)"
  [[ -n "$BIN" ]] || { echo "binary ngodeai tidak ditemukan di tarball" >&2; exit 1; }
  install -m 0755 "$BIN" "$DEST/ngodeai"
fi
log "ngodeai OK: $(du -h "$DEST/ngodeai" | cut -f1)"

# ---------- 3. proot ----------
# ELF aarch64: byte e_machine (offset 18, little-endian) = 0xB7 (183).
elf_machine() { od -An -tx1 -j18 -N2 "$1" | tr -d ' \n'; }

if [[ -x "$DEST/proot" ]]; then
  log "proot sudah ada, lewati"
else
  log "mengunduh proot (coba release proot-me)…"
  curl -fSL --retry 3 -o "$CACHE/proot-release" "$PROOT_RELEASE_URL" || true

  if [[ -s "$CACHE/proot-release" ]] && [[ "$(elf_machine "$CACHE/proot-release")" == "b700" ]]; then
    install -m 0755 "$CACHE/proot-release" "$DEST/proot"
    log "proot dari release proot-me OK"
  else
    log "release bukan arm64/gagal — fallback ke deb Termux aarch64"
    rm -f "$CACHE/proot-release"
    curl -fSL --retry 3 -o "$CACHE/proot-termux.deb" "$TERMUX_PROOT_URL"
    EXTRACT="$CACHE/proot-deb"
    rm -rf "$EXTRACT" && mkdir -p "$EXTRACT"
    dpkg-deb -x "$CACHE/proot-termux.deb" "$EXTRACT"
    install -m 0755 "$EXTRACT/data/data/com.termux/files/usr/bin/proot" "$DEST/proot"
    log "proot dari Termux OK"
  fi
fi
log "proot OK: $(du -h "$DEST/proot" | cut -f1)"

# ---------- ringkasan ----------
log "isi $DEST:"
ls -lh "$DEST"
log "selesai — aset runtime siap dibundel."
