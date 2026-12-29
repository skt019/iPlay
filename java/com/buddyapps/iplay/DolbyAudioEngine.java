package com.buddyapps.iplay;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.Spatializer;
import android.media.audiofx.AudioEffect;
import android.media.audiofx.BassBoost;
import android.media.audiofx.DynamicsProcessing;
import android.media.audiofx.Equalizer;
import android.media.audiofx.LoudnessEnhancer;
import android.media.audiofx.PresetReverb;
import android.media.audiofx.Virtualizer;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Expanded Digital Dolby Atmos 7.1 Spatializer + Virtualizer + DynamicsProcessing (MBC/Limiter)
 * + 5-Band EQ + BassBoost + Crystal Clarity + Loudness/Night Mode + 3D Room Reverb engine.
 */
public class DolbyAudioEngine {
    public static final String PROFILE_DYNAMIC = "Dynamic";
    public static final String PROFILE_MOVIE = "Movie";
    public static final String PROFILE_MUSIC = "Music";
    public static final String PROFILE_CINEMA71 = "Cinema 7.1";
    public static final String PROFILE_CONCERT = "Concert Hall";
    public static final String PROFILE_GAMING = "Gaming 3D";
    public static final String PROFILE_VOICE = "Voice";
    public static final String PROFILE_CUSTOM = "Custom";

    public static final String[] PROFILES = {
            PROFILE_DYNAMIC, PROFILE_MOVIE, PROFILE_MUSIC, PROFILE_CINEMA71,
            PROFILE_CONCERT, PROFILE_GAMING, PROFILE_VOICE, PROFILE_CUSTOM
    };

    public static final String[] VIRTUAL_MODES = {
            "Auto 3D", "Binaural 7.1", "Transaural Stage"
    };

    public static final String[] REVERB_LABELS = {
            "Off", "Room", "Hall", "Cinema", "Plate"
    };
    private static final short[] REVERB_PRESETS = {
            PresetReverb.PRESET_NONE,
            PresetReverb.PRESET_SMALLROOM,
            PresetReverb.PRESET_MEDIUMHALL,
            PresetReverb.PRESET_LARGEHALL,
            PresetReverb.PRESET_PLATE
    };

    private static final String PREFS = "atmos_audio_prefs";
    private static final String KEY_ENABLED = "atmos_enabled";
    private static final String KEY_PROFILE = "atmos_profile";
    private static final String KEY_SURROUND = "atmos_surround";
    private static final String KEY_BASS = "atmos_bass";
    private static final String KEY_DIALOGUE = "atmos_dialogue";
    private static final String KEY_VOL_BOOST = "atmos_vol_boost";
    private static final String KEY_NIGHT = "atmos_night_mode";
    private static final String KEY_REVERB = "atmos_reverb_idx";
    private static final String KEY_ATMOS_71 = "atmos_71_surround";
    private static final String KEY_SPEAKER_PRESET = "atmos_speaker_preset";
    private static final String KEY_VIRTUAL_MODE = "atmos_virtual_mode";
    private static final String KEY_CLARITY = "atmos_crystal_clarity";
    private static final String KEY_STUDIO_MBC = "atmos_studio_mbc";
    private static final String KEY_BT_ATMOS = "atmos_bt_optimize";
    private static final String KEY_HEIGHT = "atmos_height_elev";
    private static final String KEY_STAGE_WIDTH = "atmos_stage_width";
    private static final String KEY_SOUND_ENGINE = "sound_lab_engine";
    private static final String KEY_ROUTE_PROFILE = "audio_route_profile";
    public static final String ROUTE_AUTO = "auto";
    public static final String ROUTE_SPEAKER = "speaker";
    public static final String ROUTE_WIRED_HP = "headphones";
    public static final String ROUTE_BT_EARBUDS = "bt_earbuds";
    public static final String ROUTE_TV_SPEAKER = "tv_speaker";
    private static final int EFFECT_PRIORITY = 10;
    public static final String ASSET_PREFIX = "asset:///android_asset/";

    public static final String ENGINE_DOLBY_ATMOS = "Dolby Atmos Studio";
    public static final String ENGINE_DTS_X = "DTS:X";
    public static final String ENGINE_ECLIPSA = "Eclipsa Audio";
    public static final String ENGINE_AURO_3D = "Auro-3D";
    public static final String ENGINE_DTS_VIRTUAL = "DTS Virtual";
    public static final String ENGINE_SONY_360 = "Sony 360 Reality Audio";
    public static final String ENGINE_APPLE_SPATIAL = "Apple Spatial Audio";

    public static final String[] SOUND_LAB_ENGINES = {
            ENGINE_DOLBY_ATMOS,
            ENGINE_DTS_X,
            ENGINE_ECLIPSA,
            ENGINE_AURO_3D,
            ENGINE_DTS_VIRTUAL,
            ENGINE_SONY_360,
            ENGINE_APPLE_SPATIAL
    };

    public static final String[] SOUND_LAB_SUBTITLES = {
            "7.1.2 Cinema Surround • Deep Sub & Precision EQ Studio",
            "Object-Based Precision Slam • Tight Bass & Transient Bite",
            "Open Spatial 3D IAMF • Warm Natural Body & Wide Air",
            "3-Tier Vertical Height • Concert Hall Overhead Reflections",
            "Virtual:X Front Stage Expansion • Bold Speakers & Earbuds",
            "Spherical 360° Vocal Stage • Airy Crystal Studio Sparkle",
            "Silky Head-Stage Balance • Intimate Vocals & Warm Depth"
    };

    public static final class EngineSpec {
        public final String name;
        public final String shortBadge;
        public final String archTag;
        public final String icon;
        public final int accentColor;
        public final String tagline;
        public final String[] highlights;
        public final String[] modeNames;
        public final String[] modeDescs;

        public String getDisplayName() {
            return ENGINE_DTS_X.equals(name) ? "DTS:X Pro" : name;
        }

        EngineSpec(String name, String shortBadge, String archTag, String icon, int accentColor,
                   String tagline, String[] highlights, String[] modeNames, String[] modeDescs) {
            this.name = name;
            this.shortBadge = shortBadge;
            this.archTag = archTag;
            this.icon = icon;
            this.accentColor = accentColor;
            this.tagline = tagline;
            this.highlights = highlights;
            this.modeNames = modeNames;
            this.modeDescs = modeDescs;
        }
    }

    public static EngineSpec getEngineSpec(String engine) {
        if (ENGINE_DTS_X.equals(engine)) {
            return new EngineSpec(
                    ENGINE_DTS_X,
                    "DTS:X Pro",
                    "DTS:X PRO • VIRTUAL SPEAKER FIELD",
                    "🎬",
                    0xFFF97316,
                    "DTS:X Pro-inspired virtual speaker stage with punchy cinema dynamics and tight sub-bass",
                    new String[]{
                            "Multi-ring speaker field visualization places music around a virtual listening seat",
                            "Tunable low-end impact and transient presence for a wider, punchier music stage",
                            "Center-focus voice tuning keeps vocals distinct from the surrounding instruments"
                    },
                    new String[]{"Neural:X Cinema", "Action Slam", "DTS Concert", "Dialog Focus", "Late Night"},
                    new String[]{
                            "Full cinema upmix: punchy sub-bass + sharp object clarity",
                            "Maximum sub-bass impact & transient edge for movies/EDM",
                            "Wide live stage matrix with sparkling cymbals & crowd depth",
                            "Center-channel vocal lift so every spoken word stays crisp",
                            "Compressed peaks + gentle lows for clear midnight listening"
                    }
            );
        }
        if (ENGINE_ECLIPSA.equals(engine)) {
            return new EngineSpec(
                    ENGINE_ECLIPSA,
                    "Eclipsa",
                    "ECLIPSA AUDIO • OPEN IAMF 3D",
                    "🌐",
                    0xFF10B981,
                    "Open-source 3D IAMF spatial architecture with warm natural body & zero fatigue",
                    new String[]{
                            "IAMF 3D Scene Renderer — natural horizontal & vertical acoustic imaging",
                            "Warm Musical Mid-Bass Texture — rich cello, kick drum & studio warmth",
                            "Adaptive Stereo/Headphone Downmix — balanced stage without harsh peaks"
                    },
                    new String[]{"IAMF Studio Master", "Warm Cinema", "Natural Acoustic", "Ultra Wide", "Podcast Clear"},
                    new String[]{
                            "Reference IAMF 3D bed balance for studio-accurate spatial depth",
                            "Rich organic low-end weight paired with gentle cinema surround",
                            "Uncolored instrumental clarity ideal for unplugged & classical",
                            "Expanded stereo panorama stretching past earphone boundaries",
                            "Clean warm vocal presence with subdued room resonances"
                    }
            );
        }
        if (ENGINE_AURO_3D.equals(engine)) {
            return new EngineSpec(
                    ENGINE_AURO_3D,
                    "Auro-3D",
                    "AURO-3D • AUROMATIC 3-TIER HALL",
                    "🏛",
                    0xFF818CF8,
                    "Three-tier vertical acoustic hall (Ear + Height + Top Voice of God layer)",
                    new String[]{
                            "Auro-Matic 3-Layer Vertical Field — lifelike overhead ceiling reflections",
                            "Acoustic Concert Hall Depth — natural early reflections for live recordings",
                            "Organic Uncompressed Dynamic Range — warm vocals & instrument timbre"
                    },
                    new String[]{"Auro-Matic Hall", "Voice of God", "Cathedral Dome", "Live Stage", "Dry Reference"},
                    new String[]{
                            "Signature Auro-Matic medium hall reflections & 3-tier height",
                            "Maximum overhead height dome energy for towering vertical space",
                            "Expansive reverberant ambience for orchestral & devotional music",
                            "Forward ear-level 5.1 stage with crisp guitar & drum snap",
                            "Zero reverb vertical precision for pure clean studio monitoring"
                    }
            );
        }
        if (ENGINE_DTS_VIRTUAL.equals(engine)) {
            return new EngineSpec(
                    ENGINE_DTS_VIRTUAL,
                    "DTS:V",
                    "DTS VIRTUAL:X • PSYCHOACOUSTIC",
                    "🔊",
                    0xFF3B82F6,
                    "Psychoacoustic horizon & virtual height projection without external speakers",
                    new String[]{
                            "Transaural Horizon Expansion — throws sound wide outside phone speakers",
                            "DTS TruBass Harmonics — lets compact drivers & earbuds hit deep lows",
                            "DTS Definition Vocal Projection — punches dialogue cleanly forward"
                    },
                    new String[]{"Wide Horizon", "Speaker Boost", "Earbuds 3D", "Gaming 360°", "Voice Max"},
                    new String[]{
                            "Maximum stereo-to-phantom horizon expansion with lifted height",
                            "Tuned for phone speakers: louder TruBass harmonics + anti-clip",
                            "Binaural phantom side/rear projection tailored for TWS & wired",
                            "Pinpoint footstep & high-frequency spatial cues around 360°",
                            "Sharp midrange definition built for news, lectures & dialogue"
                    }
            );
        }
        if (ENGINE_SONY_360.equals(engine)) {
            return new EngineSpec(
                    ENGINE_SONY_360,
                    "Sony 360",
                    "SONY 360 RA • SPHERICAL STAGE",
                    "🔮",
                    0xFFEC4899,
                    "Full 360° spherical object soundstage with DSEE-style airy treble shimmer",
                    new String[]{
                            "Spherical 360° Object Orbits — places backing vocals & synths all around",
                            "DSEE Treble Air & Sparkle (8–16kHz) — restores crisp studio shimmer",
                            "Lead Vocal Halo Separation — keeps center singer lush while widening stage"
                    },
                    new String[]{"360° Live Dome", "Vocal Orbit", "Club Sphere", "Acoustic Sphere", "Studio Monitor"},
                    new String[]{
                            "Balanced 360° spherical wrap-around stage with airy high-end sparkle",
                            "Lush holographic lead vocal spotlight surrounded by orbiting instruments",
                            "Deep club sub-groove + energetic binaural hi-hat & synth swirl",
                            "Intimate jazz/unplugged studio room with crisp string textures",
                            "Tight neutral 360° reference imaging with gentle top-end air"
                    }
            );
        }
        if (ENGINE_APPLE_SPATIAL.equals(engine)) {
            return new EngineSpec(
                    ENGINE_APPLE_SPATIAL,
                    "Spatial",
                    "APPLE SPATIAL • HEAD-STAGE STUDIO",
                    "🎵",
                    0xFFEAB308,
                    "Silky studio head-stage precision with intimate vocals & controlled lows",
                    new String[]{
                            "Fixed Studio Head-Stage — anchors vocals naturally just in front of you",
                            "Adaptive Smooth EQ — controlled tight sub-bass with zero ear-piercing harshness",
                            "Lossless Separation Engine — cleanly isolates layered instruments & backing harmonies"
                    },
                    new String[]{"Fixed Head-Stage", "Spatial Music", "Late Night Clean", "Pure Acoustic", "Cinema Balance"},
                    new String[]{
                            "Signature centered head-stage balance with smooth width & warm bass",
                            "Vibrant lossless music tuning: lush mids, airy shimmer & tight kick",
                            "Even gentle loudness leveling for relaxing late-night playback",
                            "Minimal processing clarity preserving raw acoustic instrument tone",
                            "Expanded screen-anchored width + crystal center dialogue balance"
                    }
            );
        }
        return new EngineSpec(
                ENGINE_DOLBY_ATMOS,
                "Atmos 7.1",
                "DOLBY ATMOS • 7.1.2 OBJECT BED",
                "🎧",
                0xFF22D3EE,
                "7.1.2 overhead object bed with interactive 8-speaker room & mastering EQ",
                new String[]{
                        "7.1.2 Overhead Height Bed — lifts thunder, rain & score above the screen",
                        "Interactive 8-Speaker Calibration (FL/FR/C/LFE/SL/SR/RL/RR) live room map",
                        "Digital 3-Band Mastering (MBC) + Night Mode + full 8 Studio Profiles"
                },
                new String[]{"Cinema 7.1", "Dynamic", "Movie", "Music", "Voice"},
                new String[]{
                        "Reference 7.1.2 cinema calibration with deep LFE & overhead air",
                        "Smart adaptive punch & brightness across music, reels & movies",
                        "Theatre-grade dialogue center paired with wide surround effects",
                        "Rich studio low-end and crisp highs tuned for stereo/lossless tracks",
                        "Crystal vocal priority for podcasts, commentary & soft dialogue"
                }
        );
    }

