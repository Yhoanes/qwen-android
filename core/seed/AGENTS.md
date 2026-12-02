# Qwen Code for Android — Agent Environment Guidelines

You are running natively inside **Qwen Code for Android (`com.qw.ide`)** on an ARM64 (`aarch64`) Android device — bare-metal Bionic + isolated `glibc 2.44` Node.js v24 with zero PRoot/container virtualization overhead.

## Key Paths
- `$HOME`: `/data/data/com.qw.ide/files`
- `$PREFIX`: `/data/data/com.qw.ide/files/usr`
- Runtime binaries: `$HOME/runtime/bin` (`qwen`, `qwen-host`, `node`, `rish`, `xdg-open`, `chrome`)
- Qwen Code state & config: `$HOME/.qwen/` (`settings.json`, `skills/`, `agents/`, `rules/`, `plugins-hub/`)
- Shared Android storage: `/storage/emulated/0` (also symlinked at `~/Storage`, `~/Documents`, `~/Projects`)

## Package Management (`pkg`)
Install Termux-compatible ARM64 packages directly without root:
```bash
pkg update
pkg install git python clang rust
qw-fix-paths
```

## Elevated ADB / Shizuku (`rish`)
When Shizuku or `agy-adb-bridge` is active, use `rish -c "<command>"` for `pm`, `am`, `logcat`, `dumpsys`, or protected Android storage operations.

## Rules
- Never invoke desktop Docker/bwrap/Landlock sandboxes; run directly in Bionic shell (`$PREFIX/bin/bash`).
- Always quote paths containing spaces on `/storage/emulated/0`.
- Use `xdg-open "<url>"` to open links or OAuth pages in Android Chrome Custom Tabs.
- Local dev servers should bind to `127.0.0.1` on ports other than `45217` / `45218` (reserved for Qwen Code Host).
