#!/usr/bin/env bash
#
# 03-rust-bootstrap.sh - compile native Rust ARM64 JNI bootstrap engine (libqw_bootstrap.so)
# and stage lib/arm64-v8a/{libzstd.so,libqw_bootstrap.so}.
# Works both when cross-compiling from Windows/Linux via Android NDK and natively on ARM64 Android.
#

log "[2/12] compile native Rust ARM64 JNI bootstrap engine (libqw_bootstrap.so)"

RUST_BOOTSTRAP_DIR="$TOOLS_DIR/rust-bootstrap"
PREBUILT_ZSTD="$RUST_BOOTSTRAP_DIR/prebuilt/arm64-v8a/libzstd.so"
JNI_SHIM_C="$RUST_BOOTSTRAP_DIR/src/jni_shim.c"
RUST_LIB_RS="$RUST_BOOTSTRAP_DIR/src/lib.rs"

[ -f "$PREBUILT_ZSTD" ] || die "prebuilt Bionic libzstd.so missing: $PREBUILT_ZSTD"
[ -f "$JNI_SHIM_C" ]    || die "jni_shim.c missing: $JNI_SHIM_C"
[ -f "$RUST_LIB_RS" ]   || die "lib.rs missing: $RUST_LIB_RS"

if [ -n "${TMPDIR:-}" ] && [ -d "${TMPDIR}" ]; then
    RUST_WORK_BASE="$TMPDIR"
elif [ -n "${PREFIX:-}" ] && [ -d "${PREFIX}/tmp" ]; then
    RUST_WORK_BASE="${PREFIX}/tmp"
else
    RUST_WORK_BASE="$BUILD_DIR/rust-obj"
    mkdir -p "$RUST_WORK_BASE"
fi
RUST_WORK="$(mktemp -d "$RUST_WORK_BASE/qw-rust-bootstrap.XXXXXX")"
RUST_WORK="$(native_path "$RUST_WORK")"
trap 'rm -rf "$RUST_WORK"' EXIT

cp -f "$PREBUILT_ZSTD" "$RUST_WORK/libzstd.so"

# Detect NDK cross-compiler vs native ARM64 Android/Linux host
NDK_CLANG=""
if [ -n "${ANDROID_NDK_HOME:-}" ]; then
    for prebuilt_host in windows-x86_64 linux-x86_64 darwin-x86_64 darwin-arm64; do
        cand="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/$prebuilt_host/bin/clang"
        if [ -x "${cand}.exe" ]; then
            NDK_CLANG="${cand}.exe"
            break
        elif [ -x "$cand" ]; then
            NDK_CLANG="$cand"
            break
        fi
    done
fi

if [ -n "$NDK_CLANG" ]; then
    log "  cross-compiling via NDK clang ($NDK_CLANG) + rustc --target aarch64-linux-android (16 KB page-aligned, -lse)"
    "$NDK_CLANG" --target="aarch64-linux-android${MIN_API}" \
        -O3 -fPIC -Wall -Wextra -Werror \
        -c "$JNI_SHIM_C" \
        -o "$RUST_WORK/jni_shim.o"

    rustc --edition 2021 --target aarch64-linux-android --crate-type cdylib \
        -C linker="$NDK_CLANG" \
        -C link-arg="--target=aarch64-linux-android${MIN_API}" \
        -C opt-level=3 \
        -C codegen-units=1 \
        -C lto=fat \
        -C panic=abort \
        -C target-feature=-lse \
        -C strip=symbols \
        -C link-arg="$RUST_WORK/jni_shim.o" \
        -C link-arg=-Wl,-z,max-page-size=16384 \
        -C link-arg=-Wl,-soname,libqw_bootstrap.so \
        -L "$RUST_WORK" \
        "$RUST_LIB_RS" \
        -o "$RUST_WORK/libqw_bootstrap.so"
else
    log "  compiling natively via clang + rustc (16 KB page-aligned, -lse)"
    SYS_INC="${PREFIX:-/data/user/0/com.qw.ide/files/usr}/include"
    clang -O3 -fPIC -Wall -Wextra -Werror \
        -I"$SYS_INC" \
        -c "$JNI_SHIM_C" \
        -o "$RUST_WORK/jni_shim.o"

    rustc --edition 2021 --crate-type cdylib \
        -C opt-level=3 \
        -C codegen-units=1 \
        -C lto=fat \
        -C panic=abort \
        -C target-feature=-lse \
        -C strip=symbols \
        -C link-arg="$RUST_WORK/jni_shim.o" \
        -C link-arg=-Wl,-z,max-page-size=16384 \
        -C link-arg=-Wl,-soname,libqw_bootstrap.so \
        -L "$RUST_WORK" \
        "$RUST_LIB_RS" \
        -o "$RUST_WORK/libqw_bootstrap.so"

    if command -v patchelf >/dev/null 2>&1; then
        patchelf --remove-rpath "$RUST_WORK/libqw_bootstrap.so"
    fi
fi

STAGE_JNI="$STAGE_APK/lib/arm64-v8a"
mkdir -p "$STAGE_JNI"
cp -f "$RUST_WORK/libzstd.so" "$STAGE_JNI/libzstd.so"
cp -f "$RUST_WORK/libqw_bootstrap.so" "$STAGE_JNI/libqw_bootstrap.so"

rm -rf "$RUST_WORK"
trap - EXIT
log "  staged lib/arm64-v8a/{libzstd.so,libqw_bootstrap.so}"
