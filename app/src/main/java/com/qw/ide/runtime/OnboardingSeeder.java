package com.qw.ide.runtime;

import android.content.Context;
import android.os.Environment;
import android.util.Log;

import com.qw.ide.util.AtomicFileWriter;
import com.qw.ide.util.IoUtil;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Seeds Qwen Code Android user configuration on launch:
 *  - ~/AGENTS.md, ~/.qwen/QWEN.md, & /storage/emulated/0/Documents/Qwen/QWEN.md
 *  - ~/.qwen/settings.json (merges Android-safe sandbox=false defaults non-destructively)
 *  - ~/.qwen/skills/{android-environment,docx,pdf,pdf-reading,pptx,xlsx,frontend-design,draft-design-system}
 *  - ~/.qwen/{agents,rules,plugins-hub}
 *  - Convenience symlinks in $HOME (~/Storage -> /storage/emulated/0, ~/Documents, ~/Projects)
 *  - ~/.gitconfig (safe.directory = *)
 */
public final class OnboardingSeeder {

    private static final String TAG = "OnboardingSeeder";

    private OnboardingSeeder() {
    }

    public static void seed(Context context, File qwenDir, File projectsDir, int port, String csrfToken) {
        try {
            File filesDir = context.getFilesDir();
            mkdirsQuiet(qwenDir);
            mkdirsQuiet(projectsDir);
            mkdirsQuiet(new File(qwenDir, "skills"));
            mkdirsQuiet(new File(qwenDir, "agents"));
            mkdirsQuiet(new File(qwenDir, "rules"));
            mkdirsQuiet(new File(qwenDir, "plugins-hub"));
            mkdirsQuiet(new File(filesDir, ".agents"));

            seedBundledAgentsMd(context, new File(filesDir, "AGENTS.md"));
            seedBundledAgentsMd(context, new File(qwenDir, "QWEN.md"));
            ensureAndroidQwenSettings(new File(qwenDir, "settings.json"));

            try {
                File extRoot = Environment.getExternalStorageDirectory();
                File defaultWs = new File(extRoot, "Documents/Qwen");
                if ((defaultWs.isDirectory() || defaultWs.mkdirs()) && defaultWs.canWrite()) {
                    File wsQwenMd = new File(defaultWs, "QWEN.md");
                    if (!wsQwenMd.isFile()) {
                        seedBundledAgentsMd(context, wsQwenMd);
                    }
                }
                ensureStorageSymlink(new File(filesDir, "Storage"), extRoot);
                ensureStorageSymlink(new File(filesDir, "Documents"), new File(extRoot, "Documents"));
                ensureStorageSymlink(new File(filesDir, "Projects"), defaultWs);
            } catch (Throwable ignored) {
            }

            seedOfficialBundledSkills(filesDir, new File(qwenDir, "skills"));
            ensureGitSafeDirectory(filesDir);
        } catch (Exception e) {
            Log.w(TAG, "OnboardingSeeder notice: " + e.getMessage());
        }
    }

    private static void ensureAndroidQwenSettings(File settingsFile) {
        try {
            JSONObject doc = new JSONObject();
            if (settingsFile.isFile() && settingsFile.length() > 0) {
                try (FileInputStream fis = new FileInputStream(settingsFile)) {
                    String raw = IoUtil.readAll(fis, "UTF-8").trim();
                    if (!raw.isEmpty()) {
                        doc = new JSONObject(raw);
                    }
                } catch (Exception ignored) {
                    doc = new JSONObject();
                }
            }
            boolean changed = false;
            JSONObject tools = doc.optJSONObject("tools");
            if (tools == null) {
                tools = new JSONObject();
                doc.put("tools", tools);
                changed = true;
            }
            if (!tools.has("sandbox")) {
                tools.put("sandbox", false);
                changed = true;
            }
            if (!doc.has("privacy")) {
                JSONObject privacy = new JSONObject();
                privacy.put("usageStatisticsEnabled", false);
                doc.put("privacy", privacy);
                changed = true;
            }
            if (!settingsFile.isFile() || changed) {
                AtomicFileWriter.writeText(settingsFile, doc.toString(2) + "\n");
            }
        } catch (Exception e) {
            Log.w(TAG, "cannot seed ~/.qwen/settings.json: " + e.getMessage());
        }
    }

    private static void ensureStorageSymlink(File link, File target) {
        try {
            if (target != null && !link.exists()) {
                android.system.Os.symlink(target.getAbsolutePath(), link.getAbsolutePath());
            }
        } catch (Throwable ignored) {
        }
    }

    private static void seedBundledAgentsMd(Context ctx, File dst) {
        try (InputStream in = ctx.getAssets().open(RuntimePaths.SEED_ASSET + "/AGENTS.md")) {
            String raw = IoUtil.readAll(in, "UTF-8");
            String pkg = ctx.getPackageName();
            if (!"com.qw.ide".equals(pkg)) {
                raw = raw.replace("com.qw.ide", pkg);
            }
            if (!dst.isFile() || dst.length() == 0) {
                AtomicFileWriter.writeText(dst, raw);
            }
        } catch (Exception e) {
            Log.w(TAG, "cannot seed AGENTS.md: " + e.getMessage());
        }
    }

    private static void seedOfficialBundledSkills(File filesDir, File skillsDstDir) {
        File bundledRoot = new File(filesDir, "runtime/bundled-skills");
        if (!bundledRoot.isDirectory()) {
            return;
        }
        File[] children = bundledRoot.listFiles();
        if (children == null) {
            return;
        }
        for (File skillDir : children) {
            if (!skillDir.isDirectory()) continue;
            File dst = new File(skillsDstDir, skillDir.getName());
            if (!dst.exists()) {
                copyRecursiveQuiet(skillDir, dst);
            }
        }
    }

    private static void copyRecursiveQuiet(File src, File dst) {
        if (src.isDirectory()) {
            mkdirsQuiet(dst);
            File[] items = src.listFiles();
            if (items != null) {
                for (File it : items) {
                    copyRecursiveQuiet(it, new File(dst, it.getName()));
                }
            }
        } else if (src.isFile()) {
            try (FileInputStream in = new FileInputStream(src);
                 FileOutputStream out = new FileOutputStream(dst)) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
            } catch (Exception ignored) {
            }
        }
    }

    private static void ensureGitSafeDirectory(File filesDir) {
        try {
            File gitconfig = new File(filesDir, ".gitconfig");
            if (!gitconfig.isFile()) {
                AtomicFileWriter.writeText(gitconfig, "[safe]\n\tdirectory = *\n");
            } else {
                try (FileInputStream fis = new FileInputStream(gitconfig)) {
                    String txt = IoUtil.readAll(fis, "UTF-8");
                    if (!txt.contains("directory = *")) {
                        AtomicFileWriter.writeText(gitconfig, txt + "\n[safe]\n\tdirectory = *\n");
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void mkdirsQuiet(File d) {
        if (d != null && !d.isDirectory()) {
            d.mkdirs();
        }
    }
}
