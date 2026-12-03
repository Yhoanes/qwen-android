/* Qwen Code for Android — WebView Compatibility Polyfills & Native Platform Bridge
 *
 * Exposes window.__QW_ANDROID_PLATFORM__ consumed natively by Qwen Code Web Shell:
 *  - Settings:               Pure Black Mode (OLED) + Native GitHub Releases OTA Updater (Yhoanes/qwen-android)
 *  - Plugin Manager:         Live-synced Android ARM64 plugins from Yhoanes/antigravity-android-plugins/main/catalog.json
 *  - Workspace Picker:       Native Android SAF directory picker (ACTION_OPEN_DOCUMENT_TREE)
 *  - OAuth & External Links: Native Chrome Custom Tabs via window.Android.openUrlAuth
 *  - Turn Notifications:     Native Android NotificationChannel via window.Android.postNotificationAuth
 */
(function () {
  "use strict";

  // 0. Idempotent WebView Compatibility Polyfills (older Android WebView / HarmonyOS / Chromium < 120)
  if (typeof AbortSignal !== "undefined" && typeof AbortSignal.any !== "function") {
    AbortSignal.any = function (signals) {
      var controller = new AbortController();
      var list = Array.prototype.slice.call(signals || []);
      for (var i = 0; i < list.length; i++) {
        var sig = list[i];
        if (sig && sig.aborted) {
          controller.abort(sig.reason);
          return controller.signal;
        }
      }
      for (var j = 0; j < list.length; j++) {
        (function (s) {
          if (!s || typeof s.addEventListener !== "function") return;
          s.addEventListener("abort", function () {
            if (!controller.signal.aborted) controller.abort(s.reason);
          }, { once: true });
        })(list[j]);
      }
      return controller.signal;
    };
  }

  if (typeof AbortSignal !== "undefined" && typeof AbortSignal.timeout !== "function") {
    AbortSignal.timeout = function (ms) {
      var controller = new AbortController();
      setTimeout(function () {
        try {
          controller.abort(new DOMException("The operation timed out.", "TimeoutError"));
        } catch (_) {
          controller.abort();
        }
      }, ms);
      return controller.signal;
    };
  }

  if (typeof Promise !== "undefined" && typeof Promise.withResolvers !== "function") {
    Promise.withResolvers = function () {
      var resolve, reject;
      var promise = new Promise(function (res, rej) {
        resolve = res;
        reject = rej;
      });
      return { promise: promise, resolve: resolve, reject: reject };
    };
  }

  if (typeof Object.hasOwn !== "function") {
    Object.hasOwn = function (obj, prop) {
      return Object.prototype.hasOwnProperty.call(obj, prop);
    };
  }

  if (!Array.prototype.toSorted) {
    Object.defineProperty(Array.prototype, "toSorted", {
      value: function (compareFn) {
        var copy = Array.prototype.slice.call(this);
        return compareFn !== undefined ? copy.sort(compareFn) : copy.sort();
      },
      writable: true,
      configurable: true
    });
  }

  if (!Array.prototype.toReversed) {
    Object.defineProperty(Array.prototype, "toReversed", {
      value: function () {
        return Array.prototype.slice.call(this).reverse();
      },
      writable: true,
      configurable: true
    });
  }

  if (typeof window.crypto !== "undefined" && typeof window.crypto.randomUUID !== "function"
      && typeof window.crypto.getRandomValues === "function") {
    window.crypto.randomUUID = function () {
      var buf = new Uint8Array(16);
      window.crypto.getRandomValues(buf);
      buf[6] = (buf[6] & 0x0f) | 0x40;
      buf[8] = (buf[8] & 0x3f) | 0x80;
      var hex = [];
      for (var i = 0; i < 16; i++) hex.push((buf[i] + 0x100).toString(16).slice(1));
      return hex.slice(0, 4).join("") + "-" + hex.slice(4, 6).join("") + "-"
        + hex.slice(6, 8).join("") + "-" + hex.slice(8, 10).join("") + "-" + hex.slice(10, 16).join("");
    };
  }
})();