    public static void setMediaDataSource(Context ctx, MediaPlayer mp, String uriStr) throws java.io.IOException {
        if (uriStr != null && uriStr.startsWith(ASSET_PREFIX)) {
            String assetPath = uriStr.substring(ASSET_PREFIX.length());
            try (AssetFileDescriptor afd = ctx.getAssets().openFd(assetPath)) {
                mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            } catch (java.io.IOException compressedAsset) {
                File cached = new File(ctx.getCacheDir(),
                        "asset_" + assetPath.replace('/', '_'));
                if (!cached.isFile() || cached.length() == 0) {
                    File temp = new File(cached.getAbsolutePath() + ".tmp");
                    try {
                        try (InputStream input = ctx.getAssets().open(assetPath);
                             FileOutputStream output = new FileOutputStream(temp)) {
                            byte[] buffer = new byte[8192];
                            int count;
                            while ((count = input.read(buffer)) != -1) {
                                output.write(buffer, 0, count);
                            }
                        }
                        if (!temp.renameTo(cached)) {
                            throw new java.io.IOException("Could not cache compressed audio asset");
                        }
                    } catch (java.io.IOException error) {
                        temp.delete();
                        throw error;
                    }
                }
                mp.setDataSource(cached.getAbsolutePath());
            }
        } else {
            mp.setDataSource(ctx, android.net.Uri.parse(uriStr));
        }
    }

    public static class OutputRouteInfo {
        public boolean isBluetooth;
        public boolean isHeadphones;
        public boolean isSpeaker;
        public String deviceName = "Phone Speaker";
        public String shortBadge = "🔊 Speaker";
        public String fullStatus = "Phone Speaker";
    }

    public static final int SPEAKER_COUNT = 8;
    public static final String[] SPEAKER_CODES = {
            "FL", "FR", "C", "LFE", "SL", "SR", "RL", "RR"
    };
    public static final String[] SPEAKER_NAMES = {
            "Front Left", "Front Right", "Center (Dialogue)", "Subwoofer (LFE)",
            "Side Surround L", "Side Surround R", "Rear Back L", "Rear Back R"
    };
    public static final String SPK_CINEMA = "Cinema 7.1";
    public static final String SPK_THEATER = "Home Theater";
    public static final String SPK_HEADPHONES = "Headphones 3D";
    public static final String SPK_PHONE = "Phone Stereo";
    public static final String SPK_CUSTOM = "Custom";
    public static final String[] SPEAKER_PRESETS = {
            SPK_CINEMA, SPK_THEATER, SPK_HEADPHONES, SPK_PHONE, SPK_CUSTOM
    };
    private static final int[] DEFAULT_SPEAKER_LEVELS = {100, 100, 100, 100, 90, 90, 85, 85};

    private final Context context;
    private final SharedPreferences prefs;

    private int currentSessionId = 0;
    private Virtualizer virtualizer;
    private Equalizer equalizer;
    private BassBoost bassBoost;
    private LoudnessEnhancer loudnessEnhancer;
    private PresetReverb presetReverb;
    private DynamicsProcessing dynamicsProcessing;

    public DolbyAudioEngine(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean isAtmosEnabled() { return prefs.getBoolean(KEY_ENABLED, true); }
    public void setAtmosEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply();
        applyCurrentSettings();
    }

    public String getProfile() { return prefs.getString(KEY_PROFILE, PROFILE_MOVIE); }
    public void setProfile(String profile) {
        prefs.edit().putString(KEY_PROFILE, profile).apply();
        applyCurrentSettings();
    }

    public String getSoundEngine() {
        return prefs.getString(KEY_SOUND_ENGINE, ENGINE_DOLBY_ATMOS);
    }

    public String getShortEngineBadge() {
        String e = getSoundEngine();
        if (ENGINE_DTS_X.equals(e)) return "DTS:X Pro";
        if (ENGINE_ECLIPSA.equals(e)) return "Eclipsa";
        if (ENGINE_AURO_3D.equals(e)) return "Auro-3D";
        if (ENGINE_DTS_VIRTUAL.equals(e)) return "DTS:V";
        if (ENGINE_SONY_360.equals(e)) return "Sony 360";
        if (ENGINE_APPLE_SPATIAL.equals(e)) return "Spatial";
        return isAtmos71Enabled() ? "Atmos 7.1" : "Atmos";
    }

    public boolean isCustomSoundLabEngine() {
        return isAtmosEnabled() && !ENGINE_DOLBY_ATMOS.equals(getSoundEngine());
    }

    public static boolean shouldPreferVlcDsp(Context ctx) {
        if (ctx == null) return false;
        DolbyAudioEngine eng = new DolbyAudioEngine(ctx);
        return eng.isAtmosEnabled();
    }

    private void writeEngineDefaults(SharedPreferences.Editor ed, String engine) {
        ed.putString(KEY_SOUND_ENGINE, engine)
                .putBoolean(KEY_ENABLED, true)
                .putBoolean(KEY_ATMOS_71, true);
        if (ENGINE_DTS_X.equals(engine)) {
            ed.putString(KEY_PROFILE, PROFILE_CINEMA71)
                    .putInt(KEY_SURROUND, 920)
                    .putInt(KEY_BASS, 760)
                    .putInt(KEY_DIALOGUE, 660)
                    .putInt(KEY_CLARITY, 840)
                    .putInt(KEY_HEIGHT, 820)
                    .putInt(KEY_STAGE_WIDTH, 860)
                    .putInt(KEY_VIRTUAL_MODE, 1)
                    .putInt(KEY_REVERB, 0);
        } else if (ENGINE_ECLIPSA.equals(engine)) {
            ed.putString(KEY_PROFILE, PROFILE_DYNAMIC)
                    .putInt(KEY_SURROUND, 850)
                    .putInt(KEY_BASS, 580)
                    .putInt(KEY_DIALOGUE, 560)
                    .putInt(KEY_CLARITY, 660)
                    .putInt(KEY_HEIGHT, 840)
                    .putInt(KEY_STAGE_WIDTH, 900)
                    .putInt(KEY_VIRTUAL_MODE, 0)
                    .putInt(KEY_REVERB, 1);
        } else if (ENGINE_AURO_3D.equals(engine)) {
            ed.putString(KEY_PROFILE, PROFILE_CONCERT)
                    .putInt(KEY_SURROUND, 880)
                    .putInt(KEY_BASS, 520)
                    .putInt(KEY_DIALOGUE, 540)
                    .putInt(KEY_CLARITY, 740)
                    .putInt(KEY_HEIGHT, 980)
                    .putInt(KEY_STAGE_WIDTH, 820)
                    .putInt(KEY_VIRTUAL_MODE, 0)
                    .putInt(KEY_REVERB, 2);
        } else if (ENGINE_DTS_VIRTUAL.equals(engine)) {
            ed.putString(KEY_PROFILE, PROFILE_GAMING)
                    .putInt(KEY_SURROUND, 960)
                    .putInt(KEY_BASS, 620)
                    .putInt(KEY_DIALOGUE, 680)
                    .putInt(KEY_CLARITY, 780)
                    .putInt(KEY_HEIGHT, 760)
                    .putInt(KEY_STAGE_WIDTH, 960)
                    .putInt(KEY_VIRTUAL_MODE, 2)
                    .putInt(KEY_REVERB, 0);
        } else if (ENGINE_SONY_360.equals(engine)) {
            ed.putString(KEY_PROFILE, PROFILE_MUSIC)
                    .putInt(KEY_SURROUND, 950)
                    .putInt(KEY_BASS, 560)
                    .putInt(KEY_DIALOGUE, 600)
                    .putInt(KEY_CLARITY, 940)
                    .putInt(KEY_HEIGHT, 900)
                    .putInt(KEY_STAGE_WIDTH, 940)
                    .putInt(KEY_VIRTUAL_MODE, 1)
                    .putInt(KEY_REVERB, 1);
        } else if (ENGINE_APPLE_SPATIAL.equals(engine)) {
            ed.putString(KEY_PROFILE, PROFILE_MUSIC)
                    .putInt(KEY_SURROUND, 820)
                    .putInt(KEY_BASS, 540)
                    .putInt(KEY_DIALOGUE, 640)
                    .putInt(KEY_CLARITY, 740)
                    .putInt(KEY_HEIGHT, 780)
                    .putInt(KEY_STAGE_WIDTH, 820)
                    .putInt(KEY_VIRTUAL_MODE, 1)
                    .putInt(KEY_REVERB, 1);
        } else {
            ed.putString(KEY_PROFILE, PROFILE_MOVIE)
                    .putInt(KEY_SURROUND, 850)
                    .putInt(KEY_BASS, 500)
                    .putInt(KEY_DIALOGUE, 450)
                    .putInt(KEY_CLARITY, 600)
                    .putInt(KEY_HEIGHT, 650)
                    .putInt(KEY_STAGE_WIDTH, 700)
                    .putInt(KEY_VIRTUAL_MODE, 0)
                    .putInt(KEY_REVERB, 0);
        }
    }

    public void setSoundEngine(String engine) {
        if (engine == null || engine.isEmpty()) engine = ENGINE_DOLBY_ATMOS;
        SharedPreferences.Editor ed = prefs.edit();
        writeEngineDefaults(ed, engine);
        ed.apply();
        applyCurrentSettings();
    }

