#!/usr/bin/env python3
"""
Idempotently patches core/qwen-core.tar.zst for Android production parity:
  1. Web Shell (index-*.js) — keeps the main screen 100% visually identical to
     upstream Qwen Code while eliminating CLI dead-ends when unauthenticated:
     - Empty searchable ModelPicker (P6e) -> native "Sign in / Add Model" button
     - Authentication-required daemon notices -> auto-open official AuthWizard (Yds)
  2. Node runtime preload (qwen-app/android-preload.mjs) — adds Android SELinux
     safe fallback for os.networkInterfaces() (reads $HOME/etc/net-interfaces.json
     populated via Android ConnectivityManager LinkProperties) so QR Local Control
     and Node dev servers never crash with uv_interface_addresses errno 13 (EACCES).
"""
import io
import os
import re
import subprocess
import sys
import tarfile
import tempfile
from compression import zstd

OLD_MARKERS = (
    "/*__QW_AUTH_UX_V5__*/",
    "/*__QW_AUTH_UX_V4__*/",
    "/*__QW_AUTH_UX_V3__*/",
    "/*__QW_AUTH_UX_V2__*/",
    "/*__QW_AUTH_UX_V1__*/",
)
MARKER = "/*__QW_AUTH_UX_V6__*/"
MARKER_END = "/*__QW_AUTH_UX_END__*/"
PRELOAD_NET_MARKER = "// 3. Android SELinux os.networkInterfaces() fallback"


def build_state_block() -> str:
    return (
        f'{MARKER}'
        'const qwLabels=({"zh-cn":{addOrSignIn:"登录 / 添加模型"},'
        '"zh-tw":{addOrSignIn:"登入 / 新增模型"},'
        '"ru":{addOrSignIn:"Войти / Добавить модель"},'
        '"ar":{addOrSignIn:"تسجيل الدخول / إضافة نموذج"}})[tr]'
        '||{addOrSignIn:"Sign in / Add Model"};'
        'const qwOpenAuth=d.useCallback(()=>{Yn.current.allowAdd&&KF(!0)},[]);'
        'd.useEffect(()=>{window.__QW_AUTH_UX__={openAuth:qwOpenAuth,labels:qwLabels};},'
        '[qwOpenAuth,qwLabels]);'
        f'{MARKER_END}'
    )


