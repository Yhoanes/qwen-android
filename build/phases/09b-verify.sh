#!/usr/bin/env bash
#
# 09b-verify.sh - verify APK cryptographic signature, native Rust ARM64 JNI libs, and Zstd payload.
#

log "[12/12] apksigner verify + native Rust & Zstd payload integrity check"
CERT_INFO="$(run_apksigner verify --min-sdk-version 21 --verbose --print-certs "$OUT_APK")"
printf '%s\n' "$CERT_INFO"
printf '%s\n' "$CERT_INFO" | grep -q "Verified using v1 scheme (JAR signing): true" \
    || die "APK missing v1 signature scheme (required for Huawei/HarmonyOS compatibility)"
printf '%s\n' "$CERT_INFO" | grep -q "Verified using v2 scheme (APK Signature Scheme v2): true" \
    || die "APK missing v2 signature scheme"
printf '%s\n' "$CERT_INFO" | grep -q "Verified using v3 scheme (APK Signature Scheme v3): true" \
    || die "APK missing v3 signature scheme"
if [ "${DEV_MODE:-0}" -eq 0 ] && [ -n "${QW_RELEASE_KEYSTORE:-}" ]; then
    printf '%s\n' "$CERT_INFO" | grep -q "O=Qwen Code Android" \
        || die "RELEASE APK is not signed with dedicated Qwen Code Android production certificate"
fi

"$PYTHON_BIN" - "$OUT_APK" <<'PY'
import hashlib, json, sys, zipfile
try:
    from compression import zstd
    HAS_PY_ZSTD = True
except ImportError:
    import subprocess
    HAS_PY_ZSTD = False

apk = sys.argv[1]
required = [
    "AndroidManifest.xml",
    "classes.dex",
    "resources.arsc",
    "lib/arm64-v8a/libzstd.so",
    "lib/arm64-v8a/libqw_bootstrap.so",
    "assets/core-archive/qwen-core.tar.zst",
    "assets/runtime/bin/qwen-host",
    "assets/runtime/bin/qwen",
    "assets/runtime/bin/node",
    "assets/runtime/bin/rish",
    "assets/runtime/bin/rish_shizuku.dex",
    "assets/runtime/bin/xdg-open",
    "assets/runtime/certs/ca-certificates.crt",
    "assets/runtime/seed/AGENTS.md",
    "assets/runtime/manifest.json",
    "assets/web/__qw_android_boot.js",
    "assets/web/__qw_plugins_catalog.json",
    "assets/web/qwen-icon.png",
    "assets/env/bootstrap/bootstrap.tar.zst",
    "assets/env/overlay/bin/agy-box",
    "assets/env/overlay/bin/qw-box",
    "assets/env/overlay/bin/rg",
    "assets/env/overlay/lib/libpcre2-8.so",
]

ZSTD_MAGIC = b"\x28\xb5\x2f\xfd"

