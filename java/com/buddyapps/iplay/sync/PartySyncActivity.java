package com.buddyapps.iplay.sync;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.buddyapps.iplay.UiHelper;
import com.buddyapps.iplay.VideoItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Full-screen iPlay Music Share & Offline Party Sync hub (1 host + up to 20 speakers).
 * Supports Android iPlay speakers, browser speakers via http://<host-ip>:45871,
 * per-speaker volume/mute, Live Mic broadcast, and 5-band shared EQ.
 */
public class PartySyncActivity extends Activity {
    private static final int REQ_MIC = 401;
    private static final int REQ_NOTIF = 402;

    private PartySyncController ctrl;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private int activeTab = 0; // 0 = Host, 1 = Join Speaker
    private boolean userSeeking = false;

    private LinearLayout contentHost;
    private TextView tabHostBtn, tabJoinBtn, headerCountTv;
    private ImageView headerIconIv;

    // Host views
    private Button hostToggleBtn, micBtn, eqBtn, pickSongBtn, onlineToggleBtn;
    private TextView hostIpTv, hostUrlTv, hostTitleTv, hostArtistTv, hostTimeTv, hostDurTv, peersHeaderTv;
    private TextView onlineStatusTv, onlineUrlTv;
    private com.buddyapps.iplay.PartySyncManager onlineMgr;
    private TextView playPauseBtn, shuffleBtn, repeatBtn;
    private SeekBar hostSeek;
    private LinearLayout peersListBox;

    // Join views
    private LinearLayout clientConnCard, hostsListBox;
    private TextView clientHostTv, clientSongTv, clientArtistTv, clientSyncTv, clientVolLbl;
    private SeekBar clientVolSeek;
    private EditText ipEt;

    private List<PartyClient.DiscoveredHost> lastHosts = new ArrayList<>();

    private final PartySyncController.Callbacks syncCallbacks = new PartySyncController.Callbacks() {
        @Override public void onHostStateChanged(boolean hosting) { refreshAll(); }
        @Override public void onPeersChanged(List<PartyServer.PeerInfo> peers) { refreshPeers(peers); updateHeader(); }
        @Override public void onClientStateChanged() { refreshAll(); }
        @Override public void onDiscoveredHosts(List<PartyClient.DiscoveredHost> hosts) {
            lastHosts = new ArrayList<>(hosts);
            if (activeTab == 1) refreshHostsList();
        }
        @Override public void onClientTrackChanged() { refreshClientCard(); }
        @Override public void onMicChanged(boolean active) { refreshMicBtn(); }
        @Override public void onMessage(String msg) {
            Toast.makeText(PartySyncActivity.this, msg, Toast.LENGTH_LONG).show();
        }
    };

    private final PartySyncEngine.Listener engineListener = new PartySyncEngine.Listener() {
        @Override public void onTrackChanged(VideoItem item) { refreshNowPlaying(); }
        @Override public void onPlayStateChanged(boolean playing) { refreshNowPlaying(); }
        @Override public void onQueueChanged() { refreshNowPlaying(); }
        @Override public void onRepeatShuffleChanged() { refreshNowPlaying(); }
        @Override public void onMicChanged(boolean active) { refreshMicBtn(); }
    };

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (isFinishing() || isDestroyed()) return;
            try {
                if (activeTab == 0) updateHostProgress();
                else updateClientStatusTick();
            } catch (Throwable ignored) {}
            uiHandler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        UiHelper.applyTheme(this);
        ctrl = PartySyncController.get(this);

        if (ctrl.isReceiving() && !ctrl.isHosting()) activeTab = 1;

        boolean autoSync = getIntent() != null && getIntent().getBooleanExtra(PartySyncController.EXTRA_AUTO_SYNC, false);
        if (autoSync && !ctrl.isHosting() && !ctrl.isReceiving()
                && (PartySyncController.hasLocalMusicInService() || ctrl.player.isPlaying())) {
            ctrl.startHosting();
        }

        buildUi();
        requestNotifIfNeeded();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ctrl.register(syncCallbacks);
        ctrl.player.addListener(engineListener);
        if (activeTab == 1) {
            PartyClient c = ctrl.ensureClient();
            lastHosts = ctrl.getLatestHosts();
            c.refreshDiscoveryNow();
        }
        refreshAll();
        uiHandler.removeCallbacks(ticker);
        uiHandler.post(ticker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        uiHandler.removeCallbacks(ticker);
        ctrl.unregister(syncCallbacks);
        ctrl.player.removeListener(engineListener);
    }