    public void resetSoundLabToDefaults() {
        SharedPreferences.Editor ed = prefs.edit();
        writeEngineDefaults(ed, ENGINE_DOLBY_ATMOS);
        ed.putInt(KEY_VOL_BOOST, 100)
                .putBoolean(KEY_NIGHT, false)
                .putBoolean(KEY_STUDIO_MBC, true)
                .putBoolean(KEY_BT_ATMOS, true)
                .putString(KEY_SPEAKER_PRESET, SPK_CINEMA);
        int[] cin = presetLevelsFor(SPK_CINEMA);
        if (cin != null) {
            for (int i = 0; i < SPEAKER_COUNT; i++) ed.putInt("spk_level_" + i, cin[i]);
        }
        for (int b = 0; b < 5; b++) ed.putInt("eq_band_" + b, 0);
        ed.apply();
        applyCurrentSettings();
    }

    public String getSelectedEngineMode(String engine) {
        EngineSpec spec = getEngineSpec(engine);
        String key = "sound_lab_mode_" + spec.shortBadge.replaceAll("[^A-Za-z0-9]", "_");
        return prefs.getString(key, spec.modeNames[0]);
    }

    public int getSelectedEngineModeIndex(String engine) {
        EngineSpec spec = getEngineSpec(engine);
        String sel = getSelectedEngineMode(engine);
        for (int i = 0; i < spec.modeNames.length; i++) {
            if (spec.modeNames[i].equals(sel)) return i;
        }
        return 0;
    }

    /** Activates an engine and tunes acoustic DSP parameters specifically for that engine + mode in one atomic apply. */
    public void applyEngineMode(String engine, String modeName) {
        EngineSpec spec = getEngineSpec(engine);
        String key = "sound_lab_mode_" + spec.shortBadge.replaceAll("[^A-Za-z0-9]", "_");
        int modeIdx = 0;
        for (int i = 0; i < spec.modeNames.length; i++) {
            if (spec.modeNames[i].equals(modeName)) {
                modeIdx = i;
                break;
            }
        }
        String chosen = spec.modeNames[modeIdx];
        SharedPreferences.Editor ed = prefs.edit();
        writeEngineDefaults(ed, spec.name);
        ed.putString(key, chosen);
        // Reset night mode unless specifically chosen below so normal cinema modes keep full sub-bass impact
        if (!((ENGINE_DTS_X.equals(spec.name) && modeIdx == 4)
                || (ENGINE_APPLE_SPATIAL.equals(spec.name) && modeIdx == 2))) {
            ed.putBoolean(KEY_NIGHT, false);
        }

        // Apply tailored tuning delta per engine & mode index (0..4)
        if (ENGINE_DTS_X.equals(spec.name)) {
            if (modeIdx == 0) ed.putInt(KEY_BASS, 820).putInt(KEY_SURROUND, 920).putInt(KEY_CLARITY, 840).putInt(KEY_REVERB, 0).putString(KEY_PROFILE, PROFILE_CINEMA71);
            else if (modeIdx == 1) ed.putInt(KEY_BASS, 980).putInt(KEY_SURROUND, 960).putInt(KEY_CLARITY, 900).putInt(KEY_REVERB, 0).putString(KEY_PROFILE, PROFILE_CINEMA71);
            else if (modeIdx == 2) ed.putInt(KEY_BASS, 720).putInt(KEY_SURROUND, 940).putInt(KEY_REVERB, 2).putString(KEY_PROFILE, PROFILE_CONCERT);
            else if (modeIdx == 3) ed.putInt(KEY_BASS, 380).putInt(KEY_DIALOGUE, 960).putInt(KEY_CLARITY, 920).putInt(KEY_REVERB, 0).putString(KEY_PROFILE, PROFILE_VOICE);
            else if (modeIdx == 4) ed.putBoolean(KEY_NIGHT, true).putInt(KEY_BASS, 400).putInt(KEY_DIALOGUE, 840).putInt(KEY_REVERB, 0);
        } else if (ENGINE_ECLIPSA.equals(spec.name)) {
            if (modeIdx == 0) ed.putInt(KEY_BASS, 600).putInt(KEY_SURROUND, 850).putInt(KEY_CLARITY, 660).putInt(KEY_REVERB, 1).putString(KEY_PROFILE, PROFILE_DYNAMIC);
            else if (modeIdx == 1) ed.putInt(KEY_BASS, 760).putInt(KEY_SURROUND, 880).putInt(KEY_REVERB, 1).putString(KEY_PROFILE, PROFILE_MOVIE);
            else if (modeIdx == 2) ed.putInt(KEY_BASS, 500).putInt(KEY_SURROUND, 780).putInt(KEY_CLARITY, 820).putString(KEY_PROFILE, PROFILE_MUSIC);
            else if (modeIdx == 3) ed.putInt(KEY_STAGE_WIDTH, 1000).putInt(KEY_SURROUND, 980).putInt(KEY_HEIGHT, 920).putInt(KEY_REVERB, 2);
            else if (modeIdx == 4) ed.putInt(KEY_DIALOGUE, 940).putInt(KEY_BASS, 340).putInt(KEY_REVERB, 0).putString(KEY_PROFILE, PROFILE_VOICE);
        } else if (ENGINE_AURO_3D.equals(spec.name)) {
            if (modeIdx == 0) ed.putInt(KEY_HEIGHT, 960).putInt(KEY_SURROUND, 880).putInt(KEY_REVERB, 2).putString(KEY_PROFILE, PROFILE_CONCERT);
            else if (modeIdx == 1) ed.putInt(KEY_HEIGHT, 1000).putInt(KEY_SURROUND, 940).putInt(KEY_REVERB, 2);
            else if (modeIdx == 2) ed.putInt(KEY_HEIGHT, 960).putInt(KEY_REVERB, 3).putInt(KEY_STAGE_WIDTH, 920);
            else if (modeIdx == 3) ed.putInt(KEY_HEIGHT, 840).putInt(KEY_CLARITY, 880).putInt(KEY_REVERB, 1).putString(KEY_PROFILE, PROFILE_CONCERT);
            else if (modeIdx == 4) ed.putInt(KEY_HEIGHT, 880).putInt(KEY_REVERB, 0).putString(KEY_PROFILE, PROFILE_DYNAMIC);
        } else if (ENGINE_DTS_VIRTUAL.equals(spec.name)) {
            if (modeIdx == 0) ed.putInt(KEY_SURROUND, 960).putInt(KEY_STAGE_WIDTH, 960).putInt(KEY_VIRTUAL_MODE, 2).putString(KEY_PROFILE, PROFILE_GAMING);
            else if (modeIdx == 1) ed.putInt(KEY_BASS, 880).putInt(KEY_VOL_BOOST, 130).putInt(KEY_VIRTUAL_MODE, 2).putBoolean(KEY_STUDIO_MBC, true);
            else if (modeIdx == 2) ed.putInt(KEY_VIRTUAL_MODE, 1).putInt(KEY_STAGE_WIDTH, 960).putInt(KEY_SURROUND, 940);
            else if (modeIdx == 3) ed.putInt(KEY_CLARITY, 940).putInt(KEY_SURROUND, 990).putString(KEY_PROFILE, PROFILE_GAMING);
            else if (modeIdx == 4) ed.putInt(KEY_DIALOGUE, 980).putInt(KEY_BASS, 340).putInt(KEY_REVERB, 0).putString(KEY_PROFILE, PROFILE_VOICE);
        } else if (ENGINE_SONY_360.equals(spec.name)) {
            if (modeIdx == 0) ed.putInt(KEY_SURROUND, 950).putInt(KEY_CLARITY, 950).putInt(KEY_HEIGHT, 900).putInt(KEY_REVERB, 2).putString(KEY_PROFILE, PROFILE_MUSIC);
            else if (modeIdx == 1) ed.putInt(KEY_DIALOGUE, 920).putInt(KEY_CLARITY, 980).putInt(KEY_SURROUND, 920).putInt(KEY_REVERB, 1);
            else if (modeIdx == 2) ed.putInt(KEY_BASS, 880).putInt(KEY_SURROUND, 990).putInt(KEY_STAGE_WIDTH, 980).putInt(KEY_REVERB, 4);
            else if (modeIdx == 3) ed.putInt(KEY_BASS, 480).putInt(KEY_CLARITY, 920).putInt(KEY_REVERB, 1);
            else if (modeIdx == 4) ed.putInt(KEY_SURROUND, 860).putInt(KEY_CLARITY, 840).putInt(KEY_REVERB, 0);
        } else if (ENGINE_APPLE_SPATIAL.equals(spec.name)) {
            if (modeIdx == 0) ed.putInt(KEY_SURROUND, 820).putInt(KEY_BASS, 560).putInt(KEY_DIALOGUE, 680).putInt(KEY_REVERB, 1).putString(KEY_PROFILE, PROFILE_MUSIC);
            else if (modeIdx == 1) ed.putInt(KEY_BASS, 700).putInt(KEY_CLARITY, 880).putInt(KEY_SURROUND, 880).putInt(KEY_REVERB, 1).putString(KEY_PROFILE, PROFILE_MUSIC);
            else if (modeIdx == 2) ed.putBoolean(KEY_NIGHT, true).putInt(KEY_DIALOGUE, 860).putInt(KEY_BASS, 400).putInt(KEY_REVERB, 0);
            else if (modeIdx == 3) ed.putInt(KEY_REVERB, 0).putInt(KEY_CLARITY, 860).putInt(KEY_SURROUND, 720);
            else if (modeIdx == 4) ed.putInt(KEY_STAGE_WIDTH, 920).putInt(KEY_DIALOGUE, 820).putInt(KEY_REVERB, 3).putString(KEY_PROFILE, PROFILE_MOVIE);
        } else {
            if (modeIdx == 0) ed.putString(KEY_PROFILE, PROFILE_CINEMA71).putInt(KEY_HEIGHT, 900).putInt(KEY_SURROUND, 900).putInt(KEY_REVERB, 3);
            else if (modeIdx == 1) ed.putString(KEY_PROFILE, PROFILE_DYNAMIC).putInt(KEY_REVERB, 0);
            else if (modeIdx == 2) ed.putString(KEY_PROFILE, PROFILE_MOVIE).putInt(KEY_REVERB, 1);
            else if (modeIdx == 3) ed.putString(KEY_PROFILE, PROFILE_MUSIC).putInt(KEY_REVERB, 0);
            else if (modeIdx == 4) ed.putString(KEY_PROFILE, PROFILE_VOICE).putInt(KEY_REVERB, 0);
        }
        ed.apply();
        applyCurrentSettings();
    }

    // 10 VLC Equalizer center bands: 60Hz, 170Hz, 310Hz, 600Hz, 1kHz, 3kHz, 6kHz, 12kHz, 14kHz, 16kHz
    // Distinct audiophile voicing per Sound Lab engine — unmistakably different on BT earbuds, wired & speakers.
    // Automatic negative headroom preamp in UniversalPlayer prevents any clipping/distortion!
    private static final float[] CURVE_DOLBY_ATMOS = { 4.8f,  3.6f,  0.4f, -2.0f, -1.6f,  1.2f,  3.2f,  4.8f,  5.2f,  4.6f};
    private static final float[] CURVE_DTS_X       = { 6.5f,  5.0f,  0.0f, -3.5f, -2.8f,  0.6f,  4.0f,  6.2f,  4.0f,  2.4f};
    private static final float[] CURVE_ECLIPSA     = { 1.2f,  3.8f,  4.8f,  3.6f,  2.0f,  0.8f, -0.8f, -2.6f, -1.8f, -0.8f};
    private static final float[] CURVE_AURO_3D     = {-2.4f, -0.8f,  1.6f,  3.6f,  5.2f,  5.8f,  4.2f,  2.2f,  3.2f,  4.0f};
    private static final float[] CURVE_DTS_VIRTUAL = {-0.6f,  3.2f, -3.2f, -3.6f,  2.2f,  5.2f,  6.4f,  5.0f,  2.8f,  1.2f};
    private static final float[] CURVE_SONY_360    = { 1.6f,  0.8f, -2.4f, -2.8f, -0.4f,  2.8f,  5.0f,  6.8f,  7.6f,  7.2f};
    private static final float[] CURVE_APPLE_SPAT  = { 2.8f,  2.6f,  1.0f,  0.4f,  2.2f,  3.4f,  2.4f,  0.6f, -0.4f, -1.2f};

