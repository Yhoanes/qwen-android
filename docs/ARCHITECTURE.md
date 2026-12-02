# Qwen Code for Android (`com.qw.ide`) — Technical Architecture

## 1. Execution Model (Zero-PRoot Native ARM64)

`Qwen Code for Android` packages the complete **Qwen Code v0.29.1** runtime (`qwen serve` + built-in React Web Shell + ACP/MCP/Skills/Subagents/Pty engine) inside a single self-contained ARM64 APK (`minSdkVersion=28`, `targetSdkVersion=28` to permit native `execve()` from `filesDir` without Android 10+ W^X SELinux restrictions).

```
Android MainActivity (WebView + Safe Insets + SAF Picker + Chrome Custom Tabs)
        │
        ├── LocalAssetServer (intercepts loopback `/` HTML, injects frozen window.Android
        │                     + per-session 256-bit capability token + /__qw_android_boot.js)
        │
        ├── CoreServerService (Foreground Service + Partial WakeLock + Restart Policy)
        │       └── qwen-host -> ld-linux-aarch64.so.1 -> node.elf (Node v24 LTS + glibc 2.44)
        │               └── qwen-app/lib/cli-entry.js serve
        │                     --port 45217 --hostname 127.0.0.1
        │                     --require-auth --workspace <dir> --no-open --no-load-admission
        │
        └── NativeBootstrap (libqw_bootstrap.so + libzstd.so)
                ├── Phase 1 (blocking ~2s): mmap-streams assets/core-archive/qwen-core.tar.zst -> filesDir/runtime
                └── Phase 2 (background):   mmap-streams assets/env/bootstrap/bootstrap.tar.zst -> filesDir/usr
```

## 2. Prefix Parity & Binary Layout

- **Release package ID:** `com.qw.ide` (exact 10 ASCII bytes == `len("com.termux")`).
- **Dev package ID:** `com.qw.dev` (exact 10 ASCII bytes — side-by-side installable on port `45218`).
- Both glibc (`ld-linux-aarch64.so.1`, `node.elf`) and Termux Bionic binaries have their 31-byte prefix (`/data/data/com.qw.ide/files/usr`) rewritten in-place with zero PRoot overhead.

## 3. Native Android Parity Integrations

All parity features are built directly into Qwen Code's own Web Shell (`patches/qwen-android-parity.patch`) via the frozen `window.__QW_ANDROID_PLATFORM__` adapter:

- **Workspace Directory Picker (SAF):** `ACTION_OPEN_DOCUMENT_TREE` resolves shared storage volumes (`/storage/emulated/0/...`) directly into Qwen Code's workspace switcher.
- **Android ARM64 Plugin Marketplace:** Native `Android ARM64` tab inside Qwen Code's Plugin Manager syncs live from `Yhoanes/antigravity-android-plugins`, verifies SHA-256 checksums, extracts safely (Zip-Slip & symlink guarded), syncs `SKILL.md` / `rules/*.md` into `~/.qwen/{skills,rules}`, writes `mcpServers` into `~/.qwen/settings.json` + `~/.agents/mcp.json`, and hot-reloads MCP servers via `POST /workspace/mcp/reload`.
- **Pure Black OLED Mode:** Injects `#000000` surface tokens into Qwen Web Shell dark mode and updates native Android status/navigation bars.
- **OTA Self-Updater:** Checks `Yhoanes/qwen-android` GitHub Releases, verifies signing certificate SHA-256 against the installed APK, and installs via Shizuku (`rish`) or Android's PackageInstaller.
- **Chrome Custom Tabs OAuth & Deep-Link Trampoline:** Opens external auth URLs in Custom Tabs and returns cleanly via `qwencode://oauth-success`.
- **Android Keystore SecretStore:** AES-256-GCM hardware-backed keystore encryption for local secrets.
