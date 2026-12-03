<div align="center">

  <br/>

  <img src="docs/assets/logo.png" alt="Qwen Code for Android Logo" width="96" height="96" style="border-radius: 22px; margin-bottom: 12px;" />

  <h1 align="center">Qwen Code for Android</h1>

  <p><font color="#7d8590">Standalone <b>Qwen Code (<code>QwenLM/qwen-code v0.29.2</code>)</b> autonomous coding agent IDE &amp; native <b>ARM64 Android</b> APK — created and engineered by <a href="https://github.com/Yhoanes"><b>Yhoanes</b></a> (zero PRoot, zero Electron, zero cloud relay, zero Gradle).</font></p>

  <p>
    <code>v0.29.2-r2</code> &nbsp;&bull;&nbsp;
    <code>Android 9.0+ (API 28+)</code> &nbsp;&bull;&nbsp;
    <code>Direct Kernel execve() ARM64</code> &nbsp;&bull;&nbsp;
    <code>Android Keystore AES-256-GCM</code> &nbsp;&bull;&nbsp;
    <code>Native Rust Zstd Bootstrap (~2s)</code> &nbsp;&bull;&nbsp;
    <code>Arabic (ar) + Full RTL</code> &nbsp;&bull;&nbsp;
    <code>Live GitHub ARM64 Plugin Marketplace</code> &nbsp;&bull;&nbsp;
    <code>ADB Bridge / Shizuku + Live OTA</code>
  </p>

  <!-- arm64-suite-badges -->
  <p align="center">
    <a href="https://yhoanes.github.io/qwen-android/"><img src="https://img.shields.io/badge/Website-yhoanes.github.io-5e9eff?style=flat-square&amp;labelColor=0d1117" alt="Official Website" /></a>
    <a href="https://github.com/Yhoanes/qwen-android/releases/latest"><img src="https://img.shields.io/github/v/release/Yhoanes/qwen-android?label=APK%20Release&amp;color=34d399&amp;labelColor=0d1117&amp;style=flat-square" alt="Latest APK Release" /></a>
    <a href="https://discord.gg/BuMGkGCtBv"><img src="https://img.shields.io/badge/Discord-ARM64%20%26%20AI%20Lab-5865F2?style=flat-square&amp;logo=discord&amp;logoColor=white&amp;labelColor=0d1117" alt="Discord Community" /></a>
    <a href="https://yhoanes.github.io/#support"><img src="https://img.shields.io/badge/Sponsor-USDT%20%C2%B7%20Binance-4c8dff?style=flat-square&amp;logo=tether&amp;logoColor=white&amp;labelColor=0d1117" alt="Sponsor Project" /></a>
  </p>

  <br/>

  <img src="docs/assets/hero_workspace.jpg" alt="Qwen Code for Android — Native Desktop-Parity Coding Workspace on Android" width="100%" />

</div>

<br/>

---

## Architectural Overview

**Qwen Code for Android (`v0.29.2-r2`)** brings Alibaba / QwenLM's official open-source **Qwen Code (`qwen serve` + React Web Shell + ACP/MCP/Skills/Subagents/PTY engine)** directly to Android phones and tablets as a self-contained `93 MB` native ARM64 APK (`com.qw.ide`).

Instead of slow `proot-distro` containers, emulated Linux VMs, or remote SSH relays, **Qwen Code for Android** executes directly on mobile ARM64 silicon via Linux kernel `execve()`: combining a zero-dependency **Native Rust + Zstandard JNI bootstrap engine (`libqw_bootstrap.so`)**, an isolated `Node.js v24 LTS` + `glibc 2.44` ARM64 runtime (`PT_INTERP` + `$ORIGIN` RPATH + `@lydell/node-pty` + `sharp` + `ripgrep` + persistent V8 `NODE_COMPILE_CACHE`), hardware-backed **Android Keystore AES-256-GCM** secret sealing, and a complete **10-byte prefix-parity Android Bionic Linux userspace** (`/data/user/0/com.qw.ide/files/usr`) powered by **`qw-box` / `agy-box`**.