    public boolean isTvEdition() {
        try {
            if ("tv".equalsIgnoreCase(context.getString(R.string.iplay_edition))) return true;
        } catch (Throwable ignored) {}
        try {
            android.content.res.Configuration cfg = context.getResources().getConfiguration();
            if ((cfg.uiMode & android.content.res.Configuration.UI_MODE_TYPE_MASK)
                    == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION) {
                return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    public String getRouteProfileOverride() {
        return prefs.getString(KEY_ROUTE_PROFILE, ROUTE_AUTO);
    }

    public void setRouteProfileOverride(String mode) {
        if (mode == null) mode = ROUTE_AUTO;
        prefs.edit().putString(KEY_ROUTE_PROFILE, mode).apply();
        applyCurrentSettings();
    }

    /** Resolves active acoustic tuning route: Phone Speaker, Wired Earbuds, BT Earbuds, or TV Speaker. */
    public String getEffectiveRouteProfile() {
        String ov = getRouteProfileOverride();
        if (ROUTE_SPEAKER.equals(ov) || ROUTE_WIRED_HP.equals(ov)
                || ROUTE_BT_EARBUDS.equals(ov) || ROUTE_TV_SPEAKER.equals(ov)) {
            return ov;
        }
        OutputRouteInfo r = getActiveOutputRoute();
        if (r.isBluetooth && r.isHeadphones) return ROUTE_BT_EARBUDS;
        if (r.isHeadphones) return ROUTE_WIRED_HP;
        if (isTvEdition()) return ROUTE_TV_SPEAKER;
        return ROUTE_SPEAKER;
    }

    public String getEffectiveRouteProfileLabel() {
        String rp = getEffectiveRouteProfile();
        boolean auto = ROUTE_AUTO.equals(getRouteProfileOverride());
        String name;
        if (ROUTE_BT_EARBUDS.equals(rp)) name = "BT Earbuds";
        else if (ROUTE_WIRED_HP.equals(rp)) name = "Wired Earbuds";
        else if (ROUTE_TV_SPEAKER.equals(rp)) name = "TV Speakers";
        else name = "Phone Speaker";
        return auto ? ("Auto • " + name) : name;
    }

    /**
     * Route-specific 10-band acoustic voicing (60, 170, 310, 600, 1k, 3k, 6k, 12k, 14k, 16k Hz).
     * Separately tuned for Phone Speakers, Wired Headphones/Earbuds, Bluetooth TWS, and TV Speakers.
     */
    public static float[] getRoute10BandVoicingDb(String routeProfile) {
        if (ROUTE_WIRED_HP.equals(routeProfile)) {
            // Wired Earbuds / IEM: clean sub warmth, de-mudded 310 Hz, natural vocals & smooth air
            return new float[]{ 2.0f,  1.2f, -0.8f, -0.2f,  0.6f,  1.0f,  1.2f,  1.6f,  1.8f,  1.4f};
        }
        if (ROUTE_BT_EARBUDS.equals(routeProfile)) {
            // Bluetooth TWS/Earbuds: tame bloated codec mid-bass, crisp vocals, restore lost AAC/SBC air
            return new float[]{ 1.0f, -0.6f, -1.0f,  0.2f,  1.2f,  1.8f,  1.6f,  2.2f,  2.6f,  2.2f};
        }
        if (ROUTE_TV_SPEAKER.equals(routeProfile)) {
            // TV Cabinet Speakers: cut booming sub-60 Hz, warm mid-bass, strong dialog clarity
            return new float[]{-3.2f,  1.0f,  0.8f,  1.2f,  2.2f,  2.6f,  1.4f,  0.6f,  0.4f,  0.0f};
        }
        // Phone Speaker: cut rattling sub-60 Hz, punchy 170 Hz warmth, clear vocals, smooth non-harsh highs
        return new float[]{-2.8f,  1.6f,  0.8f,  0.6f,  1.6f,  1.8f,  1.2f,  0.8f,  0.4f,  0.0f};
    }

    /** Route-specific 5-band voicing delta (mB) for Android HAL Equalizer. */
    private static int getRoute5BandVoicingMb(String routeProfile, int hz) {
        if (ROUTE_WIRED_HP.equals(routeProfile)) {
            if (hz <= 120) return 180;
            if (hz <= 380) return -60;
            if (hz <= 1500) return 60;
            if (hz <= 5000) return 100;
            return 150;
        }
        if (ROUTE_BT_EARBUDS.equals(routeProfile)) {
            if (hz <= 120) return 80;
            if (hz <= 380) return -90;
            if (hz <= 1500) return 100;
            if (hz <= 5000) return 160;
            return 220;
        }
        if (ROUTE_TV_SPEAKER.equals(routeProfile)) {
            if (hz <= 120) return -320;
            if (hz <= 380) return 90;
            if (hz <= 1500) return 180;
            if (hz <= 5000) return 240;
            return 60;
        }
        // Phone Speaker
        if (hz <= 120) return -280;
        if (hz <= 380) return 120;
        if (hz <= 1500) return 140;
        if (hz <= 5000) return 160;
        return 60;
    }

    /** Returns the distinct 10-band LibVLC acoustic signature curve (dB) for any engine (0..9). */
    public static float[] getEngine10BandCurveDb(String eng) {
        if (ENGINE_DTS_X.equals(eng)) return CURVE_DTS_X;
        if (ENGINE_ECLIPSA.equals(eng)) return CURVE_ECLIPSA;
        if (ENGINE_AURO_3D.equals(eng)) return CURVE_AURO_3D;
        if (ENGINE_DTS_VIRTUAL.equals(eng)) return CURVE_DTS_VIRTUAL;
        if (ENGINE_SONY_360.equals(eng)) return CURVE_SONY_360;
        if (ENGINE_APPLE_SPATIAL.equals(eng)) return CURVE_APPLE_SPAT;
        return CURVE_DOLBY_ATMOS;
    }

    /** Per-mode 10-band acoustic offset (dB) scaled cleanly so sub-modes stay distinct without clipping. */
    public float[] getSelectedMode10BandDeltaDb() {
        String e = getSoundEngine();
        int m = getSelectedEngineModeIndex(e);
        if (m == 0) return new float[]{0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f};
        if (m == 1) {
            if (ENGINE_DTS_X.equals(e) || ENGINE_DTS_VIRTUAL.equals(e)) {
                return new float[]{2.8f, 2.2f, 0.3f, -1.2f, -0.8f, 1.2f, 2.2f, 2.4f, 1.6f, 1.2f};
            }
            if (ENGINE_SONY_360.equals(e) || ENGINE_APPLE_SPATIAL.equals(e)) {
                return new float[]{0.4f, 0.8f, 0.3f, 1.2f, 2.6f, 2.8f, 1.8f, 1.4f, 1.6f, 1.4f};
            }
            return new float[]{1.4f, 1.2f, 0.6f, 0.4f, 1.0f, 1.8f, 2.2f, 1.8f, 1.8f, 1.6f};
        }
        if (m == 2) {
            if (ENGINE_DTS_X.equals(e) || ENGINE_SONY_360.equals(e)) {
                return new float[]{1.8f, 1.6f, -1.0f, -1.2f, 0.4f, 1.6f, 2.4f, 2.8f, 2.4f, 2.2f};
            }
            return new float[]{-1.0f, 0.4f, 1.2f, 1.6f, 1.4f, 1.6f, 1.2f, 1.0f, 1.2f, 1.2f};
        }
        if (m == 3) {
            if (ENGINE_DTS_VIRTUAL.equals(e)) {
                return new float[]{-1.6f, -0.8f, 0.4f, 1.6f, 2.8f, 3.2f, 2.8f, 1.8f, 1.2f, 0.6f};
            }
            return new float[]{-2.4f, -1.2f, 1.0f, 2.2f, 3.2f, 2.8f, 1.8f, 0.8f, 0.4f, 0f};
        }
        return new float[]{-2.8f, -1.6f, 0.6f, 1.8f, 2.4f, 2.0f, 1.2f, 0.2f, -0.4f, -0.6f};
    }

    /** Normalized 8-band response profile (0..1) matching the true 10-band DSP signature for each engine + mode. */
    public static float[] getPreviewCurveForEngine(String eng) {
        return getPreviewCurveForEngine(eng, null);
    }

    public static float[] getPreviewCurveForEngine(String eng, DolbyAudioEngine live) {
        float[] curve = getEngine10BandCurveDb(eng);
        float[] modeDelta = (live != null && eng.equals(live.getSoundEngine()))
                ? live.getSelectedMode10BandDeltaDb() : null;
        float[] out = new float[8];
        for (int i = 0; i < 8; i++) {
            float v;
            if (i == 6) {
                float d6 = modeDelta != null ? modeDelta[6] : 0f;
                float d7 = modeDelta != null ? modeDelta[7] : 0f;
                v = ((curve[6] + d6) + (curve[7] + d7)) * 0.5f;
            } else if (i == 7) {
                float d8 = modeDelta != null ? modeDelta[8] : 0f;
                float d9 = modeDelta != null ? modeDelta[9] : 0f;
                v = ((curve[8] + d8) + (curve[9] + d9)) * 0.5f;
            } else {
                v = curve[i] + (modeDelta != null ? modeDelta[i] : 0f);
            }
            out[i] = Math.max(0.10f, Math.min(0.96f, 0.42f + v * 0.044f));
        }
        return out;
    }

    /** Signature string identifying the full LibVLC C++ audio-filter chain (spatial + reverb + compressor). */
    public static String getVlcFilterSignature(DolbyAudioEngine eng) {
        if (eng == null || !eng.isAtmosEnabled()) return "bypass";
        String e = eng.getSoundEngine();
        boolean a71 = eng.isAtmos71Enabled();
        int vm = eng.getVirtualModeIndex();
        int rev = eng.getReverbIndex();
        boolean mbc = eng.isStudioMbcEnabled();
        boolean night = eng.isNightMode();
        boolean btTune = eng.getActiveOutputRoute().isBluetooth && eng.isBluetoothAtmosBoostEnabled();
        int wBucket = Math.round(eng.getStageWidth() / 200f);
        int sBucket = Math.round(eng.getSurroundStrength() / 200f);
        int hBucket = Math.round(eng.getHeightElevation() / 200f);
        int vBucket = eng.getVolumeBoostPct() > 105 ? 1 : 0;
        String rp = eng.getEffectiveRouteProfile();
        return e + "|rp=" + rp + "|71=" + (a71 ? 1 : 0) + "|vm=" + vm + "|r=" + rev
                + "|mbc=" + (mbc ? 1 : 0) + "|n=" + (night ? 1 : 0)
                + "|bt=" + (btTune ? 1 : 0) + "|w=" + wBucket + "|s=" + sBucket + "|h=" + hBucket + "|vb=" + vBucket;
    }

    /**
     * Attaches real LibVLC C++ audio filters matching all active Sound Lab controls:
     * - Binaural HRTF / 7.1 virtualizer (`headphone`) or Stereo Horizon (`stereo_widen`)
     * - 3D Room Acoustics (`spatializer`: Room / Hall / Cinema / Plate)
     * - Digital Studio Mastering MBC / Night Mode (`compressor`)
     */
    public static void addVlcAudioFilterOptions(org.videolan.libvlc.Media media, DolbyAudioEngine eng) {
        if (media == null || eng == null || !eng.isAtmosEnabled()) return;
        String e = eng.getSoundEngine();
        boolean atmos71 = eng.isAtmos71Enabled();
        int vMode = eng.getVirtualModeIndex();
        int surround = eng.getSurroundStrength();
        int width = eng.getStageWidth();
        int height = eng.getHeightElevation();
        int reverb = eng.getReverbIndex();
        boolean mbc = eng.isStudioMbcEnabled();
        boolean night = eng.isNightMode();
        int volBoost = eng.getVolumeBoostPct();
        OutputRouteInfo route = eng.getActiveOutputRoute();
        boolean btTune = route.isBluetooth && eng.isBluetoothAtmosBoostEnabled();

        String rp = eng.getEffectiveRouteProfile();
        boolean isEarRoute = ROUTE_WIRED_HP.equals(rp) || ROUTE_BT_EARBUDS.equals(rp);
        boolean isTvRoute = ROUTE_TV_SPEAKER.equals(rp);
        boolean isPhoneSpk = ROUTE_SPEAKER.equals(rp);
        String prof = eng.getProfile();
        boolean isCinemaProfile = PROFILE_MOVIE.equals(prof) || PROFILE_CINEMA71.equals(prof);

        java.util.ArrayList<String> chain = new java.util.ArrayList<>(4);

        // 1) Spatial / Virtualizer stage:
        //    - Binaural HRTF (`headphone`) ONLY on wired/Bluetooth earbuds (never on Phone/TV speakers,
        //      where HRTF creates hollow, tinny, phase-cancelled audio!)
        //    - Subtle stereo_widen on TV / headphones when requested; clean dry stereo on Phone Speaker.
        boolean useBinaural = isEarRoute && (vMode == 1 || (vMode == 0
                && (ENGINE_DOLBY_ATMOS.equals(e)
                    || ENGINE_SONY_360.equals(e)
                    || ENGINE_APPLE_SPATIAL.equals(e)
                    || ENGINE_ECLIPSA.equals(e))));

        if (isEarRoute && (surround >= 120 || width >= 150)) {
            float wFrac = width / 1000f;
            float sFrac = surround / 1000f;
            float hFrac = height / 1000f;
            if (useBinaural) {
                int baseDim = ENGINE_SONY_360.equals(e) ? 15
                        : (ENGINE_APPLE_SPATIAL.equals(e) ? 5
                        : (ENGINE_ECLIPSA.equals(e) ? 8 : 11));
                int dim = Math.max(5, Math.min(22,
                        Math.round(baseDim + (wFrac * 4f) + (sFrac * 3f))));
                chain.add("headphone");
                media.addOption(":headphone-dim=" + dim);
                media.addOption(":headphone-compensate");
                if (atmos71 && isCinemaProfile && (ENGINE_DOLBY_ATMOS.equals(e) || ENGINE_DTS_X.equals(e))) {
                    media.addOption(":headphone-dolby");
                }
            } else {
                int delayMs = Math.max(8, Math.min(28,
                        Math.round((ENGINE_AURO_3D.equals(e) ? 16f : 10f) + wFrac * 10f + hFrac * 4f)));
                float fb = Math.max(0.08f, Math.min(0.28f,
                        (ENGINE_AURO_3D.equals(e) ? 0.18f : 0.10f) + sFrac * 0.10f));
                float cf = Math.max(0.10f, Math.min(0.36f,
                        (ENGINE_DTS_VIRTUAL.equals(e) ? 0.20f : 0.12f) + wFrac * 0.14f));
                float dry = Math.max(0.76f, Math.min(0.94f, 0.92f - sFrac * 0.12f));
                chain.add("stereo_widen");
                media.addOption(":stereowiden-delay=" + delayMs);
                media.addOption(String.format(java.util.Locale.US, ":stereowiden-feedback=%.2f", fb));
                media.addOption(String.format(java.util.Locale.US, ":stereowiden-crossfeed=%.2f", cf));
                media.addOption(String.format(java.util.Locale.US, ":stereowiden-dry-mix=%.2f", dry));
            }
        } else if (isTvRoute && surround >= 300 && vMode != 1) {
            float wFrac = width / 1000f;
            float sFrac = surround / 1000f;
            chain.add("stereo_widen");
            media.addOption(":stereowiden-delay=" + Math.max(8, Math.min(20, Math.round(10f + wFrac * 8f))));
            media.addOption(String.format(java.util.Locale.US, ":stereowiden-feedback=%.2f", 0.08f + sFrac * 0.08f));
            media.addOption(String.format(java.util.Locale.US, ":stereowiden-crossfeed=%.2f", 0.12f + wFrac * 0.12f));
            media.addOption(":stereowiden-dry-mix=0.88");
        }
        // Note: Phone Speaker intentionally skips binaural/widen filter to keep vocals crisp & punchy!

        // 2) 3D Room Acoustics / Reverb (`spatializer`) — dialed gently so music stays crisp, never bathtub-echoey
        if (reverb > 0 && reverb < REVERB_PRESETS.length) {
            float roomSize;
            float spWidth;
            float wetDb;
            float dryDb;
            float damp;
            float spkAtten = isPhoneSpk ? -3.0f : (isTvRoute ? -2.0f : 0f);
            if (reverb == 1) {
                roomSize = 0.34f + (height / 1000f) * 0.08f;
                spWidth = 0.62f + (width / 1000f) * 0.16f;
                wetDb = -13.5f + spkAtten;
                dryDb = -0.4f;
                damp = 0.55f;
            } else if (reverb == 2) {
                roomSize = 0.58f + (height / 1000f) * 0.10f;
                spWidth = 0.76f + (width / 1000f) * 0.14f;
                wetDb = -10.8f + spkAtten;
                dryDb = -0.8f;
                damp = 0.42f;
            } else if (reverb == 3) {
                roomSize = 0.76f + (height / 1000f) * 0.10f;
                spWidth = 0.90f;
                wetDb = -9.2f + spkAtten;
                dryDb = -1.0f;
                damp = 0.36f;
            } else {
                roomSize = 0.48f;
                spWidth = 0.85f;
                wetDb = -10.0f + spkAtten;
                dryDb = -0.6f;
                damp = 0.24f;
            }
            chain.add("spatializer");
            media.addOption(String.format(java.util.Locale.US, ":spatializer-roomsize=%.2f", Math.min(1.0f, roomSize)));
            media.addOption(String.format(java.util.Locale.US, ":spatializer-width=%.2f", Math.min(0.95f, spWidth)));
            media.addOption(String.format(java.util.Locale.US, ":spatializer-wet=%.1f", wetDb));
            media.addOption(String.format(java.util.Locale.US, ":spatializer-dry=%.1f", dryDb));
            media.addOption(String.format(java.util.Locale.US, ":spatializer-damp=%.2f", damp));
        }

        // 3) Transparent protective limiter / leveling (`compressor`) — zero harsh pumping or distortion
        if (mbc || night || volBoost > 105) {
            float maxExtra = isPhoneSpk ? 1.5f : 2.2f;
            float extraGain = Math.min(maxExtra, Math.max(0f, (volBoost - 100) * 0.03f));
            chain.add("compressor");
            if (night) {
                media.addOption(":compressor-rms-peak=0.25");
                media.addOption(":compressor-attack=10.0");
                media.addOption(":compressor-release=140.0");
                media.addOption(":compressor-threshold=-22.0");
                media.addOption(":compressor-ratio=4.5");
                media.addOption(":compressor-knee=4.0");
                media.addOption(String.format(java.util.Locale.US, ":compressor-makeup-gain=%.1f", 1.2f + extraGain));
            } else if (mbc) {
                media.addOption(":compressor-rms-peak=0.25");
                media.addOption(":compressor-attack=12.0");
                media.addOption(":compressor-release=180.0");
                media.addOption(":compressor-threshold=-10.0");
                media.addOption(":compressor-ratio=2.4");
                media.addOption(":compressor-knee=4.0");
                media.addOption(String.format(java.util.Locale.US, ":compressor-makeup-gain=%.1f", extraGain));
            } else {
                media.addOption(":compressor-rms-peak=0.20");
                media.addOption(":compressor-attack=6.0");
                media.addOption(":compressor-release=120.0");
                media.addOption(":compressor-threshold=-8.0");
                media.addOption(":compressor-ratio=3.0");
                media.addOption(":compressor-knee=3.0");
                media.addOption(String.format(java.util.Locale.US, ":compressor-makeup-gain=%.1f", extraGain));
            }
        }

        if (!chain.isEmpty()) {
            media.addOption(":audio-filter=" + android.text.TextUtils.join(":", chain));
        }
    }

    /** Per-engine acoustic EQ shaping (dB) derived from the 10-band curve. */
    public float getEngineBandDeltaDb(float hz) {
        return getEngineBandDeltaDbForEngine(getSoundEngine(), hz);
    }

    public static float getEngineBandDeltaDbForEngine(String eng, float hz) {
        float[] c = getEngine10BandCurveDb(eng);
        if (hz <= 75f) return c[0];
        if (hz <= 190f) return c[1];
        if (hz <= 380f) return c[2];
        if (hz <= 720f) return c[3];
        if (hz <= 1400f) return c[4];
        if (hz <= 3200f) return c[5];
        if (hz <= 6500f) return c[6];
        if (hz <= 10500f) return c[7];
        if (hz <= 14500f) return c[8];
        return c[9];
    }

    public float getEnginePreampOffsetDb() {
        // Keep base preamp neutral/zero; real headroom attenuation is computed dynamically from peak band gain.
        return 0f;
    }

    public int getSurroundStrength() { return prefs.getInt(KEY_SURROUND, 850); }
    public void setSurroundStrength(int strength) {
        prefs.edit().putInt(KEY_SURROUND, Math.max(0, Math.min(1000, strength))).apply();
        applyCurrentSettings();
    }

    public int getBassStrength() { return prefs.getInt(KEY_BASS, 500); }
    public void setBassStrength(int strength) {
        prefs.edit().putInt(KEY_BASS, Math.max(0, Math.min(1000, strength))).apply();
        applyCurrentSettings();
    }

    public int getDialogueBoost() { return prefs.getInt(KEY_DIALOGUE, 450); }
    public void setDialogueBoost(int boost) {
        prefs.edit().putInt(KEY_DIALOGUE, Math.max(0, Math.min(1000, boost))).apply();
        applyCurrentSettings();
    }

    public int getVolumeBoostPct() { return prefs.getInt(KEY_VOL_BOOST, 100); }
    public void setVolumeBoostPct(int pct) {
        // Capped to 150% to avoid clipping/distortion on phone speakers.
        prefs.edit().putInt(KEY_VOL_BOOST, Math.max(100, Math.min(150, pct))).apply();
        applyCurrentSettings();
    }

    public boolean isNightMode() { return prefs.getBoolean(KEY_NIGHT, false); }
    public void setNightMode(boolean on) {
        prefs.edit().putBoolean(KEY_NIGHT, on).apply();
        applyCurrentSettings();
    }

    public boolean isAtmos71Enabled() { return prefs.getBoolean(KEY_ATMOS_71, true); }
    public void setAtmos71Enabled(boolean on) {
        prefs.edit().putBoolean(KEY_ATMOS_71, on).apply();
        applyCurrentSettings();
    }

    public String getSpeakerPreset() {
        return prefs.getString(KEY_SPEAKER_PRESET, SPK_CINEMA);
    }

    public void applySpeakerPreset(String preset) {
        int[] levels = presetLevelsFor(preset);
        SharedPreferences.Editor ed = prefs.edit().putString(KEY_SPEAKER_PRESET, preset);
        if (levels != null) {
            for (int i = 0; i < SPEAKER_COUNT; i++) {
                ed.putInt("spk_level_" + i, levels[i]);
            }
        }
        ed.apply();
        applyCurrentSettings();
    }

    public int getSpeakerLevel(int channelIdx) {
        if (channelIdx < 0 || channelIdx >= SPEAKER_COUNT) return 100;
        return Math.max(0, Math.min(100,
                prefs.getInt("spk_level_" + channelIdx, DEFAULT_SPEAKER_LEVELS[channelIdx])));
    }

    public void setSpeakerLevel(int channelIdx, int level) {
        if (channelIdx < 0 || channelIdx >= SPEAKER_COUNT) return;
        int clamped = Math.max(0, Math.min(100, level));
        prefs.edit()
                .putInt("spk_level_" + channelIdx, clamped)
                .putString(KEY_SPEAKER_PRESET, SPK_CUSTOM)
                .apply();
        applyCurrentSettings();
    }

    public void resetSpeakers() {
        applySpeakerPreset(SPK_CINEMA);
    }

    public int getActiveSpeakerCount() {
        int count = 0;
        for (int i = 0; i < SPEAKER_COUNT; i++) {
            if (getSpeakerLevel(i) > 0) count++;
        }
        return count;
    }

    public String getSpeakerSummary() {
        return getSpeakerPreset() + " • " + getActiveSpeakerCount() + "/8 ch";
    }

    private static int[] presetLevelsFor(String preset) {
        if (SPK_CINEMA.equals(preset)) return new int[]{100, 100, 100, 100, 90, 90, 85, 85};
        if (SPK_THEATER.equals(preset)) return new int[]{95, 95, 100, 100, 95, 95, 90, 90};
        if (SPK_HEADPHONES.equals(preset)) return new int[]{100, 100, 95, 85, 100, 100, 95, 95};
        if (SPK_PHONE.equals(preset)) return new int[]{100, 100, 100, 70, 50, 50, 40, 40};
        return null;
    }

    public void applySpeakerBalance(MediaPlayer mp) {
        if (mp == null) return;
        float[] lr = computeSpeakerLrVolume();
        try {
            // Brief micro-nudge guarantees AudioTrack commits non-zero volume to EffectChain
            float lNudge = (lr[0] > 0.02f) ? Math.max(0.01f, lr[0] * 0.996f) : lr[0];
            float rNudge = (lr[1] > 0.02f) ? Math.max(0.01f, lr[1] * 0.996f) : lr[1];
            mp.setVolume(lNudge, rNudge);
            mp.setVolume(lr[0], lr[1]);
        } catch (Throwable ignored) {}
    }

    public void applySpeakerBalance(UniversalPlayer p) {
        if (p == null) return;
        float[] lr = computeSpeakerLrVolume();
        float lNudge = (lr[0] > 0.02f) ? Math.max(0.01f, lr[0] * 0.996f) : lr[0];
        float rNudge = (lr[1] > 0.02f) ? Math.max(0.01f, lr[1] * 0.996f) : lr[1];
        p.setVolume(lNudge, rNudge);
        p.setVolume(lr[0], lr[1]);
        p.applyDolbyToVlcIfNeeded(this);
    }

    /** Lightweight stereo/8D panning update without rebuilding LibVLC Equalizer (zero JNI lock churn). */
    public void applyPanBalanceOnly(UniversalPlayer p) {
        if (p == null) return;
        float[] lr = computeSpeakerLrVolume();
        p.setVolume(lr[0], lr[1]);
        applyDynamicsChannelGain(lr[0], lr[1]);
    }

    private volatile float spatialPanL = 1.0f;
    private volatile float spatialPanR = 1.0f;
    private volatile boolean spatial8dMode = false;

    public void setSpatialPan(float l, float r) {
        spatialPanL = Math.max(0f, Math.min(1f, l));
        spatialPanR = Math.max(0f, Math.min(1f, r));
    }

    public void setSpatial8dMode(boolean active) {
        if (this.spatial8dMode != active) {
            this.spatial8dMode = active;
            if (!active) {
                spatialPanL = 1.0f;
                spatialPanR = 1.0f;
            }
            applyCurrentSettings();
        }
    }

    public boolean isSpatial8dMode() {
        return spatial8dMode;
    }

    private void applyDynamicsChannelGain(float lVol, float rVol) {
        if (Build.VERSION.SDK_INT < 28 || dynamicsProcessing == null) return;
        try {
            boolean needsPan = spatial8dMode || Math.abs(lVol - rVol) > 0.03f || lVol < 0.96f || rVol < 0.96f;
            OutputRouteInfo route = getActiveOutputRoute();
            boolean boostActive = isAtmosEnabled() && (isStudioMbcEnabled() || isNightMode() || getVolumeBoostPct() > 105);
            boolean useLimiter = boostActive && !route.isBluetooth;
            boolean enableDp = useLimiter || needsPan;
            dynamicsProcessing.setEnabled(enableDp);
            if (!enableDp) return;
            // Slightly lower post-gain when limiting to keep peaks clean on phone speakers.
            float postGain = boostActive ? -1.5f : -0.5f;
            DynamicsProcessing.Limiter lim = new DynamicsProcessing.Limiter(
                    true, useLimiter, 0, 1.0f, 60f, 4.0f, postGain, 0f);
            dynamicsProcessing.setLimiterAllChannelsTo(lim);
            float lDb = (lVol <= 0.015f) ? -32f : Math.max(-28f, Math.min(0f, (float) (20.0 * Math.log10(lVol))));
            float rDb = (rVol <= 0.015f) ? -32f : Math.max(-28f, Math.min(0f, (float) (20.0 * Math.log10(rVol))));
            dynamicsProcessing.setInputGainbyChannel(0, needsPan ? lDb : 0f);
            dynamicsProcessing.setInputGainbyChannel(1, needsPan ? rDb : 0f);
        } catch (Throwable ignored) {}
    }

    public float getEffectiveLfeScale() {
        return isAtmos71Enabled() ? (getSpeakerLevel(3) / 100f) : 1.0f;
    }

    public float getEffectiveCenterScale() {
        return isAtmos71Enabled() ? (getSpeakerLevel(2) / 100f) : 1.0f;
    }

    public float getEffectiveSurroundScale() {
        return isAtmos71Enabled()
                ? ((getSpeakerLevel(4) + getSpeakerLevel(5) + getSpeakerLevel(6) + getSpeakerLevel(7)) / 400f)
                : 1.0f;
    }

    private float[] computeSpeakerLrVolume() {
        if (!isAtmosEnabled() || !isAtmos71Enabled()) {
            return new float[]{spatialPanL, spatialPanR};
        }
        float left = (getSpeakerLevel(0) * 0.54f + getSpeakerLevel(4) * 0.26f + getSpeakerLevel(6) * 0.20f) / 100f;
        float right = (getSpeakerLevel(1) * 0.54f + getSpeakerLevel(5) * 0.26f + getSpeakerLevel(7) * 0.20f) / 100f;
        float centerFactor = 0.88f + (getSpeakerLevel(2) / 100f) * 0.12f;
        float lVol = (float) Math.pow(Math.max(0f, Math.min(1f, left)), 1.40) * centerFactor;
        float rVol = (float) Math.pow(Math.max(0f, Math.min(1f, right)), 1.40) * centerFactor;
        if (getSpeakerLevel(0) == 0 && getSpeakerLevel(4) == 0 && getSpeakerLevel(6) == 0) lVol = 0f;
        if (getSpeakerLevel(1) == 0 && getSpeakerLevel(5) == 0 && getSpeakerLevel(7) == 0) rVol = 0f;
        return new float[]{
                Math.max(0f, Math.min(1f, lVol * spatialPanL)),
                Math.max(0f, Math.min(1f, rVol * spatialPanR))
        };
    }

    public int getReverbIndex() { return prefs.getInt(KEY_REVERB, 0); }
    public void setReverbIndex(int idx) {
        int clamped = Math.max(0, Math.min(REVERB_PRESETS.length - 1, idx));
        prefs.edit().putInt(KEY_REVERB, clamped).apply();
        applyCurrentSettings();
    }

    public int getVirtualModeIndex() { return prefs.getInt(KEY_VIRTUAL_MODE, 0); }
    public void setVirtualModeIndex(int idx) {
        prefs.edit().putInt(KEY_VIRTUAL_MODE, Math.max(0, Math.min(2, idx))).apply();
        applyCurrentSettings();
    }

    public int getCrystalClarity() { return prefs.getInt(KEY_CLARITY, 600); }
    public void setCrystalClarity(int val) {
        prefs.edit().putInt(KEY_CLARITY, Math.max(0, Math.min(1000, val))).apply();
        applyCurrentSettings();
    }

    public boolean isStudioMbcEnabled() { return prefs.getBoolean(KEY_STUDIO_MBC, true); }
    public void setStudioMbcEnabled(boolean on) {
        prefs.edit().putBoolean(KEY_STUDIO_MBC, on).apply();
        applyCurrentSettings();
    }

    public boolean isBluetoothAtmosBoostEnabled() { return prefs.getBoolean(KEY_BT_ATMOS, true); }
    public void setBluetoothAtmosBoostEnabled(boolean on) {
        prefs.edit().putBoolean(KEY_BT_ATMOS, on).apply();
        applyCurrentSettings();
    }

    public int getHeightElevation() { return prefs.getInt(KEY_HEIGHT, 650); }
    public void setHeightElevation(int val) {
        prefs.edit().putInt(KEY_HEIGHT, Math.max(0, Math.min(1000, val))).apply();
        applyCurrentSettings();
    }

    public int getStageWidth() { return prefs.getInt(KEY_STAGE_WIDTH, 700); }
    public void setStageWidth(int val) {
        prefs.edit().putInt(KEY_STAGE_WIDTH, Math.max(0, Math.min(1000, val))).apply();
        applyCurrentSettings();
    }

    public static final String[] HEADPHONE_PRESETS = {
            "Balanced IEM", "Vocal Clear", "Cinema 7.1", "Deep Bass", "Late Night"
    };

    /**
     * Applies headphone/earphone-safe tuned acoustics (wide soundstage, anti-clip headroom,
     * controlled sub-bass, and clear vocal presence) tailored for wired/Bluetooth earphones.
     */
    public void applyHeadphonePreset(String preset) {
        if (preset == null) return;
        SharedPreferences.Editor ed = prefs.edit();
        ed.putBoolean(KEY_ENABLED, true);
        ed.putBoolean(KEY_STUDIO_MBC, true);
        ed.putBoolean(KEY_BT_ATMOS, true);
        ed.putBoolean(KEY_ATMOS_71, true);
        ed.putString(KEY_SPEAKER_PRESET, SPK_HEADPHONES);
        ed.putInt(KEY_VOL_BOOST, 100);
        int[] spkLevels = presetLevelsFor(SPK_HEADPHONES);
        if (spkLevels != null) {
            for (int i = 0; i < SPEAKER_COUNT; i++) {
                ed.putInt("spk_level_" + i, spkLevels[i]);
            }
        }
        if ("Vocal Clear".equals(preset)) {
            ed.putString(KEY_PROFILE, PROFILE_VOICE);
            ed.putInt(KEY_SURROUND, 480);
            ed.putInt(KEY_BASS, 280);
            ed.putInt(KEY_DIALOGUE, 760);
            ed.putInt(KEY_CLARITY, 720);
            ed.putInt(KEY_STAGE_WIDTH, 580);
            ed.putInt(KEY_HEIGHT, 520);
            ed.putInt(KEY_REVERB, 0);
            ed.putBoolean(KEY_NIGHT, false);
        } else if ("Cinema 7.1".equals(preset)) {
            ed.putString(KEY_PROFILE, PROFILE_MOVIE);
            ed.putInt(KEY_SURROUND, 820);
            ed.putInt(KEY_BASS, 560);
            ed.putInt(KEY_DIALOGUE, 620);
            ed.putInt(KEY_CLARITY, 660);
            ed.putInt(KEY_STAGE_WIDTH, 880);
            ed.putInt(KEY_HEIGHT, 780);
            ed.putInt(KEY_REVERB, 1);
            ed.putBoolean(KEY_NIGHT, false);
        } else if ("Deep Bass".equals(preset)) {
            ed.putString(KEY_PROFILE, PROFILE_MUSIC);
            ed.putInt(KEY_SURROUND, 620);
            ed.putInt(KEY_BASS, 760);
            ed.putInt(KEY_DIALOGUE, 380);
            ed.putInt(KEY_CLARITY, 620);
            ed.putInt(KEY_STAGE_WIDTH, 680);
            ed.putInt(KEY_HEIGHT, 600);
            ed.putInt(KEY_REVERB, 0);
            ed.putBoolean(KEY_NIGHT, false);
        } else if ("Late Night".equals(preset)) {
            ed.putString(KEY_PROFILE, PROFILE_DYNAMIC);
            ed.putInt(KEY_SURROUND, 420);
            ed.putInt(KEY_BASS, 320);
            ed.putInt(KEY_DIALOGUE, 680);
            ed.putInt(KEY_CLARITY, 540);
            ed.putInt(KEY_STAGE_WIDTH, 520);
            ed.putInt(KEY_HEIGHT, 460);
            ed.putInt(KEY_REVERB, 0);
            ed.putBoolean(KEY_NIGHT, true);
        } else {
            // Balanced IEM (default clean reference curve for earphones/headphones)
            ed.putString(KEY_PROFILE, PROFILE_MUSIC);
            ed.putInt(KEY_SURROUND, 600);
            ed.putInt(KEY_BASS, 440);
            ed.putInt(KEY_DIALOGUE, 500);
            ed.putInt(KEY_CLARITY, 640);
            ed.putInt(KEY_STAGE_WIDTH, 700);
            ed.putInt(KEY_HEIGHT, 600);
            ed.putInt(KEY_REVERB, 0);
            ed.putBoolean(KEY_NIGHT, false);
        }
        ed.apply();
        applyCurrentSettings();
    }

    @SuppressWarnings("deprecation")
    public OutputRouteInfo getActiveOutputRoute() {
        OutputRouteInfo info = new OutputRouteInfo();
        try {
            AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) {
                info.isSpeaker = true;
                return info;
            }
            AudioDeviceInfo[] devs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
            AudioDeviceInfo btDev = null;
            AudioDeviceInfo wiredDev = null;
            boolean btSpeaker = false;
            for (AudioDeviceInfo d : devs) {
                int t = d.getType();
                if (t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                        || t == 26 /* TYPE_BLE_HEADSET */
                        || t == 27 /* TYPE_BLE_SPEAKER */
                        || t == AudioDeviceInfo.TYPE_HEARING_AID) {
                    btDev = d;
                    btSpeaker = (t == 27);
                    break;
                } else if (t == AudioDeviceInfo.TYPE_WIRED_HEADSET
                        || t == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                        || t == AudioDeviceInfo.TYPE_USB_HEADSET) {
                    if (wiredDev == null) wiredDev = d;
                }
            }
            if (btDev != null || am.isBluetoothA2dpOn()) {
                info.isBluetooth = true;
                info.isHeadphones = !btSpeaker;
                info.isSpeaker = btSpeaker;
                CharSequence pn = btDev != null ? btDev.getProductName() : null;
                String rawName = pn != null ? pn.toString().trim() : "";
                if (rawName.isEmpty()) rawName = btSpeaker ? "Bluetooth Speaker" : "Bluetooth Audio";
                info.deviceName = rawName;
                info.shortBadge = "🎧 BT: " + (rawName.length() > 14 ? rawName.substring(0, 13) + "…" : rawName);
                info.fullStatus = "Bluetooth (" + rawName + ")";
                return info;
            }
            if (wiredDev != null || am.isWiredHeadsetOn()) {
                info.isHeadphones = true;
                CharSequence pn = wiredDev != null ? wiredDev.getProductName() : null;
                String rawName = pn != null ? pn.toString().trim() : "";
                info.deviceName = rawName.isEmpty() ? "Wired Headphones" : rawName;
                info.shortBadge = "🎧 Wired";
                info.fullStatus = info.deviceName;
                return info;
            }
        } catch (Throwable ignored) {}
        info.isSpeaker = true;
        info.deviceName = "Phone Speaker";
        info.shortBadge = "🔊 Speaker";
        info.fullStatus = "Phone Speaker";
        return info;
    }

    public int getCustomBandLevel(int bandIndex) {
        return prefs.getInt("eq_band_" + bandIndex, 0);
    }

    public void setCustomBandLevel(int bandIndex, int levelMb) {
        prefs.edit()
                .putInt("eq_band_" + bandIndex, levelMb)
                .putString(KEY_PROFILE, PROFILE_CUSTOM)
                .apply();
        applyCurrentSettings();
    }

    public int getEffectiveBandLevel(int bandIndex) {
        if (PROFILE_CUSTOM.equals(getProfile())) {
            return getCustomBandLevel(bandIndex);
        }
        int[] defaults = {300, 150, 220, 260, 340};
        String prof = getProfile();
        if (PROFILE_MOVIE.equals(prof)) defaults = new int[]{360, 140, 260, 340, 420};
        else if (PROFILE_MUSIC.equals(prof)) defaults = new int[]{420, 120, 180, 260, 440};
        else if (PROFILE_CINEMA71.equals(prof)) defaults = new int[]{460, 200, 300, 380, 460};
        else if (PROFILE_CONCERT.equals(prof)) defaults = new int[]{380, 220, 260, 420, 520};
        else if (PROFILE_GAMING.equals(prof)) defaults = new int[]{320, 80, 390, 500, 420};
        else if (PROFILE_VOICE.equals(prof)) defaults = new int[]{-220, 180, 480, 420, 180};
        else if (PROFILE_DYNAMIC.equals(prof)) defaults = new int[]{300, 180, 240, 300, 360};
        return defaults[Math.min(bandIndex, defaults.length - 1)];
    }

    public static AudioAttributes buildMediaAudioAttributes(boolean isAudio) {
        AudioAttributes.Builder b = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(isAudio ? AudioAttributes.CONTENT_TYPE_MUSIC : AudioAttributes.CONTENT_TYPE_MOVIE);
        if (Build.VERSION.SDK_INT >= 32) {
            b.setSpatializationBehavior(AudioAttributes.SPATIALIZATION_BEHAVIOR_AUTO);
        }
        return b.build();
    }

    public String getSystemSpatialStatus() {
        String badge = getShortEngineBadge();
        String base = isAtmosEnabled() ? badge + " ON (" + getProfile() + ")" : "Sound Lab Bypass";
        OutputRouteInfo route = getActiveOutputRoute();
        String routeTag = route.isBluetooth
                ? " • 🎧 " + route.deviceName
                : (route.isHeadphones ? " • 🎧 Wired" : "");
        if (Build.VERSION.SDK_INT >= 32) {
            try {
                AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
                if (am != null) {
                    Spatializer sp = am.getSpatializer();
                    if (sp != null && sp.getImmersiveAudioLevel() != Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE) {
                        if (sp.isAvailable() && sp.isEnabled()) {
                            return base + routeTag + " • System Spatial";
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }
        return base + routeTag + (isNightMode() ? " • Night" : "");
    }

    public boolean hasActiveEffects() {
        return virtualizer != null || equalizer != null || bassBoost != null || loudnessEnhancer != null;
    }

    private boolean isMasterMonoEnabled() {
        try {
            return android.provider.Settings.System.getInt(
                    context.getContentResolver(), "master_mono", 0) == 1;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static volatile Boolean cachedUnsafeHalEffects = null;

    /**
     * On Android 12+ (especially AIDL EffectHAL and Xiaomi/Dolby DAP devices with Music Volume
     * Listener), attaching HAL effects carrying EFFECT_FLAG_VOLUME_CTRL (Equalizer, BassBoost,
     * Virtualizer, DynamicsProcessing) intercepts EffectChain::findVolumeControl_l() and leaves
     * AudioTrack gain at -inf (silence). Skipping them keeps AudioMixer output crystal clear.
     */
    private boolean shouldSkipHalVolumeControlEffects() {
        if (Build.VERSION.SDK_INT >= 31) return true;
        Boolean cached = cachedUnsafeHalEffects;
        if (cached != null) return cached;
        boolean unsafe = false;
        try {
            AudioEffect.Descriptor[] descs = AudioEffect.queryEffects();
            if (descs != null) {
                for (AudioEffect.Descriptor d : descs) {
                    if (d != null && d.name != null) {
                        String n = d.name.toLowerCase(java.util.Locale.US);
                        if (n.contains("volume listener") || n.contains("dap") || n.contains("misound")) {
                            unsafe = true;
                            break;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
        cachedUnsafeHalEffects = unsafe;
        return unsafe;
    }

    public synchronized void reattachSession() {
        if (currentSessionId <= 0) return;
        int sid = currentSessionId;
        releaseEffects();
        attachToSession(sid);
    }

    public synchronized void attachToSession(int audioSessionId) {
        if (audioSessionId <= 0) return;
        if (this.currentSessionId == audioSessionId && hasActiveEffects()) {
            applyCurrentSettings();
            return;
        }
        releaseEffects();
        this.currentSessionId = audioSessionId;
        if (!shouldSkipHalVolumeControlEffects()) {
            try { virtualizer = new Virtualizer(EFFECT_PRIORITY, audioSessionId); } catch (Throwable ignored) { virtualizer = null; }
            try { equalizer = new Equalizer(EFFECT_PRIORITY, audioSessionId); } catch (Throwable ignored) { equalizer = null; }
            try { bassBoost = new BassBoost(EFFECT_PRIORITY, audioSessionId); } catch (Throwable ignored) { bassBoost = null; }
        } else {
            virtualizer = null;
            equalizer = null;
            bassBoost = null;
        }
        loudnessEnhancer = null;
        presetReverb = null;
        dynamicsProcessing = null;
        if (!shouldSkipHalVolumeControlEffects() && Build.VERSION.SDK_INT >= 28) {
            try {
                DynamicsProcessing.Config cfg = new DynamicsProcessing.Config.Builder(
                        DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                        2, false, 0, false, 0, false, 0, true).build();
                dynamicsProcessing = new DynamicsProcessing(EFFECT_PRIORITY, audioSessionId, cfg);
            } catch (Throwable ignored) {
                dynamicsProcessing = null;
            }
        }
        applyCurrentSettings();
    }

    private boolean isSystemSpatializerActive() {
        if (Build.VERSION.SDK_INT >= 32) {
            try {
                AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
                if (am != null) {
                    Spatializer sp = am.getSpatializer();
                    if (sp != null && sp.isAvailable() && sp.isEnabled()
                            && sp.getImmersiveAudioLevel() != Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE) {
                        return true;
                    }
                }
            } catch (Throwable ignored) {}
        }
        return false;
    }

    public synchronized void applyCurrentSettings() {
        boolean enabled = isAtmosEnabled();
        String profile = getProfile();
        int surround = getSurroundStrength();
        int bass = getBassStrength();
        int dialogue = getDialogueBoost();
        int volBoost = getVolumeBoostPct();
        boolean night = isNightMode();
        int reverbIdx = getReverbIndex();

        OutputRouteInfo route = getActiveOutputRoute();
        String rp = getEffectiveRouteProfile();
        boolean isBt = route.isBluetooth || ROUTE_BT_EARBUDS.equals(rp);
        boolean isWiredHp = ROUTE_WIRED_HP.equals(rp);
        boolean isTvSpk = ROUTE_TV_SPEAKER.equals(rp);
        boolean isPhoneSpk = ROUTE_SPEAKER.equals(rp);
        boolean btTune = isBt && isBluetoothAtmosBoostEnabled();
        boolean atmos71 = isAtmos71Enabled();
        int vModeIdx = getVirtualModeIndex();
        int clarity = getCrystalClarity();
        boolean studioMbc = isStudioMbcEnabled();
        float surroundScale = atmos71
                ? (getSpeakerLevel(4) + getSpeakerLevel(5) + getSpeakerLevel(6) + getSpeakerLevel(7)) / 400f
                : 1.0f;
        float lfeScale = atmos71 ? (getSpeakerLevel(3) / 100f) : 1.0f;
        float centerScale = atmos71 ? (getSpeakerLevel(2) / 100f) : 1.0f;

        // 1) Virtualizer: route-aware 3D width (gentle on Phone/TV speakers to stop hollow comb-filtering)
        if (virtualizer != null) {
            try {
                boolean virtOn = enabled && surround > 40 && !isMasterMonoEnabled();
                virtualizer.setEnabled(virtOn);
                if (virtOn) {
                    int preferredMode;
                    if (vModeIdx == 1 && (isWiredHp || isBt)) {
                        preferredMode = Virtualizer.VIRTUALIZATION_MODE_BINAURAL;
                    } else if (vModeIdx == 2) {
                        preferredMode = Virtualizer.VIRTUALIZATION_MODE_TRANSAURAL;
                    } else {
                        preferredMode = (isWiredHp || isBt)
                                ? Virtualizer.VIRTUALIZATION_MODE_BINAURAL
                                : Virtualizer.VIRTUALIZATION_MODE_TRANSAURAL;
                    }
                    int[] modeFallbacks = new int[]{
                            preferredMode,
                            Virtualizer.VIRTUALIZATION_MODE_AUTO,
                            Virtualizer.VIRTUALIZATION_MODE_BINAURAL,
                            Virtualizer.VIRTUALIZATION_MODE_TRANSAURAL
                    };
                    for (int m : modeFallbacks) {
                        try {
                            if (m == Virtualizer.VIRTUALIZATION_MODE_AUTO
                                    || virtualizer.canVirtualize(AudioFormat.CHANNEL_OUT_STEREO, m)) {
                                virtualizer.forceVirtualizationMode(m);
                                break;
                            }
                        } catch (Throwable ignored) {}
                    }
                    if (virtualizer.getStrengthSupported()) {
                        float cap = isBt ? (btTune ? 420f : 320f)
                                : (isWiredHp ? 560f : (isTvSpk ? 340f : 220f));
                        float rawRatio = Math.max(0f, Math.min(1f, surround / 1000f));
                        if (PROFILE_VOICE.equals(profile)) cap *= 0.45f;
                        else if (!atmos71) cap *= 0.72f;
                        if (spatial8dMode) cap *= 0.18f;
                        short s = (short) Math.max(0, Math.min(1000, Math.round(rawRatio * cap * surroundScale)));
                        virtualizer.setStrength(s);
                    }
                }
            } catch (Throwable ignored) {}
        }

        // 2) Hardware/HAL Equalizer ALWAYS drives route-voiced, headroom-safe EQ
        if (equalizer != null) {
            try {
                equalizer.setEnabled(enabled);
                if (enabled) {
                    int effectiveDialogue = Math.round(dialogue * (0.25f + 0.75f * centerScale));
                    applyProfileEq(equalizer, profile, effectiveDialogue, clarity, night,
                            isBt, btTune, atmos71, lfeScale, centerScale, surroundScale, rp);
                }
            } catch (Throwable ignored) {}
        }

        // 3) Tight punchy BassBoost (capped aggressively on Phone/TV speakers to stop rattle & distortion)
        if (bassBoost != null) {
            try {
                float cap = isBt ? (btTune ? 320f : 240f)
                        : (isWiredHp ? 460f : (isTvSpk ? 180f : 150f));
                int bassStrength = Math.round((bass / 1000f) * cap * lfeScale);
                boolean bassOn = enabled && !night && !PROFILE_VOICE.equals(profile) && bassStrength > 25;
                bassBoost.setEnabled(bassOn);
                if (bassOn && bassBoost.getStrengthSupported()) {
                    bassBoost.setStrength((short) Math.max(0, Math.min(1000, bassStrength)));
                }
            } catch (Throwable ignored) {}
        }

        // 4) Pure anti-clipping Limiter + per-channel balance gain (limiter disabled on BT)
        float[] curLr = computeSpeakerLrVolume();
        applyDynamicsChannelGain(curLr[0], curLr[1]);

        // 5) LoudnessEnhancer when user boosts volume > 100% or Night Mode is enabled.
        // Conservative gain to avoid speaker clipping/distortion ("phatna" sound).
        int extraBoostMb = Math.max(0, (volBoost - 100) * 6);
        int nightMb = (enabled && night) ? 180 : 0;
        int totalMb = extraBoostMb + nightMb;
        boolean boostOn = !shouldSkipHalVolumeControlEffects() && totalMb > 40;
        if (boostOn && loudnessEnhancer == null && currentSessionId > 0) {
            try { loudnessEnhancer = new LoudnessEnhancer(currentSessionId); } catch (Throwable ignored) { loudnessEnhancer = null; }
        }
        if (loudnessEnhancer != null) {
            try {
                loudnessEnhancer.setEnabled(boostOn);
                if (boostOn) {
                    loudnessEnhancer.setTargetGain(Math.min(700, totalMb));
                }
            } catch (Throwable ignored) {}
        }

        boolean revOn = !shouldSkipHalVolumeControlEffects()
                && ((enabled && reverbIdx > 0 && reverbIdx < REVERB_PRESETS.length) || spatial8dMode);
        if (revOn && presetReverb == null && currentSessionId > 0) {
            try { presetReverb = new PresetReverb(EFFECT_PRIORITY, currentSessionId); } catch (Throwable ignored) { presetReverb = null; }
        }
        if (presetReverb != null) {
            try {
                presetReverb.setEnabled(revOn);
                if (revOn) {
                    short preset = (reverbIdx > 0 && reverbIdx < REVERB_PRESETS.length)
                            ? REVERB_PRESETS[reverbIdx]
                            : PresetReverb.PRESET_SMALLROOM;
                    presetReverb.setPreset(preset);
                }
            } catch (Throwable ignored) {}
        }

        MusicPlaybackService svc = MusicPlaybackService.getInstance();
        if (!inServiceSync) {
            inServiceSync = true;
            try {
                if (svc != null) {
                    if (svc.getAtmosEngine() != this) {
                        svc.refreshDolbyEffects();
                    } else {
                        svc.syncLiveSoundLabChange();
                    }
                }
                DolbyDialogHelper.syncActiveTestPlayer(this);
            } finally {
                inServiceSync = false;
            }
        }
    }

    private volatile boolean inServiceSync = false;

    private void applyProfileEq(Equalizer eq, String profile, int dialogueBoost, int clarity,
                                boolean night, boolean isBt, boolean btTune,
                                boolean atmos71, float lfeScale, float centerScale, float surroundScale,
                                String routeProfile) {
        short bands = eq.getNumberOfBands();
        short[] range = eq.getBandLevelRange();
        short min = range[0];
        short max = range[1];
        float routeScale = isBt ? (btTune ? 1.0f : 0.90f) : 1.0f;
        int midDelta = Math.round(((dialogueBoost - 500) / 1000f) * 280f * routeScale);
        int trebleDelta = Math.round(((clarity - 550) / 1000f) * 280f * routeScale);
        int lfeDelta = atmos71 ? Math.round((lfeScale - 0.85f) * 420f * routeScale) : 0;
        int centerDelta = atmos71 ? Math.round((centerScale - 0.85f) * 380f * routeScale) : 0;
        int surroundAirDelta = atmos71 ? Math.round((surroundScale - 0.85f) * 300f * routeScale) : 0;

        int[] targets = new int[bands];
        int peakMb = 0;
        for (short b = 0; b < bands; b++) {
            int centerHz = eq.getCenterFreq(b) / 1000;
            int targetMb;
            if (PROFILE_CUSTOM.equals(profile)) {
                targetMb = getCustomBandLevel(b) + getRoute5BandVoicingMb(routeProfile, centerHz);
            } else {
                if (PROFILE_MOVIE.equals(profile) || PROFILE_CINEMA71.equals(profile)) {
                    boolean c71 = PROFILE_CINEMA71.equals(profile);
                    if (centerHz <= 120) targetMb = Math.round((c71 ? 220 : 160) * routeScale);
                    else if (centerHz <= 400) targetMb = -40;
                    else if (centerHz <= 2500) targetMb = Math.round((c71 ? 120 : 100) * routeScale) + midDelta;
                    else targetMb = Math.round((c71 ? 200 : 160) * routeScale) + trebleDelta;
                } else if (PROFILE_MUSIC.equals(profile)) {
                    if (centerHz <= 120) targetMb = Math.round(180 * routeScale);
                    else if (centerHz <= 500) targetMb = -60;
                    else if (centerHz <= 2500) targetMb = 60 + (midDelta / 2);
                    else targetMb = Math.round(200 * routeScale) + trebleDelta;
                } else if (PROFILE_VOICE.equals(profile)) {
                    if (centerHz <= 150) targetMb = -260;
                    else if (centerHz <= 600) targetMb = 60;
                    else if (centerHz <= 4000) targetMb = 280 + midDelta;
                    else targetMb = 100 + (trebleDelta / 2);
                } else {
                    if (centerHz <= 120) targetMb = Math.round(140 * routeScale);
                    else if (centerHz <= 1000) targetMb = 40 + (midDelta / 2);
                    else targetMb = Math.round(160 * routeScale) + trebleDelta;
                }
                targetMb += getRoute5BandVoicingMb(routeProfile, centerHz);
                targetMb += Math.round(getEngineBandDeltaDb(centerHz) * 65f * routeScale);
            }
            if (atmos71) {
                if (centerHz <= 180) targetMb += lfeDelta;
                else if (centerHz >= 450 && centerHz <= 3500) targetMb += centerDelta;
                else if (centerHz > 3500) targetMb += surroundAirDelta;
            }
            if (night) {
                if (centerHz <= 150) targetMb -= 220;
                else if (centerHz >= 600 && centerHz <= 3500) targetMb += 140;
            }
            targets[b] = targetMb;
            if (targetMb > peakMb) peakMb = targetMb;
        }
        // Negative headroom shift prevents clipping regardless of profile/engine/slider stacking!
        int headroomShift = peakMb > 220 ? (peakMb - 220) : 0;
        for (short b = 0; b < bands; b++) {
            short clamped = (short) Math.max(min, Math.min(max, targets[b] - headroomShift));
            eq.setBandLevel(b, clamped);
        }
    }

    public synchronized void releaseEffects() {
        if (virtualizer != null) { try { virtualizer.release(); } catch (Throwable ignored) {} virtualizer = null; }
        if (equalizer != null) { try { equalizer.release(); } catch (Throwable ignored) {} equalizer = null; }
        if (bassBoost != null) { try { bassBoost.release(); } catch (Throwable ignored) {} bassBoost = null; }
        if (loudnessEnhancer != null) { try { loudnessEnhancer.release(); } catch (Throwable ignored) {} loudnessEnhancer = null; }
        if (presetReverb != null) { try { presetReverb.release(); } catch (Throwable ignored) {} presetReverb = null; }
        if (dynamicsProcessing != null) { try { dynamicsProcessing.release(); } catch (Throwable ignored) {} dynamicsProcessing = null; }
        currentSessionId = 0;
    }

    /** Returns a diagnostic key if the OS/device is silencing media playback, else null. */
    @SuppressWarnings("deprecation")
    public static String diagnoseAudioOutputBlock(Context ctx) {
        if (ctx == null) return null;
        try {
            android.app.AppOpsManager aom =
                    (android.app.AppOpsManager) ctx.getSystemService(Context.APP_OPS_SERVICE);
            if (aom != null) {
                int uid = android.os.Process.myUid();
                String pkg = ctx.getPackageName();
                int mode = (Build.VERSION.SDK_INT >= 29)
                        ? aom.unsafeCheckOpNoThrow("android:play_audio", uid, pkg)
                        : aom.checkOpNoThrow("android:play_audio", uid, pkg);
                if (mode != android.app.AppOpsManager.MODE_ALLOWED) {
                    return "APPOPS_PLAY_AUDIO_BLOCKED";
                }
            }
        } catch (Throwable ignored) {}
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                int vol = am.getStreamVolume(AudioManager.STREAM_MUSIC);
                boolean muted = (Build.VERSION.SDK_INT >= 23) && am.isStreamMute(AudioManager.STREAM_MUSIC);
                if (vol <= 0 || muted) {
                    return "STREAM_MUSIC_MUTED";
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    public static boolean openSystemDolbyEq(Activity activity, int audioSessionId) {
        Intent[] candidates = new Intent[] {
                new Intent("miui.intent.action.DOLBY_GEQ_SETTING"),
                buildControlPanelIntent(activity, audioSessionId),
                new Intent("miui.intent.action.HEADSET_SETTINGS")
        };
        for (Intent intent : candidates) {
            try {
                if (intent.resolveActivity(activity.getPackageManager()) != null) {
                    if (AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL.equals(intent.getAction())) {
                        activity.startActivityForResult(intent, 1001);
                    } else {
                        activity.startActivity(intent);
                    }
                    return true;
                }
            } catch (Throwable ignored) {}
        }
        return false;
    }

    private static Intent buildControlPanelIntent(Activity activity, int audioSessionId) {
        Intent i = new Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL);
        i.putExtra(AudioEffect.EXTRA_PACKAGE_NAME, activity.getPackageName());
        i.putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MOVIE);
        if (audioSessionId > 0) i.putExtra(AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId);
        return i;
    }
}