(function () {
  "use strict";

  function getHost() {
    var h = window.Android || window.AndroidBridge || null;
    if (h && !window.AndroidBridge) {
      try { window.AndroidBridge = h; } catch (_) {}
    }
    return h;
  }

  if (window.__QW_ANDROID_BOOTED__ && getHost()) return;

  // Capture capability & daemon tokens into private closure and scrub from window immediately
  var BRIDGE_TOKEN = typeof window.__QW_BRIDGE_TOKEN__ === "string" ? window.__QW_BRIDGE_TOKEN__ : "";
  var SERVER_TOKEN = typeof window.__QW_SERVER_TOKEN__ === "string" ? window.__QW_SERVER_TOKEN__ : "";
  try {
    delete window.__QW_BRIDGE_TOKEN__;
  } catch (_) {
    window.__QW_BRIDGE_TOKEN__ = undefined;
  }
  try {
    delete window.__QW_SERVER_TOKEN__;
  } catch (_) {
    window.__QW_SERVER_TOKEN__ = undefined;
  }

  if (getHost()) {
    window.__QW_ANDROID_BOOTED__ = true;
  }

  // Unregister any stale ServiceWorker so Android boot injection always runs
  try {
    if (navigator.serviceWorker && typeof navigator.serviceWorker.getRegistrations === "function") {
      navigator.serviceWorker.getRegistrations().then(function (regs) {
        regs.forEach(function (r) { r.unregister(); });
      }).catch(function () {});
    }
  } catch (_) {}

  // 1. Pure Black (OLED) mode state & reactive subscribers
  var OLED_STORAGE_KEY = "qw_android_oled_mode";
  var oledListeners = [];

  function isOledEnabled() {
    try { return localStorage.getItem(OLED_STORAGE_KEY) === "1"; } catch (_) { return false; }
  }

  function applyOledStyle() {
    var existing = document.getElementById("qw-android-oled-css");
    if (!isOledEnabled()) {
      if (existing && existing.parentNode) existing.parentNode.removeChild(existing);
      return;
    }
    if (existing) return;
    var st = document.createElement("style");
    st.id = "qw-android-oled-css";
    st.textContent = [
      "html.theme-dark, html.theme-dark body, html.theme-dark #root {",
      "  background: #000000 !important;",
      "}",
      ":is([data-web-shell-root], [data-web-shell-portal-root]).dark, :root.dark {",
      "  --background: #000000 !important;",
      "  --color-background: #000000 !important;",
      "  --card: #0a0a0c !important;",
      "  --color-card: #0a0a0c !important;",
      "  --popover: #0e0e12 !important;",
      "  --color-popover: #0e0e12 !important;",
      "  --secondary: #121216 !important;",
      "  --color-secondary: #121216 !important;",
      "  --muted: #121216 !important;",
      "  --color-muted: #121216 !important;",
      "  --accent: #16161d !important;",
      "  --color-accent: #16161d !important;",
      "  --sidebar: #000000 !important;",
      "  --color-sidebar: #000000 !important;",
      "  --terminal-bg: #000000 !important;",
      "}"
    ].join("\n");
    (document.head || document.documentElement).appendChild(st);
  }
  applyOledStyle();

  function setOledEnabled(enabled) {
    var next = Boolean(enabled);
    try {
      if (next) localStorage.setItem(OLED_STORAGE_KEY, "1");
      else localStorage.removeItem(OLED_STORAGE_KEY);
    } catch (_) {}
    applyOledStyle();
    lastVisual = "";
    syncTheme();
    oledListeners.forEach(function (fn) {
      try { fn(next); } catch (_) {}
    });
  }

  // 2. Async callback registry for background worker methods in AndroidBridge
  var pendingCallbacks = Object.create(null);
  var pendingTimers = Object.create(null);
  var cbSeq = 0;

  function registerCb(prefix, timeoutMs, fn) {
    var id = (prefix || "qw_cb_") + (++cbSeq) + "_" + Date.now();
    pendingCallbacks[id] = fn;
    pendingTimers[id] = setTimeout(function () {
      var expired = pendingCallbacks[id];
      delete pendingCallbacks[id];
      delete pendingTimers[id];
      if (expired) {
        try { expired({ ok: false, error: "timeout" }); } catch (_) {}
      }
    }, timeoutMs || 90000);
    return id;
  }

  function settleCb(cbId, payload) {
    var fn = pendingCallbacks[cbId];
    if (pendingTimers[cbId]) {
      clearTimeout(pendingTimers[cbId]);
      delete pendingTimers[cbId];
    }
    if (fn) {
      delete pendingCallbacks[cbId];
      fn(payload);
    }
  }

  window.__qwOnPluginOpDone = function (cbId, resJson) {
    var parsed = {};
    try {
      parsed = typeof resJson === "string" ? JSON.parse(resJson) : (resJson || {});
    } catch (_) {}
    settleCb(cbId, parsed);
  };

  window.__qwOnDirectoryPicked = function (cbId, pickedPath) {
    settleCb(cbId, typeof pickedPath === "string" ? pickedPath : "");
  };

  window.__qwResolveMicAccess = function (cbId, status) {
    settleCb(cbId, typeof status === "string" ? status : "denied");
  };

  // 3. Native OTA Updater bridge (GitHub Releases Yhoanes/qwen-android)
  var latestRawUpdateState = null;
  var rawUpdaterListeners = [];

  function ensureRawUpdateStateHydrated() {
    if (latestRawUpdateState) return latestRawUpdateState;
    var host = getHost();
    try {
      if (host && typeof host.getUpdateStateJson === "function") {
        latestRawUpdateState = JSON.parse(host.getUpdateStateJson() || '{"type":"idle"}');
      }
    } catch (_) {}
    if (!latestRawUpdateState) latestRawUpdateState = { type: "idle" };
    return latestRawUpdateState;
  }

  window.__qwOnUpdaterStateChanged = function (st) {
    var nextRaw = st || { type: "idle" };
    latestRawUpdateState = nextRaw;
    rawUpdaterListeners.forEach(function (fn) {
      try { fn(nextRaw); } catch (_) {}
    });
  };

  // 4. Native Android ARM64 Plugins catalog (live GitHub Yhoanes/antigravity-android-plugins + offline fallback)
  var cachedCatalogData = null;

  function loadBundledCatalogFallback() {
    var host = getHost();
    try {
      if (host && typeof host.getPluginsCatalogJson === "function") {
        var parsed = JSON.parse(host.getPluginsCatalogJson() || "{}");
        if (Array.isArray(parsed.plugins)) {
          return { plugins: parsed.plugins, source: "bundled", repo: "Yhoanes/antigravity-android-plugins" };
        }
      }
    } catch (_) {}
    return { plugins: [], source: "bundled", repo: "Yhoanes/antigravity-android-plugins" };
  }

  function fetchPluginsCatalog(forceRefresh) {
    if (!forceRefresh && cachedCatalogData && Array.isArray(cachedCatalogData.plugins) && cachedCatalogData.plugins.length > 0) {
      return Promise.resolve(cachedCatalogData);
    }
    var host = getHost();
    if (host && BRIDGE_TOKEN && typeof host.fetchPluginsCatalogAsync === "function") {
      return new Promise(function (resolve) {
        var cbId = registerCb("qw_cat_", 15000, function (res) {
          if (res && Array.isArray(res.plugins) && res.plugins.length > 0) {
            cachedCatalogData = res;
            resolve(res);
          } else {
            var fb = loadBundledCatalogFallback();
            if (!cachedCatalogData) cachedCatalogData = fb;
            resolve(cachedCatalogData);
          }
        });
        try {
          host.fetchPluginsCatalogAsync(BRIDGE_TOKEN, cbId, Boolean(forceRefresh));
        } catch (_) {
          settleCb(cbId, loadBundledCatalogFallback());
        }
      });
    }
    var fb = loadBundledCatalogFallback();
    cachedCatalogData = fb;
    return Promise.resolve(fb);
  }

  function listInstalledPlugins() {
    var host = getHost();
    try {
      if (host && BRIDGE_TOKEN && typeof host.listAndroidPluginsAuth === "function") {
        return JSON.parse(host.listAndroidPluginsAuth(BRIDGE_TOKEN) || "{}") || {};
      }
    } catch (_) {}
    return {};
  }

  // 5. Public capability-backed platform adapter consumed natively by Qwen Code Web Shell
  var platformAdapter = {
    getAppVersion: function () {
      var host = getHost();
      try {
        if (host && typeof host.getAppVersion === "function") {
          return host.getAppVersion() || "0.29.2-r1";
        }
      } catch (_) {}
      return "0.29.2-r1";
    },
    getDaemonToken: function () {
      return SERVER_TOKEN || undefined;
    },
    pickDirectory: function () {
      var host = getHost();
      if (!host || !BRIDGE_TOKEN || typeof host.pickProjectDirectoryAuth !== "function") {
        return Promise.resolve(null);
      }
      return new Promise(function (resolve) {
        var cbId = registerCb("qw_dir_", 120000, function (pickedPath) {
          resolve(typeof pickedPath === "string" && pickedPath.length > 0 ? pickedPath : null);
        });
        try {
          host.pickProjectDirectoryAuth(BRIDGE_TOKEN, cbId);
        } catch (_) {
          settleCb(cbId, "");
        }
      });
    },
    openExternal: function (url) {
      var host = getHost();
      if (host && BRIDGE_TOKEN && typeof host.openUrlAuth === "function") {
        try {
          host.openUrlAuth(BRIDGE_TOKEN, String(url || ""));
          return;
        } catch (_) {}
      }
      window.open(url, "_blank", "noopener,noreferrer");
    },
    onUiReady: function () {
      signalReady();
    },
    postNotification: function (title, body) {
      var host = getHost();
      if (host && BRIDGE_TOKEN && typeof host.postNotificationAuth === "function") {
        try {
          host.postNotificationAuth(BRIDGE_TOKEN, String(title || "Qwen Code"), String(body || ""), "qwen_task");
        } catch (_) {}
      }
    },
    isOledEnabled: isOledEnabled,
    setOledEnabled: setOledEnabled,
    onOledChanged: function (cb) {
      if (typeof cb !== "function") return function () {};
      oledListeners.push(cb);
      return function () {
        var idx = oledListeners.indexOf(cb);
        if (idx >= 0) oledListeners.splice(idx, 1);
      };
    },
    getRawUpdateState: function () {
      return ensureRawUpdateStateHydrated();
    },
    onRawUpdateStateChanged: function (cb) {
      if (typeof cb !== "function") return function () {};
      rawUpdaterListeners.push(cb);
      return function () {
        var idx = rawUpdaterListeners.indexOf(cb);
        if (idx >= 0) rawUpdaterListeners.splice(idx, 1);
      };
    },
    checkUpdates: function (manual) {
      var host = getHost();
      if (host && typeof host.checkForAppUpdates === "function") {
        try { host.checkForAppUpdates(manual !== false); } catch (_) {}
      }
      return Promise.resolve();
    },
    applyUpdate: function () {
      var host = getHost();
      if (host && BRIDGE_TOKEN && typeof host.applyAppUpdateAuth === "function") {
        try { host.applyAppUpdateAuth(BRIDGE_TOKEN); } catch (_) {}
      }
      return Promise.resolve();
    },
    getPluginsCatalog: fetchPluginsCatalog,
    listInstalledPlugins: listInstalledPlugins,
    installPlugin: function (item) {
      var host = getHost();
      if (!host || !BRIDGE_TOKEN || typeof host.installMarketplacePluginAsync !== "function") {
        return Promise.resolve({ ok: false, error: "Bridge unavailable" });
      }
      return new Promise(function (resolve) {
        var cbId = registerCb("qw_plg_", 180000, resolve);
        try {
          host.installMarketplacePluginAsync(
            BRIDGE_TOKEN,
            cbId,
            String((item && item.name) || ""),
            String((item && item.archiveUrl) || ""),
            String((item && (item.id || item.name)) || ""),
            "android-arm64",
            String((item && item.version) || "1.0.0")
          );
        } catch (err) {
          settleCb(cbId, { ok: false, error: String(err) });
        }
      });
    },
    togglePlugin: function (name, enabled) {
      var host = getHost();
      if (!host || !BRIDGE_TOKEN || typeof host.toggleAndroidPluginAsync !== "function") {
        return Promise.resolve({ ok: false, error: "Bridge unavailable" });
      }
      return new Promise(function (resolve) {
        var cbId = registerCb("qw_tog_", 45000, resolve);
        try {
          host.toggleAndroidPluginAsync(BRIDGE_TOKEN, cbId, String(name || ""), Boolean(enabled));
        } catch (err) {
          settleCb(cbId, { ok: false, error: String(err) });
        }
      });
    },
    uninstallPlugin: function (name) {
      var host = getHost();
      if (!host || !BRIDGE_TOKEN || typeof host.uninstallMarketplacePluginAsync !== "function") {
        return Promise.resolve({ ok: false, error: "Bridge unavailable" });
      }
      return new Promise(function (resolve) {
        var cbId = registerCb("qw_del_", 60000, resolve);
        try {
          host.uninstallMarketplacePluginAsync(BRIDGE_TOKEN, cbId, String(name || ""));
        } catch (err) {
          settleCb(cbId, { ok: false, error: String(err) });
        }
      });
    }
  };

  try {
    Object.freeze(platformAdapter);
    Object.defineProperty(window, "__QW_ANDROID_PLATFORM__", {
      value: platformAdapter,
      writable: false,
      configurable: false,
      enumerable: true
    });
  } catch (_) {
    window.__QW_ANDROID_PLATFORM__ = platformAdapter;
  }

  // 6. Lightweight Mobile CSS, BiDi/RTL Writing Support & Virtual Viewport Keyboard Adaptation
  function injectMobileCss() {
    if (document.getElementById("qw-android-mobile-css")) return;
    var st = document.createElement("style");
    st.id = "qw-android-mobile-css";
    st.textContent = [
      "button, a, [role='button'], [role='tab'], input, select, textarea { touch-action: manipulation; -webkit-tap-highlight-color: transparent; }",
      "html, body, #root { height: var(--qw-vvh, 100dvh) !important; max-height: var(--qw-vvh, 100dvh) !important; }",
      "textarea, input[type='text'], input[type='search'], [contenteditable='true'] { unicode-bidi: plaintext; }",
      "[dir='rtl'] pre, [dir='rtl'] code, [dir='rtl'] .katex { direction: ltr; unicode-bidi: isolate; }"
    ].join("\n");
    (document.head || document.documentElement).appendChild(st);
  }

  function syncRtlAndBidi() {
    try {
      var shellRoot = document.querySelector("[data-web-shell-root]");
      var shellDir = (shellRoot && shellRoot.getAttribute("dir")) || "";
      if (shellDir === "rtl" || shellDir === "ltr") {
        if (document.documentElement.getAttribute("dir") !== shellDir) {
          document.documentElement.setAttribute("dir", shellDir);
        }
        if (document.body && document.body.getAttribute("dir") !== shellDir) {
          document.body.setAttribute("dir", shellDir);
        }
      }
      var inputs = document.querySelectorAll("textarea, input[type='text'], input[type='search'], [contenteditable='true']");
      for (var i = 0; i < inputs.length; i++) {
        var el = inputs[i];
        if (!el.getAttribute("dir")) {
          el.setAttribute("dir", "auto");
        }
      }
    } catch (_) {}
  }

  function updateVisualViewport() {
    if (!window.visualViewport) return;
    var h = Math.round(window.visualViewport.height);
    if (h > 120) {
      document.documentElement.style.setProperty("--qw-vvh", h + "px");
    }
  }
  if (window.visualViewport) {
    window.visualViewport.addEventListener("resize", updateVisualViewport);
    updateVisualViewport();
  }

  // 7. Dismiss native splash once Qwen Code Web Shell mounts inside #root
  var uiSignaled = false;
  function signalReady() {
    if (uiSignaled) return;
    var host = getHost();
    if (!host) return;
    uiSignaled = true;
    window.__QW_ANDROID_BOOTED__ = true;
    try {
      if (typeof host.onUiReady === "function") host.onUiReady();
    } catch (_) {}
  }

  function checkRootMounted() {
    var root = document.getElementById("root");
    if (!root || !root.childNodes || root.childNodes.length === 0) return false;
    requestAnimationFrame(function () {
      requestAnimationFrame(signalReady);
    });
    return true;
  }

  // 8. Bi-directional theme sync (Qwen Dark / Light + Pure Black OLED)
  var lastVisual = "";
  function syncTheme() {
    var host = getHost();
    if (!host || !document.documentElement) return;
    try {
      applyOledStyle();
      var html = document.documentElement;
      var shellRoot = document.querySelector("[data-web-shell-root]");
      var isLight = html.classList.contains("theme-light")
        || (shellRoot && !shellRoot.classList.contains("dark") && !html.classList.contains("theme-dark"));
      var isDark = !isLight && (
        html.classList.contains("theme-dark")
        || html.classList.contains("dark")
        || (shellRoot && shellRoot.classList.contains("dark"))
        || window.__QW_HOST_THEME__ === "dark"
      );
      var visual = isDark ? (isOledEnabled() ? "oled" : "dark") : "light";
      if (visual !== lastVisual && typeof host.onVisualThemeChanged === "function") {
        lastVisual = visual;
        host.onVisualThemeChanged(visual);
      }
    } catch (_) {}
  }

  // 9. Background-resume recovery if daemon restarted while suspended
  var lastHiddenAt = 0;
  document.addEventListener("visibilitychange", function () {
    if (document.visibilityState === "hidden") {
      lastHiddenAt = Date.now();
      return;
    }
    if (lastHiddenAt && Date.now() - lastHiddenAt > 15000) {
      var headers = {};
      if (SERVER_TOKEN) headers["Authorization"] = "Bearer " + SERVER_TOKEN;
      fetch("/health?deep=true", { cache: "no-store", headers: headers })
        .then(function (r) {
          if (r.status === 401) {
            window.location.reload();
          }
        })
        .catch(function () {});
    }
  });
  window.addEventListener("qw:host-theme", syncTheme);

  // 10. Lifecycle observers
  var domSyncTimer = null;
  var bootMountObs = null;

  function scheduleDomSync() {
    if (domSyncTimer || document.visibilityState === "hidden") return;
    domSyncTimer = setTimeout(function () {
      domSyncTimer = null;
      if (!uiSignaled && checkRootMounted() && bootMountObs) {
        try { bootMountObs.disconnect(); } catch (_) {}
        bootMountObs = null;
      }
      syncTheme();
      syncRtlAndBidi();
    }, 180);
  }

  function startObservers() {
    injectMobileCss();
    updateVisualViewport();
    syncTheme();
    syncRtlAndBidi();
    var alreadyMounted = checkRootMounted();

    if (!alreadyMounted && typeof MutationObserver === "function") {
      var rootEl = document.getElementById("root") || document.documentElement;
      bootMountObs = new MutationObserver(scheduleDomSync);
      bootMountObs.observe(rootEl, { childList: true, subtree: true });
    }
    if (typeof MutationObserver === "function" && document.documentElement) {
      var themeObs = new MutationObserver(function () {
        syncTheme();
        syncRtlAndBidi();
      });
      themeObs.observe(document.documentElement, {
        attributes: true,
        attributeFilter: ["class", "style", "dir"]
      });
    }
    setTimeout(signalReady, 6000);
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", startObservers, { once: true });
  } else {
    startObservers();
  }
})();
