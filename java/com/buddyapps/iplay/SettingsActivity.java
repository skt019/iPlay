package com.buddyapps.iplay;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Full settings screen for Video Player, Music/Audio Player, Dolby Atmos,
 * Gestures, and App Theme customization.
 */
public class SettingsActivity extends Activity {
    private static final int REQ_DELETE_MEDIA = 3101;
    private static final int REQ_IMPORT_M3U = 3102;
    public static final String EXTRA_OPEN_CATEGORY = "open_category";
    public static final int CAT_HOME = 0;
    private static final int CAT_SOUND_LAB = 1;
    private static final int CAT_UI_THEMES = 2;
    private static final int CAT_VIDEO = 3;
    private static final int CAT_GESTURES = 4;
    private static final int CAT_LIBRARY = 5;
    private static final int CAT_STORAGE_BATTERY = 6;
    public static final int CAT_IPTV = 7;
    private static final int CAT_UPDATES = 8;
    public static final int CAT_PLAYBACK_CACHE = 9;
    public static final int CAT_MUSIC_SHARE = 10;

    private SettingsStore settings;
    private DolbyAudioEngine atmosEngine;
    private IptvStore iptvStore;
    private LinearLayout rootLayout;
    private ScrollView mainScroll;
    private LinearLayout contentList;
    private TextView titleTv;
    private int currentCategory = CAT_HOME;
    private final List<VideoItem> pendingDeleteItems = new ArrayList<>();
    private Runnable pendingDeleteUiRefresh = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new SettingsStore(this);
        AppLang.applyLocale(this);
        atmosEngine = new DolbyAudioEngine(this);
        iptvStore = new IptvStore(this);
        int openCat = getIntent() != null ? getIntent().getIntExtra(EXTRA_OPEN_CATEGORY, CAT_HOME) : CAT_HOME;
        if (openCat >= CAT_HOME && openCat <= CAT_MUSIC_SHARE) currentCategory = openCat;
        buildUi();
    }

    @Override
    public void onBackPressed() {
        if (currentCategory != CAT_HOME) {
            openCategory(CAT_HOME);
        } else {
            super.onBackPressed();
        }
    }

    private void openCategory(int cat) {
        currentCategory = cat;
        populateSettings();
        if (mainScroll != null) mainScroll.scrollTo(0, 0);
    }

    private String getCategoryTitle(int cat) {
        switch (cat) {
            case CAT_SOUND_LAB: return "Sound Lab";
            case CAT_UI_THEMES: return "UI & Themes";
            case CAT_VIDEO: return "Video Playback";
            case CAT_GESTURES: return "Gestures & Controls";
            case CAT_LIBRARY: return "Library";
            case CAT_STORAGE_BATTERY: return "Storage & Battery";
            case CAT_IPTV: return "Live IPTV (M3U)";
            case CAT_UPDATES: return "App Updates (GitHub)";
            case CAT_PLAYBACK_CACHE: return "Playback & Cache Settings";
            case CAT_MUSIC_SHARE: return "Music Share (Party Sync)";
            default: return "iPlay Settings";
        }
    }

    private void buildUi() {
        UiHelper.applyTheme(this);
        if (getWindow() != null && getWindow().getDecorView() != null) {
            getWindow().getDecorView().setBackgroundColor(UiHelper.BG_DARK);
        }

        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        UiHelper.applyRootBackdrop(rootLayout, this);

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        UiHelper.applyGlassDock(topBar, this, false);
        topBar.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 36),
                UiHelper.dp(this, 16), UiHelper.dp(this, 12));

        TextView backBtn = new TextView(this);
        backBtn.setText("←");
        backBtn.setTextSize(18);
        backBtn.setTypeface(null, Typeface.BOLD);
        backBtn.setTextColor(UiHelper.TEXT_PRIMARY);
        backBtn.setGravity(Gravity.CENTER);
        backBtn.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 18));
        backBtn.setElevation(UiHelper.dp(this, 2));
        LinearLayout.LayoutParams bbLp = new LinearLayout.LayoutParams(
                UiHelper.dp(this, 34), UiHelper.dp(this, 34));
        bbLp.rightMargin = UiHelper.dp(this, 10);
        backBtn.setLayoutParams(bbLp);
        backBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (currentCategory != CAT_HOME) {
                    openCategory(CAT_HOME);
                } else {
                    finish();
                }
            }
        });
        topBar.addView(backBtn);

        android.widget.ImageView setLogoIv = UiHelper.makeAppLogoView(this, 28);
        LinearLayout.LayoutParams slLp = (LinearLayout.LayoutParams) setLogoIv.getLayoutParams();
        slLp.rightMargin = UiHelper.dp(this, 9);
        setLogoIv.setLayoutParams(slLp);
        topBar.addView(setLogoIv);

        titleTv = new TextView(this);
        titleTv.setText(getCategoryTitle(currentCategory));
        titleTv.setTextSize(18.5f);
        titleTv.setTypeface(null, Typeface.BOLD);
        titleTv.setTextColor(UiHelper.TEXT_PRIMARY);
        topBar.addView(titleTv);

        TextView proTag = new TextView(this);
        boolean isTvEdition = UpdateChecker.isTvDevice(this);
        proTag.setText(isTvEdition ? "TV" : "PRO");
        proTag.setTextSize(8.5f);
        proTag.setTypeface(null, Typeface.BOLD);
        proTag.setLetterSpacing(0.08f);
        proTag.setTextColor(isTvEdition ? UiHelper.AMBER : UiHelper.TEXT_PRIMARY);
        proTag.setBackground(UiHelper.borderedRectPx(
                this,
                isTvEdition ? UiHelper.withAlpha(UiHelper.AMBER, 28) : UiHelper.BG_ELEVATED,
                isTvEdition ? UiHelper.withAlpha(UiHelper.AMBER, 95) : UiHelper.BORDER_SUBTLE,
                1, 6));
        proTag.setPadding(UiHelper.dp(this, 6), UiHelper.dp(this, 1), UiHelper.dp(this, 6), UiHelper.dp(this, 1));
        LinearLayout.LayoutParams ptLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ptLp.leftMargin = UiHelper.dp(this, 7);
        proTag.setLayoutParams(ptLp);
        topBar.addView(proTag);

        rootLayout.addView(topBar);
        rootLayout.addView(UiHelper.makeDivider(this));

        mainScroll = new ScrollView(this);
        mainScroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        contentList = new LinearLayout(this);
        contentList.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 14);
        contentList.setPadding(pad, pad, pad, UiHelper.dp(this, 28));
        mainScroll.addView(contentList);
        rootLayout.addView(mainScroll);

        UiHelper.applySystemBarInsets(rootLayout, topBar, contentList);
        populateSettings();
        setContentView(rootLayout);
        UiHelper.enableFullDisplayWindow(this);
        rootLayout.requestApplyInsets();
    }

    private void addCategoryHubCard(final int catId, String emoji, String title, String summary, String c1, String c2) {
        LinearLayout card = makeRowCard();
        int padV = UiHelper.dp(this, 12);
        int padH = UiHelper.dp(this, 13);
        card.setPadding(padH, padV, padH, padV);
        card.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_CARD, UiHelper.BORDER_SUBTLE, 1, 14));
        card.setElevation(0f);

        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                UiHelper.dp(this, 40), UiHelper.dp(this, 40));
        bLp.rightMargin = UiHelper.dp(this, 13);
        int tint = Color.parseColor(c1);
        TextView badge = new TextView(this);
        badge.setText(emoji);
        badge.setTextSize(17);
        badge.setTextColor(UiHelper.TEXT_PRIMARY);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(UiHelper.borderedRectPx(
                this,
                UiHelper.blendColor(UiHelper.BG_ELEVATED, tint, UiHelper.isLightTheme(this) ? 0.10f : 0.16f),
                UiHelper.withAlpha(tint, 70), 1, 12));
        badge.setLayoutParams(bLp);
        card.addView(badge);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tTv = new TextView(this);
        tTv.setText(AppLang.tr(this, title));
        tTv.setTextColor(UiHelper.TEXT_PRIMARY);
        tTv.setTextSize(13.5f);
        tTv.setTypeface(null, Typeface.BOLD);
        col.addView(tTv);

        TextView sTv = new TextView(this);
        sTv.setText(AppLang.tr(this, summary));
        sTv.setTextColor(UiHelper.TEXT_SECONDARY);
        sTv.setTextSize(11.2f);
        sTv.setMaxLines(2);
        sTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = UiHelper.dp(this, 2);
        sTv.setLayoutParams(sLp);
        col.addView(sTv);
        card.addView(col);

        TextView arrow = new TextView(this);
        arrow.setText("›");
        arrow.setTextColor(UiHelper.TEXT_SECONDARY);
        arrow.setTextSize(20);
        arrow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                UiHelper.dp(this, 22), UiHelper.dp(this, 26));
        aLp.leftMargin = UiHelper.dp(this, 8);
        arrow.setLayoutParams(aLp);
        card.addView(arrow);

        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openCategory(catId); }
        });
        UiHelper.attachTvFocusHighlight(card, 14);
        contentList.addView(card);
    }

    private void populateSettings() {
        contentList.removeAllViews();
        if (titleTv != null) titleTv.setText(AppLang.tr(this, getCategoryTitle(currentCategory)));

        if (currentCategory == CAT_HOME) {
            final String[] aspectLabels = {"Fit (bars)", "Stretch", "16:9", "4:3", "Fill Screen (crop)"};
            int curAspect = Math.max(0, Math.min(aspectLabels.length - 1, settings.getDefaultAspect()));
            String soundSummary = (atmosEngine.isAtmosEnabled()
                    ? atmosEngine.getSoundEngine() + " ON (" + atmosEngine.getSelectedEngineMode(atmosEngine.getSoundEngine()) + ")"
                    : "Sound Lab Bypass") + " • 7 Spatial Engines • 7.1";
            String uiSummary = settings.getTheme() + " • " + SettingsStore.TIMELINE_STYLES[settings.getTimelineStyle()]
                    + " • Visualizer Style " + (settings.getMusicVisStyle() + 1);
            String videoSummary = settings.getRotateMode() + " • " + aspectLabels[curAspect]
                    + " • " + settings.getDefaultSpeed() + "x • Enhance: " + settings.getVideoEnhancePreset();
            String gestSummary = (settings.isSwipeGestures() ? "Side Edges ON" : "Swipe OFF")
                    + " • " + settings.getSeekStepSec() + "s Skip • 2x Hold • Pinch";
            String libSummary = "Stats • Rescan Folders • PIN Vault • "
                    + (settings.isShowShortClips() ? "Shorts Shown" : "Shorts Hidden");
            String storSummary = (settings.isZeroBackgroundBattery() ? "0% Battery Mode ON" : "BG Audio Active")
                    + " • Cache " + formatCacheSize() + " • Delete Manager";
            String curIptvUrl = iptvStore.getPrimaryUrl();
            String iptvSummary = iptvStore.getTotalChannelCount() + " Channels • "
                    + (curIptvUrl.isEmpty() ? "Custom URL" : "India & M3U Sources");
            String updSummary = "Installed v" + UpdateChecker.getInstalledVersionName(this)
                    + " • " + (settings.isAutoUpdateEnabled() ? "Auto Check ON" : "Manual Check") + " • What's New";

            // Clean top: straight to the setting groups (no Control Center banner on open)
            addSectionHeader("Media & Audio");
            addCategoryHubCard(CAT_SOUND_LAB, "🎛", "SOUND LAB", soundSummary, "#06B6D4", "#6366F1");
            String shareSummary = (settings.isMusicShareEnabled() ? "Icon ON" : "Icon OFF")
                    + " • " + (settings.isMusicShareAutoStart() ? "Auto-Sync ON" : "Manual Start")
                    + " • Up to 20 Speakers";
            addCategoryHubCard(CAT_MUSIC_SHARE, "👥", "MUSIC SHARE (PARTY SYNC)", shareSummary, "#06B6D4", "#10B981");
            addCategoryHubCard(CAT_UI_THEMES, "🎨", "UI & THEMES", uiSummary, "#F59E0B", "#EC4899");
            addCategoryHubCard(CAT_VIDEO, "🎬", "VIDEO PLAYBACK", videoSummary, "#0EA5E9", "#3B82F6");
            addCategoryHubCard(CAT_GESTURES, "👆", "GESTURES & CONTROLS", gestSummary, "#8B5CF6", "#D946EF");

            addSectionHeader("Live TV & Streaming");
            addCategoryHubCard(CAT_IPTV, "📺", "LIVE IPTV (INDIA & CUSTOM M3U)", iptvSummary, "#E11D48", "#F97316");
            addCategoryHubCard(CAT_PLAYBACK_CACHE, "⚡", "PLAYBACK & CACHE SETTINGS",
                    "Buffer: " + (settings.getStreamBufferMs() / 1000) + "s • Limit: " + settings.getDiskCacheLimitMb() + " MB • Fast Zap",
                    "#00E5FF", "#8A2BE2");

            addSectionHeader("Library & System");
            addCategoryHubCard(CAT_LIBRARY, "📚", "LIBRARY", libSummary, "#10B981", "#059669");
            addCategoryHubCard(CAT_STORAGE_BATTERY, "🔋", "STORAGE & BATTERY", storSummary, "#22C55E", "#0D9488");

            addSectionHeader("Preferences & Updates");
            addActionRow("🌐 App Language",
                    "Current: " + settings.getAppLanguageLabel(),
                    new Runnable() {
                        @Override public void run() { showAppLanguageDialog(); }
                    });
            addCategoryHubCard(CAT_UPDATES, "🚀", "APP UPDATES (GITHUB)", updSummary, "#38BDF8", "#10B981");

            addFooter();
            return;
        }

        if (currentCategory == CAT_SOUND_LAB) {
            addSectionHeader("Sound Lab — 7 Spatial Audio Engines");
            addSoundLabEngineCardsGrid();

            addSectionHeader("Active Studio & Surround");
            addActionRow("⚡ Customize Active: " + atmosEngine.getShortEngineBadge(),
                    atmosEngine.getSystemSpatialStatus() + " • Mode: "
                            + atmosEngine.getSelectedEngineMode(atmosEngine.getSoundEngine()),
                    new Runnable() {
                        @Override public void run() {
                            DolbyDialogHelper.showEngineStudioDialog(
                                    SettingsActivity.this, atmosEngine, atmosEngine.getSoundEngine(), 0, new Runnable() {
                                        @Override public void run() { populateSettings(); }
                                    }, false);
                        }
                    });
            addSwitchRow("8D Auto-Orbit Surround Panning",
                    "Continuously rotates spatial vocals & music 360° around headphones",
                    settings.isSpatial8dEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) {
                            settings.setSpatial8dEnabled(on);
                            MusicPlaybackService svc = MusicPlaybackService.getInstance();
                            if (svc != null) svc.setSpatial8dEnabled(on);
                        }
                    });
            addSwitchRow("Smooth Music Fade & Crossfade",
                    "Gentle acoustic fade-in / transition when tracks start or switch",
                    settings.isSmoothFadeEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setSmoothFadeEnabled(on); }
                    });
            addSwitchRow("7.1 Virtual Surround Soundstage",
                    "Enable 7.1 channel wide spatial audio processing",
                    atmosEngine.isAtmos71Enabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { atmosEngine.setAtmos71Enabled(on); }
                    });
            addActionRow("7.1 Speaker Setup",
                    atmosEngine.getSpeakerSummary() + " • Configure FL/FR/C/LFE/SL/SR/RL/RR",
                    new Runnable() {
                        @Override public void run() {
                            DolbyDialogHelper.showSpeakerSetupDialog(
                                    SettingsActivity.this, atmosEngine, new Runnable() {
                                        @Override public void run() { populateSettings(); }
                                    });
                        }
                    });
            addChoiceRow("7.1 Virtual Effect Mode",
                    DolbyAudioEngine.VIRTUAL_MODES[atmosEngine.getVirtualModeIndex()],
                    DolbyAudioEngine.VIRTUAL_MODES, new ChoiceCb() {
                        @Override public void onPicked(int idx, String val) { atmosEngine.setVirtualModeIndex(idx); }
                    });
            addSwitchRow("Digital Studio Mastering (MBC)",
                    "3-band dynamic range enhancer & anti-distortion limiter",
                    atmosEngine.isStudioMbcEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { atmosEngine.setStudioMbcEnabled(on); }
                    });
            addSwitchRow("Bluetooth 3D Binaural Tuning",
                    "Auto-engage Binaural 3D surround & acoustic boost on Bluetooth audio",
                    atmosEngine.isBluetoothAtmosBoostEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { atmosEngine.setBluetoothAtmosBoostEnabled(on); }
                    });

            addSectionHeader("Audio Playback & Headphones");
            addSwitchRow("Auto-Pause on Bluetooth Disconnect",
                    "Automatically pause music/video if Bluetooth headphones disconnect",
                    settings.isPauseOnBluetoothDisconnect(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setPauseOnBluetoothDisconnect(on); }
                    });
            addChoiceRow("Preferred Audio Track Language", settings.getPreferredAudioLang(),
                    SettingsStore.AUDIO_LANGS, new ChoiceCb() {
                        @Override public void onPicked(int idx, String val) { settings.setPreferredAudioLang(val); }
                    });
            addSwitchRow("Background Music Playback",
                    "Keep music playing when exiting or minimizing the app (with notification controls)",
                    settings.isBackgroundAudio(), new SwitchCb() {
                        @Override public void onToggle(boolean on) {
                            boolean wasZero = settings.isZeroBackgroundBattery();
                            settings.setBackgroundAudio(on);
                            MusicPlaybackService.syncBackgroundPlaySetting(SettingsActivity.this);
                            if (on && wasZero) {
                                Toast.makeText(SettingsActivity.this,
                                        "Zero Background Battery Saver turned off for background audio",
                                        Toast.LENGTH_SHORT).show();
                                populateSettings();
                            }
                        }
                    });
            addChoiceRow("Repeat Mode", settings.getRepeatMode(), SettingsStore.REPEAT_MODES, new ChoiceCb() {
                @Override public void onPicked(int idx, String val) { settings.setRepeatMode(val); }
            });
            addSwitchRow("Shuffle Queue",
                    "Play music and playlists in shuffled order",
                    settings.isShuffle(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setShuffle(on); }
                    });
        } else if (currentCategory == CAT_MUSIC_SHARE) {
            addSectionHeader("Offline Music Share (Up to 20 Speakers)");
            addSwitchRow("Show Music Share Icon in Music",
                    "Display the two-people sync icon in the Music tab & Music Player top bar only",
                    settings.isMusicShareEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setMusicShareEnabled(on); }
                    });
            addSwitchRow("Auto-Sync When Music Plays",
                    "Automatically start Party Host and sync any local song played in iPlay to connected speakers",
                    settings.isMusicShareAutoStart(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setMusicShareAutoStart(on); }
                    });
            addSwitchRow("Keep Speaker Playing When Locked",
                    "Hold Wi-Fi & CPU wake locks so receiver phones keep playing with screen off or locked",
                    settings.isMusicShareBgSpeaker(), new SwitchCb() {
                        @Override public void onToggle(boolean on) {
                            settings.setMusicShareBgSpeaker(on);
                            com.buddyapps.iplay.sync.PartySyncService.updateNotification(SettingsActivity.this);
                        }
                    });
            addChoiceRow("Speaker Sync Buffer Profile",
                    SettingsStore.SYNC_BUFFER_MODES[settings.getMusicShareBufferMode()],
                    SettingsStore.SYNC_BUFFER_MODES, new ChoiceCb() {
                        @Override public void onPicked(int idx, String val) {
                            settings.setMusicShareBufferMode(idx);
                        }
                    });
            addActionRow("Party Device Name",
                    "Shown to friends: " + com.buddyapps.iplay.sync.NetUtil.getDeviceName(SettingsActivity.this),
                    new Runnable() {
                        @Override public void run() {
                            final android.widget.EditText et = new android.widget.EditText(SettingsActivity.this);
                            et.setText(com.buddyapps.iplay.sync.NetUtil.getDeviceName(SettingsActivity.this));
                            et.setSingleLine(true);
                            new android.app.AlertDialog.Builder(SettingsActivity.this)
                                    .setTitle("Party Device Name")
                                    .setView(et)
                                    .setPositiveButton("Save", (d, w) -> {
                                        String n = et.getText().toString().trim();
                                        if (!n.isEmpty()) {
                                            com.buddyapps.iplay.sync.PartySyncController.get(SettingsActivity.this).updateHostName(n);
                                            populateSettings();
                                        }
                                    })
                                    .setNegativeButton("Cancel", null)
                                    .show();
                        }
                    });
            addActionRow("Open Music Share Hub",
                    "Host a party (up to 20 speakers), join a speaker, Live Mic & browser link",
                    new Runnable() {
                        @Override public void run() {
                            startActivity(new Intent(SettingsActivity.this, com.buddyapps.iplay.sync.PartySyncActivity.class));
                        }
                    });
        } else if (currentCategory == CAT_UI_THEMES) {
            addSectionHeader("Language & Appearance");
            addActionRow("🌐 App Language",
                    "Current: " + settings.getAppLanguageLabel(),
                    new Runnable() {
                        @Override public void run() { showAppLanguageDialog(); }
                    });
            addSectionHeader("Themes & Player Appearance");
            addActionRow("🎨 App Theme Studio",
                    "Current: " + settings.getTheme() + " • Visual wireframe theme cards (" + SettingsStore.THEMES.length + " themes)",
                    new Runnable() {
                        @Override public void run() { showThemeStudioDialog(); }
                    });
            addSwitchRow("Translucent Glass Queue Overlay",
                    "Subtle dark translucent glass styling for Up Next / Playlist queue (solid fallback when off)",
                    settings.isGlassQueueEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setGlassQueueEnabled(on); }
                    });
            addSwitchRow("Dynamic Cover Art Theme & Blur",
                    "Blur track artwork backdrop and tint player buttons from cover colors (theme fallback when missing)",
                    settings.isDynamicArtThemeEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setDynamicArtThemeEnabled(on); }
                    });
            addSwitchRow("Blurred Artwork Backdrop",
                    "Seamless soft-blurred cover art behind Portrait & Landscape audio player (disable for low-end devices)",
                    settings.isBlurredAudioBackdropEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setBlurredAudioBackdropEnabled(on); }
                    });
            addSwitchRow("3-Deck CoverFlow Artwork",
                    "Optional 3-card CoverFlow carousel with rounded corners and center reflection in Music Player",
                    settings.isCoverFlowEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setCoverFlowEnabled(on); }
                    });
            addSwitchRow("Library Scan Skeleton Cards",
                    "Show pulsing hairline-bordered skeleton cards instead of the centered spinner while scanning large libraries",
                    settings.isScanSkeletonEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setScanSkeletonEnabled(on); }
                    });
            addSwitchRow("Icon-Only Player Controls",
                    "Minimal symbol-only quick controls in video player with long-press tooltips",
                    settings.isIconOnlyControls(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setIconOnlyControls(on); }
                    });
            addSectionHeader("Bottom Navigation");
            addSwitchRow("Show IPTV Tab",
                    "Display IPTV in the bottom navigation bar",
                    settings.isIptvTabVisible(), new SwitchCb() {
                        @Override public void onToggle(boolean on) {
                            settings.setIptvTabVisible(on);
                            if (on && iptvStore != null) {
                                iptvStore.ensureAvailableOnEnableAsync();
                            }
                            populateSettings();
                        }
                    });
            addSwitchRow("Show Radio Tab",
                    "Display Radio in the bottom navigation bar",
                    settings.isRadioTabVisible(), new SwitchCb() {
                        @Override public void onToggle(boolean on) {
                            settings.setRadioTabVisible(on);
                            populateSettings();
                        }
                    });
            addActionRow("↕ Customize Bottom Navigation",
                    "Move tabs forward or backward and reset to the default order",
                    new Runnable() {
                        @Override public void run() { showBottomNavigationCustomizer(); }
                    });
            addChoiceRow("Player Timeline Slider",
                    SettingsStore.TIMELINE_STYLES[settings.getTimelineStyle()],
                    SettingsStore.TIMELINE_STYLES, new ChoiceCb() {
                        @Override public void onPicked(int idx, String val) { settings.setTimelineStyle(idx); }
                    });
            addSwitchRow("Show Clock & Battery in Player",
                    "Display live time and battery percentage inside fullscreen player",
                    settings.isShowClockBattery(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setShowClockBattery(on); }
                    });

            addSectionHeader("9-Mode Music Visualizer & Studio Covers");
            addSwitchRow("Music Visualizer Overlay",
                    "Show live animated visualizer effects over album artwork",
                    settings.isMusicVisualizerOverlayEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setMusicVisualizerOverlayEnabled(on); }
                    });
            final String[] visModes = {
                    "7.1 Orbit Stage", "Neon Spectrum Halo", "Pulse Rings", "Vinyl Turntable",
                    "Aurora Mirror Bars", "Atmos Galaxy Burst", "Cyber Laser Crown", "Waveform Tunnel",
                    "DTS:X Pro Speaker Dome"
            };
            addChoiceRow("Music Visualizer Style",
                    visModes[settings.getMusicVisStyle()],
                    visModes, new ChoiceCb() {
                        @Override public void onPicked(int idx, String val) {
                            settings.setMusicVisStyle(idx);
                            if (idx == 8) settings.setMusicVisualizerOverlayEnabled(true);
                        }
                    });
            final String[] visColors = {
                    "Atmos Cyan", "Rainbow Prism", "Sunset Gold", "Emerald Matrix", "Crimson Beat", "Pure Platinum"
            };
            addChoiceRow("Visualizer Color Palette",
                    visColors[settings.getMusicVisColorTheme()],
                    visColors, new ChoiceCb() {
                        @Override public void onPicked(int idx, String val) { settings.setMusicVisColorTheme(idx); }
                    });
            final String[] coverLabels = new String[SettingsStore.STUDIO_COVERS.length];
            for (int i = 0; i < coverLabels.length; i++) {
                coverLabels[i] = "Studio Cover #" + (i + 1) + (i == 0 ? " (Classic Atmos)" : "");
            }
            addChoiceRow("Default Studio Fallback Cover",
                    coverLabels[settings.getStudioCoverIndex()],
                    coverLabels, new ChoiceCb() {
                        @Override public void onPicked(int idx, String val) { settings.setStudioCoverIndex(idx); }
                    });
        } else if (currentCategory == CAT_VIDEO) {
            addSectionHeader("Screen & Picture Enhancement");
            addChoiceRow("Auto-Rotation Mode", settings.getRotateMode(), SettingsStore.ROTATE_MODES, new ChoiceCb() {
                @Override public void onPicked(int idx, String val) { settings.setRotateMode(val); }
            });
            addSwitchRow("Rotate Audio Player Screen",
                    "Keep Music & Radio locked Portrait by default, or allow sensor rotation",
                    settings.isAudioRotateWithSensor(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setAudioRotateWithSensor(on); }
                    });
            addSwitchRow("Auto-Enable Embedded Subtitles",
                    "Keep subtitles active across videos that contain embedded subtitle tracks",
                    settings.isAutoSubtitleEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setAutoSubtitleEnabled(on); }
                    });
            addSwitchRow("Keep Player Controls Visible",
                    "Pin video controls on screen instead of auto-hiding (tap video to toggle manually)",
                    settings.isStickyPlayerControls(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setStickyPlayerControls(on); }
                    });
            final String[] aspectLabels = {"Fit (bars)", "Stretch", "16:9", "4:3", "Fill Screen (crop)"};
            int curAspect = Math.max(0, Math.min(aspectLabels.length - 1, settings.getDefaultAspect()));
            addChoiceRow("Default Aspect Ratio", aspectLabels[curAspect], aspectLabels, new ChoiceCb() {
                @Override public void onPicked(int idx, String val) { settings.setDefaultAspect(idx); }
            });
            addChoiceRow("Video Enhance HD Preset",
                    settings.getVideoEnhancePreset(),
                    SettingsStore.VIDEO_ENHANCE_PRESETS, new ChoiceCb() {
                        @Override public void onPicked(int idx, String val) {
                            settings.setVideoEnhancePreset(val);
                            Toast.makeText(SettingsActivity.this, "Video Preset: " + val, Toast.LENGTH_SHORT).show();
                        }
                    });
            final String[] decoderLabels = {"Auto (Recommended)", "HW (System)", "HW+ (LibVLC HW)", "SW (LibVLC FFmpeg)"};
            int curDec = Math.max(0, Math.min(decoderLabels.length - 1, settings.getDefaultVideoDecoder()));
            addChoiceRow("Default Video Decoder", decoderLabels[curDec], decoderLabels, new ChoiceCb() {
                @Override public void onPicked(int idx, String val) {
                    settings.setDefaultVideoDecoder(idx);
                    Toast.makeText(SettingsActivity.this, "Default Decoder: " + val, Toast.LENGTH_SHORT).show();
                }
            });
            addSwitchRow("Smooth Live Playback", "Bigger buffer, drops late frames instead of freezing",
                    settings.isSmoothPlayback(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setSmoothPlayback(on); }
                    });

            addSectionHeader("Playback Behavior & Resume");
            final String[] speedLabels = {"0.75x", "1.0x", "1.25x", "1.5x", "2.0x"};
            final float[] speedVals = {0.75f, 1.0f, 1.25f, 1.5f, 2.0f};
            addChoiceRow("Default Playback Speed", settings.getDefaultSpeed() + "x", speedLabels, new ChoiceCb() {
                @Override public void onPicked(int idx, String val) { settings.setDefaultSpeed(speedVals[idx]); }
            });
            addSwitchRow("Resume Playback",
                    "Remember last played timestamp for videos automatically",
                    settings.isResumeEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setResumeEnabled(on); }
                    });
            final String[] rewindLabels = {"Exact Position (0 sec)", "Rewind 3 sec", "Rewind 5 sec", "Rewind 8 sec"};
            final int[] rewindVals = {0, 3, 5, 8};
            int curRwIdx = 0;
            for (int i = 0; i < rewindVals.length; i++) {
                if (rewindVals[i] == settings.getAutoRewindOnResumeSec()) { curRwIdx = i; break; }
            }
            addChoiceRow("Smart Rewind on Video Resume",
                    rewindLabels[curRwIdx],
                    rewindLabels, new ChoiceCb() {
                        @Override public void onPicked(int idx, String val) { settings.setAutoRewindOnResumeSec(rewindVals[idx]); }
                    });
            addSwitchRow("Auto-Play Next Video / Song",
                    "Continue automatically to next item in folder or playlist",
                    settings.isAutoPlayNext(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setAutoPlayNext(on); }
                    });
            addSwitchRow("Auto Pop-up Video (PiP)",
                    "Shrink playing video into a floating pop-up window when switching apps",
                    settings.isPipEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setPipEnabled(on); }
                    });
        } else if (currentCategory == CAT_GESTURES) {
            addSectionHeader("Touch & Swipe Gestures");
            addSwitchRow("Swipe Brightness & Volume",
                    "Brightness follows ambient light by default. Swipe the left edge for manual brightness; tap the sun control to resume auto. Swipe right for volume & boost.",
                    settings.isSwipeGestures(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setSwipeGestures(on); }
                    });
            addSwitchRow("Adaptive Auto-Brightness (Video)",
                    "Auto-adjust video brightness from ambient light when a video starts/plays. Manual swipe pauses it until you resume.",
                    settings.isAutoBrightnessEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setAutoBrightnessEnabled(on); }
                    });
            addSwitchRow("Swipe Left/Right in Music",
                    "Swipe horizontally on Music Player screen to switch Next / Previous song",
                    settings.isMusicSwipeTrackEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setMusicSwipeTrackEnabled(on); }
                    });
            addSwitchRow("Music Swipe Up/Down Gestures",
                    "Swipe up on Mini Player to expand, swipe up on Music Player for Queue, and swipe down to minimize",
                    settings.isMusicVerticalGesturesEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setMusicVerticalGesturesEnabled(on); }
                    });
            addSwitchRow("CoverFlow Drag-to-Switch",
                    "Drag horizontally on the 3-deck CoverFlow carousel to preview and switch tracks",
                    settings.isCoverFlowDragEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setCoverFlowDragEnabled(on); }
                    });
            addSwitchRow("Double-Tap to Seek",
                    "Double-tap left or right side of video to skip backward or forward",
                    settings.isDoubleTapSeek(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setDoubleTapSeek(on); }
                    });
            addSwitchRow("Long-Press Hold for 2.0x Speed",
                    "Hold finger on playing video to boost playback temporarily to 2.0x",
                    settings.isHold2xSpeedEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setHold2xSpeedEnabled(on); }
                    });
            addSwitchRow("Pinch-to-Zoom (1x – 3x)",
                    "Pinch with two fingers inside video player to zoom or fill screen",
                    settings.isPinchZoomEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setPinchZoomEnabled(on); }
                    });

            addSectionHeader("Timing & Seek Steps");
            final String[] stepLabels = {"5 seconds", "10 seconds", "15 seconds", "30 seconds"};
            final int[] stepVals = {5, 10, 15, 30};
            addChoiceRow("Seek / Skip Step", settings.getSeekStepSec() + " seconds", stepLabels, new ChoiceCb() {
                @Override public void onPicked(int idx, String val) { settings.setSeekStepSec(stepVals[idx]); }
            });
            final String[] hideLabels = {"2 seconds", "4 seconds", "6 seconds"};
            final int[] hideVals = {2, 4, 6};
            addChoiceRow("Controls Auto-Hide Delay", settings.getControlsHideSec() + " seconds", hideLabels, new ChoiceCb() {
                @Override public void onPicked(int idx, String val) { settings.setControlsHideSec(hideVals[idx]); }
            });
        } else if (currentCategory == CAT_LIBRARY) {
            addSectionHeader("Library Scan & Filters");
            addSwitchRow("Animated Video Thumbnails",
                    "Show top-to-bottom multi-frame thumbnail previews on video cards",
                    settings.isVideoPreviewEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setVideoPreviewEnabled(on); }
                    });
            addSwitchRow("Folder 2×2 Thumbnail Collage",
                    "Show up to 4 cached video & album art previews inside folder cards",
                    settings.isFolderCollageEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setFolderCollageEnabled(on); }
                    });
            final String[] folderSortLabels = {"Latest", "Name A–Z", "Most Items"};
            addChoiceRow("Default Folder Sort Order",
                    folderSortLabels[settings.getDefaultFolderSort()],
                    folderSortLabels, new ChoiceCb() {
                        @Override public void onPicked(int idx, String val) { settings.setDefaultFolderSort(idx); }
                    });
            addSwitchRow("Local Radio Station Detection",
                    "Use country/location lookup for the Local radio chip (falls back to Top Global automatically)",
                    settings.isRadioLocalFilterEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setRadioLocalFilterEnabled(on); }
                    });
            addActionRow("🔄 Rescan Phone Folders",
                    "Scan and index newly downloaded videos, movies, and music files",
                    new Runnable() {
                        @Override public void run() {
                            Toast.makeText(SettingsActivity.this, "Scanning storage…", Toast.LENGTH_SHORT).show();
                            MediaRepository.scanCommonFolders(SettingsActivity.this, new Runnable() {
                                @Override public void run() {
                                    MediaRepository.markLibraryDirty();
                                    runOnUiThread(new Runnable() {
                                        @Override public void run() {
                                            Toast.makeText(SettingsActivity.this, "Media library refreshed", Toast.LENGTH_SHORT).show();
                                        }
                                    });
                                }
                            });
                        }
                    });
            if (Build.VERSION.SDK_INT >= 30) {
                boolean allFiles = MediaRepository.hasAllFilesAccess(this);
                addActionRow("🔓 All-Files Access (.rmvb, .rm, .vob)",
                        allFiles ? "Granted — scanning all storage folders for .rmvb & legacy videos"
                                : "Tap to allow full storage scan so .rmvb & legacy formats appear in browser",
                        new Runnable() {
                            @Override public void run() {
                                try {
                                    startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                            android.net.Uri.parse("package:" + getPackageName())));
                                } catch (Throwable t) {
                                    try {
                                        startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                                    } catch (Throwable ignored) {}
                                }
                            }
                        });
            }
            addActionRow("📊 Library & Audio Overview",
                    "View total Videos, Music, Vault items, IPTV channels & active Sound Lab status",
                    new Runnable() {
                        @Override public void run() { showLibraryOverviewDialog(); }
                    });
            addSwitchRow("Show Short Clips (< 5 sec)",
                    "Include very short status clips and ringtones inside main library tabs",
                    settings.isShowShortClips(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setShowShortClips(on); }
                    });
            int exclCount = settings.getExcludedMusicFolders().size();
            addActionRow("🚫 Exclude Music Folders",
                    exclCount == 0
                            ? "Hide unwanted folders (e.g. Call Recordings, WhatsApp Audio) from Music tab"
                            : exclCount + " folder(s) hidden from Music library • Tap to manage",
                    new Runnable() {
                        @Override public void run() { showExcludeMusicFoldersDialog(); }
                    });
            addSwitchRow("Allow Delete Video & Music",
                    "Show Delete option in video, music, and storage manager menus",
                    settings.isAllowMediaDelete(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setAllowMediaDelete(on); }
                    });
            PrivateVaultStore pv = new PrivateVaultStore(this);
            addActionRow("🔒 Private 4-Digit PIN Vault",
                    (pv.hasPin() ? "PIN Protected" : "No PIN Set") + " (" + pv.getVaultItems().size()
                            + " hidden item(s)) • Open Playlists tab to unlock Vault",
                    new Runnable() {
                        @Override public void run() {
                            Toast.makeText(SettingsActivity.this,
                                    "Open Playlists & Favourites tab → Private Vault", Toast.LENGTH_SHORT).show();
                        }
                    });
        } else if (currentCategory == CAT_STORAGE_BATTERY) {
            addSectionHeader("Power & Battery Protection");
            addSwitchRow("Zero Background Battery Saver",
                    "Stop playback, timers & audio DSP completely in background (0% idle drain)",
                    settings.isZeroBackgroundBattery(), new SwitchCb() {
                        @Override public void onToggle(boolean on) {
                            settings.setZeroBackgroundBattery(on);
                            MusicPlaybackService.syncBackgroundPlaySetting(SettingsActivity.this);
                            if (on) populateSettings();
                        }
                    });
            addSwitchRow("Keep Screen Awake During Music",
                    "Prevent screen timeout while enjoying Music Player Visualizers",
                    settings.isKeepScreenAwakeInMusic(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setKeepScreenAwakeInMusic(on); }
                    });

            addSectionHeader("Startup & Storage Maintenance");
            final String[] startTabs = {
                    "Last opening tab",
                    "Recent", "Folders", "Music", "Playlists & Favourites", "Live IPTV", "Videos", "Radio"
            };
            int savedStart = settings.getDefaultStartupTab();
            int curStart = (savedStart == SettingsStore.STARTUP_TAB_LAST_OPENED)
                    ? 0 : Math.max(1, Math.min(startTabs.length - 1, savedStart + 1));
            addChoiceRow("Default Launch Tab",
                    startTabs[curStart],
                    startTabs, new ChoiceCb() {
                        @Override public void onPicked(int idx, String val) {
                            settings.setDefaultStartupTab(idx == 0 ? SettingsStore.STARTUP_TAB_LAST_OPENED : (idx - 1));
                        }
                    });
            addSwitchRow("Restore Last Folder Path on Launch",
                    "When 'Last opening tab' reopens Folders, jump straight back into your last browsed subfolder (safe fallback if SD card is unmounted)",
                    settings.isRestoreLastFolderOnLaunch(), new SwitchCb() {
                        @Override public void onToggle(boolean on) { settings.setRestoreLastFolderOnLaunch(on); }
                    });
            addActionRow("🗑 Delete Videos or Music",
                    "Browse local videos and music to permanently free up device storage",
                    new Runnable() {
                        @Override public void run() {
                            if (!settings.isAllowMediaDelete()) {
                                Toast.makeText(SettingsActivity.this,
                                        "Enable 'Allow Delete Video & Music' in Library first", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            showDeleteMediaManager();
                        }
                    });
            addActionRow("🧹 Clear App Cache & Temp Thumbnails",
                    "Currently using " + formatCacheSize() + " • Safely clears cached thumbnails & temp files",
                    new Runnable() {
                        @Override public void run() { clearAppCache(); }
                    });
            addActionRow("🕒 Clear Resume History",
                    "Reset saved playback timestamps for all videos",
                    new Runnable() {
                        @Override public void run() {
                            settings.clearSavedPositions();
                            Toast.makeText(SettingsActivity.this, "Resume history cleared", Toast.LENGTH_SHORT).show();
                        }
                    });
        } else if (currentCategory == CAT_IPTV) {
            addSectionHeader("Live IPTV Studio (Sources & M3U)");
            String curIptvUrl = iptvStore.getPrimaryUrl();
            int iptvCount = iptvStore.getTotalChannelCount();
            int srcCount = iptvStore.getSourceUrls().size();
            addActionRow("📂 Import M3U / JSON File",
                    "Pick any local .m3u / .m3u8 / .json file — choose Replace List or Add to Existing",
                    new Runnable() {
                        @Override public void run() { openLocalM3uPicker(); }
                    });
            addActionRow("⚙ Edit / Add IPTV Source URL(s)",
                    srcCount + " source(s) • " + iptvCount + " channels"
                            + (curIptvUrl.isEmpty() ? " • No URL set" : ""),
                    new Runnable() {
                        @Override public void run() { showEditIptvUrlDialog(); }
                    });
            addActionRow("↻ Restore Default Playlist (1,951 Channels)",
                    "Reload the bundled default Indian playlist anytime if you replaced or cleared it",
                    new Runnable() {
                        @Override public void run() {
                            iptvStore.restoreDefaultIndiaSource();
                            populateSettings();
                            Toast.makeText(SettingsActivity.this,
                                    "Restored default playlist (1,951 channels)", Toast.LENGTH_SHORT).show();
                        }
                    });
            addActionRow("＋ Add Custom Channel / Link",
                    "Add a single stream URL (.m3u8 / .m3u / http) with name, group & logo",
                    new Runnable() {
                        @Override public void run() { showAddCustomChannelDialog(); }
                    });
            addActionRow("🌐 Play Stream / IPTV URL Directly",
                    "Enter any HTTP/HTTPS/RTSP/M3U8 video or audio stream link to play",
                    new Runnable() {
                        @Override public void run() { showPlayStreamUrlDialog(); }
                    });
            addSectionHeader("Region & Sync");
            final String[] regionLabels = {"🇮🇳 India Only", "🌍 Global (All Channels)"};
            int curRegIdx = iptvStore.isIndiaMode() ? 0 : 1;
            addChoiceRow("IPTV Region Filter",
                    regionLabels[curRegIdx], regionLabels,
                    new ChoiceCb() {
                        @Override public void onPicked(int idx, String val) {
                            iptvStore.setRegionFilter(idx == 1 ? IptvStore.REGION_GLOBAL : IptvStore.REGION_INDIA);
                            if (idx == 1) {
                                Toast.makeText(SettingsActivity.this,
                                        "Fetching global channels from iptv-org…", Toast.LENGTH_SHORT).show();
                                new Thread(new Runnable() {
                                    @Override public void run() {
                                        final IptvStore.SyncResult res = iptvStore.syncGlobalIndexSync();
                                        runOnUiThread(new Runnable() {
                                            @Override public void run() {
                                                if (isFinishing() || isDestroyed()) return;
                                                populateSettings();
                                                Toast.makeText(SettingsActivity.this, res.message, Toast.LENGTH_LONG).show();
                                            }
                                        });
                                    }
                                }).start();
                            } else {
                                populateSettings();
                            }
                        }
                    });
            addActionRow("⚡ Playback & Cache Settings",
                    "Buffer size (0s / 2s / 5s / 10s), disk cache limit, Clear Cache & EPG",
                    new Runnable() {
                        @Override public void run() { openCategory(CAT_PLAYBACK_CACHE); }
                    });
            addActionRow("↻ Sync / Update IPTV Channels Now",
                    "Fetch latest free-to-air Indian channels & configured custom M3U/JSON URLs",
                    new Runnable() {
                        @Override public void run() { runIptvSyncInSettings(); }
                    });
            addActionRow("✓ Verify Working Streams",
                    "Test cached channels and mark live vs offline streams",
                    new Runnable() {
                        @Override public void run() { runIptvVerifyInSettings(); }
                    });
            addSwitchRow("Show Working Streams Only",
                    "Hide channels marked offline when browsing IPTV",
                    iptvStore.isWorkingOnlyFilter(), new SwitchCb() {
                        @Override public void onToggle(boolean on) {
                            iptvStore.setWorkingOnlyFilter(on);
                        }
                    });
            addSectionHeader("EPG TV Guide (XMLTV)");
            final EpgStore epgStoreSettings = new EpgStore(this);
            addActionRow("📅 Edit EPG XMLTV URL(s)",
                    epgStoreSettings.getEpgUrls().size() + " source(s) • AIO, JioTV & Tata Play XMLTV (.xml.gz)",
                    new Runnable() {
                        @Override public void run() { showEditEpgUrlsDialog(epgStoreSettings); }
                    });
            addActionRow("↻ Sync EPG TV Guide Now",
                    epgStoreSettings.hasProgramsCached()
                            ? "Update live show titles & progress bars from avkb.short.gy / mitthu786"
                            : "Download live Indian TV guide (JioTV & full XMLTV)",
                    new Runnable() {
                        @Override public void run() {
                            Toast.makeText(SettingsActivity.this, "Syncing EPG TV Guide…", Toast.LENGTH_SHORT).show();
                            new Thread(new Runnable() {
                                @Override public void run() {
                                    final int cnt = epgStoreSettings.syncEpgFromSources(
                                            iptvStore.getChannelsOrdered("All", "", false));
                                    runOnUiThread(new Runnable() {
                                        @Override public void run() {
                                            if (isFinishing() || isDestroyed()) return;
                                            populateSettings();
                                            Toast.makeText(SettingsActivity.this,
                                                    cnt > 0 ? ("EPG synced: " + cnt + " programmes")
                                                            : "Could not load EPG right now",
                                                    Toast.LENGTH_LONG).show();
                                        }
                                    });
                                }
                            }).start();
                        }
                    });
            addActionRow("🌐 Open OTT EPG Guide Web",
                    "Browse tsneh-tvepg.vercel.app (XMLTV EPG & resources)",
                    new Runnable() {
                        @Override public void run() {
                            try {
                                startActivity(new Intent(Intent.ACTION_VIEW,
                                        Uri.parse(EpgStore.OTT_EPG_WEB_URL)));
                            } catch (Throwable ignored) {}
                        }
                    });
            addSectionHeader("Defaults & Reset");
            addActionRow("↩ Restore Default Indian Free-to-Air Sources",
                    "Official iptv-org India + Hindi, Tamil, Telugu, Bengali, Marathi, Punjabi, Sports & more",
                    new Runnable() {
                        @Override public void run() {
                            iptvStore.restoreDefaultIndiaSource();
                            runIptvSyncInSettings();
                        }
                    });
            addActionRow("🗑 Delete IPTV URL & Channels",
                    "Remove saved IPTV M3U URL and clear channel list cleanly",
                    new Runnable() {
                        @Override public void run() { confirmDeleteIptvSettings(); }
                    });
        } else if (currentCategory == CAT_PLAYBACK_CACHE) {
            renderPlaybackCacheSettings();
        } else if (currentCategory == CAT_UPDATES) {
            final String editionName = UpdateChecker.getEditionName(this);
            addSectionHeader(editionName + " Updates (GitHub)");
            addSwitchRow("Auto Update Check (" + editionName + ")",
                    "Quietly check skt019/iPlay daily after 24h post-install and auto-match " + editionName + " releases",
                    settings.isAutoUpdateEnabled(), new SwitchCb() {
                        @Override public void onToggle(boolean on) {
                            settings.setAutoUpdateEnabled(on);
                            Toast.makeText(SettingsActivity.this,
                                    on ? "Auto Update Enabled" : "Auto Update Turned Off",
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
            addActionRow("⬆ Check for Updates Now",
                    "Installed: " + editionName + " v" + UpdateChecker.getInstalledVersionName(this)
                            + " • Checks " + editionName + " APK",
                    new Runnable() {
                        @Override public void run() { UpdateChecker.checkForUpdates(SettingsActivity.this, true); }
                    });
            addActionRow("✨ What's New in v" + UpdateChecker.getInstalledVersionName(this),
                    "Read full changelog notes & newly added features for this release",
                    new Runnable() {
                        @Override public void run() { showWhatsNewDialogInSettings(); }
                    });
        }
    }

    private void addFooter() {
        // Compact small-text Developer & Contact Us footer
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fLp.topMargin = UiHelper.dp(this, 18);
        fLp.bottomMargin = UiHelper.dp(this, 8);
        footer.setLayoutParams(fLp);

        LinearLayout devRow = new LinearLayout(this);
        devRow.setOrientation(LinearLayout.HORIZONTAL);
        devRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams drLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        drLp.bottomMargin = UiHelper.dp(this, 4);
        devRow.setLayoutParams(drLp);

        android.widget.ImageView footLogoIv = UiHelper.makeAppLogoView(this, 22);
        LinearLayout.LayoutParams flLp = (LinearLayout.LayoutParams) footLogoIv.getLayoutParams();
        flLp.rightMargin = UiHelper.dp(this, 7);
        footLogoIv.setLayoutParams(flLp);
        devRow.addView(footLogoIv);

        TextView devTv = new TextView(this);
        devTv.setTextSize(10.8f);
        devTv.setTypeface(null, Typeface.BOLD);
        devTv.setTextColor(UiHelper.TEXT_SECONDARY);
        UiHelper.applyDarkRainbowDevText(
                devTv,
                UpdateChecker.getEditionName(this) + " v" + UpdateChecker.getInstalledVersionName(this) + "  •  Developer: Santosh Thakur",
                "Santosh Thakur");
        devRow.addView(devTv);
        footer.addView(devRow);

        TextView contactTv = new TextView(this);
        contactTv.setText("Contact Us: skt019@gmail.com");
        contactTv.setTextSize(10);
        contactTv.setTextColor(UiHelper.ACCENT);
        contactTv.setGravity(Gravity.CENTER);
        contactTv.setPadding(0, UiHelper.dp(this, 2), 0, UiHelper.dp(this, 4));
        contactTv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openContactEmail(); }
        });
        footer.addView(contactTv);
        contentList.addView(footer);
    }

    private String formatCacheSize() {
        long bytes = dirSize(getCacheDir()) + dirSize(getExternalCacheDir());
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
        return String.format(java.util.Locale.US, "%.1f MB", bytes / (1024f * 1024f));
    }

    private long dirSize(java.io.File dir) {
        if (dir == null || !dir.exists()) return 0L;
        long sum = 0L;
        java.io.File[] files = dir.listFiles();
        if (files != null) {
            for (java.io.File f : files) {
                sum += f.isDirectory() ? dirSize(f) : f.length();
            }
        }
        return sum;
    }

    private void deleteDirContents(java.io.File dir) {
        if (dir == null || !dir.exists()) return;
        java.io.File[] files = dir.listFiles();
        if (files != null) {
            for (java.io.File f : files) {
                if (f.getName().startsWith("asset_")) continue;
                if (f.isDirectory()) deleteDirContents(f);
                f.delete();
            }
        }
    }

    private void clearAppCache() {
        final String before = formatCacheSize();
        ThumbnailLoader.clearCaches();
        IptvLogoLoader.clearCaches();
        final java.io.File intCache = getCacheDir();
        final java.io.File extCache = getExternalCacheDir();
        new Thread(new Runnable() {
            @Override public void run() {
                deleteDirContents(intCache);
                deleteDirContents(extCache);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        populateSettings();
                        Toast.makeText(SettingsActivity.this,
                                "Cleared cache (" + before + ")", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }, "iPlayCacheClear").start();
    }

    private void showLibraryOverviewDialog() {
        Toast.makeText(this, "Calculating library stats…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final MediaRepository.LibraryData lib = MediaRepository.loadLibrary(SettingsActivity.this, false);
                final PrivateVaultStore pv = new PrivateVaultStore(SettingsActivity.this);
                long vBytes = 0L, mBytes = 0L;
                for (VideoItem v : lib.allVideos) vBytes += Math.max(0L, v.sizeBytes);
                for (VideoItem m : lib.allMusic) mBytes += Math.max(0L, m.sizeBytes);
                final String msg = "🎬 Videos: " + lib.allVideos.size() + " (" + VideoItem.formatSize(vBytes) + ")\n"
                        + "♫ Music: " + lib.allMusic.size() + " (" + VideoItem.formatSize(mBytes) + ")\n"
                        + "📁 Video Folders: " + lib.folders.size() + "  •  Music Folders: " + lib.musicFolders.size() + "\n"
                        + "📺 Live IPTV: " + iptvStore.getTotalChannelCount() + " channels\n"
                        + "🔒 Private Vault: " + pv.getVaultItems().size() + " hidden item(s)\n"
                        + "🎛 Sound Lab: " + atmosEngine.getSystemSpatialStatus() + "\n"
                        + "🛡 Zero Tracking • Zero Ads";
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        new AlertDialog.Builder(SettingsActivity.this)
                                .setTitle("📊 iPlay Library & Audio Stats")
                                .setMessage(msg)
                                .setPositiveButton("Close", null)
                                .show();
                    }
                });
            }
        }).start();
    }

    private void showPlayStreamUrlDialog() {
        final EditText et = new EditText(this);
        et.setHint("https://example.com/stream.m3u8 or .mp4 / .mp3");
        et.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        et.setTextColor(UiHelper.TEXT_PRIMARY);
        et.setHintTextColor(UiHelper.TEXT_SECONDARY);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 8), UiHelper.dp(this, 16), 0);
        wrap.addView(et, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(this)
                .setTitle("🌐 Play Network Stream / IPTV URL")
                .setMessage("Enter HTTP/HTTPS/RTSP/M3U8 video or audio URL:")
                .setView(wrap)
                .setPositiveButton("Play Stream", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        String url = et.getText() != null ? et.getText().toString().trim() : "";
                        if (url.isEmpty() || !url.contains("://")) {
                            Toast.makeText(SettingsActivity.this, "Enter a valid stream URL", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        ArrayList<String> uris = new ArrayList<>();
                        ArrayList<String> titles = new ArrayList<>();
                        ArrayList<String> artists = new ArrayList<>();
                        ArrayList<Boolean> isAudio = new ArrayList<>();
                        String last = Uri.parse(url).getLastPathSegment();
                        String title = (last != null && !last.isEmpty()) ? last : "Network Stream";
                        String low = url.toLowerCase(java.util.Locale.US);
                        boolean aud = low.endsWith(".mp3") || low.endsWith(".aac")
                                || low.endsWith(".flac") || low.endsWith(".ogg") || low.endsWith(".m4a");
                        uris.add(url);
                        titles.add(title);
                        artists.add("Live Network Stream");
                        isAudio.add(aud);
                        Intent i = new Intent(SettingsActivity.this, PlayerActivity.class);
                        i.putStringArrayListExtra(PlayerActivity.EXTRA_VIDEO_URIS, uris);
                        i.putStringArrayListExtra(PlayerActivity.EXTRA_VIDEO_TITLES, titles);
                        i.putStringArrayListExtra(PlayerActivity.EXTRA_VIDEO_ARTISTS, artists);
                        boolean[] audArr = new boolean[]{aud};
                        i.putExtra(PlayerActivity.EXTRA_IS_AUDIO_FLAGS, audArr);
                        i.putExtra(PlayerActivity.EXTRA_START_INDEX, 0);
                        startActivity(i);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showWhatsNewDialogInSettings() {
        StringBuilder sb = new StringBuilder();
        try (java.io.BufferedReader br = new java.io.BufferedReader(
                new java.io.InputStreamReader(getAssets().open("whats_new.txt"), "UTF-8"))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (sb.length() > 0) sb.append("\n");
                sb.append(line);
            }
        } catch (Throwable ignored) {}
        String body = sb.length() > 0 ? sb.toString() : "iPlay Pro — latest build active!";
        new AlertDialog.Builder(this)
                .setTitle("✨ What's New • v" + UpdateChecker.getInstalledVersionName(this))
                .setMessage(body)
                .setPositiveButton("OK", null)
                .show();
    }

    private void showEditIptvUrlDialog() {
        final EditText et = new EditText(this);
        List<String> urls = iptvStore.getSourceUrls();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < urls.size(); i++) {
            if (i > 0) cur.append("\n");
            cur.append(urls.get(i));
        }
        et.setText(cur.toString());
        et.setHint(IptvStore.DEFAULT_INDIA_M3U_URL);
        et.setMinLines(2);
        et.setMaxLines(5);
        et.setTextColor(UiHelper.TEXT_PRIMARY);
        et.setHintTextColor(UiHelper.TEXT_SECONDARY);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 10), UiHelper.dp(this, 16), 0);
        wrap.addView(et, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(this)
                .setTitle("Edit / Add IPTV M3U URL(s)")
                .setMessage("One M3U / GitHub Raw URL per line. Clear text to remove.")
                .setView(wrap)
                .setPositiveButton("Save & Update", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        String raw = et.getText() != null ? et.getText().toString().trim() : "";
                        iptvStore.setSingleSourceUrl(raw);
                        if (raw.isEmpty()) {
                            populateSettings();
                            Toast.makeText(SettingsActivity.this, "IPTV URL cleared", Toast.LENGTH_SHORT).show();
                        } else {
                            runIptvSyncInSettings();
                        }
                    }
                })
                .setNeutralButton("Delete URL", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        iptvStore.deleteAllSourcesAndChannels();
                        populateSettings();
                        Toast.makeText(SettingsActivity.this, "IPTV URL & channels deleted", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openLocalM3uPicker() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                    "application/vnd.apple.mpegurl", "audio/x-mpegurl", "audio/mpegurl",
                    "application/x-mpegURL", "application/json", "text/plain", "*/*"});
            try {
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            } catch (Throwable ignored) {}
            startActivityForResult(Intent.createChooser(intent, "Choose M3U / JSON playlist"), REQ_IMPORT_M3U);
        } catch (Throwable t) {
            Toast.makeText(this, "No file picker available", Toast.LENGTH_SHORT).show();
        }
    }

    private void showImportChoiceDialog(final String text, final Uri fileUri) {
        if (text == null || text.trim().isEmpty()) {
            Toast.makeText(this, "File is empty or unreadable", Toast.LENGTH_LONG).show();
            return;
        }
        int preview = IptvStore.parseM3uText(text.replace("\uFEFF", ""), true).size();
        if (preview == 0) {
            Toast.makeText(this, "No channels found. Use a valid .m3u / .m3u8 / .json playlist", Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Import " + preview + " channels")
                .setMessage("Replace the current channel list with this file (recommended), or add its channels to the existing list?")
                .setPositiveButton("Replace List", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        applyImportedPlaylist(text, fileUri, true);
                    }
                })
                .setNeutralButton("Add to Existing", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        applyImportedPlaylist(text, fileUri, false);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void applyImportedPlaylist(final String text, final Uri fileUri, final boolean replace) {
        Toast.makeText(this, "Importing playlist…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final int added = iptvStore.importPlaylistText(text, replace);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        populateSettings();
                        Toast.makeText(SettingsActivity.this,
                                added > 0 ? ("Imported " + added + " channels — open IPTV to watch")
                                        : "Channels already present in your list",
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private void showAddCustomChannelDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 16);
        box.setPadding(pad, UiHelper.dp(this, 8), pad, 0);

        final EditText nameEt = new EditText(this);
        nameEt.setHint("Channel name");
        nameEt.setTextColor(UiHelper.TEXT_PRIMARY);
        nameEt.setHintTextColor(UiHelper.TEXT_SECONDARY);
        box.addView(nameEt);

        final EditText urlEt = new EditText(this);
        urlEt.setHint("Stream URL (.m3u8 / .m3u / http)");
        urlEt.setTextColor(UiHelper.TEXT_PRIMARY);
        urlEt.setHintTextColor(UiHelper.TEXT_SECONDARY);
        box.addView(urlEt);

        final EditText groupEt = new EditText(this);
        groupEt.setHint("Category (e.g. Sports, News, Movies)");
        groupEt.setText("General");
        groupEt.setTextColor(UiHelper.TEXT_PRIMARY);
        groupEt.setHintTextColor(UiHelper.TEXT_SECONDARY);
        box.addView(groupEt);

        final EditText logoEt = new EditText(this);
        logoEt.setHint("Logo URL (optional)");
        logoEt.setTextColor(UiHelper.TEXT_PRIMARY);
        logoEt.setHintTextColor(UiHelper.TEXT_SECONDARY);
        box.addView(logoEt);

        new AlertDialog.Builder(this)
                .setTitle("＋ Add Custom Channel / Link")
                .setView(box)
                .setPositiveButton("Add Channel", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        String url = urlEt.getText() != null ? urlEt.getText().toString().trim() : "";
                        if (url.isEmpty() || !url.contains("://")) {
                            Toast.makeText(SettingsActivity.this, "Enter a valid stream URL", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        IptvStore.Channel ch = new IptvStore.Channel();
                        String nm = nameEt.getText() != null ? nameEt.getText().toString().trim() : "";
                        String grp = groupEt.getText() != null ? groupEt.getText().toString().trim() : "General";
                        ch.name = nm.isEmpty() ? "Live Channel" : nm;
                        ch.url = url;
                        ch.group = grp.isEmpty() ? "General" : grp;
                        ch.logo = logoEt.getText() != null ? logoEt.getText().toString().trim() : "";
                        iptvStore.upsertCustomChannel(ch, null);
                        populateSettings();
                        Toast.makeText(SettingsActivity.this, "Added: " + ch.name, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static final class CacheStorageGaugeView extends View {
        private final android.graphics.Paint trackPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint arcPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint centerNumPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint centerSubPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint glowPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF oval = new android.graphics.RectF();
        private long[] segments = new long[4];
        private final int[] colors = {
                Color.parseColor("#22D3EE"), // Thumbnails & Temp
                Color.parseColor("#818CF8"), // IPTV Logos
                Color.parseColor("#C084FC"), // Country & Channel Cache
                Color.parseColor("#34D399")  // EPG Guide
        };
        private long limitBytes = 500L * 1024L * 1024L;
        private float animScale = 1f;
        private String centerText = "0 KB";
        private String subText = "CLEAN";
        private final float density;

        CacheStorageGaugeView(android.content.Context ctx) {
            super(ctx);
            density = ctx.getResources().getDisplayMetrics().density;
            trackPaint.setStyle(android.graphics.Paint.Style.STROKE);
            trackPaint.setStrokeWidth(14f * density);
            trackPaint.setColor(Color.argb(42, 255, 255, 255));
            arcPaint.setStyle(android.graphics.Paint.Style.STROKE);
            arcPaint.setStrokeWidth(14f * density);
            arcPaint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            glowPaint.setStyle(android.graphics.Paint.Style.STROKE);
            glowPaint.setStrokeWidth(22f * density);
            glowPaint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            centerNumPaint.setTextAlign(android.graphics.Paint.Align.CENTER);
            centerNumPaint.setTypeface(Typeface.DEFAULT_BOLD);
            centerNumPaint.setTextSize(23f * density);
            centerNumPaint.setColor(Color.WHITE);
            centerSubPaint.setTextAlign(android.graphics.Paint.Align.CENTER);
            centerSubPaint.setTypeface(Typeface.DEFAULT_BOLD);
            centerSubPaint.setTextSize(9.5f * density);
            centerSubPaint.setLetterSpacing(0.08f);
            centerSubPaint.setColor(Color.parseColor("#94A3B8"));
        }

        void setData(long thumbBytes, long logoBytes, long countryBytes, long epgBytes,
                     long limitBytes, String centerText, String subText) {
            this.segments = new long[]{Math.max(0L, thumbBytes), Math.max(0L, logoBytes),
                    Math.max(0L, countryBytes), Math.max(0L, epgBytes)};
            this.limitBytes = Math.max(1024L * 1024L, limitBytes);
            this.centerText = centerText;
            this.subText = subText;
            invalidate();
        }

        void setAnimScale(float s) {
            this.animScale = Math.max(0f, Math.min(1f, s));
            invalidate();
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            super.onDraw(c);
            float w = getWidth();
            float h = getHeight();
            float pad = 18f * density;
            float size = Math.min(w, h) - pad * 2f;
            if (size <= 0f) return;
            float left = (w - size) * 0.5f;
            float top = (h - size) * 0.5f;
            oval.set(left, top, left + size, top + size);

            // Track ring
            c.drawArc(oval, 0f, 360f, false, trackPaint);

            long total = 0L;
            for (long v : segments) total += v;
            float totalRatio = Math.min(1f, total / (float) limitBytes) * animScale;
            if (total > 0L && totalRatio > 0.002f) {
                float fullSweep = Math.max(8f, totalRatio * 360f);
                float start = -90f;
                for (int i = 0; i < segments.length; i++) {
                    if (segments[i] <= 0L) continue;
                    float segSweep = fullSweep * (segments[i] / (float) total);
                    if (segSweep < 2f) continue;
                    float drawSweep = Math.max(1.5f, segSweep - (segments.length > 1 ? 3.5f : 0f));
                    glowPaint.setColor(UiHelper.withAlpha(colors[i], 42));
                    c.drawArc(oval, start, drawSweep, false, glowPaint);
                    arcPaint.setColor(colors[i]);
                    c.drawArc(oval, start, drawSweep, false, arcPaint);
                    start += segSweep;
                }
            }

            float cx = w * 0.5f;
            float cy = h * 0.5f;
            c.drawText(centerText, cx, cy + 4f * density, centerNumPaint);
            c.drawText(subText, cx, cy + 20f * density, centerSubPaint);
        }
    }

    private String formatBytesReadable(long bytes) {
        if (bytes < 1024L) return bytes + " B";
        if (bytes < 1024L * 1024L) return String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0);
        if (bytes < 1024L * 1024L * 1024L) return String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
        return String.format(java.util.Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }

    private long[] measureCacheBreakdown() {
        long logos = 0L;
        long countries = 0L;
        long temp = 0L;
        java.io.File intDir = getCacheDir();
        if (intDir != null && intDir.exists()) {
            java.io.File[] files = intDir.listFiles();
            if (files != null) {
                for (java.io.File f : files) {
                    String nm = f.getName();
                    if (nm.startsWith("asset_")) continue;
                    long sz = f.isDirectory() ? dirSize(f) : f.length();
                    if ("iptv_logos".equals(nm)) logos += sz;
                    else if (nm.startsWith("iptv_country") || nm.startsWith("iptv_countries")) countries += sz;
                    else temp += sz;
                }
            }
        }
        temp += dirSize(getExternalCacheDir());
        java.io.File epgFile = new java.io.File(getFilesDir(), "epg_guide_cache.json");
        long epg = epgFile.isFile() ? epgFile.length() : 0L;
        return new long[]{temp, logos, countries, epg};
    }

    private void deleteMatchingCacheFiles(final int bucket) {
        if (bucket == 0 || bucket == 1) ThumbnailLoader.clearCaches();
        if (bucket == 0 || bucket == 2) IptvLogoLoader.clearCaches();
        if (bucket == 0 || bucket == 4) new EpgStore(this).clearEpg();
        final java.io.File intDir = getCacheDir();
        final java.io.File extDir = getExternalCacheDir();
        new Thread(new Runnable() {
            @Override public void run() {
                if (intDir != null && intDir.exists()) {
                    java.io.File[] files = intDir.listFiles();
                    if (files != null) {
                        for (java.io.File f : files) {
                            String nm = f.getName();
                            if (nm.startsWith("asset_")) continue;
                            boolean isLogo = "iptv_logos".equals(nm);
                            boolean isCountry = nm.startsWith("iptv_country") || nm.startsWith("iptv_countries");
                            boolean del = (bucket == 0)
                                    || (bucket == 1 && !isLogo && !isCountry)
                                    || (bucket == 2 && isLogo)
                                    || (bucket == 3 && isCountry);
                            if (del) {
                                if (f.isDirectory()) deleteDirContents(f);
                                f.delete();
                            }
                        }
                    }
                }
                if (bucket == 0 || bucket == 1) deleteDirContents(extDir);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        populateSettings();
                    }
                });
            }
        }, "iPlayCacheBucketClear").start();
    }

    private void addCacheBreakdownRow(LinearLayout parent, String dotHex, String title,
                                      String subtitle, String sizeText, final Runnable onClear) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiHelper.dp(this, 2), UiHelper.dp(this, 9), UiHelper.dp(this, 2), UiHelper.dp(this, 9));

        View dot = new View(this);
        dot.setBackground(UiHelper.roundRectPx(this, Color.parseColor(dotHex), 6));
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(UiHelper.dp(this, 10), UiHelper.dp(this, 10));
        dLp.rightMargin = UiHelper.dp(this, 10);
        dot.setLayoutParams(dLp);
        row.addView(dot);

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(UiHelper.TEXT_PRIMARY);
        t.setTextSize(13f);
        t.setTypeface(null, Typeface.BOLD);
        info.addView(t);
        TextView s = new TextView(this);
        s.setText(subtitle);
        s.setTextColor(UiHelper.TEXT_SECONDARY);
        s.setTextSize(10.5f);
        info.addView(s);
        row.addView(info);

        TextView sz = new TextView(this);
        sz.setText(sizeText);
        sz.setTextColor(Color.parseColor(dotHex));
        sz.setTextSize(11.8f);
        sz.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams szLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        szLp.rightMargin = UiHelper.dp(this, 10);
        sz.setLayoutParams(szLp);
        row.addView(sz);

        TextView clrBtn = new TextView(this);
        clrBtn.setText("Clear");
        clrBtn.setTextColor(Color.WHITE);
        clrBtn.setTextSize(11f);
        clrBtn.setTypeface(null, Typeface.BOLD);
        clrBtn.setPadding(UiHelper.dp(this, 11), UiHelper.dp(this, 6), UiHelper.dp(this, 11), UiHelper.dp(this, 6));
        clrBtn.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.withAlpha(Color.parseColor(dotHex), 38),
                UiHelper.withAlpha(Color.parseColor(dotHex), 120), 1, 12));
        UiHelper.attachTvFocusHighlight(clrBtn, 12);
        UiHelper.attachPressScale(clrBtn);
        clrBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onClear.run(); }
        });
        row.addView(clrBtn);
        parent.addView(row);
    }

    private void renderPlaybackCacheSettings() {
        final boolean light = UiHelper.isLightTheme(this);
        final int cyan = UiHelper.ACCENT;
        final int cardBg = UiHelper.BG_CARD;
        final int borderDim = UiHelper.blendColor(UiHelper.BORDER_SUBTLE, UiHelper.ACCENT, 0.30f);
        final int textSec = UiHelper.TEXT_SECONDARY;

        final long[] parts = measureCacheBreakdown(); // [temp, logos, countries, epg]
        final long totalBytes = parts[0] + parts[1] + parts[2] + parts[3];
        final int limitMb = Math.max(100, settings.getDiskCacheLimitMb());
        final long limitBytes = limitMb * 1024L * 1024L;
        final int pctUsed = Math.min(100, Math.round(totalBytes * 100f / Math.max(1L, limitBytes)));
        final String healthLabel = pctUsed >= 80 ? "CLEAN NOW" : (pctUsed >= 45 ? "MODERATE" : "OPTIMAL");
        final int healthColor = pctUsed >= 80 ? Color.parseColor("#FB7185")
                : (pctUsed >= 45 ? Color.parseColor("#FBBF24") : Color.parseColor("#34D399"));

        // 1. Hero Storage Studio Card with Animated Circular Donut Gauge
        LinearLayout heroCard = new LinearLayout(this);
        heroCard.setOrientation(LinearLayout.VERTICAL);
        heroCard.setGravity(Gravity.CENTER_HORIZONTAL);
        android.graphics.drawable.GradientDrawable heroGrad = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#0B111C"), Color.parseColor("#0A0D14")});
        heroGrad.setCornerRadius(UiHelper.dp(this, 20));
        heroGrad.setStroke(UiHelper.dp(this, 1), Color.argb(65, 34, 211, 238));
        heroCard.setBackground(heroGrad);
        int hPad = UiHelper.dp(this, 18);
        heroCard.setPadding(hPad, hPad, hPad, hPad);
        LinearLayout.LayoutParams hcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hcLp.bottomMargin = UiHelper.dp(this, 14);
        heroCard.setLayoutParams(hcLp);

        LinearLayout heroTop = new LinearLayout(this);
        heroTop.setOrientation(LinearLayout.HORIZONTAL);
        heroTop.setGravity(Gravity.CENTER_VERTICAL);
        heroTop.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView htTitle = new TextView(this);
        htTitle.setText("Storage & Cache Studio");
        htTitle.setTextColor(Color.WHITE);
        htTitle.setTextSize(16.5f);
        htTitle.setTypeface(null, Typeface.BOLD);
        htTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        heroTop.addView(htTitle);
        final TextView healthPill = new TextView(this);
        healthPill.setText("● " + healthLabel);
        healthPill.setTextColor(healthColor);
        healthPill.setTextSize(10f);
        healthPill.setTypeface(null, Typeface.BOLD);
        healthPill.setPadding(UiHelper.dp(this, 9), UiHelper.dp(this, 4), UiHelper.dp(this, 9), UiHelper.dp(this, 4));
        healthPill.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.withAlpha(healthColor, 32), UiHelper.withAlpha(healthColor, 110), 1, 14));
        heroTop.addView(healthPill);
        heroCard.addView(heroTop);

        final CacheStorageGaugeView gauge = new CacheStorageGaugeView(this);
        gauge.setData(parts[0], parts[1], parts[2], parts[3], limitBytes,
                formatBytesReadable(totalBytes), "OF " + limitMb + " MB (" + pctUsed + "%)");
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(
                UiHelper.dp(this, 178), UiHelper.dp(this, 178));
        gLp.topMargin = UiHelper.dp(this, 10);
        gLp.bottomMargin = UiHelper.dp(this, 12);
        gauge.setLayoutParams(gLp);
        heroCard.addView(gauge);

        // Full-width glowing Clean All Cache button
        final TextView cleanAllBtn = new TextView(this);
        cleanAllBtn.setText(totalBytes > 0
                ? ("✨  Clean All Cache  (" + formatBytesReadable(totalBytes) + ")")
                : "✓  Storage Already Clean");
        cleanAllBtn.setTextColor(Color.parseColor("#041019"));
        cleanAllBtn.setTextSize(13.5f);
        cleanAllBtn.setTypeface(null, Typeface.BOLD);
        cleanAllBtn.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable btnGrad = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.parseColor("#22D3EE"), Color.parseColor("#818CF8")});
        btnGrad.setCornerRadius(UiHelper.dp(this, 14));
        cleanAllBtn.setBackground(btnGrad);
        LinearLayout.LayoutParams cabLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 48));
        cleanAllBtn.setLayoutParams(cabLp);
        UiHelper.attachTvFocusHighlight(cleanAllBtn, 14);
        UiHelper.attachPressScale(cleanAllBtn);
        cleanAllBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final String freedStr = formatBytesReadable(totalBytes);
                cleanAllBtn.setEnabled(false);
                cleanAllBtn.setText("Cleaning…");
                android.animation.ValueAnimator va = android.animation.ValueAnimator.ofFloat(1f, 0f);
                va.setDuration(550);
                va.setInterpolator(new android.view.animation.DecelerateInterpolator());
                va.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
                    @Override public void onAnimationUpdate(android.animation.ValueAnimator anim) {
                        gauge.setAnimScale((Float) anim.getAnimatedValue());
                    }
                });
                va.addListener(new android.animation.AnimatorListenerAdapter() {
                    @Override public void onAnimationEnd(android.animation.Animator animation) {
                        Toast.makeText(SettingsActivity.this,
                                "✓ Freed " + freedStr + " — iPlay is fresh & fast!",
                                Toast.LENGTH_SHORT).show();
                        deleteMatchingCacheFiles(0);
                    }
                });
                va.start();
            }
        });
        heroCard.addView(cleanAllBtn);
        contentList.addView(heroCard);

        // 2. Color-Coded Breakdown Card with per-category Clear pills
        LinearLayout bdCard = makeGlassCacheCard(cardBg, borderDim);
        bdCard.addView(makeCacheCardLabel("STORAGE BREAKDOWN", textSec));
        addCacheBreakdownRow(bdCard, "#22D3EE", "Thumbnails & Temp Media",
                "Video previews, album art & stream temp files", formatBytesReadable(parts[0]),
                new Runnable() { @Override public void run() { deleteMatchingCacheFiles(1); } });
        addCacheBreakdownRow(bdCard, "#818CF8", "IPTV Channel Logos",
                "Cached HD logos for Live TV grids", formatBytesReadable(parts[1]),
                new Runnable() { @Override public void run() { deleteMatchingCacheFiles(2); } });
        addCacheBreakdownRow(bdCard, "#C084FC", "Country & Channel Cache",
                "6-hour fast-switch lists for global Live TV", formatBytesReadable(parts[2]),
                new Runnable() { @Override public void run() { deleteMatchingCacheFiles(3); } });
        addCacheBreakdownRow(bdCard, "#34D399", "EPG TV Guide Data",
                "Scheduled XMLTV programme metadata", formatBytesReadable(parts[3]),
                new Runnable() { @Override public void run() { deleteMatchingCacheFiles(4); } });
        contentList.addView(bdCard);

        // 3. Stream Buffer Size Card (None 0s / Small 2s / Medium 5s / Large 10s)
        LinearLayout bufCard = makeGlassCacheCard(cardBg, borderDim);
        bufCard.addView(makeCacheCardLabel("STREAM BUFFER SIZE", textSec));
        final int[] bufVals = {0, 2000, 5000, 10000};
        final String[] bufLabels = {"None", "Small", "Medium", "Large"};
        final String[] bufSubs = {"0s", "2s • Sports", "5s • Best", "10s • Slow"};
        final LinearLayout bufRow = new LinearLayout(this);
        bufRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = UiHelper.dp(this, 9);
        bufRow.setLayoutParams(brLp);
        final LinearLayout[] bufPills = new LinearLayout[4];
        final TextView[] bufTitleTvs = new TextView[4];
        final Runnable syncBufPills = new Runnable() {
            @Override public void run() {
                int cur = settings.getStreamBufferMs();
                for (int i = 0; i < 4; i++) {
                    boolean sel = (cur == bufVals[i]);
                    bufPills[i].setBackground(UiHelper.borderedRectPx(
                            SettingsActivity.this,
                            sel ? UiHelper.withAlpha(cyan, light ? 36 : 48) : UiHelper.BG_ELEVATED,
                            sel ? cyan : UiHelper.BORDER_SUBTLE,
                            sel ? 2 : 1, 12));
                    bufTitleTvs[i].setTextColor(sel ? cyan : UiHelper.TEXT_PRIMARY);
                }
            }
        };
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            LinearLayout pill = new LinearLayout(this);
            pill.setOrientation(LinearLayout.VERTICAL);
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(UiHelper.dp(this, 4), UiHelper.dp(this, 10),
                    UiHelper.dp(this, 4), UiHelper.dp(this, 10));
            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) pLp.leftMargin = UiHelper.dp(this, 6);
            pill.setLayoutParams(pLp);
            TextView t = new TextView(this);
            t.setText(bufLabels[i]);
            t.setTextSize(12.2f);
            t.setTypeface(null, Typeface.BOLD);
            t.setGravity(Gravity.CENTER);
            pill.addView(t);
            TextView s = new TextView(this);
            s.setText(bufSubs[i]);
            s.setTextColor(textSec);
            s.setTextSize(8.8f);
            s.setSingleLine(true);
            s.setGravity(Gravity.CENTER);
            pill.addView(s);
            bufPills[i] = pill;
            bufTitleTvs[i] = t;
            UiHelper.attachTvFocusHighlight(pill, 12);
            pill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    settings.setStreamBufferMs(bufVals[idx]);
                    syncBufPills.run();
                    Toast.makeText(SettingsActivity.this,
                            "Stream Buffer: " + bufLabels[idx] + " (" + bufSubs[idx] + ")",
                            Toast.LENGTH_SHORT).show();
                }
            });
            bufRow.addView(pill);
        }
        syncBufPills.run();
        bufCard.addView(bufRow);
        contentList.addView(bufCard);

        // 4. Disk Cache Limit Slider (100 MB to 2048 MB)
        LinearLayout limCard = makeGlassCacheCard(cardBg, borderDim);
        LinearLayout limTop = new LinearLayout(this);
        limTop.setOrientation(LinearLayout.HORIZONTAL);
        TextView limLbl = makeCacheCardLabel("DISK CACHE LIMIT", textSec);
        limLbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        limTop.addView(limLbl);
        final TextView limValTv = new TextView(this);
        limValTv.setText(limitMb + " MB");
        limValTv.setTextColor(cyan);
        limValTv.setTextSize(13f);
        limValTv.setTypeface(null, Typeface.BOLD);
        limTop.addView(limValTv);
        limCard.addView(limTop);

        final android.widget.SeekBar limSeek = new android.widget.SeekBar(this);
        limSeek.setMax(1948); // 100..2048
        limSeek.setProgress(Math.max(0, limitMb - 100));
        limSeek.getProgressDrawable().setColorFilter(cyan, android.graphics.PorterDuff.Mode.SRC_IN);
        limSeek.getThumb().setColorFilter(cyan, android.graphics.PorterDuff.Mode.SRC_IN);
        LinearLayout.LayoutParams skLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        skLp.topMargin = UiHelper.dp(this, 8);
        limSeek.setLayoutParams(skLp);
        limCard.addView(limSeek);

        LinearLayout tickRow = new LinearLayout(this);
        tickRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] ticks = {"100 MB", "500 MB", "1 GB", "2 GB"};
        for (int i = 0; i < ticks.length; i++) {
            TextView tk = new TextView(this);
            tk.setText(ticks[i]);
            tk.setTextColor(textSec);
            tk.setTextSize(9.5f);
            tk.setGravity(i == 0 ? Gravity.START : (i == ticks.length - 1 ? Gravity.END : Gravity.CENTER));
            tk.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tickRow.addView(tk);
        }
        limCard.addView(tickRow);
        limSeek.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar sb, int progress, boolean fromUser) {
                int val = 100 + Math.round(progress / 50f) * 50;
                if (val > 2048) val = 2048;
                limValTv.setText(val + " MB");
                int newPct = Math.min(100, Math.round(totalBytes * 100f / Math.max(1L, val * 1024L * 1024L)));
                gauge.setData(parts[0], parts[1], parts[2], parts[3], val * 1024L * 1024L,
                        formatBytesReadable(totalBytes), "OF " + val + " MB (" + newPct + "%)");
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar sb) {}
            @Override public void onStopTrackingTouch(android.widget.SeekBar sb) {
                int val = 100 + Math.round(sb.getProgress() / 50f) * 50;
                if (val > 2048) val = 2048;
                settings.setDiskCacheLimitMb(val);
            }
        });
        contentList.addView(limCard);

        // 5. Smart Automation Toggles
        addSwitchRow("Auto-Clear Cache on Exit",
                "Safely clears temporary media cache when exiting the app (keeps playlists & settings)",
                settings.isAutoClearCacheOnExit(), new SwitchCb() {
                    @Override public void onToggle(boolean on) {
                        settings.setAutoClearCacheOnExit(on);
                    }
                });
        addSwitchRow("Pre-fetch Next Channel (Fast Zapping)",
                "Keep next channel metadata & stream readiness warm for quicker switching",
                settings.isPrefetchNextChannel(), new SwitchCb() {
                    @Override public void onToggle(boolean on) {
                        settings.setPrefetchNextChannel(on);
                    }
                });
    }

    private LinearLayout makeGlassCacheCard(int bg, int border) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(UiHelper.borderedRectPx(this, bg, border, 1, 14));
        int pad = UiHelper.dp(this, 14);
        card.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiHelper.dp(this, 10);
        card.setLayoutParams(lp);
        return card;
    }

    private TextView makeCacheCardLabel(String text, int color) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(11f);
        tv.setTypeface(null, Typeface.BOLD);
        return tv;
    }

    private void showEditEpgUrlsDialog(final EpgStore epgStoreSettings) {
        final EditText et = new EditText(this);
        List<String> urls = epgStoreSettings.getEpgUrls();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < urls.size(); i++) {
            if (i > 0) cur.append("\n");
            cur.append(urls.get(i));
        }
        et.setText(cur.toString());
        et.setHint(EpgStore.DEFAULT_INDIA_EPG_URL);
        et.setMinLines(3);
        et.setMaxLines(6);
        et.setTextColor(UiHelper.TEXT_PRIMARY);
        et.setHintTextColor(UiHelper.TEXT_SECONDARY);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 10), UiHelper.dp(this, 16), 0);
        wrap.addView(et, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(this)
                .setTitle("📅 Edit EPG XMLTV URL(s)")
                .setMessage("One .xml or .xml.gz EPG URL per line.")
                .setView(wrap)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        String raw = et.getText() != null ? et.getText().toString().trim() : "";
                        List<String> next = new ArrayList<>();
                        for (String ln : raw.split("[\\r\\n]+")) {
                            String t = ln.trim();
                            if (!t.isEmpty()) next.add(t);
                        }
                        epgStoreSettings.saveEpgUrls(next);
                        populateSettings();
                        Toast.makeText(SettingsActivity.this,
                                "Saved " + next.size() + " EPG source(s)", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton("Defaults", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        epgStoreSettings.restoreDefaultEpgUrls();
                        populateSettings();
                        Toast.makeText(SettingsActivity.this, "Default JioTV EPG URLs restored", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void runIptvVerifyInSettings() {
        Toast.makeText(this, "Verifying IPTV streams…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final IptvStore.SyncResult res = iptvStore.verifyLiveChannelsSync(null);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        populateSettings();
                        Toast.makeText(SettingsActivity.this, res.message, Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private void runIptvSyncInSettings() {
        Toast.makeText(this, "Updating IPTV channels from URL…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final IptvStore.SyncResult res = iptvStore.updateFromConfiguredUrlsSync();
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        populateSettings();
                        Toast.makeText(SettingsActivity.this, res.message, Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private void confirmDeleteIptvSettings() {
        new AlertDialog.Builder(this)
                .setTitle("Delete IPTV URL & Channels?")
                .setMessage("This will remove the saved Indian/custom IPTV URL and clear all downloaded IPTV channels. You can add a new URL or restore defaults anytime.")
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        iptvStore.deleteAllSourcesAndChannels();
                        populateSettings();
                        Toast.makeText(SettingsActivity.this, "IPTV URL & channels deleted", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openContactEmail() {
        try {
            Intent email = new Intent(Intent.ACTION_SENDTO);
            email.setData(Uri.parse("mailto:skt019@gmail.com"));
            email.putExtra(Intent.EXTRA_SUBJECT, "iPlay Feedback");
            startActivity(email);
        } catch (Throwable t) {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("Contact Email", "skt019@gmail.com"));
            }
            Toast.makeText(this, "Contact: skt019@gmail.com (copied)", Toast.LENGTH_LONG).show();
        }
    }

    private void showDeleteMediaManager() {
        Toast.makeText(this, "Loading videos & music…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final MediaRepository.LibraryData lib =
                        MediaRepository.loadLibrary(SettingsActivity.this, true);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        showDeleteMediaDialog(lib);
                    }
                });
            }
        }).start();
    }

    private void showDeleteMediaDialog(final MediaRepository.LibraryData lib) {
        if (isFinishing() || isDestroyed()) return;
        final int[] filterMode = {0}; // 0=All, 1=Videos, 2=Music
        final Set<String> selectedUris = new HashSet<>();
        final AlertDialog[] dlgHolder = new AlertDialog[1];

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_CARD, UiHelper.ACCENT_DIM, 1, 14));
        int pad = UiHelper.dp(this, 14);
        box.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("Delete Videos or Music");
        title.setTextColor(UiHelper.TEXT_PRIMARY);
        title.setTextSize(16);
        title.setTypeface(null, Typeface.BOLD);
        box.addView(title);

        final TextView countTv = new TextView(this);
        countTv.setText("0 selected");
        countTv.setTextColor(UiHelper.ACCENT);
        countTv.setTextSize(11);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cLp.bottomMargin = UiHelper.dp(this, 8);
        countTv.setLayoutParams(cLp);
        box.addView(countTv);

        LinearLayout filterRow = new LinearLayout(this);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] filterNames = {"All", "Videos", "Music"};
        final TextView[] filterPills = new TextView[3];
        final LinearLayout itemsBox = new LinearLayout(this);
        itemsBox.setOrientation(LinearLayout.VERTICAL);

        final Runnable refreshList = new Runnable() {
            @Override
            public void run() {
                itemsBox.removeAllViews();
                List<VideoItem> list = new ArrayList<>();
                if (filterMode[0] == 0 || filterMode[0] == 1) list.addAll(lib.allVideos);
                if (filterMode[0] == 0 || filterMode[0] == 2) list.addAll(lib.allMusic);

                if (list.isEmpty()) {
                    TextView empty = new TextView(SettingsActivity.this);
                    empty.setText("No files found in this category.");
                    empty.setTextColor(UiHelper.TEXT_SECONDARY);
                    empty.setTextSize(13);
                    empty.setPadding(0, UiHelper.dp(SettingsActivity.this, 20), 0, UiHelper.dp(SettingsActivity.this, 20));
                    empty.setGravity(Gravity.CENTER);
                    itemsBox.addView(empty);
                } else {
                    for (final VideoItem item : list) {
                        LinearLayout row = new LinearLayout(SettingsActivity.this);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setGravity(Gravity.CENTER_VERTICAL);
                        row.setBackground(UiHelper.borderedRectPx(
                                SettingsActivity.this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 8));
                        int rp = UiHelper.dp(SettingsActivity.this, 8);
                        row.setPadding(rp, rp, rp, rp);
                        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        rLp.bottomMargin = UiHelper.dp(SettingsActivity.this, 5);
                        row.setLayoutParams(rLp);

                        final CheckBox cb = new CheckBox(SettingsActivity.this);
                        cb.setChecked(selectedUris.contains(item.uriString));
                        cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                            @Override
                            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                                if (isChecked) selectedUris.add(item.uriString);
                                else selectedUris.remove(item.uriString);
                                countTv.setText(selectedUris.size() + " selected");
                            }
                        });
                        row.addView(cb);

                        LinearLayout info = new LinearLayout(SettingsActivity.this);
                        info.setOrientation(LinearLayout.VERTICAL);
                        info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                        TextView nameTv = new TextView(SettingsActivity.this);
                        nameTv.setText(item.title);
                        nameTv.setTextColor(UiHelper.TEXT_PRIMARY);
                        nameTv.setTextSize(13);
                        nameTv.setSingleLine(true);
                        info.addView(nameTv);

                        TextView metaTv = new TextView(SettingsActivity.this);
                        metaTv.setText((item.isAudio ? "MUSIC" : "VIDEO")
                                + " • " + VideoItem.formatDuration(item.durationMs)
                                + " • " + VideoItem.formatSize(item.sizeBytes));
                        metaTv.setTextColor(UiHelper.TEXT_SECONDARY);
                        metaTv.setTextSize(10);
                        info.addView(metaTv);
                        row.addView(info);

                        row.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) { cb.toggle(); }
                        });
                        itemsBox.addView(row);
                    }
                }
                countTv.setText(selectedUris.size() + " selected");
            }
        };

        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView pill = UiHelper.makePill(this, filterNames[i], i == 0);
            pill.setTextSize(11);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = UiHelper.dp(this, 6);
            pill.setLayoutParams(lp);
            filterPills[i] = pill;
            pill.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    filterMode[0] = idx;
                    for (int j = 0; j < 3; j++) {
                        boolean sel = j == idx;
                        filterPills[j].setTextColor(sel
                                ? (UiHelper.isLightTheme(SettingsActivity.this) ? 0xFFFFFFFF : UiHelper.BG_DARK)
                                : UiHelper.TEXT_SECONDARY);
                        filterPills[j].setBackground(sel
                                ? UiHelper.roundRectPx(SettingsActivity.this, UiHelper.ACCENT, 18)
                                : UiHelper.borderedRectPx(SettingsActivity.this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 18));
                    }
                    refreshList.run();
                }
            });
            filterRow.addView(pill);
        }
        box.addView(filterRow);

        ScrollView listScroll = new ScrollView(this);
        LinearLayout.LayoutParams lsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 310));
        lsLp.topMargin = UiHelper.dp(this, 8);
        listScroll.setLayoutParams(lsLp);
        listScroll.addView(itemsBox);
        box.addView(listScroll);

        refreshList.run();

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = UiHelper.dp(this, 10);
        btnRow.setLayoutParams(brLp);

        Button cancelBtn = new Button(this);
        cancelBtn.setText("Close");
        cancelBtn.setAllCaps(false);
        cancelBtn.setTextSize(12);
        cancelBtn.setTextColor(UiHelper.TEXT_PRIMARY);
        cancelBtn.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 10));
        cancelBtn.setLayoutParams(new LinearLayout.LayoutParams(0, UiHelper.dp(this, 40), 1f));
        cancelBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (dlgHolder[0] != null) dlgHolder[0].dismiss(); }
        });
        btnRow.addView(cancelBtn);

        Button delBtn = new Button(this);
        delBtn.setText("Delete Selected");
        delBtn.setAllCaps(false);
        delBtn.setTextSize(12);
        delBtn.setTextColor(0xFFFFFFFF);
        delBtn.setBackground(UiHelper.roundRectPx(this, 0xFFDC2626, 10));
        LinearLayout.LayoutParams dbLp = new LinearLayout.LayoutParams(0, UiHelper.dp(this, 40), 1.4f);
        dbLp.leftMargin = UiHelper.dp(this, 8);
        delBtn.setLayoutParams(dbLp);
        delBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selectedUris.isEmpty()) {
                    Toast.makeText(SettingsActivity.this, "Select at least one file", Toast.LENGTH_SHORT).show();
                    return;
                }
                final List<VideoItem> targets = new ArrayList<>();
                for (String u : selectedUris) {
                    VideoItem vi = lib.byUri.get(u);
                    if (vi == null) {
                        for (VideoItem x : lib.allVideos) if (u.equals(x.uriString)) { vi = x; break; }
                    }
                    if (vi == null) {
                        for (VideoItem x : lib.allMusic) if (u.equals(x.uriString)) { vi = x; break; }
                    }
                    if (vi != null) targets.add(vi);
                }
                if (targets.isEmpty()) return;

                new AlertDialog.Builder(SettingsActivity.this)
                        .setTitle("Confirm Delete")
                        .setMessage("Delete " + targets.size() + " selected file(s) from device?")
                        .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                pendingDeleteItems.clear();
                                pendingDeleteItems.addAll(targets);
                                pendingDeleteUiRefresh = new Runnable() {
                                    @Override
                                    public void run() {
                                        for (VideoItem gone : targets) {
                                            lib.allVideos.remove(gone);
                                            lib.allMusic.remove(gone);
                                            lib.recentVideos.remove(gone);
                                            lib.recentMusic.remove(gone);
                                            lib.byUri.remove(gone.uriString);
                                            selectedUris.remove(gone.uriString);
                                        }
                                        refreshList.run();
                                    }
                                };
                                MediaRepository.requestDeleteMedia(
                                        SettingsActivity.this, targets, REQ_DELETE_MEDIA,
                                        new MediaRepository.DeleteCallback() {
                                            @Override
                                            public void onComplete(int deletedCount) {
                                                Toast.makeText(SettingsActivity.this,
                                                        deletedCount > 0 ? "Deleted " + deletedCount + " file(s)" : "Could not delete file(s)",
                                                        Toast.LENGTH_SHORT).show();
                                                if (deletedCount > 0 && pendingDeleteUiRefresh != null) {
                                                    pendingDeleteUiRefresh.run();
                                                }
                                                pendingDeleteItems.clear();
                                            }
                                        });
                            }
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }
        });
        btnRow.addView(delBtn);
        box.addView(btnRow);

        AlertDialog dlg = new AlertDialog.Builder(this).setView(box).create();
        dlgHolder[0] = dlg;
        dlg.show();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_IMPORT_M3U && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri fileUri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(
                        fileUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Throwable ignored) {}
            StringBuilder sb = new StringBuilder();
            try (java.io.InputStream is = getContentResolver().openInputStream(fileUri);
                 java.io.BufferedReader br = new java.io.BufferedReader(
                         new java.io.InputStreamReader(is, "UTF-8"))) {
                String ln;
                while ((ln = br.readLine()) != null) sb.append(ln).append('\n');
            } catch (Throwable t) {
                Toast.makeText(this, "Could not read selected file", Toast.LENGTH_LONG).show();
                return;
            }
            showImportChoiceDialog(sb.toString(), fileUri);
            return;
        }
        if (requestCode == REQ_DELETE_MEDIA) {
            if (resultCode == RESULT_OK) {
                MediaRepository.purgeItemsFromPlaylists(this, pendingDeleteItems);
                int cnt = pendingDeleteItems.size();
                if (pendingDeleteUiRefresh != null) pendingDeleteUiRefresh.run();
                Toast.makeText(this, "Deleted " + Math.max(1, cnt) + " file(s)", Toast.LENGTH_SHORT).show();
            }
            pendingDeleteItems.clear();
        }
    }

    private void showThemeStudioDialog() {
        UiHelper.showThemeWireframeDialog(this, settings, new Runnable() {
            @Override public void run() { buildUi(); }
        });
    }

    private void addSectionHeader(String title) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiHelper.dp(this, 16);
        lp.bottomMargin = UiHelper.dp(this, 7);
        row.setLayoutParams(lp);

        View bar = new View(this);
        bar.setBackground(UiHelper.roundRectPx(this, UiHelper.withAlpha(UiHelper.TEXT_SECONDARY, 160), 2));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                UiHelper.dp(this, 3), UiHelper.dp(this, 12));
        bLp.rightMargin = UiHelper.dp(this, 8);
        bar.setLayoutParams(bLp);
        row.addView(bar);

        TextView tv = new TextView(this);
        tv.setText(AppLang.tr(this, title).toUpperCase());
        tv.setTextSize(10.5f);
        tv.setLetterSpacing(0.06f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(UiHelper.TEXT_SECONDARY);
        row.addView(tv);
        contentList.addView(row);
    }

    private LinearLayout makeRowCard() {
        final LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_CARD, UiHelper.BORDER_SUBTLE, 1, 14));
        card.setElevation(UiHelper.dp(this, 2));
        int pad = UiHelper.dp(this, 14);
        card.setPadding(pad, pad, pad, pad);
        card.setFocusable(true);
        card.setClickable(true);
        card.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        card.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                v.setBackground(UiHelper.borderedRectPx(
                        SettingsActivity.this,
                        hasFocus ? UiHelper.blendColor(UiHelper.BG_CARD, UiHelper.ACCENT, 0.14f) : UiHelper.BG_CARD,
                        hasFocus ? UiHelper.ACCENT : UiHelper.BORDER_SUBTLE,
                        hasFocus ? 2 : 1, 14));
                v.setScaleX(hasFocus ? 1.015f : 1.0f);
                v.setScaleY(hasFocus ? 1.015f : 1.0f);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiHelper.dp(this, 7);
        card.setLayoutParams(lp);
        return card;
    }

    private void addSoundLabEngineCardsGrid() {
        String activeEng = atmosEngine.getSoundEngine();
        boolean masterOn = atmosEngine.isAtmosEnabled();
        for (int i = 0; i < DolbyAudioEngine.SOUND_LAB_ENGINES.length; i++) {
            final DolbyAudioEngine.EngineSpec spec =
                    DolbyAudioEngine.getEngineSpec(DolbyAudioEngine.SOUND_LAB_ENGINES[i]);
            boolean isActive = masterOn && spec.name.equals(activeEng);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setBackground(UiHelper.borderedRectPx(
                    this,
                    isActive ? UiHelper.blendColor(UiHelper.BG_CARD, spec.accentColor, 0.16f) : UiHelper.BG_CARD,
                    isActive ? spec.accentColor : UiHelper.BORDER_SUBTLE,
                    isActive ? 2 : 1, 14));
            card.setElevation(UiHelper.dp(this, 2));
            int pad = UiHelper.dp(this, 12);
            card.setPadding(pad, UiHelper.dp(this, 10), pad, UiHelper.dp(this, 10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = UiHelper.dp(this, 6);
            card.setLayoutParams(lp);
            UiHelper.attachTvFocusHighlight(card, 14);

            TextView badge = new TextView(this);
            badge.setText(spec.icon);
            badge.setTextSize(16);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(UiHelper.borderedRectPx(
                    this, UiHelper.withAlpha(spec.accentColor, 36),
                    UiHelper.withAlpha(spec.accentColor, 140), 1, 10));
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(UiHelper.dp(this, 36), UiHelper.dp(this, 36));
            bLp.rightMargin = UiHelper.dp(this, 11);
            badge.setLayoutParams(bLp);
            card.addView(badge);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView archTv = new TextView(this);
            archTv.setText(spec.archTag);
            archTv.setTextColor(spec.accentColor);
            archTv.setTextSize(9f);
            archTv.setTypeface(null, Typeface.BOLD);
            col.addView(archTv);

            TextView tTv = new TextView(this);
            tTv.setText(spec.getDisplayName());
            tTv.setTextColor(UiHelper.TEXT_PRIMARY);
            tTv.setTextSize(13.5f);
            tTv.setTypeface(null, Typeface.BOLD);
            col.addView(tTv);

            TextView sTv = new TextView(this);
            sTv.setText(spec.tagline);
            sTv.setTextColor(UiHelper.TEXT_SECONDARY);
            sTv.setTextSize(11f);
            col.addView(sTv);
            card.addView(col);

            TextView actTv = new TextView(this);
            actTv.setText(isActive ? "✓ ACTIVE ›" : "Open ›");
            actTv.setTextColor(isActive ? spec.accentColor : UiHelper.TEXT_SECONDARY);
            actTv.setTextSize(11f);
            actTv.setTypeface(null, Typeface.BOLD);
            actTv.setPadding(UiHelper.dp(this, 6), 0, 0, 0);
            card.addView(actTv);

            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    DolbyDialogHelper.showEngineStudioDialog(
                            SettingsActivity.this, atmosEngine, spec.name, 0, new Runnable() {
                                @Override public void run() { populateSettings(); }
                            }, false);
                }
            });
            contentList.addView(card);
        }
    }

    private interface SwitchCb { void onToggle(boolean on); }
    private interface ChoiceCb { void onPicked(int idx, String val); }

    private void addRowColorBadge(LinearLayout card, String title) {
        String lo = title != null ? title.toLowerCase() : "";
        String sym = null;
        String c1 = "#38BDF8", c2 = "#2563EB";
        if (lo.contains("language")) { sym = "🌐"; c1 = "#0EA5E9"; c2 = "#10B981"; }
        else if (lo.contains("music shar")) { sym = "🎧"; c1 = "#EC4899"; c2 = "#8B5CF6"; }
        else if (lo.contains("amoled") || lo.contains("dark black")) { sym = "🌑"; c1 = "#1E293B"; c2 = "#09090B"; }
        else if (lo.contains("theme")) { sym = "🎨"; c1 = "#F59E0B"; c2 = "#EC4899"; }
        else if (lo.contains("clock") || lo.contains("battery")) { sym = "🕒"; c1 = "#06B6D4"; c2 = "#3B82F6"; }
        else if (lo.contains("rotat") || lo.contains("aspect") || lo.contains("pip") || lo.contains("speed")) { sym = "🎬"; c1 = "#0EA5E9"; c2 = "#6366F1"; }
        else if (lo.contains("resume") || lo.contains("auto-play")) { sym = "▶"; c1 = "#10B981"; c2 = "#059669"; }
        else if (lo.contains("sound lab") || lo.contains("spatial audio") || lo.contains("dolby") || lo.contains("atmos") || lo.contains("binaural") || lo.contains("speaker") || lo.contains("virtual") || lo.contains("mbc")) { sym = "🔊"; c1 = "#8B5CF6"; c2 = "#06B6D4"; }
        else if (lo.contains("bluetooth") || lo.contains("background") || lo.contains("repeat") || lo.contains("audio")) { sym = "♫"; c1 = "#D946EF"; c2 = "#6366F1"; }
        else if (lo.contains("iptv")) { sym = "📺"; c1 = "#EF4444"; c2 = "#F97316"; }
        else if (lo.contains("private") || lo.contains("pin")) { sym = "🔒"; c1 = "#7C3AED"; c2 = "#4F46E5"; }
        else if (lo.contains("update") || lo.contains("github")) { sym = "🚀"; c1 = "#10B981"; c2 = "#0EA5E9"; }
        else if (lo.contains("delete")) { sym = "🗑"; c1 = "#EF4444"; c2 = "#DC2626"; }
        else if (lo.contains("zero")) { sym = "🔋"; c1 = "#22C55E"; c2 = "#0D9488"; }
        else if (lo.contains("short") || lo.contains("subtitle")) { sym = "💬"; c1 = "#FBBF24"; c2 = "#EA580C"; }

        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                UiHelper.dp(this, 36), UiHelper.dp(this, 36));
        bLp.rightMargin = UiHelper.dp(this, 12);
        int tint = android.graphics.Color.parseColor(c1);
        android.graphics.drawable.Drawable bg = UiHelper.borderedRectPx(
                this,
                UiHelper.blendColor(UiHelper.BG_ELEVATED, tint, UiHelper.isLightTheme(this) ? 0.08f : 0.14f),
                UiHelper.withAlpha(tint, 58), 1, 10);

        if (sym == null) {
            android.widget.ImageView gearIv = new android.widget.ImageView(this);
            gearIv.setScaleType(android.widget.ImageView.ScaleType.CENTER);
            gearIv.setImageDrawable(UiHelper.makeSettingsGearDrawable(this, 18, UiHelper.TEXT_PRIMARY));
            gearIv.setBackground(bg);
            gearIv.setLayoutParams(bLp);
            card.addView(gearIv);
            return;
        }

        TextView badge = new TextView(this);
        badge.setText(sym);
        badge.setTextSize(15);
        badge.setTextColor(UiHelper.TEXT_PRIMARY);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(bg);
        badge.setLayoutParams(bLp);
        card.addView(badge);
    }

    private void addSwitchRow(String title, String sub, boolean checked, final SwitchCb cb) {
        LinearLayout card = makeRowCard();
        addRowColorBadge(card, title);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tTv = new TextView(this);
        tTv.setText(AppLang.tr(this, title));
        tTv.setTextColor(UiHelper.TEXT_PRIMARY);
        tTv.setTextSize(14);
        tTv.setTypeface(null, Typeface.BOLD);
        col.addView(tTv);

        TextView sTv = new TextView(this);
        sTv.setText(AppLang.tr(this, sub));
        sTv.setTextColor(UiHelper.TEXT_SECONDARY);
        sTv.setTextSize(12);
        col.addView(sTv);
        card.addView(col);

        final Switch sw = new Switch(this);
        sw.setFocusable(false);
        sw.setFocusableInTouchMode(false);
        sw.setClickable(false);
        sw.setChecked(checked);
        UiHelper.styleHighContrastSwitch(sw, this);
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                cb.onToggle(isChecked);
            }
        });
        card.addView(sw);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sw.toggle(); }
        });
        contentList.addView(card);
    }

    private void addChoiceRow(final String title, String currentVal, final String[] options, final ChoiceCb cb) {
        LinearLayout card = makeRowCard();
        addRowColorBadge(card, title);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tTv = new TextView(this);
        tTv.setText(AppLang.tr(this, title));
        tTv.setTextColor(UiHelper.TEXT_PRIMARY);
        tTv.setTextSize(14);
        tTv.setTypeface(null, Typeface.BOLD);
        col.addView(tTv);

        final TextView vTv = new TextView(this);
        vTv.setText(AppLang.tr(this, currentVal));
        vTv.setTextColor(UiHelper.ACCENT);
        vTv.setTextSize(12);
        col.addView(vTv);
        card.addView(col);

        TextView arrow = new TextView(this);
        arrow.setText("›");
        arrow.setTextColor(UiHelper.TEXT_SECONDARY);
        arrow.setTextSize(20);
        card.addView(arrow);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final String[] display = new String[options.length];
                String curTxt = vTv.getText() != null ? vTv.getText().toString() : "";
                for (int i = 0; i < options.length; i++) {
                    String tr = AppLang.tr(SettingsActivity.this, options[i]);
                    boolean sel = options[i].equals(currentVal) || tr.equals(curTxt);
                    display[i] = tr + (sel ? "  ✓" : "");
                }
                new AlertDialog.Builder(SettingsActivity.this)
                        .setTitle(AppLang.tr(SettingsActivity.this, title))
                        .setItems(display, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                vTv.setText(AppLang.tr(SettingsActivity.this, options[which]));
                                cb.onPicked(which, options[which]);
                            }
                        })
                        .show();
            }
        });
        contentList.addView(card);
    }

    private void showAppLanguageDialog() {
        final String cur = settings.getAppLanguage();
        final String[] display = new String[SettingsStore.LANG_LABELS.length];
        for (int i = 0; i < SettingsStore.LANG_CODES.length; i++) {
            boolean sel = SettingsStore.LANG_CODES[i].equals(cur);
            display[i] = SettingsStore.LANG_LABELS[i] + (sel ? "  ✓" : "");
        }
        new AlertDialog.Builder(this)
                .setTitle(AppLang.tr(this, "App Language"))
                .setItems(display, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        String code = SettingsStore.LANG_CODES[which];
                        settings.setAppLanguage(code);
                        AppLang.applyLocale(SettingsActivity.this);
                        Toast.makeText(SettingsActivity.this,
                                AppLang.tr(SettingsActivity.this, "Language updated")
                                        + " • " + SettingsStore.LANG_LABELS[which],
                                Toast.LENGTH_SHORT).show();
                        recreate();
                    }
                })
                .show();
    }

    private void addActionRow(String title, String sub, final Runnable action) {
        LinearLayout card = makeRowCard();
        addRowColorBadge(card, title);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tTv = new TextView(this);
        tTv.setText(AppLang.tr(this, title));
        tTv.setTextColor(UiHelper.TEXT_PRIMARY);
        tTv.setTextSize(14);
        tTv.setTypeface(null, Typeface.BOLD);
        col.addView(tTv);

        TextView sTv = new TextView(this);
        sTv.setText(AppLang.tr(this, sub));
        sTv.setTextColor(UiHelper.TEXT_SECONDARY);
        sTv.setTextSize(12);
        col.addView(sTv);
        card.addView(col);

        TextView arrow = new TextView(this);
        arrow.setText("›");
        arrow.setTextColor(UiHelper.ACCENT);
        arrow.setTextSize(20);
        card.addView(arrow);

        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        contentList.addView(card);
    }

    private void showBottomNavigationCustomizer() {
        final java.util.List<String> order = new java.util.ArrayList<>(settings.getBottomNavOrder());
        final AlertDialog[] dlgRef = new AlertDialog[1];
        final Runnable[] rebuildRef = new Runnable[1];

        rebuildRef[0] = new Runnable() {
            @Override public void run() {
                ScrollView scroll = new ScrollView(SettingsActivity.this);
                LinearLayout root = new LinearLayout(SettingsActivity.this);
                root.setOrientation(LinearLayout.VERTICAL);
                int pad = UiHelper.dp(SettingsActivity.this, 12);
                root.setPadding(pad, UiHelper.dp(SettingsActivity.this, 8), pad, UiHelper.dp(SettingsActivity.this, 8));
                scroll.addView(root);

                for (int i = 0; i < order.size(); i++) {
                    final int idx = i;
                    final String label = order.get(i);
                    LinearLayout row = makeRowCard();
                    TextView name = new TextView(SettingsActivity.this);
                    name.setText((idx + 1) + ". " + label);
                    name.setTextColor(UiHelper.TEXT_PRIMARY);
                    name.setTextSize(13);
                    name.setTypeface(null, Typeface.BOLD);
                    name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    row.removeAllViews();
                    row.addView(name);

                    TextView up = UiHelper.makePill(SettingsActivity.this, "↑", idx > 0);
                    up.setClickable(idx > 0);
                    up.setAlpha(idx > 0 ? 1f : 0.35f);
                    up.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (idx <= 0) return;
                            java.util.Collections.swap(order, idx, idx - 1);
                            settings.setBottomNavOrder(order);
                            dlgRef[0].dismiss();
                            showBottomNavigationCustomizerAfterChange(order);
                        }
                    });
                    LinearLayout.LayoutParams upLp = new LinearLayout.LayoutParams(
                            UiHelper.dp(SettingsActivity.this, 44), UiHelper.dp(SettingsActivity.this, 38));
                    upLp.leftMargin = UiHelper.dp(SettingsActivity.this, 6);
                    up.setLayoutParams(upLp);
                    row.addView(up);

                    TextView down = UiHelper.makePill(SettingsActivity.this, "↓", idx < order.size() - 1);
                    down.setClickable(idx < order.size() - 1);
                    down.setAlpha(idx < order.size() - 1 ? 1f : 0.35f);
                    down.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (idx >= order.size() - 1) return;
                            java.util.Collections.swap(order, idx, idx + 1);
                            settings.setBottomNavOrder(order);
                            dlgRef[0].dismiss();
                            showBottomNavigationCustomizerAfterChange(order);
                        }
                    });
                    LinearLayout.LayoutParams downLp = new LinearLayout.LayoutParams(
                            UiHelper.dp(SettingsActivity.this, 44), UiHelper.dp(SettingsActivity.this, 38));
                    downLp.leftMargin = UiHelper.dp(SettingsActivity.this, 6);
                    down.setLayoutParams(downLp);
                    row.addView(down);
                    root.addView(row);
                }

                TextView reset = UiHelper.makePill(SettingsActivity.this, "Reset Default Order", false);
                reset.setGravity(Gravity.CENTER);
                reset.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        settings.resetBottomNav();
                        dlgRef[0].dismiss();
                        populateSettings();
                        Toast.makeText(SettingsActivity.this,
                                "Bottom navigation reset", Toast.LENGTH_SHORT).show();
                    }
                });
                LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                resetLp.topMargin = UiHelper.dp(SettingsActivity.this, 10);
                reset.setLayoutParams(resetLp);
                root.addView(reset);

                dlgRef[0] = new AlertDialog.Builder(SettingsActivity.this,
                        AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                        .setTitle("Customize Bottom Navigation")
                        .setView(scroll)
                        .setNegativeButton("Close", null)
                        .create();
                dlgRef[0].show();
                if (dlgRef[0].getWindow() != null) {
                    dlgRef[0].getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(
                            android.graphics.Color.TRANSPARENT));
                }
            }
        };
        rebuildRef[0].run();
    }

    private void showBottomNavigationCustomizerAfterChange(java.util.List<String> order) {
        settings.setBottomNavOrder(order);
        showBottomNavigationCustomizer();
    }

    private void showExcludeMusicFoldersDialog() {
        Toast.makeText(this, "Loading music folders…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final MediaRepository.LibraryData data = MediaRepository.loadLibrary(
                        SettingsActivity.this, settings.isShowShortClips());
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        final java.util.List<FolderItem> folders = data.allMusicFoldersUnfiltered;
                        if (folders == null || folders.isEmpty()) {
                            Toast.makeText(SettingsActivity.this, "No music folders found", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        java.util.Set<String> excludedSet = new java.util.HashSet<String>();
                        for (String s : settings.getExcludedMusicFolders()) {
                            if (s != null) excludedSet.add(s.toLowerCase(java.util.Locale.US));
                        }
                        final String[] labels = new String[folders.size()];
                        final String[] keys = new String[folders.size()];
                        final boolean[] checked = new boolean[folders.size()];
                        for (int i = 0; i < folders.size(); i++) {
                            FolderItem f = folders.get(i);
                            String key = (f.path != null && !f.path.isEmpty()) ? f.path : f.name;
                            keys[i] = key;
                            labels[i] = f.name + " (" + f.videos.size() + " tracks)"
                                    + (f.path != null && !f.path.isEmpty() ? "\n" + f.path : "");
                            checked[i] = (f.path != null && excludedSet.contains(f.path.toLowerCase(java.util.Locale.US)))
                                    || (f.name != null && excludedSet.contains(f.name.toLowerCase(java.util.Locale.US)));
                        }
                        new AlertDialog.Builder(SettingsActivity.this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                                .setTitle("Exclude Music Folders")
                                .setMultiChoiceItems(labels, checked, new DialogInterface.OnMultiChoiceClickListener() {
                                    @Override public void onClick(DialogInterface dialog, int which, boolean isChecked) {
                                        checked[which] = isChecked;
                                    }
                                })
                                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                                    @Override public void onClick(DialogInterface dialog, int which) {
                                        java.util.List<String> out = new java.util.ArrayList<String>();
                                        for (int i = 0; i < keys.length; i++) {
                                            if (checked[i] && keys[i] != null && !keys[i].trim().isEmpty()) {
                                                out.add(keys[i]);
                                            }
                                        }
                                        settings.setExcludedMusicFolders(out);
                                        MediaRepository.markLibraryDirty();
                                        populateSettings();
                                        Toast.makeText(SettingsActivity.this,
                                                out.isEmpty() ? "All music folders visible"
                                                        : out.size() + " folder(s) excluded from Music",
                                                Toast.LENGTH_SHORT).show();
                                    }
                                })
                                .setNegativeButton("Cancel", null)
                                .show();
                    }
                });
            }
        }).start();
    }
}