> [!IMPORTANT]
> **10-Byte Native Prefix Parity (`com.qw.ide` == `com.termux`):** By engineering an exact 10-byte Android package identifier (`com.qw.ide` for release, `com.qw.dev` for side-by-side dev builds), the embedded Bionic userspace preserves binary path-length parity with standard Bionic packages — enabling native execution of `bash`, `git`, `ripgrep`, `clang`, `rust`, `python`, `nodejs`, `ffmpeg`, `ghidra`, and `openjdk-21` at physical UFS storage speeds with **zero `PRoot` syscall translation overhead**.

```mermaid
flowchart LR
    UI["Android WebView<br/>Official Qwen Code Web Shell (React)"]
    HOST["Java Host (com.qw.ide)<br/>Keystore Vault + SAF + OAuth + OTA"]
    RUST["Rust JNI Engine (libqw_bootstrap.so)<br/>mmap ZIP_STORED + Zstd + ELF Fixup"]
    CORE["Native ARM64 Engine (127.0.0.1:45217)<br/>Node v24 LTS + glibc 2.44 + qwen serve"]
    USR["Bionic Linux Userspace (usr/)<br/>qw-box, pkg, bash, rg, git, rish"]
    MCP["Live GitHub ARM64 Marketplace<br/>Craft Anything, Video, Device Hub, ADB, GitHub"]

    RUST -->|"~2s Cold Extract"| CORE
    RUST -->|"31-Byte Prefix Rewrite"| USR
    UI <-->|"Per-Boot Bearer Auth + SSE/HTTP"| CORE
    UI <-->|"256-Bit Token @JavascriptInterface"| HOST
    HOST -->|"Keystore QWEN_CREDENTIAL_SECRET"| CORE
    CORE -->|"Direct Kernel execve() + node-pty"| USR
    CORE <-->|"stdio / HTTP MCP + ~/.qwen/skills"| MCP
    HOST -->|"Live catalog.json Sync + SHA-256 + Hot Reload"| MCP
```

---

## Core Engineering Pillars

| Subsystem | Technical Implementation |
| :--- | :--- |
| **Desktop-Identical Qwen Code Experience** | Runs the authentic `QwenLM/qwen-code` `v0.29.2` daemon (`qwen serve --require-auth`) and built-in React Web Shell locally on `127.0.0.1:45217` — complete with multi-workspace sessions, **full Arabic (`العربية [ar]`) + RTL/BiDi UI & writing support**, `Classifier Approval` & interactive tool prompts, subagents, skills, slash commands, diff viewer, voice dictation (`getUserMedia`), Qwen OAuth, and custom OpenAI/Gemini/Anthropic-compatible API providers. |
| **Native Rust + Zstandard Bootstrap (`libqw_bootstrap.so`)** | Memory-maps (`mmap` + `MADV_SEQUENTIAL`) `ZIP_STORED` `.tar.zst` archives directly from the APK, verifies SHA-256 in memory, streams Zstandard decompression (`qwen-core.tar.zst` in ~1.3s + `bootstrap.tar.zst` in ~0.5s), and performs in-place 31-byte ELF, symlink, and shebang prefix fixups (`< 1 ms` `VERSION_CODE`-guarded fast-path on daily launches). |
| **Capability-Hardened Security &amp; Keystore Vault** | Seals a persistent 256-bit master secret in hardware **Android Keystore (`AES-256-GCM`)** passed strictly in memory (`QWEN_CREDENTIAL_SECRET`), binds a randomized WebView interface gated by a per-session 256-bit constant-time `bridgeAuthToken` scrubbed from `window`, enforces canonical Zip-Slip/symlink guards, and uses `0%` idle CPU `inotify` (`FileObserver`) IPC queues. |
| **Native UI Integrations (Zero Floating Overlays)** | All Android features live natively inside Qwen Code's own UI via `patches/qwen-android-parity.patch` and `window.__QW_ANDROID_PLATFORM__`: **Pure Black Mode (OLED)** synced with Android system bars &amp; adaptive icons, **Storage Access Framework (SAF)** folder picker for `/storage/emulated/0/...`, **In-App GitHub Releases OTA Updater**, and **Chrome Custom Tabs OAuth** (`qwencode://oauth-success`). |
| **Live GitHub-Synced ARM64 Plugin Marketplace** | Native **`Android ARM64`** tab inside Qwen Code's Plugin Manager syncs live from [`Yhoanes/antigravity-android-plugins/main/catalog.json`](https://github.com/Yhoanes/antigravity-android-plugins) with SHA-256 verification, runs `install-plugin.sh`, syncs `SKILL.md`/`rules/*.md` into `~/.qwen/{skills,rules}`, wires `mcpServers` into `~/.qwen/settings.json` + `~/.agents/mcp.json`, and hot-reloads via `POST /workspace/mcp/reload` (`202 Accepted`) with zero restart. |
| **Native Bionic `qw-box` Userspace &amp; Bridges** | Multicall pure-Bionic ARM64 Rust toolkit (`pkg`, `qw-daemon`, `qw-fix-paths`, `qw-notify`), `rg`, `bash`, `git`, `curl`, `libagy-go-dns.so` + `libtermux-exec.so` preload shims, complete `runtime/bin` bridges across all Bionic executables and coreutils symlinks, and auto-configured `rish` (ADB Bridge / Shizuku). |