def patch_bundle(js: str) -> str:
    # Strip previous V1-V5 state blocks if upgrading in place
    for old_m in OLD_MARKERS:
        if old_m in js:
            start = js.index(old_m)
            ret_anchor = 'return i.jsx($Ye,{value:LS,children:i.jsx(NJe,{value:sne,children:i.jsx(vKe,{language:tr,'
            end = js.index(ret_anchor, start)
            js = js[:start] + js[end:]
            print(f"  stripped previous {old_m} state block ({end - start} bytes)")

    # Restore upstream header renderLeadingAction (remove added top-right Sign in pill)
    old_hdr = 'renderLeadingAction:S=>i.jsxs(i.Fragment,{children:[qwSignInBtn,st&&Xs?i.jsx(BLe,{onOpenSettings:qF,className:S}):null]})'
    orig_hdr = 'renderLeadingAction:st&&Xs?S=>i.jsx(BLe,{onOpenSettings:qF,className:S}):void 0'
    if old_hdr in js:
        js = js.replace(old_hdr, orig_hdr, 1)
        print("  restored upstream Wlt renderLeadingAction (removed top-right Sign in pill)")

    # Remove floating chatPane Sign in pill if present
    old_float = 'children:[(!Un||Vd&&!GTe)&&qwSignInBtnFloating,'
    if old_float in js:
        js = js.replace(old_float, 'children:[', 1)
        print("  removed chatPane floating Sign in pill")

    if MARKER in js:
        print("  web-shell already at", MARKER)
        return js

    # 1. Empty searchable ModelPicker (P6e) -> show localized Sign in / Add Model CTA
    target_1 = (
        'oe.length===0&&f&&i.jsx("div",{className:at.dropdownEmpty,'
        'role:"status",children:f(k)})'
    )
    if '"data-qw-empty-model-signin"' not in js:
        if js.count(target_1) != 1:
            sys.exit(f"ERROR: target_1 count={js.count(target_1)} (expected 1)")
        replacement_1 = (
            '(c&&t.length===0?'
            'i.jsxs("div",{className:at.dropdownEmpty,role:"status","data-qw-empty-model-picker":!0,children:['
            'i.jsx("div",{children:_("settings.models.empty")}),'
            'i.jsx(Me,{type:"button",size:"sm",className:"mt-2 w-full","data-qw-empty-model-signin":!0,'
            'onClick:V=>{V.stopPropagation(),s(!1),window.__QW_AUTH_UX__?.openAuth?.()},'
            'children:window.__QW_AUTH_UX__?.labels?.addOrSignIn||"Sign in / Add Model"})]}):'
            'oe.length===0&&f&&i.jsx("div",{className:at.dropdownEmpty,role:"status",children:f(k)}))'
        )
        js = js.replace(target_1, replacement_1, 1)

    # 2. Daemon notice loop -> auto-open official AuthWizard on Authentication required
    target_2 = 'S.code==="session_limit_exceeded"&&S.operation==="create_session"&&RF(!0),'
    if 'login credentials are no longer valid/i.test(String(S.message??""))' not in js:
        if js.count(target_2) != 1:
            sys.exit(f"ERROR: target_2 count={js.count(target_2)} (expected 1)")
        replacement_2 = (
            'if((S.operation==="create_session"||S.operation==="prompt")'
            '&&/Authentication required|Use \\/auth|login credentials are no longer valid/i.test(String(S.message??""))'
            '&&Yn.current.allowAdd){KF(!0),jp(S.id);continue}'
            + target_2
        )
        js = js.replace(target_2, replacement_2, 1)

    # 3. Minimal WebShell auth-bridge right before JSX return
    target_3 = (
        'return i.jsx($Ye,{value:LS,children:i.jsx(NJe,{value:sne,'
        'children:i.jsx(vKe,{language:tr,'
    )
    if js.count(target_3) != 1:
        sys.exit(f"ERROR: target_3 count={js.count(target_3)} (expected 1)")
    js = js.replace(target_3, build_state_block() + target_3, 1)

    return js


def patch_preload(mjs: str) -> str:
    if PRELOAD_NET_MARKER in mjs:
        print("  android-preload.mjs already has os.networkInterfaces() fallback")
        return mjs

    if 'import os from "node:os";' not in mjs:
        mjs = 'import os from "node:os";\n' + mjs

    net_shim = """
// 3. Android SELinux os.networkInterfaces() fallback (RTM_GETLINK returns EACCES/errno 13 on Android 11+)
const origNetworkInterfaces = os.networkInterfaces.bind(os);
const FALLBACK_LO_INTERFACES = {
  lo: [
    {
      address: "127.0.0.1",
      netmask: "255.0.0.0",
      family: "IPv4",
      mac: "00:00:00:00:00:00",
      internal: true,
      cidr: "127.0.0.1/8",
    },
    {
      address: "::1",
      netmask: "ffff:ffff:ffff:ffff:ffff:ffff:ffff:ffff",
      family: "IPv6",
      mac: "00:00:00:00:00:00",
      internal: true,
      cidr: "::1/128",
      scopeid: 0,
    },
  ],
};

function readAndroidLinkInterfaces() {
  try {
    const home = process.env.HOME || "";
    if (!home) return null;
    const raw = fs.readFileSync(home + "/etc/net-interfaces.json", "utf8");
    const parsed = JSON.parse(raw);
    if (parsed && typeof parsed === "object" && !Array.isArray(parsed) && Object.keys(parsed).length > 0) {
      return parsed;
    }
  } catch {}
  return null;
}

os.networkInterfaces = function androidSafeNetworkInterfaces() {
  try {
    const res = origNetworkInterfaces();
    if (res && Object.keys(res).length > 0) return res;
  } catch {}
  const fromJava = readAndroidLinkInterfaces();
  if (fromJava) return fromJava;
  return {
    lo: FALLBACK_LO_INTERFACES.lo.map((entry) => ({ ...entry })),
  };
};
"""

    anchor = "try {\n  syncBuiltinESMExports();"
    if anchor not in mjs:
        anchor = "syncBuiltinESMExports();"
    if anchor not in mjs:
        sys.exit("ERROR: syncBuiltinESMExports() anchor not found in android-preload.mjs")

    mjs = mjs.replace(anchor, net_shim + "\n" + anchor, 1)
    print("  added os.networkInterfaces() SELinux fallback to android-preload.mjs")
    return mjs


