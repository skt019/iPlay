package com.buddyapps.iplay;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import android.util.Log;
import java.io.IOException;
import java.io.InputStream;

/**
 * Full-featured Dolby Atmos Studio panel (Profiles, Night Mode, Surround,
 * Bass Boost, Dialogue Clarity, Volume Boost 100-150%, 3D Reverb, 5-Band EQ).
 */
public class DolbyDialogHelper {
    private static volatile java.lang.ref.WeakReference<UniversalPlayer> sActiveTestPlayer = null;

    /** Keeps any currently playing Sound Lab 7.1 Test WAV live-synced when sliders/engines/routes change. */
    public static void syncActiveTestPlayer(DolbyAudioEngine engine) {
        java.lang.ref.WeakReference<UniversalPlayer> ref = sActiveTestPlayer;
        if (ref == null || engine == null) return;
        UniversalPlayer p = ref.get();
        if (p == null) {
            sActiveTestPlayer = null;
            return;
        }
        try {
            p.ensureSoundLabDspActive(engine, true);
            engine.applySpeakerBalance(p);
        } catch (Throwable ignored) {}
    }
    private static final String[] EQ_LABELS = {"60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz"};

    public static ScrollView buildPanelView(
            final Activity activity,
            final DolbyAudioEngine engine,
            final int audioSessionId,
            final Runnable onStateChanged,
            final Runnable onClose) {

        ScrollView scroll = new ScrollView(activity);
        scroll.setBackground(UiHelper.borderedRectPx(
                activity, UiHelper.BG_MODAL, UiHelper.ACCENT_DIM, 1, 16));

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(activity, 16);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        // Header
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleBox = new LinearLayout(activity);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(activity);
        title.setText("🎛 " + engine.getSoundEngine());
        title.setTextSize(17);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(UiHelper.TEXT_PRIMARY);
        titleBox.addView(title);

        final TextView statusTv = new TextView(activity);
        statusTv.setText(engine.getSystemSpatialStatus());
        statusTv.setTextSize(12);
        statusTv.setTextColor(UiHelper.ACCENT);
        titleBox.addView(statusTv);
        header.addView(titleBox);

        TextView labChip = UiHelper.makePill(activity, "Sound Lab", false);
        labChip.setTextSize(10.5f);
        LinearLayout.LayoutParams lcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lcLp.rightMargin = UiHelper.dp(activity, 8);
        labChip.setLayoutParams(lcLp);
        labChip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (onClose != null) onClose.run();
                showSoundLabDialog(activity, engine, audioSessionId, onStateChanged);
            }
        });
        header.addView(labChip);

        Switch masterSwitch = new Switch(activity);
        UiHelper.styleHighContrastSwitch(masterSwitch, activity);
        masterSwitch.setChecked(engine.isAtmosEnabled());
        header.addView(masterSwitch);
        root.addView(header);

        DolbyAudioEngine.OutputRouteInfo routeInfo = engine.getActiveOutputRoute();
        TextView routeBanner = new TextView(activity);
        routeBanner.setText(routeInfo.isBluetooth
                ? "🎧 Bluetooth Active: " + routeInfo.deviceName + " (Clear 3D Tuned)"
                : (routeInfo.isHeadphones
                        ? "🎧 Wired Audio: " + routeInfo.deviceName
                        : "🔊 Output: " + routeInfo.deviceName));
        routeBanner.setTextSize(11.5f);
        routeBanner.setTypeface(null, Typeface.BOLD);
        routeBanner.setTextColor(routeInfo.isBluetooth ? UiHelper.GREEN : UiHelper.TEXT_SECONDARY);
        routeBanner.setBackground(UiHelper.borderedRectPx(
                activity, UiHelper.BG_ELEVATED,
                routeInfo.isBluetooth ? UiHelper.GREEN : UiHelper.BORDER_SUBTLE, 1, 10));
        routeBanner.setPadding(UiHelper.dp(activity, 10), UiHelper.dp(activity, 7),
                UiHelper.dp(activity, 10), UiHelper.dp(activity, 7));
        LinearLayout.LayoutParams rbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rbLp.topMargin = UiHelper.dp(activity, 10);
        routeBanner.setLayoutParams(rbLp);
        root.addView(routeBanner);

        // Sound Profile chips (2 rows of 4 for crisp spacing across 8 studio profiles)
        addSectionLabel(activity, root, "Sound Profile (8 Studio Modes)");
        LinearLayout profileRow1 = new LinearLayout(activity);
        profileRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout profileRow2 = new LinearLayout(activity);
        profileRow2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams pr2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pr2Lp.topMargin = UiHelper.dp(activity, 5);
        profileRow2.setLayoutParams(pr2Lp);

        final TextView[] profileButtons = new TextView[DolbyAudioEngine.PROFILES.length];
        final SeekBar[] eqBars = new SeekBar[5];
        final TextView[] eqValTvs = new TextView[5];

        for (int i = 0; i < DolbyAudioEngine.PROFILES.length; i++) {
            final String prof = DolbyAudioEngine.PROFILES[i];
            boolean selected = prof.equals(engine.getProfile());
            TextView pill = UiHelper.makePill(activity, prof, selected);
            pill.setTextSize(10.5f);
            pill.setSingleLine(true);
            pill.setPadding(UiHelper.dp(activity, 3), UiHelper.dp(activity, 6),
                    UiHelper.dp(activity, 3), UiHelper.dp(activity, 6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i % 4 > 0) lp.leftMargin = UiHelper.dp(activity, 4);
            pill.setLayoutParams(lp);
            profileButtons[i] = pill;
            pill.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    engine.setProfile(prof);
                    updateProfilePills(activity, profileButtons, prof);
                    syncEqSliders(engine, eqBars, eqValTvs);
                    statusTv.setText(engine.getSystemSpatialStatus());
                    if (onStateChanged != null) onStateChanged.run();
                }
            });
            if (i < 4) profileRow1.addView(pill);
            else profileRow2.addView(pill);
        }
        root.addView(profileRow1);
        root.addView(profileRow2);

        // Dolby Atmos 7.1 Surround toggle
        LinearLayout atmos71Row = new LinearLayout(activity);
        atmos71Row.setOrientation(LinearLayout.HORIZONTAL);
        atmos71Row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams a71Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        a71Lp.topMargin = UiHelper.dp(activity, 12);
        atmos71Row.setLayoutParams(a71Lp);

        LinearLayout a71Col = new LinearLayout(activity);
        a71Col.setOrientation(LinearLayout.VERTICAL);
        a71Col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView a71Title = new TextView(activity);
        a71Title.setText("Dolby Atmos 7.1 Surround");
        a71Title.setTextColor(UiHelper.TEXT_PRIMARY);
        a71Title.setTextSize(13);
        a71Col.addView(a71Title);
        TextView a71Sub = new TextView(activity);
        a71Sub.setText("7.1 channel wide cinema virtual soundstage");
        a71Sub.setTextColor(UiHelper.TEXT_SECONDARY);
        a71Sub.setTextSize(11);
        a71Col.addView(a71Sub);
        atmos71Row.addView(a71Col);

        Switch a71Switch = new Switch(activity);
        UiHelper.styleHighContrastSwitch(a71Switch, activity);
        a71Switch.setChecked(engine.isAtmos71Enabled());
        atmos71Row.addView(a71Switch);
        root.addView(atmos71Row);

        // 7.1 Speaker Setup Card
        LinearLayout spkCard = new LinearLayout(activity);
        spkCard.setOrientation(LinearLayout.HORIZONTAL);
        spkCard.setGravity(Gravity.CENTER_VERTICAL);
        spkCard.setBackground(UiHelper.borderedRectPx(
                activity, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 10));
        int spPad = UiHelper.dp(activity, 10);
        spkCard.setPadding(spPad, spPad, spPad, spPad);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        spLp.topMargin = UiHelper.dp(activity, 8);
        spkCard.setLayoutParams(spLp);

        LinearLayout spkCol = new LinearLayout(activity);
        spkCol.setOrientation(LinearLayout.VERTICAL);
        spkCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView spkTitle = new TextView(activity);
        spkTitle.setText("7.1 Speaker Setup");
        spkTitle.setTextColor(UiHelper.TEXT_PRIMARY);
        spkTitle.setTextSize(13);
        spkTitle.setTypeface(null, Typeface.BOLD);
        spkCol.addView(spkTitle);
        final TextView spkSub = new TextView(activity);
        spkSub.setText(engine.getSpeakerSummary());
        spkSub.setTextColor(UiHelper.ACCENT);
        spkSub.setTextSize(11);
        spkCol.addView(spkSub);
        spkCard.addView(spkCol);

        TextView spkAction = new TextView(activity);
        spkAction.setText("Set Speakers ›");
        spkAction.setTextColor(UiHelper.ACCENT);
        spkAction.setTextSize(12);
        spkAction.setTypeface(null, Typeface.BOLD);
        spkCard.addView(spkAction);

        spkCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSpeakerSetupDialog(activity, engine, new Runnable() {
                    @Override
                    public void run() {
                        spkSub.setText(engine.getSpeakerSummary());
                        statusTv.setText(engine.getSystemSpatialStatus());
                        if (onStateChanged != null) onStateChanged.run();
                    }
                });
            }
        });
        root.addView(spkCard);

        // 7.1 Virtual Effect Mode
        addSectionLabel(activity, root, "7.1 Virtual Effect Mode");
        LinearLayout vModeRow = new LinearLayout(activity);
        vModeRow.setOrientation(LinearLayout.HORIZONTAL);
        final TextView[] vModeBtns = new TextView[DolbyAudioEngine.VIRTUAL_MODES.length];
        for (int i = 0; i < DolbyAudioEngine.VIRTUAL_MODES.length; i++) {
            final int idx = i;
            TextView pill = UiHelper.makePill(
                    activity, DolbyAudioEngine.VIRTUAL_MODES[i], engine.getVirtualModeIndex() == i);
            pill.setTextSize(11);
            pill.setPadding(UiHelper.dp(activity, 4), UiHelper.dp(activity, 6),
                    UiHelper.dp(activity, 4), UiHelper.dp(activity, 6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = UiHelper.dp(activity, 5);
            pill.setLayoutParams(lp);
            vModeBtns[i] = pill;
            pill.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    engine.setVirtualModeIndex(idx);
                    for (int j = 0; j < vModeBtns.length; j++) {
                        boolean sel = j == idx;
                        vModeBtns[j].setTextColor(sel
                                ? (UiHelper.isLightTheme(activity) ? 0xFFFFFFFF : UiHelper.BG_DARK)
                                : UiHelper.TEXT_SECONDARY);
                        vModeBtns[j].setBackground(sel
                                ? UiHelper.roundRectPx(activity, UiHelper.ACCENT, 18)
                                : UiHelper.borderedRectPx(activity, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 18));
                    }
                    if (onStateChanged != null) onStateChanged.run();
                }
            });
            vModeRow.addView(pill);
        }
        root.addView(vModeRow);

        // Digital Multi-Band Mastering (DynamicsProcessing MBC + Limiter)
        LinearLayout mbcRow = new LinearLayout(activity);
        mbcRow.setOrientation(LinearLayout.HORIZONTAL);
        mbcRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams mbcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mbcLp.topMargin = UiHelper.dp(activity, 10);
        mbcRow.setLayoutParams(mbcLp);

        LinearLayout mbcCol = new LinearLayout(activity);
        mbcCol.setOrientation(LinearLayout.VERTICAL);
        mbcCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView mbcTitle = new TextView(activity);
        mbcTitle.setText("Digital Studio Mastering (MBC + Limiter)");
        mbcTitle.setTextColor(UiHelper.TEXT_PRIMARY);
        mbcTitle.setTextSize(13);
        mbcCol.addView(mbcTitle);
        TextView mbcSub = new TextView(activity);
        mbcSub.setText("3-band dynamics enhancer & anti-distortion limiter");
        mbcSub.setTextColor(UiHelper.TEXT_SECONDARY);
        mbcSub.setTextSize(11);
        mbcCol.addView(mbcSub);
        mbcRow.addView(mbcCol);

        Switch mbcSwitch = new Switch(activity);
        UiHelper.styleHighContrastSwitch(mbcSwitch, activity);
        mbcSwitch.setChecked(engine.isStudioMbcEnabled());
        mbcSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                engine.setStudioMbcEnabled(isChecked);
                if (onStateChanged != null) onStateChanged.run();
            }
        });
        mbcRow.addView(mbcSwitch);
        root.addView(mbcRow);

        // Bluetooth Binaural & Acoustic Optimizer toggle
        LinearLayout btRow = new LinearLayout(activity);
        btRow.setOrientation(LinearLayout.HORIZONTAL);
        btRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams btLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btLp.topMargin = UiHelper.dp(activity, 10);
        btRow.setLayoutParams(btLp);

        LinearLayout btCol = new LinearLayout(activity);
        btCol.setOrientation(LinearLayout.VERTICAL);
        btCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView btTitle = new TextView(activity);
        btTitle.setText("Bluetooth 3D Binaural Tuning");
        btTitle.setTextColor(UiHelper.TEXT_PRIMARY);
        btTitle.setTextSize(13);
        btCol.addView(btTitle);
        TextView btSub = new TextView(activity);
        btSub.setText("Auto-engages Binaural 3D, bass & clarity over Bluetooth");
        btSub.setTextColor(UiHelper.TEXT_SECONDARY);
        btSub.setTextSize(11);
        btCol.addView(btSub);
        btRow.addView(btCol);

        Switch btSwitch = new Switch(activity);
        UiHelper.styleHighContrastSwitch(btSwitch, activity);
        btSwitch.setChecked(engine.isBluetoothAtmosBoostEnabled());
        btSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                engine.setBluetoothAtmosBoostEnabled(isChecked);
                statusTv.setText(engine.getSystemSpatialStatus());
                if (onStateChanged != null) onStateChanged.run();
            }
        });
        btRow.addView(btSwitch);
        root.addView(btRow);

        a71Switch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                engine.setAtmos71Enabled(isChecked);
                statusTv.setText(engine.getSystemSpatialStatus());
                if (onStateChanged != null) onStateChanged.run();
            }
        });

        // Night Mode toggle
        LinearLayout nightRow = new LinearLayout(activity);
        nightRow.setOrientation(LinearLayout.HORIZONTAL);
        nightRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams nrLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nrLp.topMargin = UiHelper.dp(activity, 12);
        nightRow.setLayoutParams(nrLp);

        LinearLayout nightCol = new LinearLayout(activity);
        nightCol.setOrientation(LinearLayout.VERTICAL);
        nightCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView nightTitle = new TextView(activity);
        nightTitle.setText("Night Mode (Volume Leveler)");
        nightTitle.setTextColor(UiHelper.TEXT_PRIMARY);
        nightTitle.setTextSize(13);
        nightCol.addView(nightTitle);
        TextView nightSub = new TextView(activity);
        nightSub.setText("Softens loud booms & boosts quiet dialogue");
        nightSub.setTextColor(UiHelper.TEXT_SECONDARY);
        nightSub.setTextSize(11);
        nightCol.addView(nightSub);
        nightRow.addView(nightCol);

        Switch nightSwitch = new Switch(activity);
        UiHelper.styleHighContrastSwitch(nightSwitch, activity);
        nightSwitch.setChecked(engine.isNightMode());
        nightSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                engine.setNightMode(isChecked);
                statusTv.setText(engine.getSystemSpatialStatus());
                if (onStateChanged != null) onStateChanged.run();
            }
        });
        nightRow.addView(nightSwitch);
        root.addView(nightRow);

        // Spatial Surround
        addSliderRow(activity, root, "Spatial Surround", engine.getSurroundStrength() / 10 + "%",
                1000, engine.getSurroundStrength(), new SliderCallback() {
                    @Override public String onChanged(int p, boolean fromUser) {
                        if (fromUser) engine.setSurroundStrength(p);
                        return (p / 10) + "%";
                    }
                }, onStateChanged);

        // Bass Boost
        addSliderRow(activity, root, "Deep Bass Boost", engine.getBassStrength() / 10 + "%",
                1000, engine.getBassStrength(), new SliderCallback() {
                    @Override public String onChanged(int p, boolean fromUser) {
                        if (fromUser) engine.setBassStrength(p);
                        return (p / 10) + "%";
                    }
                }, onStateChanged);

        // Dialogue Clarity
        addSliderRow(activity, root, "Dialogue Clarity", engine.getDialogueBoost() / 10 + "%",
                1000, engine.getDialogueBoost(), new SliderCallback() {
                    @Override public String onChanged(int p, boolean fromUser) {
                        if (fromUser) engine.setDialogueBoost(p);
                        return (p / 10) + "%";
                    }
                }, onStateChanged);

        // Crystal Clarity (Treble & Vocal Sparkle)
        addSliderRow(activity, root, "Crystal Clarity", engine.getCrystalClarity() / 10 + "%",
                1000, engine.getCrystalClarity(), new SliderCallback() {
                    @Override public String onChanged(int p, boolean fromUser) {
                        if (fromUser) engine.setCrystalClarity(p);
                        return (p / 10) + "%";
                    }
                }, onStateChanged);

        // Volume Boost (100% - 150% safe headroom)
        addSliderRow(activity, root, "Volume Boost", engine.getVolumeBoostPct() + "%",
                50, Math.max(0, Math.min(50, engine.getVolumeBoostPct() - 100)), new SliderCallback() {
                    @Override public String onChanged(int p, boolean fromUser) {
                        int pct = 100 + Math.min(50, p);
                        if (fromUser) engine.setVolumeBoostPct(pct);
                        return pct + "%";
                    }
                }, onStateChanged);

        // 3D Height Elevation (Atmos 7.1.2 Overhead Immersion)
        addSliderRow(activity, root, "3D Height Channels (Atmos 7.1.2)", engine.getHeightElevation() / 10 + "%",
                1000, engine.getHeightElevation(), new SliderCallback() {
                    @Override public String onChanged(int p, boolean fromUser) {
                        if (fromUser) engine.setHeightElevation(p);
                        return (p / 10) + "%";
                    }
                }, onStateChanged);

        // Acoustic Soundstage Width
        addSliderRow(activity, root, "Acoustic Soundstage Width", engine.getStageWidth() / 10 + "%",
                1000, engine.getStageWidth(), new SliderCallback() {
                    @Override public String onChanged(int p, boolean fromUser) {
                        if (fromUser) engine.setStageWidth(p);
                        return (p / 10) + "%";
                    }
                }, onStateChanged);

        // 3D Room Acoustics (Reverb)
        addSectionLabel(activity, root, "3D Room Acoustics");
        LinearLayout reverbRow = new LinearLayout(activity);
        reverbRow.setOrientation(LinearLayout.HORIZONTAL);
        final TextView[] revBtns = new TextView[DolbyAudioEngine.REVERB_LABELS.length];
        for (int i = 0; i < DolbyAudioEngine.REVERB_LABELS.length; i++) {
            final int idx = i;
            TextView p = UiHelper.makePill(activity, DolbyAudioEngine.REVERB_LABELS[i], engine.getReverbIndex() == i);
            p.setTextSize(11);
            p.setPadding(UiHelper.dp(activity, 4), UiHelper.dp(activity, 6),
                    UiHelper.dp(activity, 4), UiHelper.dp(activity, 6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = UiHelper.dp(activity, 4);
            p.setLayoutParams(lp);
            revBtns[i] = p;
            p.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    engine.setReverbIndex(idx);
                    for (int j = 0; j < revBtns.length; j++) {
                        boolean sel = j == idx;
                        revBtns[j].setTextColor(sel ? (UiHelper.isLightTheme(activity) ? 0xFFFFFFFF : UiHelper.BG_DARK) : UiHelper.TEXT_SECONDARY);
                        revBtns[j].setBackground(sel
                                ? UiHelper.roundRectPx(activity, UiHelper.ACCENT, 18)
                                : UiHelper.borderedRectPx(activity, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 18));
                    }
                    statusTv.setText(engine.getSystemSpatialStatus());
                    if (onStateChanged != null) onStateChanged.run();
                }
            });
            reverbRow.addView(p);
        }
        root.addView(reverbRow);

        // 5-Band Equalizer
        addSectionLabel(activity, root, "5-Band Equalizer (-10 dB to +10 dB)");
        for (int b = 0; b < 5; b++) {
            final int bandIdx = b;
            LinearLayout eqRow = new LinearLayout(activity);
            eqRow.setOrientation(LinearLayout.HORIZONTAL);
            eqRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView fTv = new TextView(activity);
            fTv.setText(EQ_LABELS[b]);
            fTv.setTextColor(UiHelper.TEXT_SECONDARY);
            fTv.setTextSize(11);
            fTv.setLayoutParams(new LinearLayout.LayoutParams(UiHelper.dp(activity, 48), ViewGroup.LayoutParams.WRAP_CONTENT));
            eqRow.addView(fTv);

            SeekBar bar = new SeekBar(activity);
            bar.setMax(2000); // -1000mB .. +1000mB
            int lvl = Math.max(-1000, Math.min(1000, engine.getEffectiveBandLevel(b)));
            bar.setProgress(lvl + 1000);
            bar.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            eqBars[b] = bar;
            eqRow.addView(bar);

            final TextView valTv = new TextView(activity);
            valTv.setText(formatDb(lvl));
            valTv.setTextColor(UiHelper.ACCENT);
            valTv.setTextSize(11);
            valTv.setGravity(Gravity.END);
            valTv.setLayoutParams(new LinearLayout.LayoutParams(UiHelper.dp(activity, 46), ViewGroup.LayoutParams.WRAP_CONTENT));
            eqValTvs[b] = valTv;
            eqRow.addView(valTv);

            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                    int mb = progress - 1000;
                    valTv.setText(formatDb(mb));
                    if (fromUser) {
                        engine.setCustomBandLevel(bandIdx, mb);
                        updateProfilePills(activity, profileButtons, DolbyAudioEngine.PROFILE_CUSTOM);
                        statusTv.setText(engine.getSystemSpatialStatus());
                        if (onStateChanged != null) onStateChanged.run();
                    }
                }
                @Override public void onStartTrackingTouch(SeekBar sb) {}
                @Override public void onStopTrackingTouch(SeekBar sb) {}
            });
            root.addView(eqRow);
        }

        masterSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                engine.setAtmosEnabled(isChecked);
                statusTv.setText(engine.getSystemSpatialStatus());
                if (onStateChanged != null) onStateChanged.run();
            }
        });

        // Bottom Buttons
        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = UiHelper.dp(activity, 14);
        btnRow.setLayoutParams(brLp);

        Button resetBtn = new Button(activity);
        resetBtn.setText("↺ Reset");
        resetBtn.setAllCaps(false);
        resetBtn.setTextSize(11.5f);
        resetBtn.setTextColor(UiHelper.TEXT_SECONDARY);
        resetBtn.setBackground(UiHelper.borderedRectPx(
                activity, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 10));
        LinearLayout.LayoutParams rsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, UiHelper.dp(activity, 40));
        rsLp.rightMargin = UiHelper.dp(activity, 6);
        resetBtn.setPadding(UiHelper.dp(activity, 10), 0, UiHelper.dp(activity, 10), 0);
        resetBtn.setLayoutParams(rsLp);
        resetBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                engine.resetSoundLabToDefaults();
                if (onStateChanged != null) onStateChanged.run();
                if (onClose != null) onClose.run();
                showDialog(activity, engine, audioSessionId, onStateChanged);
                Toast.makeText(activity, "Sound Lab reset to defaults", Toast.LENGTH_SHORT).show();
            }
        });
        btnRow.addView(resetBtn);

        final Button[] testBtnHolder = new Button[1];
        final UniversalPlayer[] testMpHolder = new UniversalPlayer[1];

        Button testBtn = new Button(activity);
        testBtn.setText("🎧 7.1 Test");
        testBtn.setAllCaps(false);
        testBtn.setTextSize(11.5f);
        testBtn.setTextColor(UiHelper.ACCENT);
        testBtn.setBackground(UiHelper.borderedRectPx(
                activity, UiHelper.BG_ELEVATED, UiHelper.ACCENT, 1, 10));
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, UiHelper.dp(activity, 40));
        tbLp.rightMargin = UiHelper.dp(activity, 8);
        testBtn.setPadding(UiHelper.dp(activity, 12), 0, UiHelper.dp(activity, 12), 0);
        testBtn.setLayoutParams(tbLp);
        testBtnHolder[0] = testBtn;
        testBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (testMpHolder[0] != null) {
                    sActiveTestPlayer = null;
                    try { testMpHolder[0].release(); } catch (Throwable ignored) {}
                    testMpHolder[0] = null;
                    if (audioSessionId > 0) engine.attachToSession(audioSessionId);
                    testBtnHolder[0].setText("🎧 7.1 Test");
                    return;
                }
                startSoundLabTestAudio(activity, engine, audioSessionId, testMpHolder, testBtnHolder, "🎧 7.1 Test", "⏹ Stop Test");
            }
        });
        btnRow.addView(testBtn);

        Button sysBtn = new Button(activity);
        sysBtn.setText("Phone EQ");
        sysBtn.setAllCaps(false);
        sysBtn.setTextSize(11.5f);
        sysBtn.setTextColor(UiHelper.TEXT_PRIMARY);
        sysBtn.setBackground(UiHelper.borderedRectPx(
                activity, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 10));
        sysBtn.setLayoutParams(new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 40), 1f));
        sysBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!DolbyAudioEngine.openSystemDolbyEq(activity, audioSessionId)) {
                    Toast.makeText(activity,
                            "In-app Dolby Atmos engine active.", Toast.LENGTH_SHORT).show();
                }
            }
        });
        btnRow.addView(sysBtn);

        scroll.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) {
                if (testMpHolder[0] != null) {
                    sActiveTestPlayer = null;
                    try { testMpHolder[0].release(); } catch (Throwable ignored) {}
                    testMpHolder[0] = null;
                    if (audioSessionId > 0) engine.attachToSession(audioSessionId);
                }
            }
        });

        if (onClose != null) {
            Button closeBtn = new Button(activity);
            closeBtn.setText("Done");
            closeBtn.setAllCaps(false);
            closeBtn.setTextSize(12);
            closeBtn.setTextColor(UiHelper.isLightTheme(activity) ? 0xFFFFFFFF : UiHelper.BG_DARK);
            closeBtn.setBackground(UiHelper.roundRectPx(activity, UiHelper.ACCENT, 10));
            LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(
                    UiHelper.dp(activity, 90), UiHelper.dp(activity, 40));
            cbLp.leftMargin = UiHelper.dp(activity, 8);
            closeBtn.setLayoutParams(cbLp);
            closeBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { onClose.run(); }
            });
            btnRow.addView(closeBtn);
        }
        root.addView(btnRow);
        return scroll;
    }

    private static void addSectionLabel(Activity a, LinearLayout root, String text) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextSize(12);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(UiHelper.TEXT_SECONDARY);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiHelper.dp(a, 12);
        lp.bottomMargin = UiHelper.dp(a, 6);
        tv.setLayoutParams(lp);
        root.addView(tv);
    }

    private interface SliderCallback {
        String onChanged(int progress, boolean fromUser);
    }

    private static void addSliderRow(Activity a, LinearLayout root, final String label,
                                     String initVal, int max, int cur, final SliderCallback cb) {
        addSliderRow(a, root, label, initVal, max, cur, cb, null);
    }

    private static SeekBar addSliderRow(Activity a, LinearLayout root, final String label,
                                        String initVal, int max, int cur, final SliderCallback cb,
                                        final Runnable onCommit) {
        final TextView tv = new TextView(a);
        tv.setText(label + ": " + initVal);
        tv.setTextSize(12);
        tv.setTextColor(UiHelper.TEXT_SECONDARY);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiHelper.dp(a, 10);
        tv.setLayoutParams(lp);
        root.addView(tv);

        SeekBar sb = new SeekBar(a);
        sb.setMax(max);
        sb.setProgress(Math.max(0, Math.min(max, cur)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                tv.setText(label + ": " + cb.onChanged(progress, fromUser));
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {
                if (onCommit != null) onCommit.run();
            }
        });
        root.addView(sb);
        return sb;
    }

    private static void updateProfilePills(Activity a, TextView[] buttons, String activeProf) {
        for (int j = 0; j < DolbyAudioEngine.PROFILES.length; j++) {
            boolean sel = DolbyAudioEngine.PROFILES[j].equals(activeProf);
            buttons[j].setTextColor(sel ? (UiHelper.isLightTheme(a) ? 0xFFFFFFFF : UiHelper.BG_DARK) : UiHelper.TEXT_SECONDARY);
            buttons[j].setBackground(sel
                    ? UiHelper.roundRectPx(a, UiHelper.ACCENT, 18)
                    : UiHelper.borderedRectPx(a, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 18));
        }
    }

    private static void syncEqSliders(DolbyAudioEngine engine, SeekBar[] bars, TextView[] vals) {
        for (int b = 0; b < 5; b++) {
            int lvl = Math.max(-1000, Math.min(1000, engine.getEffectiveBandLevel(b)));
            bars[b].setProgress(lvl + 1000);
            vals[b].setText(formatDb(lvl));
        }
    }

    private static String formatDb(int mb) {
        int db = Math.round(mb / 100f);
        return (db >= 0 ? "+" : "") + db + "dB";
    }

    public static void showDialog(Activity activity, DolbyAudioEngine engine, int sessionId, Runnable onChanged) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        final AlertDialog[] holder = new AlertDialog[1];
        ScrollView panel = buildPanelView(activity, engine, sessionId, onChanged, new Runnable() {
            @Override
            public void run() {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        AlertDialog dlg = new AlertDialog.Builder(activity)
                .setView(panel)
                .create();
        holder[0] = dlg;
        dlg.show();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
    }

    /** Unified Sound Lab: browse all 7 spatial engines; tap any option to inspect its unique features & activate at top. */
    public static void showSoundLabDialog(
            final Activity activity,
            final DolbyAudioEngine engine,
            final int sessionId,
            final Runnable onChanged) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        final AlertDialog[] holder = new AlertDialog[1];
        ScrollView sv = new ScrollView(activity);
        sv.setBackground(UiHelper.borderedRectPx(
                activity, UiHelper.BG_MODAL, UiHelper.ACCENT_DIM, 1, 20));
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(activity, 16);
        box.setPadding(pad, pad, pad, pad);
        sv.addView(box);

        LinearLayout hdrRow = new LinearLayout(activity);
        hdrRow.setOrientation(LinearLayout.HORIZONTAL);
        hdrRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout tCol = new LinearLayout(activity);
        tCol.setOrientation(LinearLayout.VERTICAL);
        tCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView head = new TextView(activity);
        head.setText("🎛 Sound Lab");
        head.setTextColor(UiHelper.TEXT_PRIMARY);
        head.setTextSize(18);
        head.setTypeface(null, Typeface.BOLD);
        tCol.addView(head);

        final TextView subTv = new TextView(activity);
        subTv.setText((engine.isAtmosEnabled() ? "Active: " + engine.getSoundEngine() : "Sound Lab Bypass")
                + " • " + engine.getActiveOutputRoute().shortBadge);
        subTv.setTextColor(UiHelper.ACCENT);
        subTv.setTextSize(11.5f);
        tCol.addView(subTv);
        hdrRow.addView(tCol);

        Switch masterSw = new Switch(activity);
        UiHelper.styleHighContrastSwitch(masterSw, activity);
        masterSw.setChecked(engine.isAtmosEnabled());
        hdrRow.addView(masterSw);
        box.addView(hdrRow);

        TextView tip = new TextView(activity);
        tip.setText("Tap any Sound Lab Engine to open its own studio, explore its special capabilities & activate it:");
        tip.setTextColor(UiHelper.TEXT_SECONDARY);
        tip.setTextSize(11.5f);
        LinearLayout.LayoutParams tpLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tpLp.topMargin = UiHelper.dp(activity, 6);
        tpLp.bottomMargin = UiHelper.dp(activity, 8);
        tip.setLayoutParams(tpLp);
        box.addView(tip);

        // Live Output Route Card + One-Tap Earphone / Headphone Tuning Strip
        final DolbyAudioEngine.OutputRouteInfo routeInfo = engine.getActiveOutputRoute();
        boolean isHp = routeInfo.isHeadphones || routeInfo.isBluetooth;
        LinearLayout hpCard = new LinearLayout(activity);
        hpCard.setOrientation(LinearLayout.VERTICAL);
        int hpAccent = isHp ? Color.parseColor("#34D399") : Color.parseColor("#38BDF8");
        hpCard.setBackground(UiHelper.makeGradientCard(
                activity,
                UiHelper.blendColor(UiHelper.BG_ELEVATED, hpAccent, 0.14f),
                UiHelper.BG_ELEVATED,
                UiHelper.withAlpha(hpAccent, 120), 1, 14));
        hpCard.setPadding(UiHelper.dp(activity, 11), UiHelper.dp(activity, 9),
                UiHelper.dp(activity, 11), UiHelper.dp(activity, 9));
        LinearLayout.LayoutParams hpcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hpcLp.bottomMargin = UiHelper.dp(activity, 10);
        hpCard.setLayoutParams(hpcLp);

        LinearLayout hpTop = new LinearLayout(activity);
        hpTop.setOrientation(LinearLayout.HORIZONTAL);
        hpTop.setGravity(Gravity.CENTER_VERTICAL);
        TextView hpTitle = new TextView(activity);
        hpTitle.setText(isHp
                ? ("🎧 " + routeInfo.deviceName + "  •  Headphone Ready")
                : "🔊 Phone Speaker  •  Earphone Tuning");
        hpTitle.setTextColor(hpAccent);
        hpTitle.setTextSize(11.5f);
        hpTitle.setTypeface(null, Typeface.BOLD);
        hpTitle.setSingleLine(true);
        hpTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        hpTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hpTop.addView(hpTitle);

        TextView hpBadge = UiHelper.makeBadge(activity,
                isHp ? "SAFE LIMITER ON" : "IEM PROFILES",
                UiHelper.withAlpha(hpAccent, 45), hpAccent);
        hpBadge.setTextSize(8.2f);
        hpTop.addView(hpBadge);
        hpCard.addView(hpTop);

        TextView hpSub = new TextView(activity);
        hpSub.setText(isHp
                ? "Tap a preset tuned for earphones/headphones — wide stage, crisp vocals & zero distortion:"
                : "Connect wired or Bluetooth earphones for full 3D binaural depth, or pick a tuned preset below:");
        hpSub.setTextColor(UiHelper.TEXT_SECONDARY);
        hpSub.setTextSize(10.2f);
        LinearLayout.LayoutParams hpsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hpsLp.topMargin = UiHelper.dp(activity, 2);
        hpsLp.bottomMargin = UiHelper.dp(activity, 7);
        hpSub.setLayoutParams(hpsLp);
        hpCard.addView(hpSub);

        android.widget.HorizontalScrollView hpScroll = new android.widget.HorizontalScrollView(activity);
        hpScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout hpRow = new LinearLayout(activity);
        hpRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] hpIcons = {"🎧 ", "🎤 ", "🎬 ", "🎵 ", "🌙 "};
        final Runnable[] syncRef = new Runnable[1];
        for (int p = 0; p < DolbyAudioEngine.HEADPHONE_PRESETS.length; p++) {
            final String pName = DolbyAudioEngine.HEADPHONE_PRESETS[p];
            String pLabel = (p < hpIcons.length ? hpIcons[p] : "") + pName;
            TextView pill = UiHelper.makePill(activity, pLabel, false);
            pill.setTextSize(10.2f);
            pill.setPadding(UiHelper.dp(activity, 10), UiHelper.dp(activity, 5),
                    UiHelper.dp(activity, 10), UiHelper.dp(activity, 5));
            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (p > 0) pLp.leftMargin = UiHelper.dp(activity, 6);
            pill.setLayoutParams(pLp);
            UiHelper.attachTvFocusHighlight(pill, 16);
            pill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    engine.applyHeadphonePreset(pName);
                    if (syncRef[0] != null) syncRef[0].run();
                    if (onChanged != null) onChanged.run();
                    Toast.makeText(activity,
                            "🎧 Applied: " + pName + " (Anti-clip limiter ON)",
                            Toast.LENGTH_SHORT).show();
                }
            });
            hpRow.addView(pill);
        }
        hpScroll.addView(hpRow);
        hpCard.addView(hpScroll);

        // Acoustic Output Route selector (Auto / Phone Speaker / Wired Earbuds / BT Earbuds / TV Speakers)
        TextView rpLbl = new TextView(activity);
        rpLbl.setText("OUTPUT ACOUSTIC TUNING  •  " + engine.getEffectiveRouteProfileLabel());
        rpLbl.setTextColor(UiHelper.TEXT_SECONDARY);
        rpLbl.setTextSize(9.2f);
        rpLbl.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams rplLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rplLp.topMargin = UiHelper.dp(activity, 8);
        rplLp.bottomMargin = UiHelper.dp(activity, 5);
        rpLbl.setLayoutParams(rplLp);
        hpCard.addView(rpLbl);

        android.widget.HorizontalScrollView rpScroll = new android.widget.HorizontalScrollView(activity);
        rpScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout rpRow = new LinearLayout(activity);
        rpRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] rpKeys = engine.isTvEdition()
                ? new String[]{DolbyAudioEngine.ROUTE_AUTO, DolbyAudioEngine.ROUTE_TV_SPEAKER, DolbyAudioEngine.ROUTE_WIRED_HP, DolbyAudioEngine.ROUTE_BT_EARBUDS, DolbyAudioEngine.ROUTE_SPEAKER}
                : new String[]{DolbyAudioEngine.ROUTE_AUTO, DolbyAudioEngine.ROUTE_SPEAKER, DolbyAudioEngine.ROUTE_WIRED_HP, DolbyAudioEngine.ROUTE_BT_EARBUDS, DolbyAudioEngine.ROUTE_TV_SPEAKER};
        final String[] rpNames = engine.isTvEdition()
                ? new String[]{"Auto", "TV Speakers", "Wired Earbuds", "BT Earbuds", "Phone"}
                : new String[]{"Auto", "Phone Speaker", "Wired Earbuds", "BT Earbuds", "TV"};
        final TextView[] rpPills = new TextView[rpKeys.length];
        for (int r = 0; r < rpKeys.length; r++) {
            final int rIdx = r;
            boolean sel = rpKeys[r].equals(engine.getRouteProfileOverride());
            TextView rPill = UiHelper.makePill(activity, rpNames[r], sel);
            rPill.setTextSize(10f);
            rPill.setPadding(UiHelper.dp(activity, 10), UiHelper.dp(activity, 4),
                    UiHelper.dp(activity, 10), UiHelper.dp(activity, 4));
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (r > 0) rLp.leftMargin = UiHelper.dp(activity, 5);
            rPill.setLayoutParams(rLp);
            UiHelper.attachTvFocusHighlight(rPill, 14);
            rpPills[r] = rPill;
            rPill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    engine.setRouteProfileOverride(rpKeys[rIdx]);
                    for (int k = 0; k < rpPills.length; k++) {
                        boolean isSel = (k == rIdx);
                        rpPills[k].setTextColor(isSel ? Color.WHITE : UiHelper.TEXT_PRIMARY);
                        rpPills[k].setBackground(isSel
                                ? UiHelper.roundRectPx(activity, UiHelper.ACCENT, 14)
                                : UiHelper.borderedRectPx(activity, UiHelper.BG_CARD, UiHelper.BORDER_SUBTLE, 1, 14));
                    }
                    rpLbl.setText("OUTPUT ACOUSTIC TUNING  •  " + engine.getEffectiveRouteProfileLabel());
                    if (syncRef[0] != null) syncRef[0].run();
                    if (onChanged != null) onChanged.run();
                    Toast.makeText(activity,
                            "Tuned for " + engine.getEffectiveRouteProfileLabel(),
                            Toast.LENGTH_SHORT).show();
                }
            });
            rpRow.addView(rPill);
        }
        rpScroll.addView(rpRow);
        hpCard.addView(rpScroll);
        box.addView(hpCard);

        final String[] engines = DolbyAudioEngine.SOUND_LAB_ENGINES;
        final LinearLayout[] cards = new LinearLayout[engines.length];
        final TextView[] checks = new TextView[engines.length];

        final Runnable syncCards = new Runnable() {
            @Override public void run() {
                String active = engine.getSoundEngine();
                for (int i = 0; i < cards.length; i++) {
                    DolbyAudioEngine.EngineSpec spec = DolbyAudioEngine.getEngineSpec(engines[i]);
                    boolean sel = engines[i].equals(active) && engine.isAtmosEnabled();
                    cards[i].setBackground(UiHelper.borderedRectPx(
                            activity,
                            sel ? UiHelper.blendColor(UiHelper.BG_ELEVATED, spec.accentColor, 0.18f) : UiHelper.BG_ELEVATED,
                            sel ? spec.accentColor : UiHelper.BORDER_SUBTLE,
                            sel ? 2 : 1, 14));
                    checks[i].setText(sel ? "✓ ACTIVE ›" : "Open ›");
                    checks[i].setTextColor(sel ? spec.accentColor : UiHelper.TEXT_SECONDARY);
                }
                subTv.setText((engine.isAtmosEnabled() ? "Active: " + engine.getSoundEngine() : "Sound Lab Bypass")
                        + " • " + engine.getActiveOutputRoute().shortBadge);
            }
        };
        syncRef[0] = syncCards;

        masterSw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean checked) {
                engine.setAtmosEnabled(checked);
                syncCards.run();
                if (onChanged != null) onChanged.run();
            }
        });

        for (int i = 0; i < engines.length; i++) {
            final int idx = i;
            final DolbyAudioEngine.EngineSpec spec = DolbyAudioEngine.getEngineSpec(engines[i]);
            LinearLayout card = new LinearLayout(activity);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            int cp = UiHelper.dp(activity, 11);
            card.setPadding(cp, UiHelper.dp(activity, 9), cp, UiHelper.dp(activity, 9));
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.bottomMargin = UiHelper.dp(activity, 7);
            card.setLayoutParams(cLp);

            TextView ico = new TextView(activity);
            ico.setText(spec.icon);
            ico.setTextSize(17);
            ico.setGravity(Gravity.CENTER);
            ico.setBackground(UiHelper.borderedRectPx(
                    activity, UiHelper.withAlpha(spec.accentColor, 34), UiHelper.withAlpha(spec.accentColor, 130), 1, 10));
            ico.setLayoutParams(new LinearLayout.LayoutParams(UiHelper.dp(activity, 36), UiHelper.dp(activity, 36)));
            card.addView(ico);

            LinearLayout cCol = new LinearLayout(activity);
            cCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams ccLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            ccLp.leftMargin = UiHelper.dp(activity, 10);
            ccLp.rightMargin = UiHelper.dp(activity, 8);
            cCol.setLayoutParams(ccLp);

            TextView archTv = new TextView(activity);
            archTv.setText(spec.archTag);
            archTv.setTextColor(spec.accentColor);
            archTv.setTextSize(9f);
            archTv.setTypeface(null, Typeface.BOLD);
            cCol.addView(archTv);

            TextView cTitle = new TextView(activity);
            cTitle.setText(spec.getDisplayName());
            cTitle.setTextColor(UiHelper.TEXT_PRIMARY);
            cTitle.setTextSize(14);
            cTitle.setTypeface(null, Typeface.BOLD);
            cCol.addView(cTitle);

            TextView cSub = new TextView(activity);
            cSub.setText(spec.tagline);
            cSub.setTextColor(UiHelper.TEXT_SECONDARY);
            cSub.setTextSize(10.5f);
            cCol.addView(cSub);
            card.addView(cCol);

            TextView stTv = new TextView(activity);
            stTv.setTextSize(10.5f);
            stTv.setTypeface(null, Typeface.BOLD);
            card.addView(stTv);

            cards[i] = card;
            checks[i] = stTv;
            UiHelper.attachTvFocusHighlight(card, 14);
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    showEngineStudioDialog(activity, engine, spec.name, sessionId, onChanged, true);
                }
            });
            box.addView(card);
        }
        syncCards.run();

        LinearLayout actRow = new LinearLayout(activity);
        actRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams arLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arLp.topMargin = UiHelper.dp(activity, 8);
        actRow.setLayoutParams(arLp);

        Button eqBtn = new Button(activity);
        eqBtn.setText("Manual 5-Band EQ ›");
        eqBtn.setAllCaps(false);
        eqBtn.setTextSize(12);
        eqBtn.setTextColor(UiHelper.TEXT_PRIMARY);
        eqBtn.setBackground(UiHelper.borderedRectPx(
                activity, UiHelper.BG_ELEVATED, UiHelper.ACCENT_DIM, 1, 12));
        eqBtn.setLayoutParams(new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 42), 1.4f));
        eqBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                showDialog(activity, engine, sessionId, onChanged);
            }
        });
        actRow.addView(eqBtn);

        Button doneBtn = new Button(activity);
        doneBtn.setText("Done");
        doneBtn.setAllCaps(false);
        doneBtn.setTextSize(12);
        doneBtn.setTypeface(null, Typeface.BOLD);
        doneBtn.setTextColor(UiHelper.isLightTheme(activity) ? 0xFFFFFFFF : UiHelper.BG_DARK);
        doneBtn.setBackground(UiHelper.roundRectPx(activity, UiHelper.ACCENT, 12));
        LinearLayout.LayoutParams dbLp = new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 42), 1f);
        dbLp.leftMargin = UiHelper.dp(activity, 8);
        doneBtn.setLayoutParams(dbLp);
        doneBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        actRow.addView(doneBtn);
        box.addView(actRow);

        AlertDialog dlg = new AlertDialog.Builder(activity).setView(sv).create();
        holder[0] = dlg;
        dlg.show();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
    }

    /**
     * Opens the dedicated Studio Inspector & Control dialog for any single Sound Lab engine:
     * 1) Prominent Activate button right at the TOP
     * 2) Engine-unique acoustic response curve graphic + 3 signature capabilities (khasiyat)
     * 3) 5 Engine-specific Studio Modes
     * 4) Engine-tailored acoustic controls & live sliders
     */
    public static void showEngineStudioDialog(
            final Activity activity,
            final DolbyAudioEngine engine,
            final String engineName,
            final int sessionId,
            final Runnable onChanged,
            final boolean showBackToLab) {
        final DolbyAudioEngine.EngineSpec spec = DolbyAudioEngine.getEngineSpec(engineName);
        final AlertDialog[] holder = new AlertDialog[1];

        ScrollView sv = new ScrollView(activity);
        sv.setBackground(UiHelper.borderedRectPx(
                activity, UiHelper.BG_MODAL, UiHelper.withAlpha(spec.accentColor, 130), 1, 20));
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(activity, 16);
        box.setPadding(pad, pad, pad, pad);
        sv.addView(box);

        // Top Bar: Back button + Engine Icon + Title + Tag
        LinearLayout topRow = new LinearLayout(activity);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        if (showBackToLab) {
            TextView backPill = UiHelper.makePill(activity, "‹ All 7", false);
            backPill.setTextSize(10.5f);
            backPill.setPadding(UiHelper.dp(activity, 9), UiHelper.dp(activity, 5),
                    UiHelper.dp(activity, 9), UiHelper.dp(activity, 5));
            LinearLayout.LayoutParams bkLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bkLp.rightMargin = UiHelper.dp(activity, 8);
            backPill.setLayoutParams(bkLp);
            backPill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    showSoundLabDialog(activity, engine, sessionId, onChanged);
                }
            });
            topRow.addView(backPill);
        }

        TextView iconTv = new TextView(activity);
        iconTv.setText(spec.icon);
        iconTv.setTextSize(19);
        iconTv.setGravity(Gravity.CENTER);
        iconTv.setBackground(UiHelper.borderedRectPx(
                activity, UiHelper.withAlpha(spec.accentColor, 40), UiHelper.withAlpha(spec.accentColor, 150), 1, 10));
        LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(UiHelper.dp(activity, 36), UiHelper.dp(activity, 36));
        icLp.rightMargin = UiHelper.dp(activity, 10);
        iconTv.setLayoutParams(icLp);
        topRow.addView(iconTv);

        LinearLayout titleCol = new LinearLayout(activity);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView archTag = new TextView(activity);
        archTag.setText(spec.archTag);
        archTag.setTextColor(spec.accentColor);
        archTag.setTextSize(9.5f);
        archTag.setTypeface(null, Typeface.BOLD);
        titleCol.addView(archTag);

        TextView head = new TextView(activity);
        head.setText(spec.getDisplayName());
        head.setTextColor(UiHelper.TEXT_PRIMARY);
        head.setTextSize(17.5f);
        head.setTypeface(null, Typeface.BOLD);
        titleCol.addView(head);
        topRow.addView(titleCol);
        box.addView(topRow);

        TextView tagLine = new TextView(activity);
        tagLine.setText(spec.tagline);
        tagLine.setTextColor(UiHelper.TEXT_SECONDARY);
        tagLine.setTextSize(11.5f);
        LinearLayout.LayoutParams tlLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlLp.topMargin = UiHelper.dp(activity, 6);
        tagLine.setLayoutParams(tlLp);
        box.addView(tagLine);

        final DtsxProVirtualStageView[] dtsxStageHolder = {null};
        if (DolbyAudioEngine.ENGINE_DTS_X.equals(spec.name)) {
            DtsxProVirtualStageView stageView = new DtsxProVirtualStageView(activity, engine);
            stageView.setBackground(UiHelper.borderedRectPx(
                    activity, 0xFF0A0E17, UiHelper.withAlpha(spec.accentColor, 110), 1, 14));
            LinearLayout.LayoutParams stageLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(activity, 250));
            stageLp.topMargin = UiHelper.dp(activity, 10);
            stageView.setLayoutParams(stageLp);
            dtsxStageHolder[0] = stageView;
            box.addView(stageView);

            TextView graphicNote = new TextView(activity);
            graphicNote.setText("Live 3-ring DTS:X Pro virtual speaker stage — reacts to your active tuning mode & sliders. Tap any speaker to inspect.");
            graphicNote.setTextColor(UiHelper.TEXT_SECONDARY);
            graphicNote.setTextSize(10f);
            LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            noteLp.topMargin = UiHelper.dp(activity, 5);
            graphicNote.setLayoutParams(noteLp);
            box.addView(graphicNote);
        }

        // TOP Prominent ACTIVATE Bar right at the top ("active karne ka uske upar aana chahiye")
        final LinearLayout actBanner = new LinearLayout(activity);
        actBanner.setOrientation(LinearLayout.HORIZONTAL);
        actBanner.setGravity(Gravity.CENTER_VERTICAL);
        int abPad = UiHelper.dp(activity, 12);
        actBanner.setPadding(abPad, UiHelper.dp(activity, 10), abPad, UiHelper.dp(activity, 10));
        LinearLayout.LayoutParams abLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        abLp.topMargin = UiHelper.dp(activity, 10);
        actBanner.setLayoutParams(abLp);

        LinearLayout actInfoCol = new LinearLayout(activity);
        actInfoCol.setOrientation(LinearLayout.VERTICAL);
        actInfoCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView actStatusTitle = new TextView(activity);
        actStatusTitle.setTextSize(13.5f);
        actStatusTitle.setTypeface(null, Typeface.BOLD);
        actInfoCol.addView(actStatusTitle);
        final TextView actStatusSub = new TextView(activity);
        actStatusSub.setTextSize(11f);
        actInfoCol.addView(actStatusSub);
        actBanner.addView(actInfoCol);

        final TextView actBtnPill = new TextView(activity);
        actBtnPill.setTextSize(11.5f);
        actBtnPill.setTypeface(null, Typeface.BOLD);
        actBtnPill.setPadding(UiHelper.dp(activity, 14), UiHelper.dp(activity, 7),
                UiHelper.dp(activity, 14), UiHelper.dp(activity, 7));
        actBanner.addView(actBtnPill);
        box.addView(actBanner);

        // Engine Signature Acoustic Response Curve (distinct per engine + live tuning mode)
        final EngineCurveView curveView = new EngineCurveView(
                activity, spec.name, spec.accentColor,
                DolbyAudioEngine.getPreviewCurveForEngine(spec.name, engine));
        LinearLayout.LayoutParams cvLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(activity, 74));
        cvLp.topMargin = UiHelper.dp(activity, 10);
        curveView.setLayoutParams(cvLp);
        box.addView(curveView);

        // Engine Unique Capabilities / Khasiyat Card
        LinearLayout featCard = new LinearLayout(activity);
        featCard.setOrientation(LinearLayout.VERTICAL);
        featCard.setBackground(UiHelper.borderedRectPx(
                activity, UiHelper.BG_ELEVATED, UiHelper.withAlpha(spec.accentColor, 95), 1, 14));
        int fcPad = UiHelper.dp(activity, 12);
        featCard.setPadding(fcPad, UiHelper.dp(activity, 10), fcPad, UiHelper.dp(activity, 10));
        LinearLayout.LayoutParams fcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fcLp.topMargin = UiHelper.dp(activity, 10);
        featCard.setLayoutParams(fcLp);

        TextView featTitle = new TextView(activity);
        featTitle.setText(spec.shortBadge + " Signature Capabilities");
        featTitle.setTextColor(spec.accentColor);
        featTitle.setTextSize(11.5f);
        featTitle.setTypeface(null, Typeface.BOLD);
        featCard.addView(featTitle);

        for (String h : spec.highlights) {
            TextView hTv = new TextView(activity);
            hTv.setText("• " + h);
            hTv.setTextColor(UiHelper.TEXT_PRIMARY);
            hTv.setTextSize(11.5f);
            LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            hLp.topMargin = UiHelper.dp(activity, 4);
            hTv.setLayoutParams(hLp);
            featCard.addView(hTv);
        }
        box.addView(featCard);

        // Engine-Specific Modes (5 unique modes per engine)
        addSectionLabel(activity, box, spec.shortBadge + " Tuning Modes");
        final String[] chosenMode = {engine.getSelectedEngineMode(spec.name)};
        final TextView modeDescTv = new TextView(activity);
        modeDescTv.setTextColor(UiHelper.TEXT_SECONDARY);
        modeDescTv.setTextSize(11f);

        android.widget.HorizontalScrollView modeScroll = new android.widget.HorizontalScrollView(activity);
        modeScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout modeRow = new LinearLayout(activity);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        final TextView[] modeBtns = new TextView[spec.modeNames.length];

        final Runnable syncTopBannerAndModes = new Runnable() {
            @Override public void run() {
                boolean isActive = engine.isAtmosEnabled() && spec.name.equals(engine.getSoundEngine());
                actBanner.setBackground(UiHelper.borderedRectPx(
                        activity,
                        isActive ? UiHelper.blendColor(UiHelper.BG_ELEVATED, spec.accentColor, 0.24f) : UiHelper.BG_ELEVATED,
                        spec.accentColor, isActive ? 2 : 1, 14));
                actStatusTitle.setText(isActive
                        ? "✓ " + spec.getDisplayName() + " ACTIVE"
                        : "Activate " + spec.getDisplayName());
                actStatusTitle.setTextColor(isActive ? spec.accentColor : UiHelper.TEXT_PRIMARY);
                actStatusSub.setText(isActive
                        ? "Mode: " + engine.getSelectedEngineMode(spec.name) + " • " + engine.getActiveOutputRoute().shortBadge
                        : "Tap Activate to switch sound output to " + spec.getDisplayName());
                actStatusSub.setTextColor(isActive ? UiHelper.TEXT_PRIMARY : UiHelper.TEXT_SECONDARY);
                actBtnPill.setText(isActive ? "ON ✓" : "⚡ ACTIVATE");
                actBtnPill.setTextColor(UiHelper.contrastTextOn(spec.accentColor));
                actBtnPill.setBackground(UiHelper.roundRectPx(activity, spec.accentColor, 18));

                for (int i = 0; i < modeBtns.length; i++) {
                    boolean sel = spec.modeNames[i].equals(chosenMode[0]);
                    modeBtns[i].setTextColor(sel ? UiHelper.contrastTextOn(spec.accentColor) : UiHelper.TEXT_SECONDARY);
                    modeBtns[i].setBackground(sel
                            ? UiHelper.roundRectPx(activity, spec.accentColor, 18)
                            : UiHelper.borderedRectPx(activity, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 18));
                    if (sel) {
                        modeDescTv.setText("✓ " + spec.modeNames[i] + ": " + spec.modeDescs[i]);
                    }
                }
                if (dtsxStageHolder[0] != null) {
                    dtsxStageHolder[0].invalidate();
                }
                curveView.updateCurve(DolbyAudioEngine.getPreviewCurveForEngine(spec.name, engine));
            }
        };

        actBanner.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean alreadyActive = engine.isAtmosEnabled() && spec.name.equals(engine.getSoundEngine());
                if (alreadyActive) {
                    engine.setAtmosEnabled(false);
                    Toast.makeText(activity, "Sound Lab Bypassed (OFF)", Toast.LENGTH_SHORT).show();
                } else {
                    engine.applyEngineMode(spec.name, chosenMode[0]);
                    Toast.makeText(activity, spec.icon + " " + spec.getDisplayName() + " Activated!", Toast.LENGTH_SHORT).show();
                }
                syncTopBannerAndModes.run();
                if (onChanged != null) onChanged.run();
            }
        });

        for (int i = 0; i < spec.modeNames.length; i++) {
            final int mi = i;
            TextView pill = UiHelper.makePill(activity, spec.modeNames[i], spec.modeNames[i].equals(chosenMode[0]));
            pill.setTextSize(11);
            pill.setPadding(UiHelper.dp(activity, 12), UiHelper.dp(activity, 7),
                    UiHelper.dp(activity, 12), UiHelper.dp(activity, 7));
            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) pLp.leftMargin = UiHelper.dp(activity, 6);
            pill.setLayoutParams(pLp);
            modeBtns[i] = pill;
            pill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    chosenMode[0] = spec.modeNames[mi];
                    engine.applyEngineMode(spec.name, chosenMode[0]);
                    syncTopBannerAndModes.run();
                    if (onChanged != null) onChanged.run();
                    Toast.makeText(activity, spec.icon + " " + spec.getDisplayName() + ": " + chosenMode[0], Toast.LENGTH_SHORT).show();
                }
            });
            modeRow.addView(pill);
        }
        modeScroll.addView(modeRow);
        box.addView(modeScroll);

        LinearLayout.LayoutParams mdLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mdLp.topMargin = UiHelper.dp(activity, 6);
        modeDescTv.setLayoutParams(mdLp);
        box.addView(modeDescTv);
        syncTopBannerAndModes.run();

        // ENGINE-SPECIFIC CONTROLS (distinct parameters, toggles & room tools per engine!)
        addSectionLabel(activity, box, spec.shortBadge + " Functions & Acoustic Controls");

        final Runnable ensureThisEngineActive = new Runnable() {
            @Override public void run() {
                if (!engine.isAtmosEnabled() || !spec.name.equals(engine.getSoundEngine())) {
                    engine.applyEngineMode(spec.name, chosenMode[0]);
                    syncTopBannerAndModes.run();
                } else if (dtsxStageHolder[0] != null) {
                    dtsxStageHolder[0].invalidate();
                }
                if (onChanged != null) onChanged.run();
            }
        };

        if (DolbyAudioEngine.ENGINE_DTS_X.equals(spec.name)) {
            addSliderRow(activity, box, "Neural:X Spatial Upmix", engine.getSurroundStrength() / 10 + "%",
                    1000, engine.getSurroundStrength(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setSurroundStrength(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "LFE Sub-Bass Cinema Slam", engine.getBassStrength() / 10 + "%",
                    1000, engine.getBassStrength(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setBassStrength(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "DTS Center Dialog Control", engine.getDialogueBoost() / 10 + "%",
                    1000, engine.getDialogueBoost(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setDialogueBoost(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "Transient Bite & Action Crispness", engine.getCrystalClarity() / 10 + "%",
                    1000, engine.getCrystalClarity(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setCrystalClarity(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addEngineToggleRow(activity, box, "DTS Punch Mastering Limiter (MBC)",
                    "Hard-hitting cinema loudness without distortion", engine.isStudioMbcEnabled(),
                    new CompoundButton.OnCheckedChangeListener() {
                        @Override public void onCheckedChanged(CompoundButton b, boolean c) {
                            engine.setStudioMbcEnabled(c);
                            ensureThisEngineActive.run();
                        }
                    });
        } else if (DolbyAudioEngine.ENGINE_ECLIPSA.equals(spec.name)) {
            addSliderRow(activity, box, "IAMF 3D Scene Stage Width", engine.getStageWidth() / 10 + "%",
                    1000, engine.getStageWidth(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setStageWidth(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "Warm Natural Body (Low-Mid Depth)", engine.getBassStrength() / 10 + "%",
                    1000, engine.getBassStrength(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setBassStrength(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "IAMF Vertical Spatial Bed", engine.getHeightElevation() / 10 + "%",
                    1000, engine.getHeightElevation(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setHeightElevation(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "Lossless Micro-Detail & Air", engine.getCrystalClarity() / 10 + "%",
                    1000, engine.getCrystalClarity(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setCrystalClarity(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addEngineToggleRow(activity, box, "Adaptive Headphone Downmix Scaling",
                    "Optimizes IAMF 3D spatial bed for earphones & Bluetooth", engine.isBluetoothAtmosBoostEnabled(),
                    new CompoundButton.OnCheckedChangeListener() {
                        @Override public void onCheckedChanged(CompoundButton b, boolean c) {
                            engine.setBluetoothAtmosBoostEnabled(c);
                            ensureThisEngineActive.run();
                        }
                    });
        } else if (DolbyAudioEngine.ENGINE_AURO_3D.equals(spec.name)) {
            addSliderRow(activity, box, "Top \"Voice of God\" Height Layer", engine.getHeightElevation() / 10 + "%",
                    1000, engine.getHeightElevation(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setHeightElevation(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "Ear-Level 5.1 Surround Matrix", engine.getSurroundStrength() / 10 + "%",
                    1000, engine.getSurroundStrength(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setSurroundStrength(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "Concert Timber & Vocal Resonance", engine.getCrystalClarity() / 10 + "%",
                    1000, engine.getCrystalClarity(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setCrystalClarity(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addReverbPillRow(activity, box, "Auro-Matic Acoustic Hall Size", engine, ensureThisEngineActive);
        } else if (DolbyAudioEngine.ENGINE_DTS_VIRTUAL.equals(spec.name)) {
            addVirtualModePillRow(activity, box, "Virtual:X Speaker Projection Mode", engine, ensureThisEngineActive);
            addSliderRow(activity, box, "Phantom Horizon Stage Width", engine.getStageWidth() / 10 + "%",
                    1000, engine.getStageWidth(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setStageWidth(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "DTS TruBass Low-End Harmonics", engine.getBassStrength() / 10 + "%",
                    1000, engine.getBassStrength(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setBassStrength(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "DTS Definition Vocal Focus", engine.getDialogueBoost() / 10 + "%",
                    1000, engine.getDialogueBoost(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setDialogueBoost(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "Anti-Clip Loudness Gain", engine.getVolumeBoostPct() + "%",
                    50, Math.max(0, Math.min(50, engine.getVolumeBoostPct() - 100)), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            int pct = 100 + Math.min(50, p);
                            if (u) engine.setVolumeBoostPct(pct);
                            return pct + "%";
                        }
                    }, ensureThisEngineActive);
        } else if (DolbyAudioEngine.ENGINE_SONY_360.equals(spec.name)) {
            addSliderRow(activity, box, "360° Spherical Immersion Depth", engine.getSurroundStrength() / 10 + "%",
                    1000, engine.getSurroundStrength(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setSurroundStrength(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "DSEE Treble Air & Vocal Sparkle", engine.getCrystalClarity() / 10 + "%",
                    1000, engine.getCrystalClarity(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setCrystalClarity(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "360° Vertical Dome Elevation", engine.getHeightElevation() / 10 + "%",
                    1000, engine.getHeightElevation(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setHeightElevation(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "Orbit Soundstage Width", engine.getStageWidth() / 10 + "%",
                    1000, engine.getStageWidth(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setStageWidth(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addEngineToggleRow(activity, box, "360° Headphone Binaural Personalization",
                    "Spherical HRTF binaural curve for earphones & headsets", engine.isBluetoothAtmosBoostEnabled(),
                    new CompoundButton.OnCheckedChangeListener() {
                        @Override public void onCheckedChanged(CompoundButton b, boolean c) {
                            engine.setBluetoothAtmosBoostEnabled(c);
                            ensureThisEngineActive.run();
                        }
                    });
        } else if (DolbyAudioEngine.ENGINE_APPLE_SPATIAL.equals(spec.name)) {
            addSliderRow(activity, box, "Fixed Head-Stage Width", engine.getStageWidth() / 10 + "%",
                    1000, engine.getStageWidth(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setStageWidth(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "Intimate Vocal Center Proximity", engine.getDialogueBoost() / 10 + "%",
                    1000, engine.getDialogueBoost(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setDialogueBoost(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "Silky Instrument Separation", engine.getCrystalClarity() / 10 + "%",
                    1000, engine.getCrystalClarity(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setCrystalClarity(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "Controlled Studio Sub-Bass", engine.getBassStrength() / 10 + "%",
                    1000, engine.getBassStrength(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setBassStrength(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addEngineToggleRow(activity, box, "Late-Night Smooth Volume Leveler",
                    "Balanced dynamic headroom without harsh peaks", engine.isNightMode(),
                    new CompoundButton.OnCheckedChangeListener() {
                        @Override public void onCheckedChanged(CompoundButton b, boolean c) {
                            engine.setNightMode(c);
                            ensureThisEngineActive.run();
                        }
                    });
        } else {
            // Dolby Atmos Studio
            LinearLayout spkCard = new LinearLayout(activity);
            spkCard.setOrientation(LinearLayout.HORIZONTAL);
            spkCard.setGravity(Gravity.CENTER_VERTICAL);
            spkCard.setBackground(UiHelper.borderedRectPx(
                    activity, UiHelper.BG_ELEVATED, UiHelper.withAlpha(spec.accentColor, 95), 1, 12));
            int spPad = UiHelper.dp(activity, 11);
            spkCard.setPadding(spPad, spPad, spPad, spPad);
            LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            spLp.topMargin = UiHelper.dp(activity, 4);
            spkCard.setLayoutParams(spLp);
            LinearLayout spkCol = new LinearLayout(activity);
            spkCol.setOrientation(LinearLayout.VERTICAL);
            spkCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView spkTitle = new TextView(activity);
            spkTitle.setText("Interactive 7.1 Speaker Room Map");
            spkTitle.setTextColor(UiHelper.TEXT_PRIMARY);
            spkTitle.setTextSize(13);
            spkTitle.setTypeface(null, Typeface.BOLD);
            spkCol.addView(spkTitle);
            final TextView spkSub = new TextView(activity);
            spkSub.setText(engine.getSpeakerSummary() + " • Tap FL/FR/C/LFE/SL/SR/RL/RR");
            spkSub.setTextColor(spec.accentColor);
            spkSub.setTextSize(11);
            spkCol.addView(spkSub);
            spkCard.addView(spkCol);
            TextView spkGo = new TextView(activity);
            spkGo.setText("Set ›");
            spkGo.setTextColor(spec.accentColor);
            spkGo.setTextSize(12);
            spkGo.setTypeface(null, Typeface.BOLD);
            spkCard.addView(spkGo);
            spkCard.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    showSpeakerSetupDialog(activity, engine, new Runnable() {
                        @Override public void run() {
                            spkSub.setText(engine.getSpeakerSummary() + " • Tap FL/FR/C/LFE/SL/SR/RL/RR");
                            ensureThisEngineActive.run();
                        }
                    });
                }
            });
            box.addView(spkCard);

            addSliderRow(activity, box, "7.1.2 Overhead Height Channels", engine.getHeightElevation() / 10 + "%",
                    1000, engine.getHeightElevation(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setHeightElevation(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "Cinema Spatial Surround", engine.getSurroundStrength() / 10 + "%",
                    1000, engine.getSurroundStrength(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setSurroundStrength(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addSliderRow(activity, box, "Dolby Deep Bass Boost", engine.getBassStrength() / 10 + "%",
                    1000, engine.getBassStrength(), new SliderCallback() {
                        @Override public String onChanged(int p, boolean u) {
                            if (u) engine.setBassStrength(p);
                            return (p / 10) + "%";
                        }
                    }, ensureThisEngineActive);
            addEngineToggleRow(activity, box, "Dolby Night Mode (Volume Leveler)",
                    "Softens loud booms & boosts quiet dialogue", engine.isNightMode(),
                    new CompoundButton.OnCheckedChangeListener() {
                        @Override public void onCheckedChanged(CompoundButton b, boolean c) {
                            engine.setNightMode(c);
                            ensureThisEngineActive.run();
                        }
                    });
        }

        // Shared Room Acoustics & Mastering Controls for every Engine Studio
        addReverbPillRow(activity, box, "3D Room Acoustics (" + spec.shortBadge + ")", engine, ensureThisEngineActive);
        if (DolbyAudioEngine.ENGINE_DOLBY_ATMOS.equals(spec.name)) {
            addEngineToggleRow(activity, box, "Digital Studio Mastering (MBC + Limiter)",
                    "3-band dynamic range enhancer & anti-distortion limiter", engine.isStudioMbcEnabled(),
                    new CompoundButton.OnCheckedChangeListener() {
                        @Override public void onCheckedChanged(CompoundButton b, boolean c) {
                            engine.setStudioMbcEnabled(c);
                            ensureThisEngineActive.run();
                        }
                    });
        }

        // Bottom Actions: Test Sound + Reset + Full 5-Band EQ + Done
        final Button[] testBtnHolder = new Button[1];
        final UniversalPlayer[] testMpHolder = new UniversalPlayer[1];
        sv.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) {
                if (testMpHolder[0] != null) {
                    sActiveTestPlayer = null;
                    try { testMpHolder[0].release(); } catch (Throwable ignored) {}
                    testMpHolder[0] = null;
                    if (sessionId > 0) engine.attachToSession(sessionId);
                }
            }
        });

        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = UiHelper.dp(activity, 14);
        btnRow.setLayoutParams(brLp);

        Button testBtn = new Button(activity);
        testBtn.setText("🎧 Test");
        testBtn.setAllCaps(false);
        testBtn.setTextSize(11.5f);
        testBtn.setTextColor(spec.accentColor);
        testBtn.setBackground(UiHelper.borderedRectPx(
                activity, UiHelper.BG_ELEVATED, UiHelper.withAlpha(spec.accentColor, 140), 1, 12));
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 40), 0.9f);
        tbLp.rightMargin = UiHelper.dp(activity, 6);
        testBtn.setLayoutParams(tbLp);
        testBtnHolder[0] = testBtn;
        testBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (testMpHolder[0] != null) {
                    sActiveTestPlayer = null;
                    try { testMpHolder[0].release(); } catch (Throwable ignored) {}
                    testMpHolder[0] = null;
                    if (sessionId > 0) engine.attachToSession(sessionId);
                    testBtnHolder[0].setText("🎧 Test");
                    return;
                }
                ensureThisEngineActive.run();
                startSoundLabTestAudio(activity, engine, sessionId, testMpHolder, testBtnHolder, "🎧 Test", "⏹ Stop");
            }
        });
        btnRow.addView(testBtn);

        Button eqBtn = new Button(activity);
        eqBtn.setText("5-Band EQ ›");
        eqBtn.setAllCaps(false);
        eqBtn.setTextSize(11.5f);
        eqBtn.setTextColor(UiHelper.TEXT_PRIMARY);
        eqBtn.setBackground(UiHelper.borderedRectPx(
                activity, UiHelper.BG_ELEVATED, UiHelper.withAlpha(spec.accentColor, 120), 1, 12));
        eqBtn.setLayoutParams(new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 40), 1.15f));
        eqBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                showDialog(activity, engine, sessionId, onChanged);
            }
        });
        btnRow.addView(eqBtn);

        Button doneBtn = new Button(activity);
        doneBtn.setText("Done");
        doneBtn.setAllCaps(false);
        doneBtn.setTextSize(12);
        doneBtn.setTypeface(null, Typeface.BOLD);
        doneBtn.setTextColor(UiHelper.contrastTextOn(spec.accentColor));
        doneBtn.setBackground(UiHelper.roundRectPx(activity, spec.accentColor, 12));
        LinearLayout.LayoutParams dbLp = new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 40), 0.9f);
        dbLp.leftMargin = UiHelper.dp(activity, 6);
        doneBtn.setLayoutParams(dbLp);
        doneBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (holder[0] != null) holder[0].dismiss(); }
        });
        btnRow.addView(doneBtn);
        box.addView(btnRow);

        AlertDialog dlg = new AlertDialog.Builder(activity).setView(sv).create();
        holder[0] = dlg;
        dlg.show();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
    }

    /**
     * Plays the bundled 7.1 calibration WAV through UniversalPlayer (LibVLC C++ DSP pipeline)
     * so every Sound Lab engine & BT/Earbuds/Speaker route profile is audibly heard on Test Sound!
     */
    private static void startSoundLabTestAudio(
            final Activity activity,
            final DolbyAudioEngine engine,
            final int restoreSessionId,
            final UniversalPlayer[] mpHolder,
            final Button[] btnHolder,
            final String idleLabel,
            final String stopLabel) {
        try {
            java.io.File out = new java.io.File(activity.getCacheDir(), "dolby_71_test.wav");
            if (!out.isFile() || out.length() < 4096) {
                java.io.File tmp = new java.io.File(out.getAbsolutePath() + ".tmp");
                try (java.io.InputStream in = activity.getAssets().open("ambient/dolby_71_test.wav");
                     java.io.FileOutputStream fos = new java.io.FileOutputStream(tmp)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) != -1) fos.write(buf, 0, n);
                }
                if (!tmp.renameTo(out)) {
                    tmp.delete();
                }
            }
            final String playUri = out.isFile()
                    ? android.net.Uri.fromFile(out).toString()
                    : (DolbyAudioEngine.ASSET_PREFIX + "ambient/dolby_71_test.wav");
            final UniversalPlayer up = new UniversalPlayer(activity.getApplicationContext(), true);
            up.setCallbacks(new UniversalPlayer.Callbacks() {
                @Override public void onPrepared(UniversalPlayer p) {
                    if (mpHolder[0] != p) return;
                    p.ensureSoundLabDspActive(engine, false);
                    engine.applySpeakerBalance(p);
                    int sid = p.getAudioSessionId();
                    if (sid > 0) engine.attachToSession(sid);
                    p.start();
                    if (btnHolder[0] != null) btnHolder[0].setText(stopLabel);
                }
                @Override public void onVideoSizeChanged(UniversalPlayer p, int w, int h) {}
                @Override public void onCompletion(UniversalPlayer p) {
                    if (mpHolder[0] != p) return;
                    sActiveTestPlayer = null;
                    try { p.release(); } catch (Throwable ignored) {}
                    mpHolder[0] = null;
                    if (restoreSessionId > 0) engine.attachToSession(restoreSessionId);
                    if (btnHolder[0] != null) btnHolder[0].setText(idleLabel);
                }
                @Override public void onError(UniversalPlayer p, String msg) {
                    if (mpHolder[0] != p) return;
                    sActiveTestPlayer = null;
                    try { p.release(); } catch (Throwable ignored) {}
                    mpHolder[0] = null;
                    if (restoreSessionId > 0) engine.attachToSession(restoreSessionId);
                    if (btnHolder[0] != null) btnHolder[0].setText(idleLabel);
                    Toast.makeText(activity, "Could not start 7.1 test", Toast.LENGTH_SHORT).show();
                }
                @Override public void onPlayStateChanged(boolean playing) {}
            });
            mpHolder[0] = up;
            sActiveTestPlayer = new java.lang.ref.WeakReference<>(up);
            up.openAndPrepareAsync(playUri);
        } catch (Throwable t) {
            Toast.makeText(activity, "Could not start 7.1 test", Toast.LENGTH_SHORT).show();
        }
    }

    private static void addEngineToggleRow(Activity a, LinearLayout root, String title, String sub,
                                           boolean checked, CompoundButton.OnCheckedChangeListener cb) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiHelper.dp(a, 10);
        row.setLayoutParams(lp);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView tTv = new TextView(a);
        tTv.setText(title);
        tTv.setTextColor(UiHelper.TEXT_PRIMARY);
        tTv.setTextSize(12.5f);
        tTv.setTypeface(null, Typeface.BOLD);
        col.addView(tTv);
        TextView sTv = new TextView(a);
        sTv.setText(sub);
        sTv.setTextColor(UiHelper.TEXT_SECONDARY);
        sTv.setTextSize(10.5f);
        col.addView(sTv);
        row.addView(col);
        Switch sw = new Switch(a);
        sw.setChecked(checked);
        UiHelper.styleHighContrastSwitch(sw, a);
        sw.setOnCheckedChangeListener(cb);
        row.addView(sw);
        root.addView(row);
    }

    private static void addReverbPillRow(final Activity a, LinearLayout root, String label,
                                         final DolbyAudioEngine engine, final Runnable onChange) {
        addSectionLabel(a, root, label);
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final TextView[] btns = new TextView[DolbyAudioEngine.REVERB_LABELS.length];
        for (int i = 0; i < DolbyAudioEngine.REVERB_LABELS.length; i++) {
            final int idx = i;
            TextView p = UiHelper.makePill(a, DolbyAudioEngine.REVERB_LABELS[i], engine.getReverbIndex() == i);
            p.setTextSize(10.5f);
            p.setPadding(UiHelper.dp(a, 4), UiHelper.dp(a, 6), UiHelper.dp(a, 4), UiHelper.dp(a, 6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = UiHelper.dp(a, 4);
            p.setLayoutParams(lp);
            btns[i] = p;
            p.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    engine.setReverbIndex(idx);
                    for (int j = 0; j < btns.length; j++) {
                        boolean sel = (j == idx);
                        btns[j].setTextColor(sel ? (UiHelper.isLightTheme(a) ? 0xFFFFFFFF : UiHelper.BG_DARK) : UiHelper.TEXT_SECONDARY);
                        btns[j].setBackground(sel
                                ? UiHelper.roundRectPx(a, UiHelper.ACCENT, 18)
                                : UiHelper.borderedRectPx(a, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 18));
                    }
                    if (onChange != null) onChange.run();
                }
            });
            row.addView(p);
        }
        root.addView(row);
    }

    private static void addVirtualModePillRow(final Activity a, LinearLayout root, String label,
                                              final DolbyAudioEngine engine, final Runnable onChange) {
        addSectionLabel(a, root, label);
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final TextView[] btns = new TextView[DolbyAudioEngine.VIRTUAL_MODES.length];
        for (int i = 0; i < DolbyAudioEngine.VIRTUAL_MODES.length; i++) {
            final int idx = i;
            TextView p = UiHelper.makePill(a, DolbyAudioEngine.VIRTUAL_MODES[i], engine.getVirtualModeIndex() == i);
            p.setTextSize(10.5f);
            p.setPadding(UiHelper.dp(a, 4), UiHelper.dp(a, 6), UiHelper.dp(a, 4), UiHelper.dp(a, 6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = UiHelper.dp(a, 5);
            p.setLayoutParams(lp);
            btns[i] = p;
            p.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    engine.setVirtualModeIndex(idx);
                    for (int j = 0; j < btns.length; j++) {
                        boolean sel = (j == idx);
                        btns[j].setTextColor(sel ? (UiHelper.isLightTheme(a) ? 0xFFFFFFFF : UiHelper.BG_DARK) : UiHelper.TEXT_SECONDARY);
                        btns[j].setBackground(sel
                                ? UiHelper.roundRectPx(a, UiHelper.ACCENT, 18)
                                : UiHelper.borderedRectPx(a, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 18));
                    }
                    if (onChange != null) onChange.run();
                }
            });
            row.addView(p);
        }
        root.addView(row);
    }

    /** Custom drawn acoustic EQ curve card distinct to each of the 7 Sound Lab engines. */
    private static class EngineCurveView extends View {
        private final String title;
        private final int accentColor;
        private float[] curve;
        private final float density;
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint txtPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path linePath = new Path();
        private final Path fillPath = new Path();
        private final RectF rect = new RectF();

        EngineCurveView(Context ctx, String engineName, int accentColor, float[] curve) {
            super(ctx);
            this.title = engineName + " • Acoustic Curve";
            this.accentColor = accentColor;
            this.curve = curve;
            this.density = ctx.getResources().getDisplayMetrics().density;

            bgPaint.setColor(0xFF0A101E);
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(1.1f * density);
            borderPaint.setColor(UiHelper.withAlpha(accentColor, 110));

            linePaint.setStyle(Paint.Style.STROKE);
            linePaint.setStrokeWidth(2.4f * density);
            linePaint.setStrokeCap(Paint.Cap.ROUND);
            linePaint.setStrokeJoin(Paint.Join.ROUND);
            linePaint.setColor(accentColor);

            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(UiHelper.withAlpha(accentColor, 45));

            dotPaint.setStyle(Paint.Style.FILL);
            dotPaint.setColor(accentColor);

            txtPaint.setTextSize(9f * density);
            txtPaint.setTypeface(Typeface.DEFAULT_BOLD);
            txtPaint.setColor(0xFF94A3B8);
        }

        void updateCurve(float[] nextCurve) {
            if (nextCurve != null && nextCurve.length == 8) {
                this.curve = nextCurve;
                invalidate();
            }
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;

            float pad = 1.5f * density;
            rect.set(pad, pad, w - pad, h - pad);
            canvas.drawRoundRect(rect, 12f * density, 12f * density, bgPaint);
            canvas.drawRoundRect(rect, 12f * density, 12f * density, borderPaint);

            txtPaint.setTextAlign(Paint.Align.LEFT);
            txtPaint.setColor(accentColor);
            canvas.drawText(title, 10f * density, 14f * density, txtPaint);

            float left = 14f * density;
            float right = w - 14f * density;
            float top = 22f * density;
            float bottom = h - 16f * density;
            float spanW = right - left;
            float spanH = bottom - top;

            linePath.reset();
            fillPath.reset();
            for (int i = 0; i < curve.length; i++) {
                float x = left + spanW * (i / (float) (curve.length - 1));
                float y = bottom - spanH * curve[i];
                if (i == 0) {
                    linePath.moveTo(x, y);
                    fillPath.moveTo(x, bottom);
                    fillPath.lineTo(x, y);
                } else {
                    linePath.lineTo(x, y);
                    fillPath.lineTo(x, y);
                }
            }
            fillPath.lineTo(right, bottom);
            fillPath.close();
            canvas.drawPath(fillPath, fillPaint);
            canvas.drawPath(linePath, linePaint);

            for (int i = 0; i < curve.length; i++) {
                float x = left + spanW * (i / (float) (curve.length - 1));
                float y = bottom - spanH * curve[i];
                canvas.drawCircle(x, y, 2.7f * density, dotPaint);
            }

            txtPaint.setColor(0xFF94A3B8);
            txtPaint.setTextSize(8f * density);
            txtPaint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText("Sub 60Hz", left, h - 4f * density, txtPaint);
            txtPaint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("Vocals 1kHz", w * 0.5f, h - 4f * density, txtPaint);
            txtPaint.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText("Air 12kHz", right, h - 4f * density, txtPaint);
        }
    }

    public static void showSpeakerSetupDialog(
            final Activity activity,
            final DolbyAudioEngine engine,
            final Runnable onChanged) {
        final AlertDialog[] holder = new AlertDialog[1];

        ScrollView scroll = new ScrollView(activity);
        scroll.setBackground(UiHelper.borderedRectPx(
                activity, UiHelper.BG_MODAL, UiHelper.ACCENT_DIM, 1, 16));

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(activity, 16);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        TextView title = new TextView(activity);
        title.setText("Dolby Atmos 7.1 Speaker Setup");
        title.setTextSize(16);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(UiHelper.TEXT_PRIMARY);
        root.addView(title);

        final TextView subTv = new TextView(activity);
        subTv.setText(engine.getSpeakerSummary() + " • Tap any speaker in room to adjust its volume");
        subTv.setTextSize(11);
        subTv.setTextColor(UiHelper.ACCENT);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.bottomMargin = UiHelper.dp(activity, 10);
        subTv.setLayoutParams(sLp);
        root.addView(subTv);

        // Animated 7.1 Surround Soundstage Room Graphic (Person in center + 7 speakers + Sub emitting waves)
        final SeekBar[] spkBars = new SeekBar[DolbyAudioEngine.SPEAKER_COUNT];
        final TextView[] spkPctTvs = new TextView[DolbyAudioEngine.SPEAKER_COUNT];
        final TextView[] presetBtns = new TextView[DolbyAudioEngine.SPEAKER_PRESETS.length];
        final SurroundStageView[] stageCanvasRef = new SurroundStageView[1];
        final int[] selectedCh = new int[]{0};

        // Focused Speaker On-Spot Volume Card widgets (shown directly below the 7.1 diagram)
        final TextView focusTitleTv = new TextView(activity);
        final TextView focusPctTv = new TextView(activity);
        final SeekBar focusBar = new SeekBar(activity);
        final TextView focusHintTv = new TextView(activity);

        final Runnable refreshAllUi = new Runnable() {
            @Override
            public void run() {
                syncSpeakerUi(activity, engine, stageCanvasRef[0], spkBars, spkPctTvs, presetBtns, subTv,
                        selectedCh[0], focusTitleTv, focusPctTv, focusBar, focusHintTv);
            }
        };

        final SurroundStageView stageView = new SurroundStageView(activity, engine, new SurroundStageView.SpeakerTapCb() {
            @Override
            public void onSpeakerTapped(int chIdx) {
                selectedCh[0] = chIdx;
                if (stageCanvasRef[0] != null) stageCanvasRef[0].setSelectedChannel(chIdx);
                refreshAllUi.run();
                if (onChanged != null) onChanged.run();
            }
        });
        stageView.setSelectedChannel(0);
        stageCanvasRef[0] = stageView;
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(activity, 250));
        stageView.setLayoutParams(stLp);
        root.addView(stageView);

        // Interactive Selected-Speaker On-Spot Volume Card (adjust tapped speaker directly!)
        LinearLayout focusCard = new LinearLayout(activity);
        focusCard.setOrientation(LinearLayout.VERTICAL);
        int fcPad = UiHelper.dp(activity, 10);
        focusCard.setPadding(fcPad, fcPad, fcPad, fcPad);
        focusCard.setBackground(UiHelper.borderedRectPx(
                activity, UiHelper.BG_ELEVATED, UiHelper.ACCENT_DIM, 1, 12));
        LinearLayout.LayoutParams fcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fcLp.topMargin = UiHelper.dp(activity, 8);
        focusCard.setLayoutParams(fcLp);

        LinearLayout focusHeader = new LinearLayout(activity);
        focusHeader.setOrientation(LinearLayout.HORIZONTAL);
        focusHeader.setGravity(Gravity.CENTER_VERTICAL);

        focusTitleTv.setTextColor(UiHelper.TEXT_PRIMARY);
        focusTitleTv.setTextSize(12.5f);
        focusTitleTv.setTypeface(null, Typeface.BOLD);
        focusTitleTv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        focusHeader.addView(focusTitleTv);

        focusPctTv.setTextColor(UiHelper.ACCENT);
        focusPctTv.setTextSize(13f);
        focusPctTv.setTypeface(null, Typeface.BOLD);
        focusPctTv.setPadding(0, 0, UiHelper.dp(activity, 8), 0);
        focusHeader.addView(focusPctTv);

        TextView testBtn = UiHelper.makePill(activity, "Test Ch", true);
        testBtn.setTextSize(10.5f);
        testBtn.setPadding(UiHelper.dp(activity, 10), UiHelper.dp(activity, 5),
                UiHelper.dp(activity, 10), UiHelper.dp(activity, 5));
        testBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                playSpeakerTestChime(activity, selectedCh[0], engine.getSpeakerLevel(selectedCh[0]));
            }
        });
        focusHeader.addView(testBtn);

        TextView sweepBtn = UiHelper.makePill(activity, "Sweep 8 Ch", false);
        sweepBtn.setTextSize(10.5f);
        sweepBtn.setPadding(UiHelper.dp(activity, 9), UiHelper.dp(activity, 5),
                UiHelper.dp(activity, 9), UiHelper.dp(activity, 5));
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swLp.leftMargin = UiHelper.dp(activity, 5);
        sweepBtn.setLayoutParams(swLp);
        final int[] sweepOrder = {0, 2, 1, 5, 7, 6, 4, 3}; // Clockwise around room -> Subwoofer
        sweepBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                for (int step = 0; step < sweepOrder.length; step++) {
                    final int chStep = sweepOrder[step];
                    stageView.postDelayed(new Runnable() {
                        @Override public void run() {
                            if (!stageView.isAttachedToWindow()) return;
                            selectedCh[0] = chStep;
                            stageView.setSelectedChannel(chStep);
                            refreshAllUi.run();
                            playSpeakerTestChime(activity, chStep, engine.getSpeakerLevel(chStep));
                        }
                    }, step * 480L);
                }
            }
        });
        focusHeader.addView(sweepBtn);
        focusCard.addView(focusHeader);

        focusBar.setMax(100);
        LinearLayout.LayoutParams fbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fbLp.topMargin = UiHelper.dp(activity, 4);
        focusBar.setLayoutParams(fbLp);
        focusBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    engine.setSpeakerLevel(selectedCh[0], progress);
                    refreshAllUi.run();
                    if (onChanged != null) onChanged.run();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        focusCard.addView(focusBar);

        LinearLayout quickRow = new LinearLayout(activity);
        quickRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams qrLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qrLp.topMargin = UiHelper.dp(activity, 4);
        quickRow.setLayoutParams(qrLp);

        String[] qLabels = {"Mute", "-15%", "50%", "+15%", "100%"};
        final int[] qDeltas = {0, -15, 50, 15, 100};
        final boolean[] qAbs = {true, false, true, false, true};
        for (int q = 0; q < qLabels.length; q++) {
            final int qIdx = q;
            TextView qBtn = UiHelper.makePill(activity, qLabels[q], false);
            qBtn.setTextSize(10f);
            qBtn.setPadding(UiHelper.dp(activity, 2), UiHelper.dp(activity, 4),
                    UiHelper.dp(activity, 2), UiHelper.dp(activity, 4));
            LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (q > 0) qlp.leftMargin = UiHelper.dp(activity, 4);
            qBtn.setLayoutParams(qlp);
            qBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    int ch = selectedCh[0];
                    int next = qAbs[qIdx]
                            ? qDeltas[qIdx]
                            : Math.max(0, Math.min(100, engine.getSpeakerLevel(ch) + qDeltas[qIdx]));
                    engine.setSpeakerLevel(ch, next);
                    refreshAllUi.run();
                    if (onChanged != null) onChanged.run();
                }
            });
            quickRow.addView(qBtn);
        }
        focusCard.addView(quickRow);

        focusHintTv.setTextSize(10f);
        focusHintTv.setTextColor(UiHelper.TEXT_SECONDARY);
        LinearLayout.LayoutParams fhLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fhLp.topMargin = UiHelper.dp(activity, 5);
        focusHintTv.setLayoutParams(fhLp);
        focusCard.addView(focusHintTv);
        root.addView(focusCard);

        // Live Virtual Effect Switch + Mode Pills + Surround Strength directly in 7.1 Dialog
        LinearLayout vRow = new LinearLayout(activity);
        vRow.setOrientation(LinearLayout.HORIZONTAL);
        vRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams vrLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vrLp.topMargin = UiHelper.dp(activity, 10);
        vRow.setLayoutParams(vrLp);

        TextView vLbl = new TextView(activity);
        vLbl.setText("7.1 Virtual Surround Effect");
        vLbl.setTextColor(UiHelper.TEXT_PRIMARY);
        vLbl.setTextSize(12.5f);
        vLbl.setTypeface(null, Typeface.BOLD);
        vLbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        vRow.addView(vLbl);

        Switch vSwitch = new Switch(activity);
        UiHelper.styleHighContrastSwitch(vSwitch, activity);
        vSwitch.setChecked(engine.isAtmosEnabled() && engine.isAtmos71Enabled());
        vSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                engine.setAtmos71Enabled(isChecked);
                if (isChecked && !engine.isAtmosEnabled()) engine.setAtmosEnabled(true);
                stageView.invalidate();
                if (onChanged != null) onChanged.run();
            }
        });
        vRow.addView(vSwitch);
        root.addView(vRow);

        LinearLayout vModeRow = new LinearLayout(activity);
        vModeRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams vmLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vmLp.topMargin = UiHelper.dp(activity, 6);
        vModeRow.setLayoutParams(vmLp);
        final TextView[] vModeBtns = new TextView[DolbyAudioEngine.VIRTUAL_MODES.length];
        for (int i = 0; i < DolbyAudioEngine.VIRTUAL_MODES.length; i++) {
            final int idx = i;
            TextView pill = UiHelper.makePill(
                    activity, DolbyAudioEngine.VIRTUAL_MODES[i], engine.getVirtualModeIndex() == i);
            pill.setTextSize(10.5f);
            pill.setPadding(UiHelper.dp(activity, 4), UiHelper.dp(activity, 5),
                    UiHelper.dp(activity, 4), UiHelper.dp(activity, 5));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = UiHelper.dp(activity, 5);
            pill.setLayoutParams(lp);
            vModeBtns[i] = pill;
            pill.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    engine.setVirtualModeIndex(idx);
                    for (int j = 0; j < vModeBtns.length; j++) {
                        boolean sel = j == idx;
                        vModeBtns[j].setTextColor(sel
                                ? (UiHelper.isLightTheme(activity) ? 0xFFFFFFFF : UiHelper.BG_DARK)
                                : UiHelper.TEXT_SECONDARY);
                        vModeBtns[j].setBackground(sel
                                ? UiHelper.roundRectPx(activity, UiHelper.ACCENT, 18)
                                : UiHelper.borderedRectPx(activity, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 18));
                    }
                    stageView.invalidate();
                    if (onChanged != null) onChanged.run();
                }
            });
            vModeRow.addView(pill);
        }
        root.addView(vModeRow);

        addSliderRow(activity, root, "Virtual Effect Strength",
                (engine.getSurroundStrength() / 10) + "%", 1000, engine.getSurroundStrength(),
                new SliderCallback() {
                    @Override
                    public String onChanged(int p, boolean fromUser) {
                        if (fromUser) {
                            engine.setSurroundStrength(p);
                            stageView.invalidate();
                            if (onChanged != null) onChanged.run();
                        }
                        return (p / 10) + "%";
                    }
                });

        // Speaker Presets
        addSectionLabel(activity, root, "Speaker Configuration Preset");
        LinearLayout presetRow1 = new LinearLayout(activity);
        presetRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout presetRow2 = new LinearLayout(activity);
        presetRow2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams pr2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pr2Lp.topMargin = UiHelper.dp(activity, 6);
        presetRow2.setLayoutParams(pr2Lp);

        for (int i = 0; i < DolbyAudioEngine.SPEAKER_PRESETS.length; i++) {
            final String preset = DolbyAudioEngine.SPEAKER_PRESETS[i];
            boolean sel = preset.equals(engine.getSpeakerPreset());
            TextView pill = UiHelper.makePill(activity, preset, sel);
            pill.setTextSize(11);
            pill.setPadding(UiHelper.dp(activity, 4), UiHelper.dp(activity, 6),
                    UiHelper.dp(activity, 4), UiHelper.dp(activity, 6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            boolean firstInRow = (i == 0 || i == 3);
            if (!firstInRow) lp.leftMargin = UiHelper.dp(activity, 4);
            pill.setLayoutParams(lp);
            presetBtns[i] = pill;
            pill.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    engine.applySpeakerPreset(preset);
                    refreshAllUi.run();
                    if (onChanged != null) onChanged.run();
                }
            });
            if (i < 3) presetRow1.addView(pill);
            else presetRow2.addView(pill);
        }
        root.addView(presetRow1);
        root.addView(presetRow2);

        // Individual 7.1 Channel Sliders (Tap label to select speaker + individual - / + / Test buttons)
        addSectionLabel(activity, root, "All 8 Speakers · Individual Volume & Test");
        for (int i = 0; i < DolbyAudioEngine.SPEAKER_COUNT; i++) {
            final int chIdx = i;
            LinearLayout chRow = new LinearLayout(activity);
            chRow.setOrientation(LinearLayout.HORIZONTAL);
            chRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            crLp.topMargin = UiHelper.dp(activity, 5);
            chRow.setLayoutParams(crLp);

            TextView nameTv = new TextView(activity);
            nameTv.setText(DolbyAudioEngine.SPEAKER_CODES[i] + " · " + DolbyAudioEngine.SPEAKER_NAMES[i]);
            nameTv.setTextColor(UiHelper.TEXT_SECONDARY);
            nameTv.setTextSize(10.5f);
            nameTv.setSingleLine(true);
            nameTv.setLayoutParams(new LinearLayout.LayoutParams(
                    UiHelper.dp(activity, 112), ViewGroup.LayoutParams.WRAP_CONTENT));
            nameTv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedCh[0] = chIdx;
                    stageView.setSelectedChannel(chIdx);
                    refreshAllUi.run();
                }
            });
            chRow.addView(nameTv);

            TextView minusBtn = new TextView(activity);
            minusBtn.setText("-");
            minusBtn.setGravity(Gravity.CENTER);
            minusBtn.setTextSize(12);
            minusBtn.setTypeface(null, Typeface.BOLD);
            minusBtn.setTextColor(UiHelper.TEXT_PRIMARY);
            minusBtn.setBackground(UiHelper.borderedRectPx(
                    activity, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 7));
            minusBtn.setLayoutParams(new LinearLayout.LayoutParams(
                    UiHelper.dp(activity, 24), UiHelper.dp(activity, 24)));
            minusBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedCh[0] = chIdx;
                    stageView.setSelectedChannel(chIdx);
                    int next = Math.max(0, engine.getSpeakerLevel(chIdx) - 10);
                    engine.setSpeakerLevel(chIdx, next);
                    refreshAllUi.run();
                    if (onChanged != null) onChanged.run();
                }
            });
            chRow.addView(minusBtn);

            SeekBar bar = new SeekBar(activity);
            bar.setMax(100);
            bar.setProgress(engine.getSpeakerLevel(i));
            bar.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            spkBars[i] = bar;
            chRow.addView(bar);

            TextView plusBtn = new TextView(activity);
            plusBtn.setText("+");
            plusBtn.setGravity(Gravity.CENTER);
            plusBtn.setTextSize(12);
            plusBtn.setTypeface(null, Typeface.BOLD);
            plusBtn.setTextColor(UiHelper.TEXT_PRIMARY);
            plusBtn.setBackground(UiHelper.borderedRectPx(
                    activity, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 7));
            plusBtn.setLayoutParams(new LinearLayout.LayoutParams(
                    UiHelper.dp(activity, 24), UiHelper.dp(activity, 24)));
            plusBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedCh[0] = chIdx;
                    stageView.setSelectedChannel(chIdx);
                    int next = Math.min(100, engine.getSpeakerLevel(chIdx) + 10);
                    engine.setSpeakerLevel(chIdx, next);
                    refreshAllUi.run();
                    if (onChanged != null) onChanged.run();
                }
            });
            chRow.addView(plusBtn);

            final TextView pctTv = new TextView(activity);
            pctTv.setTextColor(UiHelper.ACCENT);
            pctTv.setTextSize(10.5f);
            pctTv.setGravity(Gravity.END);
            pctTv.setLayoutParams(new LinearLayout.LayoutParams(
                    UiHelper.dp(activity, 36), ViewGroup.LayoutParams.WRAP_CONTENT));
            spkPctTvs[i] = pctTv;
            chRow.addView(pctTv);

            TextView chTestBtn = new TextView(activity);
            chTestBtn.setText("\u25B6");
            chTestBtn.setGravity(Gravity.CENTER);
            chTestBtn.setTextSize(9.5f);
            chTestBtn.setTextColor(UiHelper.ACCENT);
            chTestBtn.setBackground(UiHelper.borderedRectPx(
                    activity, UiHelper.BG_ELEVATED, UiHelper.ACCENT_DIM, 1, 7));
            LinearLayout.LayoutParams ctLp = new LinearLayout.LayoutParams(
                    UiHelper.dp(activity, 24), UiHelper.dp(activity, 24));
            ctLp.leftMargin = UiHelper.dp(activity, 4);
            chTestBtn.setLayoutParams(ctLp);
            chTestBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedCh[0] = chIdx;
                    stageView.setSelectedChannel(chIdx);
                    refreshAllUi.run();
                    playSpeakerTestChime(activity, chIdx, engine.getSpeakerLevel(chIdx));
                }
            });
            chRow.addView(chTestBtn);

            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser) {
                        selectedCh[0] = chIdx;
                        stageView.setSelectedChannel(chIdx);
                        engine.setSpeakerLevel(chIdx, progress);
                        refreshAllUi.run();
                        if (onChanged != null) onChanged.run();
                    }
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
            root.addView(chRow);
        }

        refreshAllUi.run();

        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = UiHelper.dp(activity, 14);
        btnRow.setLayoutParams(brLp);

        Button resetBtn = new Button(activity);
        resetBtn.setText("Reset 7.1");
        resetBtn.setAllCaps(false);
        resetBtn.setTextSize(12);
        resetBtn.setTextColor(UiHelper.TEXT_PRIMARY);
        resetBtn.setBackground(UiHelper.borderedRectPx(
                activity, UiHelper.BG_ELEVATED, UiHelper.ACCENT, 1, 10));
        resetBtn.setLayoutParams(new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 40), 1f));
        resetBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                engine.resetSpeakers();
                refreshAllUi.run();
                if (onChanged != null) onChanged.run();
            }
        });
        btnRow.addView(resetBtn);

        Button doneBtn = new Button(activity);
        doneBtn.setText("Done");
        doneBtn.setAllCaps(false);
        doneBtn.setTextSize(12);
        doneBtn.setTextColor(UiHelper.isLightTheme(activity) ? 0xFFFFFFFF : UiHelper.BG_DARK);
        doneBtn.setBackground(UiHelper.roundRectPx(activity, UiHelper.ACCENT, 10));
        LinearLayout.LayoutParams dbLp = new LinearLayout.LayoutParams(
                UiHelper.dp(activity, 100), UiHelper.dp(activity, 40));
        dbLp.leftMargin = UiHelper.dp(activity, 8);
        doneBtn.setLayoutParams(dbLp);
        doneBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        btnRow.addView(doneBtn);
        root.addView(btnRow);

        AlertDialog dlg = new AlertDialog.Builder(activity)
                .setView(scroll)
                .create();
        holder[0] = dlg;
        dlg.show();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
    }

    private static void syncSpeakerUi(
            Activity a,
            DolbyAudioEngine engine,
            SurroundStageView stageView,
            SeekBar[] spkBars,
            TextView[] spkPctTvs,
            TextView[] presetBtns,
            TextView subTv,
            int selectedCh,
            TextView focusTitleTv,
            TextView focusPctTv,
            SeekBar focusBar,
            TextView focusHintTv) {
        String activePreset = engine.getSpeakerPreset();
        subTv.setText(engine.getSpeakerSummary() + " • Tap any speaker in room to select & control");
        if (stageView != null) stageView.invalidate();
        if (selectedCh >= 0 && selectedCh < DolbyAudioEngine.SPEAKER_COUNT) {
            int fLvl = engine.getSpeakerLevel(selectedCh);
            focusTitleTv.setText(DolbyAudioEngine.SPEAKER_CODES[selectedCh]
                    + " · " + DolbyAudioEngine.SPEAKER_NAMES[selectedCh]);
            focusPctTv.setText(fLvl > 0 ? fLvl + "%" : "MUTED");
            focusPctTv.setTextColor(fLvl > 0 ? UiHelper.ACCENT : UiHelper.TEXT_SECONDARY);
            if (focusBar.getProgress() != fLvl) focusBar.setProgress(fLvl);
            String hint;
            if (selectedCh == 2) hint = "Controls clear vocal & dialogue presence (450Hz-3.5kHz)";
            else if (selectedCh == 3) hint = "Controls deep sub-bass punch (<=180Hz + Bass Boost)";
            else if (selectedCh == 0 || selectedCh == 4 || selectedCh == 6) {
                hint = "Shapes Left acoustic field & surround projection";
            } else {
                hint = "Shapes Right acoustic field & surround projection";
            }
            focusHintTv.setText(hint);
        }
        for (int i = 0; i < DolbyAudioEngine.SPEAKER_COUNT; i++) {
            int lvl = engine.getSpeakerLevel(i);
            boolean active = lvl > 0;
            if (spkBars[i] != null && spkBars[i].getProgress() != lvl) {
                spkBars[i].setProgress(lvl);
            }
            if (spkPctTvs[i] != null) {
                spkPctTvs[i].setText(active ? lvl + "%" : "OFF");
                spkPctTvs[i].setTextColor(active ? UiHelper.ACCENT : UiHelper.TEXT_SECONDARY);
            }
        }
        for (int i = 0; i < DolbyAudioEngine.SPEAKER_PRESETS.length; i++) {
            boolean sel = DolbyAudioEngine.SPEAKER_PRESETS[i].equals(activePreset);
            presetBtns[i].setTextColor(sel
                    ? (UiHelper.isLightTheme(a) ? 0xFFFFFFFF : UiHelper.BG_DARK)
                    : UiHelper.TEXT_SECONDARY);
            presetBtns[i].setBackground(sel
                    ? UiHelper.roundRectPx(a, UiHelper.ACCENT, 18)
                    : UiHelper.borderedRectPx(a, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 18));
        }
    }

    /** Synthesize a localized stereo chime/thump for an individual 7.1 speaker at its current volume. */
    private static void playSpeakerTestChime(final Context ctx, final int chIdx, final int levelPct) {
        if (levelPct <= 0) {
            Toast.makeText(ctx, DolbyAudioEngine.SPEAKER_CODES[chIdx]
                    + " is muted (0%) — raise slider to hear test", Toast.LENGTH_SHORT).show();
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                AudioTrack track = null;
                try {
                    int sr = 44100;
                    int frames = (int) (sr * 0.42f);
                    short[] pcm = new short[frames * 2];
                    float gain = Math.max(0.05f, Math.min(1f, (float) Math.pow(levelPct / 100f, 1.15)));

                    // Stereo pan weights matched cleanly to physical 7.1 speaker placement
                    float panL = 0.7f, panR = 0.7f;
                    double fStart = 520.0, fEnd = 780.0;
                    boolean pulse = false;
                    if (chIdx == 0) { panL = 1.0f; panR = 0.06f; fStart = 440; fEnd = 660; }
                    else if (chIdx == 1) { panL = 0.06f; panR = 1.0f; fStart = 440; fEnd = 660; }
                    else if (chIdx == 2) { panL = 0.85f; panR = 0.85f; fStart = 540; fEnd = 810; }
                    else if (chIdx == 3) { panL = 0.95f; panR = 0.95f; fStart = 92; fEnd = 52; }
                    else if (chIdx == 4) { panL = 1.0f; panR = 0.0f; fStart = 760; fEnd = 1040; }
                    else if (chIdx == 5) { panL = 0.0f; panR = 1.0f; fStart = 760; fEnd = 1040; }
                    else if (chIdx == 6) { panL = 1.0f; panR = 0.0f; fStart = 620; fEnd = 900; pulse = true; }
                    else if (chIdx == 7) { panL = 0.0f; panR = 1.0f; fStart = 620; fEnd = 900; pulse = true; }

                    double phase = 0.0;
                    for (int i = 0; i < frames; i++) {
                        float t = (float) i / frames;
                        float env = (t < 0.08f) ? (t / 0.08f) : (float) Math.pow(1.0 - (t - 0.08f) / 0.92f, 1.35);
                        if (pulse && t > 0.36f && t < 0.48f) env *= 0.15f;
                        double freq = fStart + (fEnd - fStart) * t;
                        phase += (2.0 * Math.PI * freq) / sr;
                        double wave = Math.sin(phase) * (chIdx == 3 ? 0.95 : 0.72)
                                + (chIdx == 3 ? Math.sin(phase * 0.5) * 0.25 : Math.sin(phase * 2.0) * 0.16);
                        float sample = (float) (wave * env * gain * 21000.0);
                        pcm[i * 2] = (short) Math.max(-32767, Math.min(32767, Math.round(sample * panL)));
                        pcm[i * 2 + 1] = (short) Math.max(-32767, Math.min(32767, Math.round(sample * panR)));
                    }

                    int minBuf = AudioTrack.getMinBufferSize(
                            sr, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
                    int bufBytes = Math.max(minBuf, pcm.length * 2);
                    if (Build.VERSION.SDK_INT >= 23) {
                        track = new AudioTrack.Builder()
                                .setAudioAttributes(new AudioAttributes.Builder()
                                        .setUsage(AudioAttributes.USAGE_MEDIA)
                                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                        .build())
                                .setAudioFormat(new AudioFormat.Builder()
                                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                        .setSampleRate(sr)
                                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                                        .build())
                                .setBufferSizeInBytes(bufBytes)
                                .setTransferMode(AudioTrack.MODE_STATIC)
                                .build();
                    } else {
                        track = new AudioTrack(
                                AudioManager.STREAM_MUSIC, sr,
                                AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT,
                                bufBytes, AudioTrack.MODE_STATIC);
                    }
                    track.write(pcm, 0, pcm.length);
                    track.play();
                    Thread.sleep(460);
                } catch (Throwable ignored) {
                } finally {
                    if (track != null) {
                        try { track.stop(); } catch (Throwable ignored) {}
                        try { track.release(); } catch (Throwable ignored) {}
                    }
                }
            }
        }).start();
    }

    /**
     * Interactive 7.1 Surround Stage graphic: a person seated in the center surrounded
     * by 7 directional speakers + LFE subwoofer producing animated sound wavefronts.
     */
    private static final class SurroundStageView extends View {
        interface SpeakerTapCb {
            void onSpeakerTapped(int channelIndex);
        }

        // Angles in degrees around the seated listener (0=Right, -90=Top/Front, 180=Left, +90=Bottom)
        // Indices match DolbyAudioEngine.SPEAKER_CODES: FL(0), FR(1), C(2), LFE(3), SL(4), SR(5), RL(6), RR(7)
        private static final float[] SPEAKER_ANGLES = {
                -136f, // 0: FL
                -44f,  // 1: FR
                -90f,  // 2: C
                90f,   // 3: LFE Subwoofer
                180f,  // 4: SL
                0f,    // 5: SR
                136f,  // 6: RL
                44f    // 7: RR
        };

        private final DolbyAudioEngine engine;
        private final SpeakerTapCb tapCb;
        private final float density;
        private float animPhase = 0f;
        private int selectedChannel = 0;

        private final float[] spkX = new float[DolbyAudioEngine.SPEAKER_COUNT];
        private final float[] spkY = new float[DolbyAudioEngine.SPEAKER_COUNT];

        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint seatPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint personPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint speakerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint wavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF boxRect = new RectF();
        private final RectF arcRect = new RectF();
        private final Path conePath = new Path();

        SurroundStageView(Context ctx, DolbyAudioEngine engine, SpeakerTapCb tapCb) {
            super(ctx);
            this.engine = engine;
            this.tapCb = tapCb;
            this.density = ctx.getResources().getDisplayMetrics().density;

            bgPaint.setColor(Color.parseColor("#070B16"));
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(dp(1.2f));
            borderPaint.setColor(Color.argb(95, 56, 189, 248));

            ringPaint.setStyle(Paint.Style.STROKE);
            wavePaint.setStyle(Paint.Style.STROKE);
            wavePaint.setStrokeCap(Paint.Cap.ROUND);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        }

        private float dp(float v) { return v * density; }

        void setSelectedChannel(int ch) {
            this.selectedChannel = ch;
            invalidate();
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_UP && tapCb != null) {
                float tx = event.getX();
                float ty = event.getY();
                float bestDist = dp(34f);
                int bestIdx = -1;
                for (int i = 0; i < DolbyAudioEngine.SPEAKER_COUNT; i++) {
                    float d = (float) Math.hypot(tx - spkX[i], ty - spkY[i]);
                    if (d < bestDist) {
                        bestDist = d;
                        bestIdx = i;
                    }
                }
                if (bestIdx >= 0) {
                    tapCb.onSpeakerTapped(bestIdx);
                    return true;
                }
            }
            return true;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;

            animPhase = (animPhase + 0.045f) % 628.318f;

            boxRect.set(dp(1f), dp(1f), w - dp(1f), h - dp(1f));
            canvas.drawRoundRect(boxRect, dp(14f), dp(14f), bgPaint);
            canvas.drawRoundRect(boxRect, dp(14f), dp(14f), borderPaint);

            float cx = w * 0.5f;
            float cy = h * 0.53f;
            float rx = w * 0.37f;
            float ry = h * 0.35f;

            // Acoustic room radar rings centered on the seated listener
            ringPaint.setStrokeWidth(dp(1f));
            for (int r = 1; r <= 3; r++) {
                float f = r * 0.32f;
                ringPaint.setColor(Color.argb(r == 3 ? 55 : 35, 148, 163, 184));
                boxRect.set(cx - rx * f, cy - ry * f, cx + rx * f, cy + ry * f);
                canvas.drawOval(boxRect, ringPaint);
            }

            // Front screen indicator bar
            ringPaint.setStrokeWidth(dp(2.5f));
            ringPaint.setColor(Color.argb(140, 56, 189, 248));
            canvas.drawLine(cx - dp(44f), dp(10f), cx + dp(44f), dp(10f), ringPaint);
            textPaint.setTextSize(dp(8.5f));
            textPaint.setColor(Color.parseColor("#64748B"));
            canvas.drawText("SCREEN · " + DolbyAudioEngine.VIRTUAL_MODES[engine.getVirtualModeIndex()].toUpperCase(),
                    cx, dp(21f), textPaint);

            boolean surroundOn = engine.isAtmosEnabled() && engine.isAtmos71Enabled();
            float vStrength = 0.45f + 0.55f * (engine.getSurroundStrength() / 1000f);

            // Overhead 3D Atmos Height Channels (Top Front / Top Rear dome arcs)
            float heightFrac = engine.getHeightElevation() / 1000f;
            if (surroundOn && heightFrac > 0.05f) {
                wavePaint.setStrokeWidth(dp(1.5f));
                float pulseH = 0.70f + 0.30f * (float) Math.sin(animPhase * 1.6f);
                wavePaint.setColor(Color.argb(Math.round(135 * heightFrac * pulseH), 129, 140, 248));
                arcRect.set(cx - dp(44f), cy - dp(44f), cx + dp(44f), cy + dp(26f));
                canvas.drawArc(arcRect, 200f, 140f, false, wavePaint);
                arcRect.set(cx - dp(32f), cy - dp(34f), cx + dp(32f), cy + dp(18f));
                canvas.drawArc(arcRect, 208f, 124f, false, wavePaint);
                textPaint.setTextSize(dp(7.5f));
                textPaint.setColor(Color.argb(Math.round(190 * heightFrac), 165, 180, 252));
                canvas.drawText("TF • ATMOS HEIGHT • TR", cx, cy - dp(47f), textPaint);
            }

            // LFE Subwoofer low-frequency floor ripples
            int lfeLvl = engine.getSpeakerLevel(3);
            if (surroundOn && lfeLvl > 0) {
                float lfeFrac = (lfeLvl / 100f) * vStrength;
                for (int k = 0; k < 2; k++) {
                    float t = ((animPhase * 0.28f) + k * 0.5f) % 1f;
                    float rad = dp(18f) + t * Math.min(rx, ry) * 0.85f;
                    wavePaint.setStrokeWidth(dp(2.2f));
                    wavePaint.setColor(Color.argb(Math.round((1f - t) * 95 * lfeFrac), 236, 72, 153));
                    canvas.drawCircle(cx, cy + ry * 0.88f * (1f - t * 0.7f), rad * 0.45f, wavePaint);
                }
            }

            // Draw all 8 speakers around the listener + animated sound wavefronts heading inward
            for (int i = 0; i < DolbyAudioEngine.SPEAKER_COUNT; i++) {
                double rad = Math.toRadians(SPEAKER_ANGLES[i]);
                float sx = cx + (float) Math.cos(rad) * rx;
                float sy = cy + (float) Math.sin(rad) * ry;
                spkX[i] = sx;
                spkY[i] = sy;

                int lvl = engine.getSpeakerLevel(i);
                boolean active = lvl > 0;
                float amp = (lvl / 100f) * vStrength;
                boolean isSub = (i == 3);
                int spkColor = !active
                        ? Color.parseColor("#475569")
                        : (isSub ? Color.parseColor("#F472B6") : Color.parseColor("#22D3EE"));

                // Vector from speaker toward listener center
                float dx = cx - sx;
                float dy = cy - sy;
                float dist = Math.max(1f, (float) Math.hypot(dx, dy));
                float aimDeg = (float) Math.toDegrees(Math.atan2(dy, dx));

                // Animated directional sound waves traveling from speaker -> listener
                if (active && surroundOn) {
                    // Subtle cone energy beam
                    wavePaint.setStrokeWidth(dp(1.2f));
                    wavePaint.setColor(Color.argb(Math.round(45 * amp),
                            Color.red(spkColor), Color.green(spkColor), Color.blue(spkColor)));
                    canvas.drawLine(sx, sy, cx + (sx - cx) * 0.28f, cy + (sy - cy) * 0.28f, wavePaint);

                    for (int wv = 0; wv < 3; wv++) {
                        float t = ((animPhase * 0.35f) + wv * 0.333f + i * 0.08f) % 1f;
                        float travel = dp(14f) + t * (dist - dp(36f));
                        float waveR = dp(7f) + t * dp(18f);
                        int alpha = Math.round((1f - t) * 210 * amp);
                        wavePaint.setStrokeWidth(dp(2.0f));
                        wavePaint.setColor(Color.argb(alpha,
                                Color.red(spkColor), Color.green(spkColor), Color.blue(spkColor)));
                        float wx = sx + (dx / dist) * travel;
                        float wy = sy + (dy / dist) * travel;
                        arcRect.set(wx - waveR, wy - waveR, wx + waveR, wy + waveR);
                        canvas.drawArc(arcRect, aimDeg - 34f, 68f, false, wavePaint);
                    }
                }

                // Highlight selected speaker with glowing selection halo
                boolean isSel = (i == selectedChannel);
                if (isSel) {
                    ringPaint.setStrokeWidth(dp(2.0f));
                    ringPaint.setColor(Color.argb(215, 251, 191, 36));
                    canvas.drawCircle(sx, sy, dp(16f), ringPaint);
                }

                // Draw speaker box + horn cone aimed directly at seated listener
                canvas.save();
                canvas.translate(sx, sy);
                canvas.rotate(aimDeg);
                speakerPaint.setStyle(Paint.Style.FILL);
                speakerPaint.setColor(active ? Color.parseColor("#0F172A") : Color.parseColor("#1E293B"));
                boxRect.set(-dp(9f), -dp(7.5f), dp(2f), dp(7.5f));
                canvas.drawRoundRect(boxRect, dp(2.5f), dp(2.5f), speakerPaint);

                speakerPaint.setStyle(Paint.Style.STROKE);
                speakerPaint.setStrokeWidth(dp(isSel ? 2.2f : 1.5f));
                speakerPaint.setColor(isSel ? Color.parseColor("#FBBF24") : spkColor);
                canvas.drawRoundRect(boxRect, dp(2.5f), dp(2.5f), speakerPaint);

                conePath.reset();
                conePath.moveTo(dp(2f), -dp(4.5f));
                conePath.lineTo(dp(8.5f), -dp(8.5f));
                conePath.lineTo(dp(8.5f), dp(8.5f));
                conePath.lineTo(dp(2f), dp(4.5f));
                conePath.close();
                speakerPaint.setStyle(Paint.Style.FILL);
                speakerPaint.setColor(Color.argb(active ? 190 : 75,
                        Color.red(spkColor), Color.green(spkColor), Color.blue(spkColor)));
                canvas.drawPath(conePath, speakerPaint);
                canvas.restore();

                // Speaker label + percentage + mini volume bar right on each speaker
                textPaint.setTextSize(dp(9.5f));
                textPaint.setColor(isSel ? Color.parseColor("#FDE68A") : (active ? Color.WHITE : Color.parseColor("#64748B")));
                float lblOffY = (sy < cy - ry * 0.45f) ? -dp(15f) : dp(19f);
                String lbl = (isSub ? "SUB" : DolbyAudioEngine.SPEAKER_CODES[i])
                        + " " + (active ? lvl + "%" : "OFF");
                canvas.drawText(lbl, sx, sy + lblOffY, textPaint);

                float barW = dp(24f);
                float barY = sy + lblOffY + dp(3f);
                speakerPaint.setStyle(Paint.Style.FILL);
                speakerPaint.setColor(Color.argb(120, 30, 41, 59));
                boxRect.set(sx - barW * 0.5f, barY, sx + barW * 0.5f, barY + dp(2.5f));
                canvas.drawRoundRect(boxRect, dp(1.2f), dp(1.2f), speakerPaint);
                if (lvl > 0) {
                    speakerPaint.setColor(isSel ? Color.parseColor("#FBBF24") : spkColor);
                    boxRect.set(sx - barW * 0.5f, barY, sx - barW * 0.5f + barW * (lvl / 100f), barY + dp(2.5f));
                    canvas.drawRoundRect(boxRect, dp(1.2f), dp(1.2f), speakerPaint);
                }
            }

            // Seated Listener Graphic in Center (Chair + Shoulders + Head + Headphones facing Screen)
            // Soft listening zone halo
            seatPaint.setStyle(Paint.Style.FILL);
            seatPaint.setColor(Color.argb(surroundOn ? 38 : 16, 56, 189, 248));
            canvas.drawCircle(cx, cy, dp(28f), seatPaint);

            // Cinema seat backrest + armrests
            seatPaint.setColor(Color.parseColor("#1E293B"));
            boxRect.set(cx - dp(18f), cy - dp(5f), cx + dp(18f), cy + dp(16f));
            canvas.drawRoundRect(boxRect, dp(7f), dp(7f), seatPaint);
            seatPaint.setStyle(Paint.Style.STROKE);
            seatPaint.setStrokeWidth(dp(1.3f));
            seatPaint.setColor(Color.parseColor("#38BDF8"));
            canvas.drawRoundRect(boxRect, dp(7f), dp(7f), seatPaint);

            // Person's shoulders
            personPaint.setStyle(Paint.Style.FILL);
            personPaint.setColor(Color.parseColor("#6366F1"));
            boxRect.set(cx - dp(15f), cy - dp(6f), cx + dp(15f), cy + dp(9f));
            canvas.drawRoundRect(boxRect, dp(8f), dp(8f), personPaint);

            // Person's head & headphones
            personPaint.setColor(Color.parseColor("#E2E8F0"));
            canvas.drawCircle(cx, cy - dp(4f), dp(7.8f), personPaint);

            // Headphone band & earcups
            ringPaint.setStrokeWidth(dp(2.2f));
            ringPaint.setColor(Color.parseColor("#22D3EE"));
            arcRect.set(cx - dp(10.5f), cy - dp(14f), cx + dp(10.5f), cy + dp(6f));
            canvas.drawArc(arcRect, 195f, 150f, false, ringPaint);
            canvas.drawRoundRect(new RectF(cx - dp(12f), cy - dp(7f), cx - dp(7.5f), cy), dp(2f), dp(2f), ringPaint);
            canvas.drawRoundRect(new RectF(cx + dp(7.5f), cy - dp(7f), cx + dp(12f), cy), dp(2f), dp(2f), ringPaint);

            textPaint.setTextSize(dp(8.5f));
            textPaint.setColor(Color.parseColor("#CBD5E1"));
            canvas.drawText("LISTENER", cx, cy + dp(27f), textPaint);

            if (surroundOn && isAttachedToWindow()) {
                postInvalidateDelayed(36);
            }
        }
    }

    /**
     * Interactive dark-theme 3-ring DTS:X Pro virtual speaker field matching the 30.2-style
     * layout (LFE1/LFE2 + outer orange ear-level ring + middle blue height ring + inner green
     * overhead ring + center 0h listener) with live sound-reactive virtual waves.
     */
    private static final class DtsxProVirtualStageView extends View {
        private static final class Node {
            final String code;
            final String role;
            final int tier; // 0=LFE, 1=outer orange, 2=inner-front orange, 3=blue height, 4=green top, 5=center 0h
            final float angleDeg;
            final float radiusFrac;
            float x;
            float y;

            Node(String code, String role, int tier, float angleDeg, float radiusFrac) {
                this.code = code;
                this.role = role;
                this.tier = tier;
                this.angleDeg = angleDeg;
                this.radiusFrac = radiusFrac;
            }
        }

        private static final Node[] NODES = {
                // Subwoofers (top corners)
                new Node("LFE1", "Left Sub-Bass LFE", 0, -135f, 1.18f),
                new Node("LFE2", "Right Sub-Bass LFE", 0, -45f, 1.18f),
                // Outer Orange Ear-Level Ring (14 channels)
                new Node("C", "Center Vocal", 1, -90f, 1.0f),
                new Node("Rc", "Right Center", 1, -67f, 1.0f),
                new Node("R", "Front Right", 1, -43f, 1.0f),
                new Node("Rw", "Right Wide", 1, -18f, 1.0f),
                new Node("Rss", "Right Side Surround", 1, 4f, 1.0f),
                new Node("Rs", "Right Surround", 1, 28f, 1.0f),
                new Node("Rsr", "Right Surround Rear", 1, 56f, 1.0f),
                new Node("Cs", "Center Surround Rear", 1, 90f, 1.0f),
                new Node("Lsr", "Left Surround Rear", 1, 124f, 1.0f),
                new Node("Ls", "Left Surround", 1, 152f, 1.0f),
                new Node("Lss", "Left Side Surround", 1, 176f, 1.0f),
                new Node("Lw", "Left Wide", 1, -162f, 1.0f),
                new Node("L", "Front Left", 1, -137f, 1.0f),
                new Node("Lc", "Left Center", 1, -113f, 1.0f),
                // Inner-Front Ear-Level (Lb, Cb, Rb)
                new Node("Lb", "Left Back-Front", 2, -124f, 0.80f),
                new Node("Cb", "Center Boom", 2, -90f, 0.80f),
                new Node("Rb", "Right Back-Front", 2, -56f, 0.80f),
                // Middle Blue Height Ring (8 channels)
                new Node("Ch", "Center Height", 3, -90f, 0.61f),
                new Node("Rh", "Right Front Height", 3, -42f, 0.61f),
                new Node("Rhs", "Right Height Side", 3, 0f, 0.61f),
                new Node("Rhr", "Right Height Rear", 3, 46f, 0.61f),
                new Node("Chr", "Center Height Rear", 3, 90f, 0.61f),
                new Node("Lhr", "Left Height Rear", 3, 134f, 0.61f),
                new Node("Lhs", "Left Height Side", 3, 180f, 0.61f),
                new Node("Lh", "Left Front Height", 3, -138f, 0.61f),
                // Inner Green Overhead Ring (4 channels + 0h center)
                new Node("Ltf", "Left Top Front", 4, -135f, 0.30f),
                new Node("Rtf", "Right Top Front", 4, -45f, 0.30f),
                new Node("Rtr", "Right Top Rear", 4, 45f, 0.30f),
                new Node("Ltr", "Left Top Rear", 4, 135f, 0.30f),
                new Node("0h", "Overhead Zenith", 5, 0f, 0f)
        };

        private final DolbyAudioEngine engine;
        private final float d;
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint wavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint badgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF boxRect = new RectF();
        private final RectF arcRect = new RectF();
        private float animPhase = 0f;
        private int tappedIndex = -1;

        DtsxProVirtualStageView(Context ctx, DolbyAudioEngine engine) {
            super(ctx);
            this.engine = engine;
            this.d = ctx.getResources().getDisplayMetrics().density;
            ringPaint.setStyle(Paint.Style.STROKE);
            wavePaint.setStyle(Paint.Style.STROKE);
            wavePaint.setStrokeCap(Paint.Cap.ROUND);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        }

        private float dp(float v) { return v * d; }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                float tx = event.getX();
                float ty = event.getY();
                int best = -1;
                float bestDist = dp(24f);
                for (int i = 0; i < NODES.length; i++) {
                    float dist = (float) Math.hypot(tx - NODES[i].x, ty - NODES[i].y);
                    if (dist < bestDist) {
                        bestDist = dist;
                        best = i;
                    }
                }
                tappedIndex = (best == tappedIndex) ? -1 : best;
                invalidate();
                return true;
            }
            return super.onTouchEvent(event);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;

            boolean isActive = engine.isAtmosEnabled()
                    && DolbyAudioEngine.ENGINE_DTS_X.equals(engine.getSoundEngine());
            if (isActive) {
                animPhase = (animPhase + 0.085f) % 628.318f;
            }

            float upmix = 0.35f + 0.65f * (engine.getSurroundStrength() / 1000f);
            float lfe = 0.35f + 0.65f * (engine.getBassStrength() / 1000f);
            float dialog = 0.35f + 0.65f * (engine.getDialogueBoost() / 1000f);
            float clarity = 0.35f + 0.65f * (engine.getCrystalClarity() / 1000f);
            String mode = engine.getSelectedEngineMode(DolbyAudioEngine.ENGINE_DTS_X);

            float cx = w * 0.5f;
            float cy = h * 0.465f;
            float outerR = Math.min(w * 0.39f, h * 0.385f);

            int orange = Color.parseColor("#F97316");
            int blue = Color.parseColor("#3B82F6");
            int green = Color.parseColor("#22C55E");
            int teal = Color.parseColor("#14B8A6");

            // Subtle ambient dark stage glow
            glowPaint.setStyle(Paint.Style.FILL);
            glowPaint.setShader(new RadialGradient(
                    cx, cy, outerR * 1.35f,
                    new int[]{
                            Color.argb(isActive ? 75 : 28, 249, 115, 22),
                            Color.argb(isActive ? 34 : 12, 59, 130, 246),
                            Color.TRANSPARENT
                    },
                    new float[]{0f, 0.58f, 1f},
                    Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, outerR * 1.35f, glowPaint);
            glowPaint.setShader(null);

            // 3 Concentric Ring Tracks
            ringPaint.setStrokeWidth(dp(1.4f));
            ringPaint.setColor(Color.argb(isActive ? 175 : 70, 249, 115, 22));
            canvas.drawCircle(cx, cy, outerR, ringPaint);

            ringPaint.setStrokeWidth(dp(1.1f));
            ringPaint.setColor(Color.argb(isActive ? 155 : 60, 59, 130, 246));
            canvas.drawCircle(cx, cy, outerR * 0.61f, ringPaint);

            ringPaint.setStrokeWidth(dp(1.0f));
            ringPaint.setColor(Color.argb(isActive ? 145 : 55, 34, 197, 94));
            canvas.drawCircle(cx, cy, outerR * 0.30f, ringPaint);

            // Expanding virtual sound pulse ring from center when active
            if (isActive) {
                float pFrac = (animPhase * 0.28f) % 1.0f;
                ringPaint.setStrokeWidth(dp(1.6f));
                ringPaint.setColor(Color.argb(Math.round((1f - pFrac) * 95 * upmix), 251, 146, 60));
                canvas.drawCircle(cx, cy, outerR * (0.16f + pFrac * 0.86f), ringPaint);
            }

            // Compute active sweep focus
            int sweepIdx = isActive ? ((int) (animPhase * 1.4f) % (NODES.length - 1)) : -1;
            int focusIdx = (tappedIndex >= 0) ? tappedIndex : sweepIdx;

            for (int i = 0; i < NODES.length; i++) {
                Node n = NODES[i];
                if (n.tier == 0) {
                    n.x = cx + (i == 0 ? -outerR * 1.10f : outerR * 1.10f);
                    n.y = cy - outerR * 0.84f;
                } else if (n.tier == 5) {
                    n.x = cx;
                    n.y = cy;
                } else {
                    double rad = Math.toRadians(n.angleDeg);
                    n.x = cx + (float) Math.cos(rad) * outerR * n.radiusFrac;
                    n.y = cy + (float) Math.sin(rad) * outerR * n.radiusFrac;
                }

                int baseCol = (n.tier == 0) ? teal
                        : (n.tier <= 2 ? orange : (n.tier == 3 ? blue : green));

                float tierBoost = (n.tier == 0) ? lfe
                        : ((n.tier == 1 || n.tier == 2)
                                ? ("C".equals(n.code) || "Cb".equals(n.code) ? dialog : upmix)
                                : (n.tier == 3 ? ("Ch".equals(n.code) ? dialog : upmix) : clarity));

                float pulse = isActive
                        ? 0.45f + 0.55f * Math.max(0f, (float) Math.sin(animPhase * 2.4f - i * 0.42f))
                        : 0.25f;
                boolean focused = (i == focusIdx);
                float energy = isActive ? Math.min(1f, (0.35f + 0.65f * pulse) * tierBoost) : 0.25f;

                // Sound wave beam & traveling arcs toward center seat (skip center 0h)
                if (n.tier != 5 && isActive && (focused || pulse > 0.62f)) {
                    float dx = cx - n.x;
                    float dy = cy - n.y;
                    float dist = Math.max(1f, (float) Math.hypot(dx, dy));
                    float aimDeg = (float) Math.toDegrees(Math.atan2(dy, dx));
                    wavePaint.setStrokeWidth(dp(focused ? 1.5f : 0.9f));
                    wavePaint.setColor(Color.argb(Math.round((focused ? 150 : 65) * energy),
                            Color.red(baseCol), Color.green(baseCol), Color.blue(baseCol)));
                    canvas.drawLine(n.x, n.y, cx - (dx / dist) * dp(12f), cy - (dy / dist) * dp(12f), wavePaint);

                    if (focused) {
                        for (int wv = 0; wv < 2; wv++) {
                            float t = ((animPhase * 0.48f) + wv * 0.5f) % 1.0f;
                            float travel = dp(10f) + t * Math.max(dp(12f), dist - dp(24f));
                            float waveR = dp(6f + t * 10f);
                            float wx = n.x + (dx / dist) * travel;
                            float wy = n.y + (dy / dist) * travel;
                            wavePaint.setStrokeWidth(dp(1.8f));
                            wavePaint.setColor(Color.argb(Math.round((1f - t) * 210),
                                    Color.red(baseCol), Color.green(baseCol), Color.blue(baseCol)));
                            arcRect.set(wx - waveR, wy - waveR, wx + waveR, wy + waveR);
                            canvas.drawArc(arcRect, aimDeg - 32f, 64f, false, wavePaint);
                        }
                    }
                }

                // Glow halo behind active/focused speaker badge
                if (isActive && (focused || energy > 0.65f)) {
                    glowPaint.setStyle(Paint.Style.FILL);
                    glowPaint.setColor(Color.argb(focused ? 115 : Math.round(50 * energy),
                            Color.red(baseCol), Color.green(baseCol), Color.blue(baseCol)));
                    canvas.drawCircle(n.x, n.y, dp(focused ? 14f : 10f), glowPaint);
                }

                // Speaker badge square/pill
                float halfW = dp(n.tier == 0 ? 15f : (n.code.length() >= 3 ? 11.5f : 9.5f));
                float halfH = dp(n.tier == 0 ? 9.5f : 7.5f);
                boxRect.set(n.x - halfW, n.y - halfH, n.x + halfW, n.y + halfH);

                badgePaint.setStyle(Paint.Style.FILL);
                int fillAlpha = isActive ? Math.round(165 + 90 * energy) : 95;
                badgePaint.setColor(Color.argb(fillAlpha,
                        Color.red(baseCol), Color.green(baseCol), Color.blue(baseCol)));
                canvas.drawRoundRect(boxRect, dp(3f), dp(3f), badgePaint);

                if (focused && isActive) {
                    ringPaint.setStrokeWidth(dp(1.4f));
                    ringPaint.setColor(Color.WHITE);
                    canvas.drawRoundRect(boxRect, dp(3f), dp(3f), ringPaint);
                }

                textPaint.setTextSize(dp(n.tier == 0 ? 7.5f : 6.8f));
                textPaint.setColor(isActive ? Color.WHITE : Color.argb(180, 226, 232, 240));
                canvas.drawText(n.code, n.x, n.y + dp(2.4f), textPaint);
            }

            // Bottom live status caption inside stage
            textPaint.setTextSize(dp(8.8f));
            if (isActive && focusIdx >= 0 && focusIdx < NODES.length) {
                Node fn = NODES[focusIdx];
                String prefix = (tappedIndex >= 0) ? "LOCKED" : "VIRTUAL";
                textPaint.setColor(Color.parseColor("#FDBA74"));
                canvas.drawText(prefix + " • " + fn.code + " (" + fn.role + ") • " + mode,
                        cx, h - dp(8f), textPaint);
            } else {
                textPaint.setColor(Color.parseColor("#94A3B8"));
                canvas.drawText("DTS:X PRO OFF • TAP ACTIVATE BELOW", cx, h - dp(8f), textPaint);
            }

            if (isActive && isAttachedToWindow()) {
                postInvalidateOnAnimation();
            }
        }
    }
}