---

## Visual Walkthrough

### 1. Live Autonomous ARM64 MCP Execution &amp; Interactive Approvals
Run native compiled Rust MCP servers directly on-device inside Qwen Code with interactive `Classifier Approval` prompts (`Reject` / `Yes, allow once`), live throughput &amp; prompt-cache telemetry (`132+ tok/s`), and real-time binary &amp; firmware inspection via **Craft Anything + Ghidra**:

<p align="center">
  <img src="docs/assets/mcp_live_approval.jpg" alt="Qwen Code for Android — Live Craft Anything MCP Tool Approval Prompt" width="48%" />
  &nbsp;
  <img src="docs/assets/mcp_craft_anything_result.jpg" alt="Qwen Code for Android — Verified Craft Anything &amp; Ghidra On-Device Analysis Output" width="48%" />
</p>

---

### 2. Native Plugin Manager (`Android ARM64` Live GitHub Sync)
Browse, search, refresh, install, toggle, and remove **Native Android ARM64 MCP Plugins** directly inside Qwen Code's **Plugin Manager &rarr; Android ARM64** tab — live-synced with [`Yhoanes/antigravity-android-plugins`](https://github.com/Yhoanes/antigravity-android-plugins) so new plugins appear immediately without rebuilding the APK:

<p align="center">
  <img src="docs/assets/plugins_android_arm64.jpg" alt="Qwen Code for Android — Native Android ARM64 Plugin Marketplace" width="100%" />
</p>