    private void requestNotifIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                try { requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF); } catch (Exception ignored) {}
            }
        }
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        UiHelper.applyRootBackdrop(root, this);

        // Top Header
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        UiHelper.applyGlassDock(topBar, this, false);
        topBar.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 32), UiHelper.dp(this, 12), UiHelper.dp(this, 10));

        TextView backBtn = new TextView(this);
        backBtn.setText("←");
        backBtn.setTextSize(20);
        backBtn.setTypeface(null, Typeface.BOLD);
        backBtn.setTextColor(UiHelper.TEXT_PRIMARY);
        backBtn.setGravity(Gravity.CENTER);
        backBtn.setBackground(UiHelper.borderedRectPx(this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 18));
        LinearLayout.LayoutParams bkLp = new LinearLayout.LayoutParams(UiHelper.dp(this, 36), UiHelper.dp(this, 36));
        bkLp.rightMargin = UiHelper.dp(this, 10);
        backBtn.setLayoutParams(bkLp);
        UiHelper.attachPressScale(backBtn);
        backBtn.setOnClickListener(v -> finish());
        topBar.addView(backBtn);

        headerIconIv = new ImageView(this);
        headerIconIv.setScaleType(ImageView.ScaleType.CENTER);
        headerIconIv.setLayoutParams(new LinearLayout.LayoutParams(UiHelper.dp(this, 32), UiHelper.dp(this, 32)));
        topBar.addView(headerIconIv);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tcLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tcLp.leftMargin = UiHelper.dp(this, 8);
        titleCol.setLayoutParams(tcLp);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView titleTv = new TextView(this);
        titleTv.setText("Music Share");
        titleTv.setTextSize(17);
        titleTv.setTypeface(null, Typeface.BOLD);
        titleTv.setTextColor(UiHelper.TEXT_PRIMARY);
        titleRow.addView(titleTv);

        headerCountTv = new TextView(this);
        headerCountTv.setText("UP TO 20");
        headerCountTv.setTextSize(9f);
        headerCountTv.setTypeface(null, Typeface.BOLD);
        headerCountTv.setTextColor(UiHelper.ACCENT);
        headerCountTv.setBackground(UiHelper.borderedRectPx(this, UiHelper.ACCENT_DIM, UiHelper.withAlpha(UiHelper.ACCENT, 110), 1, 8));
        headerCountTv.setPadding(UiHelper.dp(this, 6), UiHelper.dp(this, 2), UiHelper.dp(this, 6), UiHelper.dp(this, 2));
        LinearLayout.LayoutParams hcLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hcLp.leftMargin = UiHelper.dp(this, 7);
        headerCountTv.setLayoutParams(hcLp);
        titleRow.addView(headerCountTv);

        titleCol.addView(titleRow);

        TextView subTv = new TextView(this);
        subTv.setText("Offline Wi-Fi / Hotspot Sync • No login");
        subTv.setTextSize(10.5f);
        subTv.setTextColor(UiHelper.TEXT_SECONDARY);
        titleCol.addView(subTv);
        topBar.addView(titleCol);

        TextView renameBtn = new TextView(this);
        renameBtn.setText("Name");
        renameBtn.setTextSize(11f);
        renameBtn.setTypeface(null, Typeface.BOLD);
        renameBtn.setTextColor(UiHelper.TEXT_PRIMARY);
        renameBtn.setBackground(UiHelper.borderedRectPx(this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 14));
        renameBtn.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 6), UiHelper.dp(this, 10), UiHelper.dp(this, 6));
        UiHelper.attachPressScale(renameBtn);
        renameBtn.setOnClickListener(v -> showRenameDialog());
        topBar.addView(renameBtn);

        root.addView(topBar);
        root.addView(UiHelper.makeDivider(this));

        // Segmented Mode Tabs: Host Party | Join Speaker
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 8));

        tabHostBtn = makeTabButton("Host Party (20)");
        tabHostBtn.setOnClickListener(v -> switchTab(0));
        LinearLayout.LayoutParams t1Lp = new LinearLayout.LayoutParams(0, UiHelper.dp(this, 38), 1f);
        t1Lp.rightMargin = UiHelper.dp(this, 6);
        tabHostBtn.setLayoutParams(t1Lp);
        tabRow.addView(tabHostBtn);

        tabJoinBtn = makeTabButton("Join Speaker");
        tabJoinBtn.setOnClickListener(v -> switchTab(1));
        LinearLayout.LayoutParams t2Lp = new LinearLayout.LayoutParams(0, UiHelper.dp(this, 38), 1f);
        t2Lp.leftMargin = UiHelper.dp(this, 6);
        tabJoinBtn.setLayoutParams(t2Lp);
        tabRow.addView(tabJoinBtn);
        root.addView(tabRow);

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        contentHost = new LinearLayout(this);
        contentHost.setOrientation(LinearLayout.VERTICAL);
        contentHost.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 4), UiHelper.dp(this, 12), UiHelper.dp(this, 24));
        scroll.addView(contentHost);
        root.addView(scroll);

        setContentView(root);
        renderActiveTab();
    }

    private TextView makeTabButton(String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(13f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        UiHelper.attachPressScale(tv);
        return tv;
    }

    private void switchTab(int tab) {
        activeTab = tab;
        if (tab == 1) {
            PartyClient c = ctrl.ensureClient();
            lastHosts = ctrl.getLatestHosts();
            c.refreshDiscoveryNow();
        }
        renderActiveTab();
        refreshAll();
    }

    private void styleTabs() {
        if (activeTab == 0) {
            tabHostBtn.setTextColor(UiHelper.TEXT_PRIMARY);
            tabHostBtn.setBackground(UiHelper.borderedRectPx(this, UiHelper.ACCENT_DIM, UiHelper.withAlpha(UiHelper.ACCENT, 160), 1, 12));
            tabJoinBtn.setTextColor(UiHelper.TEXT_SECONDARY);
            tabJoinBtn.setBackground(UiHelper.borderedRectPx(this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 12));
        } else {
            tabJoinBtn.setTextColor(UiHelper.TEXT_PRIMARY);
            tabJoinBtn.setBackground(UiHelper.borderedRectPx(this, UiHelper.ACCENT_DIM, UiHelper.withAlpha(UiHelper.ACCENT, 160), 1, 12));
            tabHostBtn.setTextColor(UiHelper.TEXT_SECONDARY);
            tabHostBtn.setBackground(UiHelper.borderedRectPx(this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 12));
        }
    }

    private void renderActiveTab() {
        styleTabs();
        contentHost.removeAllViews();
        if (activeTab == 0) buildHostTab();
        else buildJoinTab();
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(UiHelper.borderedRectPx(this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 16));
        int p = UiHelper.dp(this, 14);
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiHelper.dp(this, 12);
        card.setLayoutParams(lp);
        return card;
    }

    private void buildHostTab() {
        // 1. Host status & start/stop card
        LinearLayout hostCard = makeCard();

        TextView hint = new TextView(this);
        hint.setText("Connect up to 20 phones on the same Wi-Fi or your Hotspot. Friends with iPlay tap Join Speaker — anyone else opens the browser link below.");
        hint.setTextSize(12f);
        hint.setTextColor(UiHelper.TEXT_SECONDARY);
        hostCard.addView(hint);

        hostToggleBtn = new Button(this);
        hostToggleBtn.setAllCaps(false);
        hostToggleBtn.setTextSize(15f);
        hostToggleBtn.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams hbLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 48));
        hbLp.topMargin = UiHelper.dp(this, 12);
        hostToggleBtn.setLayoutParams(hbLp);
        hostToggleBtn.setOnClickListener(v -> {
            if (ctrl.isHosting()) ctrl.stopHosting();
            else {
                boolean ok = ctrl.startHosting();
                if (ok) Toast.makeText(this, "Party Host Live! Up to 20 speakers can join.", Toast.LENGTH_SHORT).show();
            }
            refreshAll();
        });
        hostCard.addView(hostToggleBtn);

        hostIpTv = new TextView(this);
        hostIpTv.setTextSize(13f);
        hostIpTv.setTypeface(null, Typeface.BOLD);
        hostIpTv.setTextColor(UiHelper.TEXT_PRIMARY);
        LinearLayout.LayoutParams ipLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ipLp.topMargin = UiHelper.dp(this, 12);
        hostIpTv.setLayoutParams(ipLp);
        hostCard.addView(hostIpTv);

        hostUrlTv = new TextView(this);
        hostUrlTv.setTextSize(12.5f);
        hostUrlTv.setTextColor(UiHelper.ACCENT);
        hostUrlTv.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 8), UiHelper.dp(this, 10), UiHelper.dp(this, 8));
        hostUrlTv.setBackground(UiHelper.borderedRectPx(this, UiHelper.ACCENT_DIM, UiHelper.withAlpha(UiHelper.ACCENT, 90), 1, 10));
        LinearLayout.LayoutParams urlLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        urlLp.topMargin = UiHelper.dp(this, 6);
        hostUrlTv.setLayoutParams(urlLp);
        hostUrlTv.setOnClickListener(v -> copyHostUrl());
        hostCard.addView(hostUrlTv);

        LinearLayout netRow = new LinearLayout(this);
        netRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams nrLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nrLp.topMargin = UiHelper.dp(this, 10);
        netRow.setLayoutParams(nrLp);

        netRow.addView(makeSmallChip("Hotspot Settings", true, v -> PartySyncController.openHotspotSettings(this)));
        netRow.addView(makeSmallChip("Wi-Fi Settings", false, v -> PartySyncController.openWifiSettings(this)));
        hostCard.addView(netRow);

        contentHost.addView(hostCard);

        // 1b. Online Internet Link Share Card (works anywhere on 4G/5G/any Wi-Fi via party.html!)
        LinearLayout onlineCard = makeCard();
        TextView olHead = new TextView(this);
        olHead.setText("🌐 ONLINE LINK SHARE (INTERNET)");
        olHead.setTextSize(11f);
        olHead.setTypeface(null, Typeface.BOLD);
        olHead.setTextColor(Color.parseColor("#22D3EE"));
        onlineCard.addView(olHead);

        TextView olHint = new TextView(this);
        olHint.setText("Share a public web link — friends anywhere in the world open it in Chrome/Safari and listen live (no app needed!).");
        olHint.setTextSize(11.5f);
        olHint.setTextColor(UiHelper.TEXT_SECONDARY);
        LinearLayout.LayoutParams ohLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ohLp.topMargin = UiHelper.dp(this, 4);
        olHint.setLayoutParams(ohLp);
        onlineCard.addView(olHint);

        onlineToggleBtn = new Button(this);
        onlineToggleBtn.setAllCaps(false);
        onlineToggleBtn.setTextSize(13.5f);
        onlineToggleBtn.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams obLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 44));
        obLp.topMargin = UiHelper.dp(this, 10);
        onlineToggleBtn.setLayoutParams(obLp);
        onlineToggleBtn.setOnClickListener(v -> toggleOnlineLinkShare());
        onlineCard.addView(onlineToggleBtn);

        onlineStatusTv = new TextView(this);
        onlineStatusTv.setTextSize(11.5f);
        onlineStatusTv.setTextColor(UiHelper.TEXT_SECONDARY);
        LinearLayout.LayoutParams osLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        osLp.topMargin = UiHelper.dp(this, 8);
        onlineStatusTv.setLayoutParams(osLp);
        onlineCard.addView(onlineStatusTv);

        onlineUrlTv = new TextView(this);
        onlineUrlTv.setTextSize(11.5f);
        onlineUrlTv.setTextColor(Color.parseColor("#22D3EE"));
        onlineUrlTv.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 8), UiHelper.dp(this, 10), UiHelper.dp(this, 8));
        onlineUrlTv.setBackground(UiHelper.borderedRectPx(this, Color.argb(30, 34, 211, 238), Color.argb(95, 34, 211, 238), 1, 10));
        LinearLayout.LayoutParams ouLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ouLp.topMargin = UiHelper.dp(this, 6);
        onlineUrlTv.setLayoutParams(ouLp);
        onlineUrlTv.setOnClickListener(v -> copyOnlineUrl());
        onlineCard.addView(onlineUrlTv);

        LinearLayout olBtnRow = new LinearLayout(this);
        olBtnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams obrLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        obrLp.topMargin = UiHelper.dp(this, 8);
        olBtnRow.setLayoutParams(obrLp);
        olBtnRow.addView(makeSmallChip("Copy Link", true, v -> copyOnlineUrl()));
        olBtnRow.addView(makeSmallChip("Share Link", false, v -> shareOnlineUrl(false)));
        olBtnRow.addView(makeSmallChip("WhatsApp", false, v -> shareOnlineUrl(true)));
        onlineCard.addView(olBtnRow);

        LinearLayout olHostRow = new LinearLayout(this);
        olHostRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams ohrLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ohrLp.topMargin = UiHelper.dp(this, 6);
        olHostRow.setLayoutParams(ohrLp);
        olHostRow.addView(makeSmallChip("Custom Web URL", false, v -> showCustomOnlineWebUrlDialog()));
        olHostRow.addView(makeSmallChip("Netlify Drop", false, v -> openNetlifyDrop()));
        onlineCard.addView(olHostRow);
        refreshOnlineShareCard();
        contentHost.addView(onlineCard);

        // 2. Now Playing & Controls card
        LinearLayout npCard = makeCard();
        LinearLayout npTop = new LinearLayout(this);
        npTop.setOrientation(LinearLayout.HORIZONTAL);
        npTop.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout npMeta = new LinearLayout(this);
        npMeta.setOrientation(LinearLayout.VERTICAL);
        npMeta.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        hostTitleTv = new TextView(this);
        hostTitleTv.setTextSize(15f);
        hostTitleTv.setTypeface(null, Typeface.BOLD);
        hostTitleTv.setTextColor(UiHelper.TEXT_PRIMARY);
        hostTitleTv.setSingleLine(true);
        hostTitleTv.setEllipsize(TextUtils.TruncateAt.END);
        npMeta.addView(hostTitleTv);

        hostArtistTv = new TextView(this);
        hostArtistTv.setTextSize(12f);
        hostArtistTv.setTextColor(UiHelper.TEXT_SECONDARY);
        hostArtistTv.setSingleLine(true);
        hostArtistTv.setEllipsize(TextUtils.TruncateAt.END);
        npMeta.addView(hostArtistTv);
        npTop.addView(npMeta);

        pickSongBtn = new Button(this);
        pickSongBtn.setAllCaps(false);
        pickSongBtn.setText("Pick Song");
        pickSongBtn.setTextSize(12f);
        pickSongBtn.setTypeface(null, Typeface.BOLD);
        pickSongBtn.setTextColor(UiHelper.TEXT_PRIMARY);
        pickSongBtn.setBackground(UiHelper.borderedRectPx(this, UiHelper.ACCENT_DIM, UiHelper.withAlpha(UiHelper.ACCENT, 130), 1, 12));
        pickSongBtn.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 4), UiHelper.dp(this, 12), UiHelper.dp(this, 4));
        pickSongBtn.setOnClickListener(v -> showSongPicker());
        npTop.addView(pickSongBtn);
        npCard.addView(npTop);

        hostSeek = new SeekBar(this);
        LinearLayout.LayoutParams skLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        skLp.topMargin = UiHelper.dp(this, 10);
        hostSeek.setLayoutParams(skLp);
        hostSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                if (fromUser && hostTimeTv != null) hostTimeTv.setText(formatMs(p));
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { userSeeking = true; }
            @Override public void onStopTrackingTouch(SeekBar sb) {
                userSeeking = false;
                ctrl.player.seekTo(sb.getProgress());
            }
        });
        npCard.addView(hostSeek);

        LinearLayout timeRow = new LinearLayout(this);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        hostTimeTv = new TextView(this);
        hostTimeTv.setText("0:00");
        hostTimeTv.setTextSize(10.5f);
        hostTimeTv.setTextColor(UiHelper.TEXT_SECONDARY);
        hostTimeTv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        timeRow.addView(hostTimeTv);
        hostDurTv = new TextView(this);
        hostDurTv.setText("0:00");
        hostDurTv.setTextSize(10.5f);
        hostDurTv.setTextColor(UiHelper.TEXT_SECONDARY);
        timeRow.addView(hostDurTv);
        npCard.addView(timeRow);

        LinearLayout ctrlRow = new LinearLayout(this);
        ctrlRow.setOrientation(LinearLayout.HORIZONTAL);
        ctrlRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        crLp.topMargin = UiHelper.dp(this, 8);
        ctrlRow.setLayoutParams(crLp);

        shuffleBtn = makeCtrlBtn("SHUF", 10.5f, 44, v -> ctrl.player.toggleShuffle());
        TextView prevBtn = makeCtrlBtn("⏮", 18f, 46, v -> ctrl.player.previous());
        playPauseBtn = makeCtrlBtn("▶", 20f, 56, v -> {
            if (!ctrl.player.hasTrack()) showSongPicker();
            else ctrl.player.playPause();
        });
        TextView nextBtn = makeCtrlBtn("⏭", 18f, 46, v -> ctrl.player.next());
        repeatBtn = makeCtrlBtn("RPT", 10.5f, 44, v -> ctrl.player.cycleRepeat());

        ctrlRow.addView(shuffleBtn);
        ctrlRow.addView(prevBtn);
        ctrlRow.addView(playPauseBtn);
        ctrlRow.addView(nextBtn);
        ctrlRow.addView(repeatBtn);
        npCard.addView(ctrlRow);

        // Live Mic & EQ row
        LinearLayout toolsRow = new LinearLayout(this);
        toolsRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trLp.topMargin = UiHelper.dp(this, 10);
        toolsRow.setLayoutParams(trLp);

        micBtn = new Button(this);
        micBtn.setAllCaps(false);
        micBtn.setTextSize(12.5f);
        micBtn.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(0, UiHelper.dp(this, 42), 1f);
        mLp.rightMargin = UiHelper.dp(this, 6);
        micBtn.setLayoutParams(mLp);
        micBtn.setOnClickListener(v -> toggleMic());
        toolsRow.addView(micBtn);

        eqBtn = new Button(this);
        eqBtn.setAllCaps(false);
        eqBtn.setTextSize(12.5f);
        eqBtn.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(0, UiHelper.dp(this, 42), 1f);
        eLp.leftMargin = UiHelper.dp(this, 6);
        eqBtn.setLayoutParams(eLp);
        eqBtn.setOnClickListener(v -> showEqDialog());
        toolsRow.addView(eqBtn);

        npCard.addView(toolsRow);
        contentHost.addView(npCard);

        // 3. Connected Speakers Card
        LinearLayout peersCard = makeCard();
        peersHeaderTv = new TextView(this);
        peersHeaderTv.setText("Connected Speakers (0/20)");
        peersHeaderTv.setTextSize(14f);
        peersHeaderTv.setTypeface(null, Typeface.BOLD);
        peersHeaderTv.setTextColor(UiHelper.TEXT_PRIMARY);
        peersCard.addView(peersHeaderTv);

        peersListBox = new LinearLayout(this);
        peersListBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams plLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plLp.topMargin = UiHelper.dp(this, 8);
        peersListBox.setLayoutParams(plLp);
        peersCard.addView(peersListBox);

        contentHost.addView(peersCard);
    }

    private void buildJoinTab() {
        // 1. Active connection card
        clientConnCard = makeCard();
        clientHostTv = new TextView(this);
        clientHostTv.setTextSize(13f);
        clientHostTv.setTypeface(null, Typeface.BOLD);
        clientHostTv.setTextColor(Color.rgb(34, 197, 94));
        clientConnCard.addView(clientHostTv);

        clientSongTv = new TextView(this);
        clientSongTv.setTextSize(17f);
        clientSongTv.setTypeface(null, Typeface.BOLD);
        clientSongTv.setTextColor(UiHelper.TEXT_PRIMARY);
        LinearLayout.LayoutParams csLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        csLp.topMargin = UiHelper.dp(this, 6);
        clientSongTv.setLayoutParams(csLp);
        clientConnCard.addView(clientSongTv);

        clientArtistTv = new TextView(this);
        clientArtistTv.setTextSize(12.5f);
        clientArtistTv.setTextColor(UiHelper.TEXT_SECONDARY);
        clientConnCard.addView(clientArtistTv);

        clientSyncTv = new TextView(this);
        clientSyncTv.setTextSize(11.5f);
        clientSyncTv.setTextColor(UiHelper.ACCENT);
        LinearLayout.LayoutParams syLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        syLp.topMargin = UiHelper.dp(this, 6);
        clientSyncTv.setLayoutParams(syLp);
        clientConnCard.addView(clientSyncTv);

        LinearLayout volRow = new LinearLayout(this);
        volRow.setOrientation(LinearLayout.HORIZONTAL);
        volRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams vrLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vrLp.topMargin = UiHelper.dp(this, 10);
        volRow.setLayoutParams(vrLp);

        TextView vl = new TextView(this);
        vl.setText("Speaker Vol");
        vl.setTextSize(12f);
        vl.setTextColor(UiHelper.TEXT_SECONDARY);
        volRow.addView(vl);

        clientVolSeek = new SeekBar(this);
        clientVolSeek.setMax(100);
        clientVolSeek.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        clientVolSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                if (clientVolLbl != null) clientVolLbl.setText(p + "%");
                if (fromUser && ctrl.getClient() != null) ctrl.getClient().setLocalVolumePercent(p);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        volRow.addView(clientVolSeek);

        clientVolLbl = new TextView(this);
        clientVolLbl.setText("100%");
        clientVolLbl.setTextSize(12f);
        clientVolLbl.setTextColor(UiHelper.TEXT_PRIMARY);
        volRow.addView(clientVolLbl);
        clientConnCard.addView(volRow);

        Button discBtn = new Button(this);
        discBtn.setAllCaps(false);
        discBtn.setText("Disconnect Speaker");
        discBtn.setTextColor(Color.WHITE);
        discBtn.setBackground(UiHelper.borderedRectPx(this, Color.rgb(220, 38, 38), Color.rgb(248, 113, 113), 1, 12));
        LinearLayout.LayoutParams dbLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 42));
        dbLp.topMargin = UiHelper.dp(this, 10);
        discBtn.setLayoutParams(dbLp);
        discBtn.setOnClickListener(v -> ctrl.disconnectReceiving());
        clientConnCard.addView(discBtn);

        contentHost.addView(clientConnCard);

        // 2. Nearby hosts discovery card
        LinearLayout discCard = makeCard();
        LinearLayout dHdr = new LinearLayout(this);
        dHdr.setOrientation(LinearLayout.HORIZONTAL);
        dHdr.setGravity(Gravity.CENTER_VERTICAL);

        TextView dTitle = new TextView(this);
        dTitle.setText("Nearby Party Hosts");
        dTitle.setTextSize(14f);
        dTitle.setTypeface(null, Typeface.BOLD);
        dTitle.setTextColor(UiHelper.TEXT_PRIMARY);
        dTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        dHdr.addView(dTitle);

        TextView scanBtn = new TextView(this);
        scanBtn.setText("↻ Scan");
        scanBtn.setTextSize(12f);
        scanBtn.setTypeface(null, Typeface.BOLD);
        scanBtn.setTextColor(UiHelper.ACCENT);
        scanBtn.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 5), UiHelper.dp(this, 10), UiHelper.dp(this, 5));
        scanBtn.setBackground(UiHelper.borderedRectPx(this, UiHelper.ACCENT_DIM, UiHelper.withAlpha(UiHelper.ACCENT, 110), 1, 10));
        scanBtn.setOnClickListener(v -> {
            ctrl.ensureClient().refreshDiscoveryNow();
            Toast.makeText(this, "Scanning Wi-Fi / Hotspot…", Toast.LENGTH_SHORT).show();
        });
        dHdr.addView(scanBtn);
        discCard.addView(dHdr);

        hostsListBox = new LinearLayout(this);
        hostsListBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams hlLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlLp.topMargin = UiHelper.dp(this, 8);
        hostsListBox.setLayoutParams(hlLp);
        discCard.addView(hostsListBox);
        contentHost.addView(discCard);

        // 3. Manual IP Connect card
        LinearLayout ipCard = makeCard();
        TextView ipTitle = new TextView(this);
        ipTitle.setText("Connect Manually by Host IP");
        ipTitle.setTextSize(14f);
        ipTitle.setTypeface(null, Typeface.BOLD);
        ipTitle.setTextColor(UiHelper.TEXT_PRIMARY);
        ipCard.addView(ipTitle);

        TextView ipHint = new TextView(this);
        ipHint.setText("If using a Hotspot and auto-scan is blocked, enter the Host IP shown on the host phone (e.g. 192.168.43.1).");
        ipHint.setTextSize(11.5f);
        ipHint.setTextColor(UiHelper.TEXT_SECONDARY);
        ipCard.addView(ipHint);

        LinearLayout ipRow = new LinearLayout(this);
        ipRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams irLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        irLp.topMargin = UiHelper.dp(this, 10);
        ipRow.setLayoutParams(irLp);

        ipEt = new EditText(this);
        ipEt.setHint("e.g. 192.168.43.1");
        ipEt.setSingleLine(true);
        ipEt.setTextColor(UiHelper.TEXT_PRIMARY);
        ipEt.setHintTextColor(UiHelper.TEXT_SECONDARY);
        ipEt.setBackground(UiHelper.borderedRectPx(this, UiHelper.BG_CARD, UiHelper.BORDER_SUBTLE, 1, 10));
        ipEt.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 8), UiHelper.dp(this, 12), UiHelper.dp(this, 8));
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(0, UiHelper.dp(this, 44), 1f);
        etLp.rightMargin = UiHelper.dp(this, 8);
        ipEt.setLayoutParams(etLp);
        ipRow.addView(ipEt);

        Button joinIpBtn = new Button(this);
        joinIpBtn.setAllCaps(false);
        joinIpBtn.setText("Join");
        joinIpBtn.setTypeface(null, Typeface.BOLD);
        joinIpBtn.setTextColor(Color.WHITE);
        joinIpBtn.setBackground(UiHelper.borderedRectPx(this, UiHelper.ACCENT, UiHelper.ACCENT, 0, 10));
        joinIpBtn.setLayoutParams(new LinearLayout.LayoutParams(UiHelper.dp(this, 80), UiHelper.dp(this, 44)));
        joinIpBtn.setOnClickListener(v -> {
            String raw = ipEt.getText().toString().trim();
            if (raw.isEmpty()) {
                Toast.makeText(this, "Enter Host IP first", Toast.LENGTH_SHORT).show();
                return;
            }
            String host = raw.replace("http://", "").replace("https://", "");
            int port = Protocol.TCP_PORT;
            int slash = host.indexOf('/');
            if (slash > 0) host = host.substring(0, slash);
            int colon = host.indexOf(':');
            if (colon > 0) {
                try { port = Integer.parseInt(host.substring(colon + 1)); } catch (Exception ignored) {}
                host = host.substring(0, colon);
            }
            ctrl.connectTo(host, port);
            Toast.makeText(this, "Connecting to " + host + "…", Toast.LENGTH_SHORT).show();
        });
        ipRow.addView(joinIpBtn);
        ipCard.addView(ipRow);
        contentHost.addView(ipCard);
    }

    private View makeSmallChip(String text, boolean rightGap, View.OnClickListener click) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(11.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(UiHelper.TEXT_PRIMARY);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(UiHelper.borderedRectPx(this, UiHelper.BG_CARD, UiHelper.BORDER_SUBTLE, 1, 10));
        tv.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 8), UiHelper.dp(this, 10), UiHelper.dp(this, 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (rightGap) lp.rightMargin = UiHelper.dp(this, 5);
        else lp.leftMargin = UiHelper.dp(this, 5);
        tv.setLayoutParams(lp);
        UiHelper.attachPressScale(tv);
        tv.setOnClickListener(click);
        return tv;
    }

    private TextView makeCtrlBtn(String text, float sp, int sizeDp, View.OnClickListener click) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(UiHelper.TEXT_PRIMARY);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(UiHelper.borderedRectPx(this, UiHelper.BG_CARD, UiHelper.BORDER_SUBTLE, 1, sizeDp / 2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(UiHelper.dp(this, sizeDp), UiHelper.dp(this, sizeDp));
        lp.leftMargin = UiHelper.dp(this, 5);
        lp.rightMargin = UiHelper.dp(this, 5);
        tv.setLayoutParams(lp);
        UiHelper.attachPressScale(tv);
        tv.setOnClickListener(click);
        return tv;
    }

    private void refreshAll() {
        updateHeader();
        if (activeTab == 0) {
            refreshHostCard();
            refreshNowPlaying();
            refreshMicBtn();
            refreshEqBtn();
            PartyServer s = ctrl.serverRef();
            refreshPeers(s != null ? s.getPeersSnapshot() : new ArrayList<PartyServer.PeerInfo>());
        } else {
            refreshClientCard();
            refreshHostsList();
        }
    }

    private void updateHeader() {
        boolean active = PartySyncController.isSessionActive();
        headerIconIv.setImageDrawable(UiHelper.makeMusicShareDrawable(this, 24,
                active ? UiHelper.ACCENT : UiHelper.TEXT_PRIMARY, active));
        if (ctrl.isHosting()) {
            headerCountTv.setText("HOST " + ctrl.getConnectedCount() + "/20");
            headerCountTv.setTextColor(Color.rgb(34, 197, 94));
        } else if (ctrl.isReceiving()) {
            headerCountTv.setText("SPEAKER");
            headerCountTv.setTextColor(Color.rgb(34, 197, 94));
        } else {
            headerCountTv.setText("UP TO 20");
            headerCountTv.setTextColor(UiHelper.ACCENT);
        }
    }

    private void refreshHostCard() {
        if (hostToggleBtn == null) return;
        boolean hosting = ctrl.isHosting();
        if (hosting) {
            hostToggleBtn.setText("⏹ Stop Party Host");
            hostToggleBtn.setTextColor(Color.WHITE);
            hostToggleBtn.setBackground(UiHelper.borderedRectPx(this, Color.rgb(220, 38, 38), Color.rgb(248, 113, 113), 1, 14));
            String ip = NetUtil.getPrimaryIp(this);
            hostIpTv.setTextColor(Color.rgb(34, 197, 94));
            int port = ctrl.serverRef() != null ? ctrl.serverRef().getActivePort() : Protocol.TCP_PORT;
            if (ip.isEmpty()) {
                hostIpTv.setText("● LIVE — Turn ON Wi-Fi or Portable Hotspot for friends to join");
                hostUrlTv.setVisibility(View.GONE);
            } else {
                hostIpTv.setText("● LIVE — Host IP: " + ip + "  (Port " + port + ")");
                hostUrlTv.setVisibility(View.VISIBLE);
                hostUrlTv.setText("Browser Speaker Link: http://" + ip + ":" + port + "  (Tap to copy)");
            }
        } else {
            hostToggleBtn.setText("Start Party Host (Up to 20 Speakers)");
            hostToggleBtn.setTextColor(Color.WHITE);
            hostToggleBtn.setBackground(UiHelper.borderedRectPx(this, UiHelper.ACCENT, UiHelper.ACCENT, 0, 14));
            String ip = NetUtil.getPrimaryIp(this);
            String err = ctrl.getLastStartError();
            if (err != null && !err.isEmpty()) {
                hostIpTv.setText("⚠ " + err);
                hostIpTv.setTextColor(Color.rgb(248, 113, 113));
            } else {
                hostIpTv.setText(ip.isEmpty() ? "Turn ON Wi-Fi or Hotspot first" : "Ready on " + ip);
                hostIpTv.setTextColor(UiHelper.TEXT_PRIMARY);
            }
            hostUrlTv.setVisibility(View.GONE);
        }
    }

    private void refreshNowPlaying() {
        if (hostTitleTv == null) return;
        VideoItem cur = ctrl.player.getCurrentSong();
        if (cur == null) {
            hostTitleTv.setText("No song selected");
            hostArtistTv.setText("Tap Pick Song or play in iPlay first");
            hostSeek.setMax(100);
            hostSeek.setProgress(0);
            hostTimeTv.setText("0:00");
            hostDurTv.setText("0:00");
        } else {
            String t = (cur.title != null && !cur.title.isEmpty()) ? cur.title : cur.displayName;
            hostTitleTv.setText(t != null ? t : "Music");
            hostArtistTv.setText((cur.artist != null && !cur.artist.isEmpty()) ? cur.artist : "iPlay Music");
            long dur = Math.max(1000L, cur.durationMs);
            hostSeek.setMax((int) dur);
            hostDurTv.setText(formatMs(dur));
        }
        playPauseBtn.setText(ctrl.player.isPlaying() ? "\u275A\u275A" : "\u25B6");
        playPauseBtn.setTextSize(ctrl.player.isPlaying() ? 14f : 18f);
        playPauseBtn.setBackground(UiHelper.borderedRectPx(this, UiHelper.ACCENT, UiHelper.ACCENT, 0, 28));
        playPauseBtn.setTextColor(Color.WHITE);
        shuffleBtn.setTextColor(ctrl.player.shuffle ? UiHelper.ACCENT : UiHelper.TEXT_SECONDARY);
        repeatBtn.setText(ctrl.player.repeatMode == 2 ? "RPT1" : (ctrl.player.repeatMode == 1 ? "RPT" : "OFF"));
        repeatBtn.setTextColor(ctrl.player.repeatMode > 0 ? UiHelper.ACCENT : UiHelper.TEXT_SECONDARY);
    }

    private void updateHostProgress() {
        if (hostSeek == null || userSeeking) return;
        if (!ctrl.player.hasTrack()) return;
        long pos = ctrl.player.getPositionMs();
        long dur = ctrl.player.getDurationMs();
        if (dur > 0) hostSeek.setMax((int) dur);
        hostSeek.setProgress((int) Math.min(pos, hostSeek.getMax()));
        hostTimeTv.setText(formatMs(pos));
    }

    private void refreshMicBtn() {
        if (micBtn == null) return;
        if (ctrl.player.micActive) {
            micBtn.setText("🎙 Live Mic ON (Tap to stop)");
            micBtn.setTextColor(Color.WHITE);
            micBtn.setBackground(UiHelper.borderedRectPx(this, Color.rgb(220, 38, 38), Color.rgb(248, 113, 113), 1, 12));
        } else {
            micBtn.setText("🎙 Live Mic");
            micBtn.setTextColor(UiHelper.TEXT_PRIMARY);
            micBtn.setBackground(UiHelper.borderedRectPx(this, UiHelper.BG_CARD, UiHelper.BORDER_SUBTLE, 1, 12));
        }
    }

    private void refreshEqBtn() {
        if (eqBtn == null) return;
        boolean on = ctrl.player.eq.enabled;
        eqBtn.setText(on ? ("EQ: " + ctrl.player.eq.getMatchingPresetName()) : "EQ: Off");
        eqBtn.setTextColor(on ? UiHelper.ACCENT : UiHelper.TEXT_PRIMARY);
        eqBtn.setBackground(UiHelper.borderedRectPx(this, on ? UiHelper.ACCENT_DIM : UiHelper.BG_CARD,
                on ? UiHelper.withAlpha(UiHelper.ACCENT, 120) : UiHelper.BORDER_SUBTLE, 1, 12));
    }

    private void refreshPeers(List<PartyServer.PeerInfo> peers) {
        if (isFinishing() || isDestroyed()) return;
        if (peersListBox == null || peersHeaderTv == null) return;
        peersHeaderTv.setText("Connected Speakers (" + peers.size() + "/20)");
        peersListBox.removeAllViews();
        if (peers.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(ctrl.isHosting()
                    ? "Waiting for speakers… Open iPlay → Music Share → Join Speaker on other phones (or open the browser link)."
                    : "Tap Start Party Host above to accept up to 20 speakers.");
            empty.setTextSize(12f);
            empty.setTextColor(UiHelper.TEXT_SECONDARY);
            peersListBox.addView(empty);
            return;
        }
        for (final PartyServer.PeerInfo p : peers) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setBackground(UiHelper.borderedRectPx(this, UiHelper.BG_CARD, UiHelper.BORDER_SUBTLE, 1, 12));
            row.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 8), UiHelper.dp(this, 10), UiHelper.dp(this, 8));
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = UiHelper.dp(this, 8);
            row.setLayoutParams(rLp);

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView nameTv = new TextView(this);
            nameTv.setText((p.web ? "🌐 " : "📱 ") + p.name + "  (" + p.ip + ")");
            nameTv.setTextSize(13f);
            nameTv.setTypeface(null, Typeface.BOLD);
            nameTv.setTextColor(UiHelper.TEXT_PRIMARY);
            nameTv.setSingleLine(true);
            nameTv.setEllipsize(TextUtils.TruncateAt.END);
            nameTv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(nameTv);

            TextView muteTv = new TextView(this);
            muteTv.setText(p.muted ? "Unmute" : "Mute");
            muteTv.setTextSize(11f);
            muteTv.setTextColor(p.muted ? Color.rgb(248, 113, 113) : UiHelper.TEXT_PRIMARY);
            muteTv.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 4), UiHelper.dp(this, 8), UiHelper.dp(this, 4));
            muteTv.setOnClickListener(v -> ctrl.setPeerVolume(p.id, p.volume, !p.muted));
            top.addView(muteTv);

            TextView kickTv = new TextView(this);
            kickTv.setText("✕");
            kickTv.setTextSize(13f);
            kickTv.setTextColor(Color.rgb(248, 113, 113));
            kickTv.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 4), UiHelper.dp(this, 4), UiHelper.dp(this, 4));
            kickTv.setOnClickListener(v -> ctrl.disconnectPeer(p.id));
            top.addView(kickTv);
            row.addView(top);

            SeekBar sb = new SeekBar(this);
            sb.setMax(100);
            sb.setProgress(p.muted ? 0 : p.volume);
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar seekBar, int val, boolean fromUser) {}
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {
                    ctrl.setPeerVolume(p.id, seekBar.getProgress(), seekBar.getProgress() == 0);
                }
            });
            row.addView(sb);
            peersListBox.addView(row);
        }
    }

    private void refreshClientCard() {
        if (clientConnCard == null) return;
        PartyClient c = ctrl.getClient();
        boolean conn = c != null && c.isConnected();
        clientConnCard.setVisibility(conn ? View.VISIBLE : View.GONE);
        if (!conn) return;
        clientHostTv.setText("● CONNECTED TO " + (c.hostName.isEmpty() ? c.connectedHostIp : c.hostName));
        clientSongTv.setText(c.title.isEmpty() ? "Waiting for music…" : c.title);
        clientArtistTv.setText((c.artist.isEmpty() ? "iPlay Host" : c.artist) + (c.playing ? " • Playing live" : " • Paused"));
        clientVolSeek.setProgress(c.getLocalVolumePercent());
        clientVolLbl.setText(c.getLocalVolumePercent() + "%");
        updateClientStatusTick();
    }

    private void updateClientStatusTick() {
        PartyClient c = ctrl.getClient();
        if (c == null || !c.isConnected() || clientSyncTv == null) return;
        String lock = c.locked ? "LOCKED" : "SYNCING";
        clientSyncTv.setText(String.format(Locale.US, "%s • drift %.0f ms • buffer %d pkts%s",
                lock, c.syncErrorMs, c.bufferedPackets, c.micDucking ? " • 🎙 Host speaking" : ""));
    }

    private void refreshHostsList() {
        if (hostsListBox == null) return;
        hostsListBox.removeAllViews();
        if (lastHosts.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No hosts found yet. Make sure the host tapped Start Party Host on the same Wi-Fi/Hotspot, or type the IP below.");
            empty.setTextSize(12f);
            empty.setTextColor(UiHelper.TEXT_SECONDARY);
            hostsListBox.addView(empty);
            return;
        }
        for (final PartyClient.DiscoveredHost h : lastHosts) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(UiHelper.borderedRectPx(this, UiHelper.BG_CARD, UiHelper.BORDER_SUBTLE, 1, 12));
            row.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = UiHelper.dp(this, 8);
            row.setLayoutParams(rLp);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView n = new TextView(this);
            n.setText(h.name);
            n.setTextSize(14f);
            n.setTypeface(null, Typeface.BOLD);
            n.setTextColor(UiHelper.TEXT_PRIMARY);
            col.addView(n);

            TextView s = new TextView(this);
            s.setText(h.ip + " • " + h.clients + "/" + h.maxClients + " speakers");
            s.setTextSize(11.5f);
            s.setTextColor(UiHelper.TEXT_SECONDARY);
            col.addView(s);
            row.addView(col);

            TextView join = new TextView(this);
            join.setText("Join");
            join.setTextSize(12.5f);
            join.setTypeface(null, Typeface.BOLD);
            join.setTextColor(Color.WHITE);
            join.setBackground(UiHelper.borderedRectPx(this, UiHelper.ACCENT, UiHelper.ACCENT, 0, 10));
            join.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 7), UiHelper.dp(this, 16), UiHelper.dp(this, 7));
            row.addView(join);

            row.setOnClickListener(v -> {
                ctrl.connectTo(h.ip, h.port);
                Toast.makeText(this, "Joining " + h.name + "…", Toast.LENGTH_SHORT).show();
            });
            hostsListBox.addView(row);
        }
    }

    private void toggleOnlineLinkShare() {
        com.buddyapps.iplay.PartySyncManager mgr = com.buddyapps.iplay.PartySyncManager.getActiveInstance();
        if (mgr != null && mgr.isHost() && mgr.isOnlineMode()) {
            mgr.stopAll();
            onlineMgr = null;
            refreshOnlineShareCard();
            Toast.makeText(this, "Online link share stopped", Toast.LENGTH_SHORT).show();
            return;
        }
        List<VideoItem> srcQueue = new ArrayList<>();
        int startIdx = 0;
        if (ctrl.player.hasTrack()) {
            synchronized (ctrl.player.queue) {
                srcQueue.addAll(ctrl.player.queue);
            }
            startIdx = Math.max(0, ctrl.player.index);
        } else {
            srcQueue.addAll(PartySyncController.getLibrarySongs());
        }
        if (srcQueue.isEmpty()) {
            Toast.makeText(this, "Pick or play a song first to share online", Toast.LENGTH_SHORT).show();
            return;
        }
        onlineMgr = new com.buddyapps.iplay.PartySyncManager(this);
        onlineMgr.setListener(new com.buddyapps.iplay.PartySyncManager.Listener() {
            @Override public void onStateChanged() {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    refreshOnlineShareCard();
                });
            }
            @Override public void onHostsDiscovered(List<com.buddyapps.iplay.PartySyncManager.DiscoveredHost> hosts) {}
            @Override public void onLog(String msg) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (onlineStatusTv != null && msg != null) onlineStatusTv.setText(msg);
                    refreshOnlineShareCard();
                });
            }
        });
        onlineMgr.startOnlineHost(srcQueue, startIdx);
        refreshOnlineShareCard();
        Toast.makeText(this, "Starting Online Party Link…", Toast.LENGTH_SHORT).show();
    }

    private void refreshOnlineShareCard() {
        if (onlineToggleBtn == null) return;
        com.buddyapps.iplay.PartySyncManager mgr = com.buddyapps.iplay.PartySyncManager.getActiveInstance();
        boolean active = mgr != null && mgr.isHost() && mgr.isOnlineMode();
        if (active) {
            onlineToggleBtn.setText("Stop Online Link Share");
            onlineToggleBtn.setTextColor(Color.WHITE);
            onlineToggleBtn.setBackground(UiHelper.borderedRectPx(this, Color.rgb(190, 45, 55), Color.rgb(248, 113, 113), 1, 12));
            String url = mgr.getOnlineShareWebUrl();
            if (onlineUrlTv != null) {
                onlineUrlTv.setVisibility(View.VISIBLE);
                onlineUrlTv.setText(url);
            }
            if (onlineStatusTv != null && onlineStatusTv.getText().length() == 0) {
                onlineStatusTv.setText("● Room " + mgr.getOnlineRoomCode() + " live worldwide!");
            }
        } else {
            onlineToggleBtn.setText("🌐 Start Online Link Share");
            onlineToggleBtn.setTextColor(Color.parseColor("#041219"));
            onlineToggleBtn.setBackground(UiHelper.roundRectPx(this, Color.parseColor("#22D3EE"), 12));
            if (onlineUrlTv != null) onlineUrlTv.setVisibility(View.GONE);
            if (onlineStatusTv != null) onlineStatusTv.setText("Share a public link — works over 4G/5G & any browser.");
        }
    }

    private void copyOnlineUrl() {
        com.buddyapps.iplay.PartySyncManager mgr = com.buddyapps.iplay.PartySyncManager.getActiveInstance();
        if (mgr == null || !mgr.isOnlineMode()) {
            Toast.makeText(this, "Start Online Link Share first", Toast.LENGTH_SHORT).show();
            return;
        }
        String url = mgr.getOnlineShareWebUrl();
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("iPlay Online Party", url));
        Toast.makeText(this, "Copied: " + url, Toast.LENGTH_SHORT).show();
    }

    private void shareOnlineUrl(boolean whatsappOnly) {
        com.buddyapps.iplay.PartySyncManager mgr = com.buddyapps.iplay.PartySyncManager.getActiveInstance();
        if (mgr == null || !mgr.isOnlineMode()) {
            Toast.makeText(this, "Start Online Link Share first", Toast.LENGTH_SHORT).show();
            return;
        }
        String url = mgr.getOnlineShareWebUrl();
        String msg = "🎵 Listen live with me on iPlay Party Sync (no app needed!):\n" + url;
        android.content.Intent si = new android.content.Intent(android.content.Intent.ACTION_SEND);
        si.setType("text/plain");
        si.putExtra(android.content.Intent.EXTRA_TEXT, msg);
        if (whatsappOnly) si.setPackage("com.whatsapp");
        try {
            startActivity(whatsappOnly ? si : android.content.Intent.createChooser(si, "Share iPlay Online Party Link"));
        } catch (Throwable ignored) {
            startActivity(android.content.Intent.createChooser(si.setPackage(null), "Share iPlay Online Party Link"));
        }
    }

    private void showCustomOnlineWebUrlDialog() {
        final EditText et = new EditText(this);
        et.setHint("https://your-site.netlify.app");
        et.setText(com.buddyapps.iplay.PartySyncManager.getSavedOnlineWebBase(this).replace("party.html?room=", ""));
        et.setSingleLine(true);
        et.setTextColor(UiHelper.TEXT_PRIMARY);
        et.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 12), UiHelper.dp(this, 14), UiHelper.dp(this, 12));
        new AlertDialog.Builder(this)
                .setTitle("🌐 Online Party Website URL")
                .setMessage("Paste your Netlify Drop / Cloudflare Pages / GitHub Pages URL hosting party.html (leave empty for default GitHub Pages).")
                .setView(et)
                .setPositiveButton("Save", (d, w) -> {
                    String val = et.getText() != null ? et.getText().toString().trim() : "";
                    com.buddyapps.iplay.PartySyncManager.setSavedOnlineWebBase(this, val);
                    refreshOnlineShareCard();
                    Toast.makeText(this, "Online share URL updated!", Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("Reset Default", (d, w) -> {
                    com.buddyapps.iplay.PartySyncManager.setSavedOnlineWebBase(this, "");
                    refreshOnlineShareCard();
                    Toast.makeText(this, "Reset to default GitHub Pages URL", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openNetlifyDrop() {
        try {
            android.content.Intent bi = new android.content.Intent(
                    android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://app.netlify.com/drop"));
            startActivity(bi);
        } catch (Throwable ignored) {
            Toast.makeText(this, "Open https://app.netlify.com/drop in your browser", Toast.LENGTH_LONG).show();
        }
    }

    private void copyHostUrl() {
        String ip = NetUtil.getPrimaryIp(this);
        if (ip.isEmpty()) return;
        int port = ctrl.serverRef() != null ? ctrl.serverRef().getActivePort() : Protocol.TCP_PORT;
        String url = "http://" + ip + ":" + port;
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("iPlay Music Share", url));
        Toast.makeText(this, "Copied: " + url, Toast.LENGTH_SHORT).show();
    }

    private void toggleMic() {
        if (ctrl.player.micActive) {
            ctrl.player.stopMic();
            return;
        }
        if (!ctrl.isHosting()) {
            Toast.makeText(this, "Start Party Host first to use Live Mic", Toast.LENGTH_SHORT).show();
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        if (!ctrl.player.startMic()) {
            Toast.makeText(this, "Could not start microphone", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MIC && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            if (ctrl.isHosting()) ctrl.player.startMic();
        }
    }

    private void showRenameDialog() {
        final EditText et = new EditText(this);
        et.setText(NetUtil.getDeviceName(this));
        et.setSingleLine(true);
        new AlertDialog.Builder(this)
                .setTitle("Your Party Device Name")
                .setView(et)
                .setPositiveButton("Save", (d, w) -> {
                    String n = et.getText().toString().trim();
                    if (!n.isEmpty()) {
                        ctrl.updateHostName(n);
                        Toast.makeText(this, "Saved: " + n, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showEqDialog() {
        String[] options = new String[EqualizerDsp.PRESET_NAMES.length + 1];
        options[0] = "Off (Bypass EQ)";
        for (int i = 0; i < EqualizerDsp.PRESET_NAMES.length; i++) options[i + 1] = EqualizerDsp.PRESET_NAMES[i];
        new AlertDialog.Builder(this)
                .setTitle("Party Stream Equalizer (All Speakers)")
                .setItems(options, (d, which) -> {
                    if (which == 0) ctrl.player.setEqEnabled(false);
                    else {
                        ctrl.player.setEqEnabled(true);
                        ctrl.player.setEqPreset(which - 1);
                    }
                    refreshEqBtn();
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showSongPicker() {
        final List<VideoItem> all = PartySyncController.getLibrarySongs();
        if (all.isEmpty()) {
            Toast.makeText(this, "No local songs loaded yet. Open iPlay Music tab to scan.", Toast.LENGTH_LONG).show();
            return;
        }
        final List<VideoItem> filtered = new ArrayList<>(all);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 10), UiHelper.dp(this, 14), UiHelper.dp(this, 6));

        EditText search = new EditText(this);
        search.setHint("Search songs…");
        search.setSingleLine(true);
        box.addView(search);

        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        sv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 360)));
        box.addView(sv);

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Pick Song to Share (" + all.size() + ")")
                .setView(box)
                .setNegativeButton("Close", null)
                .create();

        Runnable render = () -> {
            list.removeAllViews();
            int limit = Math.min(filtered.size(), 150);
            for (int i = 0; i < limit; i++) {
                final int idx = i;
                final VideoItem vi = filtered.get(i);
                TextView tv = new TextView(this);
                String t = (vi.title != null && !vi.title.isEmpty()) ? vi.title : vi.displayName;
                String a = (vi.artist != null && !vi.artist.isEmpty()) ? (" — " + vi.artist) : "";
                tv.setText((t != null ? t : "Track") + a);
                tv.setTextSize(13.5f);
                tv.setTextColor(UiHelper.TEXT_PRIMARY);
                tv.setSingleLine(true);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                tv.setPadding(UiHelper.dp(this, 6), UiHelper.dp(this, 11), UiHelper.dp(this, 6), UiHelper.dp(this, 11));
                tv.setOnClickListener(v -> {
                    if (!ctrl.isHosting()) ctrl.startHosting();
                    ctrl.player.setQueue(new ArrayList<>(filtered), idx, 0L, true);
                    dlg.dismiss();
                    refreshAll();
                });
                list.addView(tv);
                list.addView(UiHelper.makeDivider(this));
            }
        };
        render.run();

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s.toString().trim().toLowerCase(Locale.US);
                filtered.clear();
                for (VideoItem vi : all) {
                    String t = (vi.title != null ? vi.title : "") + " " + (vi.artist != null ? vi.artist : "") + " " + (vi.displayName != null ? vi.displayName : "");
                    if (q.isEmpty() || t.toLowerCase(Locale.US).contains(q)) filtered.add(vi);
                }
                render.run();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        dlg.show();
    }

    private static String formatMs(long ms) {
        if (ms < 0) ms = 0;
        long s = ms / 1000L;
        return String.format(Locale.US, "%d:%02d", s / 60L, s % 60L);
    }
}