def verify_js_syntax(js_bytes: bytes, label: str) -> None:
    with tempfile.NamedTemporaryFile(suffix=".mjs", delete=False) as tf:
        tf.write(js_bytes)
        tmp_path = tf.name
    try:
        res = subprocess.run(["node", "--check", tmp_path], capture_output=True, text=True)
        if res.returncode != 0:
            sys.exit(f"JS syntax check FAILED for {label}:\n{res.stderr}\n{res.stdout}")
        print(f"  node --check passed for {label} (0 syntax errors)")
    finally:
        try:
            os.unlink(tmp_path)
        except OSError:
            pass


def main() -> None:
    if len(sys.argv) != 2:
        sys.exit("Usage: patch_webshell_auth_ux.py <path/to/qwen-core.tar.zst>")
    tzst = sys.argv[1]
    if not os.path.isfile(tzst):
        sys.exit(f"File not found: {tzst}")

    print(f"Patching Qwen Android core (V6 clean official UI + net-interfaces shim) in {tzst} ...")
    with open(tzst, "rb") as f:
        raw_tar = zstd.decompress(f.read())

    out_buf = io.BytesIO()
    patched_files = []
    with tarfile.open(fileobj=io.BytesIO(raw_tar), mode="r:") as tin, \
         tarfile.open(fileobj=out_buf, mode="w:", format=tarfile.PAX_FORMAT) as tout:
        for m in tin.getmembers():
            if m.isfile() and re.match(r"^qwen-app/lib/web-shell/assets/index-[A-Za-z0-9_-]+\.js$", m.name) and m.size > 2_000_000:
                orig = tin.extractfile(m).read().decode("utf-8")
                updated = patch_bundle(orig)
                updated_bytes = updated.encode("utf-8")
                verify_js_syntax(updated_bytes, m.name)
                m.size = len(updated_bytes)
                tout.addfile(m, io.BytesIO(updated_bytes))
                patched_files.append((m.name, len(orig.encode("utf-8")), len(updated_bytes)))
            elif m.isfile() and m.name == "qwen-app/android-preload.mjs":
                orig = tin.extractfile(m).read().decode("utf-8")
                updated = patch_preload(orig)
                updated_bytes = updated.encode("utf-8")
                verify_js_syntax(updated_bytes, m.name)
                m.size = len(updated_bytes)
                tout.addfile(m, io.BytesIO(updated_bytes))
                patched_files.append((m.name, len(orig.encode("utf-8")), len(updated_bytes)))
            elif m.isfile():
                tout.addfile(m, tin.extractfile(m))
            else:
                tout.addfile(m)

    if len(patched_files) < 2:
        sys.exit(f"ERROR: expected both web-shell index-*.js and android-preload.mjs, patched={patched_files}")

    tmp_out = tzst + ".authtmp"
    with open(tmp_out, "wb") as f:
        f.write(zstd.compress(out_buf.getvalue(), level=12))
    os.replace(tmp_out, tzst)

    for name, old_sz, new_sz in patched_files:
        print(f"  patched {name}: {old_sz} -> {new_sz} bytes ({new_sz - old_sz:+d})")
    print(f"  updated archive size: {os.path.getsize(tzst):,} bytes")


if __name__ == "__main__":
    main()
