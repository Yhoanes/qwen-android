#!/usr/bin/env bash
#
# 04-runtime.sh - assemble assets/runtime/{bin,certs,seed,bundled-skills} + assets/core-archive/.
#

log "[3/12] assemble assets/runtime + assets/core-archive"
mkdir -p "$RT/bin" "$RT/certs" "$RT/seed" "$RT/bundled-skills" "$STAGE_ASSETS/core-archive"

cp -f "$STAGED_CORE" "$STAGE_ASSETS/core-archive/qwen-core.tar.zst"

# Native Android bridge tools & launchers (qwen-host, qwen, node, rish, xdg-open, chrome shims)
for tool in "$TOOLS_SRC_DIR"/*; do
    [ -e "$tool" ] || continue
    cp -f "$tool" "$RT/bin/"
done

# Ensure LF line endings on shell scripts under assets/runtime/bin/
"$PYTHON_BIN" - "$RT/bin" <<'PY'
import os, sys
root = sys.argv[1]
for fn in os.listdir(root):
    p = os.path.join(root, fn)
    if not os.path.isfile(p) or fn.endswith(".dex"):
        continue
    b = open(p, "rb").read()
    if b[:4] == b"\x7fELF" or b"\x00" in b[:4096]:
        continue
    if b"\r\n" in b:
        open(p, "wb").write(b.replace(b"\r\n", b"\n"))
PY

if [ -d "$SKILLS_SRC_DIR" ]; then
    cp -r "$SKILLS_SRC_DIR/." "$RT/bundled-skills/"
fi

cp -f "$CERTS_DIR"/* "$RT/certs/"
cp -f "$SEED_DIR"/* "$RT/seed/"
chmod 755 "$RT/bin"/* 2>/dev/null || true
