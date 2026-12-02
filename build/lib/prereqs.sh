#!/usr/bin/env bash
#
# prereqs.sh - host tool + input existence checks and build scratch cleanup.
#

need() { command -v "$1" >/dev/null 2>&1 || die "missing host tool: $1"; }

check_tools() {
    for t in aapt javac java zipalign rustc mktemp; do
        need "$t"
    done
    command -v "$PYTHON_BIN" >/dev/null 2>&1 || die "missing Python 3 interpreter: $PYTHON_BIN"
    if [ -z "${APKSIGNER_JAR:-}" ] && ! command -v apksigner >/dev/null 2>&1 && ! command -v apksigner.bat >/dev/null 2>&1; then
        die "missing host tool: apksigner"
    fi
    # Verify either zstd CLI or Python 3.14 built-in compression.zstd is available
    if ! command -v zstd >/dev/null 2>&1; then
        "$PYTHON_BIN" -c "from compression import zstd" >/dev/null 2>&1 \
            || die "missing zstd CLI and Python compression.zstd module"
    fi

    [ -f "$CORE_SRC" ]                      || die "Qwen Code core archive not found: $CORE_SRC"
    [ -f "$CERTS_DIR/ca-certificates.crt" ] || die "CA bundle not found: $CERTS_DIR/ca-certificates.crt"
    [ -f "$SEED_DIR/AGENTS.md" ]            || die "Seed AGENTS.md not found: $SEED_DIR/AGENTS.md"
    [ -f "$TOOLS_SRC_DIR/qwen-host" ]       || die "qwen-host launcher not found: $TOOLS_SRC_DIR/qwen-host"
    [ -f "$TOOLS_SRC_DIR/qwen" ]            || die "qwen launcher not found: $TOOLS_SRC_DIR/qwen"
    [ -f "$TOOLS_SRC_DIR/rish" ]            || die "Shizuku rish script not found: $TOOLS_SRC_DIR/rish"
    [ -f "$ANDROID_JAR" ]                   || die "android.jar not found: $ANDROID_JAR"
    [ -f "$R8_JAR" ]                        || die "r8.jar not found: $R8_JAR"
    [ -f "$MANIFEST_XML" ]                  || die "AndroidManifest.xml not found: $MANIFEST_XML"
    [ -d "$WEB_DIR" ]                       || die "web/ directory not found: $WEB_DIR"
    [ -f "$GEN_ANDROID_CONFIG" ]            || die "gen_android_config.py not found: $GEN_ANDROID_CONFIG"
}

clean_build() {
    log "clean build scratch directories"
    rm -rf "$BUILD_DIR/staging" "$BUILD_DIR/gen" "$BUILD_DIR/obj" "$BUILD_DIR/dex" \
           "$BUILD_DIR/apk" "$BUILD_DIR/res" "$BUILD_DIR/AndroidManifest.xml" \
           "$BUILD_DIR/unaligned.apk" "$BUILD_DIR/unaligned.apk.tmp" \
           "$BUILD_DIR/aligned.apk" "$BUILD_DIR/bootstrap.tar.zst.hold" \
           "$BUILD_DIR/qwen-core.tar.zst.hold" "$BUILD_DIR/rust-obj"
    mkdir -p "$BUILD_DIR/staging" "$BUILD_DIR/gen" "$BUILD_DIR/obj" "$BUILD_DIR/dex" \
             "$STAGE_ASSETS" "$DIST_DIR"
}
