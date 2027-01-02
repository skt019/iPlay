package com.buddyapps.iplay;

import android.Manifest;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * iPlay Library Hub:
 * - Recent (All Recent, Downloads, 7 Days, Today)
 * - Folders (All video folders on phone)
 * - Music (All songs/audio on phone, recent audio downloads, audio folders)
 * - Playlists (Supports both videos & music)
 * - All Videos
 * - Top bar 3-dot menu with Settings (⚙), Dolby Atmos Studio, Theme, Rescan
 */
public class MainActivity extends Activity {
    private static final int REQ_MEDIA_PERM = 2001;
    private static final int REQ_DELETE_MEDIA = 2002;
    private static final int REQ_HIDE_TO_PRIVATE = 2003;
    private static final int REQ_PICK_VIDEO_FILE = 2004;
    private static final int REQ_PICK_SAF_FOLDER = 2005;
    private static final int REQ_VOICE_CONTROL = 2006;
    private static final int REQ_IMPORT_IPTV_FILE = 2007;

    private static final int TAB_RECENT = 0;
    private static final int TAB_FOLDERS = 1;
    private static final int TAB_MUSIC = 2;
    private static final int TAB_PLAYLISTS = 3;
    private static final int TAB_IPTV = 4;
    private static final int TAB_ALL = 5;
    private static final int TAB_RADIO = 6;

    private static final int RECENT_ALL = 0;
    private static final int RECENT_DOWNLOADS = 1;
    private static final int RECENT_7D = 2;
    private static final int RECENT_TODAY = 3;

    private static final int MUSIC_ALL = 0;
    private static final int MUSIC_ARTISTS = 1;
    private static final int MUSIC_ALBUMS = 2;
    private static final int MUSIC_RECENT = 3;
    private static final int MUSIC_DOWNLOADS = 4;
    private static final int MUSIC_FOLDERS = 5;
    private static final int MUSIC_FAVS = 6;

    private static final int FOLDER_SORT_RECENT = 0;
    private static final int FOLDER_SORT_NAME = 1;
    private static final int FOLDER_SORT_COUNT = 2;

    private static final int VIDEO_SORT_NEWEST = 0;
    private static final int VIDEO_SORT_NAME = 1;
    private static final int VIDEO_SORT_SIZE = 2;
    private static final int VIDEO_SORT_DURATION = 3;

    private static final int FAV_FILTER_VIDEO = 0;
    private static final int FAV_FILTER_MUSIC = 1;

    private DolbyAudioEngine atmosEngine;
    private PlaylistStore playlistStore;
    private PrivateVaultStore privateVault;
    private IptvStore iptvStore;
    private EpgStore epgStore;
    private RadioStore radioStore;
    private SettingsStore settings;
    private String iptvCategoryFilter = "All";
    private boolean iptvFavOnly = false;
    private boolean iptvAutoSyncedOnce = false;
    private int iptvViewMode = 1; // 0=Categories, 1=Live Grid (MovieBox-Tv style), 2=TV Guide
    private String iptvInlineSearch = "";
    private final List<IptvStore.Channel> iptvCountryChannels = new ArrayList<>();
    private String iptvLoadedCountryCode = "";
    private boolean iptvCountryLoading = false;
    private String iptvCountryError = null;
    private static final int MB_OBSIDIAN_CARD = 0xFF16161C;
    private static final int MB_OBSIDIAN_WELL = 0xFF0B0B0F;
    private static final int MB_CINEMATIC_RED = 0xFFE50914;
    private static final int MB_TEXT_SEC = 0xFFA0A0B0;
    private int epgDayOffset = 0;
    private boolean epgLiveOnly = false;
    private boolean epgSyncing = false;
    private String radioCategory = "📍 Local";
    private String radioCountryCode = "";
    private String radioCountryName = "World";
    private String radioFallbackNote = "";
    private int radioSearchToken = 0;
    private boolean radioLoading = false;
    private String radioLastFetchedKey = "";
    private final List<RadioStore.Station> radioStations = new ArrayList<>();
    private volatile boolean metaRefreshScheduled = false;
    private final Runnable metaRefreshExecRunnable = new Runnable() {
        @Override public void run() {
            metaRefreshScheduled = false;
            if (!isFinishing() && !isDestroyed() && listAdapter != null) {
                refreshVisibleThumbnailsOnly();
            }
        }
    };
    private final Runnable throttledMetaRefreshRunnable = new Runnable() {
        @Override public void run() {
            if (metaRefreshScheduled) return;
            metaRefreshScheduled = true;
            mainHandler.postDelayed(metaRefreshExecRunnable, 220L);
        }
    };
    private final List<Integer> tabHistory = new ArrayList<>();
    private long lastBackExitTapMs = 0L;
    private MediaRepository.LibraryData library = new MediaRepository.LibraryData();

    private final ExecutorService bgExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService netExecutor = Executors.newFixedThreadPool(2);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile Map<String, EpgStore.Program> epgLiveSnapshot = Collections.emptyMap();

    private int activeTab = TAB_RECENT;
    private int recentFilter = RECENT_ALL;
    private int musicFilter = MUSIC_ALL;
    private int folderSort = FOLDER_SORT_RECENT;
    private int allSort = VIDEO_SORT_NEWEST;
    private int favFilter = FAV_FILTER_VIDEO;

    private FolderItem openedFolder = null;
    private FolderItem rootFolderNode = null;
    private FolderItem currentTreeFolder = null;
    private int folderMediaFilter = 0;
    private FolderItem openedMusicFolder = null;
    private PlaylistStore.Playlist openedPlaylist = null;
    private boolean privateUnlocked = false;
    private final List<VideoItem> pendingDeleteItems = new ArrayList<>();
    private boolean multiSelectMode = false;
    private final java.util.LinkedHashSet<String> selectedDeleteUris = new java.util.LinkedHashSet<>();
    private LinearLayout multiSelectBar;
    private TextView multiSelectCountTv;
    private TextView multiSelectAllBtn;
    private TextView multiSelectPlayBtn;
    private TextView multiSelectPlaylistBtn;
    private TextView multiSelectFavBtn;
    private TextView multiSelectDeleteBtn;
    private final List<VideoItem> pendingPrivateSrcs = new ArrayList<>();
    private final List<VideoItem> pendingPrivateVaultCopies = new ArrayList<>();
    private String searchQuery = "";
    private String appliedTheme = "";
    private String appliedLang = "";
    private boolean hasLoadedLibrary = false;
    private boolean isLibraryScanning = false;
    private boolean scanOverlayDismissed = false;
    private boolean pendingFolderRestore = false;
    private boolean lastAllFilesGranted = false;
    private boolean welcomeShownThisLaunch = false;
    private boolean welcomeFinished = false;
    private FrameLayout scanOverlay;
    private LinearLayout scanSpinnerBox;
    private TextView scanStatusTv;
    private LinearLayout scanSkeletonBox;

    private FrameLayout activityContainer;
    private FrameLayout welcomeOverlay;
    private LinearLayout rootLayout;
    private TextView subtitleTv;
    private TextView atmosPillTv;
    private ImageView musicShareTopBtn;
    private EditText searchEt;
    private TextView clearSearchTv;
    private TextView viewModeBtn;
    private TextView zoomHudTv;
    private FrameLayout contentFrame;
    private LinearLayout searchControlRow;
    private LinearLayout subHeaderBox;
    private ListView listView;
    private ScaleGestureDetector scaleDetector;
    private float pinchAccumScale = 1.0f;
    private final Runnable hideZoomHudRunnable = new Runnable() {
        @Override public void run() {
            if (zoomHudTv != null) {
                zoomHudTv.animate().alpha(0f).setDuration(220).withEndAction(new Runnable() {
                    @Override public void run() {
                        if (zoomHudTv != null) zoomHudTv.setVisibility(View.GONE);
                    }
                }).start();
            }
        }
    };
    private LinearLayout permissionBox;
    private TextView emptyTv;
    private LinearLayout miniPlayerBar;
    private ImageView miniArtIv;
    private TextView miniTitleTv;
    private TextView miniSubTv;
    private TextView miniPlayPauseBtn;
    private final LinearLayout[] navTabs = new LinearLayout[7];
    private final Nav3dIconView[] navIcons = new Nav3dIconView[7];
    private final TextView[] navLabels = new TextView[7];
    private LinearLayout navBar;
    private final List<Integer> visibleNavTabs = new ArrayList<>();
    private String bottomNavSignature = "";

    private static final int GRID_MEDIA = 0;
    private static final int GRID_FOLDER = 1;
    private static final int GRID_PLAYLIST = 2;
    private static final int GRID_IPTV_CHANNEL = 3;
    private static final int GRID_IPTV_CATEGORY = 4;
    private static final int GRID_EPG_GUIDE = 5;

    private static class GridRow {
        final int type;
        final int cols;
        final List<Object> items = new ArrayList<>();
        final List<Integer> mediaIndices = new ArrayList<>();

        GridRow(int type, int cols) {
            this.type = type;
            this.cols = cols;
        }
    }

    private final List<Object> displayRows = new ArrayList<>();
    private final List<VideoItem> cachedMediaList = new ArrayList<>();
    private final List<IptvStore.Channel> cachedChannelList = new ArrayList<>();
    private final java.util.HashMap<String, Integer> playlistCountCache = new java.util.HashMap<>();
    private LibraryAdapter listAdapter;
    private final Runnable searchDebounceRunnable = new Runnable() {
        @Override public void run() {
            rebuildVisibleRows();
            if (activeTab == TAB_RADIO && !"★ Saved".equals(radioCategory)) {
                loadRadioStationsAsync();
            }
        }
    };
    private final Runnable miniBarUpdateRunnable = new Runnable() {
        @Override public void run() { updateMiniPlayerBar(); }
    };

    // ---- Multi-frame animated video thumbnails (top-to-bottom sequential scheduler) ----
    private final List<MediaHolder> previewCandidates = new ArrayList<>();
    private MediaHolder previewActiveHolder;
    private android.widget.TextView previewBadgeTv;
    private android.graphics.Bitmap[] previewActiveFrames;
    private int previewCandidateIdx = 0;
    private int previewFrameIdx = 0;
    private int previewToken = 0;
    private final Runnable startVideoPreviewRunnable = new Runnable() {
        @Override public void run() { startVideoPreviewForVisibleCard(); }
    };
    private final Runnable previewTickRunnable = new Runnable() {
        @Override public void run() { advanceMultiFramePreview(); }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        atmosEngine = new DolbyAudioEngine(this);
        playlistStore = new PlaylistStore(this);
        privateVault = new PrivateVaultStore(this);
        iptvStore = new IptvStore(this);
        epgStore = new EpgStore(this);
        radioStore = new RadioStore(this);
        settings = new SettingsStore(this);
        folderMediaFilter = settings.getFolderMediaFilter();
        folderSort = settings.getDefaultFolderSort();
        allSort = settings.getDefaultAllVideoSort();
        radioCategory = settings.isRadioLocalFilterEnabled() ? "📍 Local" : "Top Global";
        String savedCc = settings.getLastRadioCountryCode();
        String savedCn = settings.getLastRadioCountryName();
        if (!savedCc.isEmpty()) {
            radioCountryCode = savedCc;
            radioCountryName = !savedCn.isEmpty() ? savedCn : savedCc;
        }
        int configuredStart = settings.getDefaultStartupTab();
        if (configuredStart == SettingsStore.STARTUP_TAB_LAST_OPENED) {
            activeTab = settings.getLastOpenedTab();
            pendingFolderRestore = (activeTab == TAB_FOLDERS && settings.isRestoreLastFolderOnLaunch());
        } else {
            activeTab = configuredStart;
            pendingFolderRestore = false;
        }
        refreshVisibleNavTabs();
        if (!visibleNavTabs.contains(activeTab)) activeTab = visibleNavTabs.isEmpty() ? TAB_RECENT : visibleNavTabs.get(0);
        appliedTheme = settings.getTheme();
        appliedLang = settings.getAppLanguage();
        AppLang.applyLocale(this);
        UiHelper.applyTheme(this);
        buildUi();
        UiHelper.enableFullDisplayWindow(this);
        if (hasAnyMediaPermission() || activeTab == TAB_IPTV || activeTab == TAB_RADIO) {
            permissionBox.setVisibility(View.GONE);
            listView.setVisibility(View.VISIBLE);
        }
        if (hasAnyMediaPermission()) {
            isLibraryScanning = true;
            updateScanOverlayVisibility();
            reloadLibraryAsync(false);
            // Defer secondary folder/IPTV warmups until after first frame paints for faster startup
            mainHandler.postDelayed(new Runnable() {
                @Override public void run() {
                    if (isFinishing() || isDestroyed()) return;
                    bgExecutor.execute(new Runnable() {
                        @Override public void run() {
                            MediaRepository.scanCommonFolders(MainActivity.this, new Runnable() {
                                @Override public void run() { reloadLibraryAsync(false); }
                            });
                        }
                    });
                }
            }, 520);
        }
        mainHandler.postDelayed(new Runnable() {
            @Override public void run() {
                if (!isFinishing() && !isDestroyed()) iptvStore.warmCacheAsync();
            }
        }, 380);
        if (welcomeOverlay == null) {
            onWelcomeFinished();
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && visibleNavTabs != null && !visibleNavTabs.isEmpty()) {
            // Only let DPAD_LEFT/RIGHT switch tabs when focus is directly inside the bottom navBar.
            // Never hijack DPAD navigation inside grids, folders, horizontal pill strips, search, or dialogs.
            android.view.View focus = getCurrentFocus();
            boolean inBottomNav = false;
            if (focus != null && navBar != null) {
                android.view.ViewParent p = focus.getParent();
                while (p != null) {
                    if (p == navBar) { inBottomNav = true; break; }
                    p = p.getParent();
                }
            }
            if (!inBottomNav || welcomeOverlay != null || focus instanceof EditText) {
                return super.dispatchKeyEvent(event);
            }
            int index = visibleNavTabs.indexOf(activeTab);
            if (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT) {
                if (index > 0) {
                    int nextIdx = index - 1;
                    switchTab(visibleNavTabs.get(nextIdx));
                    if (navTabs[nextIdx] != null) navTabs[nextIdx].requestFocus();
                    return true;
                }
            } else if (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_RIGHT) {
                if (index >= 0 && index + 1 < visibleNavTabs.size()) {
                    int nextIdx = index + 1;
                    switchTab(visibleNavTabs.get(nextIdx));
                    if (navTabs[nextIdx] != null) navTabs[nextIdx].requestFocus();
                    return true;
                }
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private void onWelcomeFinished() {
        if (welcomeFinished) return;
        welcomeFinished = true;
        if (isFinishing() || isDestroyed()) return;
        if (!hasAllPermissions()) {
            checkPermissionsAndLoad();
        }
        if (rootLayout != null) {
            rootLayout.post(new Runnable() {
                @Override public void run() {
                    if (isFinishing() || isDestroyed()) return;
                    checkAndShowWhatsNew(false);
                    UpdateChecker.autoCheckOnLaunch(MainActivity.this);
                }
            });
        }
    }

    private void checkAndShowWhatsNew(boolean forceShow) {
        int curCode = 32;
        String verName = "7.2";
        try {
            android.content.pm.PackageInfo pi =
                    getPackageManager().getPackageInfo(getPackageName(), 0);
            curCode = (int) pi.getLongVersionCode();
            if (pi.versionName != null) verName = pi.versionName;
        } catch (Throwable ignored) {}

        int lastSeen = settings.getLastSeenVersionCode();
        if (!forceShow && lastSeen >= curCode) return;
        settings.setLastSeenVersionCode(curCode);

        ScrollView sv = new ScrollView(this);
        sv.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_MODAL, UiHelper.ACCENT_DIM, 1, 16));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 18);
        box.setPadding(pad, pad, pad, pad);
        sv.addView(box);

        TextView badge = UiHelper.makeBadge(this, "WHAT'S NEW • v" + verName, UiHelper.ACCENT_DIM, UiHelper.ACCENT);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bLp.bottomMargin = UiHelper.dp(this, 6);
        badge.setLayoutParams(bLp);
        box.addView(badge);

        LinearLayout hdrRow = new LinearLayout(this);
        hdrRow.setOrientation(LinearLayout.HORIZONTAL);
        hdrRow.setGravity(Gravity.CENTER_VERTICAL);
        ImageView hdrLogo = UiHelper.makeAppLogoView(this, 30);
        LinearLayout.LayoutParams hlLp = (LinearLayout.LayoutParams) hdrLogo.getLayoutParams();
        hlLp.rightMargin = UiHelper.dp(this, 10);
        hdrLogo.setLayoutParams(hlLp);
        hdrRow.addView(hdrLogo);

        TextView hdr = new TextView(this);
        hdr.setText("What's New in iPlay Pro v" + verName);
        hdr.setTextColor(UiHelper.TEXT_PRIMARY);
        hdr.setTextSize(17);
        hdr.setTypeface(null, Typeface.BOLD);
        hdrRow.addView(hdr);
        box.addView(hdrRow);

        List<String> notes = loadBundledChangelogLines(verName);
        for (String line : notes) {
            TextView tv = new TextView(this);
            tv.setText(line);
            tv.setTextColor(UiHelper.TEXT_SECONDARY);
            tv.setTextSize(12.5f);
            tv.setLineSpacing(UiHelper.dp(this, 2), 1.08f);
            LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lLp.topMargin = UiHelper.dp(this, 8);
            tv.setLayoutParams(lLp);
            box.addView(tv);
        }

        final AlertDialog[] holder = new AlertDialog[1];
        Button okBtn = new Button(this);
        okBtn.setText("Continue to App");
        okBtn.setAllCaps(false);
        okBtn.setTextSize(13);
        okBtn.setTypeface(null, Typeface.BOLD);
        okBtn.setTextColor(UiHelper.isLightTheme(this) ? Color.WHITE : UiHelper.BG_DARK);
        okBtn.setBackground(UiHelper.roundRectPx(this, UiHelper.ACCENT, 12));
        LinearLayout.LayoutParams okLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 42));
        okLp.topMargin = UiHelper.dp(this, 14);
        okBtn.setLayoutParams(okLp);
        okBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        box.addView(okBtn);

        AlertDialog dlg = new AlertDialog.Builder(this).setView(sv).create();
        holder[0] = dlg;
        dlg.show();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
    }

    private List<String> loadBundledChangelogLines(String verName) {
        List<String> out = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(getAssets().open("whats_new.txt"), "UTF-8"))) {
            String line;
            while ((line = br.readLine()) != null) {
                String t = line.trim();
                if (t.isEmpty()) continue;
                if (t.matches("^v?\\d+\\.\\d+.*:$")) continue;
                if (t.startsWith("- ")) t = "• " + t.substring(2).trim();
                else if (!t.startsWith("•")) t = "• " + t;
                out.add(t);
            }
        } catch (Throwable ignored) {}
        if (out.isEmpty()) {
            out.add("• iPlay Pro v" + verName + ": DTS:X Pro-inspired virtual speaker stage, 9-mode Music Visualizer, side Brightness/Volume Gestures, Crop Fill video mode & In-Player IPTV Channel Switcher.");
        }
        return out;
    }

    @Override
    protected void onResume() {
        super.onResume();
        ThumbnailLoader.setPaused(false);
        String navSignature = settings.getBottomNavOrder().toString()
                + "|iptv=" + settings.isIptvTabVisible()
                + "|radio=" + settings.isRadioTabVisible();
        if (!navSignature.equals(bottomNavSignature)) {
            rebuildBottomNav();
        }
        if (!settings.getTheme().equals(appliedTheme) || !settings.getAppLanguage().equals(appliedLang)) {
            appliedTheme = settings.getTheme();
            appliedLang = settings.getAppLanguage();
            AppLang.applyLocale(this);
            UiHelper.applyTheme(this);
            buildUi();
        }
        if (welcomeOverlay == null && !welcomeFinished) {
            onWelcomeFinished();
        }
        refreshAtmosPill();
        refreshMusicShareBtn();
        MusicPlaybackService.setMiniBarListener(miniBarUpdateRunnable);
        com.buddyapps.iplay.sync.PartySyncController.setUiRefreshCallback(miniBarUpdateRunnable);
        updateMiniPlayerBar();
        boolean allFilesNow = MediaRepository.hasAllFilesAccess(this);
        if (allFilesNow != lastAllFilesGranted) {
            lastAllFilesGranted = allFilesNow;
            MediaRepository.markLibraryDirty();
        }
        if (hasAnyMediaPermission() && (!hasLoadedLibrary || MediaRepository.consumeLibraryDirty())) {
            reloadLibraryAsync(false);
        } else if (activeTab == TAB_PLAYLISTS) {
            reloadPlaylistState();
        } else if (activeTab == TAB_IPTV) {
            rebuildSubHeader();
            rebuildVisibleRows();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        com.buddyapps.iplay.sync.PartySyncController.setUiRefreshCallback(null);
        if (settings != null) {
            settings.setLastOpenedTab(activeTab);
            saveCurrentFolderContext();
        }
        MusicPlaybackService.setMiniBarListener(null);
        ThumbnailLoader.setPaused(true);
        stopVideoPreview("pause");
        metaRefreshScheduled = false;
        mainHandler.removeCallbacksAndMessages(null);
    }

    @Override
    protected void onStop() {
        stopVideoPreview("stop");
        super.onStop();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        ThumbnailLoader.trimMemory(level);
        IptvLogoLoader.trimMemory(level);
    }

    private String[] requiredPermissions() {
        if (Build.VERSION.SDK_INT >= 33) {
            return new String[]{
                    Manifest.permission.READ_MEDIA_VIDEO,
                    Manifest.permission.READ_MEDIA_AUDIO
            };
        }
        return new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
    }

    private boolean hasAllPermissions() {
        for (String p : requiredPermissions()) {
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) return false;
        }
        return true;
    }

    private boolean hasAnyMediaPermission() {
        for (String p : requiredPermissions()) {
            if (checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED) return true;
        }
        return false;
    }

    private void checkPermissionsAndLoad() {
        if (hasAllPermissions()) {
            permissionBox.setVisibility(View.GONE);
            listView.setVisibility(View.VISIBLE);
            reloadLibraryAsync(true);
        } else if (hasAnyMediaPermission()) {
            permissionBox.setVisibility(View.GONE);
            listView.setVisibility(View.VISIBLE);
            requestPermissions(requiredPermissions(), REQ_MEDIA_PERM);
            reloadLibraryAsync(true);
        } else {
            permissionBox.setVisibility(View.VISIBLE);
            listView.setVisibility(View.GONE);
            emptyTv.setVisibility(View.GONE);
            requestPermissions(requiredPermissions(), REQ_MEDIA_PERM);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MEDIA_PERM) {
            if (hasAnyMediaPermission()) {
                permissionBox.setVisibility(View.GONE);
                listView.setVisibility(View.VISIBLE);
                reloadLibraryAsync(true);
            } else {
                permissionBox.setVisibility(View.VISIBLE);
                listView.setVisibility(View.GONE);
                Toast.makeText(this, "Media permission is needed to load videos & music.", Toast.LENGTH_LONG).show();
            }
        }
    }

    private int tabIdForLabel(String label) {
        if ("Folders".equals(label)) return TAB_FOLDERS;
        if ("Music".equals(label)) return TAB_MUSIC;
        if ("Playlists".equals(label)) return TAB_PLAYLISTS;
        if ("IPTV".equals(label)) return TAB_IPTV;
        if ("All".equals(label)) return TAB_ALL;
        if ("Radio".equals(label)) return TAB_RADIO;
        return TAB_RECENT;
    }

    private String labelForTab(int tabId) {
        switch (tabId) {
            case TAB_FOLDERS: return "Folders";
            case TAB_MUSIC: return "Music";
            case TAB_PLAYLISTS: return "Playlists";
            case TAB_IPTV: return "IPTV";
            case TAB_ALL: return "All";
            case TAB_RADIO: return "Radio";
            default: return "Recent";
        }
    }

    private void refreshVisibleNavTabs() {
        visibleNavTabs.clear();
        for (String label : settings.getBottomNavOrder()) {
            int tabId = tabIdForLabel(label);
            if (!visibleNavTabs.contains(tabId)) visibleNavTabs.add(tabId);
        }
        if (visibleNavTabs.isEmpty()) {
            visibleNavTabs.add(TAB_RECENT);
            visibleNavTabs.add(TAB_FOLDERS);
            visibleNavTabs.add(TAB_MUSIC);
            visibleNavTabs.add(TAB_PLAYLISTS);
            visibleNavTabs.add(TAB_ALL);
            if (settings.isIptvTabVisible()) visibleNavTabs.add(TAB_IPTV);
            if (settings.isRadioTabVisible()) visibleNavTabs.add(TAB_RADIO);
        }
        bottomNavSignature = settings.getBottomNavOrder().toString()
                + "|iptv=" + settings.isIptvTabVisible()
                + "|radio=" + settings.isRadioTabVisible();
    }

    private boolean isNavTabVisible(int tabId) {
        return visibleNavTabs.contains(tabId);
    }

    private void rebuildBottomNav() {
        if (navBar == null) return;
        refreshVisibleNavTabs();
        navBar.removeAllViews();
        for (int i = 0; i < navTabs.length; i++) {
            navTabs[i] = null;
            navIcons[i] = null;
            navLabels[i] = null;
        }
        for (int pos = 0; pos < visibleNavTabs.size(); pos++) {
            final int tabId = visibleNavTabs.get(pos);
            LinearLayout tabItem = new LinearLayout(this);
            tabItem.setOrientation(LinearLayout.VERTICAL);
            tabItem.setGravity(Gravity.CENTER);
            tabItem.setPadding(UiHelper.dp(this, 2), UiHelper.dp(this, 5),
                    UiHelper.dp(this, 2), UiHelper.dp(this, 5));
            LinearLayout.LayoutParams tiLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tiLp.leftMargin = pos > 0 ? UiHelper.dp(this, 2) : 0;
            tabItem.setLayoutParams(tiLp);
            tabItem.setFocusable(true);
            tabItem.setFocusableInTouchMode(false);
            UiHelper.attachTvFocusHighlight(tabItem, 12);
            String dispLabel = AppLang.tr(this, labelForTab(tabId));
            tabItem.setContentDescription(dispLabel);
            Nav3dIconView icon = new Nav3dIconView(this, tabId);
            icon.setLayoutParams(new LinearLayout.LayoutParams(
                    UiHelper.dp(this, 28), UiHelper.dp(this, 25)));
            tabItem.addView(icon);
            TextView label = new TextView(this);
            label.setText(dispLabel);
            label.setTextSize(9.8f);
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            LinearLayout.LayoutParams lblLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lblLp.topMargin = UiHelper.dp(this, 2);
            label.setLayoutParams(lblLp);
            tabItem.addView(label);
            tabItem.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { switchTab(tabId); }
            });
            navTabs[pos] = tabItem;
            navIcons[pos] = icon;
            navLabels[pos] = label;
            navBar.addView(tabItem);
        }
        if (!visibleNavTabs.contains(activeTab)) activeTab = visibleNavTabs.isEmpty() ? TAB_RECENT : visibleNavTabs.get(0);
        refreshNavStyle();
    }

    private void buildUi() {
        if (getWindow() != null && getWindow().getDecorView() != null) {
            getWindow().getDecorView().setBackgroundColor(UiHelper.BG_DARK);
        }
        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        UiHelper.applyRootBackdrop(rootLayout, this);

        // Top App Bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        UiHelper.applyGlassDock(topBar, this, false);
        topBar.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 30),
                UiHelper.dp(this, 8), UiHelper.dp(this, 8));

        ImageView topLogoIv = UiHelper.makeAppLogoView(this, 30);
        LinearLayout.LayoutParams tlLp = (LinearLayout.LayoutParams) topLogoIv.getLayoutParams();
        tlLp.rightMargin = UiHelper.dp(this, 10);
        topLogoIv.setLayoutParams(tlLp);
        topBar.addView(topLogoIv);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout titleBadgeRow = new LinearLayout(this);
        titleBadgeRow.setOrientation(LinearLayout.HORIZONTAL);
        titleBadgeRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView appTitle = new TextView(this);
        appTitle.setText("iPlay");
        appTitle.setTextSize(18);
        appTitle.setTypeface(null, Typeface.BOLD);
        appTitle.setTextColor(UiHelper.TEXT_PRIMARY);
        titleBadgeRow.addView(appTitle);

        TextView proTag = new TextView(this);
        proTag.setText(UpdateChecker.isTvDevice(this) ? "TV" : "PRO");
        proTag.setTextSize(8.5f);
        proTag.setTypeface(null, Typeface.BOLD);
        proTag.setLetterSpacing(0.08f);
        boolean isTvUi = UpdateChecker.isTvDevice(this);
        proTag.setTextColor(isTvUi ? UiHelper.AMBER : UiHelper.TEXT_PRIMARY);
        proTag.setBackground(UiHelper.borderedRectPx(
                this,
                isTvUi ? UiHelper.withAlpha(UiHelper.AMBER, 28) : UiHelper.BG_ELEVATED,
                isTvUi ? UiHelper.withAlpha(UiHelper.AMBER, 95) : UiHelper.BORDER_SUBTLE,
                1, 6));
        proTag.setPadding(UiHelper.dp(this, 5), UiHelper.dp(this, 1), UiHelper.dp(this, 5), UiHelper.dp(this, 1));
        LinearLayout.LayoutParams ptLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ptLp.leftMargin = UiHelper.dp(this, 6);
        proTag.setLayoutParams(ptLp);
        titleBadgeRow.addView(proTag);
        titleCol.addView(titleBadgeRow);

        subtitleTv = new TextView(this);
        subtitleTv.setText("Scanning library…");
        subtitleTv.setTextSize(9.5f);
        subtitleTv.setTextColor(UiHelper.TEXT_SECONDARY);
        titleCol.addView(subtitleTv);
        topBar.addView(titleCol);

        atmosPillTv = new TextView(this);
        atmosPillTv.setTextSize(9.5f);
        atmosPillTv.setSingleLine(true);
        atmosPillTv.setTypeface(null, Typeface.BOLD);
        atmosPillTv.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 5),
                UiHelper.dp(this, 8), UiHelper.dp(this, 5));
        atmosPillTv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DolbyDialogHelper.showSoundLabDialog(MainActivity.this, atmosEngine, 0, new Runnable() {
                    @Override public void run() { refreshAtmosPill(); }
                });
            }
        });
        UiHelper.attachTvFocusHighlight(atmosPillTv, 16);
        topBar.addView(atmosPillTv);

        musicShareTopBtn = new ImageView(this);
        musicShareTopBtn.setScaleType(ImageView.ScaleType.CENTER);
        musicShareTopBtn.setContentDescription("Music Share (Party Sync up to 20 speakers)");
        LinearLayout.LayoutParams msLp = new LinearLayout.LayoutParams(
                UiHelper.dp(this, 34), UiHelper.dp(this, 34));
        msLp.leftMargin = UiHelper.dp(this, 5);
        musicShareTopBtn.setLayoutParams(msLp);
        UiHelper.attachTvFocusHighlight(musicShareTopBtn, 17);
        UiHelper.attachPressScale(musicShareTopBtn);
        musicShareTopBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (library != null && library.allMusic != null) {
                    com.buddyapps.iplay.sync.PartySyncController.seedLibrarySongs(library.allMusic);
                }
                Intent shareIntent = new Intent(MainActivity.this, com.buddyapps.iplay.sync.PartySyncActivity.class);
                shareIntent.putExtra(com.buddyapps.iplay.sync.PartySyncController.EXTRA_AUTO_SYNC, true);
                startActivity(shareIntent);
            }
        });
        refreshMusicShareBtn();
        topBar.addView(musicShareTopBtn);

        ImageView refreshBtn = new ImageView(this);
        refreshBtn.setScaleType(ImageView.ScaleType.CENTER);
        refreshBtn.setImageDrawable(UiHelper.makeRefreshDrawable(this, 15, UiHelper.TEXT_PRIMARY));
        refreshBtn.setContentDescription("Rescan videos and music");
        refreshBtn.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 17));
        LinearLayout.LayoutParams rbLp = new LinearLayout.LayoutParams(
                UiHelper.dp(this, 34), UiHelper.dp(this, 34));
        rbLp.leftMargin = UiHelper.dp(this, 5);
        refreshBtn.setLayoutParams(rbLp);
        UiHelper.attachTvFocusHighlight(refreshBtn, 17);
        UiHelper.attachPressScale(refreshBtn);
        refreshBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (hasAnyMediaPermission()) {
                    Toast.makeText(MainActivity.this, "Scanning videos & music…", Toast.LENGTH_SHORT).show();
                    reloadLibraryAsync(true);
                } else {
                    checkPermissionsAndLoad();
                }
            }
        });
        topBar.addView(refreshBtn);

        ImageView settingsTopBtn = new ImageView(this);
        settingsTopBtn.setScaleType(ImageView.ScaleType.CENTER);
        settingsTopBtn.setImageDrawable(UiHelper.makeSettingsGearDrawable(this, 18, UiHelper.TEXT_PRIMARY));
        settingsTopBtn.setContentDescription("Open settings");
        settingsTopBtn.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 17));
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                UiHelper.dp(this, 34), UiHelper.dp(this, 34));
        stLp.leftMargin = UiHelper.dp(this, 5);
        stLp.rightMargin = UiHelper.dp(this, 2);
        settingsTopBtn.setLayoutParams(stLp);
        UiHelper.attachTvFocusHighlight(settingsTopBtn, 18);
        UiHelper.attachPressScale(settingsTopBtn);
        settingsTopBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
        topBar.addView(settingsTopBtn);
        rootLayout.addView(topBar);
        rootLayout.addView(UiHelper.makeDivider(this));

        // Search bar + Top View Mode toggle (present across all tabs)
        searchControlRow = new LinearLayout(this);
        searchControlRow.setOrientation(LinearLayout.HORIZONTAL);
        searchControlRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams scrLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        int sidePad = UiHelper.dp(this, getResponsiveSideMarginDp());
        scrLp.setMargins(sidePad, UiHelper.dp(this, 8),
                sidePad, UiHelper.dp(this, 4));
        searchControlRow.setLayoutParams(scrLp);

        LinearLayout searchWrap = new LinearLayout(this);
        searchWrap.setOrientation(LinearLayout.HORIZONTAL);
        searchWrap.setGravity(Gravity.CENTER_VERTICAL);
        searchWrap.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 20));
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(
                0, UiHelper.dp(this, 38), 1f);
        searchWrap.setLayoutParams(swLp);
        searchWrap.setPadding(UiHelper.dp(this, 13), 0, UiHelper.dp(this, 10), 0);

        ImageView searchIcon = new ImageView(this);
        searchIcon.setScaleType(ImageView.ScaleType.CENTER);
        searchIcon.setImageDrawable(UiHelper.makeSearchDrawable(this, 16, UiHelper.TEXT_SECONDARY));
        LinearLayout.LayoutParams siLp = new LinearLayout.LayoutParams(
                UiHelper.dp(this, 24), UiHelper.dp(this, 24));
        siLp.rightMargin = UiHelper.dp(this, 4);
        searchIcon.setLayoutParams(siLp);
        searchWrap.addView(searchIcon);

        searchEt = new EditText(this);
        searchEt.setHint("Search videos, music, or folders…");
        searchEt.setHintTextColor(UiHelper.TEXT_SECONDARY);
        searchEt.setTextColor(UiHelper.TEXT_PRIMARY);
        searchEt.setTextSize(14);
        searchEt.setBackgroundColor(Color.TRANSPARENT);
        searchEt.setSingleLine(true);
        searchEt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        searchEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s != null ? s.toString().trim().toLowerCase() : "";
                clearSearchTv.setVisibility(searchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                mainHandler.removeCallbacks(searchDebounceRunnable);
                if (searchQuery.isEmpty()) {
                    rebuildVisibleRows();
                    if (activeTab == TAB_RADIO && !"★ Saved".equals(radioCategory)) {
                        loadRadioStationsAsync();
                    }
                } else {
                    mainHandler.postDelayed(searchDebounceRunnable, activeTab == TAB_RADIO ? 380 : 160);
                }
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        searchWrap.addView(searchEt);

        clearSearchTv = new TextView(this);
        clearSearchTv.setText("✕");
        clearSearchTv.setTextColor(UiHelper.TEXT_SECONDARY);
        clearSearchTv.setTextSize(15);
        clearSearchTv.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 4),
                UiHelper.dp(this, 4), UiHelper.dp(this, 4));
        clearSearchTv.setVisibility(View.GONE);
        clearSearchTv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { searchEt.setText(""); }
        });
        searchWrap.addView(clearSearchTv);
        searchControlRow.addView(searchWrap);

        ImageView voiceControlBtn = new ImageView(this);
        voiceControlBtn.setScaleType(ImageView.ScaleType.CENTER);
        voiceControlBtn.setImageDrawable(UiHelper.makeVoiceDrawable(this, 19, UiHelper.TEXT_PRIMARY));
        voiceControlBtn.setContentDescription("Voice search and playback commands");
        voiceControlBtn.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 19));
        LinearLayout.LayoutParams voiceLp = new LinearLayout.LayoutParams(
                UiHelper.dp(this, 38), UiHelper.dp(this, 38));
        voiceLp.leftMargin = UiHelper.dp(this, 6);
        voiceControlBtn.setLayoutParams(voiceLp);
        UiHelper.attachTvFocusHighlight(voiceControlBtn, 19);
        UiHelper.attachPressScale(voiceControlBtn);
        voiceControlBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startVoiceControl(); }
        });
        searchControlRow.addView(voiceControlBtn);

        viewModeBtn = new TextView(this);
        viewModeBtn.setTextSize(11.5f);
        viewModeBtn.setTypeface(null, Typeface.BOLD);
        viewModeBtn.setTextColor(UiHelper.TEXT_PRIMARY);
        viewModeBtn.setGravity(Gravity.CENTER);
        viewModeBtn.setSingleLine(true);
        viewModeBtn.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 19));
        viewModeBtn.setPadding(UiHelper.dp(this, 12), 0, UiHelper.dp(this, 12), 0);
        LinearLayout.LayoutParams vmLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, UiHelper.dp(this, 38));
        vmLp.leftMargin = UiHelper.dp(this, 6);
        viewModeBtn.setLayoutParams(vmLp);
        UiHelper.attachTvFocusHighlight(viewModeBtn, 19);
        UiHelper.attachPressScale(viewModeBtn);
        viewModeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showViewModeDialog(); }
        });
        searchControlRow.addView(viewModeBtn);
        refreshViewModeButton();
        rootLayout.addView(searchControlRow);

        // Dynamic sub-header
        subHeaderBox = new LinearLayout(this);
        subHeaderBox.setOrientation(LinearLayout.VERTICAL);
        subHeaderBox.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 4),
                UiHelper.dp(this, 12), UiHelper.dp(this, 6));
        rootLayout.addView(subHeaderBox);

        // Multi-Select Action Bar (Play, Add to Playlist, Favourite, All, Delete)
        multiSelectBar = new LinearLayout(this);
        multiSelectBar.setOrientation(LinearLayout.VERTICAL);
        multiSelectBar.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_ELEVATED, UiHelper.ACCENT, 1, 13));
        multiSelectBar.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 6),
                UiHelper.dp(this, 8), UiHelper.dp(this, 6));
        LinearLayout.LayoutParams msbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        msbLp.setMargins(sidePad, UiHelper.dp(this, 2), sidePad, UiHelper.dp(this, 6));
        multiSelectBar.setLayoutParams(msbLp);
        multiSelectBar.setVisibility(View.GONE);

        LinearLayout msTopRow = new LinearLayout(this);
        msTopRow.setOrientation(LinearLayout.HORIZONTAL);
        msTopRow.setGravity(Gravity.CENTER_VERTICAL);

        multiSelectCountTv = new TextView(this);
        multiSelectCountTv.setText("0 selected");
        multiSelectCountTv.setTextColor(UiHelper.TEXT_PRIMARY);
        multiSelectCountTv.setTextSize(13f);
        multiSelectCountTv.setTypeface(null, Typeface.BOLD);
        multiSelectCountTv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        msTopRow.addView(multiSelectCountTv);

        multiSelectAllBtn = UiHelper.makePill(this, "All", false);
        multiSelectAllBtn.setTextSize(11f);
        LinearLayout.LayoutParams maLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        maLp.rightMargin = UiHelper.dp(this, 6);
        multiSelectAllBtn.setLayoutParams(maLp);
        multiSelectAllBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleSelectAllMedia(); }
        });
        msTopRow.addView(multiSelectAllBtn);

        TextView closeSelBtn = UiHelper.makePill(this, "✕", false);
        closeSelBtn.setTextSize(12f);
        closeSelBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { exitMultiSelectMode(); }
        });
        msTopRow.addView(closeSelBtn);
        multiSelectBar.addView(msTopRow);

        HorizontalScrollView msActionsScroll = new HorizontalScrollView(this);
        msActionsScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams msScrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        msScrollLp.topMargin = UiHelper.dp(this, 6);
        msActionsScroll.setLayoutParams(msScrollLp);

        LinearLayout msActionsRow = new LinearLayout(this);
        msActionsRow.setOrientation(LinearLayout.HORIZONTAL);
        msActionsRow.setGravity(Gravity.CENTER_VERTICAL);

        multiSelectPlayBtn = UiHelper.makePill(this, "▶ Play", true);
        multiSelectPlayBtn.setTextSize(11f);
        LinearLayout.LayoutParams mpLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mpLp.rightMargin = UiHelper.dp(this, 6);
        multiSelectPlayBtn.setLayoutParams(mpLp);
        multiSelectPlayBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { playSelectedMedia(); }
        });
        msActionsRow.addView(multiSelectPlayBtn);

        multiSelectPlaylistBtn = UiHelper.makePill(this, "+ List", false);
        multiSelectPlaylistBtn.setTextSize(11f);
        LinearLayout.LayoutParams mplLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mplLp.rightMargin = UiHelper.dp(this, 6);
        multiSelectPlaylistBtn.setLayoutParams(mplLp);
        multiSelectPlaylistBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showAddSelectedToPlaylistDialog(); }
        });
        msActionsRow.addView(multiSelectPlaylistBtn);

        multiSelectFavBtn = UiHelper.makePill(this, "★ Fav", false);
        multiSelectFavBtn.setTextSize(11f);
        LinearLayout.LayoutParams mfLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mfLp.rightMargin = UiHelper.dp(this, 6);
        multiSelectFavBtn.setLayoutParams(mfLp);
        multiSelectFavBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { favouriteSelectedMedia(); }
        });
        msActionsRow.addView(multiSelectFavBtn);

        multiSelectDeleteBtn = new TextView(this);
        multiSelectDeleteBtn.setText("🗑 Delete");
        multiSelectDeleteBtn.setTextSize(11f);
        multiSelectDeleteBtn.setTypeface(null, Typeface.BOLD);
        multiSelectDeleteBtn.setTextColor(Color.WHITE);
        multiSelectDeleteBtn.setPadding(UiHelper.dp(this, 11), UiHelper.dp(this, 5),
                UiHelper.dp(this, 11), UiHelper.dp(this, 5));
        multiSelectDeleteBtn.setBackground(UiHelper.roundRectPx(this, Color.parseColor("#DC2626"), 14));
        LinearLayout.LayoutParams mdLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mdLp.rightMargin = UiHelper.dp(this, 4);
        multiSelectDeleteBtn.setLayoutParams(mdLp);
        multiSelectDeleteBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { confirmAndDeleteSelectedMedia(); }
        });
        msActionsRow.addView(multiSelectDeleteBtn);

        msActionsScroll.addView(msActionsRow);
        multiSelectBar.addView(msActionsScroll);
        rootLayout.addView(multiSelectBar);

        // Content Frame
        contentFrame = new FrameLayout(this);
        contentFrame.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        scaleDetector = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScaleBegin(ScaleGestureDetector detector) {
                pinchAccumScale = 1.0f;
                return true;
            }

            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                pinchAccumScale *= detector.getScaleFactor();
                int cur = getActiveTabColumns();
                if (pinchAccumScale >= 1.24f) {
                    if (cur > 1) {
                        setActiveTabColumns(cur - 1, true);
                        if (listView != null) listView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    } else {
                        showZoomHud(1);
                    }
                    pinchAccumScale = 1.0f;
                    return true;
                } else if (pinchAccumScale <= 0.80f) {
                    int maxCols = maxGridColumnsForTab(activeTab);
                    if (cur < maxCols) {
                        setActiveTabColumns(cur + 1, true);
                        if (listView != null) listView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    } else {
                        showZoomHud(maxCols);
                    }
                    pinchAccumScale = 1.0f;
                    return true;
                }
                return false;
            }
        });

        listView = new ListView(this) {
            private boolean pinchConsuming = false;
            @Override
            public boolean dispatchTouchEvent(MotionEvent ev) {
                if (scaleDetector != null) {
                    scaleDetector.onTouchEvent(ev);
                }
                int act = ev.getActionMasked();
                if (ev.getPointerCount() >= 2 || (scaleDetector != null && scaleDetector.isInProgress())) {
                    if (!pinchConsuming) {
                        pinchConsuming = true;
                        MotionEvent cancel = MotionEvent.obtain(ev);
                        cancel.setAction(MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(cancel);
                        cancel.recycle();
                    }
                    return true;
                }
                if (pinchConsuming) {
                    if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                        pinchConsuming = false;
                    }
                    return true;
                }
                return super.dispatchTouchEvent(ev);
            }
        };
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setClipToPadding(false);
        listView.setFastScrollEnabled(true);
        listView.setScrollingCacheEnabled(false);
        listView.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 4),
                UiHelper.dp(this, 10), UiHelper.dp(this, 16));
        listAdapter = new LibraryAdapter();
        listView.setAdapter(listAdapter);
        listView.setOnScrollListener(new AbsListView.OnScrollListener() {
            private boolean wasFlinging = false;
            @Override
            public void onScrollStateChanged(AbsListView view, int scrollState) {
                boolean isFling = (scrollState == SCROLL_STATE_FLING);
                ThumbnailLoader.setFlinging(isFling);
                IptvLogoLoader.setFlinging(isFling);
                if (scrollState == SCROLL_STATE_TOUCH_SCROLL || scrollState == SCROLL_STATE_FLING) {
                    stopVideoPreview("scroll");
                }
                if (scrollState == SCROLL_STATE_IDLE) {
                    refreshVisibleThumbnailsOnly();
                    scheduleVideoPreviewIfEligible();
                }
                wasFlinging = isFling;
            }
            @Override
            public void onScroll(AbsListView view, int firstVisibleItem, int visibleItemCount, int totalItemCount) {}
        });
        contentFrame.addView(listView);

        zoomHudTv = new TextView(this);
        zoomHudTv.setTextColor(Color.WHITE);
        zoomHudTv.setTextSize(14);
        zoomHudTv.setTypeface(null, Typeface.BOLD);
        zoomHudTv.setGravity(Gravity.CENTER);
        zoomHudTv.setBackground(UiHelper.makeGradientPill(
                this,
                UiHelper.withAlpha(UiHelper.BG_ELEVATED, 235),
                UiHelper.withAlpha(UiHelper.blendColor(UiHelper.BG_ELEVATED, UiHelper.ACCENT, 0.35f), 235),
                UiHelper.withAlpha(UiHelper.ACCENT, 190), 22));
        zoomHudTv.setPadding(UiHelper.dp(this, 18), UiHelper.dp(this, 10),
                UiHelper.dp(this, 18), UiHelper.dp(this, 10));
        zoomHudTv.setElevation(UiHelper.dp(this, 8));
        FrameLayout.LayoutParams zhLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        zoomHudTv.setLayoutParams(zhLp);
        zoomHudTv.setVisibility(View.GONE);
        contentFrame.addView(zoomHudTv);

        emptyTv = new TextView(this);
        emptyTv.setText("No media found");
        emptyTv.setTextColor(UiHelper.TEXT_SECONDARY);
        emptyTv.setTextSize(15);
        emptyTv.setGravity(Gravity.CENTER);
        emptyTv.setPadding(UiHelper.dp(this, 24), UiHelper.dp(this, 24),
                UiHelper.dp(this, 24), UiHelper.dp(this, 24));
        emptyTv.setVisibility(View.GONE);
        contentFrame.addView(emptyTv);

        // #53: Centered Cinema scan overlay (spinner or pulsing skeleton cards) so empty state never flashes during large scans
        scanOverlay = new FrameLayout(this);
        scanOverlay.setBackgroundColor(UiHelper.BG_DARK);
        scanOverlay.setVisibility(View.GONE);

        scanSpinnerBox = new LinearLayout(this);
        scanSpinnerBox.setOrientation(LinearLayout.VERTICAL);
        scanSpinnerBox.setGravity(Gravity.CENTER_HORIZONTAL);
        scanSpinnerBox.setPadding(UiHelper.dp(this, 28), UiHelper.dp(this, 24),
                UiHelper.dp(this, 28), UiHelper.dp(this, 24));
        scanSpinnerBox.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.withAlpha(UiHelper.BG_ELEVATED, 235), UiHelper.BORDER_SUBTLE, 1, 20));
        android.widget.ProgressBar scanPb = new android.widget.ProgressBar(this);
        scanPb.setIndeterminate(true);
        scanSpinnerBox.addView(scanPb, new LinearLayout.LayoutParams(
                UiHelper.dp(this, 42), UiHelper.dp(this, 42)));
        TextView scanTitleTv = new TextView(this);
        scanTitleTv.setText("Scanning media library…");
        scanTitleTv.setTextColor(UiHelper.TEXT_PRIMARY);
        scanTitleTv.setTextSize(15f);
        scanTitleTv.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams stTitleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stTitleLp.topMargin = UiHelper.dp(this, 14);
        scanTitleTv.setLayoutParams(stTitleLp);
        scanSpinnerBox.addView(scanTitleTv);
        scanStatusTv = new TextView(this);
        scanStatusTv.setText("Indexing folders, videos & music");
        scanStatusTv.setTextColor(UiHelper.TEXT_SECONDARY);
        scanStatusTv.setTextSize(12f);
        LinearLayout.LayoutParams ssLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ssLp.topMargin = UiHelper.dp(this, 4);
        scanStatusTv.setLayoutParams(ssLp);
        scanSpinnerBox.addView(scanStatusTv);
        TextView scanBgBtn = UiHelper.makePill(this, "Run in background", false);
        scanBgBtn.setTextSize(11f);
        LinearLayout.LayoutParams sbbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sbbLp.topMargin = UiHelper.dp(this, 14);
        scanBgBtn.setLayoutParams(sbbLp);
        scanBgBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                scanOverlayDismissed = true;
                updateScanOverlayVisibility();
            }
        });
        scanSpinnerBox.addView(scanBgBtn);
        scanOverlay.addView(scanSpinnerBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        scanSkeletonBox = new LinearLayout(this);
        scanSkeletonBox.setOrientation(LinearLayout.VERTICAL);
        scanSkeletonBox.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 12),
                UiHelper.dp(this, 12), UiHelper.dp(this, 12));
        for (int sr = 0; sr < 5; sr++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 92));
            if (sr > 0) rLp.topMargin = UiHelper.dp(this, 10);
            row.setLayoutParams(rLp);
            for (int sc = 0; sc < 2; sc++) {
                View card = new View(this);
                card.setBackground(UiHelper.borderedRectPx(
                        this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 14));
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                if (sc > 0) cLp.leftMargin = UiHelper.dp(this, 10);
                card.setLayoutParams(cLp);
                row.addView(card);
            }
            scanSkeletonBox.addView(row);
        }
        scanOverlay.addView(scanSkeletonBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        contentFrame.addView(scanOverlay);

        permissionBox = new LinearLayout(this);
        permissionBox.setOrientation(LinearLayout.VERTICAL);
        permissionBox.setGravity(Gravity.CENTER);
        permissionBox.setPadding(UiHelper.dp(this, 24), UiHelper.dp(this, 24),
                UiHelper.dp(this, 24), UiHelper.dp(this, 24));
        permissionBox.setVisibility(View.GONE);

        TextView permTitle = new TextView(this);
        permTitle.setText("Allow Video & Music Access");
        permTitle.setTextColor(UiHelper.TEXT_PRIMARY);
        permTitle.setTextSize(18);
        permTitle.setTypeface(null, Typeface.BOLD);
        permTitle.setGravity(Gravity.CENTER);
        permissionBox.addView(permTitle);

        TextView permDesc = new TextView(this);
        permDesc.setText("Grant access to show all video folders, recent downloads, music tracks, and playlists.");
        permDesc.setTextColor(UiHelper.TEXT_SECONDARY);
        permDesc.setTextSize(14);
        permDesc.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams pdLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pdLp.topMargin = UiHelper.dp(this, 8);
        pdLp.bottomMargin = UiHelper.dp(this, 16);
        permDesc.setLayoutParams(pdLp);
        permissionBox.addView(permDesc);

        Button grantBtn = new Button(this);
        grantBtn.setText("Allow Access");
        grantBtn.setAllCaps(false);
        grantBtn.setTextColor(UiHelper.isLightTheme(this) ? Color.WHITE : UiHelper.BG_DARK);
        grantBtn.setBackground(UiHelper.roundRectPx(this, UiHelper.ACCENT, 12));
        grantBtn.setPadding(UiHelper.dp(this, 20), UiHelper.dp(this, 10),
                UiHelper.dp(this, 20), UiHelper.dp(this, 10));
        grantBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { requestPermissions(requiredPermissions(), REQ_MEDIA_PERM); }
        });
        permissionBox.addView(grantBtn);
        contentFrame.addView(permissionBox);

        rootLayout.addView(contentFrame);

        // Background Music Now-Playing Floating Matte Bar (YouTube Music / Netflix style)
        miniPlayerBar = new LinearLayout(this);
        miniPlayerBar.setOrientation(LinearLayout.HORIZONTAL);
        miniPlayerBar.setGravity(Gravity.CENTER_VERTICAL);
        boolean miniLight = UiHelper.isLightTheme(this);
        miniPlayerBar.setBackground(UiHelper.borderedRectPx(
                this,
                miniLight ? Color.parseColor("#F8FFFFFF") : Color.parseColor("#F216181F"),
                UiHelper.BORDER_SUBTLE, 1, 14));
        miniPlayerBar.setElevation(UiHelper.dp(this, 6));
        LinearLayout.LayoutParams mpBarLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mpBarLp.leftMargin = UiHelper.dp(this, 10);
        mpBarLp.rightMargin = UiHelper.dp(this, 10);
        mpBarLp.bottomMargin = UiHelper.dp(this, 6);
        mpBarLp.topMargin = UiHelper.dp(this, 4);
        miniPlayerBar.setLayoutParams(mpBarLp);
        miniPlayerBar.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 7),
                UiHelper.dp(this, 8), UiHelper.dp(this, 7));
        miniPlayerBar.setVisibility(View.GONE);
        final float[] miniDrag = new float[3]; // [downX, downY, triggered]
        final int miniTouchSlop = android.view.ViewConfiguration.get(this).getScaledTouchSlop();
        miniPlayerBar.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent ev) {
                if (settings == null || !settings.isMusicVerticalGesturesEnabled()) return false;
                int a = ev.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    miniDrag[0] = ev.getRawX();
                    miniDrag[1] = ev.getRawY();
                    miniDrag[2] = 0f;
                    return false;
                } else if (a == MotionEvent.ACTION_MOVE && miniDrag[2] == 0f) {
                    float dx = Math.abs(ev.getRawX() - miniDrag[0]);
                    float dy = miniDrag[1] - ev.getRawY();
                    if (dy > Math.max(UiHelper.dp(MainActivity.this, 24), miniTouchSlop) && dy > dx * 1.25f) {
                        miniDrag[2] = 1f;
                        v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
                        v.performClick();
                        return true;
                    }
                }
                return false;
            }
        });
        miniPlayerBar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                MusicPlaybackService svc = MusicPlaybackService.getInstance();
                if (svc == null || !svc.hasQueue()) {
                    SettingsStore.AudioSessionState saved = settings != null ? settings.getSavedAudioSession() : null;
                    if (saved != null && !saved.uris.isEmpty()) {
                        MusicPlaybackService.playQueue(
                                MainActivity.this,
                                saved.uris, saved.titles, saved.artists,
                                saved.isAudio, saved.albumIds, saved.artUrls,
                                saved.currentIndex, 1.0f, saved.positionMs, true);
                    }
                }
                if (com.buddyapps.iplay.sync.PartySyncController.isSessionActive()
                        && MusicPlaybackService.getInstance() == null) {
                    startActivity(new Intent(MainActivity.this, com.buddyapps.iplay.sync.PartySyncActivity.class));
                    return;
                }
                Intent i = new Intent(MainActivity.this, PlayerActivity.class);
                i.putExtra(PlayerActivity.EXTRA_RECONNECT_SERVICE, true);
                startActivity(i);
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            }
        });

        miniArtIv = new ImageView(this);
        miniArtIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        miniArtIv.setClipToOutline(true);
        miniArtIv.setBackground(UiHelper.roundRectPx(this, UiHelper.BG_ELEVATED, 8));
        miniArtIv.setLayoutParams(new LinearLayout.LayoutParams(
                UiHelper.dp(this, 40), UiHelper.dp(this, 40)));
        miniArtIv.setImageResource(R.drawable.ic_brand_logo);
        miniPlayerBar.addView(miniArtIv);

        LinearLayout miniTextCol = new LinearLayout(this);
        miniTextCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams mtLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mtLp.leftMargin = UiHelper.dp(this, 10);
        mtLp.rightMargin = UiHelper.dp(this, 6);
        miniTextCol.setLayoutParams(mtLp);

        miniTitleTv = new TextView(this);
        miniTitleTv.setTextColor(UiHelper.TEXT_PRIMARY);
        miniTitleTv.setTextSize(13);
        miniTitleTv.setTypeface(null, Typeface.BOLD);
        miniTitleTv.setSingleLine(true);
        miniTitleTv.setEllipsize(TextUtils.TruncateAt.END);
        miniTextCol.addView(miniTitleTv);

        miniSubTv = new TextView(this);
        miniSubTv.setTextColor(UiHelper.TEXT_SECONDARY);
        miniSubTv.setTextSize(10.5f);
        miniSubTv.setSingleLine(true);
        miniSubTv.setEllipsize(TextUtils.TruncateAt.END);
        miniTextCol.addView(miniSubTv);
        miniPlayerBar.addView(miniTextCol);

        miniPlayPauseBtn = new TextView(this);
        miniPlayPauseBtn.setText("❚❚");
        miniPlayPauseBtn.setTextSize(12);
        miniPlayPauseBtn.setTypeface(null, Typeface.BOLD);
        miniPlayPauseBtn.setTextColor(miniLight ? Color.WHITE : Color.parseColor("#0A0A0D"));
        miniPlayPauseBtn.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable miniPlayBg = new android.graphics.drawable.GradientDrawable();
        miniPlayBg.setColor(miniLight ? Color.parseColor("#0F172A") : Color.parseColor("#F1F5F9"));
        miniPlayBg.setCornerRadius(UiHelper.dp(this, 17));
        miniPlayPauseBtn.setBackground(UiHelper.wrapRipple(this, miniPlayBg, 17));
        miniPlayPauseBtn.setLayoutParams(new LinearLayout.LayoutParams(
                UiHelper.dp(this, 34), UiHelper.dp(this, 34)));
        miniPlayPauseBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                com.buddyapps.iplay.sync.PartySyncController pc = com.buddyapps.iplay.sync.PartySyncController.get(MainActivity.this);
                if (pc.isHosting() && pc.player.hasTrack()) {
                    pc.player.playPause();
                    updateMiniPlayerBar();
                    return;
                }
                MusicPlaybackService svc = MusicPlaybackService.getInstance();
                if (svc != null && svc.hasQueue()) {
                    MusicPlaybackService.sendAction(MainActivity.this, MusicPlaybackService.ACTION_TOGGLE);
                    return;
                }
                SettingsStore.AudioSessionState saved = settings != null ? settings.getSavedAudioSession() : null;
                if (saved != null && !saved.uris.isEmpty()) {
                    MusicPlaybackService.playQueue(
                            MainActivity.this,
                            saved.uris, saved.titles, saved.artists,
                            saved.isAudio, saved.albumIds, saved.artUrls,
                            saved.currentIndex, 1.0f, saved.positionMs, true);
                    mainHandler.postDelayed(miniBarUpdateRunnable, 350L);
                }
            }
        });
        miniPlayerBar.addView(miniPlayPauseBtn);

        TextView miniNextBtn = new TextView(this);
        miniNextBtn.setText("⏭");
        miniNextBtn.setTextSize(14);
        miniNextBtn.setTextColor(UiHelper.TEXT_PRIMARY);
        miniNextBtn.setGravity(Gravity.CENTER);
        miniNextBtn.setBackground(UiHelper.wrapRipple(this, new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT), 16));
        LinearLayout.LayoutParams mnLp = new LinearLayout.LayoutParams(
                UiHelper.dp(this, 32), UiHelper.dp(this, 32));
        mnLp.leftMargin = UiHelper.dp(this, 4);
        miniNextBtn.setLayoutParams(mnLp);
        miniNextBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                com.buddyapps.iplay.sync.PartySyncController pc = com.buddyapps.iplay.sync.PartySyncController.get(MainActivity.this);
                if (pc.isHosting() && pc.player.hasTrack()) {
                    pc.player.next();
                    updateMiniPlayerBar();
                    return;
                }
                MusicPlaybackService svc = MusicPlaybackService.getInstance();
                if (svc != null && svc.hasQueue()) {
                    MusicPlaybackService.sendAction(MainActivity.this, MusicPlaybackService.ACTION_NEXT);
                    return;
                }
                SettingsStore.AudioSessionState saved = settings != null ? settings.getSavedAudioSession() : null;
                if (saved != null && !saved.uris.isEmpty()) {
                    int nextIdx = (saved.currentIndex + 1) % saved.uris.size();
                    MusicPlaybackService.playQueue(
                            MainActivity.this,
                            saved.uris, saved.titles, saved.artists,
                            saved.isAudio, saved.albumIds, saved.artUrls,
                            nextIdx, 1.0f, 0, true);
                    mainHandler.postDelayed(miniBarUpdateRunnable, 350L);
                }
            }
        });
        miniPlayerBar.addView(miniNextBtn);

        TextView miniCloseBtn = new TextView(this);
        miniCloseBtn.setText("✕");
        miniCloseBtn.setTextSize(12);
        miniCloseBtn.setTextColor(UiHelper.TEXT_SECONDARY);
        miniCloseBtn.setGravity(Gravity.CENTER);
        miniCloseBtn.setBackground(UiHelper.wrapRipple(this, new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT), 16));
        LinearLayout.LayoutParams mcLp = new LinearLayout.LayoutParams(
                UiHelper.dp(this, 30), UiHelper.dp(this, 30));
        mcLp.leftMargin = UiHelper.dp(this, 2);
        miniCloseBtn.setLayoutParams(mcLp);
        miniCloseBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                MusicPlaybackService.stopPlayback(MainActivity.this);
                if (settings != null) settings.clearAudioSession();
                updateMiniPlayerBar();
            }
        });
        miniPlayerBar.addView(miniCloseBtn);
        rootLayout.addView(miniPlayerBar);

        // Bottom navigation is rebuilt from persistent display order and visibility settings.
        navBar = new LinearLayout(this);
        navBar.setOrientation(LinearLayout.HORIZONTAL);
        navBar.setBackgroundColor(Color.TRANSPARENT);
        navBar.setElevation(0f);
        navBar.setPadding(UiHelper.dp(this, 4), UiHelper.dp(this, 2),
                UiHelper.dp(this, 4), UiHelper.dp(this, 10));
        applyResponsiveChrome();
        rebuildBottomNav();
        rootLayout.addView(navBar);

        UiHelper.applySystemBarInsets(rootLayout, topBar, navBar);
        activityContainer = new FrameLayout(this);
        activityContainer.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        activityContainer.addView(rootLayout, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (!welcomeShownThisLaunch) {
            welcomeShownThisLaunch = true;
            welcomeOverlay = buildAndPlayWelcomeOverlay();
            activityContainer.addView(welcomeOverlay, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        setContentView(activityContainer);
        rootLayout.requestApplyInsets();
        refreshAtmosPill();
        refreshMusicShareBtn();
        refreshNavStyle();
        refreshMusicShareBtn();
        refreshViewModeButton();
        if (searchControlRow != null) {
            // Hide the global search bar on IPTV tab so only the sleek inline Live TV search bar shows (no duplicate search bars!)
            searchControlRow.setVisibility(activeTab == TAB_IPTV ? View.GONE : View.VISIBLE);
        }
        rebuildSubHeader();
        rebuildVisibleRows();
        AppLang.applyToViewTree(this, searchControlRow);
        AppLang.applyToViewTree(this, multiSelectBar);
        if (contentFrame != null) {
            contentFrame.animate().cancel();
            contentFrame.setAlpha(0.78f);
            contentFrame.animate().alpha(1f).setDuration(150).start();
        }
        if (listView != null) {
            listView.post(new Runnable() {
                @Override public void run() { scheduleVideoPreviewIfEligible(); }
            });
        }
        updateMiniPlayerBar();
    }

    private FrameLayout buildAndPlayWelcomeOverlay() {
        final FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(Color.BLACK);
        overlay.setClickable(true);
        overlay.setFocusable(true);
        overlay.setElevation(UiHelper.dp(this, 24));

        // Center column: Animated Logo (ic_launcher already includes the "iPlay" wordmark)
        LinearLayout centerBox = new LinearLayout(this);
        centerBox.setOrientation(LinearLayout.VERTICAL);
        centerBox.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams cbLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        cbLp.bottomMargin = UiHelper.dp(this, 24);
        centerBox.setLayoutParams(cbLp);

        final ImageView logoIv = UiHelper.makeAppLogoView(this, 90);
        logoIv.setAlpha(0f);
        logoIv.setScaleX(0.55f);
        logoIv.setScaleY(0.55f);
        logoIv.setElevation(UiHelper.dp(this, 10));
        centerBox.addView(logoIv);

        overlay.addView(centerBox);

        final View devTv = UiHelper.makeRainbowHeartbeatDevView(this, 14.5f);
        final FrameLayout.LayoutParams devLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        devLp.bottomMargin = UiHelper.dp(this, 44);
        devTv.setLayoutParams(devLp);
        devTv.setAlpha(0f);
        devTv.setTranslationY(UiHelper.dp(this, 8));
        overlay.addView(devTv);

        overlay.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public android.view.WindowInsets onApplyWindowInsets(View v, android.view.WindowInsets insets) {
                int bottom = 0;
                if (Build.VERSION.SDK_INT >= 30) {
                    bottom = insets.getInsets(
                            android.view.WindowInsets.Type.systemBars()
                                    | android.view.WindowInsets.Type.displayCutout()).bottom;
                } else {
                    bottom = insets.getSystemWindowInsetBottom();
                }
                devLp.bottomMargin = bottom + UiHelper.dp(MainActivity.this, 18);
                devTv.setLayoutParams(devLp);
                return insets;
            }
        });


        final boolean[] dismissed = {false};
        final Runnable dismissAction = new Runnable() {
            @Override public void run() {
                if (dismissed[0]) return;
                dismissed[0] = true;
                overlay.animate()
                        .alpha(0f)
                        .scaleX(1.04f)
                        .scaleY(1.04f)
                        .setDuration(300)
                        .setInterpolator(new AccelerateDecelerateInterpolator())
                        .setListener(new AnimatorListenerAdapter() {
                            @Override public void onAnimationEnd(Animator animation) {
                                if (activityContainer != null) {
                                    activityContainer.removeView(overlay);
                                }
                                if (welcomeOverlay == overlay) {
                                    welcomeOverlay = null;
                                }
                                onWelcomeFinished();
                            }
                        })
                        .start();
            }
        };

        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                overlay.removeCallbacks(dismissAction);
                dismissAction.run();
            }
        });

        overlay.post(new Runnable() {
            @Override public void run() {
                overlay.requestApplyInsets();
                AnimatorSet logoSet = new AnimatorSet();
                logoSet.playTogether(
                        ObjectAnimator.ofFloat(logoIv, View.ALPHA, 0f, 1f),
                        ObjectAnimator.ofFloat(logoIv, View.SCALE_X, 0.55f, 1f),
                        ObjectAnimator.ofFloat(logoIv, View.SCALE_Y, 0.55f, 1f)
                );
                logoSet.setDuration(560);
                logoSet.setInterpolator(new OvershootInterpolator(1.35f));

                AnimatorSet devSet = new AnimatorSet();
                devSet.playTogether(
                        ObjectAnimator.ofFloat(devTv, View.ALPHA, 0f, 0.85f),
                        ObjectAnimator.ofFloat(devTv, View.TRANSLATION_Y, UiHelper.dp(MainActivity.this, 8), 0f)
                );
                devSet.setStartDelay(240);
                devSet.setDuration(420);
                devSet.setInterpolator(new DecelerateInterpolator());

                AnimatorSet master = new AnimatorSet();
                master.playTogether(logoSet, devSet);
                master.start();

                overlay.postDelayed(dismissAction, 1550L);
            }
        });

        return overlay;
    }

    private void updateMiniPlayerBar() {
        if (miniPlayerBar == null) return;
        refreshMusicShareBtn();
        com.buddyapps.iplay.sync.PartySyncController pc = com.buddyapps.iplay.sync.PartySyncController.get(this);
        if (pc.isHosting() && pc.player.hasTrack()) {
            VideoItem cur = pc.player.getCurrentSong();
            if (cur != null) {
                if (miniPlayerBar.getVisibility() != View.VISIBLE) {
                    miniPlayerBar.setVisibility(View.VISIBLE);
                    miniPlayerBar.setAlpha(1f);
                    miniPlayerBar.setTranslationY(0f);
                }
                String t = (cur.title != null && !cur.title.isEmpty()) ? cur.title : cur.displayName;
                miniTitleTv.setText(t != null ? t : "Music");
                boolean playing = pc.player.isPlaying();
                miniSubTv.setText("Party Host " + pc.getConnectedCount() + "/20 • " + (playing ? "Live Syncing" : "Paused"));
                miniPlayPauseBtn.setText(playing ? "❚❚" : "▶");
                bindMiniPlayerArtwork(null, cur.uriString, cur.albumId, cur.artUrl);
                return;
            }
        }
        MusicPlaybackService svc = MusicPlaybackService.getInstance();
        boolean hasLiveSvc = svc != null && svc.hasQueue();
        SettingsStore.AudioSessionState saved = (!hasLiveSvc && settings != null)
                ? settings.getSavedAudioSession() : null;
        if (!hasLiveSvc && (saved == null || saved.uris.isEmpty())) {
            miniPlayerBar.setVisibility(View.GONE);
            return;
        }
        if (miniPlayerBar.getVisibility() != View.VISIBLE) {
            miniPlayerBar.setVisibility(View.VISIBLE);
            miniPlayerBar.setAlpha(0f);
            miniPlayerBar.setTranslationY(UiHelper.dp(this, 12));
            miniPlayerBar.animate().alpha(1f).translationY(0f).setDuration(180).start();
        }
        if (hasLiveSvc) {
            miniTitleTv.setText(svc.getCurrentTitle());
            boolean playing = svc.isPlaying();
            miniSubTv.setText(svc.getCurrentArtist() + (playing ? " • Playing in Background" : " • Paused"));
            miniPlayPauseBtn.setText(playing ? "❚❚" : "▶");
            bindMiniPlayerArtwork(svc.getCachedArtBitmap(), svc.getCurrentTrackUri(),
                    svc.getCurrentAlbumId(), svc.getCurrentArtUrl());
        } else {
            int idx = Math.max(0, Math.min(saved.uris.size() - 1, saved.currentIndex));
            String trackUri = idx < saved.uris.size() ? saved.uris.get(idx) : "";
            String title = AudioTagEditor.getOverrideTitle(this, trackUri,
                    idx < saved.titles.size() ? saved.titles.get(idx) : "Audio");
            String artist = AudioTagEditor.getOverrideArtist(this, trackUri,
                    idx < saved.artists.size() ? saved.artists.get(idx) : "iPlay");
            long aid = idx < saved.albumIds.size() ? saved.albumIds.get(idx) : 0L;
            String artU = idx < saved.artUrls.size() ? saved.artUrls.get(idx) : "";
            miniTitleTv.setText(title);
            miniSubTv.setText(artist + " • Tap ▶ to Resume");
            miniPlayPauseBtn.setText("▶");
            bindMiniPlayerArtwork(null, trackUri, aid, artU);
        }
    }

    private void bindMiniPlayerArtwork(android.graphics.Bitmap preloaded, String uriStr, long albumId, String artUrl) {
        if (miniArtIv == null) return;
        if (preloaded != null && !preloaded.isRecycled()) {
            miniArtIv.setTag(null);
            miniArtIv.setImageBitmap(preloaded);
            return;
        }
        if (uriStr == null || uriStr.isEmpty()) {
            miniArtIv.setTag(null);
            miniArtIv.setImageResource(R.drawable.ic_brand_logo);
            return;
        }
        VideoItem dummy = new VideoItem();
        dummy.isAudio = true;
        dummy.uriString = uriStr;
        dummy.albumId = albumId;
        dummy.artUrl = artUrl != null ? artUrl : "";
        final String expectedKey = "full:" + uriStr;
        ThumbnailLoader.loadFullArt(MainActivity.this, dummy, miniArtIv, null, new ThumbnailLoader.ArtLoadedCallback() {
            @Override public void onArtLoaded(android.graphics.Bitmap bitmap) {
                if (miniArtIv == null || !expectedKey.equals(miniArtIv.getTag())) return;
                if (bitmap != null && !bitmap.isRecycled()) {
                    miniArtIv.setImageBitmap(bitmap);
                } else {
                    miniArtIv.setImageResource(R.drawable.ic_brand_logo);
                }
            }
        });
    }

    private void showTopThreeDotMenu(View anchor) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_MODAL, UiHelper.BORDER_SUBTLE, 1, 12));
        int padV = UiHelper.dp(this, 6);
        card.setPadding(0, padV, 0, padV);

        final PopupWindow popup = new PopupWindow(
                card, UiHelper.dp(this, 232), ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popup.setOutsideTouchable(true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setElevation(UiHelper.dp(this, 8));

        addMenuRowWithIcon(card, UiHelper.makeSettingsGearDrawable(this, 16, UiHelper.ACCENT), "Settings", new Runnable() {
            @Override public void run() {
                popup.dismiss();
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
        addMenuRow(card, "🎛  Sound Lab (Atmos • DTS:X • 360°)", new Runnable() {
            @Override public void run() {
                popup.dismiss();
                DolbyDialogHelper.showSoundLabDialog(MainActivity.this, atmosEngine, 0, new Runnable() {
                    @Override public void run() { refreshAtmosPill(); }
                });
            }
        });
        addMenuRow(card, "🎨  Change Theme", new Runnable() {
            @Override public void run() {
                popup.dismiss();
                showQuickThemePicker();
            }
        });
        addMenuRow(card, "📊  Library Stats", new Runnable() {
            @Override public void run() {
                popup.dismiss();
                showLibraryStatsDialog();
            }
        });
        addMenuRow(card, "🔄  Rescan Videos & Music", new Runnable() {
            @Override public void run() {
                popup.dismiss();
                reloadLibraryAsync(true);
                Toast.makeText(MainActivity.this, "Rescanning phone storage…", Toast.LENGTH_SHORT).show();
            }
        });
        addMenuRow(card, "📂  Open Video File (.rmvb…)", new Runnable() {
            @Override public void run() {
                popup.dismiss();
                openDocumentPickerForVideo();
            }
        });
        addMenuRow(card, "🌐  Play Stream / IPTV URL", new Runnable() {
            @Override public void run() {
                popup.dismiss();
                openStreamUrlDialog();
            }
        });
        addMenuRow(card, "✨ What's New", new Runnable() {
            @Override public void run() {
                popup.dismiss();
                checkAndShowWhatsNew(true);
            }
        });
        addMenuRow(card, "⬆ Check for Updates", new Runnable() {
            @Override public void run() {
                popup.dismiss();
                UpdateChecker.checkForUpdates(MainActivity.this, true);
            }
        });

        card.addView(UiHelper.makeDivider(this));

        LinearLayout aboutBox = new LinearLayout(this);
        aboutBox.setOrientation(LinearLayout.VERTICAL);
        aboutBox.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 7),
                UiHelper.dp(this, 14), UiHelper.dp(this, 4));

        LinearLayout verRow = new LinearLayout(this);
        verRow.setOrientation(LinearLayout.HORIZONTAL);
        verRow.setGravity(Gravity.CENTER_VERTICAL);
        ImageView menuLogoIv = UiHelper.makeAppLogoView(this, 22);
        LinearLayout.LayoutParams mlLp = (LinearLayout.LayoutParams) menuLogoIv.getLayoutParams();
        mlLp.rightMargin = UiHelper.dp(this, 7);
        menuLogoIv.setLayoutParams(mlLp);
        verRow.addView(menuLogoIv);

        TextView verTv = new TextView(this);
        verTv.setText("iPlay v" + UpdateChecker.getInstalledVersionName(this));
        verTv.setTextSize(10.5f);
        verTv.setTypeface(null, Typeface.BOLD);
        verTv.setTextColor(UiHelper.TEXT_PRIMARY);
        verRow.addView(verTv);
        aboutBox.addView(verRow);

        TextView devTv = new TextView(this);
        devTv.setTextSize(10f);
        devTv.setTypeface(null, Typeface.BOLD);
        devTv.setTextColor(UiHelper.TEXT_SECONDARY);
        UiHelper.applyDarkRainbowDevText(devTv, "Developer: Santosh Thakur", "Santosh Thakur");
        aboutBox.addView(devTv);

        TextView contactTv = new TextView(this);
        contactTv.setText("Contact Us: skt019@gmail.com");
        contactTv.setTextSize(9.5f);
        contactTv.setTextColor(UiHelper.ACCENT);
        contactTv.setPadding(0, UiHelper.dp(this, 1), 0, UiHelper.dp(this, 2));
        contactTv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                popup.dismiss();
                openContactEmail();
            }
        });
        aboutBox.addView(contactTv);
        card.addView(aboutBox);

        popup.showAsDropDown(anchor, 0, UiHelper.dp(this, 4), Gravity.END);
    }

    private void addMenuRow(LinearLayout parent, String label, final Runnable action) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(14);
        tv.setTextColor(UiHelper.TEXT_PRIMARY);
        tv.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 10),
                UiHelper.dp(this, 14), UiHelper.dp(this, 10));
        tv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        parent.addView(tv);
    }

    private void addMenuRowWithIcon(LinearLayout parent, android.graphics.drawable.Drawable icon, String label, final Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 10),
                UiHelper.dp(this, 14), UiHelper.dp(this, 10));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(icon);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(
                UiHelper.dp(this, 18), UiHelper.dp(this, 18));
        iLp.rightMargin = UiHelper.dp(this, 10);
        iv.setLayoutParams(iLp);
        row.addView(iv);
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(14);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(UiHelper.TEXT_PRIMARY);
        row.addView(tv);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        parent.addView(row);
    }

    private void openContactEmail() {
        try {
            Intent email = new Intent(Intent.ACTION_SENDTO);
            email.setData(android.net.Uri.parse("mailto:skt019@gmail.com"));
            email.putExtra(Intent.EXTRA_SUBJECT, "iPlay Feedback");
            startActivity(email);
        } catch (Throwable t) {
            android.content.ClipboardManager cm =
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(android.content.ClipData.newPlainText(
                        "Contact Email", "skt019@gmail.com"));
            }
            Toast.makeText(MainActivity.this,
                    "Contact: skt019@gmail.com (copied)", Toast.LENGTH_LONG).show();
        }
    }

    private void showQuickThemePicker() {
        UiHelper.showThemeWireframeDialog(this, settings, new Runnable() {
            @Override public void run() {
                appliedTheme = settings.getTheme();
                UiHelper.applyTheme(MainActivity.this);
                buildUi();
                rebuildVisibleRows();
            }
        });
    }

    private void showLibraryStatsDialog() {
        long vidBytes = 0L, musBytes = 0L, privBytes = 0L;
        for (VideoItem v : library.allVideos) vidBytes += Math.max(0L, v.sizeBytes);
        for (VideoItem m : library.allMusic) musBytes += Math.max(0L, m.sizeBytes);
        List<VideoItem> priv = privateVault.getVaultItems();
        for (VideoItem p : priv) privBytes += Math.max(0L, p.sizeBytes);

        int[] favCounts = {0, 0};
        for (PlaylistStore.Playlist p : playlistStore.getAll()) {
            if (PlaylistStore.ID_FAVOURITE.equals(p.id)) {
                favCounts = countFavouriteSplit(p);
                break;
            }
        }
        DolbyAudioEngine.OutputRouteInfo route = atmosEngine.getActiveOutputRoute();
        String msg = "🎬 Total Videos: " + library.allVideos.size() + " (" + VideoItem.formatSize(vidBytes) + ")\n"
                + "♫ Total Music: " + library.allMusic.size() + " (" + VideoItem.formatSize(musBytes) + ")\n"
                + "📁 Video Folders: " + library.folders.size() + "  •  Music Folders: " + library.musicFolders.size() + "\n"
                + "★ Favourites: " + favCounts[0] + " videos, " + favCounts[1] + " music\n"
                + "🔒 Private Vault: " + (privateVault.hasPin() ? "PIN Protected" : "No PIN Set")
                + " (" + priv.size() + " hidden • " + VideoItem.formatSize(privBytes) + ")\n\n"
                + "🎧 Audio Output: " + route.fullStatus + "\n"
                + "⚡ Dolby Engine: " + atmosEngine.getSystemSpatialStatus() + "\n"
                + "🛡 Privacy: No Track • No Ads";
        new AlertDialog.Builder(this)
                .setTitle("📊 iPlay Library & Audio Stats")
                .setMessage(msg)
                .setPositiveButton("Close", null)
                .show();
    }

    private void refreshAtmosPill() {
        boolean on = atmosEngine.isAtmosEnabled();
        String badge = atmosEngine.getShortEngineBadge();
        atmosPillTv.setText(on ? badge + " · " + atmosEngine.getProfile() : "Sound Lab");
        if (on) {
            atmosPillTv.setTextColor(UiHelper.ACCENT);
            atmosPillTv.setBackground(UiHelper.borderedRectPx(
                    this, UiHelper.ACCENT_DIM, UiHelper.withAlpha(UiHelper.ACCENT, 95), 1, 16));
            atmosPillTv.setElevation(0f);
        } else {
            atmosPillTv.setTextColor(UiHelper.TEXT_SECONDARY);
            atmosPillTv.setBackground(UiHelper.borderedRectPx(
                    this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 16));
            atmosPillTv.setElevation(0f);
        }
    }

    private void refreshMusicShareBtn() {
        if (musicShareTopBtn == null) return;
        boolean show = (activeTab == TAB_MUSIC) && (settings == null || settings.isMusicShareEnabled());
        musicShareTopBtn.setVisibility(show ? View.VISIBLE : View.GONE);
        if (!show) return;
        boolean live = com.buddyapps.iplay.sync.PartySyncController.isSessionActive();
        musicShareTopBtn.setImageDrawable(UiHelper.makeMusicShareDrawable(
                this, 20, live ? UiHelper.ACCENT : UiHelper.TEXT_PRIMARY, live));
        musicShareTopBtn.setBackground(UiHelper.borderedRectPx(
                this,
                live ? UiHelper.ACCENT_DIM : UiHelper.BG_ELEVATED,
                live ? UiHelper.withAlpha(UiHelper.ACCENT, 130) : UiHelper.BORDER_SUBTLE,
                1, 17));
    }

    private void switchTab(int tab) {
        switchTabInternal(tab, true);
    }

    private void switchTabInternal(int tab, boolean recordHistory) {
        stopVideoPreview("switch-tab");
        if (multiSelectMode) exitMultiSelectMode();
        if (!visibleNavTabs.contains(tab)) {
            tab = visibleNavTabs.isEmpty() ? TAB_RECENT : visibleNavTabs.get(0);
        }
        if (recordHistory && tab != activeTab) {
            tabHistory.remove(Integer.valueOf(activeTab));
            tabHistory.add(activeTab);
            if (tabHistory.size() > 20) tabHistory.remove(0);
        }
        activeTab = tab;
        if (settings != null) settings.setLastOpenedTab(tab);
        openedFolder = null;
        currentTreeFolder = rootFolderNode;
        openedMusicFolder = null;
        openedPlaylist = null;
        privateUnlocked = false;
        if (searchEt != null) {
            searchEt.setHint(tab == TAB_IPTV
                    ? "Search TV channels (Sony, Star Plus, Sony Max…)"
                    : (tab == TAB_RADIO
                            ? "Search global radio stations by name…"
                            : "Search videos, music, or folders…"));
        }
        refreshNavStyle();
        refreshMusicShareBtn();
        refreshViewModeButton();
        if (searchControlRow != null) {
            // Hide the global search bar on IPTV tab so only the sleek inline Live TV search bar shows (no duplicate search bars!)
            searchControlRow.setVisibility(activeTab == TAB_IPTV ? View.GONE : View.VISIBLE);
        }
        rebuildSubHeader();
        rebuildVisibleRows();
        AppLang.applyToViewTree(this, searchControlRow);
        AppLang.applyToViewTree(this, multiSelectBar);
        if (contentFrame != null) {
            contentFrame.animate().cancel();
            contentFrame.setAlpha(0.78f);
            contentFrame.animate().alpha(1f).setDuration(150).start();
        }
        if (tab == TAB_IPTV || tab == TAB_RADIO) {
            permissionBox.setVisibility(View.GONE);
            listView.setVisibility(View.VISIBLE);
            if (scanOverlay != null) scanOverlay.setVisibility(View.GONE);
            if (tab == TAB_IPTV && !iptvAutoSyncedOnce && !iptvStore.getSourceUrls().isEmpty()
                    && iptvStore.getLastUpdatedMs() == 0L) {
                iptvAutoSyncedOnce = true;
                syncIptvChannelsAsync(true);
            }
        } else if (!hasAnyMediaPermission()) {
            permissionBox.setVisibility(View.VISIBLE);
            listView.setVisibility(View.GONE);
            emptyTv.setVisibility(View.GONE);
            if (scanOverlay != null) scanOverlay.setVisibility(View.GONE);
        } else {
            updateScanOverlayVisibility();
        }
    }

    private void saveCurrentFolderContext() {
        if (settings == null) return;
        int scrollPos = listView != null ? listView.getFirstVisiblePosition() : 0;
        boolean hierarchy = settings.isFolderHierarchyEnabled();
        if (hierarchy) {
            if (currentTreeFolder != null && currentTreeFolder != rootFolderNode) {
                settings.saveLastFolderState(currentTreeFolder.key, currentTreeFolder.path, true, scrollPos);
            } else {
                settings.clearLastFolderState();
            }
        } else {
            if (openedFolder != null) {
                settings.saveLastFolderState(openedFolder.key, openedFolder.path, false, scrollPos);
            } else {
                settings.clearLastFolderState();
            }
        }
    }

    private void tryRestoreLastFolderContext() {
        if (!pendingFolderRestore || settings == null || activeTab != TAB_FOLDERS) return;
        pendingFolderRestore = false;
        String savedKey = settings.getLastFolderKey();
        String savedPath = settings.getLastFolderPath();
        boolean savedHierarchy = settings.isLastFolderHierarchy();
        final int savedScroll = settings.getLastFolderScrollIndex();
        if ((savedKey == null || savedKey.isEmpty()) && (savedPath == null || savedPath.isEmpty())) return;

        // SD card fix (#62): Scoped Storage on Android 11-12 can make File.canRead() return false
        // for mounted removable SD card folders even when MediaStore has indexed them.
        // Search the loaded library FIRST before falling back to root!
        String normSavedPath = normalizeFolderPath(savedPath);
        boolean hierarchy = settings.isFolderHierarchyEnabled();
        if (hierarchy && savedHierarchy && rootFolderNode != null) {
            FolderItem target = MediaRepository.findFolderNodeByKey(rootFolderNode, savedKey);
            if (target == null && !normSavedPath.isEmpty()) {
                target = findFolderNodeByPath(rootFolderNode, normSavedPath);
            }
            if (target != null && target != rootFolderNode) {
                currentTreeFolder = target;
                if (savedScroll > 0 && listView != null) {
                    listView.post(new Runnable() {
                        @Override public void run() { listView.setSelection(savedScroll); }
                    });
                }
                return;
            }
        } else if (!hierarchy) {
            for (FolderItem f : getFlatFolderListForFilter()) {
                String normF = normalizeFolderPath(f.path);
                if ((savedKey != null && savedKey.equals(f.key))
                        || (!normSavedPath.isEmpty() && normSavedPath.equalsIgnoreCase(normF))) {
                    openedFolder = f;
                    if (savedScroll > 0 && listView != null) {
                        listView.post(new Runnable() {
                            @Override public void run() { listView.setSelection(savedScroll); }
                        });
                    }
                    return;
                }
            }
        }
        // Only clear & warn if missing from loaded library (e.g. SD card actually unmounted or folder deleted)
        if (savedPath != null && savedPath.startsWith("/")) {
            java.io.File dir = new java.io.File(savedPath);
            if (!dir.exists()) {
                settings.clearLastFolderState();
                Toast.makeText(this, "Last folder unavailable — opened Folders root", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        settings.clearLastFolderState();
        Toast.makeText(this, "Last folder unavailable — opened Folders root", Toast.LENGTH_SHORT).show();
    }

    private static String normalizeFolderPath(String p) {
        if (p == null) return "";
        String t = p.trim();
        while (t.length() > 1 && t.endsWith("/")) t = t.substring(0, t.length() - 1);
        return t;
    }

    private FolderItem findFolderNodeByPath(FolderItem root, String path) {
        if (root == null || path == null || path.isEmpty()) return null;
        if (path.equalsIgnoreCase(normalizeFolderPath(root.path))) return root;
        if (root.subfolders != null) {
            for (FolderItem sub : root.subfolders) {
                FolderItem found = findFolderNodeByPath(sub, path);
                if (found != null) return found;
            }
        }
        return null;
    }

    private void updateScanOverlayVisibility() {
        if (scanOverlay == null) return;
        boolean localTab = (activeTab != TAB_IPTV && activeTab != TAB_RADIO);
        boolean shouldShow = localTab && hasAnyMediaPermission()
                && isLibraryScanning && !hasLoadedLibrary && !scanOverlayDismissed;
        if (shouldShow) {
            boolean useSkel = settings != null && settings.isScanSkeletonEnabled();
            if (scanSpinnerBox != null) scanSpinnerBox.setVisibility(useSkel ? View.GONE : View.VISIBLE);
            if (scanSkeletonBox != null) scanSkeletonBox.setVisibility(useSkel ? View.VISIBLE : View.GONE);
            if (scanOverlay.getVisibility() != View.VISIBLE) {
                scanOverlay.animate().cancel();
                scanOverlay.setAlpha(1f);
                scanOverlay.setVisibility(View.VISIBLE);
                if (useSkel && scanSkeletonBox != null) {
                    android.view.animation.AlphaAnimation pulse =
                            new android.view.animation.AlphaAnimation(0.45f, 0.92f);
                    pulse.setDuration(750);
                    pulse.setRepeatMode(android.view.animation.Animation.REVERSE);
                    pulse.setRepeatCount(android.view.animation.Animation.INFINITE);
                    scanSkeletonBox.startAnimation(pulse);
                }
            }
            if (emptyTv != null) emptyTv.setVisibility(View.GONE);
        } else if (scanOverlay.getVisibility() == View.VISIBLE) {
            if (scanSkeletonBox != null) scanSkeletonBox.clearAnimation();
            scanOverlay.animate().cancel();
            scanOverlay.animate().alpha(0f).setDuration(220).withEndAction(new Runnable() {
                @Override public void run() {
                    if (scanOverlay != null) scanOverlay.setVisibility(View.GONE);
                }
            }).start();
        }
    }

    private void refreshNavStyle() {
        for (int pos = 0; pos < visibleNavTabs.size(); pos++) {
            if (navTabs[pos] == null || navIcons[pos] == null || navLabels[pos] == null) continue;
            int tabId = visibleNavTabs.get(pos);
            boolean sel = tabId == activeTab;
            navIcons[pos].setSelectedTab(sel);
            navIcons[pos].animate().cancel();
            navIcons[pos].animate().scaleX(sel ? 1.14f : 1.0f).scaleY(sel ? 1.14f : 1.0f).setDuration(140).start();
            navLabels[pos].setTextColor(sel ? UiHelper.ACCENT : UiHelper.TEXT_SECONDARY);
            navLabels[pos].setTypeface(null, sel ? Typeface.BOLD : Typeface.NORMAL);
            navTabs[pos].setBackground(sel
                    ? UiHelper.makeGradientCard(this,
                    UiHelper.withAlpha(UiHelper.ACCENT, UiHelper.isLightTheme(this) ? 45 : 58),
                    UiHelper.withAlpha(UiHelper.PURPLE, UiHelper.isLightTheme(this) ? 35 : 44),
                    UiHelper.ACCENT, 1, 15)
                    : null);
            navTabs[pos].setElevation(sel ? UiHelper.dp(this, 6) : 0f);
        }
        for (int i = visibleNavTabs.size(); i < navTabs.length; i++) {
            if (navTabs[i] != null) {
                navTabs[i].setVisibility(View.GONE);
            }
        }
    }

    private void reloadLibraryAsync(final boolean triggerScan) {
        if (triggerScan || !hasLoadedLibrary) {
            isLibraryScanning = true;
            if (triggerScan) scanOverlayDismissed = false;
            mainHandler.post(new Runnable() {
                @Override public void run() {
                    if (subtitleTv != null) subtitleTv.setText("Scanning library…");
                    updateScanOverlayVisibility();
                }
            });
        }
        bgExecutor.execute(new Runnable() {
            @Override
            public void run() {
                if (triggerScan) {
                    MediaRepository.scanCommonFolders(MainActivity.this, new Runnable() {
                        @Override public void run() { loadAndPost(); }
                    });
                } else {
                    loadAndPost();
                }
            }
        });
    }

    private void loadAndPost() {
        final MediaRepository.LibraryData loaded = MediaRepository.loadLibrary(
                MainActivity.this, settings.isShowShortClips());
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                hasLoadedLibrary = true;
                isLibraryScanning = false;
                library = loaded;
                if (library != null && library.allMusic != null) {
                    com.buddyapps.iplay.sync.PartySyncController.seedLibrarySongs(library.allMusic);
                }
                rebuildFolderTree();
                if (pendingFolderRestore) tryRestoreLastFolderContext();
                subtitleTv.setText(library.allVideos.size() + " videos • "
                        + library.allMusic.size() + " music • "
                        + library.folders.size() + " folders");
                if (openedFolder != null) {
                    FolderItem matched = null;
                    for (FolderItem f : getFlatFolderListForFilter()) {
                        if (f.key.equals(openedFolder.key)) { matched = f; break; }
                    }
                    openedFolder = matched;
                }
                if (openedMusicFolder != null) {
                    FolderItem matched = null;
                    for (FolderItem f : library.musicFolders) {
                        if (f.key.equals(openedMusicFolder.key)) { matched = f; break; }
                    }
                    openedMusicFolder = matched;
                }
                if (openedPlaylist != null) {
                    PlaylistStore.Playlist matched = null;
                    for (PlaylistStore.Playlist p : buildAllPlaylistCards()) {
                        if (p.id.equals(openedPlaylist.id)) { matched = p; break; }
                    }
                    openedPlaylist = matched;
                }
                rebuildSubHeader();
                rebuildVisibleRows();
                updateScanOverlayVisibility();
            }
        });
    }

    private void rebuildSubHeader() {
        subHeaderBox.removeAllViews();
        if (searchEt != null) {
            if (activeTab == TAB_MUSIC) searchEt.setHint(AppLang.tr(this, "Search songs, artists, or albums…"));
            else if (activeTab == TAB_IPTV) searchEt.setHint(AppLang.tr(this, "Search channels or groups…"));
            else if (activeTab == TAB_RADIO) searchEt.setHint(AppLang.tr(this, "Search global radio stations by name…"));
            else if (activeTab == TAB_FOLDERS) searchEt.setHint(AppLang.tr(this, "Search folders or media…"));
            else if (activeTab == TAB_PLAYLISTS) searchEt.setHint(AppLang.tr(this, "Search playlists or media…"));
            else searchEt.setHint(AppLang.tr(this, "Search videos, music, or folders…"));
        }

        if (activeTab == TAB_RECENT) {
            LinearLayout chips = new LinearLayout(this);
            chips.setOrientation(LinearLayout.HORIZONTAL);
            String[] fLabels = {"All Recent", "Downloads", "7 Days", "Today"};
            for (int i = 0; i < 4; i++) {
                final int idx = i;
                TextView p = UiHelper.makePill(this, AppLang.tr(this, fLabels[i]), recentFilter == idx);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (i > 0) lp.leftMargin = UiHelper.dp(this, 6);
                p.setLayoutParams(lp);
                p.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        recentFilter = idx;
                        rebuildSubHeader();
                        rebuildVisibleRows();
                    }
                });
                chips.addView(p);
            }
            subHeaderBox.addView(chips);
            String title = recentFilter == RECENT_DOWNLOADS ? "Downloaded Videos"
                    : (recentFilter == RECENT_7D ? "Last 7 Days"
                    : (recentFilter == RECENT_TODAY ? "Added Today" : "Recent Videos"));
            addPlayAllStrip(title, getFilteredRecentVideos());

        } else if (activeTab == TAB_FOLDERS) {
            final boolean hierarchy = settings.isFolderHierarchyEnabled();
            if (hierarchy && currentTreeFolder != null && currentTreeFolder != rootFolderNode) {
                List<VideoItem> directOrSub = getFilteredTreeDirectMedia(currentTreeFolder);
                List<VideoItem> playList = !directOrSub.isEmpty() ? directOrSub
                        : filterItemsBySearch(currentTreeFolder.collectAllMediaRecursive());
                String upLabel = (currentTreeFolder.parent != null && currentTreeFolder.parent != rootFolderNode)
                        ? "← " + currentTreeFolder.parent.name
                        : "← Up";
                FolderItem displayNode = new FolderItem(
                        currentTreeFolder.key,
                        buildTreeBreadcrumb(currentTreeFolder),
                        currentTreeFolder.path);
                displayNode.totalVideoCount = currentTreeFolder.totalVideoCount;
                displayNode.totalAudioCount = currentTreeFolder.totalAudioCount;
                for (VideoItem vi : playList) displayNode.videos.add(vi);
                addFolderBreadcrumb(upLabel, displayNode, playList, new Runnable() {
                    @Override public void run() {
                        currentTreeFolder = (currentTreeFolder.parent != null)
                                ? currentTreeFolder.parent : rootFolderNode;
                        if (listView != null) listView.setSelection(0);
                        rebuildSubHeader();
                        rebuildVisibleRows();
                    }
                });
                addFolderModeAndFilterStrip(hierarchy);
                addFolderSortChips();
            } else if (!hierarchy && openedFolder != null) {
                addFolderBreadcrumb("← Folders", openedFolder, getFilteredFolderVideos(), new Runnable() {
                    @Override public void run() {
                        openedFolder = null;
                        rebuildSubHeader();
                        rebuildVisibleRows();
                    }
                });
                addFolderModeAndFilterStrip(false);
                addFolderSortChips();
            } else {
                boolean allFiles = MediaRepository.hasAllFilesAccess(this);
                int topCount = hierarchy
                        ? (rootFolderNode != null ? rootFolderNode.subfolders.size() : 0)
                        : getFlatFolderListForFilter().size();
                String heroTitle = hierarchy
                        ? ("Folders • " + topCount + " Top Folders")
                        : ("All Folders • " + topCount);
                String heroSub = library.allVideos.size() + " videos • "
                        + library.allMusic.size() + " audio • "
                        + (hierarchy ? "Tap to browse subfolders" : "Flat folder view");
                addFoldersHeroCard(
                        heroTitle,
                        heroSub,
                        allFiles ? "📄 Open File" : "🔓 .rmvb Access",
                        new Runnable() {
                            @Override public void run() { openSafFolderPicker(); }
                        },
                        new Runnable() {
                            @Override public void run() {
                                if (MediaRepository.hasAllFilesAccess(MainActivity.this)) {
                                    openDocumentPickerForVideo();
                                } else {
                                    requestAllFilesAccess();
                                }
                            }
                        },
                        new Runnable() {
                            @Override public void run() { openStreamUrlDialog(); }
                        });
                addFolderModeAndFilterStrip(hierarchy);
                addFolderSortChips();
            }

        } else if (activeTab == TAB_MUSIC) {
            if (openedMusicFolder != null) {
                addFolderBreadcrumb("← Music Folders", openedMusicFolder, getFilteredMusicFolderItems(), new Runnable() {
                    @Override public void run() {
                        openedMusicFolder = null;
                        rebuildSubHeader();
                        rebuildVisibleRows();
                    }
                });
            } else {
                addProHeroCard("🎧",
                        "Audio Studio • 7.1 Atmos",
                        library.allMusic.size() + " tracks • Rich HD playback",
                        UiHelper.withAlpha(UiHelper.PURPLE, UiHelper.isLightTheme(this) ? 36 : 52),
                        UiHelper.withAlpha(UiHelper.ACCENT, UiHelper.isLightTheme(this) ? 30 : 42),
                        UiHelper.PURPLE,
                        "🔀 Shuffle", new Runnable() {
                            @Override public void run() {
                                List<VideoItem> list = getFilteredMusicItems();
                                if (list.isEmpty()) {
                                    Toast.makeText(MainActivity.this, "No music tracks in view", Toast.LENGTH_SHORT).show();
                                    return;
                                }
                                List<VideoItem> shuf = new ArrayList<>(list);
                                Collections.shuffle(shuf);
                                openPlayer(shuf, 0);
                            }
                        },
                        "▶ Play All", new Runnable() {
                            @Override public void run() {
                                List<VideoItem> list = getFilteredMusicItems();
                                if (list.isEmpty()) {
                                    Toast.makeText(MainActivity.this, "No music tracks in view", Toast.LENGTH_SHORT).show();
                                    return;
                                }
                                openPlayer(list, 0);
                            }
                        });
                // Quick Music launcher: Recent | Album | All Songs | More, then IPTV & Radio FM below
                LinearLayout musicRows = new LinearLayout(this);
                musicRows.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams mrLp2 = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                mrLp2.topMargin = UiHelper.dp(this, 8);
                musicRows.setLayoutParams(mrLp2);

                LinearLayout row1 = new LinearLayout(this);
                row1.setOrientation(LinearLayout.HORIZONTAL);
                row1.setGravity(Gravity.CENTER_VERTICAL);
                String[] quickLabels = {"Recent", "Album", "All Songs", "More ▾"};
                final int[] quickFilters = {MUSIC_RECENT, MUSIC_ALBUMS, MUSIC_ALL, -1};
                for (int i = 0; i < quickLabels.length; i++) {
                    final int filterId = quickFilters[i];
                    boolean selected = filterId >= 0 ? musicFilter == filterId
                            : (musicFilter == MUSIC_ARTISTS || musicFilter == MUSIC_DOWNLOADS
                            || musicFilter == MUSIC_FOLDERS || musicFilter == MUSIC_FAVS);
                    TextView p = UiHelper.makePill(this, quickLabels[i], selected);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    if (i > 0) lp.leftMargin = UiHelper.dp(this, 5);
                    p.setLayoutParams(lp);
                    p.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (filterId < 0) {
                                showMusicMoreOptionsDialog();
                            } else {
                                musicFilter = filterId;
                                rebuildSubHeader();
                                rebuildVisibleRows();
                            }
                        }
                    });
                    row1.addView(p);
                }
                musicRows.addView(row1);

                LinearLayout row2 = new LinearLayout(this);
                row2.setOrientation(LinearLayout.HORIZONTAL);
                row2.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                r2Lp.topMargin = UiHelper.dp(this, 5);
                row2.setLayoutParams(r2Lp);
                String[] nextLabels = {"📺 IPTV", "📻 Radio FM"};
                final int[] nextTabs = {TAB_IPTV, TAB_RADIO};
                for (int i = 0; i < nextLabels.length; i++) {
                    final int targetTab = nextTabs[i];
                    TextView p = UiHelper.makePill(this, nextLabels[i], false);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    if (i > 0) lp.leftMargin = UiHelper.dp(this, 5);
                    p.setLayoutParams(lp);
                    p.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) { switchTab(targetTab); }
                    });
                    row2.addView(p);
                }
                musicRows.addView(row2);
                subHeaderBox.addView(musicRows);
                if (musicFilter != MUSIC_FOLDERS) {
                    String title;
                    if (musicFilter == MUSIC_DOWNLOADS) title = "Downloaded Music";
                    else if (musicFilter == MUSIC_RECENT) title = "Recent Music";
                    else if (musicFilter == MUSIC_ARTISTS) title = "By Artist";
                    else if (musicFilter == MUSIC_ALBUMS) title = "By Album";
                    else if (musicFilter == MUSIC_FAVS) title = "Favourite Music";
                    else title = "All Music";
                    addPlayAllStrip(title, getFilteredMusicItems());
                }
            }

        } else if (activeTab == TAB_PLAYLISTS) {
            if (openedPlaylist != null) {
                final boolean isPrivate = PlaylistStore.ID_PRIVATE.equals(openedPlaylist.id);
                final boolean isFavourite = PlaylistStore.ID_FAVOURITE.equals(openedPlaylist.id);
                LinearLayout bar = new LinearLayout(this);
                bar.setOrientation(LinearLayout.HORIZONTAL);
                bar.setGravity(Gravity.CENTER_VERTICAL);

                TextView back = UiHelper.makePill(this, "← Playlists", false);
                back.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        openedPlaylist = null;
                        privateUnlocked = false;
                        rebuildSubHeader();
                        rebuildVisibleRows();
                    }
                });
                bar.addView(back);

                TextView pname = new TextView(this);
                pname.setText(isPrivate ? "🔒 Private" : (isFavourite ? "★ Favourite" : openedPlaylist.name));
                pname.setTextColor(UiHelper.TEXT_PRIMARY);
                pname.setTextSize(15);
                pname.setTypeface(null, Typeface.BOLD);
                pname.setSingleLine(true);
                LinearLayout.LayoutParams pnLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                pnLp.leftMargin = UiHelper.dp(this, 8);
                pname.setLayoutParams(pnLp);
                bar.addView(pname);

                TextView addBtn = UiHelper.makePill(this, isPrivate ? "+ Add Videos" : "+ Add", false);
                addBtn.setVisibility(openedPlaylist.isSmart ? View.GONE : View.VISIBLE);
                addBtn.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (isPrivate) showAddVideosToPrivateDialog();
                        else showAddMediaToPlaylistDialog(openedPlaylist);
                    }
                });
                bar.addView(addBtn);

                TextView playBtn = UiHelper.makePill(this, "▶ Play", true);
                LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                pbLp.leftMargin = UiHelper.dp(this, 6);
                playBtn.setLayoutParams(pbLp);
                playBtn.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { openPlayer(getPlaylistMedia(openedPlaylist), 0); }
                });
                bar.addView(playBtn);
                subHeaderBox.addView(bar);

                if (isFavourite) {
                    int[] counts = countFavouriteSplit(openedPlaylist);
                    LinearLayout favRow = new LinearLayout(this);
                    favRow.setOrientation(LinearLayout.HORIZONTAL);
                    LinearLayout.LayoutParams frLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    frLp.topMargin = UiHelper.dp(this, 8);
                    favRow.setLayoutParams(frLp);

                    TextView vidTab = UiHelper.makePill(this, "🎬 Videos (" + counts[0] + ")",
                            favFilter == FAV_FILTER_VIDEO);
                    LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    vl.rightMargin = UiHelper.dp(this, 6);
                    vidTab.setLayoutParams(vl);
                    vidTab.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            favFilter = FAV_FILTER_VIDEO;
                            rebuildSubHeader();
                            rebuildVisibleRows();
                        }
                    });
                    favRow.addView(vidTab);

                    TextView musTab = UiHelper.makePill(this, "♫ Music (" + counts[1] + ")",
                            favFilter == FAV_FILTER_MUSIC);
                    musTab.setLayoutParams(new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    musTab.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            favFilter = FAV_FILTER_MUSIC;
                            rebuildSubHeader();
                            rebuildVisibleRows();
                        }
                    });
                    favRow.addView(musTab);
                    subHeaderBox.addView(favRow);
                }

                if (isPrivate) {
                    LinearLayout privActions = new LinearLayout(this);
                    privActions.setOrientation(LinearLayout.HORIZONTAL);
                    LinearLayout.LayoutParams paLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    paLp.topMargin = UiHelper.dp(this, 8);
                    privActions.setLayoutParams(paLp);

                    TextView lockBtn = UiHelper.makePill(this, "🔒 Lock Now", false);
                    LinearLayout.LayoutParams lbLp = new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    lbLp.rightMargin = UiHelper.dp(this, 6);
                    lockBtn.setLayoutParams(lbLp);
                    lockBtn.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) { lockPrivateVault(); }
                    });
                    privActions.addView(lockBtn);

                    TextView pinBtn = UiHelper.makePill(this, "🔑 Change 4-Digit PIN", false);
                    pinBtn.setLayoutParams(new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    pinBtn.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            showSetPinDialog(true, null);
                        }
                    });
                    privActions.addView(pinBtn);
                    subHeaderBox.addView(privActions);
                }
            } else {
                addProHeroCard("★",
                        "Collections & Vault",
                        playlistStore.getAll().size() + " playlists • 4-Digit PIN Private Vault",
                        UiHelper.withAlpha(UiHelper.AMBER, UiHelper.isLightTheme(this) ? 35 : 46),
                        UiHelper.withAlpha(UiHelper.PURPLE, UiHelper.isLightTheme(this) ? 30 : 40),
                        UiHelper.AMBER,
                        "+ New Playlist", new Runnable() {
                            @Override public void run() { showCreatePlaylistDialog(null); }
                        },
                        null, null);
            }

        } else if (activeTab == TAB_IPTV) {
            final String curCountryCode = iptvStore.getActiveCountryCode();
            final String curCountryName = iptvStore.getActiveCountryName();
            final String curCountryFlag = iptvStore.getActiveCountryFlag();
            ensureActiveCountryChannelsLoaded(curCountryCode, curCountryName);
            int favCount = iptvStore.getFavouriteUrls().size();
            int totalCh = "IN".equalsIgnoreCase(curCountryCode)
                    ? iptvStore.getTotalChannelCount()
                    : iptvCountryChannels.size();

            // 1. MovieBox-Tv Header: [4dp red bar] Live TV  {N} channels     [🌐 🇮🇳 IN ▾] [📂] [⚙]
            LinearLayout hdrRow = new LinearLayout(this);
            hdrRow.setOrientation(LinearLayout.HORIZONTAL);
            hdrRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams hrLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            hrLp.topMargin = UiHelper.dp(this, 2);
            hdrRow.setLayoutParams(hrLp);

            View redBar = new View(this);
            redBar.setBackground(UiHelper.roundRectPx(this, MB_CINEMATIC_RED, 2));
            LinearLayout.LayoutParams rbLp = new LinearLayout.LayoutParams(
                    UiHelper.dp(this, 4), UiHelper.dp(this, 20));
            rbLp.rightMargin = UiHelper.dp(this, 8);
            redBar.setLayoutParams(rbLp);
            hdrRow.addView(redBar);

            TextView liveTitle = new TextView(this);
            liveTitle.setText("Live TV");
            liveTitle.setTextColor(Color.WHITE);
            liveTitle.setTextSize(19.5f);
            liveTitle.setTypeface(null, Typeface.BOLD);
            hdrRow.addView(liveTitle);

            TextView liveBadgeTv = new TextView(this);
            liveBadgeTv.setText("● LIVE");
            liveBadgeTv.setTextColor(Color.parseColor("#FF5C6C"));
            liveBadgeTv.setTextSize(9.5f);
            liveBadgeTv.setTypeface(null, Typeface.BOLD);
            liveBadgeTv.setLetterSpacing(0.06f);
            liveBadgeTv.setPadding(UiHelper.dp(this, 6), UiHelper.dp(this, 2),
                    UiHelper.dp(this, 6), UiHelper.dp(this, 2));
            liveBadgeTv.setBackground(UiHelper.borderedRectPx(
                    this, Color.argb(42, 229, 9, 20), Color.argb(135, 229, 9, 20), 1, 8));
            LinearLayout.LayoutParams lbLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lbLp.leftMargin = UiHelper.dp(this, 7);
            liveBadgeTv.setLayoutParams(lbLp);
            hdrRow.addView(liveBadgeTv);

            TextView chCountTv = new TextView(this);
            chCountTv.setText(iptvCountryLoading ? "syncing…" : (totalCh + " ch"));
            chCountTv.setTextColor(MB_TEXT_SEC);
            chCountTv.setTextSize(11.5f);
            LinearLayout.LayoutParams ccLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            ccLp.leftMargin = UiHelper.dp(this, 7);
            chCountTv.setLayoutParams(ccLp);
            hdrRow.addView(chCountTv);

            // Country Picker Pill (MovieBox-Tv style)
            TextView countryPill = new TextView(this);
            String codeShort = IptvStore.COUNTRY_FAST.equalsIgnoreCase(curCountryCode) ? "FAST"
                    : (IptvStore.COUNTRY_INDIA_PUBLIC.equalsIgnoreCase(curCountryCode) ? "IN (PUB)" : curCountryCode);
            countryPill.setText(curCountryFlag + " " + codeShort + " ▾");
            countryPill.setTextColor(Color.WHITE);
            countryPill.setTextSize(11.2f);
            countryPill.setTypeface(null, Typeface.BOLD);
            countryPill.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 6),
                    UiHelper.dp(this, 10), UiHelper.dp(this, 6));
            countryPill.setBackground(UiHelper.borderedRectPx(
                    this, MB_OBSIDIAN_CARD, Color.argb(95, 229, 9, 20), 1, 20));
            UiHelper.attachTvFocusHighlight(countryPill, 20);
            UiHelper.attachPressScale(countryPill);
            countryPill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showIptvCountryPickerDialog(); }
            });
            hdrRow.addView(countryPill);

            TextView refreshBtn = new TextView(this);
            refreshBtn.setText("↻");
            refreshBtn.setTextColor(Color.WHITE);
            refreshBtn.setTextSize(14f);
            refreshBtn.setTypeface(null, Typeface.BOLD);
            refreshBtn.setGravity(Gravity.CENTER);
            refreshBtn.setBackground(UiHelper.borderedRectPx(
                    this, MB_OBSIDIAN_CARD, Color.argb(65, 255, 255, 255), 1, 14));
            LinearLayout.LayoutParams rfLp = new LinearLayout.LayoutParams(
                    UiHelper.dp(this, 30), UiHelper.dp(this, 30));
            rfLp.leftMargin = UiHelper.dp(this, 5);
            refreshBtn.setLayoutParams(rfLp);
            refreshBtn.setContentDescription("Refresh Live TV channels");
            UiHelper.attachTvFocusHighlight(refreshBtn, 14);
            UiHelper.attachPressScale(refreshBtn);
            refreshBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if ("IN".equalsIgnoreCase(iptvStore.getActiveCountryCode())) {
                        syncIptvChannelsAsync(false);
                    } else {
                        forceRefreshCountryChannels(iptvStore.getActiveCountryCode(), iptvStore.getActiveCountryName());
                    }
                }
            });
            hdrRow.addView(refreshBtn);

            TextView importFileBtn = new TextView(this);
            importFileBtn.setText("📂");
            importFileBtn.setTextSize(12.5f);
            importFileBtn.setGravity(Gravity.CENTER);
            importFileBtn.setBackground(UiHelper.borderedRectPx(
                    this, MB_OBSIDIAN_CARD, Color.argb(65, 255, 255, 255), 1, 14));
            LinearLayout.LayoutParams ifLp = new LinearLayout.LayoutParams(
                    UiHelper.dp(this, 30), UiHelper.dp(this, 30));
            ifLp.leftMargin = UiHelper.dp(this, 5);
            importFileBtn.setLayoutParams(ifLp);
            importFileBtn.setContentDescription("Import M3U or JSON file into IPTV");
            UiHelper.attachTvFocusHighlight(importFileBtn, 14);
            UiHelper.attachPressScale(importFileBtn);
            importFileBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openIptvFilePicker(); }
            });
            hdrRow.addView(importFileBtn);

            ImageView gearBtn = new ImageView(this);
            gearBtn.setScaleType(ImageView.ScaleType.CENTER);
            gearBtn.setImageDrawable(UiHelper.makeSettingsGearDrawable(this, 16, Color.WHITE));
            gearBtn.setBackground(UiHelper.borderedRectPx(
                    this, MB_OBSIDIAN_CARD, Color.argb(65, 255, 255, 255), 1, 14));
            LinearLayout.LayoutParams gbLp = new LinearLayout.LayoutParams(
                    UiHelper.dp(this, 30), UiHelper.dp(this, 30));
            gbLp.leftMargin = UiHelper.dp(this, 5);
            gearBtn.setLayoutParams(gbLp);
            gearBtn.setContentDescription("Open IPTV Settings, M3U file, EPG & source URLs");
            UiHelper.attachTvFocusHighlight(gearBtn, 14);
            UiHelper.attachPressScale(gearBtn);
            gearBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openIptvSettingsScreen(); }
            });
            hdrRow.addView(gearBtn);
            subHeaderBox.addView(hdrRow);

            // 1b. One-Tap Quick Source Switcher (India / Regional & Public / FAST TV / Favourites)
            android.widget.HorizontalScrollView qsScroll = new android.widget.HorizontalScrollView(this);
            qsScroll.setHorizontalScrollBarEnabled(false);
            LinearLayout.LayoutParams qssLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            qssLp.topMargin = UiHelper.dp(this, 7);
            qsScroll.setLayoutParams(qssLp);
            LinearLayout qsRow = new LinearLayout(this);
            qsRow.setOrientation(LinearLayout.HORIZONTAL);
            final String[][] quickLists = {
                    {"IN", "India", "🇮🇳", "🇮🇳 India"},
                    {IptvStore.COUNTRY_INDIA_PUBLIC, "India — Regional & Public", "📺", "📺 Regional"},
                    {IptvStore.COUNTRY_FAST, "Free FAST TV", "🎬", "🎬 FAST TV"},
                    {"__FAV__", "Favourites", "★", "★ Fav (" + favCount + ")"}
            };
            for (final String[] ql : quickLists) {
                final boolean isFavChip = "__FAV__".equals(ql[0]);
                boolean active = isFavChip ? iptvFavOnly : (!iptvFavOnly && ql[0].equalsIgnoreCase(curCountryCode));
                TextView pill = new TextView(this);
                pill.setText(ql[3]);
                pill.setTextSize(11.3f);
                pill.setTypeface(null, Typeface.BOLD);
                pill.setTextColor(active ? Color.WHITE : Color.parseColor("#CFD6E4"));
                pill.setPadding(UiHelper.dp(this, 11), UiHelper.dp(this, 5),
                        UiHelper.dp(this, 11), UiHelper.dp(this, 5));
                pill.setBackground(active
                        ? UiHelper.borderedRectPx(this, Color.parseColor("#E50914"), Color.argb(180, 255, 110, 120), 1, 18)
                        : UiHelper.borderedRectPx(this, Color.parseColor("#181A24"), Color.argb(46, 255, 255, 255), 1, 18));
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                plp.rightMargin = UiHelper.dp(this, 6);
                pill.setLayoutParams(plp);
                UiHelper.attachPressScale(pill);
                UiHelper.attachTvFocusHighlight(pill, 18);
                pill.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (isFavChip) {
                            iptvFavOnly = !iptvFavOnly;
                            iptvViewMode = 1;
                            rebuildSubHeader();
                            rebuildVisibleRows();
                        } else {
                            iptvStore.setActiveCountry(ql[0], ql[1], ql[2]);
                            iptvCategoryFilter = "All";
                            iptvFavOnly = false;
                            iptvViewMode = 1;
                            iptvLoadedCountryCode = "";
                            iptvCountryChannels.clear();
                            rebuildSubHeader();
                            rebuildVisibleRows();
                        }
                    }
                });
                qsRow.addView(pill);
            }
            qsScroll.addView(qsRow);
            subHeaderBox.addView(qsScroll);

            // 2. MovieBox-Tv Inline Search Bar (rounded 12dp ObsidianCard)
            LinearLayout searchBox = new LinearLayout(this);
            searchBox.setOrientation(LinearLayout.HORIZONTAL);
            searchBox.setGravity(Gravity.CENTER_VERTICAL);
            searchBox.setBackground(UiHelper.borderedRectPx(
                    this, MB_OBSIDIAN_CARD, Color.argb(55, 255, 255, 255), 1, 12));
            searchBox.setPadding(UiHelper.dp(this, 11), UiHelper.dp(this, 2),
                    UiHelper.dp(this, 6), UiHelper.dp(this, 2));
            LinearLayout.LayoutParams sbWrapLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 40));
            sbWrapLp.topMargin = UiHelper.dp(this, 7);
            searchBox.setLayoutParams(sbWrapLp);

            TextView sIco = new TextView(this);
            sIco.setText("🔍");
            sIco.setTextSize(12.5f);
            sIco.setTextColor(MB_TEXT_SEC);
            searchBox.addView(sIco);

            final EditText liveSearchEt = new EditText(this);
            liveSearchEt.setHint("Search channel…");
            liveSearchEt.setHintTextColor(MB_TEXT_SEC);
            liveSearchEt.setTextColor(Color.WHITE);
            liveSearchEt.setTextSize(13f);
            liveSearchEt.setSingleLine(true);
            liveSearchEt.setBackground(null);
            liveSearchEt.setText(iptvInlineSearch);
            liveSearchEt.setSelection(liveSearchEt.getText().length());
            LinearLayout.LayoutParams lseLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            lseLp.leftMargin = UiHelper.dp(this, 8);
            liveSearchEt.setLayoutParams(lseLp);
            searchBox.addView(liveSearchEt);

            final TextView clearLiveBtn = new TextView(this);
            clearLiveBtn.setText("✕");
            clearLiveBtn.setTextColor(MB_TEXT_SEC);
            clearLiveBtn.setTextSize(13f);
            clearLiveBtn.setGravity(Gravity.CENTER);
            clearLiveBtn.setPadding(UiHelper.dp(this, 8), 0, UiHelper.dp(this, 8), 0);
            clearLiveBtn.setVisibility(iptvInlineSearch.isEmpty() ? View.GONE : View.VISIBLE);
            clearLiveBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    liveSearchEt.setText("");
                }
            });
            searchBox.addView(clearLiveBtn);

            liveSearchEt.addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    iptvInlineSearch = s != null ? s.toString().trim() : "";
                    clearLiveBtn.setVisibility(iptvInlineSearch.isEmpty() ? View.GONE : View.VISIBLE);
                    rebuildVisibleRows();
                }
                @Override public void afterTextChanged(android.text.Editable s) {}
            });
            subHeaderBox.addView(searchBox);

            // 3. MovieBox-Tv Horizontal Category Chips Bar (CinematicRed active pill)
            HorizontalScrollView catScroll = new HorizontalScrollView(this);
            catScroll.setHorizontalScrollBarEnabled(false);
            LinearLayout.LayoutParams csLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            csLp.topMargin = UiHelper.dp(this, 7);
            catScroll.setLayoutParams(csLp);
            LinearLayout chips = new LinearLayout(this);
            chips.setOrientation(LinearLayout.HORIZONTAL);
            chips.setGravity(Gravity.CENTER_VERTICAL);

            // Core view chips: All | ★ Fav | EPG | Categories
            final String[] fixedIds = {"__ALL__", "__FAV__", "__EPG__", "__CATEGORIES__"};
            final String[] fixedLabels = {
                    "All",
                    favCount > 0 ? ("★ Fav " + favCount) : "★ Fav",
                    "EPG",
                    "Categories"
            };
            for (int i = 0; i < fixedIds.length; i++) {
                final String fid = fixedIds[i];
                boolean active;
                if ("__ALL__".equals(fid)) {
                    active = !iptvFavOnly && iptvViewMode == 1 && "All".equalsIgnoreCase(iptvCategoryFilter);
                } else if ("__FAV__".equals(fid)) {
                    active = iptvFavOnly && iptvViewMode != 2;
                } else if ("__EPG__".equals(fid)) {
                    active = iptvViewMode == 2;
                } else {
                    active = !iptvFavOnly && iptvViewMode == 0;
                }
                TextView p = makeMovieBoxChip(fixedLabels[i], active);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) lp.leftMargin = UiHelper.dp(this, 7);
                p.setLayoutParams(lp);
                p.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if ("__ALL__".equals(fid)) {
                            iptvFavOnly = false;
                            iptvViewMode = 1;
                            iptvCategoryFilter = "All";
                        } else if ("__FAV__".equals(fid)) {
                            iptvFavOnly = true;
                            iptvViewMode = 1;
                            iptvCategoryFilter = "All";
                        } else if ("__EPG__".equals(fid)) {
                            iptvFavOnly = false;
                            iptvViewMode = 2;
                            if (!epgStore.hasProgramsCached()) syncEpgAsync();
                        } else {
                            iptvFavOnly = false;
                            iptvViewMode = 0;
                            iptvCategoryFilter = "All";
                        }
                        rebuildSubHeader();
                        rebuildVisibleRows();
                    }
                });
                chips.addView(p);
            }

            if (iptvViewMode != 2 && !iptvFavOnly) {
                List<String> dynamicCats = getActiveIptvCategories();
                for (int i = 0; i < dynamicCats.size(); i++) {
                    final String cName = dynamicCats.get(i);
                    boolean selected = iptvViewMode == 1 && cName.equalsIgnoreCase(iptvCategoryFilter);
                    TextView p = makeMovieBoxChip(cName, selected);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.leftMargin = UiHelper.dp(this, 7);
                    p.setLayoutParams(lp);
                    p.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            iptvFavOnly = false;
                            iptvViewMode = 1;
                            iptvCategoryFilter = cName;
                            rebuildSubHeader();
                            rebuildVisibleRows();
                        }
                    });
                    chips.addView(p);
                }
            }
            catScroll.addView(chips);
            subHeaderBox.addView(catScroll);

            if (iptvViewMode == 2) {
                LinearLayout epgBar = new LinearLayout(this);
                epgBar.setOrientation(LinearLayout.HORIZONTAL);
                epgBar.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams ebLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                ebLp.topMargin = UiHelper.dp(this, 6);
                epgBar.setLayoutParams(ebLp);

                TextView dayChip = makeMiniChip(epgDayOffset == 0 ? "Today ▾" : "Tomorrow ▾", false);
                dayChip.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        epgDayOffset = (epgDayOffset == 0) ? 1 : 0;
                        rebuildSubHeader();
                        rebuildVisibleRows();
                    }
                });
                epgBar.addView(dayChip);

                TextView nowChip = makeMiniChip("Now", epgLiveOnly);
                LinearLayout.LayoutParams ncLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                ncLp.leftMargin = UiHelper.dp(this, 5);
                nowChip.setLayoutParams(ncLp);
                nowChip.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        epgLiveOnly = !epgLiveOnly;
                        rebuildSubHeader();
                        rebuildVisibleRows();
                    }
                });
                epgBar.addView(nowChip);

                View sp = new View(this);
                sp.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
                epgBar.addView(sp);

                TextView addEpgBtn = new TextView(this);
                addEpgBtn.setText(epgSyncing ? "Syncing…" : (epgStore.hasProgramsCached() ? "↻ EPG" : "+ EPG"));
                addEpgBtn.setTextColor(Color.WHITE);
                addEpgBtn.setTextSize(10f);
                addEpgBtn.setTypeface(null, Typeface.BOLD);
                addEpgBtn.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 5),
                        UiHelper.dp(this, 10), UiHelper.dp(this, 5));
                addEpgBtn.setBackground(UiHelper.roundRectPx(this, MB_CINEMATIC_RED, 12));
                addEpgBtn.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { showAddEpgDialog(); }
                });
                epgBar.addView(addEpgBtn);
                subHeaderBox.addView(epgBar);
            } else if ("IN".equalsIgnoreCase(curCountryCode)) {
                List<IptvStore.Channel> recentChs = iptvStore.getRecentChannels(8);
                if (!iptvFavOnly && !recentChs.isEmpty() && iptvInlineSearch.isEmpty()) {
                    HorizontalScrollView recScroll = new HorizontalScrollView(this);
                    recScroll.setHorizontalScrollBarEnabled(false);
                    LinearLayout.LayoutParams rsLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rsLp.topMargin = UiHelper.dp(this, 5);
                    recScroll.setLayoutParams(rsLp);

                    LinearLayout recRow = new LinearLayout(this);
                    recRow.setOrientation(LinearLayout.HORIZONTAL);
                    recRow.setGravity(Gravity.CENTER_VERTICAL);
                    TextView recLbl = new TextView(this);
                    recLbl.setText("🕒");
                    recLbl.setTextColor(MB_TEXT_SEC);
                    recLbl.setTextSize(10f);
                    LinearLayout.LayoutParams rlLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rlLp.rightMargin = UiHelper.dp(this, 4);
                    recLbl.setLayoutParams(rlLp);
                    recRow.addView(recLbl);
                    for (int i = 0; i < recentChs.size(); i++) {
                        final IptvStore.Channel rc = recentChs.get(i);
                        TextView pill = makeMiniChip(rc.name, false);
                        pill.setTextSize(9.2f);
                        LinearLayout.LayoutParams rpLp = new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        if (i > 0) rpLp.leftMargin = UiHelper.dp(this, 4);
                        pill.setLayoutParams(rpLp);
                        pill.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) { playIptvChannel(rc); }
                        });
                        recRow.addView(pill);
                    }
                    recScroll.addView(recRow);
                    subHeaderBox.addView(recScroll);
                }
            }

        } else if (activeTab == TAB_RADIO) {
            String locSuffix = ("📍 Local".equals(radioCategory) && !radioCountryCode.isEmpty())
                    ? (" • Local (" + radioCountryName + ")")
                    : (!radioCountryCode.isEmpty() && "Country".equals(radioCategory) ? " • " + radioCountryName : "");
            String noteSuffix = (radioFallbackNote != null && !radioFallbackNote.isEmpty())
                    ? (" • " + radioFallbackNote) : " • Stream & Record live FM/AM";
            String subDesc = radioStations.size() + " stations" + locSuffix + noteSuffix;
            addProHeroCard("📻",
                    "Live Radio • Global Directory",
                    subDesc,
                    UiHelper.withAlpha(Color.parseColor("#10B981"), UiHelper.isLightTheme(this) ? 30 : 48),
                    UiHelper.withAlpha(UiHelper.ACCENT, UiHelper.isLightTheme(this) ? 28 : 42),
                    Color.parseColor("#6EE7B7"),
                    "🌍 " + (radioCountryCode.isEmpty() ? "Country" : radioCountryName), new Runnable() {
                        @Override public void run() { showRadioCountryPickerDialog(); }
                    },
                    "🔄 Refresh", new Runnable() {
                        @Override public void run() { loadRadioStationsAsync(); }
                    });

            HorizontalScrollView rScroll = new HorizontalScrollView(this);
            rScroll.setHorizontalScrollBarEnabled(false);
            LinearLayout.LayoutParams rsLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rsLp.topMargin = UiHelper.dp(this, 8);
            rScroll.setLayoutParams(rsLp);
            LinearLayout rChips = new LinearLayout(this);
            rChips.setOrientation(LinearLayout.HORIZONTAL);
            String countryChip = "🌍 " + (radioCountryCode.isEmpty() ? "Country" : radioCountryName);
            final String[] rCats = {"📍 Local", countryChip, "Top Global", "India", "Hindi", "News", "Lo-Fi", "Jazz", "★ Saved"};
            for (int i = 0; i < rCats.length; i++) {
                final int idx = i;
                final String rc = rCats[i];
                boolean selected = (idx == 1 && "Country".equals(radioCategory)) || rc.equals(radioCategory);
                TextView p = UiHelper.makePill(this, rc, selected);
                p.setTextSize(11f);
                p.setMinHeight(UiHelper.dp(this, 40));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) lp.leftMargin = UiHelper.dp(this, 6);
                p.setLayoutParams(lp);
                p.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        radioFallbackNote = "";
                        if (idx == 1) {
                            showRadioCountryPickerDialog();
                        } else {
                            radioCategory = rc;
                            rebuildSubHeader();
                            loadRadioStationsAsync();
                        }
                    }
                });
                rChips.addView(p);
            }
            rScroll.addView(rChips);
            subHeaderBox.addView(rScroll);
            String curRadioKey = radioCategory + "|" + radioCountryCode + "|" + searchQuery;
            if (radioStations.isEmpty() && !radioLoading && !curRadioKey.equals(radioLastFetchedKey)) {
                loadRadioStationsAsync();
            }

        } else if (activeTab == TAB_ALL) {
            LinearLayout chips = new LinearLayout(this);
            chips.setOrientation(LinearLayout.HORIZONTAL);
            String[] sLabels = {"Newest", "Name", "Size", "Duration"};
            for (int i = 0; i < 4; i++) {
                final int idx = i;
                TextView p = UiHelper.makePill(this, sLabels[i], allSort == idx);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (i > 0) lp.leftMargin = UiHelper.dp(this, 6);
                p.setLayoutParams(lp);
                p.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        allSort = idx;
                        if (settings != null) settings.setDefaultAllVideoSort(idx);
                        rebuildSubHeader();
                        rebuildVisibleRows();
                    }
                });
                chips.addView(p);
            }
            subHeaderBox.addView(chips);
            addPlayAllStrip("All Videos", getFilteredAllVideos());
            if (Build.VERSION.SDK_INT >= 30 && !MediaRepository.hasAllFilesAccess(this)) {
                addLegacyFormatAccessStrip();
            }
        }
    }

    private void addFolderBreadcrumb(String backLabel, FolderItem folder, final List<VideoItem> items, final Runnable onBack) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = UiHelper.makePill(this, backLabel, false);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onBack.run(); }
        });
        bar.addView(back);

        LinearLayout nameCol = new LinearLayout(this);
        nameCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams fnLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        fnLp.leftMargin = UiHelper.dp(this, 10);
        fnLp.rightMargin = UiHelper.dp(this, 8);
        nameCol.setLayoutParams(fnLp);

        String rawName = folder.name != null ? folder.name : "Folder";
        String parentTrail = "";
        String currentLeaf = rawName;
        int lastSep = rawName.lastIndexOf(" › ");
        if (lastSep > 0) {
            parentTrail = rawName.substring(0, lastSep);
            currentLeaf = rawName.substring(lastSep + 3);
        }
        if (!parentTrail.isEmpty()) {
            TextView pathTv = new TextView(this);
            pathTv.setText(parentTrail);
            pathTv.setTextColor(UiHelper.TEXT_SECONDARY);
            pathTv.setTextSize(10.5f);
            pathTv.setSingleLine(true);
            pathTv.setEllipsize(TextUtils.TruncateAt.START);
            nameCol.addView(pathTv);
        }

        TextView fname = new TextView(this);
        int count = items != null ? items.size() : folder.videos.size();
        fname.setText(currentLeaf + " (" + count + ")");
        fname.setTextColor(UiHelper.TEXT_PRIMARY);
        fname.setTextSize(14.5f);
        fname.setTypeface(null, Typeface.BOLD);
        fname.setMaxLines(2);
        fname.setEllipsize(TextUtils.TruncateAt.END);
        nameCol.addView(fname);
        bar.addView(nameCol);

        TextView playBtn = UiHelper.makePill(this, "▶ Play All", true);
        playBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (multiSelectMode && !selectedDeleteUris.isEmpty()) {
                    playSelectedMedia();
                } else {
                    openPlayer(items, 0);
                }
            }
        });
        if (items != null && !items.isEmpty() && canShowMultiSelectForCurrentTab()) {
            TextView selBtn = UiHelper.makePill(this, "☑ Select", false);
            selBtn.setTextSize(10.5f);
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sLp.rightMargin = UiHelper.dp(this, 6);
            selBtn.setLayoutParams(sLp);
            selBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { enterMultiSelectMode(null); }
            });
            bar.addView(selBtn);
        }
        bar.addView(playBtn);
        subHeaderBox.addView(bar);
    }

    private void addProHeroCard(String icon, String title, String subtitle,
                                int startTint, int endTint, int accentTint,
                                String cta1Label, final Runnable cta1Action,
                                String cta2Label, final Runnable cta2Action) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(UiHelper.makeGradientCard(
                this,
                UiHelper.blendColor(UiHelper.BG_CARD, startTint, 0.45f),
                UiHelper.blendColor(UiHelper.BG_ELEVATED, endTint, 0.45f),
                UiHelper.blendColor(UiHelper.BORDER_SUBTLE, accentTint, 0.45f),
                1, 15));
        card.setElevation(UiHelper.dp(this, 1));
        card.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 7),
                UiHelper.dp(this, 8), UiHelper.dp(this, 7));

        TextView iconTv = new TextView(this);
        iconTv.setText(icon);
        iconTv.setTextSize(16);
        iconTv.setGravity(Gravity.CENTER);
        iconTv.setBackground(UiHelper.makeGradientPill(
                this,
                UiHelper.withAlpha(accentTint, UiHelper.isLightTheme(this) ? 45 : 65),
                UiHelper.withAlpha(UiHelper.PURPLE, UiHelper.isLightTheme(this) ? 30 : 48),
                UiHelper.withAlpha(accentTint, 120), 12));
        iconTv.setLayoutParams(new LinearLayout.LayoutParams(
                UiHelper.dp(this, 34), UiHelper.dp(this, 34)));
        card.addView(iconTv);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tcLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tcLp.leftMargin = UiHelper.dp(this, 10);
        tcLp.rightMargin = UiHelper.dp(this, 6);
        textCol.setLayoutParams(tcLp);

        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextColor(UiHelper.TEXT_PRIMARY);
        titleTv.setTextSize(12.5f);
        titleTv.setTypeface(null, Typeface.BOLD);
        titleTv.setSingleLine(true);
        textCol.addView(titleTv);

        TextView subTv = new TextView(this);
        subTv.setText(subtitle);
        subTv.setTextColor(UiHelper.TEXT_SECONDARY);
        subTv.setTextSize(9.5f);
        subTv.setSingleLine(true);
        subTv.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(subTv);
        card.addView(textCol);

        if (cta1Label != null && cta1Action != null) {
            TextView b1 = UiHelper.makePill(this, cta1Label, true);
            b1.setTextSize(10.5f);
            b1.setPadding(UiHelper.dp(this, 9), UiHelper.dp(this, 5), UiHelper.dp(this, 9), UiHelper.dp(this, 5));
            b1.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { cta1Action.run(); }
            });
            card.addView(b1);
        }
        if (cta2Label != null && cta2Action != null) {
            TextView b2 = UiHelper.makePill(this, cta2Label, false);
            b2.setTextSize(10.5f);
            b2.setPadding(UiHelper.dp(this, 9), UiHelper.dp(this, 5), UiHelper.dp(this, 9), UiHelper.dp(this, 5));
            LinearLayout.LayoutParams b2Lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            b2Lp.leftMargin = UiHelper.dp(this, 5);
            b2.setLayoutParams(b2Lp);
            b2.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { cta2Action.run(); }
            });
            card.addView(b2);
        }
        subHeaderBox.addView(card);
    }

    private void addPlayAllStrip(String label, final List<VideoItem> list) {
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 13));
        strip.setElevation(UiHelper.dp(this, 2));
        strip.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 6),
                UiHelper.dp(this, 8), UiHelper.dp(this, 6));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = UiHelper.dp(this, 8);
        strip.setLayoutParams(sLp);

        TextView countTv = new TextView(this);
        countTv.setText(label + " • " + list.size() + " items");
        countTv.setTextColor(UiHelper.TEXT_PRIMARY);
        countTv.setTextSize(12);
        countTv.setTypeface(null, Typeface.BOLD);
        countTv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        strip.addView(countTv);

        if (!list.isEmpty()) {
            if (canShowMultiSelectForCurrentTab()) {
                TextView selBtn = UiHelper.makePill(this, "☑ Select", false);
                selBtn.setTextSize(11);
                selBtn.setPadding(UiHelper.dp(this, 9), UiHelper.dp(this, 4), UiHelper.dp(this, 9), UiHelper.dp(this, 4));
                LinearLayout.LayoutParams slLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                slLp.rightMargin = UiHelper.dp(this, 6);
                selBtn.setLayoutParams(slLp);
                selBtn.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { enterMultiSelectMode(null); }
                });
                strip.addView(selBtn);
            }
            TextView shufBtn = UiHelper.makePill(this, "🔀", false);
            shufBtn.setTextSize(11);
            shufBtn.setPadding(UiHelper.dp(this, 9), UiHelper.dp(this, 4), UiHelper.dp(this, 9), UiHelper.dp(this, 4));
            LinearLayout.LayoutParams shLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            shLp.rightMargin = UiHelper.dp(this, 6);
            shufBtn.setLayoutParams(shLp);
            shufBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    List<VideoItem> target = (multiSelectMode && !selectedDeleteUris.isEmpty())
                            ? getSelectedMediaItems() : list;
                    List<VideoItem> copy = new ArrayList<>(target);
                    Collections.shuffle(copy);
                    openPlayer(copy, 0);
                }
            });
            strip.addView(shufBtn);

            TextView playAll = UiHelper.makePill(this, "▶ Play All", true);
            playAll.setTextSize(11);
            playAll.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 4), UiHelper.dp(this, 10), UiHelper.dp(this, 4));
            playAll.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    List<VideoItem> target = (multiSelectMode && !selectedDeleteUris.isEmpty())
                            ? getSelectedMediaItems() : list;
                    openPlayer(target, 0);
                }
            });
            strip.addView(playAll);
        }
        subHeaderBox.addView(strip);
    }

    private List<VideoItem> getFilteredRecentVideos() {
        List<VideoItem> source = (recentFilter == RECENT_DOWNLOADS)
                ? library.recentDownloads : library.recentVideos;
        long nowSec = System.currentTimeMillis() / 1000L;
        List<VideoItem> out = new ArrayList<>();
        for (VideoItem v : source) {
            long t = Math.max(v.dateAddedSec, v.dateModifiedSec);
            if (recentFilter == RECENT_7D && (nowSec - t) > 7L * 86400L) continue;
            if (recentFilter == RECENT_TODAY && (nowSec - t) > 86400L) continue;
            if (matchesSearch(v)) out.add(v);
        }
        return out;
    }

    private void rebuildFolderTree() {
        String prevKey = (currentTreeFolder != null) ? currentTreeFolder.key : null;
        rootFolderNode = MediaRepository.buildFolderTree(library, folderMediaFilter);
        if (prevKey != null) {
            FolderItem restored = MediaRepository.findFolderNodeByKey(rootFolderNode, prevKey);
            currentTreeFolder = (restored != null) ? restored : rootFolderNode;
        } else {
            currentTreeFolder = rootFolderNode;
        }
    }

    private String folderOrderScope() {
        if (activeTab == TAB_MUSIC) return "music";
        return "video_" + folderMediaFilter + (settings != null && settings.isFolderHierarchyEnabled() ? "_tree" : "_flat");
    }

    private List<FolderItem> getFlatFolderListForFilter() {
        if (library == null) return Collections.emptyList();
        List<FolderItem> base;
        if (folderMediaFilter == 1) base = library.folders;
        else if (folderMediaFilter == 2) base = library.musicFolders;
        else base = library.allMediaFolders;
        return applyFolderManualOrder(base, folderOrderScope());
    }

    private List<FolderItem> applyFolderManualOrder(List<FolderItem> src, String scope) {
        List<FolderItem> out = new ArrayList<>(src);
        List<String> order = settings != null ? settings.getFolderManualOrder(scope) : null;
        if (order == null || order.isEmpty()) return out;
        final Map<String, Integer> rank = new HashMap<>();
        for (int i = 0; i < order.size(); i++) rank.put(order.get(i), Integer.valueOf(i));
        Collections.sort(out, new Comparator<FolderItem>() {
            @Override public int compare(FolderItem a, FolderItem b) {
                Integer ia = rank.get(a.key);
                Integer ib = rank.get(b.key);
                if (ia == null && ib == null) return 0;
                if (ia == null) return 1;
                if (ib == null) return -1;
                return ia.compareTo(ib);
            }
        });
        return out;
    }

    private void showFolderReorderMenu(final FolderItem folder) {
        if (folder == null || settings == null) return;
        final List<FolderItem> current = new ArrayList<>();
        if (activeTab == TAB_MUSIC) {
            current.addAll(applyFolderManualOrder(library.musicFolders, "music"));
        } else if (settings.isFolderHierarchyEnabled() && currentTreeFolder != null && currentTreeFolder.subfolders != null) {
            final String treeScope = "tree_" + (currentTreeFolder.key != null ? currentTreeFolder.key : "root");
            current.addAll(applyFolderManualOrder(currentTreeFolder.subfolders, treeScope));
            final int idxTree = indexOfFolderKey(current, folder.key);
            final List<String> optsTree = Arrays.asList("Move Up", "Move Down", "Move to Top", "Move to Bottom", "Reset Folder Order");
            new android.app.AlertDialog.Builder(this)
                    .setTitle(folder.name)
                    .setItems(optsTree.toArray(new String[0]), new android.content.DialogInterface.OnClickListener() {
                        @Override public void onClick(android.content.DialogInterface d, int which) {
                            if (which == 4) { settings.setFolderManualOrder(treeScope, new ArrayList<String>()); rebuildVisibleRows(); android.widget.Toast.makeText(MainActivity.this, "Folder order reset", android.widget.Toast.LENGTH_SHORT).show(); return; }
                            if (idxTree < 0) return;
                            int to = idxTree;
                            if (which == 0) to = Math.max(0, idxTree - 1);
                            else if (which == 1) to = Math.min(current.size() - 1, idxTree + 1);
                            else if (which == 2) to = 0;
                            else if (which == 3) to = current.size() - 1;
                            if (to == idxTree) return;
                            FolderItem moved = current.remove(idxTree);
                            current.add(to, moved);
                            List<String> keys = new ArrayList<>();
                            for (FolderItem f : current) keys.add(f.key);
                            settings.setFolderManualOrder(treeScope, keys);
                            rebuildVisibleRows();
                            android.widget.Toast.makeText(MainActivity.this, "Folder moved", android.widget.Toast.LENGTH_SHORT).show();
                        }
                    }).show();
            return;
        } else {
            current.addAll(getFlatFolderListForFilter());
        }
        final String scope = folderOrderScope();
        final int idx = indexOfFolderKey(current, folder.key);
        final List<String> opts = Arrays.asList("Move Up", "Move Down", "Move to Top", "Move to Bottom", "Reset Folder Order");
        new android.app.AlertDialog.Builder(this)
                .setTitle(folder.name)
                .setItems(opts.toArray(new String[0]), new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int which) {
                        if (which == 4) {
                            settings.setFolderManualOrder(scope, new ArrayList<String>());
                            rebuildVisibleRows();
                            android.widget.Toast.makeText(MainActivity.this, "Folder order reset", android.widget.Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (idx < 0) return;
                        int to = idx;
                        if (which == 0) to = Math.max(0, idx - 1);
                        else if (which == 1) to = Math.min(current.size() - 1, idx + 1);
                        else if (which == 2) to = 0;
                        else if (which == 3) to = current.size() - 1;
                        if (to == idx) return;
                        FolderItem moved = current.remove(idx);
                        current.add(to, moved);
                        List<String> keys = new ArrayList<>();
                        for (FolderItem f : current) keys.add(f.key);
                        settings.setFolderManualOrder(scope, keys);
                        rebuildVisibleRows();
                        android.widget.Toast.makeText(MainActivity.this, "Folder moved", android.widget.Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }

    private int indexOfFolderKey(List<FolderItem> list, String key) {
        if (key == null) return -1;
        for (int i = 0; i < list.size(); i++) {
            FolderItem f = list.get(i);
            if (f != null && key.equals(f.key)) return i;
        }
        return -1;
    }

    private String buildTreeBreadcrumb(FolderItem node) {
        if (node == null) return "Folders";
        List<String> parts = new ArrayList<>();
        FolderItem cur = node;
        while (cur != null && cur != rootFolderNode) {
            parts.add(0, cur.name);
            cur = cur.parent;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(" › ");
            sb.append(parts.get(i));
        }
        return sb.length() > 0 ? sb.toString() : "Folders";
    }

    private TextView makeMutedFolderBtn(String label, boolean active, View.OnClickListener click) {
        boolean light = UiHelper.isLightTheme(this);
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(10.5f);
        tv.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        tv.setSingleLine(true);
        tv.setGravity(Gravity.CENTER);
        tv.setMinHeight(UiHelper.dp(this, 32));
        tv.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 5),
                UiHelper.dp(this, 10), UiHelper.dp(this, 5));
        int bg = active
                ? (light ? Color.parseColor("#CBD5E1") : Color.parseColor("#334155"))
                : (light ? Color.parseColor("#F1F5F9") : Color.parseColor("#141B29"));
        int border = active
                ? (light ? Color.parseColor("#64748B") : Color.parseColor("#64748B"))
                : UiHelper.BORDER_SUBTLE;
        tv.setTextColor(active
                ? (light ? Color.parseColor("#0F172A") : Color.WHITE)
                : UiHelper.TEXT_SECONDARY);
        tv.setBackground(UiHelper.borderedRectPx(this, bg, border, 1, 10));
        tv.setFocusable(true);
        UiHelper.attachTvFocusHighlight(tv, 10);
        if (click != null) tv.setOnClickListener(click);
        return tv;
    }

    private void addFoldersHeroCard(String title, String subtitle,
                                    String fileBtnLabel,
                                    final Runnable addFolderAction,
                                    final Runnable openFileAction,
                                    final Runnable openStreamAction) {
        boolean light = UiHelper.isLightTheme(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(UiHelper.borderedRectPx(
                this,
                light ? Color.parseColor("#F8FAFC") : Color.parseColor("#111722"),
                UiHelper.BORDER_SUBTLE, 1, 14));
        card.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 9),
                UiHelper.dp(this, 10), UiHelper.dp(this, 9));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView iconTv = new TextView(this);
        iconTv.setText("📁");
        iconTv.setTextSize(15);
        iconTv.setGravity(Gravity.CENTER);
        iconTv.setBackground(UiHelper.borderedRectPx(
                this,
                light ? Color.parseColor("#E2E8F0") : Color.parseColor("#1E293B"),
                UiHelper.BORDER_SUBTLE, 1, 10));
        iconTv.setLayoutParams(new LinearLayout.LayoutParams(
                UiHelper.dp(this, 32), UiHelper.dp(this, 32)));
        topRow.addView(iconTv);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tcLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tcLp.leftMargin = UiHelper.dp(this, 9);
        textCol.setLayoutParams(tcLp);

        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextColor(UiHelper.TEXT_PRIMARY);
        titleTv.setTextSize(12.5f);
        titleTv.setTypeface(null, Typeface.BOLD);
        titleTv.setSingleLine(true);
        textCol.addView(titleTv);

        TextView subTv = new TextView(this);
        subTv.setText(subtitle);
        subTv.setTextColor(UiHelper.TEXT_SECONDARY);
        subTv.setTextSize(10f);
        subTv.setSingleLine(true);
        subTv.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(subTv);
        topRow.addView(textCol);
        card.addView(topRow);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = UiHelper.dp(this, 8);
        btnRow.setLayoutParams(brLp);

        TextView addBtn = makeMutedFolderBtn("＋ Add Folder", true, new View.OnClickListener() {
            @Override public void onClick(View v) { if (addFolderAction != null) addFolderAction.run(); }
        });
        addBtn.setLayoutParams(new LinearLayout.LayoutParams(0, UiHelper.dp(this, 34), 1f));
        btnRow.addView(addBtn);

        TextView fileBtn = makeMutedFolderBtn(fileBtnLabel, false, new View.OnClickListener() {
            @Override public void onClick(View v) { if (openFileAction != null) openFileAction.run(); }
        });
        LinearLayout.LayoutParams fbLp = new LinearLayout.LayoutParams(0, UiHelper.dp(this, 34), 1f);
        fbLp.leftMargin = UiHelper.dp(this, 6);
        fileBtn.setLayoutParams(fbLp);
        btnRow.addView(fileBtn);

        TextView streamBtn = makeMutedFolderBtn("🌐 Open Stream", false, new View.OnClickListener() {
            @Override public void onClick(View v) { if (openStreamAction != null) openStreamAction.run(); }
        });
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(0, UiHelper.dp(this, 34), 1f);
        sbLp.leftMargin = UiHelper.dp(this, 6);
        streamBtn.setLayoutParams(sbLp);
        streamBtn.setContentDescription("Open Network Stream");
        btnRow.addView(streamBtn);

        card.addView(btnRow);
        subHeaderBox.addView(card);
    }

    private void addFolderModeAndFilterStrip(final boolean hierarchy) {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = UiHelper.dp(this, 7);
        scroll.setLayoutParams(sLp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        String[] mLabels = {"All", "Videos", "Audio"};
        for (int i = 0; i < mLabels.length; i++) {
            final int idx = i;
            TextView pill = makeMutedFolderBtn(mLabels[i], folderMediaFilter == idx, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (folderMediaFilter == idx) return;
                    folderMediaFilter = idx;
                    settings.setFolderMediaFilter(idx);
                    rebuildFolderTree();
                    rebuildSubHeader();
                    rebuildVisibleRows();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, UiHelper.dp(this, 32));
            if (i > 0) lp.leftMargin = UiHelper.dp(this, 6);
            pill.setLayoutParams(lp);
            row.addView(pill);
        }

        TextView modeToggle = makeMutedFolderBtn(
                hierarchy ? "🌲 Hierarchy" : "▤ Flat List", hierarchy, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        boolean next = !settings.isFolderHierarchyEnabled();
                        settings.setFolderHierarchyEnabled(next);
                        openedFolder = null;
                        currentTreeFolder = rootFolderNode;
                        if (listView != null) listView.setSelection(0);
                        rebuildSubHeader();
                        rebuildVisibleRows();
                        Toast.makeText(MainActivity.this,
                                next ? "Folder Hierarchy View" : "Flat Folder List View",
                                Toast.LENGTH_SHORT).show();
                    }
                });
        LinearLayout.LayoutParams mtLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, UiHelper.dp(this, 32));
        mtLp.leftMargin = UiHelper.dp(this, 8);
        modeToggle.setLayoutParams(mtLp);
        row.addView(modeToggle);
        scroll.addView(row);
        subHeaderBox.addView(scroll);
    }

    private List<VideoItem> filterItemsBySearch(List<VideoItem> source) {
        List<VideoItem> out = new ArrayList<>();
        for (VideoItem v : source) {
            if (matchesSearch(v)) out.add(v);
        }
        return out;
    }

    private void addFolderSortChips() {
        boolean light = UiHelper.isLightTheme(this);
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        seg.setGravity(Gravity.CENTER_VERTICAL);
        seg.setPadding(UiHelper.dp(this, 3), UiHelper.dp(this, 3),
                UiHelper.dp(this, 3), UiHelper.dp(this, 3));
        seg.setBackground(UiHelper.borderedRectPx(
                this,
                light ? Color.parseColor("#F1F5F9") : Color.parseColor("#111722"),
                UiHelper.BORDER_SUBTLE, 1, 11));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cLp.topMargin = UiHelper.dp(this, 6);
        seg.setLayoutParams(cLp);
        String[] sLabels = {"Latest", "Name A–Z", "Most Items"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            boolean active = (folderSort == idx);
            TextView p = new TextView(this);
            p.setText(active ? (sLabels[i] + " ⇅") : sLabels[i]);
            p.setTextSize(10.5f);
            p.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
            p.setSingleLine(true);
            p.setGravity(Gravity.CENTER);
            p.setMinHeight(UiHelper.dp(this, 30));
            p.setPadding(UiHelper.dp(this, 6), UiHelper.dp(this, 4),
                    UiHelper.dp(this, 6), UiHelper.dp(this, 4));
            p.setTextColor(active
                    ? (light ? Color.parseColor("#0F172A") : Color.WHITE)
                    : UiHelper.TEXT_SECONDARY);
            p.setBackground(active
                    ? UiHelper.borderedRectPx(
                        this,
                        light ? Color.WHITE : Color.parseColor("#2A3548"),
                        light ? Color.parseColor("#CBD5E1") : Color.parseColor("#475569"), 1, 8)
                    : null);
            p.setFocusable(true);
            UiHelper.attachTvFocusHighlight(p, 8);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, UiHelper.dp(this, 30), 1f);
            p.setLayoutParams(lp);
            p.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    folderSort = idx;
                    if (settings != null) settings.setDefaultFolderSort(idx);
                    rebuildSubHeader();
                    rebuildVisibleRows();
                }
            });
            seg.addView(p);
        }
        subHeaderBox.addView(seg);
    }

    private void sortSubfolderMedia(List<VideoItem> list) {
        Collections.sort(list, new Comparator<VideoItem>() {
            @Override public int compare(VideoItem a, VideoItem b) {
                if (a.isAudio != b.isAudio) return a.isAudio ? 1 : -1;
                if (folderSort == FOLDER_SORT_NAME) {
                    return a.title.compareToIgnoreCase(b.title);
                }
                if (folderSort == FOLDER_SORT_COUNT) {
                    int sz = Long.compare(b.sizeBytes, a.sizeBytes);
                    if (sz != 0) return sz;
                }
                long ta = Math.max(a.dateAddedSec, a.dateModifiedSec);
                long tb = Math.max(b.dateAddedSec, b.dateModifiedSec);
                int dt = Long.compare(tb, ta);
                return dt != 0 ? dt : a.title.compareToIgnoreCase(b.title);
            }
        });
    }

    private List<VideoItem> getFilteredTreeDirectMedia(FolderItem node) {
        if (node == null) return Collections.emptyList();
        List<VideoItem> out = new ArrayList<>();
        for (VideoItem v : node.videos) {
            if (folderMediaFilter == 1 && v.isAudio) continue;
            if (folderMediaFilter == 2 && !v.isAudio) continue;
            if (matchesSearch(v)) out.add(v);
        }
        sortSubfolderMedia(out);
        return out;
    }

    private List<VideoItem> getFilteredFolderVideos() {
        if (openedFolder == null) return Collections.emptyList();
        List<VideoItem> out = new ArrayList<>();
        for (VideoItem v : openedFolder.videos) {
            if (folderMediaFilter == 1 && v.isAudio) continue;
            if (folderMediaFilter == 2 && !v.isAudio) continue;
            if (matchesSearch(v)) out.add(v);
        }
        sortSubfolderMedia(out);
        return out;
    }

    private void showMusicMoreOptionsDialog() {
        final String[] opts = {"Artists", "Downloads", "Music Folders", "★ Favourites"};
        final int[] ids = {MUSIC_ARTISTS, MUSIC_DOWNLOADS, MUSIC_FOLDERS, MUSIC_FAVS};
        new android.app.AlertDialog.Builder(this)
                .setTitle("More Music Options")
                .setItems(opts, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        musicFilter = ids[which];
                        rebuildSubHeader();
                        rebuildVisibleRows();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private List<VideoItem> getFilteredMusicItems() {
        List<VideoItem> source = (musicFilter == MUSIC_DOWNLOADS) ? library.musicDownloads
                : (musicFilter == MUSIC_RECENT ? library.recentMusic : library.allMusic);
        List<VideoItem> out = new ArrayList<>();
        boolean onlyFavMusic = (musicFilter == MUSIC_FAVS);
        for (VideoItem m : source) {
            if (onlyFavMusic && !isInFavourite(m.uriString)) continue;
            if (matchesSearch(m)) out.add(m);
        }
        if (musicFilter == MUSIC_ALL) {
            Collections.sort(out, new Comparator<VideoItem>() {
                @Override public int compare(VideoItem a, VideoItem b) {
                    return a.title.compareToIgnoreCase(b.title);
                }
            });
        } else if (musicFilter == MUSIC_ARTISTS) {
            Collections.sort(out, new Comparator<VideoItem>() {
                @Override public int compare(VideoItem a, VideoItem b) {
                    String aa = a.artist != null ? a.artist : "";
                    String ba = b.artist != null ? b.artist : "";
                    int c = aa.compareToIgnoreCase(ba);
                    return c != 0 ? c : a.title.compareToIgnoreCase(b.title);
                }
            });
        } else if (musicFilter == MUSIC_ALBUMS) {
            Collections.sort(out, new Comparator<VideoItem>() {
                @Override public int compare(VideoItem a, VideoItem b) {
                    String aa = a.album != null ? a.album : "";
                    String ba = b.album != null ? b.album : "";
                    int c = aa.compareToIgnoreCase(ba);
                    return c != 0 ? c : a.title.compareToIgnoreCase(b.title);
                }
            });
        }
        return out;
    }

    private List<VideoItem> getFilteredMusicFolderItems() {
        if (openedMusicFolder == null) return Collections.emptyList();
        List<VideoItem> out = new ArrayList<>();
        for (VideoItem m : openedMusicFolder.videos) {
            if (matchesSearch(m)) out.add(m);
        }
        return out;
    }

    private List<VideoItem> getSmartMovies() {
        List<VideoItem> out = new ArrayList<>();
        long minDurMs = 20L * 60L * 1000L;
        for (VideoItem v : library.recentVideos) {
            if (v.durationMs >= minDurMs && matchesSearch(v)) out.add(v);
        }
        return out;
    }

    private List<VideoItem> getSmartShorts() {
        List<VideoItem> out = new ArrayList<>();
        long maxDurMs = 2L * 60L * 1000L;
        for (VideoItem v : library.recentVideos) {
            if (v.durationMs > 0L && v.durationMs <= maxDurMs && matchesSearch(v)) out.add(v);
        }
        return out;
    }

    private List<PlaylistStore.Playlist> buildAllPlaylistCards() {
        List<PlaylistStore.Playlist> stored = playlistStore.getAll();
        List<PlaylistStore.Playlist> ordered = new ArrayList<>();

        PlaylistStore.Playlist fav = null;
        List<PlaylistStore.Playlist> others = new ArrayList<>();
        for (PlaylistStore.Playlist p : stored) {
            if (PlaylistStore.ID_FAVOURITE.equals(p.id)) {
                int[] counts = countFavouriteSplit(p);
                p.subtitle = counts[0] + " videos • " + counts[1] + " music";
                fav = p;
            } else {
                others.add(p);
            }
        }
        if (fav != null) ordered.add(fav);

        PlaylistStore.Playlist movie = new PlaylistStore.Playlist();
        movie.id = PlaylistStore.ID_MOVIE;
        movie.name = "Movie";
        movie.subtitle = "Videos 20+ min";
        movie.isSmart = true;
        ordered.add(movie);

        PlaylistStore.Playlist shorts = new PlaylistStore.Playlist();
        shorts.id = PlaylistStore.ID_SHORT;
        shorts.name = "Short";
        shorts.subtitle = "Videos up to 2 min";
        shorts.isSmart = true;
        ordered.add(shorts);

        PlaylistStore.Playlist priv = new PlaylistStore.Playlist();
        priv.id = PlaylistStore.ID_PRIVATE;
        priv.name = "Private";
        priv.subtitle = privateUnlocked
                ? "Unlocked • Hidden from phone"
                : (privateVault.hasPin() ? "4-Digit PIN Locked" : "Set 4-Digit PIN to Hide Videos");
        priv.isSmart = false;
        ordered.add(priv);

        ordered.addAll(others);
        return ordered;
    }

    private RadioStore.Station findRadioStationByUrl(String uri) {
        if (uri == null || uri.isEmpty()) return null;
        if (radioStore != null) {
            for (RadioStore.Station s : radioStore.getFavouriteStations()) {
                if (uri.equals(s.streamUrl)) return s;
            }
        }
        for (RadioStore.Station s : radioStations) {
            if (uri.equals(s.streamUrl)) return s;
        }
        if (radioStore != null) {
            for (RadioStore.Station s : radioStore.getCachedStations()) {
                if (uri.equals(s.streamUrl)) return s;
            }
        }
        return null;
    }

    private VideoItem radioStationToVideoItem(RadioStore.Station st) {
        VideoItem vi = new VideoItem();
        vi.isAudio = true;
        vi.uriString = st.streamUrl;
        String cleanName = (st.name != null && !st.name.trim().isEmpty()) ? st.name.trim() : "Live Radio";
        vi.title = cleanName;
        vi.displayName = cleanName;
        vi.artist = (st.country != null && !st.country.isEmpty() ? st.country : "Live Radio")
                + (st.bitrate > 0 ? " • " + st.bitrate + "kbps" : "");
        vi.folderName = (st.tags != null && !st.tags.isEmpty()) ? st.tags : "Live Radio";
        vi.artUrl = st.faviconUrl != null ? st.faviconUrl : "";
        vi.mimeType = "audio/*";
        return vi;
    }

    private VideoItem resolvePlaylistMediaItem(String uri) {
        if (uri == null || uri.isEmpty()) return null;
        if (UniversalPlayer.isHttpStream(uri)) {
            RadioStore.Station st = findRadioStationByUrl(uri);
            return st != null ? radioStationToVideoItem(st) : null;
        }
        VideoItem v = library.byUri.get(uri);
        if (v != null) return v;
        for (VideoItem item : library.allVideos) {
            if (uri.equals(item.uriString) || uri.equals(item.path)) return item;
        }
        for (VideoItem item : library.allMusic) {
            if (uri.equals(item.uriString) || uri.equals(item.path)) return item;
        }
        // Fallback when item is a <5s short clip hidden by !showShortClips or opened externally
        android.net.Uri u = android.net.Uri.parse(uri);
        String name = u.getLastPathSegment();
        if (name == null || name.isEmpty()) name = "Saved Media";
        boolean isAud = MediaRepository.isKnownAudioExtension(uri)
                || uri.contains("/audio/");
        VideoItem fallback = new VideoItem();
        fallback.uriString = uri;
        fallback.displayName = name;
        fallback.title = name;
        fallback.isAudio = isAud;
        fallback.artist = isAud ? "Music" : "";
        fallback.folderName = "Saved";
        fallback.mimeType = isAud ? "audio/*" : "video/*";
        return fallback;
    }

    private void separateStrayIptvFromFavPlaylist(PlaylistStore.Playlist fav) {
        if (fav == null || fav.videoUris.isEmpty()) return;
        List<String> strayHttp = new ArrayList<>();
        for (String u : fav.videoUris) {
            if (UniversalPlayer.isHttpStream(u)) strayHttp.add(u);
        }
        if (strayHttp.isEmpty()) return;
        for (String u : strayHttp) {
            RadioStore.Station radioSt = findRadioStationByUrl(u);
            if (radioSt != null && radioStore != null) {
                radioStore.addFavouriteIfAbsent(radioSt);
            } else if (iptvStore != null) {
                iptvStore.addFavouriteUrl(u);
            }
            playlistStore.removeVideoFromPlaylist(PlaylistStore.ID_FAVOURITE, u);
        }
        fav.videoUris.removeAll(strayHttp);
    }

    private int[] countFavouriteSplit(PlaylistStore.Playlist fav) {
        separateStrayIptvFromFavPlaylist(fav);
        int vids = 0;
        int mus = 0;
        java.util.HashSet<String> seenMusicUris = new java.util.HashSet<>();
        if (fav != null) {
            for (String uri : fav.videoUris) {
                VideoItem v = resolvePlaylistMediaItem(uri);
                if (v != null) {
                    if (v.isAudio) {
                        mus++;
                        if (v.uriString != null) seenMusicUris.add(v.uriString);
                    } else {
                        vids++;
                    }
                }
            }
        }
        if (radioStore != null) {
            for (RadioStore.Station st : radioStore.getFavouriteStations()) {
                if (st.streamUrl != null && !seenMusicUris.contains(st.streamUrl)) {
                    mus++;
                    seenMusicUris.add(st.streamUrl);
                }
            }
        }
        return new int[]{vids, mus};
    }

    private List<VideoItem> getPlaylistMedia(PlaylistStore.Playlist p) {
        List<VideoItem> out = new ArrayList<>();
        if (p == null) return out;
        if (PlaylistStore.ID_MOVIE.equals(p.id)) return getSmartMovies();
        if (PlaylistStore.ID_SHORT.equals(p.id)) return getSmartShorts();
        if (PlaylistStore.ID_PRIVATE.equals(p.id)) {
            if (!privateUnlocked) return out;
            for (VideoItem v : privateVault.getVaultItems()) {
                if (matchesSearch(v)) out.add(v);
            }
            return out;
        }
        boolean isFavPlaylist = PlaylistStore.ID_FAVOURITE.equals(p.id);
        boolean splitFav = isFavPlaylist
                && openedPlaylist != null
                && PlaylistStore.ID_FAVOURITE.equals(openedPlaylist.id);
        if (isFavPlaylist) {
            separateStrayIptvFromFavPlaylist(p);
        }
        boolean wantMusic = (favFilter == FAV_FILTER_MUSIC);
        java.util.HashSet<String> seenUris = new java.util.HashSet<>();
        for (String uri : p.videoUris) {
            VideoItem v = resolvePlaylistMediaItem(uri);
            if (v != null && (!splitFav || v.isAudio == wantMusic) && matchesSearch(v)) {
                out.add(v);
                if (v.uriString != null) seenUris.add(v.uriString);
            }
        }
        if (isFavPlaylist && (!splitFav || wantMusic) && radioStore != null) {
            for (RadioStore.Station st : radioStore.getFavouriteStations()) {
                if (st.streamUrl == null || seenUris.contains(st.streamUrl)) continue;
                VideoItem rv = radioStationToVideoItem(st);
                if (matchesSearch(rv)) {
                    out.add(rv);
                    seenUris.add(st.streamUrl);
                }
            }
        }
        return out;
    }

    private List<VideoItem> getFilteredAllVideos() {
        List<VideoItem> out = new ArrayList<>();
        for (VideoItem v : library.allVideos) {
            if (matchesSearch(v)) out.add(v);
        }
        Collections.sort(out, new Comparator<VideoItem>() {
            @Override
            public int compare(VideoItem a, VideoItem b) {
                if (allSort == VIDEO_SORT_NAME) return a.title.compareToIgnoreCase(b.title);
                if (allSort == VIDEO_SORT_SIZE) return Long.compare(b.sizeBytes, a.sizeBytes);
                if (allSort == VIDEO_SORT_DURATION) return Long.compare(b.durationMs, a.durationMs);
                long ta = Math.max(a.dateAddedSec, a.dateModifiedSec);
                long tb = Math.max(b.dateAddedSec, b.dateModifiedSec);
                return Long.compare(tb, ta);
            }
        });
        return out;
    }

    private boolean matchesSearch(VideoItem v) {
        if (searchQuery.isEmpty()) return true;
        String t = v.title != null ? v.title.toLowerCase() : "";
        String d = v.displayName != null ? v.displayName.toLowerCase() : "";
        String f = v.folderName != null ? v.folderName.toLowerCase() : "";
        String a = v.artist != null ? v.artist.toLowerCase() : "";
        return t.contains(searchQuery) || d.contains(searchQuery)
                || f.contains(searchQuery) || a.contains(searchQuery);
    }

    private int getCachedPlaylistCount(PlaylistStore.Playlist p) {
        if (p == null || p.id == null) return 0;
        Integer cached = playlistCountCache.get(p.id);
        if (cached != null) return cached;
        int count = getPlaylistMedia(p).size();
        playlistCountCache.put(p.id, count);
        return count;
    }

    private int getScreenWidthDp() {
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        if (dm.density <= 0f) return 360;
        return Math.round(dm.widthPixels / dm.density);
    }

    private boolean isWideScreen() {
        return getScreenWidthDp() >= 600;
    }

    private int getResponsiveSideMarginDp() {
        int wDp = getScreenWidthDp();
        if (wDp >= 960) return 32;
        if (wDp >= 720) return 22;
        return 10;
    }

    private void applyResponsiveChrome() {
        int sideDp = getResponsiveSideMarginDp();
        int sidePx = UiHelper.dp(this, sideDp);
        if (searchControlRow != null && searchControlRow.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) searchControlRow.getLayoutParams();
            lp.leftMargin = sidePx;
            lp.rightMargin = sidePx;
            searchControlRow.setLayoutParams(lp);
        }
        if (subHeaderBox != null) {
            subHeaderBox.setPadding(sidePx, UiHelper.dp(this, 4), sidePx, UiHelper.dp(this, 4));
        }
        if (listView != null) {
            listView.setPadding(sidePx, UiHelper.dp(this, 4), sidePx, UiHelper.dp(this, 16));
        }
        if (multiSelectBar != null && multiSelectBar.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams msLp = (LinearLayout.LayoutParams) multiSelectBar.getLayoutParams();
            msLp.leftMargin = sidePx;
            msLp.rightMargin = sidePx;
            multiSelectBar.setLayoutParams(msLp);
        }
        if (miniPlayerBar != null && miniPlayerBar.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams mp = (LinearLayout.LayoutParams) miniPlayerBar.getLayoutParams();
            mp.leftMargin = sidePx;
            mp.rightMargin = sidePx;
            miniPlayerBar.setLayoutParams(mp);
        }
    }

    /** Auto grid columns by screen width + tab (tablet/landscape get denser grids). */
    private int defaultGridColumnsForTab(int tab) {
        android.content.res.Configuration cfg = getResources().getConfiguration();
        int sw = cfg.smallestScreenWidthDp;
        boolean landscape = cfg.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        boolean tablet = sw >= 600;
        int cols;
        if (tablet) {
            if (tab == TAB_MUSIC || tab == TAB_PLAYLISTS) cols = landscape ? 4 : 3;
            else if (tab == TAB_IPTV) cols = landscape ? 5 : 4;
            else cols = landscape ? 5 : 3;
        } else {
            if (tab == TAB_MUSIC || tab == TAB_PLAYLISTS) cols = landscape ? 3 : 2;
            else if (tab == TAB_IPTV) cols = landscape ? 5 : 3;
            else cols = landscape ? 4 : 3;
        }
        if (tab == TAB_IPTV) cols = Math.max(2, Math.min(6, cols));
        return Math.max(2, Math.min(6, cols));
    }
    private int maxGridColumnsForTab(int tab) {
        boolean tablet = getResources().getConfiguration().smallestScreenWidthDp >= 600;
        if (tab == TAB_IPTV) return tablet ? 6 : 4;
        if (tab == TAB_MUSIC || tab == TAB_PLAYLISTS) return tablet ? 5 : 4;
        return tablet ? 6 : 5;
    }

    private int getDefaultColumnsForTab(int tab) {
        return defaultGridColumnsForTab(tab);
    }

    private int getActiveTabColumns() {
        if (settings == null) return defaultGridColumnsForTab(activeTab);
        return settings.getTabViewColumns(activeTab, defaultGridColumnsForTab(activeTab), isWideScreen());
    }

    private String getActiveTabLabel() {
        switch (activeTab) {
            case TAB_FOLDERS: return "Folders";
            case TAB_MUSIC: return "Music";
            case TAB_PLAYLISTS: return "Playlists & Favourites";
            case TAB_IPTV: return "IPTV";
            case TAB_ALL: return "Videos";
            case TAB_RADIO: return "Radio";
            default: return "Recent";
        }
    }

    private void refreshViewModeButton() {
        if (viewModeBtn == null) return;
        int cols = getActiveTabColumns();
        String icon = cols == 1 ? "☰" : (cols == 2 ? "⊞" : (cols == 3 ? "▦" : "❖"));
        viewModeBtn.setText(icon + " " + cols + "× ▾");
    }

    private void showZoomHud(int cols) {
        if (zoomHudTv == null) return;
        mainHandler.removeCallbacks(hideZoomHudRunnable);
        String desc = cols == 1 ? "☰  1 Column • List View"
                : (cols == 2 ? "⊞  2 Columns • Side-by-Side"
                : (cols == 3 ? "▦  3 Columns • Compact Grid"
                : (cols == 4 ? "❖  4 Columns • Dense Grid"
                : (cols == 5 ? "▦▦  5 Columns • Tablet Dense"
                : "▦▦  6 Columns • Ultra Dense"))));
        zoomHudTv.setText(desc);
        zoomHudTv.animate().cancel();
        zoomHudTv.setAlpha(1f);
        zoomHudTv.setVisibility(View.VISIBLE);
        mainHandler.postDelayed(hideZoomHudRunnable, 950);
    }

    private void setActiveTabColumns(int newCols, boolean showHud) {
        int oldCols = getActiveTabColumns();
        int clamped = Math.max(1, Math.min(maxGridColumnsForTab(activeTab), newCols));
        if (settings != null) settings.setTabViewColumns(activeTab, clamped, isWideScreen());
        refreshViewModeButton();
        if (oldCols != clamped) {
            int anchorFlat = 0;
            if (listView != null && !displayRows.isEmpty()) {
                int firstPos = Math.max(0, listView.getFirstVisiblePosition());
                anchorFlat = firstPos * Math.max(1, oldCols);
            }
            rebuildVisibleRows();
            if (listView != null && !displayRows.isEmpty()) {
                int targetRow = Math.min(displayRows.size() - 1, Math.max(0, anchorFlat / clamped));
                listView.setSelection(targetRow);
            }
        }
        if (showHud) showZoomHud(clamped);
    }

    private void showViewModeDialog() {
        final int currentCols = getActiveTabColumns();
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_CARD, UiHelper.BORDER_SUBTLE, 1, 18));
        sheet.setPadding(UiHelper.dp(this, 18), UiHelper.dp(this, 18),
                UiHelper.dp(this, 18), UiHelper.dp(this, 16));

        TextView heading = new TextView(this);
        heading.setText("View Mode • " + getActiveTabLabel());
        heading.setTextColor(UiHelper.TEXT_PRIMARY);
        heading.setTextSize(17);
        heading.setTypeface(null, Typeface.BOLD);
        sheet.addView(heading);

        TextView sub = new TextView(this);
        sub.setText("Choose cards per row, or pinch with 2 fingers on the list anytime to zoom in/out.");
        sub.setTextColor(UiHelper.TEXT_SECONDARY);
        sub.setTextSize(12);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = UiHelper.dp(this, 4);
        subLp.bottomMargin = UiHelper.dp(this, 12);
        sub.setLayoutParams(subLp);
        sheet.addView(sub);

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setView(sheet)
                .create();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        final String[] titles = {
                "☰   1 Column — Detailed List",
                "⊞   2 Columns — Side-by-Side Grid",
                "▦   3 Columns — Compact Grid",
                "❖   4 Columns — Dense Grid",
                "▦▦  5 Columns — Tablet Dense",
                "▦▦  6 Columns — Ultra Dense"
        };
        final String[] hints = {
                "Full width cards with all details",
                "Balanced 2-up cards",
                "3 cards per row (good for phone)",
                "More items visible at once",
                "Great for tablets / landscape",
                "Maximum density on wide screens"
        };
        int maxCols = maxGridColumnsForTab(activeTab);
        for (int c = 1; c <= maxCols; c++) {
            final int colChoice = c;
            boolean sel = (c == currentCols);
            LinearLayout opt = new LinearLayout(this);
            opt.setOrientation(LinearLayout.VERTICAL);
            opt.setBackground(sel
                    ? UiHelper.makeGradientCard(
                            this,
                            UiHelper.blendColor(UiHelper.BG_ELEVATED, UiHelper.ACCENT, 0.28f),
                            UiHelper.BG_ELEVATED,
                            UiHelper.ACCENT, 1, 12)
                    : UiHelper.borderedRectPx(
                            this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 12));
            opt.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 11),
                    UiHelper.dp(this, 14), UiHelper.dp(this, 11));
            LinearLayout.LayoutParams oLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            oLp.topMargin = UiHelper.dp(this, 8);
            opt.setLayoutParams(oLp);

            TextView t1 = new TextView(this);
            t1.setText(titles[c - 1] + (sel ? "  ✓" : ""));
            t1.setTextColor(sel ? UiHelper.ACCENT : UiHelper.TEXT_PRIMARY);
            t1.setTextSize(14);
            t1.setTypeface(null, Typeface.BOLD);
            opt.addView(t1);

            TextView t2 = new TextView(this);
            t2.setText(hints[c - 1]);
            t2.setTextColor(UiHelper.TEXT_SECONDARY);
            t2.setTextSize(11);
            opt.addView(t2);

            opt.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    dlg.dismiss();
                    setActiveTabColumns(colChoice, true);
                }
            });
            sheet.addView(opt);
        }
        dlg.show();
    }

    private void rebuildVisibleRows() {
        stopVideoPreview("rebuild");
        displayRows.clear();
        cachedMediaList.clear();
        cachedChannelList.clear();
        playlistCountCache.clear();

        List<Object> rawItems = new ArrayList<>();
        int rowType = GRID_MEDIA;

        if (activeTab == TAB_RECENT) {
            rawItems.addAll(getFilteredRecentVideos());
            emptyTv.setText(recentFilter == RECENT_DOWNLOADS
                    ? "No downloaded videos found yet" : "No recent videos found");

        } else if (activeTab == TAB_FOLDERS) {
            boolean hierarchy = settings.isFolderHierarchyEnabled();
            int cols = getActiveTabColumns();
            if (hierarchy) {
                if (rootFolderNode == null) rebuildFolderTree();
                FolderItem node = (currentTreeFolder != null) ? currentTreeFolder : rootFolderNode;
                List<FolderItem> subList = new ArrayList<>();
                List<VideoItem> mediaList = new ArrayList<>();
                if (node != null) {
                    if (!searchQuery.isEmpty() && node == rootFolderNode) {
                        for (FolderItem f : getFlatFolderListForFilter()) {
                            if (f.name.toLowerCase().contains(searchQuery)
                                    || (f.path != null && f.path.toLowerCase().contains(searchQuery))) {
                                subList.add(f);
                            }
                        }
                        mediaList.addAll(filterItemsBySearch(node.collectAllMediaRecursive()));
                    } else {
                        for (FolderItem sub : node.subfolders) {
                            if (searchQuery.isEmpty()
                                    || sub.name.toLowerCase().contains(searchQuery)
                                    || (sub.path != null && sub.path.toLowerCase().contains(searchQuery))) {
                                subList.add(sub);
                            }
                        }
                        mediaList.addAll(getFilteredTreeDirectMedia(node));
                    }
                }
                sortFolderList(subList, "tree_" + (node != null && node.key != null ? node.key : "root"));
                cachedMediaList.addAll(mediaList);
                appendChunkedRows(subList, GRID_FOLDER, cols);
                appendChunkedRows(mediaList, GRID_MEDIA, cols);
                listAdapter.notifyDataSetChanged();
                if (hasAnyMediaPermission()) {
                    boolean empty = subList.isEmpty() && mediaList.isEmpty();
                    boolean scanningHold = isLibraryScanning && !hasLoadedLibrary;
                    emptyTv.setText((node != null && node != rootFolderNode)
                            ? "This folder is empty" : "No video or audio folders found on phone");
                    emptyTv.setVisibility((empty && !scanningHold) ? View.VISIBLE : View.GONE);
                }
                if (listView != null) {
                    listView.post(new Runnable() {
                        @Override public void run() { scheduleVideoPreviewIfEligible(); }
                    });
                }
                return;
            } else if (openedFolder != null) {
                rawItems.addAll(getFilteredFolderVideos());
                emptyTv.setText("No media files in this folder");
            } else {
                List<FolderItem> folders = new ArrayList<>();
                for (FolderItem f : getFlatFolderListForFilter()) {
                    if (searchQuery.isEmpty() || f.name.toLowerCase().contains(searchQuery)
                            || (f.path != null && f.path.toLowerCase().contains(searchQuery))) {
                        folders.add(f);
                    }
                }
                sortFolderList(folders, folderOrderScope());
                rawItems.addAll(folders);
                rowType = GRID_FOLDER;
                emptyTv.setText("No folders found on phone");
            }

        } else if (activeTab == TAB_MUSIC) {
            if (openedMusicFolder != null) {
                rawItems.addAll(getFilteredMusicFolderItems());
                emptyTv.setText("No songs in this folder");
            } else if (musicFilter == MUSIC_FOLDERS) {
                List<FolderItem> mFolders = new ArrayList<>();
                for (FolderItem f : library.musicFolders) {
                    String fn = f.name != null ? f.name.toLowerCase(java.util.Locale.US) : "";
                    String fp = f.path != null ? f.path.toLowerCase(java.util.Locale.US) : "";
                    if (searchQuery.isEmpty() || fn.contains(searchQuery) || fp.contains(searchQuery)) {
                        mFolders.add(f);
                    }
                }
                rawItems.addAll(mFolders);
                rowType = GRID_FOLDER;
                emptyTv.setText("No music folders found");
            } else {
                rawItems.addAll(getFilteredMusicItems());
                emptyTv.setText("No music/audio files found on phone");
            }

        } else if (activeTab == TAB_PLAYLISTS) {
            if (openedPlaylist != null) {
                rawItems.addAll(getPlaylistMedia(openedPlaylist));
                if (PlaylistStore.ID_PRIVATE.equals(openedPlaylist.id)) {
                    emptyTv.setText("Private vault is empty. Tap + Add Videos or use ⋮ -> Move to Private on any video.");
                } else if (PlaylistStore.ID_FAVOURITE.equals(openedPlaylist.id)) {
                    emptyTv.setText(favFilter == FAV_FILTER_MUSIC
                            ? "No favourite music yet. Tap ☆ in Music Player or ⋮ -> ★ Add to Favourite on any song."
                            : "No favourite videos yet. Tap ⋮ -> ★ Add to Favourite on any video.");
                } else {
                    emptyTv.setText(openedPlaylist.isSmart
                            ? "No matching videos found for " + openedPlaylist.name
                            : "Playlist is empty. Tap + Add to add videos or songs.");
                }
            } else {
                for (PlaylistStore.Playlist p : buildAllPlaylistCards()) {
                    if (searchQuery.isEmpty() || p.name.toLowerCase().contains(searchQuery)) {
                        rawItems.add(p);
                    }
                }
                rowType = GRID_PLAYLIST;
                emptyTv.setText("No playlists yet. Tap + New Playlist.");
            }

        } else if (activeTab == TAB_IPTV) {
            String activeCode = iptvStore.getActiveCountryCode();
            String effQuery = (!searchQuery.isEmpty() ? searchQuery : iptvInlineSearch);
            if (iptvViewMode == 2) {
                if (!epgStore.hasProgramsCached()) {
                    emptyTv.setText("No EPG added.\nAdd an EPG (XMLTV) source to fill the guide with programmes.\nTap '+ EPG' above to load XMLTV.");
                } else {
                    List<IptvStore.Channel> chs = "IN".equalsIgnoreCase(activeCode)
                            ? iptvStore.getChannelsOrdered(iptvCategoryFilter, "", false)
                            : new ArrayList<>(iptvCountryChannels);
                    List<EpgStore.ChannelGuide> guides = epgStore.buildChannelGuides(
                            chs, epgDayOffset, effQuery, epgLiveOnly);
                    rawItems.addAll(guides);
                    rowType = GRID_EPG_GUIDE;
                    emptyTv.setText(epgLiveOnly
                            ? "No live programmes airing right now for this filter."
                            : "No matching TV Guide programmes found.");
                }
            } else {
                if ("IN".equalsIgnoreCase(activeCode) && iptvStore.isWorkingOnlyFilter()
                        && iptvStore.getTotalChannelCount() == 0
                        && iptvStore.getRawChannelCount() > 0) {
                    iptvStore.setWorkingOnlyFilter(false);
                }
                boolean liveCategoriesHome = !iptvFavOnly && (iptvViewMode == 0)
                        && "All".equalsIgnoreCase(iptvCategoryFilter) && effQuery.isEmpty();
                if (liveCategoriesHome) {
                    if ("IN".equalsIgnoreCase(activeCode)) {
                        rawItems.addAll(iptvStore.getCategorySummariesForLanguage(iptvStore.getLanguageFilter()));
                    } else {
                        rawItems.addAll(buildCountryCategorySummaries());
                    }
                    rowType = GRID_IPTV_CATEGORY;
                } else {
                    final List<IptvStore.Channel> orderedChs = "IN".equalsIgnoreCase(activeCode)
                            ? iptvStore.getChannelsOrdered(iptvCategoryFilter, effQuery, iptvFavOnly)
                            : filterCountryChannels(iptvCategoryFilter, effQuery, iptvFavOnly);
                    rawItems.addAll(orderedChs);
                    rowType = GRID_IPTV_CHANNEL;
                    if ("IN".equalsIgnoreCase(activeCode) && epgStore.hasProgramsCached() && !orderedChs.isEmpty()) {
                        final List<IptvStore.Channel> snapInput = new ArrayList<>(orderedChs);
                        netExecutor.execute(new Runnable() {
                            @Override public void run() {
                                final Map<String, EpgStore.Program> snap = epgStore.getLiveProgramSnapshot(snapInput);
                                mainHandler.post(new Runnable() {
                                    @Override public void run() {
                                        if (isFinishing() || isDestroyed()) return;
                                        epgLiveSnapshot = snap;
                                        if (activeTab == TAB_IPTV && listAdapter != null) {
                                            listAdapter.notifyDataSetChanged();
                                        }
                                    }
                                });
                            }
                        });
                    }
                }
                if (iptvCountryLoading && rawItems.isEmpty()) {
                    emptyTv.setText("Loading " + iptvStore.getActiveCountryName() + " channels…");
                } else if (iptvCountryError != null && rawItems.isEmpty()) {
                    emptyTv.setText(iptvCountryError + "\nTap ↻ above to retry.");
                } else if (liveCategoriesHome) {
                    emptyTv.setText("No categories yet. Tap ↻ to load Live TV channels.");
                } else {
                    emptyTv.setText(iptvFavOnly
                            ? "No favourite channels yet. Tap ☆ on any channel to pin it here."
                            : "No channels found. Tap ↻ or pick another country.");
                }
            }

        } else if (activeTab == TAB_RADIO) {
            String q = searchQuery.toLowerCase(java.util.Locale.US);
            for (RadioStore.Station st : radioStations) {
                if ("★ Saved".equals(radioCategory) && !q.isEmpty()) {
                    String hay = (st.name + " " + st.country + " " + st.tags).toLowerCase(java.util.Locale.US);
                    if (!hay.contains(q)) continue;
                }
                VideoItem vi = new VideoItem();
                vi.isAudio = true;
                vi.uriString = st.streamUrl;
                vi.title = st.name;
                vi.artist = (st.country != null && !st.country.isEmpty() ? st.country : "Radio")
                        + (st.bitrate > 0 ? " • " + st.bitrate + "kbps" : "");
                vi.folderName = (st.tags != null && !st.tags.isEmpty()) ? st.tags : "Live Radio";
                vi.artUrl = st.faviconUrl;
                rawItems.add(vi);
            }
            emptyTv.setText(radioLoading ? "Searching Radio Browser…"
                    : (searchQuery.isEmpty()
                            ? "No radio stations found. Try another country or category."
                            : "No radio stations matched \"" + searchQuery + "\"."));

        } else if (activeTab == TAB_ALL) {
            rawItems.addAll(getFilteredAllVideos());
            emptyTv.setText("No videos found");
        }

        for (Object o : rawItems) {
            if (o instanceof VideoItem) cachedMediaList.add((VideoItem) o);
            else if (o instanceof IptvStore.Channel) cachedChannelList.add((IptvStore.Channel) o);
        }

        int cols = (rowType == GRID_EPG_GUIDE) ? 1 : getActiveTabColumns();
        appendChunkedRows(rawItems, rowType, cols);

        listAdapter.notifyDataSetChanged();
        if (hasAnyMediaPermission() || activeTab == TAB_IPTV || activeTab == TAB_RADIO) {
            boolean scanningHold = (activeTab != TAB_IPTV && activeTab != TAB_RADIO)
                    && isLibraryScanning && !hasLoadedLibrary;
            emptyTv.setVisibility((rawItems.isEmpty() && !scanningHold) ? View.VISIBLE : View.GONE);
        }
        if (listView != null) {
            listView.post(new Runnable() {
                @Override public void run() { scheduleVideoPreviewIfEligible(); }
            });
        }
    }

    private void sortFolderList(List<FolderItem> folders) {
        sortFolderList(folders, null);
    }

    private void sortFolderList(List<FolderItem> folders, String manualScope) {
        Collections.sort(folders, new Comparator<FolderItem>() {
            @Override public int compare(FolderItem a, FolderItem b) {
                if (folderSort == FOLDER_SORT_NAME) return a.name.compareToIgnoreCase(b.name);
                if (folderSort == FOLDER_SORT_COUNT) {
                    int ca = a.isTreeNode ? (a.getTotalMediaCount() + a.subfolders.size()) : a.videos.size();
                    int cb = b.isTreeNode ? (b.getTotalMediaCount() + b.subfolders.size()) : b.videos.size();
                    return Integer.compare(cb, ca);
                }
                return Long.compare(b.latestDateSec, a.latestDateSec);
            }
        });
        if (manualScope != null && settings != null) {
            List<String> order = settings.getFolderManualOrder(manualScope);
            if (order != null && !order.isEmpty()) {
                final Map<String, Integer> rank = new HashMap<>();
                for (int i = 0; i < order.size(); i++) rank.put(order.get(i), Integer.valueOf(i));
                Collections.sort(folders, new Comparator<FolderItem>() {
                    @Override public int compare(FolderItem a, FolderItem b) {
                        Integer ia = rank.get(a.key);
                        Integer ib = rank.get(b.key);
                        if (ia == null && ib == null) return 0;
                        if (ia == null) return 1;
                        if (ib == null) return -1;
                        return ia.compareTo(ib);
                    }
                });
            }
        }
    }

    private void appendChunkedRows(List<?> items, int rowType, int cols) {
        int flatMediaIdx = (rowType == GRID_IPTV_CHANNEL)
                ? 0
                : Math.max(0, cachedMediaList.size() - (items == null ? 0 : items.size()));
        for (int i = 0; i < items.size(); i += cols) {
            GridRow row = new GridRow(rowType, cols);
            int end = Math.min(items.size(), i + cols);
            for (int j = i; j < end; j++) {
                Object obj = items.get(j);
                row.items.add(obj);
                if (obj instanceof VideoItem || rowType == GRID_IPTV_CHANNEL) {
                    row.mediaIndices.add(flatMediaIdx++);
                }
            }
            displayRows.add(row);
        }
    }

    private boolean isVideoPreviewSupported(VideoItem v) {
        if (v == null || v.isAudio || v.uriString == null) return false;
        String uri = v.uriString;
        if (uri.startsWith("http://") || uri.startsWith("https://")) return false;
        return true;
    }

    private boolean isVideoPreviewTabEligible() {
        if (multiSelectMode) return false;
        if (activeTab == TAB_IPTV || activeTab == TAB_RADIO || activeTab == TAB_MUSIC) return false;
        if (activeTab == TAB_RECENT || activeTab == TAB_ALL) return true;
        if (activeTab == TAB_FOLDERS) return openedFolder != null || currentTreeFolder != null;
        if (activeTab == TAB_PLAYLISTS) return openedPlaylist != null;
        return false;
    }

    private void scheduleVideoPreviewIfEligible() {
        mainHandler.removeCallbacks(startVideoPreviewRunnable);
        if (settings == null || !settings.isVideoPreviewEnabled()) return;
        if (!isVideoPreviewTabEligible()) return;
        if (listView == null || listAdapter == null || displayRows.isEmpty()) return;
        mainHandler.postDelayed(startVideoPreviewRunnable, 480L);
    }

    private void restoreActivePreviewCardThumbnail() {
        if (previewBadgeTv != null) {
            try {
                if (previewBadgeTv.getParent() instanceof ViewGroup) {
                    ((ViewGroup) previewBadgeTv.getParent()).removeView(previewBadgeTv);
                }
            } catch (Throwable ignored) {}
            previewBadgeTv = null;
        }
        if (previewActiveHolder != null && previewActiveHolder.iv != null && previewActiveHolder.boundItem != null) {
            ThumbnailLoader.load(MainActivity.this, previewActiveHolder.boundItem, previewActiveHolder.iv, null);
        }
        previewActiveHolder = null;
        previewActiveFrames = null;
        previewFrameIdx = 0;
    }

    private void stopVideoPreview(String reason) {
        mainHandler.removeCallbacks(startVideoPreviewRunnable);
        mainHandler.removeCallbacks(previewTickRunnable);
        previewToken++;
        restoreActivePreviewCardThumbnail();
        previewCandidates.clear();
        previewCandidateIdx = 0;
    }

    private void applyMediaBadges(MediaHolder h, VideoItem v, int cols) {
        if (h == null || v == null) return;
        boolean isLiveStream = UniversalPlayer.isHttpStream(v.uriString);
        if (h.durBadge != null) {
            if (isLiveStream) {
                h.durBadge.setVisibility(View.VISIBLE);
                h.durBadge.setText("LIVE");
                h.durBadge.setBackground(UiHelper.roundRectPx(MainActivity.this, Color.argb(215, 185, 28, 28), 6));
                h.durBadge.setTextColor(Color.WHITE);
            } else if (v.durationMs > 0) {
                h.durBadge.setVisibility(View.VISIBLE);
                h.durBadge.setText(VideoItem.formatDuration(v.durationMs));
                h.durBadge.setBackground(UiHelper.roundRectPx(MainActivity.this, Color.argb(200, 0, 0, 0), 6));
                h.durBadge.setTextColor(Color.WHITE);
            } else {
                h.durBadge.setVisibility(View.GONE);
            }
        }
        if (h.resBadge != null) {
            if (isLiveStream && cols >= 2) {
                h.resBadge.setVisibility(View.GONE);
            } else {
                String res = isLiveStream ? "RADIO" : v.getResolutionLabel();
                if (res.isEmpty() || cols >= 4) {
                    h.resBadge.setVisibility(View.GONE);
                } else {
                    h.resBadge.setVisibility(View.VISIBLE);
                    h.resBadge.setText(res);
                }
            }
        }
    }

    private void refreshVisibleThumbnailsOnly() {
        if (listView == null || listAdapter == null) return;
        int first = listView.getFirstVisiblePosition();
        int last = listView.getLastVisiblePosition();
        if (first < 0 || last < first) return;
        for (int pos = first; pos <= last; pos++) {
            View rowView = listView.getChildAt(pos - listView.getFirstVisiblePosition());
            if (rowView == null) continue;
            Object tag = rowView.getTag();
            if (!(tag instanceof GridRowHolder)) continue;
            GridRowHolder grh = (GridRowHolder) tag;
            if (grh.type == GRID_FOLDER) {
                if (settings != null && settings.isFolderCollageEnabled()) {
                    boolean isMus = activeTab == TAB_MUSIC;
                    for (int c = 0; c < grh.cols && c < grh.holders.length; c++) {
                        Object hObj = grh.holders[c];
                        if (!(hObj instanceof FolderHolder)) continue;
                        final FolderHolder fh = (FolderHolder) hObj;
                        if (fh.boundFolder == null || fh.collageIv == null) continue;
                        if (fh.collageIv.getDrawable() == null) {
                            boolean audioOnly = isMus || (fh.boundFolder.totalVideoCount == 0 && fh.boundFolder.totalAudioCount > 0);
                            List<VideoItem> cands = selectFolderPreviewItems(fh.boundFolder, audioOnly);
                            if (!cands.isEmpty()) {
                                String cKey = ThumbnailLoader.buildFolderCollageKey(fh.boundFolder.key, cands);
                                ThumbnailLoader.loadFolderCollage(MainActivity.this, cKey, cands, fh.collageIv,
                                        new ThumbnailLoader.FolderCollageCallback() {
                                            @Override public void onCollageResult(String key, boolean hasCollage) {
                                                applyFolderVisualState(fh, hasCollage);
                                            }
                                        });
                            }
                        }
                    }
                }
                continue;
            }
            if (grh.type != GRID_MEDIA) continue;
            for (int c = 0; c < grh.cols && c < grh.holders.length; c++) {
                Object hObj = grh.holders[c];
                if (!(hObj instanceof MediaHolder)) continue;
                MediaHolder h = (MediaHolder) hObj;
                if (h.boundItem == null) continue;
                ThumbnailLoader.applyCachedVideoMeta(MainActivity.this, h.boundItem);
                applyMediaBadges(h, h.boundItem, grh.cols);
                if (previewActiveHolder == h && previewActiveFrames != null) continue;
                Object imgTag = h.iv.getTag();
                String expected = h.boundItem.uriString;
                if (h.iv.getDrawable() == null || imgTag == null || !String.valueOf(imgTag).equals(expected)) {
                    h.noteTv.setVisibility(View.VISIBLE);
                    ThumbnailLoader.load(MainActivity.this, h.boundItem, h.iv, throttledMetaRefreshRunnable);
                } else {
                    ThumbnailLoader.probeVideoMetaIfNeeded(MainActivity.this, h.boundItem, throttledMetaRefreshRunnable);
                }
            }
        }
    }

    private void startVideoPreviewForVisibleCard() {
        if (settings == null || !settings.isVideoPreviewEnabled()) return;
        if (!isVideoPreviewTabEligible() || listView == null) return;
        if (isFinishing() || (Build.VERSION.SDK_INT >= 17 && isDestroyed())) return;

        int first = listView.getFirstVisiblePosition();
        int last = listView.getLastVisiblePosition();
        if (first < 0 || last < first) return;

        stopVideoPreview("restart");
        final int token = ++previewToken;
        int[] listLoc = new int[2];
        listView.getLocationOnScreen(listLoc);

        for (int pos = first; pos <= last; pos++) {
            View rowView = listView.getChildAt(pos - first);
            if (rowView == null) continue;
            Object tag = rowView.getTag();
            if (!(tag instanceof GridRowHolder)) continue;
            GridRowHolder grh = (GridRowHolder) tag;
            if (grh.type == GRID_FOLDER) {
                if (settings != null && settings.isFolderCollageEnabled()) {
                    boolean isMus = activeTab == TAB_MUSIC;
                    for (int c = 0; c < grh.cols && c < grh.holders.length; c++) {
                        Object hObj = grh.holders[c];
                        if (!(hObj instanceof FolderHolder)) continue;
                        final FolderHolder fh = (FolderHolder) hObj;
                        if (fh.boundFolder == null || fh.collageIv == null) continue;
                        if (fh.collageIv.getDrawable() == null) {
                            boolean audioOnly = isMus || (fh.boundFolder.totalVideoCount == 0 && fh.boundFolder.totalAudioCount > 0);
                            List<VideoItem> cands = selectFolderPreviewItems(fh.boundFolder, audioOnly);
                            if (!cands.isEmpty()) {
                                String cKey = ThumbnailLoader.buildFolderCollageKey(fh.boundFolder.key, cands);
                                ThumbnailLoader.loadFolderCollage(MainActivity.this, cKey, cands, fh.collageIv,
                                        new ThumbnailLoader.FolderCollageCallback() {
                                            @Override public void onCollageResult(String key, boolean hasCollage) {
                                                applyFolderVisualState(fh, hasCollage);
                                            }
                                        });
                            }
                        }
                    }
                }
                continue;
            }
            if (grh.type != GRID_MEDIA) continue;
            for (int c = 0; c < grh.cols && c < grh.holders.length; c++) {
                Object hObj = grh.holders[c];
                if (!(hObj instanceof MediaHolder)) continue;
                MediaHolder h = (MediaHolder) hObj;
                if (h.boundItem == null || !isVideoPreviewSupported(h.boundItem)) continue;
                if (h.thumbBox.getWidth() <= 0 || h.thumbBox.getHeight() <= 0) continue;
                int[] loc = new int[2];
                h.thumbBox.getLocationOnScreen(loc);
                int top = loc[1] - listLoc[1];
                int bottom = top + h.thumbBox.getHeight();
                int visibleH = Math.max(0, Math.min(bottom, listView.getHeight()) - Math.max(top, 0));
                if (visibleH >= h.thumbBox.getHeight() * 0.55f) {
                    previewCandidates.add(h);
                }
            }
        }
        if (previewCandidates.isEmpty()) return;
        previewCandidateIdx = 0;
        startNextMultiFramePreviewCandidate(token);
    }

    private void startNextMultiFramePreviewCandidate(final int token) {
        if (token != previewToken || previewCandidates.isEmpty()) return;
        if (settings == null || !settings.isVideoPreviewEnabled()) return;
        if (previewCandidateIdx >= previewCandidates.size()) {
            previewCandidateIdx = 0;
        }
        final MediaHolder candidate = previewCandidates.get(previewCandidateIdx);
        final VideoItem item = candidate.boundItem;
        if (item == null || !isVideoPreviewSupported(item) || candidate.thumbBox == null) {
            previewCandidateIdx++;
            if (previewCandidateIdx < previewCandidates.size()) {
                mainHandler.postDelayed(new Runnable() {
                    @Override public void run() { startNextMultiFramePreviewCandidate(token); }
                }, 120L);
            }
            return;
        }
        final String targetUri = item.uriString;
        ThumbnailLoader.loadPreviewFramesAsync(this, item, new ThumbnailLoader.PreviewFramesCallback() {
            @Override
            public void onFramesReady(String uriString, android.graphics.Bitmap[] frames) {
                if (token != previewToken) return;
                if (candidate.boundItem == null || !targetUri.equals(candidate.boundItem.uriString)) {
                    previewCandidateIdx++;
                    mainHandler.postDelayed(new Runnable() {
                        @Override public void run() { startNextMultiFramePreviewCandidate(token); }
                    }, 120L);
                    return;
                }
                if (frames == null || frames.length < 2) {
                    // Unsupported/single-frame file: skip cleanly to next visible card
                    previewCandidates.remove(candidate);
                    if (!previewCandidates.isEmpty()) {
                        startNextMultiFramePreviewCandidate(token);
                    }
                    return;
                }
                restoreActivePreviewCardThumbnail();
                previewActiveHolder = candidate;
                previewActiveFrames = frames;
                previewFrameIdx = 0;

                android.widget.TextView badge = new android.widget.TextView(MainActivity.this);
                badge.setText("▶");
                badge.setTextSize(8.5f);
                badge.setTypeface(null, Typeface.BOLD);
                badge.setTextColor(Color.WHITE);
                badge.setPadding(UiHelper.dp(MainActivity.this, 5), UiHelper.dp(MainActivity.this, 1),
                        UiHelper.dp(MainActivity.this, 5), UiHelper.dp(MainActivity.this, 1));
                badge.setBackground(UiHelper.roundRectPx(MainActivity.this, UiHelper.withAlpha(UiHelper.ACCENT, 195), 7));
                FrameLayout.LayoutParams bLp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM | Gravity.START);
                bLp.leftMargin = UiHelper.dp(MainActivity.this, 5);
                bLp.bottomMargin = UiHelper.dp(MainActivity.this, 6);
                badge.setLayoutParams(bLp);
                candidate.thumbBox.addView(badge);
                previewBadgeTv = badge;

                advanceMultiFramePreview();
            }
        });
    }

    private void advanceMultiFramePreview() {
        if (previewActiveHolder == null || previewActiveFrames == null || previewActiveFrames.length == 0) return;
        if (previewActiveHolder.iv == null || previewActiveHolder.boundItem == null) {
            restoreActivePreviewCardThumbnail();
            return;
        }
        if (previewFrameIdx < previewActiveFrames.length) {
            android.graphics.Bitmap bmp = previewActiveFrames[previewFrameIdx++];
            if (bmp != null && !bmp.isRecycled()) {
                previewActiveHolder.iv.setImageBitmap(bmp);
            }
            mainHandler.postDelayed(previewTickRunnable, 460L);
        } else {
            restoreActivePreviewCardThumbnail();
            previewCandidateIdx++;
            if (previewCandidates.size() > 1) {
                final int token = previewToken;
                mainHandler.postDelayed(new Runnable() {
                    @Override public void run() { startNextMultiFramePreviewCandidate(token); }
                }, 180L);
            } else if (!previewCandidates.isEmpty()) {
                previewCandidateIdx = 0;
                final int token = previewToken;
                mainHandler.postDelayed(new Runnable() {
                    @Override public void run() { startNextMultiFramePreviewCandidate(token); }
                }, 360L);
            }
        }
    }

    private void openPlayer(final List<VideoItem> queue, final int startIndex) {
        stopVideoPreview("open-player");
        PlayerActivity.dismissPipIfActive();
        if (queue == null || queue.isEmpty()) {
            Toast.makeText(this, "No media to play", Toast.LENGTH_SHORT).show();
            return;
        }
        final boolean inPrivate = activeTab == TAB_PLAYLISTS
                && openedPlaylist != null
                && PlaylistStore.ID_PRIVATE.equals(openedPlaylist.id);
        if (inPrivate) {
            final int safeStart = Math.max(0, Math.min(queue.size() - 1, startIndex));
            final VideoItem target = queue.get(safeStart);
            Toast.makeText(this, "Unlocking encrypted video…", Toast.LENGTH_SHORT).show();
            bgExecutor.execute(new Runnable() {
                @Override public void run() {
                    final java.io.File playable = privateVault.preparePlayableFile(target);
                    mainHandler.post(new Runnable() {
                        @Override public void run() {
                            if (isFinishing() || isDestroyed()) return;
                            if (playable == null || !playable.exists()) {
                                Toast.makeText(MainActivity.this, "Could not decrypt private video", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            ArrayList<String> uris = new ArrayList<>();
                            ArrayList<String> titles = new ArrayList<>();
                            ArrayList<String> artists = new ArrayList<>();
                            boolean[] audioFlags = new boolean[]{false};
                            long[] albumIds = new long[]{0L};
                            ArrayList<String> artUrls = new ArrayList<>();
                            uris.add(Uri.fromFile(playable).toString());
                            titles.add(target.title != null ? target.title : "Private Video");
                            artists.add("Private Vault");
                            artUrls.add("");
                            QueueTransfer.setWithArt(uris, titles, artists, audioFlags, albumIds, artUrls, 0);
                            Intent intent = new Intent(MainActivity.this, PlayerActivity.class);
                            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                            intent.putExtra(PlayerActivity.EXTRA_START_INDEX, 0);
                            intent.putExtra("use_queue_transfer", true);
                            startActivity(intent);
                        }
                    });
                }
            });
            return;
        }
        ArrayList<String> uris = new ArrayList<>();
        ArrayList<String> titles = new ArrayList<>();
        ArrayList<String> artists = new ArrayList<>();
        boolean[] audioFlags = new boolean[queue.size()];
        long[] albumIds = new long[queue.size()];
        ArrayList<String> artUrls = new ArrayList<>();
        for (int i = 0; i < queue.size(); i++) {
            VideoItem v = queue.get(i);
            uris.add(v.uriString);
            titles.add(v.title);
            artists.add(v.artist != null ? v.artist : v.folderName);
            audioFlags[i] = v.isAudio;
            albumIds[i] = v.albumId;
            artUrls.add(v.artUrl != null ? v.artUrl : "");
        }
        QueueTransfer.setWithArt(uris, titles, artists, audioFlags, albumIds, artUrls, startIndex);
        int safeIdx = Math.max(0, Math.min(startIndex, audioFlags.length - 1));
        if (!audioFlags[safeIdx]) {
            // Stop any background music / party sync immediately when opening a video or IPTV stream.
            com.buddyapps.iplay.sync.PartySyncController.stopIfActive();
            try {
                PartySyncManager pm = PartySyncManager.getActiveInstance();
                if (pm != null) pm.stopAll();
            } catch (Throwable ignored) {}
            if (MusicPlaybackService.getInstance() != null) {
                MusicPlaybackService.stopPlayback(this);
            }
        } else {
            com.buddyapps.iplay.sync.PartySyncController.disconnectReceivingIfActive();
        }
        Intent intent = new Intent(this, PlayerActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra(PlayerActivity.EXTRA_START_INDEX, startIndex);
        intent.putExtra("use_queue_transfer", true);
        startActivity(intent);
    }

    private boolean isInFavourite(String uri) {
        if (uri == null) return false;
        if (UniversalPlayer.isHttpStream(uri) && radioStore != null) {
            return radioStore.isFavourite(uri);
        }
        for (PlaylistStore.Playlist p : playlistStore.getAll()) {
            if (PlaylistStore.ID_FAVOURITE.equals(p.id)) {
                return p.videoUris.contains(uri);
            }
        }
        return false;
    }

    private boolean toggleRadioItemFavourite(VideoItem item) {
        if (item == null || radioStore == null || item.uriString == null) return false;
        RadioStore.Station st = findRadioStationByUrl(item.uriString);
        if (st == null) {
            st = new RadioStore.Station();
            st.streamUrl = item.uriString;
            st.name = (item.title != null && !item.title.trim().isEmpty()) ? item.title.trim() : "Live Radio";
            st.country = item.artist != null ? item.artist : "";
            st.tags = item.folderName != null ? item.folderName : "";
            st.faviconUrl = item.artUrl != null ? item.artUrl : "";
        }
        boolean added = radioStore.toggleFavourite(st);
        playlistStore.removeVideoFromPlaylist(PlaylistStore.ID_FAVOURITE, item.uriString);
        return added;
    }

    private void showMediaMenu(final VideoItem item, final List<VideoItem> contextQueue, final int idx) {
        if (item == null || item.uriString == null) return;
        final boolean inPrivate = activeTab == TAB_PLAYLISTS
                && openedPlaylist != null
                && PlaylistStore.ID_PRIVATE.equals(openedPlaylist.id);
        final boolean isRadioStream = UniversalPlayer.isHttpStream(item.uriString);
        final boolean isFav = isInFavourite(item.uriString);
        List<String> opts = new ArrayList<>();
        opts.add(isRadioStream ? "Play Radio" : (item.isAudio ? "Play Song" : "Play Video"));
        if (inPrivate) {
            opts.add("🔓 Restore to Phone");
            opts.add("File Info");
            opts.add("🗑 Delete Permanently");
        } else {
            opts.add(isFav ? "★ Remove from Favourite" : "★ Add to Favourite");
            if (!isRadioStream) {
                opts.add("Add to Playlist");
                if (!item.isAudio) {
                    opts.add("🔒 Move to Private");
                }
                if (activeTab == TAB_PLAYLISTS && openedPlaylist != null && !openedPlaylist.isSmart) {
                    opts.add("Remove from Playlist");
                }
            }
            opts.add("File Info");
            opts.add("📤 Share");
            if (!isRadioStream && settings.isAllowMediaDelete()) {
                opts.add("☑ Multi-Select & Delete");
                opts.add("Delete from Device");
            }
        }
        if (inPrivate) {
            opts.add("☑ Multi-Select & Delete");
        }

        final String[] arr = opts.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle(item.title)
                .setItems(arr, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String choice = arr[which];
                        if ("Play Video".equals(choice) || "Play Song".equals(choice) || "Play Radio".equals(choice)) {
                            openPlayer(contextQueue, idx);
                        } else if ("🔓 Restore to Phone".equals(choice)) {
                            confirmRestoreFromPrivate(item);
                        } else if ("🗑 Delete Permanently".equals(choice)) {
                            confirmDeleteVaultItem(item);
                        } else if ("🔒 Move to Private".equals(choice)) {
                            confirmAndMoveSingleToPrivate(item);
                        } else if ("★ Add to Favourite".equals(choice)) {
                            if (isRadioStream) {
                                toggleRadioItemFavourite(item);
                                Toast.makeText(MainActivity.this, "Added to Radio & Music Favourites ★", Toast.LENGTH_SHORT).show();
                            } else {
                                playlistStore.addVideoToPlaylist(PlaylistStore.ID_FAVOURITE, item.uriString);
                                Toast.makeText(MainActivity.this, "Added to Favourite ★", Toast.LENGTH_SHORT).show();
                            }
                            if (activeTab == TAB_PLAYLISTS) reloadPlaylistState();
                            else if (activeTab == TAB_RADIO) {
                                rebuildSubHeader();
                                rebuildVisibleRows();
                            }
                        } else if ("★ Remove from Favourite".equals(choice)) {
                            if (isRadioStream) {
                                toggleRadioItemFavourite(item);
                            } else {
                                playlistStore.removeVideoFromPlaylist(PlaylistStore.ID_FAVOURITE, item.uriString);
                            }
                            Toast.makeText(MainActivity.this, "Removed from Favourite", Toast.LENGTH_SHORT).show();
                            if (activeTab == TAB_PLAYLISTS) reloadPlaylistState();
                            else if (activeTab == TAB_RADIO && "★ Saved".equals(radioCategory)) {
                                loadRadioStationsAsync();
                            }
                        } else if ("Add to Playlist".equals(choice)) {
                            showPickPlaylistDialog(item);
                        } else if ("Remove from Playlist".equals(choice) && openedPlaylist != null) {
                            playlistStore.removeVideoFromPlaylist(openedPlaylist.id, item.uriString);
                            reloadPlaylistState();
                        } else if ("File Info".equals(choice)) {
                            showMediaInfoDialog(item);
                        } else if ("📤 Share".equals(choice)) {
                            shareMediaItem(item);
                        } else if ("☑ Multi-Select & Delete".equals(choice)) {
                            enterMultiSelectMode(item);
                        } else if ("Delete from Device".equals(choice)) {
                            confirmAndDeleteSingleMedia(item);
                        }
                    }
                })
                .show();
    }

    private boolean canShowMultiSelectForCurrentTab() {
        boolean inPrivate = activeTab == TAB_PLAYLISTS
                && openedPlaylist != null
                && PlaylistStore.ID_PRIVATE.equals(openedPlaylist.id);
        if (inPrivate) return true;
        if (settings == null || !settings.isAllowMediaDelete()) return false;
        return activeTab == TAB_RECENT || activeTab == TAB_ALL
                || (activeTab == TAB_FOLDERS && (openedFolder != null || (currentTreeFolder != null && currentTreeFolder != rootFolderNode)))
                || (activeTab == TAB_MUSIC && (openedMusicFolder != null || musicFilter != MUSIC_FOLDERS))
                || (activeTab == TAB_PLAYLISTS && openedPlaylist != null);
    }

    private void enterMultiSelectMode(VideoItem initialItem) {
        stopVideoPreview("multi-select");
        multiSelectMode = true;
        selectedDeleteUris.clear();
        if (initialItem != null && initialItem.uriString != null) {
            selectedDeleteUris.add(initialItem.uriString);
        }
        updateMultiSelectBar();
        if (listAdapter != null) listAdapter.notifyDataSetChanged();
    }

    private void exitMultiSelectMode() {
        multiSelectMode = false;
        selectedDeleteUris.clear();
        updateMultiSelectBar();
        if (listAdapter != null) listAdapter.notifyDataSetChanged();
    }

    private void toggleSelectAllMedia() {
        if (!multiSelectMode) return;
        int selectableCount = 0;
        for (VideoItem v : cachedMediaList) {
            if (v != null && v.uriString != null && !UniversalPlayer.isHttpStream(v.uriString)) {
                selectableCount++;
            }
        }
        if (selectableCount == 0) return;
        if (selectedDeleteUris.size() >= selectableCount) {
            selectedDeleteUris.clear();
        } else {
            selectedDeleteUris.clear();
            for (VideoItem v : cachedMediaList) {
                if (v != null && v.uriString != null && !UniversalPlayer.isHttpStream(v.uriString)) {
                    selectedDeleteUris.add(v.uriString);
                }
            }
        }
        updateMultiSelectBar();
        if (listAdapter != null) listAdapter.notifyDataSetChanged();
    }

    private List<VideoItem> getSelectedMediaItems() {
        List<VideoItem> out = new ArrayList<>();
        if (selectedDeleteUris.isEmpty()) return out;
        for (VideoItem v : cachedMediaList) {
            if (v != null && v.uriString != null && selectedDeleteUris.contains(v.uriString)) {
                out.add(v);
            }
        }
        return out;
    }

    private void playSelectedMedia() {
        List<VideoItem> sel = getSelectedMediaItems();
        if (sel.isEmpty()) {
            Toast.makeText(this, "Tap files to select them first", Toast.LENGTH_SHORT).show();
            return;
        }
        exitMultiSelectMode();
        openPlayer(sel, 0);
    }

    private void favouriteSelectedMedia() {
        boolean inPrivate = activeTab == TAB_PLAYLISTS
                && openedPlaylist != null
                && PlaylistStore.ID_PRIVATE.equals(openedPlaylist.id);
        if (inPrivate) {
            Toast.makeText(this, "Private Vault videos cannot be added to public Favourites", Toast.LENGTH_SHORT).show();
            return;
        }
        List<VideoItem> sel = getSelectedMediaItems();
        if (sel.isEmpty()) {
            Toast.makeText(this, "Tap files to select them first", Toast.LENGTH_SHORT).show();
            return;
        }
        int added = 0;
        for (VideoItem v : sel) {
            if (v.uriString != null) {
                playlistStore.addVideoToPlaylist(PlaylistStore.ID_FAVOURITE, v.uriString);
                added++;
            }
        }
        Toast.makeText(this, "Added " + added + " item(s) to Favourites", Toast.LENGTH_SHORT).show();
        exitMultiSelectMode();
    }

    private void showAddSelectedToPlaylistDialog() {
        boolean inPrivate = activeTab == TAB_PLAYLISTS
                && openedPlaylist != null
                && PlaylistStore.ID_PRIVATE.equals(openedPlaylist.id);
        if (inPrivate) {
            Toast.makeText(this, "Private Vault videos cannot be added to public Playlists", Toast.LENGTH_SHORT).show();
            return;
        }
        final List<VideoItem> sel = getSelectedMediaItems();
        if (sel.isEmpty()) {
            Toast.makeText(this, "Tap files to select them first", Toast.LENGTH_SHORT).show();
            return;
        }
        final List<PlaylistStore.Playlist> pls = playlistStore.getAll();
        final String[] names = new String[pls.size()];
        for (int i = 0; i < pls.size(); i++) names[i] = pls.get(i).name;
        new AlertDialog.Builder(this)
                .setTitle("Add " + sel.size() + " item(s) to Playlist")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        PlaylistStore.Playlist chosen = pls.get(which);
                        int added = 0;
                        for (VideoItem v : sel) {
                            if (v.uriString != null && playlistStore.addVideoToPlaylist(chosen.id, v.uriString)) {
                                added++;
                            }
                        }
                        Toast.makeText(MainActivity.this,
                                "Added " + added + " item(s) to " + chosen.name,
                                Toast.LENGTH_SHORT).show();
                        exitMultiSelectMode();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void updateMultiSelectBar() {
        if (multiSelectBar == null) return;
        multiSelectBar.setVisibility(multiSelectMode ? View.VISIBLE : View.GONE);
        if (!multiSelectMode) return;
        int count = selectedDeleteUris.size();
        multiSelectCountTv.setText(count + " selected");
        float alpha = count > 0 ? 1f : 0.45f;
        if (multiSelectPlayBtn != null) {
            multiSelectPlayBtn.setAlpha(alpha);
            multiSelectPlayBtn.setText(count > 0 ? ("▶ Play (" + count + ")") : "▶ Play");
        }
        if (multiSelectPlaylistBtn != null) multiSelectPlaylistBtn.setAlpha(alpha);
        if (multiSelectFavBtn != null) multiSelectFavBtn.setAlpha(alpha);
        multiSelectDeleteBtn.setAlpha(alpha);
        multiSelectDeleteBtn.setText(count > 0 ? ("🗑 Delete (" + count + ")") : "🗑 Delete");
    }

    private void confirmAndDeleteSelectedMedia() {
        if (selectedDeleteUris.isEmpty()) {
            Toast.makeText(this, "Tap files to select them first", Toast.LENGTH_SHORT).show();
            return;
        }
        final List<VideoItem> targets = new ArrayList<>();
        for (VideoItem v : cachedMediaList) {
            if (v != null && v.uriString != null && selectedDeleteUris.contains(v.uriString)) {
                targets.add(v);
            }
        }
        if (targets.isEmpty()) {
            exitMultiSelectMode();
            return;
        }
        final boolean inPrivate = activeTab == TAB_PLAYLISTS
                && openedPlaylist != null
                && PlaylistStore.ID_PRIVATE.equals(openedPlaylist.id);
        new AlertDialog.Builder(this)
                .setTitle(inPrivate ? "🗑 Delete Permanently" : "Delete Selected Files")
                .setMessage(inPrivate
                        ? ("Delete " + targets.size() + " selected file(s) permanently from Private Vault? This cannot be undone.")
                        : ("Delete " + targets.size() + " selected file(s) permanently from device?"))
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        if (inPrivate) {
                            int gone = 0;
                            for (VideoItem vi : targets) {
                                if (privateVault.deleteVaultItem(vi)) gone++;
                            }
                            exitMultiSelectMode();
                            Toast.makeText(MainActivity.this,
                                    "Deleted " + gone + " file(s) permanently", Toast.LENGTH_SHORT).show();
                            rebuildSubHeader();
                            rebuildVisibleRows();
                            return;
                        }
                        pendingDeleteItems.clear();
                        pendingDeleteItems.addAll(targets);
                        MediaRepository.requestDeleteMedia(
                                MainActivity.this,
                                targets,
                                REQ_DELETE_MEDIA,
                                new MediaRepository.DeleteCallback() {
                                    @Override public void onComplete(int deletedCount) {
                                        List<VideoItem> deletedSnapshot = new ArrayList<>(pendingDeleteItems);
                                        pendingDeleteItems.clear();
                                        exitMultiSelectMode();
                                        if (deletedCount > 0) {
                                            MediaRepository.purgeItemsFromPlaylists(MainActivity.this, deletedSnapshot);
                                            Toast.makeText(MainActivity.this,
                                                    "Deleted " + deletedCount + " file(s)", Toast.LENGTH_SHORT).show();
                                            reloadLibraryAsync(false);
                                        } else {
                                            Toast.makeText(MainActivity.this,
                                                    "Could not delete selected file(s)", Toast.LENGTH_SHORT).show();
                                        }
                                    }
                                });
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmAndDeleteSingleMedia(final VideoItem item) {
        if (item == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Delete " + (item.isAudio ? "Music" : "Video"))
                .setMessage("Delete \"" + item.title + "\" permanently from device?")
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        pendingDeleteItems.clear();
                        pendingDeleteItems.add(item);
                        MediaRepository.requestDeleteMedia(
                                MainActivity.this,
                                Collections.singletonList(item),
                                REQ_DELETE_MEDIA,
                                new MediaRepository.DeleteCallback() {
                                    @Override
                                    public void onComplete(int deletedCount) {
                                        pendingDeleteItems.clear();
                                        if (deletedCount > 0) {
                                            MediaRepository.purgeItemsFromPlaylists(
                                                    MainActivity.this, Collections.singletonList(item));
                                            Toast.makeText(MainActivity.this, "Deleted", Toast.LENGTH_SHORT).show();
                                            reloadLibraryAsync(false);
                                        } else {
                                            Toast.makeText(MainActivity.this, "Could not delete file", Toast.LENGTH_SHORT).show();
                                        }
                                    }
                                });
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_VOICE_CONTROL) {
            if (resultCode == RESULT_OK && data != null) {
                ArrayList<String> matches = data.getStringArrayListExtra(
                        android.speech.RecognizerIntent.EXTRA_RESULTS);
                if (matches != null && !matches.isEmpty()) {
                    handleVoiceCommand(matches.get(0));
                } else {
                    Toast.makeText(this, "No voice command recognized", Toast.LENGTH_SHORT).show();
                }
            }
        } else if (requestCode == REQ_DELETE_MEDIA) {
            int deletedCount = pendingDeleteItems.size();
            if (resultCode == RESULT_OK) {
                if (!pendingDeleteItems.isEmpty()) {
                    MediaRepository.purgeItemsFromPlaylists(this, pendingDeleteItems);
                }
                Toast.makeText(this,
                        deletedCount > 1 ? ("Deleted " + deletedCount + " file(s) from device") : "Deleted from device",
                        Toast.LENGTH_SHORT).show();
                reloadLibraryAsync(false);
            }
            pendingDeleteItems.clear();
            if (multiSelectMode) exitMultiSelectMode();
        } else if (requestCode == REQ_HIDE_TO_PRIVATE) {
            if (resultCode == RESULT_OK && !pendingPrivateVaultCopies.isEmpty()) {
                privateVault.commitVaultItems(pendingPrivateVaultCopies);
                MediaRepository.purgeItemsFromPlaylists(this, pendingPrivateSrcs);
                int moved = pendingPrivateVaultCopies.size();
                Toast.makeText(this,
                        "Moved " + moved + (moved == 1 ? " video" : " videos") + " to 🔒 Private",
                        Toast.LENGTH_LONG).show();
                pendingPrivateSrcs.clear();
                pendingPrivateVaultCopies.clear();
                reloadLibraryAsync(false);
            } else {
                privateVault.discardUncommitted(pendingPrivateVaultCopies);
                pendingPrivateSrcs.clear();
                pendingPrivateVaultCopies.clear();
                Toast.makeText(this, "Cancelled — video kept visible on phone", Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == REQ_PICK_VIDEO_FILE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Throwable ignored) {}
            settings.addPickedMediaUri(uri.toString());
            MediaRepository.markLibraryDirty();
            reloadLibraryAsync(false);
            String title = resolvePickedDisplayName(uri);
            VideoItem item = new VideoItem();
            item.uriString = uri.toString();
            item.displayName = title;
            item.title = title;
            item.isAudio = MediaRepository.isKnownAudioExtension(title);
            openPlayer(Collections.singletonList(item), 0);
        } else if (requestCode == REQ_PICK_SAF_FOLDER && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri treeUri = data.getData();
            try {
                int takeFlags = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                if (takeFlags == 0) takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION;
                getContentResolver().takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Throwable ignored) {}
            settings.addSafFolderUri(treeUri.toString());
            MediaRepository.markLibraryDirty();
            Toast.makeText(this, "Folder added — scanning .rmvb & video files…", Toast.LENGTH_SHORT).show();
            reloadLibraryAsync(false);
        } else if (requestCode == REQ_IMPORT_IPTV_FILE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri fileUri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(fileUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Throwable ignored) {}
            StringBuilder sb = new StringBuilder();
            try (java.io.InputStream is = getContentResolver().openInputStream(fileUri);
                 java.io.BufferedReader br = new java.io.BufferedReader(
                         new java.io.InputStreamReader(is, "UTF-8"))) {
                String ln;
                while ((ln = br.readLine()) != null) sb.append(ln).append('\n');
            } catch (Throwable t) {
                Toast.makeText(this, "Could not read selected playlist file", Toast.LENGTH_LONG).show();
                return;
            }
            showIptvImportChoiceDialog(sb.toString());
        }
    }

    private void openIptvFilePicker() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(Intent.createChooser(intent, "Choose M3U / JSON playlist"), REQ_IMPORT_IPTV_FILE);
        } catch (Throwable t) {
            Toast.makeText(this, "No file picker available", Toast.LENGTH_SHORT).show();
        }
    }

    private void showIptvImportChoiceDialog(final String text) {
        final String clean = text == null ? "" : text.replace("\uFEFF", "");
        final int count = IptvStore.parseM3uText(clean, true).size();
        if (count == 0) {
            Toast.makeText(this, "No channels found — use a valid .m3u / .m3u8 / .json file", Toast.LENGTH_LONG).show();
            return;
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle("Import " + count + " channels")
                .setMessage("Replace the current channel list with this file, or add its channels to the existing list?")
                .setPositiveButton("Replace List", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        applyIptvImport(clean, true);
                    }
                })
                .setNeutralButton("Add to Existing", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        applyIptvImport(clean, false);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void applyIptvImport(final String text, final boolean replace) {
        Toast.makeText(this, "Importing " + (replace ? "playlist" : "channels") + "…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final int added = iptvStore.importPlaylistText(text, replace);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        rebuildSubHeader();
                        rebuildVisibleRows();
                        Toast.makeText(MainActivity.this,
                                added > 0 ? ("Imported " + added + " channels — ready to watch")
                                        : "Channels already in your list",
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private void startVoiceControl() {
        Intent intent = new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, java.util.Locale.getDefault());
        intent.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT,
                "Say a command or search for a song, video, or channel");
        intent.putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        try {
            startActivityForResult(intent, REQ_VOICE_CONTROL);
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, "No speech recognition service is available on this device",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void handleVoiceCommand(String spokenText) {
        if (spokenText == null || spokenText.trim().isEmpty()) {
            Toast.makeText(this, "No voice command recognized", Toast.LENGTH_SHORT).show();
            return;
        }
        final String command = spokenText.trim().toLowerCase(java.util.Locale.US);
        if (command.equals("pause")) {
            MusicPlaybackService svc = MusicPlaybackService.getInstance();
            if (svc != null && svc.isPlaying()) {
                MusicPlaybackService.sendAction(this, MusicPlaybackService.ACTION_TOGGLE);
            } else {
                Toast.makeText(this, "Music is already paused", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (command.equals("play") || command.equals("resume") || command.equals("continue")) {
            MusicPlaybackService svc = MusicPlaybackService.getInstance();
            if (svc != null && svc.hasQueue() && !svc.isPlaying()) {
                MusicPlaybackService.sendAction(this, MusicPlaybackService.ACTION_TOGGLE);
            } else if (svc == null || !svc.hasQueue()) {
                Toast.makeText(this, "Start a song first, then use voice playback controls",
                        Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (command.equals("toggle playback")) {
            MusicPlaybackService.sendAction(this, MusicPlaybackService.ACTION_TOGGLE);
            return;
        }
        if (command.equals("next") || command.equals("next song") || command.equals("next track")
                || command.equals("skip")) {
            MusicPlaybackService.sendAction(this, MusicPlaybackService.ACTION_NEXT);
            return;
        }
        if (command.equals("previous") || command.equals("previous song")
                || command.equals("previous track") || command.equals("go back")) {
            MusicPlaybackService.sendAction(this, MusicPlaybackService.ACTION_PREV);
            return;
        }
        if (command.equals("stop") || command.equals("stop music") || command.equals("stop playback")) {
            MusicPlaybackService.stopPlayback(this);
            return;
        }
        if (command.contains("radio")) {
            if (!isNavTabVisible(TAB_RADIO)) {
                Toast.makeText(this, "Radio tab is hidden in Settings", Toast.LENGTH_SHORT).show();
                return;
            }
            radioCategory = "India";
            switchTabInternal(TAB_RADIO, true);
            if (!radioLoading) loadRadioStationsAsync();
            return;
        }
        if (command.contains("tv guide") || command.contains("iptv") || command.contains("live tv")) {
            if (!isNavTabVisible(TAB_IPTV)) {
                Toast.makeText(this, "IPTV tab is hidden in Settings", Toast.LENGTH_SHORT).show();
                return;
            }
            iptvViewMode = 2;
            iptvFavOnly = false;
            iptvCategoryFilter = "All";
            switchTabInternal(TAB_IPTV, true);
            return;
        }
        if (command.contains("music") || command.contains("songs")) {
            switchTabInternal(TAB_MUSIC, true);
            return;
        }
        if (command.contains("video") || command.contains("movies")) {
            switchTabInternal(TAB_ALL, true);
            return;
        }
        if (command.startsWith("play ")) {
            String titleQuery = command.substring("play ".length()).trim();
            VideoItem match = findVoiceMediaMatch(titleQuery);
            if (match != null) {
                List<VideoItem> queue = match.isAudio ? library.allMusic : library.allVideos;
                int index = queue.indexOf(match);
                if (index >= 0) {
                    openPlayer(queue, index);
                    return;
                }
            }
        }

        String query = command;
        if (query.startsWith("search for ")) query = query.substring("search for ".length()).trim();
        else if (query.startsWith("search ")) query = query.substring("search ".length()).trim();
        else if (query.startsWith("find ")) query = query.substring("find ".length()).trim();
        if (!query.isEmpty()) {
            searchEt.setText(query);
            searchEt.setSelection(searchEt.length());
            Toast.makeText(this, "Searching for " + query, Toast.LENGTH_SHORT).show();
        }
    }

    private VideoItem findVoiceMediaMatch(String titleQuery) {
        if (titleQuery == null || titleQuery.trim().isEmpty()) return null;
        String q = titleQuery.trim().toLowerCase(java.util.Locale.US);
        VideoItem partial = null;
        List<List<VideoItem>> sources = new ArrayList<>();
        sources.add(library.allMusic);
        sources.add(library.allVideos);
        for (List<VideoItem> source : sources) {
            for (VideoItem item : source) {
                String title = item.title != null ? item.title.toLowerCase(java.util.Locale.US) : "";
                if (title.equals(q)) return item;
                if (partial == null && (title.startsWith(q) || title.contains(q))) partial = item;
            }
        }
        return partial;
    }

    private void addLegacyFormatAccessStrip() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_ELEVATED, UiHelper.withAlpha(UiHelper.ACCENT, 95), 1, 12));
        bar.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 6),
                UiHelper.dp(this, 8), UiHelper.dp(this, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiHelper.dp(this, 6);
        bar.setLayoutParams(lp);

        TextView msg = new TextView(this);
        msg.setText("Missing .rmvb / .rm / .vob files?");
        msg.setTextColor(UiHelper.TEXT_SECONDARY);
        msg.setTextSize(11);
        msg.setSingleLine(true);
        msg.setEllipsize(TextUtils.TruncateAt.END);
        msg.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(msg);

        TextView folderBtn = UiHelper.makePill(this, "📂 Folder", false);
        folderBtn.setTextSize(10.5f);
        folderBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSafFolderPicker(); }
        });
        bar.addView(folderBtn);

        TextView allowBtn = UiHelper.makePill(this, "All Files", true);
        allowBtn.setTextSize(10.5f);
        LinearLayout.LayoutParams abLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        abLp.leftMargin = UiHelper.dp(this, 5);
        allowBtn.setLayoutParams(abLp);
        allowBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { requestAllFilesAccess(); }
        });
        bar.addView(allowBtn);
        subHeaderBox.addView(bar);
    }

    private void openDocumentPickerForVideo() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, REQ_PICK_VIDEO_FILE);
        } catch (Throwable t) {
            Toast.makeText(this, "No file picker available", Toast.LENGTH_SHORT).show();
        }
    }

    private void openSafFolderPicker() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
            startActivityForResult(i, REQ_PICK_SAF_FOLDER);
        } catch (Throwable t) {
            Toast.makeText(this, "No folder picker available", Toast.LENGTH_SHORT).show();
        }
    }

    private void requestAllFilesAccess() {
        if (Build.VERSION.SDK_INT < 30) {
            reloadLibraryAsync(true);
            return;
        }
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Throwable t) {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            } catch (Throwable ignored) {
                openSafFolderPicker();
            }
        }
    }

    private String resolvePickedDisplayName(Uri uri) {
        android.database.Cursor c = null;
        try {
            c = getContentResolver().query(uri,
                    new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null && c.moveToFirst()) {
                String n = c.getString(0);
                if (n != null && !n.isEmpty()) return n;
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Throwable ignored) {}
        }
        String seg = uri.getLastPathSegment();
        return (seg != null && !seg.isEmpty()) ? seg : "Video";
    }

    private void reloadPlaylistState() {
        if (openedPlaylist != null && !openedPlaylist.isSmart
                && !PlaylistStore.ID_PRIVATE.equals(openedPlaylist.id)) {
            for (PlaylistStore.Playlist p : playlistStore.getAll()) {
                if (p.id.equals(openedPlaylist.id)) { openedPlaylist = p; break; }
            }
        }
        rebuildSubHeader();
        rebuildVisibleRows();
        AppLang.applyToViewTree(this, searchControlRow);
        AppLang.applyToViewTree(this, multiSelectBar);
    }

    private void showPickPlaylistDialog(final VideoItem item) {
        final List<PlaylistStore.Playlist> pls = playlistStore.getAll();
        String[] names = new String[pls.size() + 1];
        for (int i = 0; i < pls.size(); i++) {
            names[i] = pls.get(i).name + " (" + pls.get(i).videoUris.size() + ")";
        }
        names[pls.size()] = "+ Create New Playlist";

        new AlertDialog.Builder(this)
                .setTitle("Add to Playlist")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == pls.size()) {
                            showCreatePlaylistDialog(item);
                        } else {
                            PlaylistStore.Playlist chosen = pls.get(which);
                            boolean added = playlistStore.addVideoToPlaylist(chosen.id, item.uriString);
                            Toast.makeText(MainActivity.this,
                                    added ? "Added to " + chosen.name : "Already in " + chosen.name,
                                    Toast.LENGTH_SHORT).show();
                            if (activeTab == TAB_PLAYLISTS) reloadPlaylistState();
                        }
                    }
                })
                .show();
    }

    private void showCreatePlaylistDialog(final VideoItem autoAddItem) {
        final EditText et = new EditText(this);
        et.setHint("Playlist name");
        et.setSingleLine(true);
        int pad = UiHelper.dp(this, 16);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(pad, pad / 2, pad, 0);
        wrap.addView(et, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle("New Playlist")
                .setView(wrap)
                .setPositiveButton("Create", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String name = et.getText().toString().trim();
                        if (name.isEmpty()) return;
                        PlaylistStore.Playlist created = playlistStore.createPlaylist(name);
                        if (autoAddItem != null) {
                            playlistStore.addVideoToPlaylist(created.id, autoAddItem.uriString);
                            Toast.makeText(MainActivity.this,
                                    "Added to " + created.name, Toast.LENGTH_SHORT).show();
                        }
                        if (activeTab == TAB_PLAYLISTS) {
                            rebuildSubHeader();
                            rebuildVisibleRows();
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showPlaylistMenu(final PlaylistStore.Playlist playlist) {
        if (PlaylistStore.ID_PRIVATE.equals(playlist.id)) {
            final List<String> privOpts = new ArrayList<>();
            if (privateUnlocked) {
                privOpts.add("Open Private Vault");
                privOpts.add("Play All");
                privOpts.add("Change 4-Digit PIN");
                privOpts.add("Lock Private Vault");
            } else {
                privOpts.add(privateVault.hasPin() ? "🔓 Unlock with 4-Digit PIN" : "🔑 Set 4-Digit PIN & Open");
            }
            final String[] pArr = privOpts.toArray(new String[0]);
            new AlertDialog.Builder(this)
                    .setTitle("🔒 Private")
                    .setItems(pArr, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            String ch = pArr[which];
                            if ("Play All".equals(ch)) {
                                openPlayer(getPlaylistMedia(playlist), 0);
                            } else if ("Change 4-Digit PIN".equals(ch)) {
                                showSetPinDialog(true, null);
                            } else if ("Lock Private Vault".equals(ch)) {
                                lockPrivateVault();
                            } else {
                                openPlaylistWithPinCheck(playlist);
                            }
                        }
                    })
                    .show();
            return;
        }
        final List<String> optList = new ArrayList<>();
        optList.add("Play All");
        if (!playlist.isSmart) {
            optList.add("Rename");
            if (!PlaylistStore.ID_FAVOURITE.equals(playlist.id)) {
                optList.add("Delete");
            }
        }
        final String[] opts = optList.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle(playlist.name)
                .setItems(opts, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String ch = opts[which];
                        if ("Play All".equals(ch)) openPlayer(getPlaylistMedia(playlist), 0);
                        else if ("Rename".equals(ch)) showRenamePlaylistDialog(playlist);
                        else if ("Delete".equals(ch)) {
                            playlistStore.deletePlaylist(playlist.id);
                            rebuildVisibleRows();
                        }
                    }
                })
                .show();
    }

    private void showRenamePlaylistDialog(final PlaylistStore.Playlist playlist) {
        final EditText et = new EditText(this);
        et.setText(playlist.name);
        et.setSingleLine(true);
        int pad = UiHelper.dp(this, 16);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(pad, pad / 2, pad, 0);
        wrap.addView(et, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle("Rename Playlist")
                .setView(wrap)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String name = et.getText().toString().trim();
                        if (!name.isEmpty()) {
                            playlistStore.renamePlaylist(playlist.id, name);
                            reloadPlaylistState();
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showAddMediaToPlaylistDialog(final PlaylistStore.Playlist playlist) {
        final List<VideoItem> all = new ArrayList<>();
        all.addAll(library.recentVideos);
        all.addAll(library.recentMusic);
        if (all.isEmpty()) {
            Toast.makeText(this, "No videos or music found on phone", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[all.size()];
        final boolean[] checked = new boolean[all.size()];
        for (int i = 0; i < all.size(); i++) {
            VideoItem v = all.get(i);
            labels[i] = (v.isAudio ? "♫ " : "🎬 ") + v.title + " (" + v.folderName + ")";
            checked[i] = playlist.videoUris.contains(v.uriString);
        }
        new AlertDialog.Builder(this)
                .setTitle("Add Media to " + playlist.name)
                .setMultiChoiceItems(labels, checked, new DialogInterface.OnMultiChoiceClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which, boolean isChecked) {
                        checked[which] = isChecked;
                    }
                })
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        for (int i = 0; i < all.size(); i++) {
                            String uri = all.get(i).uriString;
                            if (checked[i]) playlistStore.addVideoToPlaylist(playlist.id, uri);
                            else playlistStore.removeVideoFromPlaylist(playlist.id, uri);
                        }
                        reloadPlaylistState();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showMediaInfoDialog(VideoItem v) {
        String durText = UniversalPlayer.isHttpStream(v.uriString)
                ? "Live Stream"
                : (v.durationMs > 0 ? VideoItem.formatDuration(v.durationMs) : "Unknown");
        String info = "Title: " + v.displayName
                + (v.isAudio ? "\nArtist: " + v.artist + "\nAlbum: " + v.album : "")
                + "\nFolder: " + v.folderName
                + "\nPath: " + v.path
                + "\nDuration: " + durText
                + "\nSize: " + VideoItem.formatSize(v.sizeBytes)
                + (v.isAudio ? "" : "\nResolution: " + v.width + " × " + v.height)
                + "\nAdded: " + MediaRepository.formatRelativeTime(Math.max(v.dateAddedSec, v.dateModifiedSec));
        new AlertDialog.Builder(this)
                .setTitle("Media Info")
                .setMessage(info)
                .setPositiveButton("Close", null)
                .show();
    }

    private static class GridRowHolder {
        final int type;
        final int cols;
        final LinearLayout rowRoot;
        final View[] slots;
        final Object[] holders;

        GridRowHolder(int type, int cols, LinearLayout rowRoot) {
            this.type = type;
            this.cols = cols;
            this.rowRoot = rowRoot;
            this.slots = new View[cols];
            this.holders = new Object[cols];
        }
    }

    private static class MediaHolder {
        LinearLayout card;
        FrameLayout thumbBox;
        TextView noteTv;
        ImageView iv;
        TextView durBadge;
        FrameLayout resumeTrack;
        View resumeFill;
        TextView titleTv;
        LinearLayout badgesRow;
        TextView resBadge;
        TextView dlBadge;
        TextView resumeBadge;
        TextView metaTv;
        TextView menuBtn;
        TextView checkBadge;
        VideoItem boundItem;
        int boundPos;
        boolean wasAudio = false;
    }

    private static class FolderHolder {
        LinearLayout card;
        FrameLayout previewBox;
        ImageView collageIv;
        TextView icon;
        TextView countPill;
        TextView nameTv;
        TextView pathTv;
        TextView statsTv;
        FolderItem boundFolder;
        int cols = 1;
        boolean audioOnly = false;
        String lastStyleKey = "";
        boolean lastHasCollage = false;
    }

    private List<VideoItem> selectFolderPreviewItems(FolderItem f, boolean audioOnly) {
        if (f == null) return Collections.emptyList();
        List<VideoItem> all = f.collectAllMediaRecursive();
        if (all.isEmpty()) return Collections.emptyList();
        List<VideoItem> picked = new ArrayList<>();
        for (VideoItem v : all) {
            if (v != null && v.uriString != null && v.isAudio == audioOnly) {
                picked.add(v);
            }
        }
        if (picked.isEmpty() && !audioOnly) {
            for (VideoItem v : all) {
                if (v != null && v.uriString != null) picked.add(v);
            }
        }
        if (picked.isEmpty()) return Collections.emptyList();
        Collections.sort(picked, new Comparator<VideoItem>() {
            @Override public int compare(VideoItem a, VideoItem b) {
                int c = Long.compare(b.dateModifiedSec, a.dateModifiedSec);
                if (c != 0) return c;
                String ua = a.uriString != null ? a.uriString : "";
                String ub = b.uriString != null ? b.uriString : "";
                return ua.compareTo(ub);
            }
        });
        int lim = Math.min(8, picked.size());
        return new ArrayList<>(picked.subList(0, lim));
    }

    private void applyFolderVisualState(FolderHolder h, boolean hasCollage) {
        if (h == null || h.icon == null || h.collageIv == null) return;
        h.collageIv.setVisibility(hasCollage ? View.VISIBLE : View.GONE);
        if (h.lastHasCollage == hasCollage && h.icon.getLayoutParams() != null) {
            return;
        }
        h.lastHasCollage = hasCollage;
        if (hasCollage) {
            int badgeSz = UiHelper.dp(MainActivity.this, h.cols == 1 ? 22 : (h.cols >= 4 ? 18 : 24));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    badgeSz, badgeSz, Gravity.TOP | Gravity.START);
            int m = UiHelper.dp(MainActivity.this, h.cols >= 3 ? 4 : 5);
            lp.setMargins(m, m, 0, 0);
            h.icon.setLayoutParams(lp);
            h.icon.setTextSize(h.cols == 1 ? 11 : (h.cols >= 4 ? 9.5f : 12));
            h.icon.setBackground(UiHelper.roundRectPx(MainActivity.this, Color.argb(175, 10, 14, 24), 7));
        } else {
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER);
            h.icon.setLayoutParams(lp);
            h.icon.setTextSize(h.cols == 1 ? 26 : (h.cols == 2 ? 36 : (h.cols == 3 ? 28 : 22)));
            h.icon.setBackground(null);
        }
    }

    private class LibraryAdapter extends BaseAdapter {
        @Override public int getCount() { return displayRows.size(); }
        @Override public Object getItem(int position) {
            return (position >= 0 && position < displayRows.size()) ? displayRows.get(position) : null;
        }
        @Override public long getItemId(int position) { return position; }
        @Override public int getViewTypeCount() { return 6; }

        @Override
        public int getItemViewType(int position) {
            if (position < 0 || position >= displayRows.size()) return GRID_MEDIA;
            GridRow row = (GridRow) displayRows.get(position);
            return row.type;
        }

        @Override
        public View getView(final int position, View convertView, ViewGroup parent) {
            if (position < 0 || position >= displayRows.size()) {
                return convertView != null ? convertView : new View(MainActivity.this);
            }
            GridRow row = (GridRow) displayRows.get(position);
            switch (row.type) {
                case GRID_FOLDER: return bindFolderGridRow(row, convertView);
                case GRID_PLAYLIST: return bindPlaylistGridRow(row, convertView);
                case GRID_IPTV_CHANNEL: return bindIptvGridRow(row, convertView);
                case GRID_IPTV_CATEGORY: return bindIptvCategoryGridRow(row, convertView);
                case GRID_EPG_GUIDE: return bindEpgGuideRow(row, convertView);
                default: return bindMediaGridRow(row, convertView);
            }
        }

        private GridRowHolder createRowShell(int type, int cols) {
            LinearLayout rowRoot = new LinearLayout(MainActivity.this);
            rowRoot.setOrientation(LinearLayout.HORIZONTAL);
            rowRoot.setBaselineAligned(false);
            int vPad = UiHelper.dp(MainActivity.this, cols == 1 ? 4 : 3);
            rowRoot.setPadding(0, vPad, 0, vPad);
            GridRowHolder grh = new GridRowHolder(type, cols, rowRoot);
            int gap = UiHelper.dp(MainActivity.this, cols <= 2 ? 8 : 6);
            for (int c = 0; c < cols; c++) {
                View slot;
                Object cellHolder;
                if (type == GRID_FOLDER) {
                    FolderHolder fh = createFolderCell(cols);
                    slot = fh.card;
                    cellHolder = fh;
                } else if (type == GRID_PLAYLIST) {
                    PlaylistHolder ph = createPlaylistCell(cols);
                    slot = ph.card;
                    cellHolder = ph;
                } else if (type == GRID_IPTV_CHANNEL) {
                    IptvHolder ih = createIptvCell(cols);
                    slot = ih.card;
                    cellHolder = ih;
                } else if (type == GRID_IPTV_CATEGORY) {
                    IptvCategoryHolder ch = createIptvCategoryCell(cols);
                    slot = ch.card;
                    cellHolder = ch;
                } else if (type == GRID_EPG_GUIDE) {
                    EpgGuideHolder eh = createEpgGuideCell();
                    slot = eh.card;
                    cellHolder = eh;
                } else {
                    MediaHolder mh = createMediaCell(cols);
                    slot = mh.card;
                    cellHolder = mh;
                }
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                if (cols > 1) {
                    lp.leftMargin = c == 0 ? 0 : gap / 2;
                    lp.rightMargin = c == cols - 1 ? 0 : gap / 2;
                }
                slot.setLayoutParams(lp);
                grh.slots[c] = slot;
                grh.holders[c] = cellHolder;
                rowRoot.addView(slot);
            }
            rowRoot.setTag(grh);
            return grh;
        }

        private GridRowHolder ensureRowShell(GridRow row, View convertView) {
            if (convertView != null && convertView.getTag() instanceof GridRowHolder) {
                GridRowHolder existing = (GridRowHolder) convertView.getTag();
                if (existing.type == row.type && existing.cols == row.cols) {
                    return existing;
                }
            }
            return createRowShell(row.type, row.cols);
        }

        private int approxSlotInnerWidthPx(int cols, int cardPadDp) {
            int gapDp = cols <= 2 ? 8 : 6;
            int sideMarginDp = getResponsiveSideMarginDp() * 2;
            int totalMarginDp = sideMarginDp + Math.max(0, cols - 1) * gapDp;
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int cardW = Math.max(UiHelper.dp(MainActivity.this, 60),
                    (screenW - UiHelper.dp(MainActivity.this, totalMarginDp)) / Math.max(1, cols));
            return Math.max(UiHelper.dp(MainActivity.this, 44), cardW - UiHelper.dp(MainActivity.this, cardPadDp * 2));
        }

        private MediaHolder createMediaCell(int cols) {
            final MediaHolder h = new MediaHolder();
            boolean isGrid = cols >= 2;
            int padDp = !isGrid ? 10 : (cols == 2 ? 7 : (cols == 3 ? 6 : 4));
            h.card = new LinearLayout(MainActivity.this);
            h.card.setOrientation(isGrid ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            h.card.setGravity(isGrid ? Gravity.NO_GRAVITY : Gravity.CENTER_VERTICAL);
            h.card.setBackground(UiHelper.borderedRectPx(
                    MainActivity.this, UiHelper.BG_CARD, UiHelper.BORDER_SUBTLE, 1, cols >= 3 ? 11 : 14));
            h.card.setElevation(UiHelper.dp(MainActivity.this, isGrid ? 2 : 3));
            int pad = UiHelper.dp(MainActivity.this, padDp);
            h.card.setPadding(pad, pad, pad, pad);

            h.thumbBox = new FrameLayout(MainActivity.this);
            h.thumbBox.setBackground(UiHelper.makeGradientCard(
                    MainActivity.this,
                    UiHelper.blendColor(UiHelper.BG_ELEVATED, UiHelper.ACCENT, 0.14f),
                    UiHelper.BG_ELEVATED,
                    UiHelper.withAlpha(UiHelper.ACCENT, 70),
                    1, 10));
            h.thumbBox.setClipToOutline(true);

            h.noteTv = new TextView(MainActivity.this);
            h.noteTv.setText("♫");
            h.noteTv.setTextSize(!isGrid ? 26 : (cols == 2 ? 25 : (cols == 3 ? 21 : 17)));
            h.noteTv.setTextColor(UiHelper.ACCENT);
            h.noteTv.setGravity(Gravity.CENTER);
            h.thumbBox.addView(h.noteTv);

            h.iv = new ImageView(MainActivity.this);
            h.iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            h.iv.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            h.thumbBox.addView(h.iv);

            h.durBadge = UiHelper.makeBadge(
                    MainActivity.this, "0:00", Color.argb(200, 0, 0, 0), Color.WHITE);
            if (cols >= 3) h.durBadge.setTextSize(8.5f);
            else if (cols == 2) h.durBadge.setTextSize(9.5f);
            FrameLayout.LayoutParams dbLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.END);
            dbLp.setMargins(0, 0, UiHelper.dp(MainActivity.this, 4), UiHelper.dp(MainActivity.this, 6));
            h.durBadge.setLayoutParams(dbLp);
            h.thumbBox.addView(h.durBadge);

            h.resumeTrack = new FrameLayout(MainActivity.this);
            h.resumeTrack.setBackgroundColor(Color.argb(140, 0, 0, 0));
            h.resumeTrack.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(MainActivity.this, 3), Gravity.BOTTOM));
            h.resumeFill = new View(MainActivity.this);
            h.resumeFill.setBackgroundColor(Color.parseColor("#38BDF8"));
            h.resumeTrack.addView(h.resumeFill);
            h.thumbBox.addView(h.resumeTrack);

            if (isGrid) {
                h.resBadge = UiHelper.makeBadge(MainActivity.this, "", Color.argb(190, 15, 23, 42), UiHelper.ACCENT);
                h.resBadge.setTextSize(cols == 2 ? 9f : 8f);
                FrameLayout.LayoutParams rbLp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.TOP | Gravity.START);
                rbLp.setMargins(UiHelper.dp(MainActivity.this, 4), UiHelper.dp(MainActivity.this, 4), 0, 0);
                h.resBadge.setLayoutParams(rbLp);
                h.thumbBox.addView(h.resBadge);

                h.menuBtn = new TextView(MainActivity.this);
                h.menuBtn.setText("⋮");
                h.menuBtn.setTextColor(Color.WHITE);
                h.menuBtn.setTextSize(14);
                h.menuBtn.setGravity(Gravity.CENTER);
                h.menuBtn.setBackground(UiHelper.roundRectPx(MainActivity.this, Color.argb(155, 0, 0, 0), 12));
                FrameLayout.LayoutParams mbLp = new FrameLayout.LayoutParams(
                        UiHelper.dp(MainActivity.this, 24), UiHelper.dp(MainActivity.this, 24),
                        Gravity.TOP | Gravity.END);
                mbLp.setMargins(0, UiHelper.dp(MainActivity.this, 4), UiHelper.dp(MainActivity.this, 4), 0);
                h.menuBtn.setLayoutParams(mbLp);
                h.menuBtn.setVisibility(cols <= 3 ? View.VISIBLE : View.GONE);
                h.thumbBox.addView(h.menuBtn);
            }

            h.checkBadge = new TextView(MainActivity.this);
            h.checkBadge.setText("☐");
            h.checkBadge.setTextSize(13f);
            h.checkBadge.setTypeface(null, Typeface.BOLD);
            h.checkBadge.setGravity(Gravity.CENTER);
            h.checkBadge.setTextColor(Color.WHITE);
            FrameLayout.LayoutParams cbLp = new FrameLayout.LayoutParams(
                    UiHelper.dp(MainActivity.this, 24), UiHelper.dp(MainActivity.this, 24),
                    Gravity.TOP | Gravity.END);
            cbLp.setMargins(0, UiHelper.dp(MainActivity.this, 4), UiHelper.dp(MainActivity.this, 4), 0);
            h.checkBadge.setLayoutParams(cbLp);
            h.checkBadge.setVisibility(View.GONE);
            h.thumbBox.addView(h.checkBadge);

            h.card.addView(h.thumbBox);

            LinearLayout infoCol = new LinearLayout(MainActivity.this);
            infoCol.setOrientation(LinearLayout.VERTICAL);
            if (isGrid) {
                LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                icLp.topMargin = UiHelper.dp(MainActivity.this, cols == 4 ? 4 : 6);
                infoCol.setLayoutParams(icLp);
            } else {
                LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                icLp.leftMargin = UiHelper.dp(MainActivity.this, 10);
                infoCol.setLayoutParams(icLp);
            }

            h.titleTv = new TextView(MainActivity.this);
            h.titleTv.setTextColor(UiHelper.TEXT_PRIMARY);
            h.titleTv.setTextSize(!isGrid ? 14 : (cols == 2 ? 12.5f : (cols == 3 ? 11.2f : 10f)));
            h.titleTv.setTypeface(null, Typeface.BOLD);
            h.titleTv.setMaxLines(2);
            h.titleTv.setEllipsize(TextUtils.TruncateAt.END);
            infoCol.addView(h.titleTv);

            LinearLayout badges = new LinearLayout(MainActivity.this);
            h.badgesRow = badges;
            badges.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bLp.topMargin = UiHelper.dp(MainActivity.this, isGrid ? 3 : 5);
            badges.setLayoutParams(bLp);

            if (!isGrid) {
                h.resBadge = UiHelper.makeBadge(MainActivity.this, "", UiHelper.ACCENT_DIM, UiHelper.ACCENT);
                badges.addView(h.resBadge);
            }

            h.dlBadge = UiHelper.makeBadge(MainActivity.this, isGrid ? "DL" : "Downloaded",
                    Color.parseColor("#133A2E"), UiHelper.GREEN);
            if (!isGrid) {
                LinearLayout.LayoutParams dlLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                dlLp.leftMargin = UiHelper.dp(MainActivity.this, 5);
                h.dlBadge.setLayoutParams(dlLp);
            } else {
                h.dlBadge.setTextSize(8.5f);
            }
            badges.addView(h.dlBadge);

            h.resumeBadge = UiHelper.makeBadge(MainActivity.this, "Resume",
                    Color.parseColor("#3B2A12"), UiHelper.AMBER);
            LinearLayout.LayoutParams rsLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rsLp.leftMargin = UiHelper.dp(MainActivity.this, 4);
            h.resumeBadge.setLayoutParams(rsLp);
            if (isGrid) h.resumeBadge.setTextSize(8.5f);
            badges.addView(h.resumeBadge);
            infoCol.addView(badges);

            h.metaTv = new TextView(MainActivity.this);
            h.metaTv.setTextColor(UiHelper.TEXT_SECONDARY);
            h.metaTv.setTextSize(!isGrid ? 11 : (cols == 2 ? 10.5f : 10f));
            h.metaTv.setSingleLine(true);
            h.metaTv.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mLp.topMargin = UiHelper.dp(MainActivity.this, isGrid ? 2 : 4);
            h.metaTv.setLayoutParams(mLp);
            infoCol.addView(h.metaTv);
            h.card.addView(infoCol);

            if (!isGrid) {
                h.menuBtn = new TextView(MainActivity.this);
                h.menuBtn.setText("⋮");
                h.menuBtn.setTextColor(UiHelper.TEXT_SECONDARY);
                h.menuBtn.setTextSize(20);
                h.menuBtn.setGravity(Gravity.CENTER);
                h.menuBtn.setPadding(UiHelper.dp(MainActivity.this, 10), UiHelper.dp(MainActivity.this, 8),
                        UiHelper.dp(MainActivity.this, 6), UiHelper.dp(MainActivity.this, 8));
                h.card.addView(h.menuBtn);
            }

            h.menuBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    if (h.boundItem != null) showMediaMenu(h.boundItem, cachedMediaList, h.boundPos);
                }
            });
            h.card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    if (h.boundItem == null) return;
                    if (multiSelectMode) {
                        if (UniversalPlayer.isHttpStream(h.boundItem.uriString)) return;
                        if (selectedDeleteUris.contains(h.boundItem.uriString)) {
                            selectedDeleteUris.remove(h.boundItem.uriString);
                        } else {
                            selectedDeleteUris.add(h.boundItem.uriString);
                        }
                        updateMultiSelectBar();
                        if (listAdapter != null) listAdapter.notifyDataSetChanged();
                    } else {
                        openPlayer(cachedMediaList, h.boundPos);
                    }
                }
            });
            h.card.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View view) {
                    if (h.boundItem == null) return true;
                    if (multiSelectMode) {
                        h.card.performClick();
                    } else {
                        showMediaMenu(h.boundItem, cachedMediaList, h.boundPos);
                    }
                    return true;
                }
            });
            UiHelper.attachTvFocusHighlight(h.card, 12);
            return h;
        }

        private View bindMediaGridRow(GridRow row, View convertView) {
            GridRowHolder grh = ensureRowShell(row, convertView);
            int cols = row.cols;
            int padDp = cols == 1 ? 10 : (cols == 2 ? 7 : (cols == 3 ? 6 : 4));
            int gridTrackW = approxSlotInnerWidthPx(cols, padDp);
            boolean roomyGrid = cols == 1 || gridTrackW >= UiHelper.dp(MainActivity.this, 148);
            for (int c = 0; c < cols; c++) {
                MediaHolder h = (MediaHolder) grh.holders[c];
                // If this cell is being recycled while hosting an active preview, stop it cleanly.
                if (previewActiveHolder == h) {
                    restoreActivePreviewCardThumbnail();
                }
                if (c >= row.items.size()) {
                    h.boundItem = null;
                    grh.slots[c].setVisibility(View.INVISIBLE);
                    continue;
                }
                grh.slots[c].setVisibility(View.VISIBLE);
                VideoItem v = (VideoItem) row.items.get(c);
                h.boundItem = v;
                h.boundPos = row.mediaIndices.get(c);

                int thumbW;
                int thumbH;
                if (cols == 1) {
                    thumbW = v.isAudio ? UiHelper.dp(MainActivity.this, 68) : UiHelper.dp(MainActivity.this, 120);
                    thumbH = v.isAudio ? UiHelper.dp(MainActivity.this, 68) : UiHelper.dp(MainActivity.this, 72);
                } else {
                    thumbW = ViewGroup.LayoutParams.MATCH_PARENT;
                    if (v.isAudio) {
                        thumbH = Math.max(UiHelper.dp(MainActivity.this, 56),
                                Math.min(UiHelper.dp(MainActivity.this, 136), Math.round(gridTrackW * 0.56f)));
                    } else {
                        thumbH = Math.max(UiHelper.dp(MainActivity.this, 64),
                                Math.min(UiHelper.dp(MainActivity.this, 185), Math.round(gridTrackW * 9f / 16f)));
                    }
                }
                ViewGroup.LayoutParams tLp = h.thumbBox.getLayoutParams();
                if (tLp == null || tLp.width != thumbW || tLp.height != thumbH || h.wasAudio != v.isAudio) {
                    h.thumbBox.setLayoutParams(new LinearLayout.LayoutParams(thumbW, thumbH));
                    h.wasAudio = v.isAudio;
                }
                if (cols >= 2) {
                    h.titleTv.setTextSize(roomyGrid ? 12.5f : (cols == 3 ? 11.2f : 10.2f));
                    if (h.badgesRow != null) h.badgesRow.setVisibility(roomyGrid ? View.VISIBLE : View.GONE);
                    if (h.metaTv != null) h.metaTv.setVisibility(roomyGrid ? View.VISIBLE : View.GONE);
                    if (h.menuBtn != null) h.menuBtn.setVisibility(!multiSelectMode && (cols <= 3 || roomyGrid) ? View.VISIBLE : View.GONE);
                }
                boolean isSelected = multiSelectMode && v.uriString != null && selectedDeleteUris.contains(v.uriString);
                if (h.checkBadge != null) {
                    if (multiSelectMode && !UniversalPlayer.isHttpStream(v.uriString)) {
                        h.checkBadge.setVisibility(View.VISIBLE);
                        h.checkBadge.setText(isSelected ? "✓" : "");
                        h.checkBadge.setBackground(UiHelper.roundRectPx(
                                MainActivity.this,
                                isSelected ? UiHelper.ACCENT : Color.argb(150, 0, 0, 0),
                                12));
                    } else {
                        h.checkBadge.setVisibility(View.GONE);
                    }
                }
                h.card.setBackground(UiHelper.borderedRectPx(
                        MainActivity.this,
                        isSelected ? UiHelper.blendColor(UiHelper.BG_CARD, UiHelper.ACCENT, 0.22f) : UiHelper.BG_CARD,
                        isSelected ? UiHelper.ACCENT : UiHelper.BORDER_SUBTLE,
                        isSelected ? 2 : 1,
                        cols >= 3 ? 11 : 14));
                h.noteTv.setText(v.isAudio ? "♫" : "🎬");
                h.noteTv.setVisibility(View.VISIBLE);
                ThumbnailLoader.load(MainActivity.this, v, h.iv, throttledMetaRefreshRunnable);

                applyMediaBadges(h, v, roomyGrid ? Math.min(cols, 2) : cols);
                h.titleTv.setText(v.title);
                h.dlBadge.setVisibility((cols <= 2 || roomyGrid) && v.isInDownloadFolder() ? View.VISIBLE : View.GONE);

                // Issue #60: Show blue playback progress bar & Resume badge on both audio & video thumbnails
                int savedMs = (v.durationMs > 0) ? settings.getSavedPosition(v.uriString) : 0;
                if (savedMs > 2000 && savedMs < v.durationMs - 3000) {
                    h.resumeTrack.setVisibility(View.VISIBLE);
                    float ratio = Math.max(0.05f, Math.min(1f, savedMs / (float) v.durationMs));
                    int trackW = cols == 1 ? thumbW : gridTrackW;
                    int fillW = Math.max(1, Math.round(trackW * ratio));
                    ViewGroup.LayoutParams rLp = h.resumeFill.getLayoutParams();
                    if (rLp == null || rLp.width != fillW) {
                        h.resumeFill.setLayoutParams(new FrameLayout.LayoutParams(
                                fillW, ViewGroup.LayoutParams.MATCH_PARENT));
                    }
                    if (cols <= 2 || roomyGrid) {
                        h.resumeBadge.setVisibility(View.VISIBLE);
                        h.resumeBadge.setText(cols == 1 ? ("Resume " + VideoItem.formatDuration(savedMs)) : "Resume");
                    } else {
                        h.resumeBadge.setVisibility(View.GONE);
                    }
                } else {
                    h.resumeTrack.setVisibility(View.GONE);
                    h.resumeBadge.setVisibility(View.GONE);
                }

                if (cols < 4 || roomyGrid) {
                    String rel = MediaRepository.formatRelativeTime(Math.max(v.dateAddedSec, v.dateModifiedSec));
                    if (cols == 1) {
                        String prefix = v.isAudio ? (v.artist + " • " + v.folderName) : v.folderName;
                        h.metaTv.setText(prefix + " • " + VideoItem.formatSize(v.sizeBytes)
                                + (rel.isEmpty() ? "" : " • " + rel));
                    } else if (cols == 2 || roomyGrid) {
                        String lead = v.isAudio ? (v.artist != null && !v.artist.isEmpty() ? v.artist : v.folderName) : v.folderName;
                        h.metaTv.setText(lead + " • " + VideoItem.formatSize(v.sizeBytes));
                    } else {
                        h.metaTv.setText(VideoItem.formatSize(v.sizeBytes) + (rel.isEmpty() ? "" : " • " + rel));
                    }
                }
            }
            return grh.rowRoot;
        }

        private FolderHolder createFolderCell(int cols) {
            final FolderHolder h = new FolderHolder();
            h.cols = cols;
            boolean isGrid = cols >= 2;
            h.card = new LinearLayout(MainActivity.this);
            h.card.setOrientation(isGrid ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            h.card.setGravity(isGrid ? Gravity.TOP : Gravity.CENTER_VERTICAL);
            h.card.setBackground(UiHelper.borderedRectPx(
                    MainActivity.this, UiHelper.BG_CARD, UiHelper.BORDER_SUBTLE, 1, cols >= 3 ? 12 : 14));
            h.card.setElevation(UiHelper.dp(MainActivity.this, 2));
            int pad = UiHelper.dp(MainActivity.this, !isGrid ? 10 : (cols == 2 ? 8 : (cols == 3 ? 7 : 5)));
            h.card.setPadding(pad, pad, pad, pad);

            h.previewBox = new FrameLayout(MainActivity.this);
            h.previewBox.setClipToOutline(true);
            int padDp = !isGrid ? 10 : (cols == 2 ? 8 : (cols == 3 ? 7 : 5));
            int slotW = approxSlotInnerWidthPx(cols, padDp);
            int prevW = !isGrid ? UiHelper.dp(MainActivity.this, 78) : ViewGroup.LayoutParams.MATCH_PARENT;
            int prevH = !isGrid ? UiHelper.dp(MainActivity.this, 64)
                    : Math.max(UiHelper.dp(MainActivity.this, 76),
                    Math.min(UiHelper.dp(MainActivity.this, 152), Math.round(slotW * 0.60f)));
            h.previewBox.setLayoutParams(new LinearLayout.LayoutParams(prevW, prevH));

            h.collageIv = new ImageView(MainActivity.this);
            h.collageIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            h.collageIv.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            h.collageIv.setVisibility(View.GONE);
            h.previewBox.addView(h.collageIv);

            h.icon = new TextView(MainActivity.this);
            h.icon.setGravity(Gravity.CENTER);
            h.icon.setTextSize(!isGrid ? 26 : (cols == 2 ? 36 : (cols == 3 ? 28 : 22)));
            h.icon.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
            h.previewBox.addView(h.icon);

            h.countPill = UiHelper.makeBadge(MainActivity.this, "", Color.argb(195, 8, 12, 22), Color.WHITE);
            h.countPill.setTextSize(cols >= 4 ? 8f : 9.2f);
            h.countPill.setPadding(UiHelper.dp(MainActivity.this, 5), UiHelper.dp(MainActivity.this, 1),
                    UiHelper.dp(MainActivity.this, 5), UiHelper.dp(MainActivity.this, 1));
            FrameLayout.LayoutParams cpLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.END);
            cpLp.setMargins(0, 0, UiHelper.dp(MainActivity.this, 5), UiHelper.dp(MainActivity.this, 5));
            h.countPill.setLayoutParams(cpLp);
            h.countPill.setVisibility(isGrid ? View.VISIBLE : View.GONE);
            h.previewBox.addView(h.countPill);

            h.card.addView(h.previewBox);

            LinearLayout col = new LinearLayout(MainActivity.this);
            col.setOrientation(LinearLayout.VERTICAL);
            if (isGrid) {
                col.setGravity(Gravity.CENTER_HORIZONTAL);
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                cLp.topMargin = UiHelper.dp(MainActivity.this, 7);
                col.setLayoutParams(cLp);
            } else {
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                cLp.leftMargin = UiHelper.dp(MainActivity.this, 12);
                col.setLayoutParams(cLp);
            }

            h.nameTv = new TextView(MainActivity.this);
            h.nameTv.setTextColor(UiHelper.TEXT_PRIMARY);
            h.nameTv.setTextSize(!isGrid ? 15 : (cols == 2 ? 13 : (cols == 3 ? 11.5f : 10.2f)));
            h.nameTv.setTypeface(null, Typeface.BOLD);
            h.nameTv.setMaxLines(isGrid ? 2 : 1);
            h.nameTv.setSingleLine(!isGrid);
            h.nameTv.setEllipsize(TextUtils.TruncateAt.END);
            if (isGrid) h.nameTv.setGravity(Gravity.CENTER_HORIZONTAL);
            col.addView(h.nameTv);

            h.pathTv = new TextView(MainActivity.this);
            h.pathTv.setTextColor(UiHelper.TEXT_SECONDARY);
            h.pathTv.setTextSize(11);
            h.pathTv.setSingleLine(true);
            h.pathTv.setEllipsize(TextUtils.TruncateAt.END);
            if (isGrid) h.pathTv.setVisibility(View.GONE);
            col.addView(h.pathTv);

            h.statsTv = new TextView(MainActivity.this);
            h.statsTv.setTextColor(UiHelper.ACCENT);
            h.statsTv.setTextSize(!isGrid ? 11 : (cols == 2 ? 10.2f : (cols == 3 ? 9.5f : 8.5f)));
            h.statsTv.setSingleLine(true);
            h.statsTv.setEllipsize(TextUtils.TruncateAt.END);
            if (isGrid) h.statsTv.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            stLp.topMargin = UiHelper.dp(MainActivity.this, 3);
            h.statsTv.setLayoutParams(stLp);
            col.addView(h.statsTv);
            h.card.addView(col);

            TextView moveBtn = new TextView(MainActivity.this);
            moveBtn.setText("⇅");
            moveBtn.setTextColor(UiHelper.TEXT_SECONDARY);
            moveBtn.setTextSize(isGrid ? 14 : 18);
            moveBtn.setPadding(UiHelper.dp(MainActivity.this, 8), UiHelper.dp(MainActivity.this, 6),
                    UiHelper.dp(MainActivity.this, 4), UiHelper.dp(MainActivity.this, 6));
            moveBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (h.boundFolder != null) showFolderReorderMenu(h.boundFolder);
                }
            });
            if (isGrid) {
                FrameLayout.LayoutParams mb = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
                moveBtn.setLayoutParams(mb);
                h.previewBox.addView(moveBtn);
            } else {
                h.card.addView(moveBtn);
            }

            if (!isGrid) {
                TextView arrow = new TextView(MainActivity.this);
                arrow.setText("›");
                arrow.setTextColor(UiHelper.TEXT_SECONDARY);
                arrow.setTextSize(22);
                arrow.setPadding(UiHelper.dp(MainActivity.this, 8), 0, UiHelper.dp(MainActivity.this, 4), 0);
                h.card.addView(arrow);
            }

            h.card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (h.boundFolder == null) return;
                    if (activeTab == TAB_MUSIC) {
                        openedMusicFolder = h.boundFolder;
                    } else if (settings.isFolderHierarchyEnabled() && h.boundFolder.isTreeNode) {
                        currentTreeFolder = h.boundFolder;
                        saveCurrentFolderContext();
                    } else {
                        openedFolder = h.boundFolder;
                        saveCurrentFolderContext();
                    }
                    if (listView != null) listView.setSelection(0);
                    rebuildSubHeader();
                    rebuildVisibleRows();
                }
            });
            h.card.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    if (h.boundFolder == null) return false;
                    showFolderReorderMenu(h.boundFolder);
                    return true;
                }
            });
            UiHelper.attachTvFocusHighlight(h.card, 14);
            return h;
        }

        private View bindFolderGridRow(GridRow row, View convertView) {
            GridRowHolder grh = ensureRowShell(row, convertView);
            int cols = row.cols;
            boolean isMus = activeTab == TAB_MUSIC;
            int padDp = cols == 1 ? 10 : (cols == 2 ? 8 : (cols == 3 ? 7 : 5));
            int gridTrackW = approxSlotInnerWidthPx(cols, padDp);
            boolean collageOn = settings != null && settings.isFolderCollageEnabled();
            for (int c = 0; c < cols; c++) {
                final FolderHolder h = (FolderHolder) grh.holders[c];
                h.cols = cols;
                if (c >= row.items.size()) {
                    h.boundFolder = null;
                    h.collageIv.setTag(null);
                    h.collageIv.setImageDrawable(null);
                    grh.slots[c].setVisibility(View.INVISIBLE);
                    continue;
                }
                grh.slots[c].setVisibility(View.VISIBLE);
                FolderItem f = (FolderItem) row.items.get(c);
                h.boundFolder = f;
                boolean audioOnlyFolder = isMus || (f.totalVideoCount == 0 && f.totalAudioCount > 0);
                h.audioOnly = audioOnlyFolder;

                int prevW = (cols == 1) ? UiHelper.dp(MainActivity.this, 78) : ViewGroup.LayoutParams.MATCH_PARENT;
                int prevH = (cols == 1) ? UiHelper.dp(MainActivity.this, 64)
                        : Math.max(UiHelper.dp(MainActivity.this, 76),
                        Math.min(UiHelper.dp(MainActivity.this, 152), Math.round(gridTrackW * 0.60f)));
                ViewGroup.LayoutParams pLp = h.previewBox.getLayoutParams();
                if (pLp == null || pLp.width != prevW || pLp.height != prevH) {
                    h.previewBox.setLayoutParams(new LinearLayout.LayoutParams(prevW, prevH));
                }

                h.icon.setText(audioOnlyFolder ? "🎵" : "📁");
                String styleKey = (audioOnlyFolder ? "aud" : "vid") + ":" + cols;
                if (!styleKey.equals(h.lastStyleKey)) {
                    h.lastStyleKey = styleKey;
                    int subtleTint = audioOnlyFolder ? UiHelper.ACCENT : UiHelper.AMBER;
                    h.previewBox.setBackground(UiHelper.borderedRectPx(
                            MainActivity.this,
                            UiHelper.blendColor(UiHelper.BG_ELEVATED, subtleTint, 0.14f),
                            UiHelper.withAlpha(subtleTint, 70),
                            1, 12));
                }

                int totalItems = Math.max(f.videos.size(), f.getTotalMediaCount());
                if (cols >= 2 && totalItems > 0) {
                    h.countPill.setVisibility(View.VISIBLE);
                    h.countPill.setText(String.valueOf(totalItems));
                } else {
                    h.countPill.setVisibility(View.GONE);
                }

                if (collageOn) {
                    List<VideoItem> cands = selectFolderPreviewItems(f, audioOnlyFolder);
                    if (!cands.isEmpty()) {
                        String cKey = ThumbnailLoader.buildFolderCollageKey(f.key, cands);
                        ThumbnailLoader.loadFolderCollage(MainActivity.this, cKey, cands, h.collageIv,
                                new ThumbnailLoader.FolderCollageCallback() {
                                    @Override public void onCollageResult(String key, boolean hasCollage) {
                                        applyFolderVisualState(h, hasCollage);
                                    }
                                });
                    } else {
                        h.collageIv.setTag(null);
                        h.collageIv.setImageDrawable(null);
                        applyFolderVisualState(h, false);
                    }
                } else {
                    h.collageIv.setTag(null);
                    h.collageIv.setImageDrawable(null);
                    applyFolderVisualState(h, false);
                }

                h.nameTv.setText(f.name);
                String summary = formatFolderStats(f, isMus, cols);
                if (cols == 1) {
                    h.pathTv.setText(f.path);
                    String rel = MediaRepository.formatRelativeTime(f.latestDateSec);
                    h.statsTv.setText(summary + (rel.isEmpty() ? "" : " • " + rel));
                } else {
                    h.statsTv.setText(summary);
                }
            }
            return grh.rowRoot;
        }

        private String formatFolderStats(FolderItem f, boolean isMus, int cols) {
            if (isMus) {
                return f.videos.size() + (cols >= 3 ? " songs" : " songs • " + VideoItem.formatSize(f.totalSizeBytes));
            }
            StringBuilder sb = new StringBuilder();
            if (f.isTreeNode && !f.subfolders.isEmpty()) {
                sb.append(f.subfolders.size()).append(f.subfolders.size() == 1 ? " folder" : " folders");
            }
            if (f.totalVideoCount > 0) {
                if (sb.length() > 0) sb.append(" • ");
                sb.append(f.totalVideoCount).append(cols >= 3 ? " vid" : (f.totalVideoCount == 1 ? " video" : " videos"));
            }
            if (f.totalAudioCount > 0) {
                if (sb.length() > 0) sb.append(" • ");
                sb.append(f.totalAudioCount).append(cols >= 3 ? " aud" : (f.totalAudioCount == 1 ? " song" : " songs"));
            }
            if (sb.length() == 0) {
                sb.append(f.videos.size()).append(" items");
            }
            if (cols <= 2 && f.totalSizeBytes > 0) {
                sb.append(" • ").append(VideoItem.formatSize(f.totalSizeBytes));
            }
            return sb.toString();
        }

        private class PlaylistHolder {
            LinearLayout card;
            TextView icon;
            TextView nameTv;
            TextView countTv;
            PlaylistStore.Playlist boundPlaylist;
            String lastPlaylistStyleKey = "";
        }

        private PlaylistHolder createPlaylistCell(int cols) {
            final PlaylistHolder h = new PlaylistHolder();
            boolean isGrid = cols >= 2;
            h.card = new LinearLayout(MainActivity.this);
            h.card.setOrientation(isGrid ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            h.card.setGravity(isGrid ? Gravity.CENTER_HORIZONTAL : Gravity.CENTER_VERTICAL);
            h.card.setBackground(UiHelper.borderedRectPx(
                    MainActivity.this, UiHelper.BG_CARD, UiHelper.BORDER_SUBTLE, 1, cols >= 3 ? 12 : 14));
            h.card.setElevation(UiHelper.dp(MainActivity.this, 2));
            int pad = UiHelper.dp(MainActivity.this, !isGrid ? 12 : (cols == 2 ? 10 : 8));
            h.card.setPadding(pad, pad, pad, pad);

            int iconSz = UiHelper.dp(MainActivity.this, !isGrid ? 46 : (cols == 2 ? 40 : (cols == 3 ? 34 : 28)));
            h.icon = new TextView(MainActivity.this);
            h.icon.setTextColor(UiHelper.PURPLE);
            h.icon.setTextSize(!isGrid ? 20 : (cols == 2 ? 18 : (cols == 3 ? 16 : 14)));
            h.icon.setTypeface(null, Typeface.BOLD);
            h.icon.setGravity(Gravity.CENTER);
            h.icon.setBackground(UiHelper.roundRectPx(MainActivity.this, UiHelper.ACCENT_DIM, 10));
            h.icon.setLayoutParams(new LinearLayout.LayoutParams(iconSz, iconSz));

            TextView menuBtn = new TextView(MainActivity.this);
            menuBtn.setText("⋮");
            menuBtn.setTextColor(UiHelper.TEXT_SECONDARY);
            menuBtn.setTextSize(isGrid ? 16 : 20);
            menuBtn.setPadding(UiHelper.dp(MainActivity.this, 6), UiHelper.dp(MainActivity.this, 2),
                    UiHelper.dp(MainActivity.this, 4), UiHelper.dp(MainActivity.this, 2));
            menuBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (h.boundPlaylist != null) showPlaylistMenu(h.boundPlaylist);
                }
            });

            if (isGrid) {
                FrameLayout topHeader = new FrameLayout(MainActivity.this);
                topHeader.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                FrameLayout.LayoutParams icFp = new FrameLayout.LayoutParams(iconSz, iconSz, Gravity.CENTER);
                h.icon.setLayoutParams(icFp);
                topHeader.addView(h.icon);
                FrameLayout.LayoutParams mbFp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.TOP | Gravity.END);
                menuBtn.setLayoutParams(mbFp);
                topHeader.addView(menuBtn);
                h.card.addView(topHeader);

                LinearLayout col = new LinearLayout(MainActivity.this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(Gravity.CENTER_HORIZONTAL);
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                cLp.topMargin = UiHelper.dp(MainActivity.this, 6);
                col.setLayoutParams(cLp);

                h.nameTv = new TextView(MainActivity.this);
                h.nameTv.setTextColor(UiHelper.TEXT_PRIMARY);
                h.nameTv.setTextSize(cols == 2 ? 13 : (cols == 3 ? 11.5f : 10f));
                h.nameTv.setTypeface(null, Typeface.BOLD);
                h.nameTv.setGravity(Gravity.CENTER_HORIZONTAL);
                h.nameTv.setMaxLines(2);
                h.nameTv.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(h.nameTv);

                h.countTv = new TextView(MainActivity.this);
                h.countTv.setTextColor(UiHelper.TEXT_SECONDARY);
                h.countTv.setTextSize(cols == 2 ? 10.5f : (cols == 3 ? 9.5f : 8.5f));
                h.countTv.setGravity(Gravity.CENTER_HORIZONTAL);
                h.countTv.setMaxLines(2);
                h.countTv.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(h.countTv);
                h.card.addView(col);
            } else {
                h.card.addView(h.icon);

                LinearLayout col = new LinearLayout(MainActivity.this);
                col.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                cLp.leftMargin = UiHelper.dp(MainActivity.this, 12);
                col.setLayoutParams(cLp);

                h.nameTv = new TextView(MainActivity.this);
                h.nameTv.setTextColor(UiHelper.TEXT_PRIMARY);
                h.nameTv.setTextSize(15);
                h.nameTv.setTypeface(null, Typeface.BOLD);
                col.addView(h.nameTv);

                h.countTv = new TextView(MainActivity.this);
                h.countTv.setTextColor(UiHelper.TEXT_SECONDARY);
                h.countTv.setTextSize(12);
                col.addView(h.countTv);
                h.card.addView(col);

                h.card.addView(menuBtn);
            }

            h.card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (h.boundPlaylist == null) return;
                    openPlaylistWithPinCheck(h.boundPlaylist);
                }
            });
            h.card.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    if (h.boundPlaylist != null) showPlaylistMenu(h.boundPlaylist);
                    return true;
                }
            });
            UiHelper.attachTvFocusHighlight(h.card, 14);
            return h;
        }

        private View bindPlaylistGridRow(GridRow row, View convertView) {
            GridRowHolder grh = ensureRowShell(row, convertView);
            int cols = row.cols;
            for (int c = 0; c < cols; c++) {
                PlaylistHolder h = (PlaylistHolder) grh.holders[c];
                if (c >= row.items.size()) {
                    h.boundPlaylist = null;
                    grh.slots[c].setVisibility(View.INVISIBLE);
                    continue;
                }
                grh.slots[c].setVisibility(View.VISIBLE);
                PlaylistStore.Playlist p = (PlaylistStore.Playlist) row.items.get(c);
                h.boundPlaylist = p;
                String sym = "♫";
                int iconTint = UiHelper.ACCENT;
                if (PlaylistStore.ID_FAVOURITE.equals(p.id)) {
                    sym = "★";
                    iconTint = UiHelper.AMBER;
                } else if (PlaylistStore.ID_MOVIE.equals(p.id)) {
                    sym = "🎬";
                    iconTint = Color.parseColor("#0EA5E9");
                } else if (PlaylistStore.ID_SHORT.equals(p.id)) {
                    sym = "⚡";
                    iconTint = UiHelper.GREEN;
                } else if (PlaylistStore.ID_PRIVATE.equals(p.id)) {
                    sym = privateUnlocked ? "🔓" : "🔒";
                    iconTint = UiHelper.PURPLE;
                }
                h.icon.setText(sym);
                h.icon.setTextColor(Color.WHITE);
                String styleKey = p.id + ":" + sym;
                if (!styleKey.equals(h.lastPlaylistStyleKey)) {
                    h.lastPlaylistStyleKey = styleKey;
                    h.icon.setBackground(UiHelper.makeGradientPill(
                            MainActivity.this,
                            UiHelper.withAlpha(iconTint, 185),
                            UiHelper.withAlpha(UiHelper.blendColor(iconTint, UiHelper.BG_DARK, 0.35f), 210),
                            UiHelper.withAlpha(Color.WHITE, 90), 12));
                }
                h.nameTv.setText(p.name);
                if (PlaylistStore.ID_PRIVATE.equals(p.id)) {
                    if (privateUnlocked) {
                        h.countTv.setText(getCachedPlaylistCount(p) + (cols == 1 ? " private videos • Unlocked" : " unlocked"));
                    } else if (cols == 1) {
                        h.countTv.setText(privateVault.hasPin()
                                ? "4-Digit PIN Protected • Tap to Unlock"
                                : "Tap to set 4-Digit PIN");
                    } else {
                        h.countTv.setText(privateVault.hasPin() ? "PIN Protected" : "Set PIN");
                    }
                } else {
                    String sub = (cols == 1 && p.subtitle != null && !p.subtitle.isEmpty()) ? " • " + p.subtitle : "";
                    h.countTv.setText(getCachedPlaylistCount(p) + " items" + sub);
                }
            }
            return grh.rowRoot;
        }

        private class IptvHolder {
            LinearLayout card;
            FrameLayout logoTile;
            TextView logoMono;
            ImageView logoIv;
            TextView nameTv;
            TextView epgNowTv;
            android.widget.ProgressBar epgProgBar;
            TextView favBadge;
            TextView liveBadge;
            TextView groupBadge;
            TextView starBtn;
            TextView menuBtn;
            IptvStore.Channel boundChannel;
            int lastLiveState = -99;
        }

        private IptvHolder createIptvCell(int cols) {
            final IptvHolder h = new IptvHolder();
            boolean isGrid = cols >= 2;
            h.card = new LinearLayout(MainActivity.this);
            h.card.setOrientation(isGrid ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            h.card.setGravity(isGrid ? Gravity.CENTER_HORIZONTAL : Gravity.CENTER_VERTICAL);
            // Advanced ObsidianCard specular gradient tile with subtle glass border & tactile press
            android.graphics.drawable.GradientDrawable cardGrad = new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                    new int[]{Color.parseColor("#242636"), Color.parseColor("#11121A")});
            cardGrad.setCornerRadius(UiHelper.dp(MainActivity.this, cols >= 3 ? 13 : 15));
            cardGrad.setStroke(UiHelper.dp(MainActivity.this, 1), Color.argb(62, 255, 255, 255));
            h.card.setBackground(cardGrad);
            h.card.setElevation(UiHelper.dp(MainActivity.this, 4));
            UiHelper.attachPressScale(h.card);
            int pad = UiHelper.dp(MainActivity.this, !isGrid ? 10 : 7);
            h.card.setPadding(pad, pad, pad, pad);

            h.logoTile = new FrameLayout(MainActivity.this);
            // Bright crisp pearl-white logo well so dark & transparent Indian/global TV logos pop clearly!
            android.graphics.drawable.GradientDrawable logoWellGrad = new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{Color.parseColor("#FFFFFF"), Color.parseColor("#F1F5F9")});
            logoWellGrad.setCornerRadius(UiHelper.dp(MainActivity.this, 10));
            logoWellGrad.setStroke(UiHelper.dp(MainActivity.this, 1), Color.argb(220, 226, 232, 240));
            h.logoTile.setBackground(logoWellGrad);
            h.logoTile.setClipToOutline(true);
            h.logoTile.setElevation(UiHelper.dp(MainActivity.this, 2));

            h.logoMono = new TextView(MainActivity.this);
            h.logoMono.setTextSize(cols >= 3 ? 13 : 15);
            h.logoMono.setTypeface(null, Typeface.BOLD);
            h.logoMono.setGravity(Gravity.CENTER);
            h.logoTile.addView(h.logoMono, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            h.logoIv = new ImageView(MainActivity.this);
            h.logoIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            h.logoIv.setImageAlpha(255);
            h.logoIv.setColorFilter(null);
            int lpPad = UiHelper.dp(MainActivity.this, 5);
            h.logoIv.setPadding(lpPad, lpPad, lpPad, lpPad);
            h.logoTile.addView(h.logoIv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            h.starBtn = new TextView(MainActivity.this);
            h.starBtn.setGravity(Gravity.CENTER);
            h.starBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (h.boundChannel == null) return;
                    boolean added = iptvStore.toggleFavourite(h.boundChannel.url);
                    Toast.makeText(MainActivity.this,
                            added ? "★ Added to Favourite tab" : "Removed from Favourite",
                            Toast.LENGTH_SHORT).show();
                    rebuildSubHeader();
                    rebuildVisibleRows();
                }
            });

            TextView menuBtn = new TextView(MainActivity.this);
            h.menuBtn = menuBtn;
            menuBtn.setText("⋮");
            menuBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (h.boundChannel != null) showIptvChannelMenu(h.boundChannel);
                }
            });

            if (isGrid) {
                int slotW = approxSlotInnerWidthPx(cols, cols == 2 ? 8 : (cols == 3 ? 6 : 4));
                int tileH = Math.max(UiHelper.dp(MainActivity.this, 44),
                        Math.min(UiHelper.dp(MainActivity.this, 92), Math.round(slotW * 0.40f)));
                h.logoTile.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, tileH));

                h.liveBadge = UiHelper.makeBadge(MainActivity.this, "●",
                        Color.parseColor("#450A0A"), Color.parseColor("#F87171"));
                h.liveBadge.setTextSize(7.5f);
                h.liveBadge.setPadding(UiHelper.dp(MainActivity.this, 4), UiHelper.dp(MainActivity.this, 1),
                        UiHelper.dp(MainActivity.this, 4), UiHelper.dp(MainActivity.this, 1));
                FrameLayout.LayoutParams lbLp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM | Gravity.START);
                lbLp.setMargins(UiHelper.dp(MainActivity.this, 3), 0, 0, UiHelper.dp(MainActivity.this, 3));
                h.liveBadge.setLayoutParams(lbLp);
                h.logoTile.addView(h.liveBadge);

                menuBtn.setTextColor(Color.WHITE);
                menuBtn.setTextSize(13);
                menuBtn.setGravity(Gravity.CENTER);
                menuBtn.setBackground(UiHelper.roundRectPx(MainActivity.this, Color.argb(145, 0, 0, 0), 10));
                FrameLayout.LayoutParams mbLp = new FrameLayout.LayoutParams(
                        UiHelper.dp(MainActivity.this, 44), UiHelper.dp(MainActivity.this, 44),
                        Gravity.TOP | Gravity.START);
                mbLp.setMargins(UiHelper.dp(MainActivity.this, 2), UiHelper.dp(MainActivity.this, 2), 0, 0);
                menuBtn.setLayoutParams(mbLp);
                menuBtn.setContentDescription("More channel options");
                if (cols <= 3) h.logoTile.addView(menuBtn);

                h.starBtn.setTextSize(13);
                h.starBtn.setBackground(UiHelper.roundRectPx(MainActivity.this, Color.argb(145, 0, 0, 0), 10));
                FrameLayout.LayoutParams sbLp = new FrameLayout.LayoutParams(
                        UiHelper.dp(MainActivity.this, cols >= 4 ? 36 : 44),
                        UiHelper.dp(MainActivity.this, cols >= 4 ? 36 : 44),
                        Gravity.TOP | Gravity.END);
                sbLp.setMargins(0, UiHelper.dp(MainActivity.this, 2), UiHelper.dp(MainActivity.this, 2), 0);
                h.starBtn.setLayoutParams(sbLp);
                h.logoTile.addView(h.starBtn);

                h.card.addView(h.logoTile);

                h.favBadge = new TextView(MainActivity.this);
                h.favBadge.setVisibility(View.GONE);

                h.nameTv = new TextView(MainActivity.this);
                h.nameTv.setTextColor(UiHelper.TEXT_PRIMARY);
                h.nameTv.setTextSize(cols == 2 ? 12.2f : (cols == 3 ? 11f : 9.8f));
                h.nameTv.setTypeface(null, Typeface.BOLD);
                h.nameTv.setMaxLines(2);
                h.nameTv.setEllipsize(TextUtils.TruncateAt.END);
                h.nameTv.setGravity(Gravity.CENTER_HORIZONTAL);
                LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                nLp.topMargin = UiHelper.dp(MainActivity.this, 5);
                h.nameTv.setLayoutParams(nLp);
                h.card.addView(h.nameTv);

                // TellyBari-style Live EPG Now-Playing show title + signature Teal (#19C3A6) progress bar
                h.epgNowTv = new TextView(MainActivity.this);
                h.epgNowTv.setTextColor(Color.parseColor("#5EEAD4"));
                h.epgNowTv.setTextSize(cols == 2 ? 9.2f : 8.2f);
                h.epgNowTv.setSingleLine(true);
                h.epgNowTv.setEllipsize(TextUtils.TruncateAt.END);
                h.epgNowTv.setGravity(Gravity.CENTER_HORIZONTAL);
                h.epgNowTv.setVisibility(View.GONE);
                LinearLayout.LayoutParams epLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                epLp.topMargin = UiHelper.dp(MainActivity.this, 2);
                h.epgNowTv.setLayoutParams(epLp);
                h.card.addView(h.epgNowTv);

                h.epgProgBar = new android.widget.ProgressBar(MainActivity.this, null, android.R.attr.progressBarStyleHorizontal);
                h.epgProgBar.setMax(100);
                h.epgProgBar.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#19C3A6")));
                h.epgProgBar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.argb(60, 255, 255, 255)));
                h.epgProgBar.setVisibility(View.GONE);
                LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(MainActivity.this, 3));
                pbLp.topMargin = UiHelper.dp(MainActivity.this, 2);
                h.epgProgBar.setLayoutParams(pbLp);
                h.card.addView(h.epgProgBar);

                h.groupBadge = UiHelper.makeBadge(MainActivity.this, "General",
                        UiHelper.ACCENT_DIM, UiHelper.ACCENT);
                h.groupBadge.setTextSize(8.5f);
                h.groupBadge.setSingleLine(true);
                h.groupBadge.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                gLp.topMargin = UiHelper.dp(MainActivity.this, 3);
                h.groupBadge.setLayoutParams(gLp);
                if (cols >= 4) h.groupBadge.setVisibility(View.GONE);
                h.card.addView(h.groupBadge);
            } else {
                h.logoTile.setLayoutParams(new LinearLayout.LayoutParams(
                        UiHelper.dp(MainActivity.this, 56), UiHelper.dp(MainActivity.this, 40)));
                h.card.addView(h.logoTile);

                LinearLayout col = new LinearLayout(MainActivity.this);
                col.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                cLp.leftMargin = UiHelper.dp(MainActivity.this, 10);
                col.setLayoutParams(cLp);

                h.nameTv = new TextView(MainActivity.this);
                h.nameTv.setTextColor(UiHelper.TEXT_PRIMARY);
                h.nameTv.setTextSize(14.5f);
                h.nameTv.setTypeface(null, Typeface.BOLD);
                h.nameTv.setSingleLine(true);
                h.nameTv.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(h.nameTv);

                // TellyBari-style Live EPG Now-Playing row + Teal (#19C3A6) progress bar (list mode)
                h.epgNowTv = new TextView(MainActivity.this);
                h.epgNowTv.setTextColor(Color.parseColor("#5EEAD4"));
                h.epgNowTv.setTextSize(10.8f);
                h.epgNowTv.setSingleLine(true);
                h.epgNowTv.setEllipsize(TextUtils.TruncateAt.END);
                h.epgNowTv.setVisibility(View.GONE);
                LinearLayout.LayoutParams epLpL = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                epLpL.topMargin = UiHelper.dp(MainActivity.this, 2);
                h.epgNowTv.setLayoutParams(epLpL);
                col.addView(h.epgNowTv);

                h.epgProgBar = new android.widget.ProgressBar(MainActivity.this, null, android.R.attr.progressBarStyleHorizontal);
                h.epgProgBar.setMax(100);
                h.epgProgBar.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#19C3A6")));
                h.epgProgBar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.argb(60, 255, 255, 255)));
                h.epgProgBar.setVisibility(View.GONE);
                LinearLayout.LayoutParams pbLpL = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(MainActivity.this, 3));
                pbLpL.topMargin = UiHelper.dp(MainActivity.this, 2);
                h.epgProgBar.setLayoutParams(pbLpL);
                col.addView(h.epgProgBar);

                LinearLayout badgeRow = new LinearLayout(MainActivity.this);
                badgeRow.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                brLp.topMargin = UiHelper.dp(MainActivity.this, 4);
                badgeRow.setLayoutParams(brLp);

                h.favBadge = UiHelper.makeBadge(MainActivity.this, "★ FAVOURITE",
                        Color.parseColor("#422006"), UiHelper.AMBER);
                LinearLayout.LayoutParams fbLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                fbLp.rightMargin = UiHelper.dp(MainActivity.this, 5);
                h.favBadge.setLayoutParams(fbLp);
                badgeRow.addView(h.favBadge);

                h.liveBadge = UiHelper.makeBadge(MainActivity.this, "● LIVE",
                        Color.parseColor("#450A0A"), Color.parseColor("#F87171"));
                LinearLayout.LayoutParams lbLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lbLp.rightMargin = UiHelper.dp(MainActivity.this, 5);
                h.liveBadge.setLayoutParams(lbLp);
                badgeRow.addView(h.liveBadge);

                h.groupBadge = UiHelper.makeBadge(MainActivity.this, "General",
                        UiHelper.ACCENT_DIM, UiHelper.ACCENT);
                badgeRow.addView(h.groupBadge);
                col.addView(badgeRow);
                h.card.addView(col);

                h.starBtn.setTextSize(22);
                h.starBtn.setMinWidth(UiHelper.dp(MainActivity.this, 44));
                h.starBtn.setMinHeight(UiHelper.dp(MainActivity.this, 44));
                h.starBtn.setPadding(UiHelper.dp(MainActivity.this, 10), UiHelper.dp(MainActivity.this, 6),
                        UiHelper.dp(MainActivity.this, 6), UiHelper.dp(MainActivity.this, 6));
                h.card.addView(h.starBtn);

                menuBtn.setTextColor(UiHelper.TEXT_SECONDARY);
                menuBtn.setTextSize(19);
                menuBtn.setPadding(UiHelper.dp(MainActivity.this, 6), UiHelper.dp(MainActivity.this, 6),
                        UiHelper.dp(MainActivity.this, 4), UiHelper.dp(MainActivity.this, 6));
                h.card.addView(menuBtn);
            }

            h.card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (h.boundChannel != null) playIptvChannel(h.boundChannel);
                }
            });
            h.card.setFocusable(true);
            UiHelper.attachTvFocusHighlight(h.card, cols >= 3 ? 11 : 14);
            h.card.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    if (h.boundChannel != null) showIptvChannelMenu(h.boundChannel);
                    return true;
                }
            });
            return h;
        }

        private View bindIptvGridRow(GridRow row, View convertView) {
            GridRowHolder grh = ensureRowShell(row, convertView);
            int cols = row.cols;
            for (int c = 0; c < cols; c++) {
                IptvHolder h = (IptvHolder) grh.holders[c];
                if (c >= row.items.size()) {
                    h.boundChannel = null;
                    grh.slots[c].setVisibility(View.INVISIBLE);
                    continue;
                }
                grh.slots[c].setVisibility(View.VISIBLE);
                IptvStore.Channel ch = (IptvStore.Channel) row.items.get(c);
                h.boundChannel = ch;
                IptvLogoLoader.loadLogo(MainActivity.this, ch.name, ch.logo, h.logoIv, h.logoMono);
                int chNum = (c < row.mediaIndices.size() ? row.mediaIndices.get(c) : c) + 1;
                h.nameTv.setText(cols == 1
                        ? String.format(java.util.Locale.US, "%03d  %s", chNum, ch.name)
                        : ch.name);
                // Bind TellyBari-style Live EPG show title + teal progress bar if cached
                if (h.epgNowTv != null && h.epgProgBar != null) {
                    EpgStore.Program liveProg = (epgLiveSnapshot != null && ch.url != null)
                            ? epgLiveSnapshot.get(ch.url) : null;
                    if (liveProg == null && epgStore.hasProgramsCached() && (epgLiveSnapshot == null || epgLiveSnapshot.isEmpty())) {
                        liveProg = epgStore.getLiveProgramForChannel(ch);
                    }
                    if (liveProg != null && liveProg.title != null && !liveProg.title.isEmpty()) {
                        h.epgNowTv.setText("Now: " + liveProg.title);
                        h.epgNowTv.setVisibility(View.VISIBLE);
                        int pct = Math.round(EpgStore.getLiveProgress(liveProg, System.currentTimeMillis()) * 100f);
                        h.epgProgBar.setProgress(pct);
                        h.epgProgBar.setVisibility(View.VISIBLE);
                    } else {
                        h.epgNowTv.setVisibility(View.GONE);
                        h.epgProgBar.setVisibility(View.GONE);
                    }
                }
                String channelGroup = ch.group != null && !ch.group.isEmpty() ? ch.group : "Live TV";
                h.card.setContentDescription("Play " + ch.name + ", " + channelGroup + " channel");
                h.starBtn.setContentDescription(ch.isFavourite
                        ? "Remove " + ch.name + " from favourites"
                        : "Add " + ch.name + " to favourites");
                if (h.menuBtn != null) h.menuBtn.setContentDescription("More options for " + ch.name);
                if (cols == 1) {
                    h.favBadge.setVisibility(ch.isFavourite ? View.VISIBLE : View.GONE);
                }
                if (ch.verifiedLive != h.lastLiveState) {
                    h.lastLiveState = ch.verifiedLive;
                    if (ch.verifiedLive == 1) {
                        h.liveBadge.setText(cols == 1 ? "✓ LIVE" : "✓");
                        h.liveBadge.setBackground(UiHelper.roundRectPx(MainActivity.this, Color.parseColor("#064E3B"), 7));
                        h.liveBadge.setTextColor(Color.parseColor("#34D399"));
                    } else if (ch.verifiedLive == 0) {
                        h.liveBadge.setText(cols == 1 ? "OFFLINE" : "OFF");
                        h.liveBadge.setBackground(UiHelper.roundRectPx(MainActivity.this, Color.parseColor("#334155"), 7));
                        h.liveBadge.setTextColor(Color.parseColor("#94A3B8"));
                    } else {
                        h.liveBadge.setText(cols == 1 ? "● LIVE" : "LIVE");
                        h.liveBadge.setBackground(UiHelper.roundRectPx(MainActivity.this, Color.parseColor("#450A0A"), 7));
                        h.liveBadge.setTextColor(Color.parseColor("#F87171"));
                    }
                }
                if (cols < 4) {
                    h.groupBadge.setText(ch.group != null && !ch.group.isEmpty() ? ch.group : "Live TV");
                }
                h.starBtn.setText(ch.isFavourite ? "★" : "☆");
                h.starBtn.setTextColor(ch.isFavourite ? UiHelper.AMBER : (cols == 1 ? UiHelper.TEXT_SECONDARY : Color.WHITE));
            }
            return grh.rowRoot;
        }

        private class IptvCategoryHolder {
            LinearLayout card;
            TextView icon;
            TextView titleTv;
            TextView statsTv;
            IptvStore.CategorySummary boundCat;
        }

        private IptvCategoryHolder createIptvCategoryCell(int cols) {
            final IptvCategoryHolder h = new IptvCategoryHolder();
            boolean isGrid = cols >= 2;
            h.card = new LinearLayout(MainActivity.this);
            h.card.setOrientation(isGrid ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            h.card.setGravity(Gravity.CENTER);
            h.card.setBackground(UiHelper.borderedRectPx(
                    MainActivity.this, UiHelper.BG_ELEVATED,
                    UiHelper.blendColor(UiHelper.BORDER_SUBTLE, UiHelper.ACCENT, 0.3f), 1, cols >= 3 ? 12 : 15));
            h.card.setElevation(UiHelper.dp(MainActivity.this, 3));
            int pad = UiHelper.dp(MainActivity.this, !isGrid ? 12 : (cols == 2 ? 10 : (cols == 3 ? 8 : 6)));
            h.card.setPadding(pad, pad, pad, pad);

            int iconSz = UiHelper.dp(MainActivity.this, !isGrid ? 44 : (cols == 2 ? 40 : (cols == 3 ? 34 : 28)));
            h.icon = new TextView(MainActivity.this);
            h.icon.setTextSize(!isGrid ? 21 : (cols == 2 ? 19 : (cols == 3 ? 17 : 14)));
            h.icon.setGravity(Gravity.CENTER);
            h.icon.setBackground(UiHelper.roundRectPx(MainActivity.this, UiHelper.ACCENT_DIM, 10));
            h.icon.setLayoutParams(new LinearLayout.LayoutParams(iconSz, iconSz));
            h.card.addView(h.icon);

            LinearLayout col = new LinearLayout(MainActivity.this);
            col.setOrientation(LinearLayout.VERTICAL);
            if (isGrid) {
                col.setGravity(Gravity.CENTER_HORIZONTAL);
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                cLp.topMargin = UiHelper.dp(MainActivity.this, 6);
                col.setLayoutParams(cLp);
            } else {
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                cLp.leftMargin = UiHelper.dp(MainActivity.this, 12);
                col.setLayoutParams(cLp);
            }

            h.titleTv = new TextView(MainActivity.this);
            h.titleTv.setTextColor(UiHelper.TEXT_PRIMARY);
            h.titleTv.setTextSize(!isGrid ? 15 : (cols == 2 ? 13 : (cols == 3 ? 11.5f : 10f)));
            h.titleTv.setTypeface(null, Typeface.BOLD);
            h.titleTv.setMaxLines(isGrid ? 2 : 1);
            h.titleTv.setEllipsize(TextUtils.TruncateAt.END);
            if (isGrid) h.titleTv.setGravity(Gravity.CENTER_HORIZONTAL);
            col.addView(h.titleTv);

            h.statsTv = new TextView(MainActivity.this);
            h.statsTv.setTextColor(UiHelper.ACCENT);
            h.statsTv.setTextSize(!isGrid ? 11.5f : (cols == 2 ? 10.5f : (cols == 3 ? 9.5f : 8.5f)));
            h.statsTv.setSingleLine(true);
            h.statsTv.setEllipsize(TextUtils.TruncateAt.END);
            if (isGrid) h.statsTv.setGravity(Gravity.CENTER_HORIZONTAL);
            col.addView(h.statsTv);
            h.card.addView(col);

            if (!isGrid) {
                TextView arrow = new TextView(MainActivity.this);
                arrow.setText("›");
                arrow.setTextColor(UiHelper.TEXT_SECONDARY);
                arrow.setTextSize(22);
                arrow.setPadding(UiHelper.dp(MainActivity.this, 8), 0, UiHelper.dp(MainActivity.this, 4), 0);
                h.card.addView(arrow);
            }

            h.card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (h.boundCat == null) return;
                    iptvFavOnly = false;
                    iptvCategoryFilter = h.boundCat.name;
                    iptvViewMode = 1;
                    rebuildSubHeader();
                    rebuildVisibleRows();
                }
            });
            UiHelper.attachTvFocusHighlight(h.card, cols >= 3 ? 12 : 15);
            return h;
        }

        private View bindIptvCategoryGridRow(GridRow row, View convertView) {
            GridRowHolder grh = ensureRowShell(row, convertView);
            int cols = row.cols;
            for (int c = 0; c < cols; c++) {
                IptvCategoryHolder h = (IptvCategoryHolder) grh.holders[c];
                if (c >= row.items.size()) {
                    h.boundCat = null;
                    grh.slots[c].setVisibility(View.INVISIBLE);
                    continue;
                }
                grh.slots[c].setVisibility(View.VISIBLE);
                IptvStore.CategorySummary cs = (IptvStore.CategorySummary) row.items.get(c);
                h.boundCat = cs;
                h.icon.setText(categoryEmoji(cs.name));
                int catTint = iptvCategoryTint(cs.name);
                h.icon.setBackground(UiHelper.makeGradientPill(
                        MainActivity.this,
                        UiHelper.withAlpha(catTint, 70),
                        UiHelper.withAlpha(UiHelper.PURPLE, 42),
                        UiHelper.withAlpha(catTint, 125), 12));
                h.titleTv.setText(cs.name);
                if (cols == 1) {
                    String extra = cs.workingCount > 0 ? (" • " + cs.workingCount + " verified live") : "";
                    boolean isIndia = IptvStore.REGION_INDIA.equalsIgnoreCase(iptvStore.getRegionFilter());
                    h.statsTv.setText(cs.count + (isIndia ? " Indian TV channels" : " Live TV channels") + extra);
                } else if (cols == 2) {
                    String extra = cs.workingCount > 0 ? (" • " + cs.workingCount + " live") : "";
                    h.statsTv.setText(cs.count + " channels" + extra);
                } else if (cols == 3) {
                    h.statsTv.setText(cs.count + " ch");
                } else {
                    h.statsTv.setText(String.valueOf(cs.count));
                }
            }
            return grh.rowRoot;
        }

        private final class EpgGuideHolder {
            LinearLayout card;
            TextView channelTv;
            TextView groupTv;
            TextView goLiveBtn;
            TextView nowTitleTv;
            TextView nowTimeTv;
            TextView nextTv;
            EpgStore.ChannelGuide boundGuide;
        }

        private EpgGuideHolder createEpgGuideCell() {
            final EpgGuideHolder h = new EpgGuideHolder();
            h.card = new LinearLayout(MainActivity.this);
            h.card.setOrientation(LinearLayout.VERTICAL);
            h.card.setBackground(UiHelper.borderedRectPx(
                    MainActivity.this, UiHelper.BG_CARD, UiHelper.BORDER_SUBTLE, 1, 14));
            h.card.setPadding(UiHelper.dp(MainActivity.this, 13), UiHelper.dp(MainActivity.this, 11),
                    UiHelper.dp(MainActivity.this, 13), UiHelper.dp(MainActivity.this, 11));

            LinearLayout topRow = new LinearLayout(MainActivity.this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout chCol = new LinearLayout(MainActivity.this);
            chCol.setOrientation(LinearLayout.VERTICAL);
            chCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            h.channelTv = new TextView(MainActivity.this);
            h.channelTv.setTextColor(UiHelper.TEXT_PRIMARY);
            h.channelTv.setTextSize(14.5f);
            h.channelTv.setTypeface(null, Typeface.BOLD);
            h.channelTv.setSingleLine(true);
            h.channelTv.setEllipsize(TextUtils.TruncateAt.END);
            chCol.addView(h.channelTv);

            h.groupTv = new TextView(MainActivity.this);
            h.groupTv.setTextColor(UiHelper.TEXT_SECONDARY);
            h.groupTv.setTextSize(11f);
            h.groupTv.setSingleLine(true);
            chCol.addView(h.groupTv);
            topRow.addView(chCol);

            h.goLiveBtn = new TextView(MainActivity.this);
            h.goLiveBtn.setText("● Go Live");
            h.goLiveBtn.setTextColor(Color.parseColor("#042F2E"));
            h.goLiveBtn.setTextSize(11.5f);
            h.goLiveBtn.setTypeface(null, Typeface.BOLD);
            h.goLiveBtn.setPadding(UiHelper.dp(MainActivity.this, 11), UiHelper.dp(MainActivity.this, 6),
                    UiHelper.dp(MainActivity.this, 11), UiHelper.dp(MainActivity.this, 6));
            h.goLiveBtn.setBackground(UiHelper.roundRectPx(MainActivity.this, Color.parseColor("#6EE7B7"), 16));
            h.goLiveBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (h.boundGuide != null) playIptvChannel(h.boundGuide.channel);
                }
            });
            topRow.addView(h.goLiveBtn);
            h.card.addView(topRow);

            h.nowTitleTv = new TextView(MainActivity.this);
            h.nowTitleTv.setTextColor(Color.parseColor("#6EE7B7"));
            h.nowTitleTv.setTextSize(13f);
            h.nowTitleTv.setTypeface(null, Typeface.BOLD);
            h.nowTitleTv.setMaxLines(2);
            h.nowTitleTv.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams ntLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ntLp.topMargin = UiHelper.dp(MainActivity.this, 7);
            h.nowTitleTv.setLayoutParams(ntLp);
            h.card.addView(h.nowTitleTv);

            h.nowTimeTv = new TextView(MainActivity.this);
            h.nowTimeTv.setTextColor(UiHelper.TEXT_SECONDARY);
            h.nowTimeTv.setTextSize(11.5f);
            h.card.addView(h.nowTimeTv);

            h.nextTv = new TextView(MainActivity.this);
            h.nextTv.setTextColor(UiHelper.TEXT_SECONDARY);
            h.nextTv.setTextSize(11.5f);
            h.nextTv.setMaxLines(2);
            h.nextTv.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams nxLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nxLp.topMargin = UiHelper.dp(MainActivity.this, 4);
            h.nextTv.setLayoutParams(nxLp);
            h.card.addView(h.nextTv);
            h.card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (h.boundGuide != null) playIptvChannel(h.boundGuide.channel);
                }
            });
            return h;
        }

        private View bindEpgGuideRow(GridRow row, View convertView) {
            GridRowHolder grh = ensureRowShell(row, convertView);
            EpgGuideHolder h = (EpgGuideHolder) grh.holders[0];
            if (row.items.isEmpty()) {
                grh.slots[0].setVisibility(View.INVISIBLE);
                return grh.rowRoot;
            }
            grh.slots[0].setVisibility(View.VISIBLE);
            EpgStore.ChannelGuide g = (EpgStore.ChannelGuide) row.items.get(0);
            h.boundGuide = g;
            h.channelTv.setText("📺 " + g.channel.name);
            h.groupTv.setText(g.channel.group != null ? g.channel.group : "Live TV");

            if (g.liveNow != null) {
                h.goLiveBtn.setVisibility(View.VISIBLE);
                h.nowTitleTv.setText("NOW: " + g.liveNow.title);
                h.nowTitleTv.setTextColor(Color.parseColor("#6EE7B7"));
                h.nowTimeTv.setText(EpgStore.formatTimeRange(g.liveNow.startMs, g.liveNow.stopMs));
                h.nowTimeTv.setVisibility(View.VISIBLE);
            } else if (!g.programs.isEmpty()) {
                EpgStore.Program first = g.programs.get(0);
                h.goLiveBtn.setVisibility(View.GONE);
                h.nowTitleTv.setText(first.title);
                h.nowTitleTv.setTextColor(UiHelper.TEXT_PRIMARY);
                h.nowTimeTv.setText(EpgStore.formatTimeRange(first.startMs, first.stopMs));
                h.nowTimeTv.setVisibility(View.VISIBLE);
            } else {
                h.goLiveBtn.setVisibility(View.GONE);
                h.nowTitleTv.setText("Tap to watch channel");
                h.nowTitleTv.setTextColor(UiHelper.TEXT_SECONDARY);
                h.nowTimeTv.setVisibility(View.GONE);
            }
            if (g.upNext != null) {
                h.nextTv.setText("Next: " + EpgStore.formatTimeRange(g.upNext.startMs, g.upNext.stopMs)
                        + " • " + g.upNext.title);
                h.nextTv.setVisibility(View.VISIBLE);
            } else {
                h.nextTv.setVisibility(View.GONE);
            }
            return grh.rowRoot;
        }
    }

    private int iptvCategoryTint(String name) {
        if (name == null) return UiHelper.TEXT_SECONDARY;
        String lo = name.toLowerCase();
        if (lo.contains("news")) return Color.parseColor("#DC6B6B");
        if (lo.contains("sport") || lo.contains("cricket")) return Color.parseColor("#5BB98C");
        if (lo.contains("movie") || lo.contains("cinema")) return Color.parseColor("#9BA4B5");
        if (lo.contains("music")) return Color.parseColor("#B59BB8");
        if (lo.contains("bhojpuri") || lo.contains("devotion") || lo.contains("bhakti")) return Color.parseColor("#CFA45B");
        if (lo.contains("kids") || lo.contains("cartoon")) return Color.parseColor("#6BAED6");
        if (lo.contains("hindi") || lo.contains("entertainment")) return Color.parseColor("#7AA6B8");
        return UiHelper.TEXT_SECONDARY;
    }

    private void openPlaylistWithPinCheck(final PlaylistStore.Playlist playlist) {
        if (!PlaylistStore.ID_PRIVATE.equals(playlist.id)) {
            PlaylistStore.Playlist fresh = playlist;
            for (PlaylistStore.Playlist item : playlistStore.getAll()) {
                if (item.id.equals(playlist.id)) { fresh = item; break; }
            }
            openedPlaylist = fresh;
            rebuildSubHeader();
            rebuildVisibleRows();
            return;
        }
        if (!privateVault.hasPin()) {
            showSetPinDialog(false, new Runnable() {
                @Override public void run() {
                    privateUnlocked = true;
                    openedPlaylist = playlist;
                    rebuildSubHeader();
                    rebuildVisibleRows();
                }
            });
        } else if (!privateUnlocked) {
            showEnterPinDialog(new Runnable() {
                @Override public void run() {
                    privateUnlocked = true;
                    openedPlaylist = playlist;
                    rebuildSubHeader();
                    rebuildVisibleRows();
                }
            });
        } else {
            openedPlaylist = playlist;
            rebuildSubHeader();
            rebuildVisibleRows();
        }
    }

    private void lockPrivateVault() {
        privateUnlocked = false;
        if (openedPlaylist != null && PlaylistStore.ID_PRIVATE.equals(openedPlaylist.id)) {
            openedPlaylist = null;
        }
        Toast.makeText(this, "🔒 Private Vault Locked", Toast.LENGTH_SHORT).show();
        rebuildSubHeader();
        rebuildVisibleRows();
        AppLang.applyToViewTree(this, searchControlRow);
        AppLang.applyToViewTree(this, multiSelectBar);
    }

    private EditText makeFourDigitPinInput(String hint) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        et.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4)});
        et.setGravity(Gravity.CENTER);
        et.setTextSize(20);
        et.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        return et;
    }

    private void showSetPinDialog(final boolean changingExisting, final Runnable onReady) {
        if (changingExisting && privateVault.hasPin()) {
            showEnterPinDialog(new Runnable() {
                @Override public void run() {
                    showCreateNewPinDialog(true, onReady);
                }
            }, "Verify Current 4-Digit PIN");
        } else {
            showCreateNewPinDialog(false, onReady);
        }
    }

    private void showCreateNewPinDialog(final boolean isChange, final Runnable onReady) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 18);
        box.setPadding(pad, UiHelper.dp(this, 10), pad, UiHelper.dp(this, 6));

        TextView msg = new TextView(this);
        msg.setText(isChange
                ? "Enter a new 4-digit PIN (0–9) for your 🔒 Private vault."
                : "Create a 4-digit password to lock 🔒 Private. Videos moved here will be hidden from your phone.");
        msg.setTextSize(13);
        msg.setTextColor(UiHelper.TEXT_SECONDARY);
        box.addView(msg);

        final EditText pin1 = makeFourDigitPinInput("Enter 4-digit PIN");
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp1.topMargin = UiHelper.dp(this, 12);
        box.addView(pin1, lp1);

        final EditText pin2 = makeFourDigitPinInput("Confirm 4-digit PIN");
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp2.topMargin = UiHelper.dp(this, 8);
        box.addView(pin2, lp2);

        final TextView errTv = new TextView(this);
        errTv.setTextColor(Color.parseColor("#FF6B6B"));
        errTv.setTextSize(12);
        errTv.setVisibility(View.GONE);
        LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        eLp.topMargin = UiHelper.dp(this, 6);
        box.addView(errTv, eLp);

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(isChange ? "🔑 Change 4-Digit PIN" : "🔒 Set 4-Digit Private PIN")
                .setView(box)
                .setPositiveButton("Save PIN", null)
                .setNegativeButton("Cancel", null)
                .create();
        dlg.show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String p1 = pin1.getText().toString().trim();
                String p2 = pin2.getText().toString().trim();
                if (!PrivateVaultStore.isValidFourDigitPin(p1)) {
                    errTv.setText("PIN must be exactly 4 digits (0-9).");
                    errTv.setVisibility(View.VISIBLE);
                    return;
                }
                if (!p1.equals(p2)) {
                    errTv.setText("Both PIN entries do not match.");
                    errTv.setVisibility(View.VISIBLE);
                    return;
                }
                privateVault.setPin(p1);
                dlg.dismiss();
                Toast.makeText(MainActivity.this,
                        isChange ? "4-Digit PIN updated" : "4-Digit Private PIN set 🔒",
                        Toast.LENGTH_SHORT).show();
                if (onReady != null) onReady.run();
            }
        });
    }

    private void showEnterPinDialog(final Runnable onUnlocked) {
        showEnterPinDialog(onUnlocked, "🔒 Unlock Private Playlist");
    }

    private void showEnterPinDialog(final Runnable onUnlocked, String title) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 18);
        box.setPadding(pad, UiHelper.dp(this, 10), pad, UiHelper.dp(this, 6));

        TextView msg = new TextView(this);
        msg.setText("Enter your 4-digit password to continue.");
        msg.setTextSize(13);
        msg.setTextColor(UiHelper.TEXT_SECONDARY);
        box.addView(msg);

        final EditText pinEt = makeFourDigitPinInput("••••");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiHelper.dp(this, 12);
        box.addView(pinEt, lp);

        final TextView errTv = new TextView(this);
        errTv.setTextColor(Color.parseColor("#FF6B6B"));
        errTv.setTextSize(12);
        errTv.setVisibility(View.GONE);
        LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        eLp.topMargin = UiHelper.dp(this, 6);
        box.addView(errTv, eLp);

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(box)
                .setPositiveButton("Unlock", null)
                .setNegativeButton("Cancel", null)
                .create();
        dlg.show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String pin = pinEt.getText().toString().trim();
                if (!PrivateVaultStore.isValidFourDigitPin(pin)) {
                    errTv.setText("Enter a 4-digit PIN.");
                    errTv.setVisibility(View.VISIBLE);
                    return;
                }
                if (!privateVault.verifyPin(pin)) {
                    errTv.setText("Incorrect 4-digit PIN. Try again.");
                    errTv.setVisibility(View.VISIBLE);
                    pinEt.setText("");
                    return;
                }
                dlg.dismiss();
                if (onUnlocked != null) onUnlocked.run();
            }
        });
    }

    private void confirmAndMoveSingleToPrivate(final VideoItem item) {
        if (item == null || item.isAudio) return;
        if (!privateVault.hasPin()) {
            showSetPinDialog(false, new Runnable() {
                @Override public void run() { confirmAndMoveSingleToPrivate(item); }
            });
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("🔒 Move to Private")
                .setMessage("\"" + item.title + "\" will be moved into your PIN-locked 🔒 Private playlist and removed from Gallery, File Manager & public tabs.")
                .setPositiveButton("Move to Private", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        moveVideosToPrivate(Collections.singletonList(item));
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showAddVideosToPrivateDialog() {
        final List<VideoItem> all = new ArrayList<>(library.recentVideos);
        if (all.isEmpty()) {
            Toast.makeText(this, "No public videos found on phone", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[all.size()];
        final boolean[] checked = new boolean[all.size()];
        for (int i = 0; i < all.size(); i++) {
            VideoItem v = all.get(i);
            String durPart = v.durationMs > 0 ? (" • " + VideoItem.formatDuration(v.durationMs)) : "";
            labels[i] = v.title + " (" + v.folderName + durPart + ")";
        }
        new AlertDialog.Builder(this)
                .setTitle("🔒 Move Videos to Private")
                .setMultiChoiceItems(labels, checked, new DialogInterface.OnMultiChoiceClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which, boolean isChecked) {
                        checked[which] = isChecked;
                    }
                })
                .setPositiveButton("Hide in Private", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        List<VideoItem> picked = new ArrayList<>();
                        for (int i = 0; i < all.size(); i++) {
                            if (checked[i]) picked.add(all.get(i));
                        }
                        if (!picked.isEmpty()) {
                            moveVideosToPrivate(picked);
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void moveVideosToPrivate(final List<VideoItem> sources) {
        if (sources == null || sources.isEmpty()) return;
        if (!privateVault.hasPin()) {
            showSetPinDialog(false, new Runnable() {
                @Override public void run() { moveVideosToPrivate(sources); }
            });
            return;
        }

        final AlertDialog waitDlg = new AlertDialog.Builder(this)
                .setTitle("🔒 Securing Video...")
                .setMessage("Moving into PIN-locked Private Vault...")
                .setCancelable(false)
                .create();
        waitDlg.show();

        bgExecutor.execute(new Runnable() {
            @Override
            public void run() {
                final List<VideoItem> copiedSrcs = new ArrayList<>();
                final List<VideoItem> vaultCopies = new ArrayList<>();
                for (VideoItem src : sources) {
                    VideoItem vc = privateVault.prepareVaultCopy(src);
                    if (vc != null) {
                        copiedSrcs.add(src);
                        vaultCopies.add(vc);
                    }
                }
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            if (waitDlg.isShowing()) waitDlg.dismiss();
                        } catch (Throwable ignored) {}
                        if (isFinishing() || isDestroyed()) return;
                        if (vaultCopies.isEmpty()) {
                            Toast.makeText(MainActivity.this,
                                    "Could not copy video to Private Vault", Toast.LENGTH_LONG).show();
                            return;
                        }
                        pendingPrivateSrcs.clear();
                        pendingPrivateSrcs.addAll(copiedSrcs);
                        pendingPrivateVaultCopies.clear();
                        pendingPrivateVaultCopies.addAll(vaultCopies);

                        MediaRepository.requestDeleteMedia(
                                MainActivity.this,
                                copiedSrcs,
                                REQ_HIDE_TO_PRIVATE,
                                new MediaRepository.DeleteCallback() {
                                    @Override
                                    public void onComplete(int deletedCount) {
                                        if (deletedCount > 0 && deletedCount >= pendingPrivateVaultCopies.size()) {
                                            privateVault.commitVaultItems(pendingPrivateVaultCopies);
                                            MediaRepository.purgeItemsFromPlaylists(MainActivity.this, pendingPrivateSrcs);
                                            Toast.makeText(MainActivity.this,
                                                    "Moved " + deletedCount + (deletedCount == 1 ? " video" : " videos") + " to 🔒 Private",
                                                    Toast.LENGTH_LONG).show();
                                            pendingPrivateSrcs.clear();
                                            pendingPrivateVaultCopies.clear();
                                            reloadLibraryAsync(false);
                                        } else {
                                            privateVault.discardUncommitted(pendingPrivateVaultCopies);
                                            pendingPrivateSrcs.clear();
                                            pendingPrivateVaultCopies.clear();
                                            Toast.makeText(MainActivity.this,
                                                    "Could not remove original file from public storage",
                                                    Toast.LENGTH_LONG).show();
                                        }
                                    }
                                });
                    }
                });
            }
        });
    }

    private void confirmRestoreFromPrivate(final VideoItem vaultItem) {
        new AlertDialog.Builder(this)
                .setTitle("🔓 Restore to Phone")
                .setMessage("Restore \"" + vaultItem.title + "\" back to Movies/iPlay so it appears in Gallery and public library again?")
                .setPositiveButton("Restore", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        final AlertDialog waitDlg = new AlertDialog.Builder(MainActivity.this)
                                .setTitle("🔓 Restoring Video...")
                                .setMessage("Exporting to Movies/iPlay...")
                                .setCancelable(false)
                                .create();
                        waitDlg.show();
                        bgExecutor.execute(new Runnable() {
                            @Override
                            public void run() {
                                final boolean ok = privateVault.restoreToPhoneSync(vaultItem);
                                mainHandler.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        try {
                                            if (waitDlg.isShowing()) waitDlg.dismiss();
                                        } catch (Throwable ignored) {}
                                        if (isFinishing() || isDestroyed()) return;
                                        Toast.makeText(MainActivity.this,
                                                ok ? "Restored to Movies/iPlay" : "Failed to restore video",
                                                Toast.LENGTH_LONG).show();
                                        if (ok) reloadLibraryAsync(false);
                                    }
                                });
                            }
                        });
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmDeleteVaultItem(final VideoItem vaultItem) {
        new AlertDialog.Builder(this)
                .setTitle("🗑 Delete Permanently")
                .setMessage("Delete \"" + vaultItem.title + "\" permanently from Private Vault? This cannot be undone.")
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        privateVault.deleteVaultItem(vaultItem);
                        Toast.makeText(MainActivity.this, "Deleted permanently", Toast.LENGTH_SHORT).show();
                        rebuildSubHeader();
                        rebuildVisibleRows();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openStreamUrlDialog() {
        final EditText et = new EditText(this);
        et.setHint("https://, rtsp://, rtmp://, udp://");
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        et.setTextColor(UiHelper.TEXT_PRIMARY);
        et.setHintTextColor(UiHelper.TEXT_SECONDARY);
        et.setSingleLine(true);

        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 16);
        wrap.setPadding(pad, UiHelper.dp(this, 8), pad, 0);

        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        inputRow.addView(et, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView pasteBtn = makeMutedFolderBtn("Paste", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    android.content.ClipboardManager cm =
                            (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null
                            && cm.getPrimaryClip().getItemCount() > 0) {
                        CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(MainActivity.this);
                        if (cs != null && cs.length() > 0) {
                            et.setText(cs.toString().trim());
                            et.setSelection(et.getText().length());
                        }
                    }
                } catch (Throwable ignored) {}
            }
        });
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, UiHelper.dp(this, 36));
        pLp.leftMargin = UiHelper.dp(this, 8);
        pasteBtn.setLayoutParams(pLp);
        inputRow.addView(pasteBtn);
        wrap.addView(inputRow);

        TextView hint = new TextView(this);
        hint.setText("Supports http://, https://, rtsp://, rtmp://, udp://\nVideo/TV streams open in video mode; audio/radio streams open in audio mode.");
        hint.setTextColor(UiHelper.TEXT_SECONDARY);
        hint.setTextSize(11f);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hLp.topMargin = UiHelper.dp(this, 6);
        hint.setLayoutParams(hLp);
        wrap.addView(hint);

        new AlertDialog.Builder(this)
                .setTitle("🌐 Open Network Stream")
                .setView(wrap)
                .setPositiveButton("Play Stream", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        String url = et.getText() != null ? et.getText().toString().trim() : "";
                        String low = url.toLowerCase(java.util.Locale.US);
                        boolean validScheme = low.startsWith("http://") || low.startsWith("https://")
                                || low.startsWith("rtsp://") || low.startsWith("rtmp://")
                                || low.startsWith("udp://");
                        if (!validScheme) {
                            Toast.makeText(MainActivity.this,
                                    "Enter a valid http://, https://, rtsp://, rtmp://, or udp:// URL",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        final VideoItem stream = new VideoItem();
                        stream.uriString = url;
                        String last = Uri.parse(url).getLastPathSegment();
                        stream.title = (last != null && !last.isEmpty()) ? last : "Network Stream";
                        stream.artist = "Live Network Stream";
                        boolean obviousAudio = low.endsWith(".mp3") || low.endsWith(".aac")
                                || low.endsWith(".flac") || low.endsWith(".ogg")
                                || low.endsWith(".m4a") || low.endsWith(".opus")
                                || low.endsWith(".wav") || low.contains("icecast")
                                || low.contains("shoutcast") || low.contains("/radio");
                        if (obviousAudio) {
                            stream.isAudio = true;
                            openPlayer(Collections.singletonList(stream), 0);
                            return;
                        }
                        if (low.contains(".m3u8") || low.startsWith("http://") || low.startsWith("https://")) {
                            Toast.makeText(MainActivity.this, "Checking stream format…", Toast.LENGTH_SHORT).show();
                            final String checkUrl = url;
                            netExecutor.execute(new Runnable() {
                                @Override public void run() {
                                    final boolean isAudioOnly = probeRemoteAudioOnlyStream(checkUrl);
                                    mainHandler.post(new Runnable() {
                                        @Override public void run() {
                                            if (isFinishing() || isDestroyed()) return;
                                            stream.isAudio = isAudioOnly;
                                            if (isAudioOnly) {
                                                stream.artist = "Audio Stream";
                                                Toast.makeText(MainActivity.this,
                                                        "🎵 Audio-only stream — opening in Audio Player",
                                                        Toast.LENGTH_SHORT).show();
                                            }
                                            openPlayer(Collections.singletonList(stream), 0);
                                        }
                                    });
                                }
                            });
                            return;
                        }
                        stream.isAudio = false;
                        openPlayer(Collections.singletonList(stream), 0);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static boolean probeRemoteAudioOnlyStream(String urlStr) {
        java.net.HttpURLConnection conn = null;
        java.io.BufferedReader br = null;
        try {
            java.net.URL u = new java.net.URL(urlStr);
            conn = (java.net.HttpURLConnection) u.openConnection();
            conn.setConnectTimeout(2500);
            conn.setReadTimeout(2500);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "iPlay/12.1");
            conn.setRequestProperty("Range", "bytes=0-16384");
            int code = conn.getResponseCode();
            if (code >= 400) return false;
            String ct = conn.getContentType();
            String ctLow = ct != null ? ct.toLowerCase(java.util.Locale.US) : "";
            if (ctLow.startsWith("audio/")) return true;
            if (ctLow.startsWith("video/") && !ctLow.contains("mpegurl")) return false;
            String urlLow = urlStr.toLowerCase(java.util.Locale.US);
            boolean looksHls = urlLow.contains(".m3u8") || ctLow.contains("mpegurl");
            if (!looksHls) return false;

            br = new java.io.BufferedReader(new java.io.InputStreamReader(conn.getInputStream()));
            String line;
            int lines = 0;
            boolean sawStreamInf = false;
            boolean sawVideo = false;
            boolean sawAudioCodec = false;
            while ((line = br.readLine()) != null && lines < 120) {
                lines++;
                String t = line.trim();
                String tl = t.toLowerCase(java.util.Locale.US);
                if (tl.startsWith("#ext-x-stream-inf:")) {
                    sawStreamInf = true;
                    if (tl.contains("resolution=")) sawVideo = true;
                    if (tl.contains("avc1") || tl.contains("hvc1") || tl.contains("hev1")
                            || tl.contains("vp08") || tl.contains("vp09") || tl.contains("av01")
                            || tl.contains("mp4v") || tl.contains("dvh1") || tl.contains("dvhe")) {
                        sawVideo = true;
                    }
                    if (tl.contains("mp4a") || tl.contains("ac-3") || tl.contains("ec-3")
                            || tl.contains("opus") || tl.contains("flac") || tl.contains("mp3")) {
                        sawAudioCodec = true;
                    }
                } else if (tl.startsWith("#ext-x-media:") && tl.contains("type=video")) {
                    sawVideo = true;
                }
            }
            if (sawStreamInf && !sawVideo && sawAudioCodec) return true;
            return false;
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (br != null) try { br.close(); } catch (Throwable ignored) {}
            if (conn != null) conn.disconnect();
        }
    }

    private void shareMediaItem(VideoItem item) {
        if (item == null || item.uriString == null) return;
        try {
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType(item.isAudio ? "audio/*" : "video/*");
            share.putExtra(Intent.EXTRA_STREAM, Uri.parse(item.uriString));
            share.putExtra(Intent.EXTRA_SUBJECT, item.title);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, "Share " + item.title));
        } catch (Throwable t) {
            Toast.makeText(this, "Could not share media", Toast.LENGTH_SHORT).show();
        }
    }

    private void syncIptvChannelsAsync(final boolean silent) {
        if (!silent) {
            Toast.makeText(this, "Updating Indian IPTV channels from URL…", Toast.LENGTH_SHORT).show();
        }
        bgExecutor.execute(new Runnable() {
            @Override public void run() {
                final IptvStore.SyncResult res = iptvStore.updateFromConfiguredUrlsSync();
                mainHandler.post(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        if (activeTab == TAB_IPTV) {
                            rebuildSubHeader();
                            rebuildVisibleRows();
                        }
                        if (!silent || res.success) {
                            Toast.makeText(MainActivity.this, res.message, Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }
        });
    }

    private TextView makeCompactRegionTab(String label, boolean active) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(9.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setSingleLine(true);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(UiHelper.dp(this, 7), UiHelper.dp(this, 4),
                UiHelper.dp(this, 7), UiHelper.dp(this, 4));
        tv.setTextColor(active ? Color.WHITE : UiHelper.TEXT_PRIMARY);
        tv.setBackground(active
                ? UiHelper.roundRectPx(this, Color.parseColor("#19C3A6"), 11)
                : null);
        UiHelper.attachTvFocusHighlight(tv, 11);
        return tv;
    }

    private void syncEpgAsync() {
        if (epgSyncing) return;
        epgSyncing = true;
        rebuildSubHeader();
        Toast.makeText(this, "Syncing JioTV / India XMLTV EPG…", Toast.LENGTH_SHORT).show();
        bgExecutor.execute(new Runnable() {
            @Override public void run() {
                final int count = epgStore.syncEpgFromSources(
                        iptvStore.getChannelsOrdered("All", "", false));
                mainHandler.post(new Runnable() {
                    @Override public void run() {
                        epgSyncing = false;
                        if (isFinishing() || isDestroyed()) return;
                        rebuildSubHeader();
                        rebuildVisibleRows();
                        Toast.makeText(MainActivity.this,
                                count > 0 ? ("Loaded " + count + " EPG programmes")
                                        : "Could not load EPG right now",
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void syncGlobalIptvAsync() {
        Toast.makeText(this, "Loading Global channels from iptv-org…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final IptvStore.SyncResult res = iptvStore.syncGlobalIndexSync();
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        rebuildSubHeader();
                        rebuildVisibleRows();
                        Toast.makeText(MainActivity.this, res.message, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }).start();
    }

    private TextView makeCompactSegTab(String label, boolean active) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(10.5f);
        tv.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        tv.setSingleLine(true);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(UiHelper.dp(this, 6), UiHelper.dp(this, 5),
                UiHelper.dp(this, 6), UiHelper.dp(this, 5));
        tv.setTextColor(active
                ? (UiHelper.isLightTheme(this) ? Color.WHITE : UiHelper.BG_DARK)
                : UiHelper.TEXT_PRIMARY);
        if (active) {
            tv.setBackground(UiHelper.roundRectPx(this, UiHelper.ACCENT, 12));
        } else {
            tv.setBackground(null);
        }
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        UiHelper.attachTvFocusHighlight(tv, 12);
        return tv;
    }

    private TextView makeMiniChip(String label, boolean active) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(9.8f);
        tv.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        tv.setSingleLine(true);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(UiHelper.dp(this, 9), UiHelper.dp(this, 4),
                UiHelper.dp(this, 9), UiHelper.dp(this, 4));
        tv.setTextColor(active
                ? (UiHelper.isLightTheme(this) ? Color.WHITE : UiHelper.BG_DARK)
                : UiHelper.TEXT_PRIMARY);
        tv.setBackground(active
                ? UiHelper.roundRectPx(this, UiHelper.ACCENT, 13)
                : UiHelper.borderedRectPx(this, UiHelper.BG_ELEVATED,
                        UiHelper.withAlpha(UiHelper.BORDER_SUBTLE, 160), 1, 13));
        UiHelper.attachTvFocusHighlight(tv, 13);
        return tv;
    }

    private void openIptvSettingsScreen() {
        Intent i = new Intent(this, SettingsActivity.class);
        i.putExtra(SettingsActivity.EXTRA_OPEN_CATEGORY, SettingsActivity.CAT_IPTV);
        startActivity(i);
    }

    private TextView makeMovieBoxChip(String label, boolean active) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(11.5f);
        tv.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        tv.setSingleLine(true);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 7),
                UiHelper.dp(this, 14), UiHelper.dp(this, 7));
        tv.setTextColor(active ? Color.WHITE : MB_TEXT_SEC);
        tv.setBackground(active
                ? new android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                        new int[]{Color.parseColor("#F43F5E"), MB_CINEMATIC_RED})
                : UiHelper.borderedRectPx(this, MB_OBSIDIAN_CARD, Color.argb(52, 255, 255, 255), 1, 20));
        if (active && tv.getBackground() instanceof android.graphics.drawable.GradientDrawable) {
            ((android.graphics.drawable.GradientDrawable) tv.getBackground()).setCornerRadius(UiHelper.dp(this, 20));
        }
        UiHelper.attachTvFocusHighlight(tv, 20);
        return tv;
    }

    private List<String> getActiveIptvCategories() {
        List<String> cats = new ArrayList<>();
        String code = iptvStore.getActiveCountryCode();
        if ("IN".equalsIgnoreCase(code)) {
            for (IptvStore.CategorySummary cs : iptvStore.getCategorySummariesForLanguage(iptvStore.getLanguageFilter())) {
                if (cs != null && cs.name != null && !cs.name.isEmpty() && !cats.contains(cs.name)) {
                    cats.add(cs.name);
                }
            }
        } else {
            java.util.TreeSet<String> sorted = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (IptvStore.Channel ch : iptvCountryChannels) {
                if (ch != null && ch.group != null && !ch.group.trim().isEmpty()
                        && !"General".equalsIgnoreCase(ch.group)) {
                    sorted.add(ch.group.trim());
                }
            }
            cats.addAll(sorted);
        }
        return cats;
    }

    private List<IptvStore.CategorySummary> buildCountryCategorySummaries() {
        java.util.LinkedHashMap<String, Integer> map = new java.util.LinkedHashMap<>();
        for (IptvStore.Channel ch : iptvCountryChannels) {
            if (ch == null) continue;
            String g = (ch.group == null || ch.group.trim().isEmpty()) ? "General" : ch.group.trim();
            Integer prev = map.get(g);
            map.put(g, prev == null ? 1 : prev + 1);
        }
        List<IptvStore.CategorySummary> out = new ArrayList<>();
        // Use reflection-free helper? Actually IptvStore.CategorySummary ctor is package-private!
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            out.add(new IptvStore.CategorySummary(e.getKey(), e.getValue(), 0));
        }
        return out;
    }

    private List<IptvStore.Channel> filterCountryChannels(String cat, String query, boolean favOnly) {
        List<IptvStore.Channel> out = new ArrayList<>();
        String q = query != null ? query.trim().toLowerCase(java.util.Locale.US) : "";
        java.util.Set<String> favs = iptvStore.getFavouriteUrls();
        for (IptvStore.Channel ch : iptvCountryChannels) {
            if (ch == null) continue;
            ch.isFavourite = favs.contains(ch.url);
            if (favOnly && !ch.isFavourite) continue;
            if (!favOnly && cat != null && !"All".equalsIgnoreCase(cat)) {
                String g = ch.group != null ? ch.group : "";
                String n = ch.name != null ? ch.name : "";
                if ("Kids".equalsIgnoreCase(cat)) {
                    String ln = n.toLowerCase(java.util.Locale.US);
                    boolean isKid = "Kids".equalsIgnoreCase(g)
                            || ln.contains("cartoon") || ln.contains("pogo") || ln.contains("disney")
                            || ln.contains("nick") || ln.contains("kids") || ln.contains("animax");
                    if (!isKid) continue;
                } else if (!g.equalsIgnoreCase(cat)) {
                    continue;
                }
            }
            if (!q.isEmpty()) {
                String n = ch.name != null ? ch.name.toLowerCase(java.util.Locale.US) : "";
                String g = ch.group != null ? ch.group.toLowerCase(java.util.Locale.US) : "";
                if (!n.contains(q) && !g.contains(q)) continue;
            }
            out.add(ch);
        }
        return out;
    }

    private void ensureActiveCountryChannelsLoaded(final String code, final String name) {
        if ("IN".equalsIgnoreCase(code)) {
            iptvLoadedCountryCode = "IN";
            iptvCountryError = null;
            iptvCountryLoading = false;
            return;
        }
        if (code.equalsIgnoreCase(iptvLoadedCountryCode) && (!iptvCountryChannels.isEmpty() || iptvCountryLoading)) {
            return;
        }
        iptvLoadedCountryCode = code;
        iptvCountryError = null;
        List<IptvStore.Channel> cached = iptvStore.loadCachedCountryChannels(code);
        iptvCountryChannels.clear();
        if (!cached.isEmpty()) {
            iptvCountryChannels.addAll(cached);
            if (iptvStore.isCountryCacheFresh(code)) {
                iptvCountryLoading = false;
                return;
            }
        }
        forceRefreshCountryChannels(code, name);
    }

    private void forceRefreshCountryChannels(final String code, final String name) {
        iptvCountryLoading = true;
        iptvCountryError = null;
        new Thread(new Runnable() {
            @Override public void run() {
                final IptvStore.SyncResult res = iptvStore.syncCountryCatalogSync(code, name);
                final List<IptvStore.Channel> fresh = iptvStore.loadCachedCountryChannels(code);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        iptvCountryLoading = false;
                        if (code.equalsIgnoreCase(iptvStore.getActiveCountryCode())) {
                            if (!fresh.isEmpty()) {
                                iptvCountryChannels.clear();
                                iptvCountryChannels.addAll(fresh);
                                iptvCountryError = null;
                            } else if (!res.success) {
                                iptvCountryError = res.message;
                            }
                            if (activeTab == TAB_IPTV) {
                                rebuildSubHeader();
                                rebuildVisibleRows();
                            }
                        }
                        Toast.makeText(MainActivity.this, res.message, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }, "iPlayCountrySync").start();
    }

    private void showIptvCountryPickerDialog() {
        final android.app.Dialog dlg = new android.app.Dialog(this, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(UiHelper.borderedRectPx(this, MB_OBSIDIAN_CARD, Color.argb(70, 255, 255, 255), 1, 16));
        int pad = UiHelper.dp(this, 18);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("Select Country / Source");
        title.setTextColor(Color.WHITE);
        title.setTextSize(18f);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        final EditText searchEtDlg = new EditText(this);
        searchEtDlg.setHint("Search country…");
        searchEtDlg.setHintTextColor(MB_TEXT_SEC);
        searchEtDlg.setTextColor(Color.WHITE);
        searchEtDlg.setTextSize(13.5f);
        searchEtDlg.setSingleLine(true);
        searchEtDlg.setBackground(UiHelper.borderedRectPx(this, MB_OBSIDIAN_WELL, MB_CINEMATIC_RED, 1, 10));
        searchEtDlg.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));
        LinearLayout.LayoutParams seLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        seLp.topMargin = UiHelper.dp(this, 12);
        seLp.bottomMargin = UiHelper.dp(this, 10);
        searchEtDlg.setLayoutParams(seLp);
        root.addView(searchEtDlg);

        final ScrollView sv = new ScrollView(this);
        final LinearLayout listCol = new LinearLayout(this);
        listCol.setOrientation(LinearLayout.VERTICAL);
        sv.addView(listCol);
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 360)));

        final List<IptvStore.CountryItem> allCountries = new ArrayList<>(iptvStore.getFallbackCountries());
        final String curCode = iptvStore.getActiveCountryCode();

        final Runnable renderList = new Runnable() {
            @Override public void run() {
                listCol.removeAllViews();
                String q = searchEtDlg.getText() != null
                        ? searchEtDlg.getText().toString().trim().toLowerCase(java.util.Locale.US) : "";
                for (final IptvStore.CountryItem c : allCountries) {
                    if (!q.isEmpty()) {
                        if (!c.name.toLowerCase(java.util.Locale.US).contains(q)
                                && !c.code.toLowerCase(java.util.Locale.US).contains(q)) continue;
                    }
                    boolean sel = curCode.equalsIgnoreCase(c.code);
                    LinearLayout row = new LinearLayout(MainActivity.this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(UiHelper.dp(MainActivity.this, 12), UiHelper.dp(MainActivity.this, 11),
                            UiHelper.dp(MainActivity.this, 12), UiHelper.dp(MainActivity.this, 11));
                    row.setBackground(sel
                            ? UiHelper.roundRectPx(MainActivity.this, Color.argb(46, 229, 9, 20), 10)
                            : null);
                    LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rLp.bottomMargin = UiHelper.dp(MainActivity.this, 3);
                    row.setLayoutParams(rLp);

                    TextView flTv = new TextView(MainActivity.this);
                    flTv.setText(c.flag);
                    flTv.setTextSize(18f);
                    row.addView(flTv);

                    TextView nmTv = new TextView(MainActivity.this);
                    nmTv.setText(c.name);
                    nmTv.setTextColor(sel ? MB_CINEMATIC_RED : Color.WHITE);
                    nmTv.setTextSize(14f);
                    nmTv.setTypeface(null, sel ? Typeface.BOLD : Typeface.NORMAL);
                    LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    nLp.leftMargin = UiHelper.dp(MainActivity.this, 12);
                    nmTv.setLayoutParams(nLp);
                    row.addView(nmTv);

                    TextView cdTv = new TextView(MainActivity.this);
                    cdTv.setText(c.code);
                    cdTv.setTextColor(MB_TEXT_SEC);
                    cdTv.setTextSize(12f);
                    cdTv.setTypeface(null, Typeface.BOLD);
                    row.addView(cdTv);

                    row.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            dlg.dismiss();
                            iptvStore.setActiveCountry(c.code, c.name, c.flag);
                            iptvCategoryFilter = "All";
                            iptvFavOnly = false;
                            iptvViewMode = 1;
                            iptvLoadedCountryCode = "";
                            iptvCountryChannels.clear();
                            rebuildSubHeader();
                            rebuildVisibleRows();
                        }
                    });
                    listCol.addView(row);
                }
            }
        };
        renderList.run();

        searchEtDlg.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                renderList.run();
            }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });

        TextView closeBtn = new TextView(this);
        closeBtn.setText("Close");
        closeBtn.setTextColor(MB_CINEMATIC_RED);
        closeBtn.setTextSize(14.5f);
        closeBtn.setTypeface(null, Typeface.BOLD);
        closeBtn.setGravity(Gravity.END);
        closeBtn.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 4), 0);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
        root.addView(closeBtn);

        dlg.setContentView(root);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            int dw = Math.round(getResources().getDisplayMetrics().widthPixels * 0.90f);
            dlg.getWindow().setLayout(dw, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();

        // Fetch full 200+ iptv-org country list asynchronously
        new Thread(new Runnable() {
            @Override public void run() {
                final List<IptvStore.CountryItem> fetched = iptvStore.fetchCountriesSync();
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed() || !dlg.isShowing()) return;
                        allCountries.clear();
                        allCountries.addAll(fetched);
                        renderList.run();
                    }
                });
            }
        }, "iPlayCountriesFetch").start();
    }

    private void showIptvLanguagePickerDialog() {
        final List<String> langs = new ArrayList<>();
        langs.add(IptvStore.LANG_ALL);
        for (String l : iptvStore.getAvailableLanguages()) {
            if (!langs.contains(l)) langs.add(l);
        }
        String cur = iptvStore.getLanguageFilter();
        int checked = 0;
        String[] arr = new String[langs.size()];
        for (int i = 0; i < langs.size(); i++) {
            arr[i] = langs.get(i);
            if (langs.get(i).equalsIgnoreCase(cur)) checked = i;
        }
        new AlertDialog.Builder(this)
                .setTitle("🌐 Select IPTV Language")
                .setSingleChoiceItems(arr, checked, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        iptvStore.setLanguageFilter(langs.get(which));
                        dialog.dismiss();
                        rebuildSubHeader();
                        rebuildVisibleRows();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showQuickIptvUrlDialog() {
        showIptvSourcesManagerDialog();
    }

    private void showIptvSourcesManagerDialog() {
        final List<String> sources = new ArrayList<>(iptvStore.getSourceUrls());
        final AlertDialog[] holder = new AlertDialog[1];

        ScrollView sv = new ScrollView(this);
        sv.setBackground(UiHelper.borderedRectPx(this, UiHelper.BG_MODAL,
                UiHelper.withAlpha(Color.parseColor("#38BDF8"), 130), 1, 20));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 16);
        root.setPadding(pad, pad, pad, pad);
        sv.addView(root);

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView hTitle = new TextView(this);
        hTitle.setText("⚙ IPTV Sources Manager");
        hTitle.setTextColor(UiHelper.TEXT_PRIMARY);
        hTitle.setTextSize(17f);
        hTitle.setTypeface(null, Typeface.BOLD);
        hTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(hTitle);

        TextView countBadge = UiHelper.makeBadge(this, sources.size() + " Active",
                UiHelper.withAlpha(Color.parseColor("#0EA5E9"), 60), Color.parseColor("#7DD3FC"));
        hdr.addView(countBadge);
        root.addView(hdr);

        TextView sub = new TextView(this);
        sub.setText("Tap any source to Edit or Delete. Supports both JSON channel lists and M3U/M3U8 playlists.");
        sub.setTextColor(UiHelper.TEXT_SECONDARY);
        sub.setTextSize(11.5f);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = UiHelper.dp(this, 4);
        sLp.bottomMargin = UiHelper.dp(this, 10);
        sub.setLayoutParams(sLp);
        root.addView(sub);

        for (int i = 0; i < sources.size(); i++) {
            final String u = sources.get(i);
            String lo = u.toLowerCase(java.util.Locale.US);
            boolean isJson = lo.contains(".json") || lo.contains("json");
            boolean isBundled = u.startsWith("asset://");
            String kind = isJson ? "JSON" : (isBundled ? "BUNDLED" : "M3U");
            int badgeBg = isJson ? Color.parseColor("#3B0764") : (isBundled ? Color.parseColor("#064E3B") : Color.parseColor("#0C4A6E"));
            int badgeFg = isJson ? Color.parseColor("#D8B4FE") : (isBundled ? Color.parseColor("#6EE7B7") : Color.parseColor("#7DD3FC"));

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(UiHelper.borderedRectPx(this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 12));
            row.setPadding(UiHelper.dp(this, 11), UiHelper.dp(this, 9), UiHelper.dp(this, 10), UiHelper.dp(this, 9));
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = UiHelper.dp(this, 7);
            row.setLayoutParams(rLp);

            TextView kb = UiHelper.makeBadge(this, kind, badgeBg, badgeFg);
            kb.setTextSize(8.8f);
            LinearLayout.LayoutParams kbLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            kbLp.rightMargin = UiHelper.dp(this, 9);
            kb.setLayoutParams(kbLp);
            row.addView(kb);

            TextView urlTv = new TextView(this);
            urlTv.setText(u);
            urlTv.setTextColor(UiHelper.TEXT_PRIMARY);
            urlTv.setTextSize(11.5f);
            urlTv.setMaxLines(2);
            urlTv.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            urlTv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(urlTv);

            TextView editTv = new TextView(this);
            editTv.setText(" ✎ ");
            editTv.setTextColor(UiHelper.ACCENT);
            editTv.setTextSize(14f);
            row.addView(editTv);

            UiHelper.attachTvFocusHighlight(row, 12);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    showEditIptvSourceDialog(u);
                }
            });
            root.addView(row);
        }

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams arLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arLp.topMargin = UiHelper.dp(this, 6);
        actionRow.setLayoutParams(arLp);

        TextView addBtn = UiHelper.makePill(this, "＋ Add JSON/M3U", true);
        addBtn.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams adLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        adLp.rightMargin = UiHelper.dp(this, 6);
        addBtn.setLayoutParams(adLp);
        addBtn.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 10), UiHelper.dp(this, 10), UiHelper.dp(this, 10));
        addBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                showAddIptvSourceDialog();
            }
        });
        actionRow.addView(addBtn);

        TextView restoreBtn = UiHelper.makePill(this, "↩ Defaults", false);
        restoreBtn.setGravity(Gravity.CENTER);
        restoreBtn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.8f));
        restoreBtn.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 10), UiHelper.dp(this, 10), UiHelper.dp(this, 10));
        restoreBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                iptvStore.restoreDefaultIndiaSource();
                rebuildSubHeader();
                rebuildVisibleRows();
                syncIptvChannelsAsync(false);
            }
        });
        actionRow.addView(restoreBtn);
        root.addView(actionRow);

        LinearLayout botRow = new LinearLayout(this);
        botRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = UiHelper.dp(this, 8);
        botRow.setLayoutParams(brLp);

        TextView delAllBtn = new TextView(this);
        delAllBtn.setText("🗑 Delete All");
        delAllBtn.setTextColor(Color.parseColor("#FCA5A5"));
        delAllBtn.setTextSize(12f);
        delAllBtn.setTypeface(null, Typeface.BOLD);
        delAllBtn.setGravity(Gravity.CENTER);
        delAllBtn.setBackground(UiHelper.borderedRectPx(this, Color.parseColor("#3B0A0A"), Color.parseColor("#7F1D1D"), 1, 12));
        delAllBtn.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 9), UiHelper.dp(this, 10), UiHelper.dp(this, 9));
        LinearLayout.LayoutParams daLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        daLp.rightMargin = UiHelper.dp(this, 6);
        delAllBtn.setLayoutParams(daLp);
        delAllBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Delete ALL IPTV sources?")
                        .setMessage("This will clear all configured source URLs and cached channels.")
                        .setPositiveButton("Delete All", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                iptvStore.deleteAllSourcesAndChannels();
                                rebuildSubHeader();
                                rebuildVisibleRows();
                                Toast.makeText(MainActivity.this, "All IPTV sources/channels deleted", Toast.LENGTH_SHORT).show();
                            }
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }
        });
        botRow.addView(delAllBtn);

        TextView closeBtn = UiHelper.makePill(this, "Close", false);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        closeBtn.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 9), UiHelper.dp(this, 10), UiHelper.dp(this, 9));
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        botRow.addView(closeBtn);
        root.addView(botRow);

        AlertDialog dlg = new AlertDialog.Builder(this).setView(sv).create();
        holder[0] = dlg;
        dlg.show();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
    }

    private void showAddIptvSourceDialog() {
        showIptvSourceEditor("", false);
    }

    private void showEditIptvSourceDialog(final String existing) {
        showIptvSourceEditor(existing, true);
    }

    private void showIptvSourceEditor(final String existing, final boolean isEdit) {
        final EditText et = new EditText(this);
        et.setText(existing);
        et.setHint("https://.../playlist.m3u or repo.json");
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        et.setMinLines(2);
        et.setTextColor(UiHelper.TEXT_PRIMARY);
        et.setHintTextColor(UiHelper.TEXT_SECONDARY);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 8), UiHelper.dp(this, 16), 0);
        wrap.addView(et, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(isEdit ? "Edit IPTV Source" : "Add IPTV Source")
                .setMessage("Paste JSON or M3U link. JSON will be parsed for channel/url fields.")
                .setView(wrap)
                .setPositiveButton(isEdit ? "Save & Sync" : "Add & Sync", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        String u = et.getText() != null ? et.getText().toString().trim() : "";
                        if (u.isEmpty()) {
                            Toast.makeText(MainActivity.this, "Enter a valid URL", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (isEdit) iptvStore.updateSourceUrl(existing, u);
                        else iptvStore.addSourceUrl(u);
                        rebuildSubHeader();
                        rebuildVisibleRows();
                        syncIptvChannelsAsync(false);
                    }
                })
                .setNegativeButton("Cancel", null);
        if (isEdit) {
            b.setNeutralButton("Delete", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    iptvStore.removeSourceUrl(existing);
                    rebuildSubHeader();
                    rebuildVisibleRows();
                    Toast.makeText(MainActivity.this, "Source removed", Toast.LENGTH_SHORT).show();
                }
            });
        }
        b.show();
    }

    private static String categoryEmoji(String cat) {
        if (IptvStore.CAT_LIVE_CRICKET.equalsIgnoreCase(cat)) return "🏏";
        if ("News".equalsIgnoreCase(cat)) return "📰";
        if ("Music".equalsIgnoreCase(cat)) return "🎵";
        if ("Movies".equalsIgnoreCase(cat)) return "🎬";
        if ("Entertainment".equalsIgnoreCase(cat)) return "🎭";
        if ("Sports".equalsIgnoreCase(cat)) return "⚽";
        if ("Kids".equalsIgnoreCase(cat)) return "🧒";
        if ("Religious".equalsIgnoreCase(cat)) return "🙏";
        if ("Business".equalsIgnoreCase(cat)) return "💼";
        if ("Lifestyle".equalsIgnoreCase(cat)) return "✨";
        if ("Education".equalsIgnoreCase(cat)) return "📚";
        if ("Documentary".equalsIgnoreCase(cat)) return "🌍";
        if ("Comedy".equalsIgnoreCase(cat)) return "😂";
        return "📺";
    }

    private void verifyIptvChannelsAsync() {
        final String scope = "All".equalsIgnoreCase(iptvCategoryFilter) ? null : iptvCategoryFilter;
        Toast.makeText(this,
                scope != null ? "Checking live channels in " + scope + "…" : "Checking working Indian channels…",
                Toast.LENGTH_SHORT).show();
        bgExecutor.execute(new Runnable() {
            @Override public void run() {
                final IptvStore.SyncResult res = iptvStore.verifyLiveChannelsSync(scope);
                mainHandler.post(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        if (activeTab == TAB_IPTV) {
                            rebuildSubHeader();
                            rebuildVisibleRows();
                        }
                        Toast.makeText(MainActivity.this, res.message, Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void playIptvChannel(IptvStore.Channel target) {
        if (target == null || target.url == null || target.url.isEmpty()) {
            Toast.makeText(this, "This channel has no playable stream URL", Toast.LENGTH_SHORT).show();
            return;
        }
        iptvStore.recordRecentChannel(target.url);
        QueueTransfer.putStreamHeaders(target.url, target.userAgent, target.referrer);
        List<VideoItem> queue = new ArrayList<>();
        int startIdx = 0;
        for (IptvStore.Channel ch : cachedChannelList) {
            if (ch.url == null || ch.url.isEmpty()) continue;
            QueueTransfer.putStreamHeaders(ch.url, ch.userAgent, ch.referrer);
            VideoItem vi = new VideoItem();
            vi.uriString = ch.url;
            vi.title = ch.name;
            vi.artist = (ch.group != null && !ch.group.isEmpty() ? ch.group : "Live TV") + " • IPTV";
            vi.isAudio = false;
            if (ch.url.equals(target.url)) startIdx = queue.size();
            queue.add(vi);
        }
        if (queue.isEmpty()) {
            VideoItem vi = new VideoItem();
            vi.uriString = target.url;
            vi.title = target.name;
            vi.artist = "Live IPTV";
            queue.add(vi);
        }
        openPlayer(queue, startIdx);
    }

    private void showIptvChannelMenu(final IptvStore.Channel ch) {
        final String favLbl = ch.isFavourite ? "★ Remove from Favourite" : "☆ Add to Favourite";
        String[] opts = {"▶ Watch Live Channel", favLbl, "✏️ Edit Channel / Link", "🗑 Delete Channel"};
        new AlertDialog.Builder(this)
                .setTitle(ch.name)
                .setItems(opts, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            playIptvChannel(ch);
                        } else if (which == 1) {
                            boolean added = iptvStore.toggleFavourite(ch.url);
                            Toast.makeText(MainActivity.this,
                                    added ? "★ Added to Favourite tab" : "Removed from Favourite",
                                    Toast.LENGTH_SHORT).show();
                            rebuildSubHeader();
                            rebuildVisibleRows();
                        } else if (which == 2) {
                            showAddOrEditIptvChannelDialog(ch);
                        } else {
                            iptvStore.deleteChannel(ch.url);
                            rebuildSubHeader();
                            rebuildVisibleRows();
                            Toast.makeText(MainActivity.this, "Channel deleted", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .show();
    }

    private void showAddOrEditIptvChannelDialog(final IptvStore.Channel existing) {
        final boolean edit = existing != null;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 16);
        box.setPadding(pad, UiHelper.dp(this, 8), pad, 0);

        final EditText nameEt = new EditText(this);
        nameEt.setHint("Channel name");
        nameEt.setText(edit ? existing.name : "");
        styleDialogEdit(nameEt);
        box.addView(nameEt);

        final EditText urlEt = new EditText(this);
        urlEt.setHint("Stream URL (.m3u8 / .m3u / http)");
        urlEt.setText(edit ? existing.url : "");
        styleDialogEdit(urlEt);
        LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        uLp.topMargin = UiHelper.dp(this, 8);
        urlEt.setLayoutParams(uLp);
        box.addView(urlEt);

        final EditText groupEt = new EditText(this);
        groupEt.setHint("Group (e.g. Sports, News)");
        groupEt.setText(edit ? existing.group : "Sports");
        styleDialogEdit(groupEt);
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gLp.topMargin = UiHelper.dp(this, 8);
        groupEt.setLayoutParams(gLp);
        box.addView(groupEt);

        final EditText logoEt = new EditText(this);
        logoEt.setHint("Logo URL (optional)");
        logoEt.setText(edit ? existing.logo : "");
        styleDialogEdit(logoEt);
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lLp.topMargin = UiHelper.dp(this, 8);
        logoEt.setLayoutParams(lLp);
        box.addView(logoEt);

        new AlertDialog.Builder(this)
                .setTitle(edit ? "Edit Channel" : "Add Channel / Link")
                .setView(box)
                .setPositiveButton(edit ? "Save" : "Add", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        String name = nameEt.getText() != null ? nameEt.getText().toString().trim() : "";
                        String url = urlEt.getText() != null ? urlEt.getText().toString().trim() : "";
                        String group = groupEt.getText() != null ? groupEt.getText().toString().trim() : "General";
                        String logo = logoEt.getText() != null ? logoEt.getText().toString().trim() : "";
                        if (url.isEmpty() || !url.contains("://")) {
                            Toast.makeText(MainActivity.this, "Enter a valid stream/link URL", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        IptvStore.Channel ch = new IptvStore.Channel();
                        ch.name = name.isEmpty() ? "Live Channel" : name;
                        ch.url = url;
                        ch.group = group.isEmpty() ? "General" : group;
                        ch.logo = logo;
                        ch.userAgent = edit && existing.userAgent != null ? existing.userAgent : "";
                        ch.referrer = edit && existing.referrer != null ? existing.referrer : "";
                        iptvStore.upsertCustomChannel(ch, edit ? existing.url : null);
                        rebuildSubHeader();
                        rebuildVisibleRows();
                        Toast.makeText(MainActivity.this, edit ? "Channel updated" : "Channel added", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void styleDialogEdit(EditText et) {
        et.setTextColor(UiHelper.TEXT_PRIMARY);
        et.setHintTextColor(UiHelper.TEXT_SECONDARY);
        et.setTextSize(14f);
        et.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));
        et.setBackground(UiHelper.borderedRectPx(this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 10));
    }

    /** Custom-drawn glossy 3D isometric bottom navigation icon view. */
    private static final class Nav3dIconView extends View {
        private final int tabIndex;
        private boolean selected;
        private final float d;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        private final Path path = new Path();

        Nav3dIconView(android.content.Context ctx, int tabIndex) {
            super(ctx);
            this.tabIndex = tabIndex;
            this.d = ctx.getResources().getDisplayMetrics().density;
        }

        void setSelectedTab(boolean sel) {
            if (this.selected != sel) {
                this.selected = sel;
                invalidate();
            }
        }

        private float dp(float v) { return v * d; }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;

            float cx = w * 0.5f;
            float cy = h * 0.5f;
            int col = selected ? (tabIndex == 4 ? Color.parseColor("#38BDF8")
                    : tabIndex == 2 ? Color.parseColor("#A78BFA")
                    : tabIndex == 6 ? Color.parseColor("#34D399")
                    : UiHelper.ACCENT)
                    : UiHelper.TEXT_SECONDARY;
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1.7f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(col);
            if (tabIndex == 0) {
                rf.set(cx - dp(8f), cy - dp(8f), cx + dp(8f), cy + dp(8f));
                canvas.drawOval(rf, paint);
                canvas.drawLine(cx, cy, cx, cy - dp(4.8f), paint);
                canvas.drawLine(cx, cy, cx + dp(4.3f), cy + dp(2f), paint);
            } else if (tabIndex == 1) {
                rf.set(cx - dp(9f), cy - dp(6f), cx + dp(9f), cy + dp(7f));
                canvas.drawRoundRect(rf, dp(2f), dp(2f), paint);
                canvas.drawLine(cx - dp(8f), cy - dp(6f), cx - dp(2f), cy - dp(6f), paint);
            } else if (tabIndex == 2) {
                canvas.drawLine(cx - dp(3f), cy + dp(7f), cx - dp(3f), cy - dp(8f), paint);
                canvas.drawLine(cx + dp(5f), cy + dp(5f), cx + dp(5f), cy - dp(10f), paint);
                canvas.drawLine(cx - dp(3f), cy - dp(8f), cx + dp(5f), cy - dp(10f), paint);
                canvas.drawOval(cx - dp(7f), cy + dp(4f), cx - dp(1f), cy + dp(9f), paint);
                canvas.drawOval(cx + dp(1f), cy + dp(2f), cx + dp(7f), cy + dp(7f), paint);
            } else if (tabIndex == 3) {
                rf.set(cx - dp(9f), cy - dp(8f), cx + dp(9f), cy + dp(8f));
                canvas.drawRoundRect(rf, dp(2f), dp(2f), paint);
                canvas.drawLine(cx - dp(5f), cy - dp(3f), cx + dp(5f), cy - dp(3f), paint);
                canvas.drawLine(cx - dp(5f), cy + dp(2f), cx + dp(5f), cy + dp(2f), paint);
                canvas.drawLine(cx - dp(5f), cy + dp(6f), cx + dp(1f), cy + dp(6f), paint);
            } else if (tabIndex == 4) {
                rf.set(cx - dp(9f), cy - dp(6f), cx + dp(9f), cy + dp(7f));
                canvas.drawRoundRect(rf, dp(2f), dp(2f), paint);
                canvas.drawLine(cx - dp(3f), cy + dp(7f), cx - dp(5f), cy + dp(10f), paint);
                canvas.drawLine(cx + dp(3f), cy + dp(7f), cx + dp(5f), cy + dp(10f), paint);
                paint.setStyle(Paint.Style.FILL);
                path.reset();
                path.moveTo(cx - dp(2f), cy - dp(2f));
                path.lineTo(cx + dp(4f), cy);
                path.lineTo(cx - dp(2f), cy + dp(2f));
                path.close();
                canvas.drawPath(path, paint);
            } else if (tabIndex == 5) {
                rf.set(cx - dp(9f), cy - dp(7f), cx + dp(9f), cy + dp(7f));
                canvas.drawRoundRect(rf, dp(2f), dp(2f), paint);
                canvas.drawRect(cx - dp(7f), cy - dp(3f), cx + dp(7f), cy + dp(3f), paint);
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawLine(cx - dp(3f), cy - dp(4f), cx - dp(3f), cy + dp(4f), paint);
                canvas.drawLine(cx + dp(3f), cy - dp(4f), cx + dp(3f), cy + dp(4f), paint);
            } else {
                rf.set(cx - dp(8f), cy - dp(8f), cx + dp(8f), cy + dp(8f));
                canvas.drawArc(rf, 210f, 120f, false, paint);
                rf.set(cx - dp(5f), cy - dp(5f), cx + dp(5f), cy + dp(5f));
                canvas.drawArc(rf, 210f, 120f, false, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy, dp(2f), paint);
            }
            /*
            Legacy 3D/nav drawing retained as inert source for compatibility.
            int topCol, botCol;
            if (tabIndex == 0) {
                topCol = selected ? Color.parseColor("#38BDF8") : Color.parseColor("#0EA5E9");
                botCol = selected ? Color.parseColor("#2563EB") : Color.parseColor("#1D4ED8");
            } else if (tabIndex == 1) {
                topCol = selected ? Color.parseColor("#FDE047") : Color.parseColor("#FBBF24");
                botCol = selected ? Color.parseColor("#EA580C") : Color.parseColor("#D97706");
            } else if (tabIndex == 2) {
                topCol = selected ? Color.parseColor("#F472B6") : Color.parseColor("#EC4899");
                botCol = selected ? Color.parseColor("#8B5CF6") : Color.parseColor("#7C3AED");
            } else if (tabIndex == 3) {
                topCol = selected ? Color.parseColor("#34D399") : Color.parseColor("#10B981");
                botCol = selected ? Color.parseColor("#06B6D4") : Color.parseColor("#0284C7");
            } else if (tabIndex == 4) {
                topCol = selected ? Color.parseColor("#FB7185") : Color.parseColor("#F43F5E");
                botCol = selected ? Color.parseColor("#9333EA") : Color.parseColor("#BE123C");
            } else if (tabIndex == 5) {
                topCol = selected ? Color.parseColor("#C084FC") : Color.parseColor("#A855F7");
                botCol = selected ? Color.parseColor("#38BDF8") : Color.parseColor("#3B82F6");
            } else {
                topCol = selected ? Color.parseColor("#6EE7B7") : Color.parseColor("#10B981");
                botCol = selected ? Color.parseColor("#38BDF8") : Color.parseColor("#0284C7");
            }

            // Soft 3D ambient floor shadow below icon
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(selected ? UiHelper.withAlpha(topCol, 130) : Color.argb(75, 0, 0, 0));
            rf.set(cx - dp(9f), h - dp(4.5f), cx + dp(9f), h - dp(1f));
            canvas.drawOval(rf, paint);

            LinearGradient bodyGrad = new LinearGradient(
                    0f, dp(2f), w, h - dp(4f), topCol, botCol, Shader.TileMode.CLAMP);

            if (tabIndex == 0) {
                // 3D Rounded Clock-Play Disc with extruded depth rim
                paint.setShader(null);
                paint.setColor(Color.argb(180, 15, 23, 42));
                canvas.drawCircle(cx, cy + dp(1.5f), dp(9.5f), paint);

                paint.setShader(bodyGrad);
                canvas.drawCircle(cx, cy - dp(0.6f), dp(9.5f), paint);
                paint.setShader(null);

                // Glossy top-left arc reflection
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1.4f));
                paint.setColor(Color.argb(selected ? 190 : 100, 255, 255, 255));
                rf.set(cx - dp(8.2f), cy - dp(8.8f), cx + dp(8.2f), cy + dp(7.6f));
                canvas.drawArc(rf, 200f, 115f, false, paint);

                // Inner play prism
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.WHITE);
                path.reset();
                path.moveTo(cx - dp(2.4f), cy - dp(4.6f));
                path.lineTo(cx + dp(4.8f), cy - dp(0.5f));
                path.lineTo(cx - dp(2.4f), cy + dp(3.6f));
                path.close();
                canvas.drawPath(path, paint);
            } else if (tabIndex == 1) {
                // 3D Layered Folder with back tab + extruded front glass flap
                paint.setShader(null);
                paint.setColor(Color.argb(170, 120, 53, 15));
                rf.set(cx - dp(10.5f), cy - dp(7.5f), cx + dp(1.5f), cy - dp(2.5f));
                canvas.drawRoundRect(rf, dp(2.5f), dp(2.5f), paint);
                rf.set(cx - dp(10.5f), cy - dp(5.5f), cx + dp(10.5f), cy + dp(7.8f));
                canvas.drawRoundRect(rf, dp(3.5f), dp(3.5f), paint);

                paint.setShader(bodyGrad);
                rf.set(cx - dp(10.5f), cy - dp(3.8f), cx + dp(10.5f), cy + dp(6.8f));
                canvas.drawRoundRect(rf, dp(3.5f), dp(3.5f), paint);
                paint.setShader(null);

                // Specular glass edge highlight on folder flap
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1.2f));
                paint.setColor(Color.argb(selected ? 210 : 110, 255, 255, 255));
                canvas.drawLine(cx - dp(8.5f), cy - dp(2.8f), cx + dp(8.5f), cy - dp(2.8f), paint);
                paint.setStyle(Paint.Style.FILL);
            } else if (tabIndex == 2) {
                // 3D Studio Double-Beamed Music Note
                paint.setShader(null);
                paint.setColor(Color.argb(170, 15, 23, 42));
                canvas.drawOval(new RectF(cx - dp(9.5f), cy + dp(1.8f), cx - dp(2.0f), cy + dp(8.5f)), paint);
                canvas.drawOval(new RectF(cx + dp(1.5f), cy + dp(0.3f), cx + dp(9.0f), cy + dp(7.0f)), paint);

                paint.setShader(bodyGrad);
                rf.set(cx - dp(9.5f), cy + dp(1.0f), cx - dp(2.0f), cy + dp(7.5f));
                canvas.drawOval(rf, paint);
                rf.set(cx + dp(1.5f), cy - dp(0.5f), cx + dp(9.0f), cy + dp(6.0f));
                canvas.drawOval(rf, paint);

                paint.setStrokeWidth(dp(2.4f));
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawLine(cx - dp(2.6f), cy + dp(4.0f), cx - dp(2.6f), cy - dp(7.5f), paint);
                canvas.drawLine(cx + dp(8.4f), cy + dp(2.5f), cx + dp(8.4f), cy - dp(9.2f), paint);
                paint.setStyle(Paint.Style.FILL);
                path.reset();
                path.moveTo(cx - dp(3.8f), cy - dp(7.8f));
                path.lineTo(cx + dp(9.5f), cy - dp(9.8f));
                path.lineTo(cx + dp(9.5f), cy - dp(6.2f));
                path.lineTo(cx - dp(3.8f), cy - dp(4.2f));
                path.close();
                canvas.drawPath(path, paint);
                paint.setShader(null);

                // Gloss specular dot on note heads
                paint.setColor(Color.argb(selected ? 210 : 120, 255, 255, 255));
                canvas.drawCircle(cx - dp(6.8f), cy + dp(3.2f), dp(1.2f), paint);
                canvas.drawCircle(cx + dp(4.2f), cy + dp(1.7f), dp(1.2f), paint);
            } else if (tabIndex == 3) {
                // 3D Stacked Playlist Deck
                paint.setShader(null);
                paint.setColor(Color.argb(125, 148, 163, 184));
                rf.set(cx - dp(6.8f), cy - dp(9.2f), cx + dp(9.5f), cy + dp(4.2f));
                canvas.drawRoundRect(rf, dp(3f), dp(3f), paint);

                paint.setColor(Color.argb(175, 56, 189, 248));
                rf.set(cx - dp(8.6f), cy - dp(7.0f), cx + dp(7.7f), cy + dp(5.8f));
                canvas.drawRoundRect(rf, dp(3f), dp(3f), paint);

                paint.setShader(bodyGrad);
                rf.set(cx - dp(10.5f), cy - dp(4.5f), cx + dp(5.8f), cy + dp(7.8f));
                canvas.drawRoundRect(rf, dp(3.2f), dp(3.2f), paint);
                paint.setShader(null);

                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1.2f));
                paint.setColor(Color.argb(selected ? 220 : 120, 255, 255, 255));
                canvas.drawRoundRect(rf, dp(3.2f), dp(3.2f), paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.WHITE);
                canvas.drawRect(cx - dp(7.2f), cy - dp(0.6f), cx + dp(2.2f), cy + dp(0.9f), paint);
                canvas.drawRect(cx - dp(7.2f), cy + dp(2.6f), cx - dp(0.2f), cy + dp(4.1f), paint);
            } else if (tabIndex == 4) {
                // 3D Live IPTV Broadcast Screen + Twin Cyan Antennas
                paint.setShader(null);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1.6f));
                paint.setColor(selected ? Color.parseColor("#38BDF8") : Color.parseColor("#22D3EE"));
                canvas.drawLine(cx, cy - dp(4.8f), cx - dp(4.5f), cy - dp(9.5f), paint);
                canvas.drawLine(cx, cy - dp(4.8f), cx + dp(4.5f), cy - dp(9.5f), paint);
                paint.setStyle(Paint.Style.FILL);

                paint.setColor(Color.argb(170, 15, 23, 42));
                rf.set(cx - dp(9.5f), cy - dp(4.2f), cx + dp(10.2f), cy + dp(7.8f));
                canvas.drawRoundRect(rf, dp(3.0f), dp(3.0f), paint);

                paint.setShader(bodyGrad);
                rf.set(cx - dp(10.5f), cy - dp(5.2f), cx + dp(9.5f), cy + dp(6.8f));
                canvas.drawRoundRect(rf, dp(3.0f), dp(3.0f), paint);
                paint.setShader(null);

                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1.1f));
                paint.setColor(Color.argb(selected ? 215 : 155, 255, 255, 255));
                canvas.drawRoundRect(rf, dp(3.0f), dp(3.0f), paint);
                paint.setStyle(Paint.Style.FILL);

                // Glowing live broadcast dot + play arrow
                paint.setColor(Color.parseColor("#FEF08A"));
                canvas.drawCircle(cx - dp(4.2f), cy + dp(0.8f), dp(2.0f), paint);
                paint.setColor(Color.WHITE);
                path.reset();
                path.moveTo(cx + dp(0.2f), cy - dp(2.0f));
                path.lineTo(cx + dp(5.2f), cy + dp(0.8f));
                path.lineTo(cx + dp(0.2f), cy + dp(3.6f));
                path.close();
                canvas.drawPath(path, paint);
            } else if (tabIndex == 5) {
                // 3D Cinema Film Strip & Sprockets
                paint.setShader(null);
                paint.setColor(Color.argb(170, 15, 23, 42));
                rf.set(cx - dp(9.5f), cy - dp(7.5f), cx + dp(10.5f), cy + dp(8.2f));
                canvas.drawRoundRect(rf, dp(3.2f), dp(3.2f), paint);

                paint.setShader(bodyGrad);
                rf.set(cx - dp(10.5f), cy - dp(8.5f), cx + dp(9.5f), cy + dp(6.8f));
                canvas.drawRoundRect(rf, dp(3.2f), dp(3.2f), paint);
                paint.setShader(null);

                paint.setColor(Color.argb(selected ? 225 : 150, 255, 255, 255));
                for (int s = -1; s <= 1; s++) {
                    float sx = cx - dp(0.5f) + s * dp(5.6f);
                    canvas.drawRect(sx - dp(1.4f), cy - dp(7.0f), sx + dp(1.4f), cy - dp(5.0f), paint);
                    canvas.drawRect(sx - dp(1.4f), cy + dp(3.5f), sx + dp(1.4f), cy + dp(5.5f), paint);
                }
                path.reset();
                path.moveTo(cx - dp(2.8f), cy - dp(3.2f));
                path.lineTo(cx + dp(3.2f), cy - dp(0.8f));
                path.lineTo(cx - dp(2.8f), cy + dp(1.8f));
                path.close();
                canvas.drawPath(path, paint);
            } else {
                // 3D Radio Tower & Broadcast Waves
                paint.setShader(null);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1.6f));
                paint.setColor(topCol);
                rf.set(cx - dp(9.5f), cy - dp(8.5f), cx + dp(9.5f), cy + dp(6.5f));
                canvas.drawArc(rf, 210f, 120f, false, paint);
                rf.set(cx - dp(6.0f), cy - dp(5.8f), cx + dp(6.0f), cy + dp(4.5f));
                canvas.drawArc(rf, 210f, 120f, false, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(bodyGrad);
                canvas.drawCircle(cx, cy - dp(1.2f), dp(2.6f), paint);
                paint.setShader(null);
                paint.setColor(Color.WHITE);
                path.reset();
                path.moveTo(cx, cy + dp(0.5f));
                path.lineTo(cx - dp(4.2f), cy + dp(7.8f));
                path.lineTo(cx + dp(4.2f), cy + dp(7.8f));
                path.close();
                canvas.drawPath(path, paint);
            }
            */
        }
    }

    private void showEpgCategoryPicker() {
        final List<String> cats = new ArrayList<>();
        cats.add("All");
        for (IptvStore.CategorySummary cs : iptvStore.getCategorySummariesForLanguage(iptvStore.getLanguageFilter())) {
            if (!cats.contains(cs.name)) cats.add(cs.name);
        }
        final String[] arr = cats.toArray(new String[0]);
        new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("TV Guide Channels")
                .setItems(arr, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        iptvCategoryFilter = arr[which];
                        rebuildSubHeader();
                        rebuildVisibleRows();
                    }
                })
                .show();
    }

    private void showAddEpgDialog() {
        List<String> urls = epgStore.getEpgUrls();
        String cur = urls.isEmpty() ? EpgStore.DEFAULT_INDIA_EPG_URL : android.text.TextUtils.join("\n", urls);
        final EditText et = new EditText(this);
        et.setText(cur);
        et.setHint(EpgStore.DEFAULT_INDIA_EPG_URL);
        et.setTextColor(UiHelper.TEXT_PRIMARY);
        et.setHintTextColor(UiHelper.TEXT_SECONDARY);
        et.setMinLines(2);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 8), UiHelper.dp(this, 16), 0);
        wrap.addView(et, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Add EPG (XMLTV) Source")
                .setMessage("Enter XMLTV (.xml or .xml.gz) URL(s), one per line. Pre-filled with India EPG from GitHub:")
                .setView(wrap)
                .setPositiveButton("Save & Sync EPG", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        String raw = et.getText() != null ? et.getText().toString().trim() : "";
                        List<String> list = new ArrayList<>();
                        for (String line : raw.split("\n")) {
                            String t = line.trim();
                            if (!t.isEmpty()) list.add(t);
                        }
                        if (list.isEmpty()) {
                            list.add(EpgStore.DEFAULT_INDIA_EPG_URL);
                        }
                        epgStore.saveEpgUrls(list);
                        epgSyncing = true;
                        rebuildSubHeader();
                        Toast.makeText(MainActivity.this, "Syncing XMLTV TV Guide…", Toast.LENGTH_SHORT).show();
                        bgExecutor.execute(new Runnable() {
                            @Override public void run() {
                                final int count = epgStore.syncEpgFromSources(
                                        iptvStore.getChannelsOrdered("All", "", false));
                                mainHandler.post(new Runnable() {
                                    @Override public void run() {
                                        epgSyncing = false;
                                        if (isFinishing() || isDestroyed()) return;
                                        rebuildSubHeader();
                                        rebuildVisibleRows();
                                        Toast.makeText(MainActivity.this,
                                                count > 0 ? "Loaded " + count + " TV Guide programmes"
                                                        : "Could not load XMLTV EPG",
                                                Toast.LENGTH_LONG).show();
                                    }
                                });
                            }
                        });
                    }
                })
                .setNeutralButton("Clear EPG", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        epgStore.clearEpg();
                        rebuildSubHeader();
                        rebuildVisibleRows();
                        Toast.makeText(MainActivity.this, "EPG cleared", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showRadioCountryPickerDialog() {
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 14);
        box.setPadding(pad, pad, pad, pad);
        box.setBackgroundColor(UiHelper.BG_CARD);

        final EditText filterEt = new EditText(this);
        filterEt.setHint("Search country (e.g. United States, Japan, UK, India)…");
        filterEt.setHintTextColor(UiHelper.TEXT_SECONDARY);
        filterEt.setTextColor(UiHelper.TEXT_PRIMARY);
        filterEt.setTextSize(13.5f);
        filterEt.setSingleLine(true);
        filterEt.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 8), UiHelper.dp(this, 10), UiHelper.dp(this, 8));
        filterEt.setBackground(UiHelper.borderedRectPx(this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 10));
        box.addView(filterEt);

        final ListView countryLv = new ListView(this);
        countryLv.setDividerHeight(1);
        LinearLayout.LayoutParams lvLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 320));
        lvLp.topMargin = UiHelper.dp(this, 10);
        countryLv.setLayoutParams(lvLp);
        box.addView(countryLv);

        final List<RadioStore.CountryOption> allCountries = new ArrayList<>();
        final List<RadioStore.CountryOption> shownCountries = new ArrayList<>();
        final RadioStore.CountryOption globalOpt = new RadioStore.CountryOption();
        globalOpt.code = "";
        globalOpt.name = "🌍 Global (All Countries)";
        globalOpt.stationCount = 0;
        allCountries.add(globalOpt);
        shownCountries.add(globalOpt);

        final android.widget.BaseAdapter countryAdapter = new android.widget.BaseAdapter() {
            @Override public int getCount() { return shownCountries.size(); }
            @Override public Object getItem(int pos) { return shownCountries.get(pos); }
            @Override public long getItemId(int pos) { return pos; }
            @Override public View getView(int pos, View convertView, ViewGroup parent) {
                TextView tv = (convertView instanceof TextView) ? (TextView) convertView : new TextView(MainActivity.this);
                RadioStore.CountryOption opt = shownCountries.get(pos);
                String label = opt.code.isEmpty() ? opt.name : (opt.name + " (" + opt.code + ")");
                if (opt.stationCount > 0) label += "  •  " + opt.stationCount + " stations";
                tv.setText(label);
                tv.setTextSize(13.5f);
                boolean active = opt.code.equalsIgnoreCase(radioCountryCode);
                tv.setTextColor(active ? UiHelper.ACCENT : UiHelper.TEXT_PRIMARY);
                tv.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
                tv.setPadding(UiHelper.dp(MainActivity.this, 8), UiHelper.dp(MainActivity.this, 11),
                        UiHelper.dp(MainActivity.this, 8), UiHelper.dp(MainActivity.this, 11));
                return tv;
            }
        };
        countryLv.setAdapter(countryAdapter);

        final Runnable applyFilter = new Runnable() {
            @Override public void run() {
                String q = filterEt.getText() != null ? filterEt.getText().toString().trim().toLowerCase(java.util.Locale.US) : "";
                shownCountries.clear();
                for (RadioStore.CountryOption c : allCountries) {
                    if (q.isEmpty() || c.name.toLowerCase(java.util.Locale.US).contains(q)
                            || c.code.toLowerCase(java.util.Locale.US).contains(q)) {
                        shownCountries.add(c);
                    }
                }
                countryAdapter.notifyDataSetChanged();
            }
        };
        filterEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { applyFilter.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("🌍 Select Radio Country")
                .setView(box)
                .setNegativeButton("Close", null)
                .create();

        countryLv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= shownCountries.size()) return;
                RadioStore.CountryOption picked = shownCountries.get(position);
                if (picked.code.isEmpty()) {
                    radioCountryCode = "";
                    radioCountryName = "World";
                    radioCategory = "Top Global";
                } else {
                    radioCountryCode = picked.code;
                    radioCountryName = picked.name;
                    radioCategory = "Country";
                }
                dlg.dismiss();
                rebuildSubHeader();
                loadRadioStationsAsync();
            }
        });
        dlg.show();

        bgExecutor.execute(new Runnable() {
            @Override public void run() {
                final List<RadioStore.CountryOption> fetched = radioStore.fetchCountries();
                mainHandler.post(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed() || !dlg.isShowing()) return;
                        allCountries.clear();
                        allCountries.add(globalOpt);
                        allCountries.addAll(fetched);
                        applyFilter.run();
                    }
                });
            }
        });
    }

    private void loadRadioStationsAsync() {
        final int token = ++radioSearchToken;
        final String cat = radioCategory;
        final String cc = radioCountryCode;
        final String q = searchQuery;
        radioLastFetchedKey = cat + "|" + cc + "|" + q;
        radioLoading = true;
        netExecutor.execute(new Runnable() {
            @Override public void run() {
                List<RadioStore.Station> loaded;
                String nextCat = cat;
                String detectedCc = "";
                String detectedCn = "";
                String fallbackMsg = "";

                if ("★ Saved".equals(cat)) {
                    loaded = radioStore.getFavouriteStations();
                } else if ("📍 Local".equals(cat)) {
                    if (settings != null && !settings.isRadioLocalFilterEnabled()) {
                        nextCat = "Top Global";
                        fallbackMsg = "Local filter OFF — showing Global";
                        loaded = radioStore.fetchStations("Top Global", "", q);
                    } else {
                        RadioStore.LocalCountryResult loc = radioStore.detectLocalCountry(MainActivity.this);
                        if (loc != null && loc.code != null && !loc.code.isEmpty()) {
                            detectedCc = loc.code;
                            detectedCn = loc.name;
                            loaded = radioStore.fetchStations("Country", loc.code, q);
                            if (loaded.isEmpty()) {
                                nextCat = "Top Global";
                                fallbackMsg = "No local stations in " + loc.name + " — showing Global";
                                loaded = radioStore.fetchStations("Top Global", "", q);
                            }
                        } else {
                            nextCat = "Top Global";
                            fallbackMsg = "Location unavailable — showing Global";
                            loaded = radioStore.fetchStations("Top Global", "", q);
                        }
                    }
                } else {
                    loaded = radioStore.fetchStations(cat, cc, q);
                }

                final List<RadioStore.Station> finalLoaded = loaded;
                final String finalCat = nextCat;
                final String finalCc = detectedCc;
                final String finalCn = detectedCn;
                final String finalFallback = fallbackMsg;
                mainHandler.post(new Runnable() {
                    @Override public void run() {
                        if (token != radioSearchToken) return;
                        radioLoading = false;
                        if (isFinishing() || isDestroyed()) return;
                        if (!finalCc.isEmpty()) {
                            radioCountryCode = finalCc;
                            radioCountryName = !finalCn.isEmpty() ? finalCn : finalCc;
                            if (settings != null) settings.saveLastRadioCountry(radioCountryCode, radioCountryName);
                        }
                        if (!finalCat.equals(radioCategory)) {
                            radioCategory = finalCat;
                        }
                        radioFallbackNote = finalFallback;
                        if (!finalFallback.isEmpty() && activeTab == TAB_RADIO) {
                            Toast.makeText(MainActivity.this, finalFallback, Toast.LENGTH_SHORT).show();
                        }
                        radioStations.clear();
                        radioStations.addAll(finalLoaded);
                        if (activeTab == TAB_RADIO) {
                            rebuildSubHeader();
                            rebuildVisibleRows();
                        }
                    }
                });
            }
        });
    }

    @Override
    public void onBackPressed() {
        if (multiSelectMode) {
            exitMultiSelectMode();
        } else if (activeTab == TAB_FOLDERS && settings.isFolderHierarchyEnabled()
                && currentTreeFolder != null && currentTreeFolder != rootFolderNode) {
            currentTreeFolder = (currentTreeFolder.parent != null) ? currentTreeFolder.parent : rootFolderNode;
            if (listView != null) listView.setSelection(0);
            rebuildSubHeader();
            rebuildVisibleRows();
        } else if (activeTab == TAB_FOLDERS && openedFolder != null) {
            openedFolder = null;
            rebuildSubHeader();
            rebuildVisibleRows();
        } else if (activeTab == TAB_MUSIC && openedMusicFolder != null) {
            openedMusicFolder = null;
            rebuildSubHeader();
            rebuildVisibleRows();
        } else if (activeTab == TAB_PLAYLISTS && openedPlaylist != null) {
            openedPlaylist = null;
            privateUnlocked = false;
            rebuildSubHeader();
            rebuildVisibleRows();
        } else if (activeTab == TAB_IPTV && (!"All".equalsIgnoreCase(iptvCategoryFilter) || iptvFavOnly || iptvViewMode == 1)) {
            iptvCategoryFilter = "All";
            iptvFavOnly = false;
            iptvViewMode = 0;
            rebuildSubHeader();
            rebuildVisibleRows();
        } else if (!tabHistory.isEmpty()) {
            int prevTab = -1;
            while (!tabHistory.isEmpty()) {
                int candidate = tabHistory.remove(tabHistory.size() - 1);
                if (visibleNavTabs.contains(candidate)) {
                    prevTab = candidate;
                    break;
                }
            }
            if (prevTab >= 0) switchTabInternal(prevTab, false);
            else if (!visibleNavTabs.isEmpty()) switchTabInternal(visibleNavTabs.get(0), false);
        } else if (!visibleNavTabs.isEmpty() && activeTab != visibleNavTabs.get(0)) {
            switchTabInternal(visibleNavTabs.get(0), false);
        } else {
            long now = System.currentTimeMillis();
            if (now - lastBackExitTapMs < 2000L) {
                super.onBackPressed();
            } else {
                lastBackExitTapMs = now;
                Toast.makeText(this, "Press Back again to exit iPlay", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        stopVideoPreview("config-change");
        applyResponsiveChrome();
        refreshViewModeButton();
        rebuildSubHeader();
        rebuildVisibleRows();
        AppLang.applyToViewTree(this, searchControlRow);
        AppLang.applyToViewTree(this, multiSelectBar);
    }

    @Override
    protected void onDestroy() {
        stopVideoPreview("destroy");
        metaRefreshScheduled = false;
        mainHandler.removeCallbacksAndMessages(null);
        bgExecutor.shutdownNow();
        netExecutor.shutdownNow();
        if (isFinishing()) {
            PrivateVaultStore.wipePlaybackCache(this);
            if (settings != null && settings.isAutoClearCacheOnExit()) {
                try {
                    deleteDirContents(getCacheDir());
                    deleteDirContents(getExternalCacheDir());
                } catch (Throwable ignored) {}
            } else {
                IptvLogoLoader.enforceDiskCacheLimit(this);
            }
        }
        super.onDestroy();
    }

    private static void deleteDirContents(java.io.File dir) {
        if (dir == null || !dir.exists()) return;
        java.io.File[] files = dir.listFiles();
        if (files == null) return;
        for (java.io.File f : files) {
            if (f.getName().startsWith("asset_") || "vault_play".equals(f.getName())) continue;
            if (f.isDirectory()) {
                deleteDirContents(f);
            }
            try { f.delete(); } catch (Throwable ignored) {}
        }
    }
}