| Native ARM64 Plugin | Version | Capabilities on Android |
| :--- | :---: | :--- |
| **AGY Video Studio 3D (Rust)** | `v3.0.2` | 18 native Rust MCP tools + **Blender 5.0.0 Headless** (`Cycles` + `OpenImageDenoise`), `blender-3d-director` skill, 48 kHz Rust music/SFX DSP, `h264_mediacodec` 60 FPS GPU encode, CapCut &amp; Shizuku. |
| **PeakCut Pro: Live &amp; AI Clipper** | `v1.0.0` | 12 native Rust MCP tools for hot live-stream clipping (YouTube, Twitch &amp; Kick while live) &amp; `9:16` Shorts with `auto_face` speaker tracking, Split-Screen, karaoke captions &amp; offline `sherpa-onnx`. |
| **AGY Device Hub (Rescue Bridge)** | `v1.0.0` | 14 native Rust MCP tools + `agy-hub` CLI: portable diagnostic &amp; rescue hub for PCs (Windows PowerShell, macOS, Linux over LAN/Tailscale/USB Tethering), USB-C OTG Android devices, and USB-Serial UART consoles. |
| **Remotion Studio Android** | `v1.0.1` | 10 native Rust MCP tools + ported **Remotion `4.0.544`** engine (`musl` Rust compositor + Headless Chromium + `h264_mediacodec` GPU) to program and render 60 FPS React/TypeScript videos. |
| **Craft Anything + Ghidra** | `v0.5.0` | **335 native Rust MCP tools** (`<50 MB` RAM) for ELF/PE/Mach-O, APK/DEX, `.NET`/NativeAOT, WASM, CUDA/PTX, ESP32/UF2, Godot `.pck`, Unity IL2CPP &amp; GameCube/Wii `.dol` + on-demand ARM64 **Ghidra 12.1.4**. |
| **CLI-Anything Studio &amp; Hub** | `v1.0.0` | 10 native Rust MCP tools + `cli-hub v0.4.1` to browse/install **103+ agent-native CLIs** in `<3s`, run Capability Matrices, and scaffold/validate PEP 420 harnesses (`52/52` checks). |
| **ARTEX Security Suite (3 Plugins)** | `v1.0.0` | **`artex-audit`** (Dual-Graph SQLite WAL + `127.0.0.1:8787` console), **`artex-recon`** (JS bundle/SPA RBAC/Shadow API recon), and **`artex-defense`** (Sigma, Suricata, MITRE ATT&amp;CK v16 &amp; host triage). |
| **Game Studio 2D/3D** | `v2.0.0` | 16 native Rust MCP tools + ARM64 `GDExtension` (`C++`/`Rust`) compiler + 100% local offline signed `.apk` builder and 120–144 FPS Vulkan profiler for **Godot 4.7**. |
| **Unity Studio Android** | `v1.0.0` | 13 native Rust MCP tools + ported **Unity CLI `v1.0.0`** for Unity 6.3 LTS URP 2D/3D scaffolding, deterministic `.meta`/YAML auditing, `$0` GameCI builds, and live `rish` debugging. |
| **AGY ADB Bridge** | `v1.0.1` | Standalone native Rust wireless ADB 6-digit pairing (`127.0.0.1:5555` offline TCP mode — **no external Shizuku app required**), zero-polling mDNS discovery, and Shizuku fallback. |
| **GitHub MCP** | `v2.1.1` | 91 native ARM64 GitHub tools (repositories, PRs, code reviews, Issues, Actions CI/CD logs, security alerts) + native Bionic Git/GH OAuth bridge. |
| **Chrome DevTools MCP** | `v1.10.4` | Headless native ARM64 Chromium automation via Chrome DevTools Protocol (DOM snapshots, network inspection, screenshots, and Core Web Vitals auditing). |
| **AGY Office Studio (Rust ARM64)** | `v1.0.0` | 12 native Rust ARM64 Bionic MCP tools (zero Python, zero LibreOffice) to create, read, edit &amp; audit Word (`.docx`), Excel (`.xlsx` with live formulas), PowerPoint (`.pptx`), and native PDF 1.4 with APA 7 / IEEE / Vancouver / Corporate profiles. |
| **Android CLI &amp; Science Suite** | `v1.0+` | On-device APK/DEX inspection, `logcat`/`dumpsys` telemetry, plus structured scientific computing &amp; research skills. |

---

### 3. Full Desktop Settings, 1M-Context Model Configuration &amp; Custom Providers
Complete parity with Qwen Code's Workspace &amp; User settings architecture — **General** (UI language, Git/PR attribution, auto-updates, session recap), **Model** (`coder-model` 1,000,000-token context window, Fast Model, Vision Model, Advisor Call Limit, plus custom OpenAI/Gemini/Anthropic endpoints), **UI** (Pure Black OLED Mode), **Tools**, **Daemon**, **Connections**, and **Workspace directories**:

