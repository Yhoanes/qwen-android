#!/usr/bin/env bash
#
# build.sh - Qwen Code for Android (com.qw.ide) zero-Gradle build orchestrator.
#
#   core/qwen-core.tar.zst -> assets/core-archive/qwen-core.tar.zst
#   core/{tools,certs,seed,bundled-skills} -> assets/runtime/* + manifest.json
#   web/ -> assets/web/{__qw_android_boot.js,__qw_plugins_catalog.json,qwen-icon.png}
#   env/{pkg,overlay,bootstrap} -> assets/env/*
#   gen_android_config + aapt (R.java) -> javac -> d8 -> aapt -> zip (-0 archives)
#   -> zipalign -> apksigner -> dist/QwenCode-v0.29.2-r2.apk -> apksigner verify
#
# Flags:
#   --dev   build side-by-side dev edition (com.qw.dev, Qwen Code Dev, port 45218)
#
set -euo pipefail

export LANG=C.UTF-8
export LC_ALL=C.UTF-8

PROJECT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
if command -v cygpath >/dev/null 2>&1; then
    PROJECT="$(cygpath -m "$PROJECT")"
fi
export PROJECT

. "$PROJECT/build/lib/log.sh"
. "$PROJECT/build/lib/flags.sh"
parse_args "$@"

. "$PROJECT/build/lib/paths.sh"
setup_paths

. "$PROJECT/build/lib/prereqs.sh"
check_tools

clean_build

shopt -s nullglob
for p in "$BUILD_LIB_DIR"/../phases/*.sh; do
    . "$p"
done
shopt -u nullglob
