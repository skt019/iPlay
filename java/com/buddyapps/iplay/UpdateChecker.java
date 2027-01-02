package com.buddyapps.iplay;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.UiModeManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Checks GitHub Releases (skt019/iPlay) directly for newer APK packages,
 * prompts the user with an optional Update popup, and downloads & installs the APK.
 */
public final class UpdateChecker {
    public static final String GITHUB_OWNER = "skt019";
    public static final String GITHUB_REPO = "iPlay";
    public static final String RELEASES_URL = "https://github.com/" + GITHUB_OWNER + "/" + GITHUB_REPO + "/releases";
    private static final String LATEST_API_URL =
            "https://api.github.com/repos/" + GITHUB_OWNER + "/" + GITHUB_REPO + "/releases/latest";

    private static final long POST_INSTALL_GRACE_MS = 24L * 60L * 60L * 1000L;
    private static final long AUTO_CHECK_COOLDOWN_MS = 24L * 60L * 60L * 1000L;
    private static boolean checkedThisSession = false;

    private UpdateChecker() {}

    public static final class ReleaseInfo {
        public String tagName;
        public String versionName;
        public String notes;
        public String htmlUrl;
        public String apkUrl;
        public String apkName;
        public boolean isTvBuild;
        public long sizeBytes;
    }

    public static String getInstalledEdition(Context ctx) {
        if (ctx != null) {
            try {
                String ed = ctx.getString(R.string.iplay_edition);
                if (ed != null) {
                    ed = ed.trim().toLowerCase(java.util.Locale.US);
                    if ("tv".equals(ed) || "pro".equals(ed)) return ed;
                }
            } catch (Throwable ignored) {}
        }
        return isTvHardware(ctx) ? "tv" : "pro";
    }

    public static String getEditionName(Context ctx) {
        return isTvDevice(ctx) ? "iPlay TV" : "iPlay Pro";
    }

