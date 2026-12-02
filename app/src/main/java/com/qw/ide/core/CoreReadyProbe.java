package com.qw.ide.core;

import android.util.Log;

import com.qw.ide.util.IoUtil;
import com.qw.ide.util.ProcessUtils;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Probes Qwen Code's loopback daemon (`qwen serve --require-auth`):
 *  1. Waits for `GET http://127.0.0.1:<port>/health?deep=true` with `Authorization: Bearer <token>`
 *     to return HTTP 200 and `"status":"ok"` (ensuring the deferred Web Shell & runtime are mounted).
 *  2. Pre-fetches the root HTML (`GET /`) so WebView first paint has zero extra round-trip latency.
 */
public final class CoreReadyProbe {

    private static final String TAG = "CoreReadyProbe";
    public static final long READY_TIMEOUT_MS = 60_000L;

    private CoreReadyProbe() {
    }

    public static boolean probeOnce(int port, String token) {
        String baseUrl = CoreRuntimeState.launchUrl;
        if (baseUrl == null || baseUrl.isEmpty()) {
            synchronized (CoreRuntimeState.LAUNCH_URL_LOCK) {
                baseUrl = CoreRuntimeState.launchUrl;
                if (baseUrl == null || baseUrl.isEmpty()) {
                    try {
                        CoreRuntimeState.LAUNCH_URL_LOCK.wait(120);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return false;
                    }
                    baseUrl = CoreRuntimeState.launchUrl;
                }
            }
            if (baseUrl == null || baseUrl.isEmpty()) {
                baseUrl = "http://127.0.0.1:" + port;
            }
        }
        while (baseUrl.endsWith("/")) {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }

        // Step 1: Deep health probe (stays 503 until the real runtime + Web Shell are mounted)
        HttpURLConnection healthConn = null;
        boolean healthy = false;
        try {
            healthConn = (HttpURLConnection) new URL(baseUrl + "/health?deep=true").openConnection();
            healthConn.setInstanceFollowRedirects(false);
            healthConn.setRequestMethod("GET");
            healthConn.setConnectTimeout(1500);
            healthConn.setReadTimeout(2500);
            healthConn.setRequestProperty("Accept", "application/json");
            if (token != null && !token.isEmpty()) {
                healthConn.setRequestProperty("Authorization", "Bearer " + token);
            }
            int status = healthConn.getResponseCode();
            if (status == 200) {
                try (InputStream in = healthConn.getInputStream()) {
                    String body = IoUtil.readAll(in, "UTF-8");
                    if (body != null && body.contains("\"status\"") && body.contains("ok")) {
                        healthy = true;
                    }
                }
            }
        } catch (Exception e) {
            Log.d(TAG, "health probe retry: " + e.getMessage());
        } finally {
            if (healthConn != null) {
                healthConn.disconnect();
            }
        }

        if (!healthy) {
            ProcessUtils.sleep(80);
            return false;
        }

        // Step 2: Pre-fetch root HTML for instant WebView load
        HttpURLConnection htmlConn = null;
        try {
            htmlConn = (HttpURLConnection) new URL(baseUrl + "/").openConnection();
            htmlConn.setInstanceFollowRedirects(false);
            htmlConn.setRequestMethod("GET");
            htmlConn.setConnectTimeout(1500);
            htmlConn.setReadTimeout(3000);
            htmlConn.setRequestProperty("Accept", "text/html,application/xhtml+xml");
            if (token != null && !token.isEmpty()) {
                htmlConn.setRequestProperty("Authorization", "Bearer " + token);
            }
            if (htmlConn.getResponseCode() == 200) {
                String ct = htmlConn.getContentType();
                if (ct != null && ct.toLowerCase().contains("text/html")) {
                    try (InputStream in = htmlConn.getInputStream()) {
                        String html = IoUtil.readAll(in, "UTF-8");
                        if (html != null && !html.isEmpty()) {
                            CoreRuntimeState.setCachedInitialHtml(html);
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (htmlConn != null) {
                htmlConn.disconnect();
            }
        }

        return true;
    }

    public static void warmDefaultWorkspace(int port, String token, File workspaceDir) {
        if (workspaceDir != null && !workspaceDir.isDirectory()) {
            workspaceDir.mkdirs();
        }
    }

    public static String mintSessionToken(int port, String token) {
        return token;
    }
}
