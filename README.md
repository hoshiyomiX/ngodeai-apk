# NgodeAI APK

[![Build APK](https://github.com/hoshiyomiX/ngodeai-apk/actions/workflows/build-apk.yml/badge.svg)](https://github.com/hoshiyomiX/ngodeai-apk/actions/workflows/build-apk.yml)

Chat AI **berfokus untuk coding** di Android: [ngodeai-cli](https://github.com/fikriaf/ngodeai-cli)
dijalankan di dalam rootfs **Ubuntu 24.04 arm64** via **proot** (Tanpa root),
UI-nya WebView chat + editor ringan.

## Arsitektur

```
┌─────────────────────────────── APK ───────────────────────────────┐
│  WebView (assets/chat)  ⇄  ChatBridge (JavascriptInterface)       │
│                                    │                              │
│                            ProotSession                           │
│                                    │ exec                         │
│              proot -0 -r rootfs/…  ─ ngodeai -c <project> -p "…"   │
└───────────────────────────────────────────────────────────────────┘
```

- **WebView chat UI** — offline penuh, markdown + blok kode + tombol salin,
  pengaturan (provider, API key, model, folder proyek).
- **ChatBridge** — jembatan JS ⇄ Kotlin (prompt → CLI → balasan).
- **ProotBootstrap** — pasang runtime saat dijalankan pertama:
  rootfs Ubuntu, binary `ngodeai`, `proot` (diunduh CI, dibundel di assets).
- **ProotSession** — menyusun argumen proot (`-0 -r`, bind `/sdcard`,
  `/dev`, `/proc`, `/sys`, DNS), env `ANTHROPIC_API_KEY` dll, lalu
  `ngodeai -c <dir> -p <prompt>` (mode non-interaktif CLI).

## Kenapa targetSdk 28?

Sejak Android 10 (API 29), aplikasi **tidak boleh `exec()` file** yang
disimpan di folder datanya sendiri (W^X). Untuk menjalankan `proot` dan
`ngodeai` dari `files/` tanpa root, kita kunci `targetSdk 28`.

## Build

```bash
# siapkan runtime per-ABI ke runtime-assets/ (sekali, atau biarkan CI yang melakukannya)
bash scripts/prepare-assets.sh                  # default: arm64-v8a x86_64
ABIS=arm64-v8a bash scripts/prepare-assets.sh   # satu ABI saja

gradle assembleDebug                 # APK universal (semua ABI di assets/runtime/<abi>/)
gradle assembleDebug -Pabi=arm64-v8a # APK per-ABI (aset flat, hanya ABI tsb)
```

Aset runtime **tidak** dikomit — diunduh oleh `scripts/prepare-assets.sh`
(otomatis di CI). ABI didukung: `arm64-v8a` dan `x86_64` (ngodeai-cli
hanya menyediakan binary 64-bit).

## Struktur

```
app/src/main/
  assets/chat/        UI chat (html/css/js, offline)
  assets/runtime/     rootfs + binary (diunduh CI, di-gitignore)
  java/.../           MainActivity, ChatBridge, ProotBootstrap, ProotSession…
.github/workflows/    build-apk.yml (CI: universal + per-ABI -> pre-release rolling)
scripts/              prepare-assets.sh
```

## Unduh

Setiap push ke `main` memperbarui [pre-release `pre-release`](https://github.com/hoshiyomiX/ngodeai-apk/releases/tag/pre-release)
berisi: `NgodeAI-universal-*.apk`, `NgodeAI-arm64-v8a-*.apk`, `NgodeAI-x86_64-*.apk`
(debug & release-unsigned). Release `v*` resmi tetap dibuat saat tag.

## Rencana lanjut

- Streaming keluaran CLI (CLI saat ini balas sekali jadi dalam mode `-p`).
- Terminal interaktif (mode TUI Bubble Tea via pty) — opsional.
- Sign release + rilis GitHub saat tag `v*` (workflow sudah menyiapkan).

## Lisensi

MIT — lihat [LICENSE](LICENSE).