    private static boolean isTvHardware(Context ctx) {
        if (ctx == null) return false;
        try {
            UiModeManager umm = (UiModeManager) ctx.getSystemService(Context.UI_MODE_SERVICE);
            if (umm != null && umm.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION) {
                return true;
            }
        } catch (Throwable ignored) {}
        try {
            PackageManager pm = ctx.getPackageManager();
            if (pm != null && pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
                    && !pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)) {
                return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    public static boolean isTvDevice(Context ctx) {
        return "tv".equals(getInstalledEdition(ctx));
    }

    public static void autoCheckOnLaunch(Activity activity) {
        if (checkedThisSession || activity == null) return;
        checkedThisSession = true;
        SettingsStore settings = new SettingsStore(activity);
        if (!settings.isAutoUpdateEnabled()) return;

        long now = System.currentTimeMillis();
        long installRefMs = settings.getFirstLaunchTimestamp(now);
        try {
            PackageInfo pi = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
            if (pi != null) {
                installRefMs = Math.max(installRefMs, Math.max(pi.firstInstallTime, pi.lastUpdateTime));
            }
        } catch (Throwable ignored) {}

        // Never prompt or check for updates immediately after installation/update.
        if (now - installRefMs < POST_INSTALL_GRACE_MS) return;
        if (now - settings.getLastAutoUpdateCheckMs() < AUTO_CHECK_COOLDOWN_MS) return;

        checkForUpdates(activity, false);
    }

    public static void checkForUpdates(final Activity activity, final boolean manual) {
        if (activity == null) return;
        final java.lang.ref.WeakReference<Activity> actRef = new java.lang.ref.WeakReference<>(activity);
        final Context appCtx = activity.getApplicationContext();
        final Handler handler = new Handler(Looper.getMainLooper());
        final boolean isTv = isTvDevice(activity);
        if (manual) {
            Toast.makeText(activity,
                    "Checking GitHub for " + (isTv ? "iPlay TV" : "iPlay Pro") + " updates…",
                    Toast.LENGTH_SHORT).show();
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String localVer = getInstalledVersionName(appCtx);
                final ReleaseInfo latest = fetchLatestRelease(isTv);
                if (latest != null) {
                    new SettingsStore(appCtx).setLastAutoUpdateCheckMs(System.currentTimeMillis());
                }
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        Activity act = actRef.get();
                        if (act == null || act.isFinishing() || act.isDestroyed()) return;
                        if (latest == null) {
                            if (manual) {
                                Toast.makeText(act,
                                        "Could not reach GitHub right now", Toast.LENGTH_SHORT).show();
                            }
                            return;
                        }
                        if (compareVersions(latest.versionName, localVer) > 0) {
                            if (latest.apkUrl != null && !latest.apkUrl.isEmpty()) {
                                showUpdateDialog(act, localVer, latest);
                            } else if (manual) {
                                Toast.makeText(act,
                                        "Update v" + latest.versionName + " found — APK for this edition not uploaded yet.",
                                        Toast.LENGTH_LONG).show();
                            }
                        } else if (manual) {
                            Toast.makeText(act,
                                    getEditionName(act) + " v" + localVer + " is already up to date!",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }
        }, "iPlayUpdateCheck").start();
    }

    public static String getInstalledVersionName(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            if (pi != null && pi.versionName != null && !pi.versionName.isEmpty()) {
                return pi.versionName;
            }
        } catch (Throwable ignored) {}
        return "12.0.0";
    }

    public static String getInstalledVersionName(Activity activity) {
        return getInstalledVersionName((Context) activity);
    }

    private static ReleaseInfo fetchLatestRelease(boolean isTv) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(LATEST_API_URL);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "iPlay-Android");
            int code = conn.getResponseCode();
            if (code != 200) return null;

            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line);
                    if (sb.length() > 512 * 1024) break;
                }
            }

            JSONObject obj = new JSONObject(sb.toString());
            if (obj.optBoolean("draft", false)) return null;

            ReleaseInfo info = new ReleaseInfo();
            info.tagName = obj.optString("tag_name", "");
            info.versionName = cleanVersion(info.tagName);
            info.notes = obj.optString("body", "").trim();
            if (info.notes.isEmpty()) {
                info.notes = "A new iPlay update is ready to download from GitHub.";
            }
            info.htmlUrl = obj.optString("html_url", RELEASES_URL);
            info.isTvBuild = isTv;

            String mobileUrl = null;
            String mobileName = null;
            long mobileSize = 0L;
            String tvUrl = null;
            String tvName = null;
            long tvSize = 0L;

            JSONArray assets = obj.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.optJSONObject(i);
                    if (a == null) continue;
                    String name = a.optString("name", "");
                    String lower = name.toLowerCase(java.util.Locale.US);
                    String dl = a.optString("browser_download_url", "");
                    if (!lower.endsWith(".apk") || lower.contains("lite") || !dl.startsWith("https://")) continue;
                    long sz = a.optLong("size", 0L);
                    boolean looksTv = lower.contains("-tv") || lower.contains("_tv")
                            || lower.contains(".tv") || lower.contains("iplaytv");
                    if (looksTv) {
                        if (tvUrl == null) {
                            tvUrl = dl;
                            tvName = name;
                            tvSize = sz;
                        }
                    } else {
                        if (mobileUrl == null) {
                            mobileUrl = dl;
                            mobileName = name;
                            mobileSize = sz;
                        }
                    }
                }
            }
            if (isTv) {
                info.apkUrl = tvUrl;
                info.apkName = tvName;
                info.sizeBytes = tvSize;
            } else {
                info.apkUrl = mobileUrl;
                info.apkName = mobileName;
                info.sizeBytes = mobileSize;
            }
            return info;
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String cleanVersion(String tag) {
        if (tag == null) return "0";
        String s = tag.trim();
        while (s.startsWith("v") || s.startsWith("V") || s.startsWith(".")) {
            s = s.substring(1).trim();
        }
        return s.isEmpty() ? "0" : s;
    }

    /** Compares dotted/numeric version strings (e.g. "3.7" vs "3.10" -> < 0, "11.6-beta" < "11.6"). */
    public static int compareVersions(String remote, String local) {
        String rc = cleanVersion(remote);
        String lc = cleanVersion(local);
        int rDash = rc.indexOf('-');
        int lDash = lc.indexOf('-');
        String rCore = rDash >= 0 ? rc.substring(0, rDash) : rc;
        String lCore = lDash >= 0 ? lc.substring(0, lDash) : lc;
        String[] rp = rCore.split("[^0-9]+");
        String[] lp = lCore.split("[^0-9]+");
        int len = Math.max(rp.length, lp.length);
        for (int i = 0; i < len; i++) {
            long rv = parsePart(i < rp.length ? rp[i] : "0");
            long lv = parsePart(i < lp.length ? lp[i] : "0");
            if (rv != lv) return Long.compare(rv, lv);
        }
        boolean rPre = rDash >= 0;
        boolean lPre = lDash >= 0;
        if (rPre != lPre) return rPre ? -1 : 1;
        return 0;
    }

    private static long parsePart(String p) {
        if (p == null || p.isEmpty()) return 0L;
        try { return Long.parseLong(p); } catch (Throwable ignored) { return 0L; }
    }

    private static void showUpdateDialog(final Activity activity, String localVer, final ReleaseInfo info) {
        UiHelper.applyTheme(activity);

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(UiHelper.borderedRectPx(
                activity, UiHelper.BG_MODAL, UiHelper.ACCENT_DIM, 1, 18));
        int pad = UiHelper.dp(activity, 18);
        card.setPadding(pad, pad, pad, pad);

        TextView badge = UiHelper.makeBadge(activity, "GITHUB UPDATE", UiHelper.ACCENT_DIM, UiHelper.ACCENT);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bLp.bottomMargin = UiHelper.dp(activity, 8);
        badge.setLayoutParams(bLp);
        card.addView(badge);

        LinearLayout hdrRow = new LinearLayout(activity);
        hdrRow.setOrientation(LinearLayout.HORIZONTAL);
        hdrRow.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.ImageView logoIv = UiHelper.makeAppLogoView(activity, 30);
        LinearLayout.LayoutParams lgLp = (LinearLayout.LayoutParams) logoIv.getLayoutParams();
        lgLp.rightMargin = UiHelper.dp(activity, 10);
        logoIv.setLayoutParams(lgLp);
        hdrRow.addView(logoIv);

        TextView hdr = new TextView(activity);
        hdr.setText((info.isTvBuild ? "iPlay TV v" : "iPlay Pro v") + info.versionName + " Available");
        hdr.setTextColor(UiHelper.TEXT_PRIMARY);
        hdr.setTextSize(17);
        hdr.setTypeface(null, Typeface.BOLD);
        hdrRow.addView(hdr);
        card.addView(hdrRow);

        String sizeStr = info.sizeBytes > 0
                ? String.format("%.1f MB", info.sizeBytes / (1024f * 1024f))
                : "GitHub APK";
        String editionLabel = info.isTvBuild ? "iPlay TV APK" : "iPlay Pro APK";
        String apkFile = (info.apkName != null && !info.apkName.isEmpty()) ? (" (" + info.apkName + ")") : "";
        TextView sub = new TextView(activity);
        sub.setText("Installed: v" + localVer + "  •  " + editionLabel + apkFile + ": " + sizeStr
                + "\nTip: If Android reports a signature conflict, uninstall the older build signed with a different key first.");
        sub.setTextColor(UiHelper.TEXT_SECONDARY);
        sub.setTextSize(12);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = UiHelper.dp(activity, 4);
        subLp.bottomMargin = UiHelper.dp(activity, 10);
        sub.setLayoutParams(subLp);
        card.addView(sub);

        ScrollView sv = new ScrollView(activity);
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(activity, 140));
        svLp.bottomMargin = UiHelper.dp(activity, 14);
        sv.setLayoutParams(svLp);

        TextView notesTv = new TextView(activity);
        notesTv.setText(info.notes);
        notesTv.setTextColor(UiHelper.TEXT_PRIMARY);
        notesTv.setTextSize(12.5f);
        notesTv.setLineSpacing(UiHelper.dp(activity, 3), 1f);
        sv.addView(notesTv);
        card.addView(sv);

        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);

        final AlertDialog dlg = new AlertDialog.Builder(activity).setView(card).create();

        TextView laterBtn = new TextView(activity);
        laterBtn.setText("Not Now");
        laterBtn.setTextSize(13.5f);
        laterBtn.setTypeface(null, Typeface.BOLD);
        laterBtn.setGravity(Gravity.CENTER);
        laterBtn.setTextColor(UiHelper.TEXT_SECONDARY);
        laterBtn.setBackground(UiHelper.borderedRectPx(
                activity, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 12));
        laterBtn.setPadding(UiHelper.dp(activity, 12), UiHelper.dp(activity, 11),
                UiHelper.dp(activity, 12), UiHelper.dp(activity, 11));
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lLp.rightMargin = UiHelper.dp(activity, 8);
        laterBtn.setLayoutParams(lLp);
        laterBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
        btnRow.addView(laterBtn);

        TextView updateBtn = new TextView(activity);
        updateBtn.setText("Download Update");
        updateBtn.setTextSize(13.5f);
        updateBtn.setTypeface(null, Typeface.BOLD);
        updateBtn.setGravity(Gravity.CENTER);
        updateBtn.setTextColor(UiHelper.isLightTheme(activity) ? Color.WHITE : UiHelper.BG_DARK);
        updateBtn.setBackground(UiHelper.roundRectPx(activity, UiHelper.ACCENT, 12));
        updateBtn.setPadding(UiHelper.dp(activity, 12), UiHelper.dp(activity, 11),
                UiHelper.dp(activity, 12), UiHelper.dp(activity, 11));
        updateBtn.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        updateBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dlg.dismiss();
                downloadAndInstallApk(activity, info);
            }
        });
        btnRow.addView(updateBtn);
        card.addView(btnRow);

        dlg.show();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
    }

    private static void downloadAndInstallApk(final Activity activity, final ReleaseInfo info) {
        // Play-Store-friendly update flow: iPlay no longer requests REQUEST_INSTALL_PACKAGES
        // or installs APKs itself (that is what triggered the repeated "install unknown
        // apps / Play Protect" prompts). The browser or Obtainium handles the download and
        // Android shows its normal one-time confirmation for a sideloaded APK.
        if (info.apkUrl == null || info.apkUrl.isEmpty()) {
            Toast.makeText(activity,
                    "Matching " + (info.isTvBuild ? "iPlay TV" : "iPlay Pro")
                            + " APK not available in this release yet.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(activity,
                "Downloading " + (info.isTvBuild ? "iPlay TV v" : "iPlay Pro v") + info.versionName
                        + (info.apkName != null && !info.apkName.isEmpty() ? " (" + info.apkName + ")" : "") + "…",
                Toast.LENGTH_SHORT).show();
        openInBrowser(activity, info.apkUrl);
    }

    private static void openInBrowser(Activity activity, String url) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Throwable ignored) {}
    }
}