<p align="center">
  <img src="docs/assets/settings_general.jpg" alt="Qwen Code for Android — General Settings &amp; Workspace Configuration" width="48%" />
  &nbsp;
  <img src="docs/assets/settings_models.jpg" alt="Qwen Code for Android — Model Defaults, 1M Context Window &amp; Fast/Vision Models" width="48%" />
</p>

---

## System Requirements

| Component | Minimum | Recommended |
| :--- | :--- | :--- |
| **OS Version** | Android 9.0 Pie (`API 28`) | Android 12 – 16+ |
| **CPU Architecture** | `arm64-v8a` (`aarch64`) | Snapdragon 8 Gen 1+ / Tensor G2+ / Dimensity 9000+ |
| **Memory (RAM)** | `4 GB` | `8 GB – 16 GB` (especially when running Ghidra 12.1.4, Blender, or Chromium) |
| **Free Storage** | `900 MB` (`93 MB` APK + extracted runtime) | `4 GB+` (for `clang`, `rust`, `python`, `openjdk-21`, and Ghidra) |
| **Root Access** | **Not Required** | Optional **AGY ADB Bridge** plugin (or **Shizuku**) for `uid=2000(shell)` |

---

## Installation &amp; Building From Source

### Option A — Install Official Signed Release APK (OTA-Enabled)
1. Download `QwenCode-v0.29.2-r2.apk` from [**GitHub Releases**](https://github.com/Yhoanes/qwen-android/releases/latest).
2. Install on your Android phone or tablet (future releases update seamlessly in-place with signing-certificate SHA-256 verification without losing chats, credentials, or workspaces):
   ```bash
   # Via ADB from PC:
   adb install -r QwenCode-v0.29.2-r2.apk

   # Or on-device via AGY ADB Bridge / Shizuku:
   rish -c "pm install -r /sdcard/Download/QwenCode-v0.29.2-r2.apk"
   ```

### Option B — Gradle-Free Deterministic Build Pipeline
**Qwen Code for Android** compiles end-to-end **without Gradle or Android Studio** — on Windows (Git Bash), Linux (`aarch64`/`x86_64`), or **directly on-device on Android** using Android NDK `clang`, `rustc` (`aarch64-linux-android`), `zstd` / Python `3.14+`, `aapt`, `javac` (JDK 17+), `d8` (`r8.jar`), `zipalign`, and `apksigner`.

Place your production signing configuration at `../.qwen-keystore/keystore.env` (or set `QW_RELEASE_KEYSTORE_ENV=/path/to/keystore.env`):

```bash
git clone https://github.com/Yhoanes/qwen-android.git
cd qwen-android

# Release APK -> dist/QwenCode-v0.29.2-r2.apk (package: com.qw.ide, port: 45217, v1+v2+v3 RSA-4096 signed)
bash build.sh

# Side-by-Side Dev APK -> dist/QwenCode-Dev-v0.29.2-r2.apk (package: com.qw.dev, port: 45218)
bash build.sh --dev
```

---

## Frequently Asked Questions

**Does Qwen Code for Android require Root, Termux, or PRoot?**  
No. It runs **100% natively in Android userspace** inside its own standalone sandbox (`com.qw.ide`) with zero Termux dependency and zero `PRoot` overhead.

**Can I use my own API keys (Gemini, OpenAI, OpenRouter, Anthropic, local LLMs) as well as Qwen?**  
Yes. You can authenticate with **Qwen** or configure any custom provider directly from the model picker or **Settings &rarr; Model** (for example, Google AI Studio Gemini OpenAI-compatible endpoints, OpenRouter, or DeepSeek/Anthropic APIs).

**How do updates work?**  
Official releases published on [GitHub Releases](https://github.com/Yhoanes/qwen-android/releases) are signed with the dedicated Qwen Code Android production RSA-4096 certificate. The built-in OTA updater checks for updates, pins the signing certificate SHA-256 against the installed APK, and upgrades in-place via Shizuku/`rish` or Android's PackageInstaller without losing your chats, API keys, installed packages, or workspaces.

**How do newly published Android ARM64 plugins appear?**  
The **Android ARM64** tab inside Qwen Code's Plugin Manager syncs live with [`Yhoanes/antigravity-android-plugins/main/catalog.json`](https://github.com/Yhoanes/antigravity-android-plugins). Tapping **Refresh** immediately pulls new ARM64 plugins with verified SHA-256 archives and hot-reloads MCP servers without restarting the app.

---

## Repository Structure

```text
qwen-android/
├── app/src/main/           # Hardened Java Android Host (com.qw.ide), Keystore Vault, SAF, OAuth & OTA
├── build.sh                # Deterministic 12-phase Gradle-free APK build orchestrator
├── build/                  # Modular build phases (00-dev .. 09b-verify) & BuildConfig generator
├── config/                 # Centralized app identity (app.env), paths & tool declarations
├── core/                   # Zstd-compressed ARM64 Qwen Code core (qwen-core.tar.zst), certs, skills & shims
├── dist/                   # Output directory for aligned & v1/v2/v3-signed APKs (gitignored)
├── docs/                   # Architecture specification (ARCHITECTURE.md) & UI screenshots (docs/assets/)
├── env/                    # Bionic Linux bootstrap.tar.zst, Rust agy-box/qw-box source/binary & pkg
├── patches/                # Upstream Qwen Code Android parity patches (qwen-android-parity.patch)
├── tools/                  # Self-contained android.jar, r8.jar, and Rust JNI engine (tools/rust-bootstrap)
└── web/                    # Native platform bridge (__qw_android_boot.js) & offline ARM64 fallback catalog
```

---

## License, Copyright &amp; Attribution Terms

**Copyright &copy; 2026 [Yhoanes](https://github.com/Yhoanes)** — Created and engineered by **Yhoanes**. All rights reserved over the standalone Android host architecture, hardware Android Keystore vault integration, native Rust `libqw_bootstrap.so` Zstandard bootstrap engine, `qw-box` multicall runtime, capability-hardened WebView &amp; OAuth integration, live GitHub ARM64 Plugin Marketplace integration, build pipeline, documentation, visual assets, and compiled APK distributions.

Built upon upstream open-source **Qwen Code** ([`QwenLM/qwen-code`](https://github.com/QwenLM/qwen-code), Apache License 2.0). See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md), [`LICENSE`](LICENSE), and [`NOTICE`](NOTICE) for full technical architecture, licensing, and third-party attributions:

* **Mandatory Attribution (`BY`):** Any copy, fork, redistribution, modified version, derivative work, or binary/APK distribution **must** retain the [`LICENSE`](LICENSE) and [`NOTICE`](NOTICE) files intact, prominently credit **Yhoanes** as the original creator and author of **Qwen Code for Android**, and include a visible link to [https://github.com/Yhoanes/qwen-android](https://github.com/Yhoanes/qwen-android).
* **Strict Non-Commercial Use Only (`NC`):** Selling, monetizing, charging any fee/subscription/paywall, commercial hardware/software bundling, or commercial distribution of this software, modified versions, or its compiled APK binaries is **strictly prohibited** without prior written authorization from **Yhoanes**.

<div align="center">
  <p><font color="#7d8590">Copyright &copy; 2026 <a href="https://github.com/Yhoanes">Yhoanes</a> &nbsp;&bull;&nbsp; <a href="LICENSE">Non-Commercial &amp; Mandatory Attribution License (BY-NC)</a></font></p>
</div>