with zipfile.ZipFile(apk, "r") as z:
    names = set(z.namelist())
    missing = [r for r in required if r not in names]
    if missing:
        sys.exit("[verify] FAIL missing required APK entries: %r" % missing)

    forbidden = [n for n in names if n in (
        "assets/env/bootstrap/bootstrap.tar",
        "assets/env/bootstrap/bootstrap.tar.gz",
        "assets/core-archive/qwen-core.tar",
        "assets/core-archive/qwen-core.tar.gz",
    )]
    if forbidden:
        sys.exit("[verify] FAIL obsolete/mangled tar entries in APK: %r" % forbidden)

    # 1. Verify native ARM64 JNI libraries + agy-box (ELF64 AArch64 + ZIP_STORED + 16 KB PT_LOAD alignment)
    import struct
    with open(apk, "rb") as raw_apk:
        for so_name in ("lib/arm64-v8a/libzstd.so", "lib/arm64-v8a/libqw_bootstrap.so"):
            so_info = z.getinfo(so_name)
            if so_info.compress_type != zipfile.ZIP_STORED:
                sys.exit("[verify] FAIL %s must be ZIP_STORED" % so_name)
            raw_apk.seek(so_info.header_offset)
            lhdr = raw_apk.read(30)
            l_fn, l_ex = struct.unpack_from("<HH", lhdr, 26)
            data_off = so_info.header_offset + 30 + l_fn + l_ex
            if data_off % 4096 != 0:
                sys.exit("[verify] FAIL %s APK data offset %d is not 4 KB page-aligned" % (so_name, data_off))
            so_bytes = z.read(so_name)
            if so_bytes[:4] != b"\x7fELF" or so_bytes[4] != 2 or so_bytes[18] != 0xb7:
                sys.exit("[verify] FAIL %s is not ELF64 AArch64" % so_name)
            e_phoff = struct.unpack_from("<Q", so_bytes, 32)[0]
            e_phentsize, e_phnum = struct.unpack_from("<HH", so_bytes, 54)
            for i in range(e_phnum):
                poff = e_phoff + i * e_phentsize
                if struct.unpack_from("<I", so_bytes, poff)[0] == 1:  # PT_LOAD
                    p_offset, p_vaddr = struct.unpack_from("<QQ", so_bytes, poff + 8)
                    p_align = struct.unpack_from("<Q", so_bytes, poff + 48)[0]
                    if p_align < 0x4000 or ((p_vaddr - p_offset) & 0x3fff) != 0:
                        sys.exit("[verify] FAIL %s PT_LOAD segment %d is not 16 KB aligned (p_align=0x%x)" % (so_name, i, p_align))
    agy_box = z.read("assets/env/overlay/bin/agy-box")
    e_phoff = struct.unpack_from("<Q", agy_box, 32)[0]
    e_phentsize, e_phnum = struct.unpack_from("<HH", agy_box, 54)
    for i in range(e_phnum):
        poff = e_phoff + i * e_phentsize
        if struct.unpack_from("<I", agy_box, poff)[0] == 1:
            p_offset, p_vaddr = struct.unpack_from("<QQ", agy_box, poff + 8)
            p_align = struct.unpack_from("<Q", agy_box, poff + 48)[0]
            if p_align < 0x4000 or ((p_vaddr - p_offset) & 0x3fff) != 0:
                sys.exit("[verify] FAIL agy-box PT_LOAD segment %d is not 16 KB aligned (p_align=0x%x)" % (i, p_align))
    print("[verify] lib/arm64-v8a/{libzstd.so,libqw_bootstrap.so} + agy-box ELF64 AArch64 + ZIP_STORED + 16 KB PT_LOAD ok")

    # 2. Verify bootstrap.tar.zst ZIP_STORED + Zstd magic & stream integrity
    binfo = z.getinfo("assets/env/bootstrap/bootstrap.tar.zst")
    if binfo.compress_type != zipfile.ZIP_STORED:
        sys.exit("[verify] FAIL bootstrap.tar.zst must be ZIP_STORED (got %d)" % binfo.compress_type)
    bdata = z.read("assets/env/bootstrap/bootstrap.tar.zst")
    if bdata[:4] != ZSTD_MAGIC:
        sys.exit("[verify] FAIL bootstrap.tar.zst missing Zstandard magic")
    if HAS_PY_ZSTD:
        zstd.decompress(bdata)
    else:
        p = subprocess.run(["zstd", "-q", "-t"], input=bdata)
        if p.returncode != 0:
            sys.exit("[verify] FAIL bootstrap.tar.zst failed zstd -t")
    print("[verify] bootstrap.tar.zst ZIP_STORED + zstd ok (%d bytes)" % len(bdata))

    # 3. Verify qwen-core.tar.zst ZIP_STORED + Zstd magic + manifest SHA-256
    cinfo = z.getinfo("assets/core-archive/qwen-core.tar.zst")
    if cinfo.compress_type != zipfile.ZIP_STORED:
        sys.exit("[verify] FAIL qwen-core.tar.zst must be ZIP_STORED (got %d)" % cinfo.compress_type)
    core_sha = hashlib.sha256()
    with z.open("assets/core-archive/qwen-core.tar.zst") as cf:
        first = cf.read(1 << 20)
        if first[:4] != ZSTD_MAGIC:
            sys.exit("[verify] FAIL qwen-core.tar.zst missing Zstandard magic")
        core_sha.update(first)
        for chunk in iter(lambda: cf.read(1 << 20), b""):
            core_sha.update(chunk)

    manifest = json.loads(z.read("assets/runtime/manifest.json").decode("utf-8"))
    if core_sha.hexdigest() != manifest.get("core_archive_sha256", ""):
        sys.exit("[verify] FAIL core_archive_sha256 mismatch: %s != %s" % (
            core_sha.hexdigest(), manifest.get("core_archive_sha256", "")))
    print("[verify] qwen-core.tar.zst ZIP_STORED + SHA-256 ok (%d bytes)" % cinfo.file_size)

    # 4. Verify runtime/manifest.json SHA-256 matches packaged runtime shims
    for rel in ("bin/qwen-host", "bin/qwen", "bin/node", "bin/rish", "certs/ca-certificates.crt", "seed/AGENTS.md"):
        actual = hashlib.sha256(z.read("assets/runtime/" + rel)).hexdigest()
        expected = manifest["files"].get(rel)
        if actual != expected:
            sys.exit("[verify] FAIL runtime/%s sha256 mismatch: %s != %s" % (rel, actual, expected))
    print("[verify] runtime/manifest.json SHA-256 integrity ok (%d files)" % len(manifest["files"]))
PY

# Clean intermediate build scratch while preserving build/{lib,phases,tools}
rm -rf "$BUILD_DIR/staging" "$BUILD_DIR/gen" "$BUILD_DIR/obj" "$BUILD_DIR/dex" \
       "$BUILD_DIR/apk" "$BUILD_DIR/res" "$BUILD_DIR/AndroidManifest.xml" \
       "$BUILD_DIR/unaligned.apk" "$BUILD_DIR/aligned.apk" \
       "$BUILD_DIR/bootstrap.tar.zst.hold" "$BUILD_DIR/qwen-core.tar.zst.hold" \
       "$BUILD_DIR/rust-obj"

log "BUILD OK -> $OUT_APK"
ls -lh "$OUT_APK"
if [ -n "${OUT_APK_ALIAS:-}" ] && [ -f "$OUT_APK_ALIAS" ] && [ "$OUT_APK_ALIAS" != "$OUT_APK" ]; then
    ls -lh "$OUT_APK_ALIAS"
fi
