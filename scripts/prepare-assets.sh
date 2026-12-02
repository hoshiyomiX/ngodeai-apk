#!/usr/bin/env bash
# =============================================================================
# prepare-assets.sh — unduh & staging runtime per-ABI ke runtime-assets/
#   Layout: runtime-assets/runtime/<abi>/{ubuntu-rootfs.tar.gz,ngodeai,proot}
#
# ABI yang didukung (dibatasi ketersediaan binary ngodeai-cli):
#   arm64-v8a : ubuntu arm64   + ngodeai linux_arm64 + proot aarch64
#   x86_64    : ubuntu amd64   + ngodeai linux_amd64 + proot x86_64
#   (armeabi-v7a / x86-32: ngodeai-cli tidak menyediakan binary 32-bit)
#
# Variabel:
#   ABIS          daftar ABI (default: "arm64-v8a x86_64")
#   STAGE         folder staging (default: <repo>/runtime-assets)
#   RUNTIME_CACHE cache unduhan (default: <repo>/runtime-cache)
# Dijalankan lokal sebelum build, dan otomatis di CI (build-apk.yml).
# =============================================================================
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
STAGE="${STAGE:-$REPO_ROOT/runtime-assets}"
CACHE="${RUNTIME_CACHE:-$REPO_ROOT/runtime-cache}"
ABIS="${ABIS:-arm64-v8a x86_64}"
mkdir -p "$STAGE" "$CACHE"

NGODEAI_VERSION="0.6.0"
UBUNTU_BASE="https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.5-base"
NGODEAI_REL="https://github.com/fikriaf/ngodeai-cli/releases/download/v${NGODEAI_VERSION}"
PROOT_RELEASE_URL="https://github.com/proot-me/proot/releases/download/v5.5.0/proot"
TERMUX_PROOT_BASE="https://packages-cf.termux.dev/apt/termux-main/pool/main/p/proot/proot_5.1.107.104"

log() { printf '\n[prepare-assets] %s\n' "$*"; }

# ELF e_machine (offset 18, little-endian): aarch64=b7 00, x86_64=3e 00
elf_machine() { od -An -tx1 -j18 -N2 "$1" | tr -d ' \n'; }

valid_targz() { tar -tzf "$1" >/dev/null 2>&1; } # penuh, tanpa pipe (SIGPIPE×pipefail)

for ABI in $ABIS; do
  case "$ABI" in
    arm64-v8a) UB=arm64;  NGARCH=linux_arm64; PRARCH=aarch64; PR_ELF=b700 ;;
    x86_64)    UB=amd64;  NGARCH=linux_amd64; PRARCH=x86_64; PR_ELF=3e00 ;;
    *) echo "ABI '$ABI' tidak didukung (ngodeai-cli tak punya binary 32-bit)" >&2; exit 1 ;;
  esac
  OUT="$STAGE/runtime/$ABI"
  mkdir -p "$OUT"
  log "=== ABI $ABI (ubuntu:$UB ngodeai:$NGARCH proot:$PRARCH) ==="

  # ---------- rootfs Ubuntu ----------
  ROOTFS="$OUT/ubuntu-rootfs.tar.gz"
  if [[ -s "$ROOTFS" ]] && valid_targz "$ROOTFS"; then
    log "rootfs sudah ada & valid, lewati"
  else
    log "mengunduh rootfs Ubuntu 24.04 $UB…"
    curl -fSL --retry 3 -o "$CACHE/ubuntu-$UB.tar.gz" "$UBUNTU_BASE-$UB.tar.gz"
    valid_targz "$CACHE/ubuntu-$UB.tar.gz"
    cp "$CACHE/ubuntu-$UB.tar.gz" "$ROOTFS"
  fi
  log "rootfs OK: $(du -h "$ROOTFS" | cut -f1)"

  # ---------- ngodeai ----------
  if [[ -s "$OUT/ngodeai" ]] && [[ "$(elf_machine "$OUT/ngodeai")" == "$PR_ELF" ]]; then
    log "ngodeai sudah ada & arsitekturnya cocok, lewati"
  else
    log "mengunduh ngodeai v${NGODEAI_VERSION} $NGARCH…"
    curl -fSL --retry 3 -o "$CACHE/ngodeai-$NGARCH.tar.gz" "$NGODEAI_REL/ngodeai_${NGODEAI_VERSION}_${NGARCH}.tar.gz"
    rm -rf "$CACHE/ngodeai-x" && mkdir -p "$CACHE/ngodeai-x"
    tar -xzf "$CACHE/ngodeai-$NGARCH.tar.gz" -C "$CACHE/ngodeai-x"
    # nama di dalam tarball: ngodeai_linux_arm64 / ngodeai_linux_amd64
    BIN="$(find "$CACHE/ngodeai-x" -maxdepth 2 -type f -name "ngodeai*" | head -1)"
    if [[ -z "$BIN" ]]; then echo "binary ngodeai tidak ditemukan di tarball" >&2; exit 1; fi
    install -m 0755 "$BIN" "$OUT/ngodeai"
  fi
  [[ "$(elf_machine "$OUT/ngodeai")" == "$PR_ELF" ]] || { echo "ngodeai salah arsitektur!" >&2; exit 1; }
  log "ngodeai OK: $(du -h "$OUT/ngodeai" | cut -f1)"

  # ---------- proot ----------
  if [[ -s "$OUT/proot" ]] && [[ "$(elf_machine "$OUT/proot")" == "$PR_ELF" ]]; then
    log "proot sudah ada & arsitekturnya cocok, lewati"
  else
    log "mengunduh proot (coba release proot-me)…"
    curl -fSL --retry 3 -o "$CACHE/proot-release" "$PROOT_RELEASE_URL" || true
    if [[ -s "$CACHE/proot-release" ]] && [[ "$(elf_machine "$CACHE/proot-release")" == "$PR_ELF" ]]; then
      install -m 0755 "$CACHE/proot-release" "$OUT/proot"
      log "proot dari release proot-me OK"
    else
      log "release tidak cocok/gagal — fallback deb Termux $PRARCH"
      rm -f "$CACHE/proot-release"
      curl -fSL --retry 3 -o "$CACHE/proot-$PRARCH.deb" "${TERMUX_PROOT_BASE}_${PRARCH}.deb"
      rm -rf "$CACHE/proot-deb" && mkdir -p "$CACHE/proot-deb"
      dpkg-deb -x "$CACHE/proot-$PRARCH.deb" "$CACHE/proot-deb"
      install -m 0755 "$CACHE/proot-deb/data/data/com.termux/files/usr/bin/proot" "$OUT/proot"
      log "proot dari Termux OK"
    fi
  fi
  [[ "$(elf_machine "$OUT/proot")" == "$PR_ELF" ]] || { echo "proot salah arsitektur!" >&2; exit 1; }
  log "proot OK: $(du -h "$OUT/proot" | cut -f1)"
done

log "staging selesai — $STAGE:"
find "$STAGE" -type f -exec ls -lh {} \;
