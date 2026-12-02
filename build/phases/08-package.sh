#!/usr/bin/env bash
#
# 08-package.sh - package resources + assets + classes.dex + native Rust .so + stored .tar.zst archives.
# Uses Python zipfile for portable zero-dependency ZIP_STORED injection on both Windows and Linux.
#

log "[10/12] aapt: package unaligned.apk + classes.dex + lib/arm64-v8a/*.so + stored .tar.zst archives"

# Hold .tar.zst archives out of aapt -A so they are injected strictly as ZIP_STORED (-0) for zero-copy mmap
BOOTSTRAP_HOLD="$BUILD_DIR/bootstrap.tar.zst.hold"
BOOTSTRAP_ASSET_REL="assets/env/bootstrap/bootstrap.tar.zst"
HAS_BOOTSTRAP=0
if [ -f "$STAGE_APK/$BOOTSTRAP_ASSET_REL" ]; then
    mv -f "$STAGE_APK/$BOOTSTRAP_ASSET_REL" "$BOOTSTRAP_HOLD"
    HAS_BOOTSTRAP=1
fi

CORE_HOLD="$BUILD_DIR/qwen-core.tar.zst.hold"
CORE_ASSET_REL="assets/core-archive/qwen-core.tar.zst"
HAS_CORE=0
if [ -f "$STAGE_APK/$CORE_ASSET_REL" ]; then
    mv -f "$STAGE_APK/$CORE_ASSET_REL" "$CORE_HOLD"
    HAS_CORE=1
fi

aapt package -f \
    --min-sdk-version "$MIN_API" \
    --target-sdk-version "$TARGET_SDK" \
    -M "$TARGET_MANIFEST" \
    -S "$TARGET_RES" \
    -I "$ANDROID_JAR" \
    -A "$STAGE_ASSETS" \
    -F "$BUILD_DIR/unaligned.apk"

# Restore held archives back to stage path before injecting them as ZIP_STORED
if [ "$HAS_BOOTSTRAP" -eq 1 ]; then
    mkdir -p "$(dirname "$STAGE_APK/$BOOTSTRAP_ASSET_REL")"
    mv -f "$BOOTSTRAP_HOLD" "$STAGE_APK/$BOOTSTRAP_ASSET_REL"
fi
if [ "$HAS_CORE" -eq 1 ]; then
    mkdir -p "$(dirname "$STAGE_APK/$CORE_ASSET_REL")"
    mv -f "$CORE_HOLD" "$STAGE_APK/$CORE_ASSET_REL"
fi

"$PYTHON_BIN" - "$BUILD_DIR/unaligned.apk" "$DEX_DIR" "$STAGE_APK" "$BOOTSTRAP_ASSET_REL" "$CORE_ASSET_REL" <<'PY'
import glob, os, sys, zipfile

apk_path, dex_dir, stage_apk, bs_rel, core_rel = sys.argv[1:6]

with zipfile.ZipFile(apk_path, "a") as zf:
    # 1. Inject classes*.dex (DEFLATED)
    for dex in sorted(glob.glob(os.path.join(dex_dir, "classes*.dex"))):
        zf.write(dex, os.path.basename(dex), compress_type=zipfile.ZIP_DEFLATED)

    # 2. Inject native ARM64 shared libraries (ZIP_STORED for direct dlopen/mmap)
    jni_dir = os.path.join(stage_apk, "lib", "arm64-v8a")
    if os.path.isdir(jni_dir):
        for so in sorted(glob.glob(os.path.join(jni_dir, "*.so"))):
            arcname = "lib/arm64-v8a/" + os.path.basename(so)
            zf.write(so, arcname, compress_type=zipfile.ZIP_STORED)

    # 3. Inject Zstandard archives strictly as ZIP_STORED for direct Rust mmap slicing
    for rel in (bs_rel, core_rel):
        full = os.path.join(stage_apk, rel.replace("/", os.sep))
        if os.path.isfile(full):
            zf.write(full, rel, compress_type=zipfile.ZIP_STORED)
PY
