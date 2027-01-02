package com.buddyapps.iplay;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.app.RemoteAction;
import android.content.BroadcastReceiver;
import android.content.ContentValues;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.SystemClock;
import android.view.OrientationEventListener;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Insets;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SurfaceTexture;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.graphics.drawable.LayerDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ImageSpan;
import android.util.Rational;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.HapticFeedbackConstants;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Fullscreen Video & Music player with Auto-Rotation, Audio Track switcher,
 * Subtitle switcher, Dolby Atmos Studio overlay, Resume Playback, Shuffle/Repeat,
 * Speed/Aspect controls, and Brightness/Volume gestures.
 */
public class PlayerActivity extends Activity implements TextureView.SurfaceTextureListener {
    public static final String EXTRA_VIDEO_URIS = "video_uris";
    public static final String EXTRA_VIDEO_TITLES = "video_titles";
    public static final String EXTRA_VIDEO_ARTISTS = "video_artists";
    public static final String EXTRA_IS_AUDIO_FLAGS = "is_audio_flags";
    public static final String EXTRA_START_INDEX = "start_index";
    public static final String EXTRA_RECONNECT_SERVICE = "reconnect_service";
    private static final int REQ_NOTIF_PERM = 4401;
    private static final int REQ_PICK_SUB = 4402;
    private static final int REQ_PICK_LRC = 4403;
    private static final int REQ_PICK_COVER = 4404;
    private EditTagsDialogHelper.EditSession activeEditTagsSession;
    private boolean pendingNewIntentPlay = false;
    private static final String ACTION_PIP_CONTROL = "com.buddyapps.iplay.PIP_CONTROL";
    private static final String EXTRA_PIP_CMD = "pip_cmd";
    private static final int PIP_CMD_TOGGLE = 1;
    private static final int PIP_CMD_PREV = 2;
    private static final int PIP_CMD_NEXT = 3;

    private static final int ASPECT_FIT = 0;
    private static final int ASPECT_FULL_STRETCH = 1;
    private static final int ASPECT_16_9 = 2;
    private static final int ASPECT_4_3 = 3;
    private static final int ASPECT_CROP_FILL = 4;
    private static final String[] ASPECT_LABELS = {"Fit", "Stretch", "16:9", "4:3", "Fill Screen"};
    private static final float[] SPEEDS = {0.25f, 0.5f, 0.75f, 0.85f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f};

    private FrameLayout rootLayout;
    private TextureView videoTextureView;
    private Surface videoSurface;
    private boolean surfaceReady = false;
    private final Paint enhancePaint = new Paint();

    private FrameLayout musicCardView;
    private FrameLayout musicStageFrame;
    private HorizontalScrollView musicProScroll;
    private FrameLayout musicCenterArtCard;
    private ImageView musicCenterFallbackIv;
    private ImageView musicCenterArtIv;
    private ImageView musicFallbackArtIv;
    private ImageView musicArtIv;
    private TextView musicTitleTv;
    private TextView musicArtistTv;
    private TextView musicQueuePositionTv;
    private TextView musicOutputBadgeTv;
    private TextView musicFavBtn;
    private TextView topFavBtn;
    private TextView decoderChipTv;
    private TextView qualityChipTv;
    private TextView quickQualityChipTv;
    private TextView quickChannelsChipTv;
    private TextView quickIptvFavChipTv;
    private TextView quickIptvReconnectChipTv;
    private TextView quickIntroSkipChipTv;
    private TextView quickVoiceChipTv;
    private TextView quickStatsChipTv;
    private TextView autoBrightChipTv;
    private TextView quickVolBoostChipTv;
    private static java.lang.ref.WeakReference<PlayerActivity> sPipActivityRef;

    public static void dismissPipIfActive() {
        PlayerActivity act = sPipActivityRef != null ? sPipActivityRef.get() : null;
        if (act != null && !act.isFinishing() && !act.isDestroyed()) {
            try {
                if (Build.VERSION.SDK_INT >= 26 && act.isInPictureInPictureMode()) {
                    act.finish();
                }
            } catch (Throwable ignored) {}
        }
        sPipActivityRef = null;
    }
    private int selectedQualityHeight = 0;
    private int backupTriedForIndex = -1;
    private final List<UniversalPlayer.StreamVariant> currentStreamVariants = new ArrayList<>();
    private boolean variantsFetchInFlight = false;
    private Runnable pendingVariantAction = null;
    private TextView musicCodecPillTv;
    private TextView musicRadioRecordBtn;
    private TextView castTopBtn;
    private CastManager castManager;
    private final RadioRecorder.Listener radioRecorderListener = new RadioRecorder.Listener() {
        @Override public void onProgress(final long elapsedMs, final long bytes) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (isFinishing() || isDestroyed() || musicRadioRecordBtn == null) return;
                    long sec = elapsedMs / 1000L;
                    String kb = (bytes >= 1048576L)
                            ? String.format(Locale.US, "%.1fMB", bytes / 1048576.0)
                            : (bytes / 1024L) + "KB";
                    musicRadioRecordBtn.setText(String.format(Locale.US, "⏹ REC %d:%02d • %s",
                            sec / 60, sec % 60, kb));
                    musicRadioRecordBtn.setTextColor(Color.WHITE);
                }
            });
        }

        @Override public void onStopped(final boolean saved, final String fileName, final String error) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (isFinishing() || isDestroyed()) return;
                    syncRadioRecordButtonState();
                    if (saved) {
                        String prefix = (error != null && !error.isEmpty())
                                ? (error + " — saved to Music/iPlay Radio/")
                                : "Saved to Music/iPlay Radio/";
                        Toast.makeText(PlayerActivity.this,
                                prefix + fileName, Toast.LENGTH_LONG).show();
                    } else if (error != null && !error.isEmpty()) {
                        Toast.makeText(PlayerActivity.this,
                                "Recording not saved: " + error, Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }
    };
    private HorizontalScrollView videoQuickBar;
    private LinearLayout quickToolsPopover;
    private View quickToolsBackdrop;
    private TextView quickToolsTriggerBtn;
    private boolean quickToolsOpen = false;
    private boolean overflowMenuOpen = false;
    private FrameLayout coverFlowContainer;
    private FrameLayout cfLeftCard;
    private FrameLayout cfRightCard;
    private FrameLayout cfCenterCard;
    private ImageView cfLeftIv;
    private ImageView cfRightIv;
    private ImageView cfCenterIv;
    private ImageView cfCenterReflectionIv;
    private Bitmap cfCurrentArtBmp = null;
    private int cfTouchSlop = 18;
    private Bitmap lastBlurredSrc = null;
    private Bitmap lastBlurredBmp = null;
    private LinearLayout topBarTitleBox;
    private View topBarMusicSpacer;
    private View musicBottomScrim;
    private int musicAdaptiveDarkColor = Color.parseColor("#18100C");
    private int musicAdaptiveAccentColor = Color.parseColor("#38BDF8");
    private View musicArtFrameBorder;
    private String musicResolvedCodecLabel = "Audio • HD";
    private String lastProbedAudioUri = "";
    private TextView musicLyricsQuickBtn;
    private TextView musicFxStudioBtn;
    private TextView mPrevBtn;
    private TextView mNextBtn;
    private View musicShuffleDot;
    private View musicFxActiveDot;
    private View musicRepeatDot;
    private FrameLayout blackoutOverlay;
    private TextView blackoutHintTv;
    private boolean isBlackoutMode = false;
    private boolean musicShowRemaining = true;
    private boolean showRemainingTime = false;
    private boolean swipingHorizontal = false;
    private int swipeSeekTargetMs = 0;
    private int swipingVolBoostPct = 100;
    private float vinylAngle = 0f;
    private boolean spatial8dEnabled = false;
    private float spatial8dPhase = 0f;
    private TextView spatial8dBtn;
    private TextView music3dBtn;
    private TextView musicBgPlayBtn;
    private TextView musicAtmosChipTv;
    private TextView musicUpNextTv;
    private PlaylistStore playlistStore;
    private final View[] eqVisBars = new View[5];
    private float eqPulsePhase = 0f;
    private boolean requestedNotifPerm = false;
    private boolean noisyRegistered = false;
    private boolean deviceCbRegistered = false;

    private UniversalPlayer mediaPlayer;
    private DolbyAudioEngine atmosEngine;
    private SettingsStore settings;

    private final ArrayList<String> queueUris = new ArrayList<>();
    private final ArrayList<String> queueTitles = new ArrayList<>();
    private final ArrayList<String> queueArtists = new ArrayList<>();
    private final ArrayList<Boolean> queueIsAudio = new ArrayList<>();
    private final ArrayList<Long> queueAlbumIds = new ArrayList<>();
    private final ArrayList<String> queueArtUrls = new ArrayList<>();
    private int currentIndex = 0;

    private boolean isPrepared = false;
    private boolean isSeeking = false;
    private boolean controlsVisible = true;
    private boolean isScreenLocked = false;
    private int aspectMode = ASPECT_FIT;
    private int speedIndex = 4; // 1.0x
    private float currentPitch = 1.0f;
    private int videoWidth = 16;
    private int videoHeight = 9;
    private int manualRotateState = 0; // 0=from settings/auto, 1=landscape, 2=portrait
    private int sleepMinutes = 0;
    private boolean stopAfterCurrentTrack = false;
    private int abLoopStartMs = -1;
    private int abLoopEndMs = -1;
    private float videoZoom = 1.0f;
    private boolean videoMirrored = false;
    private boolean hold2xActive = false;

    private LinearLayout topBar;
    private LinearLayout bottomBar;
    private LinearLayout centerControls;
    private FrameLayout overlayContainer;
    private TextView titleTv;
    private TextView queueCountTv;
    private TextView clockBatteryTv;
    private TextView atmosBadgeTv;
    private TextView moreTopBtn;
    private TextView queueTopBtn;
    private ImageView musicShareTopBtn;
    private TextView playPauseCenterBtn;
    private TextView musicPlayPauseBtn;
    private TextView rwBtn;
    private TextView ffBtn;
    private TextView currentTimeTv;
    private TextView totalTimeTv;
    private TextView musicCurrentTimeTv;
    private TextView musicTotalTimeTv;
    private MusicWaveSeekBarView musicWaveSeekBar;
    private TextView speedBtn;
    private TextView aspectBtn;
    private TextView enhanceBtn;
    private TextView subBtn;
    private TextView pipBtn;
    private TextView sleepBtn;
    private TextView audioTrackBtn;
    private TextView repeatBtn;
    private TextView shuffleBtn;
    private LinearLayout musicInfoDeck;
    private LinearLayout musicBodyCol;
    private LinearLayout bottomActionRow;
    private MusicVirtualEffectView musicVirtualView;
    private TextView gestureHudTv;
    private SwipeOsdView swipeOsdView;

    private TextView statusTimeTv;
    private TextView statusBatteryTv;
    private LinearLayout statusInfoBar;
    private LinearLayout cornerStatusBar;
    private TextView cornerTimeTv;
    private TextView cornerBatteryTv;
    private final Runnable statusClockRunnable = new Runnable() {
        @Override public void run() {
            updateStatusInfo();
            if (handler != null) handler.postDelayed(this, 30000);
        }
    };
    private OrientationEventListener autoRotateListener;
    private long lastAutoRotateAt = 0L;
    private FrameLayout seekPreviewCard;
    private ImageView seekPreviewIv;
    private TextView seekPreviewTimeTv;
    private TextView unlockBtn;
    private SeekBar seekBar;
    private LinearLayout iptvLoadingBox;
    private TextView iptvLoadingTv;
    private TextView quickSimilarChipTv;
    private TextView iptvSwipeHintTv;
    private long iptvPlayStartMs = 0L;
    private boolean iptvErrorPopupShown = false;
    private List<IptvStore.Channel> cachedIptvCatalog = null;
    private final Runnable iptvTimeoutRunnable = new Runnable() {
        @Override public void run() {
            if (isFinishing() || isDestroyed() || isPrepared || isCurrentAudio()) return;
            if (!isCurrentIptvStream()) return;
            String uri = queueUris.get(currentIndex);
            String title = (currentIndex >= 0 && currentIndex < queueTitles.size()) ? queueTitles.get(currentIndex) : "Channel";
            showIptvErrorSimilarPopup(uri, title, "Stream took too long to respond");
        }
    };

    private final ExecutorService previewExecutor = Executors.newSingleThreadExecutor();
    private final Object previewLock = new Object();
    private MediaMetadataRetriever previewRetriever;
    private String previewRetrieverUri = "";
    private volatile int pendingPreviewMs = -1;
    private final AtomicBoolean previewWorkerRunning = new AtomicBoolean(false);
    private long lastPreviewFetchMs = 0L;
    private int lastFetchedTargetMs = -1;
    private boolean pipReceiverRegistered = false;

    private final BroadcastReceiver pipReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || !ACTION_PIP_CONTROL.equals(intent.getAction())) return;
            int cmd = intent.getIntExtra(EXTRA_PIP_CMD, 0);
            if (cmd == PIP_CMD_TOGGLE) {
                togglePlayPause();
            } else if (cmd == PIP_CMD_PREV) {
                playPrev();
            } else if (cmd == PIP_CMD_NEXT) {
                playNext(true);
            }
        }
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    private final Runnable hideControlsRunnable = new Runnable() {
        @Override
        public void run() {
            if (isCurrentAudio() || overflowMenuOpen || quickToolsOpen
                    || (settings != null && settings.isStickyPlayerControls())) return;
            if (isPrepared && mediaPlayer != null && mediaPlayer.isPlaying()
                    && overlayContainer.getVisibility() != View.VISIBLE) {
                setControlsVisible(false);
            }
        }
    };
    private final Runnable hideHudRunnable = new Runnable() {
        @Override public void run() { gestureHudTv.setVisibility(View.GONE); }
    };
    private final Runnable hideSwipeOsdRunnable = new Runnable() {
        @Override public void run() {
            if (swipeOsdView != null && swipeOsdView.getVisibility() == View.VISIBLE) {
                swipeOsdView.animate().alpha(0f).setDuration(180).withEndAction(new Runnable() {
                    @Override public void run() {
                        if (swipeOsdView != null && swipeOsdView.getAlpha() < 0.05f) {
                            swipeOsdView.setVisibility(View.GONE);
                        }
                    }
                }).start();
            }
        }
    };
    private final Runnable hideUnlockRunnable = new Runnable() {
        @Override public void run() {
            if (unlockBtn != null) unlockBtn.setVisibility(View.GONE);
        }
    };
    private final Runnable eqVisRunnable = new Runnable() {
        @Override
        public void run() {
            if (isFinishing() || isDestroyed()) return;
            try {
                UniversalPlayer mp = activePlayer();
                if (!isForeground || !isCurrentAudio() || !activePrepared() || mp == null) return;
                boolean playing = false;
                try { playing = mp.isPlaying(); } catch (Throwable ignored) {}
                if (!playing) return;
                eqPulsePhase = (eqPulsePhase + 0.28f) % 628.318f;
                if (!isServiceAudioActive() && settings.isSpatial8dEnabled()) {
                    spatial8dPhase = (spatial8dPhase + 0.125f) % 628.318f;
                    float s = 0.5f + 0.5f * (float) Math.sin(spatial8dPhase);
                    float depth = 0.74f + 0.26f * (float) Math.cos(spatial8dPhase);
                    float panL = Math.max(0.02f, Math.min(1.0f, (float) Math.pow(s, 1.45) * depth));
                    float panR = Math.max(0.02f, Math.min(1.0f, (float) Math.pow(1.0f - s, 1.45) * depth));
                    DolbyAudioEngine eng = activeAtmosEngine();
                    if (eng != null) {
                        eng.setSpatial8dMode(true);
                        eng.setSpatialPan(panL, panR);
                        eng.applyPanBalanceOnly(mp);
                    }
                }
                for (int i = 0; i < eqVisBars.length; i++) {
                    View b = eqVisBars[i];
                    if (b != null) {
                        int h = b.getHeight();
                        if (h > 0) b.setPivotY(h);
                        float scale = 0.28f + 0.72f * (0.35f + 0.65f * random.nextFloat());
                        b.setScaleY(scale);
                    }
                }
                if (musicCenterArtCard != null) {
                    if (settings.isMusicVisualizerOverlayEnabled()) {
                        float pulse = 1.0f + 0.015f * (float) Math.sin(eqPulsePhase * 1.4f);
                        musicCenterArtCard.setScaleX(pulse);
                        musicCenterArtCard.setScaleY(pulse);
                    } else {
                        if (musicCenterArtCard.getScaleX() != 1f) musicCenterArtCard.setScaleX(1f);
                        if (musicCenterArtCard.getScaleY() != 1f) musicCenterArtCard.setScaleY(1f);
                    }
                    if (musicCenterArtCard.getRotation() != 0f) {
                        musicCenterArtCard.setRotation(0f);
                    }
                }
                handler.postDelayed(this, 80);
            } catch (Throwable ignored) {}
        }
    };
    private final Runnable sleepStopRunnable = new Runnable() {
        @Override
        public void run() {
            sleepMinutes = 0;
            updateSleepBtnLabel();
            UniversalPlayer mp = activePlayer();
            if (activePrepared() && mp != null) {
                try {
                    if (mp.isPlaying()) {
                        mp.pause();
                        updatePlayPauseLabels();
                        showHud("Sleep Timer: Playback Paused");
                    }
                } catch (Exception ignored) {}
            }
        }
    };
    private final Runnable progressRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isForeground) return;
            if (isPartySyncHostActive()) {
                if (!com.buddyapps.iplay.sync.PartySyncController.get(PlayerActivity.this).player.isPlaying()) return;
                updateProgress();
                updateClockBattery(false);
                handler.postDelayed(this, 500);
                return;
            }
            UniversalPlayer mp = activePlayer();
            if (!activePrepared() || mp == null) return;
            boolean playing = false;
            try { playing = mp.isPlaying(); } catch (Exception ignored) {}
            if (!playing) return;
            updateProgress();
            updateClockBattery(false);
            handler.postDelayed(this, 500);
        }
    };
    private boolean isPartySyncHostActive() {
        return com.buddyapps.iplay.sync.PartySyncController.isSessionActive()
                && com.buddyapps.iplay.sync.PartySyncController.get(this).isHosting()
                && com.buddyapps.iplay.sync.PartySyncController.get(this).player.hasTrack();
    }
    private final com.buddyapps.iplay.sync.PartySyncEngine.Listener partySyncUiListener =
            new com.buddyapps.iplay.sync.PartySyncEngine.Listener() {
                @Override public void onTrackChanged(VideoItem item) {
                    if (isFinishing() || isDestroyed()) return;
                    if (item != null && isCurrentAudio()) {
                        if (musicTitleTv != null && item.title != null && !item.title.isEmpty()) {
                            musicTitleTv.setText(item.title);
                            musicTitleTv.setContentDescription("Song: " + item.title);
                        }
                        if (musicArtistTv != null && item.artist != null && !item.artist.isEmpty()) {
                            musicArtistTv.setText(item.artist);
                            musicArtistTv.setContentDescription("Artist: " + item.artist);
                        }
                    }
                    updatePlayPauseLabels();
                    updateProgress();
                }
                @Override public void onPlayStateChanged(boolean playing) {
                    if (isFinishing() || isDestroyed()) return;
                    updatePlayPauseLabels();
                    updateProgress();
                }
                @Override public void onQueueChanged() {}
                @Override public void onRepeatShuffleChanged() {}
                @Override public void onMicChanged(boolean active) {}
            };
    private final MusicPlaybackService.Listener serviceListener = new MusicPlaybackService.Listener() {
        @Override
        public void onTrackChanged(int index) {
            if (isFinishing() || isDestroyed()) return;
            if (index < 0 || index >= queueUris.size()) {
                syncQueueFromService(MusicPlaybackService.getInstance());
            } else {
                currentIndex = index;
            }
            isPrepared = false;
            refreshHeaderState();
            updateModeVisibility();
        }

        @Override
        public void onPrepared(int durationMs) {
            if (isFinishing() || isDestroyed()) return;
            isPrepared = true;
            if (seekBar != null) seekBar.setMax(durationMs);
            String durStr = VideoItem.formatDuration(durationMs);
            if (totalTimeTv != null) totalTimeTv.setText(durStr);
            if (musicTotalTimeTv != null) {
                musicTotalTimeTv.setText(musicShowRemaining && durationMs > 0 ? ("-" + durStr) : durStr);
            }
            if (musicWaveSeekBar != null) musicWaveSeekBar.setProgress(0, durationMs);
            updateProgress();
            updatePlayPauseLabels();
            refreshHeaderState();
            scheduleSystemAudioBlockCheck();
        }

        @Override
        public void onPlayStateChanged(boolean playing) {
            if (isFinishing() || isDestroyed()) return;
            updatePlayPauseLabels();
            syncRadioRecordButtonState();
        }

        @Override
        public void onMetadataChanged(final String title, final String artist,
                                      final String artUrl, final Bitmap artBitmap) {
            if (isFinishing() || isDestroyed() || !isCurrentAudio()) return;
            if (musicTitleTv != null && title != null && !title.isEmpty()) {
                musicTitleTv.setText(title);
                musicTitleTv.setContentDescription("Song: " + title);
            }
            if (musicArtistTv != null && artist != null && !artist.isEmpty()) {
                musicArtistTv.setText(artist);
                musicArtistTv.setContentDescription("Artist: " + artist);
            }
            if (artBitmap != null && !artBitmap.isRecycled()) {
                if (musicArtIv != null) musicArtIv.setImageBitmap(artBitmap);
                if (musicCenterArtIv != null) musicCenterArtIv.setImageBitmap(artBitmap);
                cfCurrentArtBmp = artBitmap;
                refreshCoverFlowDecks();
                applyAdaptiveMusicBackdrop(artBitmap);
            } else if (artUrl != null && !artUrl.isEmpty() && currentIndex >= 0 && currentIndex < queueUris.size()) {
                VideoItem dummy = new VideoItem();
                dummy.isAudio = true;
                dummy.uriString = queueUris.get(currentIndex);
                dummy.albumId = (currentIndex < queueAlbumIds.size()) ? queueAlbumIds.get(currentIndex) : 0L;
                dummy.artUrl = artUrl;
                ThumbnailLoader.loadFullArt(PlayerActivity.this, dummy, musicArtIv, musicCenterArtIv,
                        new ThumbnailLoader.ArtLoadedCallback() {
                            @Override public void onArtLoaded(Bitmap bitmap) {
                                if (!isFinishing() && !isDestroyed() && isCurrentAudio()) {
                                    cfCurrentArtBmp = bitmap;
                                    refreshCoverFlowDecks();
                                    applyAdaptiveMusicBackdrop(bitmap);
                                }
                            }
                        });
            }
        }

        @Override
        public void onAudioRouteChanged() {
            if (isFinishing() || isDestroyed()) return;
            refreshHeaderState();
        }

        @Override
        public void onSleepTimerExpired() {
            if (isFinishing() || isDestroyed()) return;
            sleepMinutes = 0;
            stopAfterCurrentTrack = false;
            updateSleepBtnLabel();
            showHud("Sleep Timer: Playback Paused");
        }

        @Override
        public void onSwitchToVideo(int index) {
            if (isFinishing() || isDestroyed()) return;
            playAtIndex(index);
        }

        @Override
        public void onServiceStopped() {
            if (isFinishing() || isDestroyed()) return;
            if (isCurrentAudio()) {
                isPrepared = false;
                updatePlayPauseLabels();
            }
        }

        @Override
        public void onError(String message) {
            if (isFinishing() || isDestroyed()) return;
            Toast.makeText(PlayerActivity.this, message, Toast.LENGTH_SHORT).show();
        }
    };

    private boolean isForeground = false;
    private long lastClockBatteryMs = 0L;
    private AudioManager audioManager;
    private SensorManager sensorManager;
    private Sensor lightSensor;
    private boolean lightSensorRegistered;
    private boolean manualBrightnessOverride;
    private float smoothedAmbientLux = -1f;
    private float lastAppliedAutoBrightness = -1f;
    private AudioFocusRequest audioFocusRequest;
    private boolean audioFocusForAudio = false;
    private boolean pausedByAudioFocus = false;
    private boolean systemAudioGuardShown = false;
    private final Runnable audioBlockCheckRunnable = new Runnable() {
        @Override public void run() {
            if (isFinishing() || isDestroyed() || isInPipMode() || systemAudioGuardShown) return;
            UniversalPlayer mp = activePlayer();
            if (!activePrepared() || mp == null) return;
            String issue = DolbyAudioEngine.diagnoseAudioOutputBlock(PlayerActivity.this);
            if ("STREAM_MUSIC_MUTED".equals(issue)) {
                systemAudioGuardShown = true;
                try {
                    new AlertDialog.Builder(PlayerActivity.this)
                            .setTitle("🔇 Media Volume is 0%")
                            .setMessage("Your phone's Media Volume is muted or at 0%. Turn it up to hear audio.")
                            .setPositiveButton("Turn Volume Up", new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface d, int w) {
                                    try {
                                        if (audioManager != null) {
                                            if (Build.VERSION.SDK_INT >= 23) {
                                                audioManager.adjustStreamVolume(
                                                        AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0);
                                            }
                                            int max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                                            int cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
                                            if (cur <= 0 && max > 0) {
                                                audioManager.setStreamVolume(
                                                        AudioManager.STREAM_MUSIC, Math.max(1, Math.round(max * 0.6f)), 0);
                                            }
                                        }
                                    } catch (Throwable ignored) {}
                                }
                            })
                            .setNegativeButton("Dismiss", null)
                            .show();
                } catch (Throwable ignored) {}
            } else if ("APPOPS_PLAY_AUDIO_BLOCKED".equals(issue)) {
                systemAudioGuardShown = true;
                try {
                    new AlertDialog.Builder(PlayerActivity.this)
                            .setTitle("🔇 System Muted iPlay Audio")
                            .setMessage("Android / HyperOS system settings or Sound Assistant has muted iPlay's audio permission. Check Sound Assistant / App Info → Battery (No restrictions) to restore sound.")
                            .setPositiveButton("Sound Settings", new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface d, int w) {
                                    try {
                                        startActivity(new Intent(android.provider.Settings.ACTION_SOUND_SETTINGS));
                                    } catch (Throwable ignored) {}
                                }
                            })
                            .setNeutralButton("App Info", new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface d, int w) {
                                    try {
                                        Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.parse("package:" + getPackageName()));
                                        startActivity(i);
                                    } catch (Throwable ignored) {}
                                }
                            })
                            .setNegativeButton("Close", null)
                            .show();
                } catch (Throwable ignored) {}
            }
        }
    };
    private final AudioManager.OnAudioFocusChangeListener focusListener =
            new AudioManager.OnAudioFocusChangeListener() {
                @Override
                public void onAudioFocusChange(int focusChange) {
                    if (mediaPlayer == null || !isPrepared) return;
                    try {
                        if (focusChange == AudioManager.AUDIOFOCUS_LOSS
                                || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                            if (mediaPlayer.isPlaying()) {
                                pausedByAudioFocus = (focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT);
                                mediaPlayer.pause();
                                updatePlayPauseLabels();
                            }
                        } else if (focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
                            mediaPlayer.setVolume(0.25f, 0.25f);
                        } else if (focusChange == AudioManager.AUDIOFOCUS_GAIN) {
                            atmosEngine.applySpeakerBalance(mediaPlayer);
                            if (pausedByAudioFocus && !mediaPlayer.isPlaying()) {
                                pausedByAudioFocus = false;
                                mediaPlayer.start();
                                updatePlayPauseLabels();
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            };
    private float swipeStartY;
    private float swipeStartX;
    private boolean swipingVertical = false;
    private boolean swipingSimilarTriggered = false;
    private long lastSimilarSheetMs = 0L;
    private int startVolume;
    private float startBrightness;

    private final SensorEventListener ambientLightListener = new SensorEventListener() {
        @Override public void onSensorChanged(SensorEvent event) {
            if (event == null || event.values == null || event.values.length == 0) return;
            float lux = Math.max(0f, event.values[0]);
            smoothedAmbientLux = smoothedAmbientLux < 0f
                    ? lux : smoothedAmbientLux * 0.78f + lux * 0.22f;
            applyAmbientBrightness();
        }

        @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
    };

    private final Runnable routeReattachRunnable = new Runnable() {
        @Override
        public void run() {
            UniversalPlayer mp = activePlayer();
            if (!isServiceAudioActive() && isPrepared && mp != null && atmosEngine != null) {
                atmosEngine.reattachSession();
                atmosEngine.applySpeakerBalance(mp);
            }
            refreshHeaderState();
        }
    };

    private final BroadcastReceiver noisyReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || !AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction())) return;
            if (settings == null || !settings.isPauseOnBluetoothDisconnect()) return;
            if (!isServiceAudioActive() && isPrepared && mediaPlayer != null) {
                try {
                    if (mediaPlayer.isPlaying()) {
                        mediaPlayer.pause();
                        updatePlayPauseLabels();
                        setControlsVisible(true);
                        showHud("🎧 Audio disconnected — Paused");
                    }
                } catch (Throwable ignored) {}
            }
        }
    };

    private final AudioDeviceCallback audioDeviceCallback = new AudioDeviceCallback() {
        @Override
        public void onAudioDevicesAdded(AudioDeviceInfo[] addedDevices) {
            if (containsRouteDevice(addedDevices)) {
                handler.removeCallbacks(routeReattachRunnable);
                handler.postDelayed(routeReattachRunnable, 280);
            }
        }

        @Override
        public void onAudioDevicesRemoved(AudioDeviceInfo[] removedDevices) {
            if (containsRouteDevice(removedDevices)) {
                handler.removeCallbacks(routeReattachRunnable);
                handler.postDelayed(routeReattachRunnable, 280);
            }
        }
    };

    private static boolean containsRouteDevice(AudioDeviceInfo[] devs) {
        if (devs == null) return false;
        for (AudioDeviceInfo d : devs) {
            if (d == null || !d.isSink()) continue;
            int t = d.getType();
            if (t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                    || t == 26
                    || t == 27
                    || t == AudioDeviceInfo.TYPE_HEARING_AID
                    || t == AudioDeviceInfo.TYPE_WIRED_HEADSET
                    || t == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                    || t == AudioDeviceInfo.TYPE_USB_HEADSET) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        settings = new SettingsStore(this);
        AppLang.applyLocale(this);
        playlistStore = new PlaylistStore(this);
        UiHelper.applyTheme(this);
        ThumbnailLoader.setPaused(false);
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        lightSensor = sensorManager != null
                ? sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT) : null;

        autoRotateListener = new OrientationEventListener(this) {
            @Override
            public void onOrientationChanged(int orientation) {
                if (orientation == OrientationEventListener.ORIENTATION_UNKNOWN) return;
                if (isFinishing() || isDestroyed()) return;
                if (isScreenLocked || manualRotateState != 0) return;
                if (isInPipMode() || isCurrentAudio()) return;
                if (settings == null) return;
                String lock = settings.getRotateMode();
                if (SettingsStore.ROTATE_LANDSCAPE.equals(lock) || SettingsStore.ROTATE_PORTRAIT.equals(lock)) return;
                long now = SystemClock.uptimeMillis();
                if (now - lastAutoRotateAt < 1400) return;
                int current = getResources().getConfiguration().orientation;
                boolean wantLandscape = (orientation >= 60 && orientation <= 120) || (orientation >= 240 && orientation <= 300);
                boolean wantPortrait = (orientation >= 345 || orientation <= 15);
                if (wantLandscape && current != Configuration.ORIENTATION_LANDSCAPE) {
                    lastAutoRotateAt = now;
                    setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                } else if (wantPortrait && current != Configuration.ORIENTATION_PORTRAIT) {
                    lastAutoRotateAt = now;
                    setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
                }
            }
        };
        manualBrightnessOverride = !settings.isAutoBrightnessEnabled();
        atmosEngine = new DolbyAudioEngine(this);

        aspectMode = Math.max(0, Math.min(ASPECT_LABELS.length - 1, settings.getDefaultAspect()));
        currentPitch = settings.getAudioPitch();
        float defSpeed = settings.getDefaultSpeed();
        for (int i = 0; i < SPEEDS.length; i++) {
            if (Math.abs(SPEEDS[i] - defSpeed) < 0.05f) {
                speedIndex = i;
                break;
            }
        }

        boolean reconnected = parseIntent(getIntent());
        if (queueUris.isEmpty()) {
            if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_RECONNECT_SERVICE, false)) {
                Intent hub = new Intent(this, MainActivity.class);
                hub.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(hub);
            } else {
                Toast.makeText(this, "No media provided", Toast.LENGTH_SHORT).show();
            }
            finish();
            return;
        }

        buildUi();
        applyConfiguredOrientation();
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(pipReceiver, new IntentFilter(ACTION_PIP_CONTROL), Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(pipReceiver, new IntentFilter(ACTION_PIP_CONTROL));
        }
        pipReceiverRegistered = true;

        try {
            IntentFilter noisyFilter = new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(noisyReceiver, noisyFilter, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(noisyReceiver, noisyFilter);
            }
            noisyRegistered = true;
        } catch (Throwable ignored) {}
        if (audioManager != null) {
            try {
                audioManager.registerAudioDeviceCallback(audioDeviceCallback, handler);
                deviceCbRegistered = true;
            } catch (Throwable ignored) {}
        }

        updateClockBattery(true);
        scheduleHideControls();
        if (reconnected) {
            MusicPlaybackService.setListener(serviceListener);
            syncFromServiceUi();
        } else if (isCurrentAudio() && mediaPlayer == null) {
            playAtIndex(currentIndex);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        UiHelper.applyTheme(this);
        ThumbnailLoader.setPaused(false);
        isForeground = true;
        registerAmbientLightListener();
        if (autoRotateListener != null && autoRotateListener.canDetectOrientation()) {
            try { autoRotateListener.enable(); } catch (Throwable ignored) {}
        }
        updateStatusInfo();
        handler.removeCallbacks(statusClockRunnable);
        handler.postDelayed(statusClockRunnable, 30000);
        if (isCurrentAudio()) {
            MusicPlaybackService.setListener(serviceListener);
            com.buddyapps.iplay.sync.PartySyncController.get(this).player.addListener(partySyncUiListener);
            if (pendingNewIntentPlay) {
                pendingNewIntentPlay = false;
            } else if (isPartySyncHostActive()) {
                VideoItem curItem = com.buddyapps.iplay.sync.PartySyncController.get(this).player.getCurrentSong();
                if (curItem != null) partySyncUiListener.onTrackChanged(curItem);
            } else if (MusicPlaybackService.getInstance() != null && MusicPlaybackService.getInstance().hasQueue()) {
                syncFromServiceUi();
            }
        } else {
            pendingNewIntentPlay = false;
        }
        refreshHeaderState();
        updateModeVisibility();
        applyConfiguredOrientation();
        updateAudioOrientationLayout(getResources().getConfiguration());
        updateQuickBarTopPosition(getResources().getConfiguration());
        applyVideoEnhanceFilter();
        updateClockBattery(true);
        syncSoundLabLive(true);
        UniversalPlayer mp = activePlayer();
        if (activePrepared() && mp != null) {
            try {
                DolbyAudioEngine eng = activeAtmosEngine();
                int sid = mp.getAudioSessionId();
                if (sid > 0) eng.attachToSession(sid);
                eng.applySpeakerBalance(mp);
            } catch (Exception ignored) {}
        }
        if (!isCurrentAudio() && activePrepared() && mp != null && mp.isPlaying() && !isInPipMode()) {
            applyAmbientBrightness();
        }
        syncMusicVirtualView();
        updatePlayPauseLabels();
        updateVolBoostChipLabel();
        if (!isInPipMode() && sPipActivityRef != null && sPipActivityRef.get() == this) {
            sPipActivityRef = null;
        }
    }

    private void registerAmbientLightListener() {
        if (lightSensorRegistered || lightSensor == null || sensorManager == null) return;
        lightSensorRegistered = sensorManager.registerListener(
                ambientLightListener, lightSensor, SensorManager.SENSOR_DELAY_NORMAL);
    }

    private void unregisterAmbientLightListener() {
        if (!lightSensorRegistered || sensorManager == null) return;
        sensorManager.unregisterListener(ambientLightListener, lightSensor);
        lightSensorRegistered = false;
    }

    private void applyAmbientBrightness() {
        if (!isForeground || manualBrightnessOverride || isCurrentAudio()) return;
        if (settings != null && !settings.isAutoBrightnessEnabled()) return;
        UniversalPlayer player = activePlayer();
        if (!activePrepared() || player == null || !player.isPlaying()) return;
        if (smoothedAmbientLux < 0f) {
            // Sensor not ready yet; keep listener active and wait for first lux sample.
            updateAutoBrightnessUi();
            return;
        }

        float normalizedLux = (float) (Math.log10(smoothedAmbientLux + 1f) / 4.3f);
        float brightness = Math.max(0.06f, Math.min(1f, 0.08f + normalizedLux * 0.92f));
        if (lastAppliedAutoBrightness >= 0f
                && Math.abs(brightness - lastAppliedAutoBrightness) < 0.025f) return;

        WindowManager.LayoutParams params = getWindow().getAttributes();
        params.screenBrightness = brightness;
        getWindow().setAttributes(params);
        lastAppliedAutoBrightness = brightness;
        if (swipeOsdView != null) {
            swipeOsdView.setAutoBrightness(true);
            swipeOsdView.setState(true, brightness, Math.round(brightness * 100f));
        }
    }

    private float getCurrentWindowBrightness() {
        float brightness = getWindow().getAttributes().screenBrightness;
        if (brightness >= 0f) return brightness;
        return Math.max(0.06f, Math.min(1f,
                Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128)
                        / 255f));
    }

    private void toggleAutoBrightness() {
        manualBrightnessOverride = !manualBrightnessOverride;
        if (!manualBrightnessOverride && settings != null) {
            settings.setAutoBrightnessEnabled(true);
        }
        if (manualBrightnessOverride) {
            lastAppliedAutoBrightness = getCurrentWindowBrightness();
            if (smoothedAmbientLux < 0f) {
                WindowManager.LayoutParams params = getWindow().getAttributes();
                params.screenBrightness = lastAppliedAutoBrightness;
                getWindow().setAttributes(params);
            }
            showHud("Auto brightness paused · swipe to adjust");
        } else {
            lastAppliedAutoBrightness = -1f;
            applyAmbientBrightness();
            showHud(lightSensor == null
                    ? "Auto brightness uses device setting"
                    : "Auto brightness resumed");
        }
        if (swipeOsdView != null) {
            swipeOsdView.setAutoBrightness(!manualBrightnessOverride);
        }
        updateAutoBrightnessUi();
    }

    private void updateAutoBrightnessUi() {
        if (autoBrightChipTv != null) {
            boolean auto = !manualBrightnessOverride;
            boolean iconOnly = isIconOnlyUi();
            autoBrightChipTv.setText(iconOnly ? "☼" : (auto ? "☀ Auto" : "☀ Manual"));
            autoBrightChipTv.setContentDescription(auto ? "Auto brightness ON" : "Manual brightness");
            autoBrightChipTv.setBackground(UiHelper.borderedRectPx(
                    this, UiHelper.withAlpha(auto ? Color.parseColor("#10B981") : UiHelper.TEXT_SECONDARY, 90),
                    UiHelper.withAlpha(auto ? Color.parseColor("#6EE7B7") : Color.WHITE, 110), 1, iconOnly ? 17 : 11));
            autoBrightChipTv.setAlpha(auto ? 1f : 0.82f);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.getBooleanExtra(EXTRA_RECONNECT_SERVICE, false)
                && MusicPlaybackService.getInstance() != null
                && MusicPlaybackService.getInstance().hasQueue()) {
            parseIntent(intent);
            MusicPlaybackService.setListener(serviceListener);
            syncFromServiceUi();
            return;
        }
        saveCurrentPosition();
        pendingNewIntentPlay = true;
        parseIntent(intent);
        if (!queueUris.isEmpty()) {
            playAtIndex(currentIndex);
        } else {
            pendingNewIntentPlay = false;
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateAudioOrientationLayout(newConfig);
        updateQuickBarTopPosition(newConfig);
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                updateSurfaceSize();
                if (isInPipMode()) hideAllUiForPip();
            }
        }, 120);
    }

    private void updateAudioOrientationLayout(Configuration cfg) {
        if (musicBodyCol == null || musicStageFrame == null || musicInfoDeck == null) return;
        boolean land = cfg != null && cfg.orientation == Configuration.ORIENTATION_LANDSCAPE;
        int topSafe = Math.max(UiHelper.dp(this, land ? 48 : 56), statusBarHeightCompat());
        boolean blurredOn = settings == null || settings.isBlurredAudioBackdropEnabled();
        if (isCurrentAudio() && land) {
            musicBodyCol.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 0.44f);
            stLp.topMargin = topSafe + UiHelper.dp(this, 8);
            stLp.bottomMargin = UiHelper.dp(this, 16);
            stLp.leftMargin = UiHelper.dp(this, 16);
            stLp.rightMargin = UiHelper.dp(this, 8);
            musicStageFrame.setVisibility(View.VISIBLE);
            musicStageFrame.setBackgroundColor(Color.TRANSPARENT);
            musicStageFrame.setLayoutParams(stLp);

            LinearLayout.LayoutParams dkLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 0.56f);
            dkLp.topMargin = topSafe + UiHelper.dp(this, 6);
            dkLp.bottomMargin = UiHelper.dp(this, 14);
            dkLp.rightMargin = UiHelper.dp(this, 14);
            dkLp.leftMargin = UiHelper.dp(this, 4);
            musicInfoDeck.setLayoutParams(dkLp);
            musicInfoDeck.setGravity(Gravity.CENTER_VERTICAL);
            musicInfoDeck.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 10),
                    UiHelper.dp(this, 16), UiHelper.dp(this, 12));
            musicInfoDeck.setBackground(UiHelper.borderedRectPx(
                    this,
                    blurredOn ? UiHelper.withAlpha(musicAdaptiveDarkColor, 175) : musicAdaptiveDarkColor,
                    UiHelper.withAlpha(musicAdaptiveAccentColor, 72), 1, 24));
            if (musicBottomScrim != null) musicBottomScrim.setVisibility(View.GONE);
            if (musicTitleTv != null) {
                musicTitleTv.setMaxLines(1);
                musicTitleTv.setTextSize(20f);
            }
        } else {
            musicBodyCol.setOrientation(LinearLayout.VERTICAL);
            musicStageFrame.setVisibility(View.VISIBLE);
            musicStageFrame.setBackgroundColor(Color.TRANSPARENT);
            LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
            stLp.topMargin = topSafe + UiHelper.dp(this, 6);
            stLp.bottomMargin = UiHelper.dp(this, 10);
            stLp.leftMargin = UiHelper.dp(this, 22);
            stLp.rightMargin = UiHelper.dp(this, 22);
            musicStageFrame.setLayoutParams(stLp);

            LinearLayout.LayoutParams dkLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dkLp.leftMargin = UiHelper.dp(this, 12);
            dkLp.rightMargin = UiHelper.dp(this, 12);
            dkLp.bottomMargin = UiHelper.dp(this, 14);
            musicInfoDeck.setLayoutParams(dkLp);
            musicInfoDeck.setGravity(Gravity.NO_GRAVITY);
            musicInfoDeck.setPadding(UiHelper.dp(this, 18), UiHelper.dp(this, 16),
                    UiHelper.dp(this, 18), UiHelper.dp(this, 16));
            musicInfoDeck.setBackground(UiHelper.borderedRectPx(
                    this,
                    blurredOn ? UiHelper.withAlpha(musicAdaptiveDarkColor, 186) : musicAdaptiveDarkColor,
                    UiHelper.withAlpha(musicAdaptiveAccentColor, 68), 1, 26));
            if (musicBottomScrim != null) musicBottomScrim.setVisibility(View.VISIBLE);
            if (musicTitleTv != null) {
                musicTitleTv.setMaxLines(2);
                musicTitleTv.setTextSize(21f);
            }
        }
        // Keep Play/Pause capsule sculpted & balanced with flanking -10s / +10s gesture buttons
        if (musicPlayPauseBtn != null) {
            LinearLayout.LayoutParams mppLp = new LinearLayout.LayoutParams(
                    UiHelper.dp(this, land ? 112 : 118), UiHelper.dp(this, 52));
            mppLp.leftMargin = UiHelper.dp(this, 8);
            mppLp.rightMargin = UiHelper.dp(this, 8);
            musicPlayPauseBtn.setLayoutParams(mppLp);
        }
    }

    private void updateQuickBarTopPosition(Configuration cfg) {
        boolean land = cfg != null && cfg.orientation == Configuration.ORIENTATION_LANDSCAPE;
        if (quickToolsPopover != null && quickToolsPopover.getLayoutParams() instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams qLp = (FrameLayout.LayoutParams) quickToolsPopover.getLayoutParams();
            qLp.bottomMargin = UiHelper.dp(this, land ? 96 : 118);
            quickToolsPopover.setLayoutParams(qLp);
        }
        if (topBar != null) {
            topBar.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, land ? 8 : 18),
                    UiHelper.dp(this, 8), UiHelper.dp(this, 8));
        }
    }

    private void syncSoundLabLive(boolean allowHotSwap) {
        DolbyAudioEngine eng = activeAtmosEngine();
        if (eng == null) return;
        eng.applyCurrentSettings();
        if (isServiceAudioActive()) {
            MusicPlaybackService svc = MusicPlaybackService.getInstance();
            if (svc != null) {
                svc.refreshDolbyEffects();
                svc.setVolumeBoostPercent(eng.getVolumeBoostPct());
            }
        } else {
            UniversalPlayer ap = activePlayer();
            if (ap != null && activePrepared()) {
                ap.ensureSoundLabDspActive(eng, allowHotSwap);
                eng.applySpeakerBalance(ap);
                ap.setSoftwareVolumePercent(eng.getVolumeBoostPct());
            }
        }
        updateVolBoostChipLabel();
        refreshHeaderState();
    }

    private boolean parseIntent(Intent intent) {
        queueUris.clear();
        queueTitles.clear();
        queueArtists.clear();
        queueIsAudio.clear();
        queueAlbumIds.clear();
        queueArtUrls.clear();
        currentIndex = 0;

        if (intent == null) return false;
        if (intent.getBooleanExtra(EXTRA_RECONNECT_SERVICE, false)
                && MusicPlaybackService.getInstance() != null
                && MusicPlaybackService.getInstance().hasQueue()) {
            MusicPlaybackService svc = MusicPlaybackService.getInstance();
            queueUris.addAll(svc.getQueueUris());
            queueTitles.addAll(svc.getQueueTitles());
            queueArtists.addAll(svc.getQueueArtists());
            queueIsAudio.addAll(svc.getQueueIsAudio());
            queueAlbumIds.addAll(svc.getQueueAlbumIds());
            queueArtUrls.addAll(svc.getQueueArtUrls());
            while (queueArtUrls.size() < queueUris.size()) queueArtUrls.add("");
            currentIndex = Math.max(0, Math.min(queueUris.size() - 1, svc.getCurrentIndex()));
            float svcSpd = svc.getSpeed();
            for (int i = 0; i < SPEEDS.length; i++) {
                if (Math.abs(SPEEDS[i] - svcSpd) < 0.05f) {
                    speedIndex = i;
                    break;
                }
            }
            return true;
        }
        if (intent.getBooleanExtra(EXTRA_RECONNECT_SERVICE, false)) {
            SettingsStore.AudioSessionState savedSt = settings.getSavedAudioSession();
            if (savedSt != null && !savedSt.uris.isEmpty()) {
                queueUris.addAll(savedSt.uris);
                queueTitles.addAll(savedSt.titles);
                queueArtists.addAll(savedSt.artists);
                queueIsAudio.addAll(savedSt.isAudio);
                queueAlbumIds.addAll(savedSt.albumIds);
                queueArtUrls.addAll(savedSt.artUrls);
                while (queueArtUrls.size() < queueUris.size()) queueArtUrls.add("");
                currentIndex = Math.max(0, Math.min(queueUris.size() - 1, savedSt.currentIndex));
                return false;
            }
        }
        if (intent.getBooleanExtra("use_queue_transfer", false)
                && QueueTransfer.uris != null && !QueueTransfer.uris.isEmpty()) {
            queueUris.addAll(QueueTransfer.uris);
            if (QueueTransfer.titles != null) queueTitles.addAll(QueueTransfer.titles);
            if (QueueTransfer.artists != null) queueArtists.addAll(QueueTransfer.artists);
            if (QueueTransfer.isAudioFlags != null) {
                for (boolean b : QueueTransfer.isAudioFlags) queueIsAudio.add(b);
            }
            if (QueueTransfer.albumIds != null) {
                for (long aid : QueueTransfer.albumIds) queueAlbumIds.add(aid);
            }
            if (QueueTransfer.artUrls != null) {
                for (String art : QueueTransfer.artUrls) queueArtUrls.add(art != null ? art : "");
            }
            while (queueTitles.size() < queueUris.size()) queueTitles.add("Media");
            while (queueArtists.size() < queueUris.size()) queueArtists.add("Unknown Artist");
            while (queueIsAudio.size() < queueUris.size()) queueIsAudio.add(false);
            while (queueAlbumIds.size() < queueUris.size()) queueAlbumIds.add(0L);
            while (queueArtUrls.size() < queueUris.size()) queueArtUrls.add("");
            currentIndex = Math.max(0, Math.min(queueUris.size() - 1, QueueTransfer.startIndex));
            QueueTransfer.clear();
            return false;
        }
        ArrayList<String> uris = intent.getStringArrayListExtra(EXTRA_VIDEO_URIS);
        ArrayList<String> titles = intent.getStringArrayListExtra(EXTRA_VIDEO_TITLES);
        ArrayList<String> artists = intent.getStringArrayListExtra(EXTRA_VIDEO_ARTISTS);
        boolean[] audioFlags = intent.getBooleanArrayExtra(EXTRA_IS_AUDIO_FLAGS);

        if (uris != null && !uris.isEmpty()) {
            queueUris.addAll(uris);
            for (int i = 0; i < uris.size(); i++) {
                String u = uris.get(i);
                queueTitles.add((titles != null && i < titles.size()) ? titles.get(i) : Uri.parse(u).getLastPathSegment());
                queueArtists.add((artists != null && i < artists.size()) ? artists.get(i) : "Unknown Artist");
                boolean isAud = (audioFlags != null && i < audioFlags.length)
                        ? audioFlags[i]
                        : u.contains("/audio/");
                queueIsAudio.add(isAud);
            }
            currentIndex = Math.max(0, Math.min(uris.size() - 1,
                    intent.getIntExtra(EXTRA_START_INDEX, 0)));
        } else if (intent.getData() != null) {
            Uri u = intent.getData();
            String mime = intent.getType();
            String resolvedName = resolveOpenableDisplayName(u);
            String probe = (resolvedName != null && !resolvedName.isEmpty()) ? resolvedName : u.toString();
            boolean isAud = (mime != null && mime.startsWith("audio/"))
                    || u.toString().contains("/audio/")
                    || MediaRepository.isKnownAudioExtension(probe);
            queueUris.add(u.toString());
            queueTitles.add((resolvedName != null && !resolvedName.isEmpty()) ? resolvedName : "Media");
            queueArtists.add(isAud ? "Phone Audio" : "Local Video");
            queueIsAudio.add(isAud);
        }
        return false;
    }

    private String resolveOpenableDisplayName(Uri uri) {
        if (uri == null) return "";
        if ("content".equalsIgnoreCase(uri.getScheme())) {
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
        }
        String seg = uri.getLastPathSegment();
        return seg != null ? seg : "";
    }

    private boolean isServiceAudioActive() {
        return isCurrentAudio() && MusicPlaybackService.getInstance() != null;
    }

    private UniversalPlayer activePlayer() {
        MusicPlaybackService svc = isServiceAudioActive() ? MusicPlaybackService.getInstance() : null;
        return svc != null ? svc.getMediaPlayer() : mediaPlayer;
    }

    private boolean activePrepared() {
        MusicPlaybackService svc = isServiceAudioActive() ? MusicPlaybackService.getInstance() : null;
        return svc != null ? svc.isPrepared() : isPrepared;
    }

    private DolbyAudioEngine activeAtmosEngine() {
        MusicPlaybackService svc = isServiceAudioActive() ? MusicPlaybackService.getInstance() : null;
        return svc != null ? svc.getAtmosEngine() : atmosEngine;
    }

    private void syncFromServiceUi() {
        MusicPlaybackService svc = MusicPlaybackService.getInstance();
        if (svc == null || !svc.hasQueue()) return;
        currentIndex = Math.max(0, Math.min(queueUris.size() - 1, svc.getCurrentIndex()));
        isPrepared = svc.isPrepared();
        sleepMinutes = svc.getSleepMinutes();
        updateSleepBtnLabel();
        int dur = svc.getDuration();
        if (seekBar != null && dur > 0) seekBar.setMax(dur);
        String durStr = VideoItem.formatDuration(dur);
        if (totalTimeTv != null) totalTimeTv.setText(durStr);
        if (musicTotalTimeTv != null) musicTotalTimeTv.setText(durStr);
        if (musicWaveSeekBar != null) musicWaveSeekBar.setProgress(svc.getCurrentPosition(), dur);
        if (speedBtn != null) {
            speedBtn.setContentDescription("Playback speed: " + SPEEDS[speedIndex] + "x");
            speedBtn.setText(isIconOnlyUi() ? "" : (SPEEDS[speedIndex] + "x"));
        }
        refreshHeaderState();
        updateModeVisibility();
        updateProgress();
        updatePlayPauseLabels();
    }

    private void requestNotificationPermissionOnce() {
        if (requestedNotifPerm) return;
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestedNotifPerm = true;
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF_PERM);
        }
    }

    private void toggleBackgroundAudio() {
        boolean next = !(settings.isBackgroundAudio() && !settings.isZeroBackgroundBattery());
        settings.setBackgroundAudio(next);
        MusicPlaybackService.syncBackgroundPlaySetting(this);
        if (next) {
            requestNotificationPermissionOnce();
            showHud("🎵 Background Play ON (keeps playing outside app)");
        } else {
            showHud("Background Play OFF");
        }
        refreshHeaderState();
    }

    private boolean isCurrentAudio() {
        return currentIndex >= 0 && currentIndex < queueIsAudio.size() && queueIsAudio.get(currentIndex);
    }

    private void buildUi() {
        rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(Color.BLACK);

        videoTextureView = new TextureView(this);
        videoTextureView.setOpaque(true);
        FrameLayout.LayoutParams svLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER);
        videoTextureView.setLayoutParams(svLp);
        videoTextureView.setSurfaceTextureListener(this);
        rootLayout.addView(videoTextureView);
        applyVideoEnhanceFilter();

        // Touch / gesture overlay (placed BELOW musicCardView so Music controls receive all taps)
        View touchLayer = new View(this);
        touchLayer.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setupTouchGestures(touchLayer);
        rootLayout.addView(touchLayer);

        // Full-Screen Atmospheric Now Playing Music Interface (with Swipe Left/Right to change tracks)
        final boolean amoledMode = UiHelper.isPureBlackAmoled(this);
        final int musicTouchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        musicCardView = new FrameLayout(this) {
            private float downX = 0f;
            private float downY = 0f;
            private float rawDownX = 0f;
            private float rawDownY = 0f;
            private boolean swipingTrack = false;
            private boolean swipingVerticalMusic = false;
            private boolean skipSwipeCheck = false;
            private boolean skipVerticalCheck = false;

            private boolean isInsideView(View child, float rawX, float rawY) {
                if (child == null || child.getVisibility() != View.VISIBLE) return false;
                int[] loc = new int[2];
                child.getLocationOnScreen(loc);
                return rawX >= loc[0] && rawX <= loc[0] + child.getWidth()
                        && rawY >= loc[1] && rawY <= loc[1] + child.getHeight();
            }

            @Override
            public boolean onInterceptTouchEvent(MotionEvent ev) {
                if (!isCurrentAudio()) {
                    return super.onInterceptTouchEvent(ev);
                }
                boolean horizOn = settings.isMusicSwipeTrackEnabled();
                boolean vertOn = settings.isMusicVerticalGesturesEnabled();
                if (!horizOn && !vertOn) {
                    return super.onInterceptTouchEvent(ev);
                }
                int act = ev.getActionMasked();
                if (act == MotionEvent.ACTION_DOWN) {
                    downX = ev.getX();
                    downY = ev.getY();
                    rawDownX = ev.getRawX();
                    rawDownY = ev.getRawY();
                    swipingTrack = false;
                    swipingVerticalMusic = false;
                    boolean inSeek = isInsideView(musicWaveSeekBar, rawDownX, rawDownY);
                    int edgeGuard = UiHelper.dp(PlayerActivity.this, 24);
                    boolean nearSideEdge = rawDownX < edgeGuard || rawDownX > (getWidth() - edgeGuard);
                    skipSwipeCheck = inSeek
                            || isInsideView(musicInfoDeck, rawDownX, rawDownY)
                            || isInsideView(musicProScroll, rawDownX, rawDownY);
                    skipVerticalCheck = inSeek || nearSideEdge
                            || (overlayContainer != null && overlayContainer.getVisibility() == View.VISIBLE);
                } else if (act == MotionEvent.ACTION_MOVE && ev.getPointerCount() == 1) {
                    float dx = ev.getX() - downX;
                    float dy = ev.getY() - downY;
                    if (horizOn && !skipSwipeCheck && !swipingTrack && !swipingVerticalMusic
                            && Math.abs(dx) > musicTouchSlop && Math.abs(dx) > Math.abs(dy) * 1.25f) {
                        swipingTrack = true;
                        return true;
                    }
                    if (vertOn && !skipVerticalCheck && !swipingTrack && !swipingVerticalMusic
                            && Math.abs(dy) > Math.max(musicTouchSlop, UiHelper.dp(PlayerActivity.this, 22))
                            && Math.abs(dy) > Math.abs(dx) * 1.35f) {
                        swipingVerticalMusic = true;
                        return true;
                    }
                } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                    swipingTrack = false;
                    swipingVerticalMusic = false;
                    skipSwipeCheck = false;
                    skipVerticalCheck = false;
                }
                return super.onInterceptTouchEvent(ev);
            }

            @Override
            public boolean onTouchEvent(MotionEvent ev) {
                if (!isCurrentAudio()) {
                    return super.onTouchEvent(ev);
                }
                boolean horizOn = settings.isMusicSwipeTrackEnabled();
                boolean vertOn = settings.isMusicVerticalGesturesEnabled();
                if (!horizOn && !vertOn) {
                    return super.onTouchEvent(ev);
                }
                int act = ev.getActionMasked();
                if (act == MotionEvent.ACTION_MOVE) {
                    float dx = ev.getX() - downX;
                    float dy = ev.getY() - downY;
                    if (horizOn && !skipSwipeCheck && !swipingTrack && !swipingVerticalMusic
                            && Math.abs(dx) > musicTouchSlop && Math.abs(dx) > Math.abs(dy) * 1.25f) {
                        swipingTrack = true;
                    } else if (vertOn && !skipVerticalCheck && !swipingTrack && !swipingVerticalMusic
                            && Math.abs(dy) > Math.max(musicTouchSlop, UiHelper.dp(PlayerActivity.this, 22))
                            && Math.abs(dy) > Math.abs(dx) * 1.35f) {
                        swipingVerticalMusic = true;
                    }
                    if (swipingTrack && musicCenterArtCard != null) {
                        musicCenterArtCard.setTranslationX(dx * 0.42f);
                        float frac = Math.min(1f, Math.abs(dx) / Math.max(1f, getWidth() * 0.65f));
                        musicCenterArtCard.setAlpha(Math.max(0.42f, 1f - frac * 0.55f));
                        float sc = 1f - frac * 0.08f;
                        musicCenterArtCard.setScaleX(sc);
                        musicCenterArtCard.setScaleY(sc);
                        return true;
                    }
                    if (swipingVerticalMusic) {
                        if (dy > 0) {
                            musicCardView.setTranslationY(Math.min(dy * 0.45f, UiHelper.dp(PlayerActivity.this, 110)));
                            musicCardView.setAlpha(Math.max(0.72f, 1f - dy / Math.max(1f, getHeight() * 1.4f)));
                        }
                        return true;
                    }
                } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                    if (swipingVerticalMusic) {
                        float totalDy = ev.getY() - downY;
                        float vThresh = Math.max(UiHelper.dp(PlayerActivity.this, 56), getHeight() * 0.085f);
                        musicCardView.animate().translationY(0f).alpha(1f).setDuration(150).start();
                        if (act == MotionEvent.ACTION_UP) {
                            if (totalDy < -vThresh) {
                                // #58: Swipe UP inside Full Audio Player → open Playback Queue
                                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                                showQueueOverlay();
                            } else if (totalDy > vThresh) {
                                // #58: Swipe DOWN inside Full Audio Player → minimize back to Mini Player / Browser
                                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                                finish();
                                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                            }
                        }
                        swipingVerticalMusic = false;
                        skipVerticalCheck = false;
                        return true;
                    }
                    if (swipingTrack) {
                        float totalDx = ev.getX() - downX;
                        float threshold = Math.max(UiHelper.dp(PlayerActivity.this, 56), getWidth() * 0.16f);
                        if (act == MotionEvent.ACTION_UP && Math.abs(totalDx) >= threshold) {
                            final boolean goNext = totalDx < 0;
                            if (queueUris.size() <= 1) {
                                resetArtCardPosition();
                                showHud("Single track in queue");
                            } else {
                                animateSwipeTrackSwitch(goNext);
                            }
                        } else {
                            resetArtCardPosition();
                        }
                        swipingTrack = false;
                        return true;
                    }
                    skipSwipeCheck = false;
                    skipVerticalCheck = false;
                }
                return super.onTouchEvent(ev);
            }
        };
        musicAdaptiveDarkColor = amoledMode ? Color.BLACK : Color.parseColor("#18100C");
        musicCardView.setBackgroundColor(musicAdaptiveDarkColor);
        musicCardView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        musicCardView.setVisibility(View.GONE);

        // Ambient blurred fallback layer behind stage (low opacity blend)
        musicFallbackArtIv = new ImageView(this);
        musicFallbackArtIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        musicFallbackArtIv.setAlpha(amoledMode ? 0.14f : 0.24f);
        musicFallbackArtIv.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        String coverAssetPath = SettingsStore.STUDIO_COVERS[settings.getStudioCoverIndex()];
        Bitmap coverArt = loadAssetBitmap(coverAssetPath, 2);
        if (coverArt != null) {
            musicFallbackArtIv.setImageBitmap(coverArt);
        }
        musicCardView.addView(musicFallbackArtIv);

        musicArtIv = new ImageView(this);
        musicArtIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        musicArtIv.setAlpha(amoledMode ? 0.12f : 0.22f);
        musicArtIv.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        musicCardView.addView(musicArtIv);

        // Full-Screen Hero Artwork Poster + Sleek Apple/Spotify-Inspired Player Deck
        musicBodyCol = new LinearLayout(this);
        musicBodyCol.setOrientation(LinearLayout.VERTICAL);
        musicBodyCol.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Flexible Top Stage: Floating Framed Album Showcase with crisp rounded glass bezel
        musicStageFrame = new FrameLayout(this);
        musicStageFrame.setBackgroundColor(Color.TRANSPARENT);
        musicStageFrame.setClipChildren(false);
        musicStageFrame.setClipToPadding(false);
        musicStageFrame.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        musicCenterArtCard = new FrameLayout(this) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int w = MeasureSpec.getSize(widthMeasureSpec);
                int h = MeasureSpec.getSize(heightMeasureSpec);
                int wm = MeasureSpec.getMode(widthMeasureSpec);
                int hm = MeasureSpec.getMode(heightMeasureSpec);
                // Issue #64: Keep single-cover hero artwork crisp & balanced (never stretched or
                // aggressively cropped on tall portrait phones) while filling comfortably in landscape.
                if (w > 0 && h > 0 && wm != MeasureSpec.UNSPECIFIED && hm != MeasureSpec.UNSPECIFIED) {
                    int maxSide = Math.min(w, h);
                    int target = Math.round(maxSide * 0.96f);
                    if (h > w * 1.08f) {
                        int cappedH = Math.min(h, Math.max(target, Math.round(w * 1.02f)));
                        super.onMeasure(
                                MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                                MeasureSpec.makeMeasureSpec(cappedH, MeasureSpec.EXACTLY));
                        return;
                    }
                    if (w > h * 1.08f) {
                        int cappedW = Math.min(w, Math.max(target, Math.round(h * 1.02f)));
                        super.onMeasure(
                                MeasureSpec.makeMeasureSpec(cappedW, MeasureSpec.EXACTLY),
                                MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
                        return;
                    }
                }
                super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            }
        };
        FrameLayout.LayoutParams artCardLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER);
        musicCenterArtCard.setLayoutParams(artCardLp);
        musicCenterArtCard.setBackground(UiHelper.roundRectPx(this, Color.parseColor("#0B0E14"), 24));
        musicCenterArtCard.setElevation(UiHelper.dp(this, 4));
        applyRoundedOutline(musicCenterArtCard, UiHelper.dp(this, 24));

        musicCenterFallbackIv = new ImageView(this);
        musicCenterFallbackIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        musicCenterFallbackIv.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (coverArt != null) {
            musicCenterFallbackIv.setImageBitmap(coverArt);
        }
        musicCenterArtCard.addView(musicCenterFallbackIv);

        musicCenterArtIv = new ImageView(this);
        musicCenterArtIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        musicCenterArtIv.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        musicCenterArtCard.addView(musicCenterArtIv);

        // Issue #64: Place bottom fade scrim INSIDE musicCenterArtCard so its bottom corners are
        // strictly clipped to the exact same rounded outline (zero stray square/ghosted corner arcs).
        musicBottomScrim = new View(this);
        FrameLayout.LayoutParams scrimLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 132), Gravity.BOTTOM);
        musicBottomScrim.setLayoutParams(scrimLp);
        int scrimBase = UiHelper.blendColor(musicAdaptiveDarkColor, Color.BLACK, 0.25f);
        GradientDrawable scrimGrad = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{
                        Color.TRANSPARENT,
                        UiHelper.withAlpha(scrimBase, 42),
                        UiHelper.withAlpha(scrimBase, 128)
                });
        float sr = UiHelper.dp(this, 24);
        scrimGrad.setCornerRadii(new float[]{0, 0, 0, 0, sr, sr, sr, sr});
        musicBottomScrim.setBackground(scrimGrad);
        musicCenterArtCard.addView(musicBottomScrim);

        musicCenterArtCard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (!settings.isMusicVisualizerOverlayEnabled()) {
                    settings.setMusicVisualizerOverlayEnabled(true);
                    syncMusicVirtualView();
                    showHud("🌊 Visualizer ON (" + VIS_MODE_NAMES[settings.getMusicVisStyle()] + ")");
                } else {
                    int nextVis = settings.getMusicVisStyle() + 1;
                    if (nextVis >= VIS_MODE_NAMES.length) {
                        settings.setMusicVisStyle(0);
                        settings.setMusicVisualizerOverlayEnabled(false);
                        syncMusicVirtualView();
                        showHud("🖼 Clean Hero Art Mode");
                    } else {
                        cycleMusicVisualizer();
                    }
                }
                refreshHeaderState();
            }
        });
        musicCenterArtCard.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                showCoverQuickActionsMenu();
                return true;
            }
        });
        musicArtFrameBorder = new View(this);
        musicArtFrameBorder.setBackground(UiHelper.borderedRectPx(
                this, Color.TRANSPARENT, Color.argb(68, 255, 255, 255), 1, 24));
        musicCenterArtCard.addView(musicArtFrameBorder, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        musicStageFrame.addView(musicCenterArtCard);

        // #51: Optional 3-Deck CoverFlow Artwork Carousel (rounded corners + center-only floor reflection)
        buildCoverFlowCarousel(coverArt);
        musicStageFrame.addView(coverFlowContainer);

        // Optional 9-mode live visualizer overlay above hero artwork (Issues #61/#64: highest Z-order in both modes)
        musicVirtualView = new MusicVirtualEffectView(this);
        musicVirtualView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        musicVirtualView.setElevation(UiHelper.dp(this, 24));
        musicVirtualView.setVisibility(settings.isMusicVisualizerOverlayEnabled() ? View.VISIBLE : View.GONE);
        musicStageFrame.addView(musicVirtualView);

        // Keep legacy fields harmlessly initialized off-screen if needed or null-safe
        musicOutputBadgeTv = null;
        musicProScroll = null;
        spatial8dBtn = null;
        music3dBtn = null;
        musicBgPlayBtn = null;
        musicAtmosChipTv = null;
        musicUpNextTv = null;
        musicQueuePositionTv = null;

        musicBodyCol.addView(musicStageFrame);

        // Seamless Adaptive Bottom Deck (Title/Artist + Action Circles + Hero Seekbar + Quality + Capsule Controls + Utility Trio)
        musicInfoDeck = new LinearLayout(this);
        musicInfoDeck.setOrientation(LinearLayout.VERTICAL);
        musicInfoDeck.setBackgroundColor(musicAdaptiveDarkColor);
        musicInfoDeck.setPadding(UiHelper.dp(this, 20), UiHelper.dp(this, 6),
                UiHelper.dp(this, 20), UiHelper.dp(this, 24));
        musicInfoDeck.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Tier 1: Bold Track Title & Artist on left, circular Heart & Lyrics buttons on right
        LinearLayout metaRow = new LinearLayout(this);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        metaRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleArtistCol = new LinearLayout(this);
        titleArtistCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tacLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tacLp.rightMargin = UiHelper.dp(this, 10);
        titleArtistCol.setLayoutParams(tacLp);

        musicTitleTv = new TextView(this);
        musicTitleTv.setTextColor(Color.WHITE);
        musicTitleTv.setTextSize(22);
        musicTitleTv.setTypeface(null, Typeface.BOLD);
        musicTitleTv.setGravity(Gravity.START);
        musicTitleTv.setMaxLines(2);
        musicTitleTv.setEllipsize(TextUtils.TruncateAt.END);
        musicTitleTv.setContentDescription("Song title");
        musicTitleTv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        titleArtistCol.addView(musicTitleTv);

        musicArtistTv = new TextView(this);
        musicArtistTv.setTextColor(Color.parseColor("#C2B8B0"));
        musicArtistTv.setTextSize(14.5f);
        musicArtistTv.setGravity(Gravity.START);
        musicArtistTv.setSingleLine(true);
        musicArtistTv.setEllipsize(TextUtils.TruncateAt.END);
        musicArtistTv.setContentDescription("Artist");
        LinearLayout.LayoutParams maLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        maLp.topMargin = UiHelper.dp(this, 3);
        musicArtistTv.setLayoutParams(maLp);
        titleArtistCol.addView(musicArtistTv);
        metaRow.addView(titleArtistCol);

        musicFavBtn = makeHeroActionCircleBtn(GLYPH_HEART, 44, Color.WHITE);
        musicFavBtn.setContentDescription("Add song to favourites");
        musicFavBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                toggleCurrentFavourite();
            }
        });
        attachPressFeedback(musicFavBtn);
        metaRow.addView(musicFavBtn);

        musicLyricsQuickBtn = makeHeroActionCircleBtn(GLYPH_QUOTES, 44, Color.WHITE);
        musicLyricsQuickBtn.setContentDescription("Open lyrics and audio details");
        LinearLayout.LayoutParams lqLp = (LinearLayout.LayoutParams) musicLyricsQuickBtn.getLayoutParams();
        lqLp.leftMargin = UiHelper.dp(this, 10);
        musicLyricsQuickBtn.setLayoutParams(lqLp);
        musicLyricsQuickBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                showLyricsAndCodecDialog();
            }
        });
        attachPressFeedback(musicLyricsQuickBtn);
        metaRow.addView(musicLyricsQuickBtn);
        musicInfoDeck.addView(metaRow);

        // Tier 2: Full-width Hero Capsule SeekBar + Time / Codec Pill / Countdown Row
        musicWaveSeekBar = new MusicWaveSeekBarView(this, new MusicWaveSeekBarView.SeekCb() {
            @Override
            public void onSeekPreview(int posMs) {
                isSeeking = true;
                String posStr = VideoItem.formatDuration(posMs);
                if (musicCurrentTimeTv != null) musicCurrentTimeTv.setText(posStr);
                if (currentTimeTv != null) currentTimeTv.setText(posStr);
                UniversalPlayer mp = activePlayer();
                int dur = (activePrepared() && mp != null) ? Math.max(0, mp.getDuration()) : 0;
                if (musicTotalTimeTv != null && dur > 0) {
                    musicTotalTimeTv.setText(musicShowRemaining
                            ? "-" + VideoItem.formatDuration(Math.max(0, dur - posMs))
                            : VideoItem.formatDuration(dur));
                }
                showHud(posStr + (dur > 0 ? (" / " + VideoItem.formatDuration(dur)) : ""));
            }

            @Override
            public void onSeekCommit(int posMs) {
                isSeeking = false;
                if (isPartySyncHostActive()) {
                    com.buddyapps.iplay.sync.PartySyncController.get(PlayerActivity.this).player.seekTo(posMs);
                } else if (isServiceAudioActive()) {
                    MusicPlaybackService.getInstance().seekTo(posMs);
                } else {
                    UniversalPlayer player = activePlayer();
                    if (player != null) {
                        player.seekTo(posMs);
                        notifyPartySyncFromPlayer(player.isPlaying(), posMs);
                    }
                }
                updateProgress();
            }

            @Override
            public void onSeekCancel() {
                isSeeking = false;
                updateProgress();
            }
        });
        musicWaveSeekBar.setContentDescription("Music playback position");
        musicWaveSeekBar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        LinearLayout.LayoutParams mwLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 32));
        mwLp.topMargin = UiHelper.dp(this, 12);
        musicWaveSeekBar.setLayoutParams(mwLp);
        musicInfoDeck.addView(musicWaveSeekBar);

        LinearLayout timeCodecRow = new LinearLayout(this);
        timeCodecRow.setOrientation(LinearLayout.HORIZONTAL);
        timeCodecRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams tcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tcLp.topMargin = UiHelper.dp(this, 4);
        timeCodecRow.setLayoutParams(tcLp);

        musicCurrentTimeTv = new TextView(this);
        musicCurrentTimeTv.setText("0:00");
        musicCurrentTimeTv.setTextColor(Color.parseColor("#C8C0BA"));
        musicCurrentTimeTv.setTextSize(11.5f);
        musicCurrentTimeTv.setMinWidth(UiHelper.dp(this, 46));
        musicCurrentTimeTv.setGravity(Gravity.START);
        musicCurrentTimeTv.setContentDescription("Elapsed time");
        timeCodecRow.addView(musicCurrentTimeTv);

        View tSpacerL = new View(this);
        tSpacerL.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        timeCodecRow.addView(tSpacerL);

        musicCodecPillTv = new TextView(this);
        musicCodecPillTv.setText("Audio • HD  ›");
        musicCodecPillTv.setTextColor(Color.WHITE);
        musicCodecPillTv.setTextSize(11f);
        musicCodecPillTv.setTypeface(null, Typeface.BOLD);
        musicCodecPillTv.setSingleLine(true);
        musicCodecPillTv.setGravity(Gravity.CENTER);
        musicCodecPillTv.setCompoundDrawablePadding(UiHelper.dp(this, 5));
        musicCodecPillTv.setPadding(UiHelper.dp(this, 11), UiHelper.dp(this, 4),
                UiHelper.dp(this, 11), UiHelper.dp(this, 4));
        musicCodecPillTv.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(36, 255, 255, 255), Color.argb(26, 255, 255, 255), 1, 14));
        Drawable codecGlyph = new PlayerGlyphDrawable(this, GLYPH_AUDIO, 12, Color.WHITE);
        codecGlyph.setBounds(0, 0, codecGlyph.getIntrinsicWidth(), codecGlyph.getIntrinsicHeight());
        musicCodecPillTv.setCompoundDrawables(codecGlyph, null, null, null);
        musicCodecPillTv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                showLyricsAndCodecDialog();
            }
        });
        musicCodecPillTv.setContentDescription("Audio quality and codec details");
        attachPressFeedback(musicCodecPillTv);
        timeCodecRow.addView(musicCodecPillTv);

        musicRadioRecordBtn = new TextView(this);
        musicRadioRecordBtn.setText("⏺ Record");
        musicRadioRecordBtn.setTextColor(Color.parseColor("#FCA5A5"));
        musicRadioRecordBtn.setTextSize(11f);
        musicRadioRecordBtn.setTypeface(null, Typeface.BOLD);
        musicRadioRecordBtn.setSingleLine(true);
        musicRadioRecordBtn.setGravity(Gravity.CENTER);
        musicRadioRecordBtn.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 4),
                UiHelper.dp(this, 10), UiHelper.dp(this, 4));
        musicRadioRecordBtn.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(46, 239, 68, 68), Color.argb(140, 248, 113, 113), 1, 14));
        LinearLayout.LayoutParams recLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        recLp.leftMargin = UiHelper.dp(this, 6);
        musicRadioRecordBtn.setLayoutParams(recLp);
        musicRadioRecordBtn.setVisibility(View.GONE);
        musicRadioRecordBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                toggleRadioRecording();
            }
        });
        attachPressFeedback(musicRadioRecordBtn);
        timeCodecRow.addView(musicRadioRecordBtn);

        View tSpacerR = new View(this);
        tSpacerR.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        timeCodecRow.addView(tSpacerR);

        musicTotalTimeTv = new TextView(this);
        musicTotalTimeTv.setText("-0:00");
        musicTotalTimeTv.setTextColor(Color.parseColor("#C8C0BA"));
        musicTotalTimeTv.setTextSize(11.5f);
        musicTotalTimeTv.setGravity(Gravity.END);
        musicTotalTimeTv.setMinWidth(UiHelper.dp(this, 46));
        musicTotalTimeTv.setContentDescription("Toggle remaining time and total duration");
        musicTotalTimeTv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                musicShowRemaining = !musicShowRemaining;
                updateProgress();
            }
        });
        timeCodecRow.addView(musicTotalTimeTv);
        musicInfoDeck.addView(timeCodecRow);

        // Tier 3: Unique 5-Control Sculpted Gesture Transport Row ([ -10s ] [ ⏮ ] [ ❚❚ Pause ] [ ⏭ ] [ +10s ])
        LinearLayout musicTransportRow = new LinearLayout(this);
        musicTransportRow.setOrientation(LinearLayout.HORIZONTAL);
        musicTransportRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams mtDeckLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mtDeckLp.topMargin = UiHelper.dp(this, 14);
        musicTransportRow.setLayoutParams(mtDeckLp);

        TextView mRewBtn = makeSkipCircleBtn(GLYPH_REW10, "-10s", 42);
        mRewBtn.setContentDescription("Rewind 10 seconds");
        mRewBtn.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(30, 255, 255, 255), Color.argb(44, 255, 255, 255), 1, 21));
        mRewBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                seekBy(-10_000);
            }
        });
        LinearLayout.LayoutParams mrLp = (LinearLayout.LayoutParams) mRewBtn.getLayoutParams();
        mrLp.rightMargin = UiHelper.dp(this, 8);
        mRewBtn.setLayoutParams(mrLp);
        attachPressFeedback(mRewBtn);
        musicTransportRow.addView(mRewBtn);

        mPrevBtn = makeHeroActionCircleBtn(GLYPH_PREV, 48, Color.WHITE);
        mPrevBtn.setContentDescription("Play previous track");
        mPrevBtn.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(38, 255, 255, 255), Color.argb(52, 255, 255, 255), 1, 24));
        mPrevBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                playPrev();
            }
        });
        attachPressFeedback(mPrevBtn);
        musicTransportRow.addView(mPrevBtn);

        musicPlayPauseBtn = new TextView(this);
        musicPlayPauseBtn.setTextColor(Color.WHITE);
        musicPlayPauseBtn.setTextSize(15f);
        musicPlayPauseBtn.setTypeface(null, Typeface.BOLD);
        musicPlayPauseBtn.setGravity(Gravity.CENTER);
        musicPlayPauseBtn.setSingleLine(true);
        GradientDrawable ppGrad = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{UiHelper.withAlpha(musicAdaptiveAccentColor, 200),
                        UiHelper.blendColor(musicAdaptiveAccentColor, Color.parseColor("#6366F1"), 0.5f)});
        ppGrad.setCornerRadius(UiHelper.dp(this, 26));
        ppGrad.setStroke(UiHelper.dp(this, 1), Color.argb(95, 255, 255, 255));
        musicPlayPauseBtn.setBackground(ppGrad);
        musicPlayPauseBtn.setElevation(UiHelper.dp(this, 8));
        LinearLayout.LayoutParams mppLp = new LinearLayout.LayoutParams(
                UiHelper.dp(this, 118), UiHelper.dp(this, 52));
        mppLp.leftMargin = UiHelper.dp(this, 8);
        mppLp.rightMargin = UiHelper.dp(this, 8);
        musicPlayPauseBtn.setLayoutParams(mppLp);
        musicPlayPauseBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                togglePlayPause();
            }
        });
        attachPressFeedback(musicPlayPauseBtn);
        musicPlayPauseBtn.setContentDescription("Play or pause");
        musicTransportRow.addView(musicPlayPauseBtn);

        mNextBtn = makeHeroActionCircleBtn(GLYPH_NEXT, 48, Color.WHITE);
        mNextBtn.setContentDescription("Play next track");
        mNextBtn.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(38, 255, 255, 255), Color.argb(52, 255, 255, 255), 1, 24));
        mNextBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                playNext(true);
            }
        });
        attachPressFeedback(mNextBtn);
        musicTransportRow.addView(mNextBtn);

        TextView mFwdBtn = makeSkipCircleBtn(GLYPH_FWD10, "+10s", 42);
        mFwdBtn.setContentDescription("Forward 10 seconds");
        mFwdBtn.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(30, 255, 255, 255), Color.argb(44, 255, 255, 255), 1, 21));
        mFwdBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                seekBy(10_000);
            }
        });
        LinearLayout.LayoutParams mfLp = (LinearLayout.LayoutParams) mFwdBtn.getLayoutParams();
        mfLp.leftMargin = UiHelper.dp(this, 8);
        mFwdBtn.setLayoutParams(mfLp);
        attachPressFeedback(mFwdBtn);
        musicTransportRow.addView(mFwdBtn);
        musicInfoDeck.addView(musicTransportRow);

        // Tier 4: Bottom Utility Quartet ([ 🔀 ] [ 🎛 ] [ ≡ Queue ] [ 🔁 ])
        LinearLayout bottomUtilityRow = new LinearLayout(this);
        bottomUtilityRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomUtilityRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams buLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        buLp.topMargin = UiHelper.dp(this, 12);
        bottomUtilityRow.setLayoutParams(buLp);

        FrameLayout shufCard = new FrameLayout(this);
        shufCard.setLayoutParams(new LinearLayout.LayoutParams(0, UiHelper.dp(this, 44), 1f));
        shuffleBtn = makeUtilityCardBtn(GLYPH_SHUFFLE);
        shufCard.addView(shuffleBtn, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        musicShuffleDot = makeUtilityDot(UiHelper.AMBER);
        shufCard.addView(musicShuffleDot);
        shufCard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                settings.setShuffle(!settings.isShuffle());
                refreshHeaderState();
                showHud("Shuffle " + (settings.isShuffle() ? "ON" : "OFF"));
            }
        });
        shufCard.setContentDescription("Toggle shuffle");
        shufCard.setFocusable(true);
        attachPressFeedback(shufCard);
        bottomUtilityRow.addView(shufCard);

        FrameLayout fxCard = new FrameLayout(this);
        LinearLayout.LayoutParams fxCardLp = new LinearLayout.LayoutParams(0, UiHelper.dp(this, 44), 1f);
        fxCardLp.leftMargin = UiHelper.dp(this, 8);
        fxCard.setLayoutParams(fxCardLp);
        musicFxStudioBtn = makeUtilityCardBtn(GLYPH_EQ_SLIDERS);
        fxCard.addView(musicFxStudioBtn, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        musicFxActiveDot = makeUtilityDot(Color.parseColor("#E6B89C"));
        fxCard.addView(musicFxActiveDot);
        fxCard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                showMusicStudioControlSheet();
            }
        });
        fxCard.setContentDescription("Open music sound effects and visualizer");
        fxCard.setFocusable(true);
        attachPressFeedback(fxCard);
        bottomUtilityRow.addView(fxCard);

        FrameLayout qCard = new FrameLayout(this);
        LinearLayout.LayoutParams qCardLp = new LinearLayout.LayoutParams(0, UiHelper.dp(this, 44), 1f);
        qCardLp.leftMargin = UiHelper.dp(this, 8);
        qCardLp.rightMargin = UiHelper.dp(this, 8);
        qCard.setLayoutParams(qCardLp);
        TextView qBtn = makeUtilityCardBtn(GLYPH_QUEUE);
        qCard.addView(qBtn, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        qCard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                showQueueOverlay();
            }
        });
        qCard.setContentDescription("Open music playback queue");
        qCard.setFocusable(true);
        attachPressFeedback(qCard);
        bottomUtilityRow.addView(qCard);

        FrameLayout repCard = new FrameLayout(this);
        repCard.setLayoutParams(new LinearLayout.LayoutParams(0, UiHelper.dp(this, 44), 1f));
        repeatBtn = makeUtilityCardBtn(GLYPH_REPEAT);
        repCard.addView(repeatBtn, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        musicRepeatDot = makeUtilityDot(UiHelper.ACCENT);
        repCard.addView(musicRepeatDot);
        repCard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                cycleRepeatMode();
            }
        });
        repCard.setContentDescription("Change repeat mode");
        repCard.setFocusable(true);
        attachPressFeedback(repCard);
        bottomUtilityRow.addView(repCard);

        musicInfoDeck.addView(bottomUtilityRow);

        musicBodyCol.addView(musicInfoDeck);
        musicCardView.addView(musicBodyCol);
        rootLayout.addView(musicCardView);

        // Top Bar with ultra-transparent feathered scrim so video/IPTV shines right through
        topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(62, 0, 0, 0), Color.argb(14, 0, 0, 0), Color.TRANSPARENT}));
        topBar.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 18),
                UiHelper.dp(this, 10), UiHelper.dp(this, 10));
        topBar.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        TextView backBtn = makeTopIconBtn(GLYPH_BACK, Color.WHITE);
        backBtn.setContentDescription("Back");
        backBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        topBar.addView(backBtn);

        LinearLayout titleBox = new LinearLayout(this);
        topBarTitleBox = titleBox;
        titleBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tbLp.leftMargin = UiHelper.dp(this, 10);
        tbLp.rightMargin = UiHelper.dp(this, 8);
        titleBox.setLayoutParams(tbLp);

        titleTv = new TextView(this);
        titleTv.setTextColor(Color.WHITE);
        titleTv.setTextSize(15);
        titleTv.setTypeface(null, Typeface.BOLD);
        titleTv.setSingleLine(true);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        titleBox.addView(titleTv);

        LinearLayout subRow = new LinearLayout(this);
        subRow.setOrientation(LinearLayout.HORIZONTAL);
        subRow.setGravity(Gravity.CENTER_VERTICAL);
        queueCountTv = new TextView(this);
        queueCountTv.setTextColor(Color.parseColor("#B8C4D6"));
        queueCountTv.setTextSize(11);
        queueCountTv.setSingleLine(true);
        subRow.addView(queueCountTv);

        // Keep clockBatteryTv non-null for existing setters, hidden to prevent duplicate time/battery
        clockBatteryTv = new TextView(this);
        clockBatteryTv.setVisibility(View.GONE);
        subRow.addView(clockBatteryTv);
        titleBox.addView(subRow);

        statusInfoBar = new LinearLayout(this);
        statusInfoBar.setOrientation(LinearLayout.HORIZONTAL);
        statusInfoBar.setGravity(Gravity.CENTER_VERTICAL);
        statusInfoBar.setPadding(UiHelper.dp(this, 6), UiHelper.dp(this, 3), UiHelper.dp(this, 6), UiHelper.dp(this, 3));
        statusInfoBar.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(54, 10, 14, 24), Color.argb(62, 255, 255, 255), 1, 10));

        statusTimeTv = new TextView(this);
        statusTimeTv.setTextColor(Color.WHITE);
        statusTimeTv.setTextSize(10.5f);
        statusTimeTv.setTypeface(null, Typeface.BOLD);
        statusTimeTv.setSingleLine(true);
        statusInfoBar.addView(statusTimeTv);

        statusBatteryTv = new TextView(this);
        statusBatteryTv.setTextColor(Color.parseColor("#86EFAC"));
        statusBatteryTv.setTextSize(10f);
        statusBatteryTv.setSingleLine(true);
        statusBatteryTv.setPadding(UiHelper.dp(this, 5), 0, 0, 0);
        statusInfoBar.addView(statusBatteryTv);

        LinearLayout.LayoutParams sibLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sibLp.leftMargin = UiHelper.dp(this, 6);
        statusInfoBar.setLayoutParams(sibLp);
        topBar.addView(statusInfoBar);

        topBar.addView(titleBox);

        topBarMusicSpacer = new View(this);
        topBarMusicSpacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        topBarMusicSpacer.setVisibility(View.GONE);
        topBar.addView(topBarMusicSpacer);

        // #57: Restore quick 1-tap HW/HW+/SW Decoder Switcher & Playback Queue in clean top bar
        decoderChipTv = new TextView(this);
        decoderChipTv.setText("HW");
        decoderChipTv.setTextSize(10.5f);
        decoderChipTv.setTypeface(null, Typeface.BOLD);
        decoderChipTv.setTextColor(Color.WHITE);
        decoderChipTv.setSingleLine(true);
        decoderChipTv.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 5),
                UiHelper.dp(this, 8), UiHelper.dp(this, 5));
        decoderChipTv.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(64, 14, 20, 34), Color.argb(115, 129, 140, 248), 1, 12));
        decoderChipTv.setContentDescription("Switch video decoder (Auto / HW / HW+ / SW)");
        LinearLayout.LayoutParams decLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        decLp.rightMargin = UiHelper.dp(this, 5);
        decoderChipTv.setLayoutParams(decLp);
        decoderChipTv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cycleDecoderMode(); }
        });
        UiHelper.attachTvFocusHighlight(decoderChipTv, 12);
        topBar.addView(decoderChipTv);

        qualityChipTv = new TextView(this);
        qualityChipTv.setText("Auto");
        qualityChipTv.setTextColor(Color.WHITE);
        qualityChipTv.setTextSize(10.5f);
        qualityChipTv.setTypeface(null, Typeface.BOLD);
        qualityChipTv.setSingleLine(true);
        qualityChipTv.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 4),
                UiHelper.dp(this, 8), UiHelper.dp(this, 4));
        qualityChipTv.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(62, 14, 20, 34), Color.argb(115, 56, 189, 248), 1, 12));
        LinearLayout.LayoutParams qcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qcLp.leftMargin = UiHelper.dp(this, 4);
        qualityChipTv.setLayoutParams(qcLp);
        qualityChipTv.setVisibility(View.GONE);
        qualityChipTv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showVideoQualityDialog(); }
        });
        UiHelper.attachTvFocusHighlight(qualityChipTv, 12);
        topBar.addView(qualityChipTv);

        atmosBadgeTv = new TextView(this);
        atmosBadgeTv.setTextSize(10.5f);
        atmosBadgeTv.setTypeface(null, Typeface.BOLD);
        atmosBadgeTv.setSingleLine(true);
        atmosBadgeTv.setPadding(UiHelper.dp(this, 9), UiHelper.dp(this, 5),
                UiHelper.dp(this, 9), UiHelper.dp(this, 5));
        atmosBadgeTv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showAtmosOverlay(); }
        });
        topBar.addView(atmosBadgeTv);

        // Issue #67: Restore and pin Cast button in top corner of both Video Player and Audio Player
        castTopBtn = makeTopIconBtn(GLYPH_CAST, Color.parseColor("#E2E8F0"));
        castTopBtn.setContentDescription("Cast to Smart TV");
        castTopBtn.setVisibility(View.VISIBLE);
        castTopBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showCastDialog(); }
        });
        topBar.addView(castTopBtn);

        pipBtn = makeTopIconBtn(GLYPH_PIP, Color.parseColor("#E2E8F0"));
        pipBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { enterVideoPipMode(); }
        });
        pipBtn.setContentDescription("Enter picture-in-picture");
        topBar.addView(pipBtn);

        queueTopBtn = makeTopIconBtn(GLYPH_QUEUE, Color.parseColor("#34D399"));
        queueTopBtn.setContentDescription("Open playback queue / playlist");
        queueTopBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (isCurrentAudio()) {
                    showSleepTimerDialog();
                } else {
                    showQueueOverlay();
                }
            }
        });
        topBar.addView(queueTopBtn);

        musicShareTopBtn = new ImageView(this);
        musicShareTopBtn.setScaleType(ImageView.ScaleType.CENTER);
        musicShareTopBtn.setContentDescription("Music Share (Sync up to 20 speakers)");
        LinearLayout.LayoutParams msTopLp = new LinearLayout.LayoutParams(
                UiHelper.dp(this, 36), UiHelper.dp(this, 36));
        msTopLp.leftMargin = UiHelper.dp(this, 4);
        musicShareTopBtn.setLayoutParams(msTopLp);
        musicShareTopBtn.setVisibility(View.GONE);
        UiHelper.attachPressScale(musicShareTopBtn);
        musicShareTopBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                List<VideoItem> q = new ArrayList<>();
                for (int i = 0; i < queueUris.size(); i++) {
                    VideoItem vi = new VideoItem();
                    vi.uriString = queueUris.get(i);
                    vi.title = i < queueTitles.size() ? queueTitles.get(i) : "Music";
                    vi.displayName = vi.title;
                    vi.artist = i < queueArtists.size() ? queueArtists.get(i) : "iPlay Music";
                    vi.isAudio = i < queueIsAudio.size() && queueIsAudio.get(i);
                    q.add(vi);
                }
                com.buddyapps.iplay.sync.PartySyncController.seedLibrarySongs(q);
                Intent syncI = new Intent(PlayerActivity.this,
                        com.buddyapps.iplay.sync.PartySyncActivity.class);
                syncI.putExtra(com.buddyapps.iplay.sync.PartySyncController.EXTRA_AUTO_SYNC, true);
                startActivity(syncI);
            }
        });
        topBar.addView(musicShareTopBtn);

        topFavBtn = makeTopIconBtn(GLYPH_STAR_OUTLINE, Color.parseColor("#FBBF24"));
        topFavBtn.setContentDescription("Toggle favourite");
        topFavBtn.setVisibility(View.GONE);
        topFavBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleCurrentFavourite(); }
        });

        sleepBtn = makeTopIconBtn(GLYPH_SLEEP, Color.parseColor("#C084FC"));
        sleepBtn.setContentDescription("Set sleep timer");
        sleepBtn.setVisibility(View.GONE);
        sleepBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showSleepTimerDialog(); }
        });

        moreTopBtn = makeTopIconBtn(GLYPH_MORE, Color.WHITE);
        moreTopBtn.setContentDescription("More player options");
        moreTopBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showPlayerMoreMenu(v); }
        });
        topBar.addView(moreTopBtn);
        rootLayout.addView(topBar);

        // Compact Frosted Quick Tools Ribbon right below TopBar
        videoQuickBar = new HorizontalScrollView(this);
        videoQuickBar.setHorizontalScrollBarEnabled(false);
        FrameLayout.LayoutParams vqbLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP);
        vqbLp.topMargin = UiHelper.dp(this, 56);
        videoQuickBar.setLayoutParams(vqbLp);

        LinearLayout vqRow = new LinearLayout(this);
        vqRow.setOrientation(LinearLayout.HORIZONTAL);
        vqRow.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 2),
                UiHelper.dp(this, 8), UiHelper.dp(this, 2));
        quickQualityChipTv = makeKmpChip("📺 Quality", new View.OnClickListener() {
            @Override public void onClick(View v) { showVideoQualityDialog(); }
        });
        vqRow.addView(quickQualityChipTv);
        quickChannelsChipTv = makeKmpChip("📡 Channels", new View.OnClickListener() {
            @Override public void onClick(View v) { showLiveChannelBrowserDialog(); }
        });
        vqRow.addView(quickChannelsChipTv);
        autoBrightChipTv = makeKmpChip("☀ Auto", new View.OnClickListener() {
            @Override public void onClick(View v) { toggleAutoBrightness(); }
        });
        vqRow.addView(autoBrightChipTv);
        quickVolBoostChipTv = makeKmpChip("🔊 Boost", new View.OnClickListener() {
            @Override public void onClick(View v) { showVolumeBoosterDialog(); }
        });
        vqRow.addView(quickVolBoostChipTv);
        quickIptvFavChipTv = makeKmpChip("☆ Fav", new View.OnClickListener() {
            @Override public void onClick(View v) { toggleCurrentIptvFav(); }
        });
        vqRow.addView(quickIptvFavChipTv);
        quickIptvReconnectChipTv = makeKmpChip("🔄 Reload", new View.OnClickListener() {
            @Override public void onClick(View v) {
                showHud("🔄 Reconnecting stream…");
                playAtIndex(currentIndex);
            }
        });
        vqRow.addView(quickIptvReconnectChipTv);
        quickSimilarChipTv = makeKmpChip("⌃ Similar", new View.OnClickListener() {
            @Override public void onClick(View v) { showSimilarChannelsSheet(); }
        });
        vqRow.addView(quickSimilarChipTv);
        quickIntroSkipChipTv = makeKmpChip("⏭ +85s", new View.OnClickListener() {
            @Override public void onClick(View v) {
                seekBy(85_000);
                showHud("⏭ Skipped Intro (+85s)");
            }
        });
        vqRow.addView(quickIntroSkipChipTv);
        quickVoiceChipTv = makeKmpChip("🎙 Voice", new View.OnClickListener() {
            @Override public void onClick(View v) { toggleVoiceClearPreset(); }
        });
        vqRow.addView(quickVoiceChipTv);
        quickStatsChipTv = makeKmpChip("📊 Stats", new View.OnClickListener() {
            @Override public void onClick(View v) { showVideoMediaStatsDialog(); }
        });
        vqRow.addView(quickStatsChipTv);
        vqRow.addView(makeKmpChip("🔍 Zoom", new View.OnClickListener() {
            @Override public void onClick(View v) { showZoomMirrorDialog(); }
        }));
        vqRow.addView(makeKmpChip("🪞 Mirror", new View.OnClickListener() {
            @Override public void onClick(View v) {
                videoMirrored = !videoMirrored;
                applyVideoTransform();
                showHud(videoMirrored ? "🪞 Mirror ON" : "Mirror Normal");
            }
        }));
        vqRow.addView(makeKmpChip("📸 Snap", new View.OnClickListener() {
            @Override public void onClick(View v) { captureVideoFrame(); }
        }));
        vqRow.addView(makeKmpChip("🔁 A-B", new View.OnClickListener() {
            @Override public void onClick(View v) { handleAbLoopTap(); }
        }));
        vqRow.addView(makeKmpChip("🎧 Audio", new View.OnClickListener() {
            @Override public void onClick(View v) { switchVideoToAudioOnly(); }
        }));
        vqRow.addView(makeKmpChip("🔖 Marks", new View.OnClickListener() {
            @Override public void onClick(View v) { showBookmarksDialog(); }
        }));
        vqRow.addView(makeKmpChip("⏱ Step", new View.OnClickListener() {
            @Override public void onClick(View v) { showJumpAndFrameDialog(); }
        }));
        vqRow.addView(makeKmpChip("📂 +Sub", new View.OnClickListener() {
            @Override public void onClick(View v) { openSubtitlePicker(); }
        }));
        vqRow.addView(makeKmpChip("🔄 Sync", new View.OnClickListener() {
            @Override public void onClick(View v) { showSyncDelayDialog(); }
        }));
        vqRow.addView(makeKmpChip("🌙 Dark", new View.OnClickListener() {
            @Override public void onClick(View v) { enableBlackoutMode(); }
        }));
        videoQuickBar.addView(vqRow);
        // Floating Quick Tools Popover (keeps video frame clean; toggled from bottom-bar Tools button)
        quickToolsBackdrop = new View(this);
        quickToolsBackdrop.setBackgroundColor(Color.argb(30, 0, 0, 0));
        quickToolsBackdrop.setVisibility(View.GONE);
        quickToolsBackdrop.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setQuickToolsOpen(false); }
        });
        rootLayout.addView(quickToolsBackdrop, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        quickToolsPopover = new LinearLayout(this);
        quickToolsPopover.setOrientation(LinearLayout.VERTICAL);
        quickToolsPopover.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(112, 10, 14, 24), Color.argb(72, 255, 255, 255), 1, 16));
        quickToolsPopover.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 8),
                UiHelper.dp(this, 10), UiHelper.dp(this, 10));
        quickToolsPopover.setElevation(UiHelper.dp(this, 10));
        FrameLayout.LayoutParams qtpLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        qtpLp.leftMargin = UiHelper.dp(this, 12);
        qtpLp.rightMargin = UiHelper.dp(this, 12);
        qtpLp.bottomMargin = UiHelper.dp(this, 118);
        quickToolsPopover.setLayoutParams(qtpLp);
        quickToolsPopover.setVisibility(View.GONE);

        LinearLayout qtpHeader = new LinearLayout(this);
        qtpHeader.setOrientation(LinearLayout.HORIZONTAL);
        qtpHeader.setGravity(Gravity.CENTER_VERTICAL);
        qtpHeader.setPadding(UiHelper.dp(this, 4), 0, UiHelper.dp(this, 2), UiHelper.dp(this, 6));
        TextView qtpTitle = new TextView(this);
        qtpTitle.setText("Quick Tools");
        qtpTitle.setTextColor(Color.WHITE);
        qtpTitle.setTextSize(12f);
        qtpTitle.setTypeface(null, Typeface.BOLD);
        qtpTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        qtpHeader.addView(qtpTitle);
        TextView qtpClose = new TextView(this);
        qtpClose.setText("✕");
        qtpClose.setTextColor(Color.parseColor("#CBD5E1"));
        qtpClose.setTextSize(13f);
        qtpClose.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 2),
                UiHelper.dp(this, 8), UiHelper.dp(this, 2));
        qtpClose.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setQuickToolsOpen(false); }
        });
        qtpHeader.addView(qtpClose);
        quickToolsPopover.addView(qtpHeader);

        // Reset videoQuickBar layout params to live cleanly inside the popover
        videoQuickBar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        quickToolsPopover.addView(videoQuickBar);
        rootLayout.addView(quickToolsPopover);

        // YouTube-Style Center Video Transport Deck (Prev, -10s, Play/Pause, +10s, Next)
        centerControls = new LinearLayout(this);
        centerControls.setOrientation(LinearLayout.HORIZONTAL);
        centerControls.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams ccLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        centerControls.setLayoutParams(ccLp);

        TextView vPrevBtn = makeCircleIconBtn(GLYPH_PREV, 48, false);
        vPrevBtn.setContentDescription("Play previous video");
        vPrevBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { playPrev(); }
        });
        centerControls.addView(vPrevBtn);

        int step = settings.getSeekStepSec();
        rwBtn = makeSkipCircleBtn(GLYPH_REW10, "-" + step + "s", 52);
        LinearLayout.LayoutParams rwLp = (LinearLayout.LayoutParams) rwBtn.getLayoutParams();
        rwLp.leftMargin = UiHelper.dp(this, 12);
        rwBtn.setLayoutParams(rwLp);
        rwBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { seekBy(-settings.getSeekStepSec() * 1000); }
        });
        rwBtn.setContentDescription("Rewind " + step + " seconds");
        centerControls.addView(rwBtn);

        playPauseCenterBtn = makeCircleIconBtn(GLYPH_PAUSE, 68, true);
        playPauseCenterBtn.setContentDescription("Play or pause video");
        LinearLayout.LayoutParams ppLp = (LinearLayout.LayoutParams) playPauseCenterBtn.getLayoutParams();
        ppLp.leftMargin = UiHelper.dp(this, 16);
        ppLp.rightMargin = UiHelper.dp(this, 16);
        playPauseCenterBtn.setLayoutParams(ppLp);
        playPauseCenterBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { togglePlayPause(); }
        });
        centerControls.addView(playPauseCenterBtn);

        ffBtn = makeSkipCircleBtn(GLYPH_FWD10, "+" + step + "s", 52);
        LinearLayout.LayoutParams ffLp = (LinearLayout.LayoutParams) ffBtn.getLayoutParams();
        ffLp.rightMargin = UiHelper.dp(this, 12);
        ffBtn.setLayoutParams(ffLp);
        ffBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { seekBy(settings.getSeekStepSec() * 1000); }
        });
        ffBtn.setContentDescription("Forward " + step + " seconds");
        centerControls.addView(ffBtn);

        TextView vNextBtn = makeCircleIconBtn(GLYPH_NEXT, 48, false);
        vNextBtn.setContentDescription("Play next video");
        vNextBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { playNext(true); }
        });
        centerControls.addView(vNextBtn);
        rootLayout.addView(centerControls);

        // Gesture HUD
        gestureHudTv = new TextView(this);
        gestureHudTv.setTextColor(Color.WHITE);
        gestureHudTv.setTextSize(14);
        gestureHudTv.setTypeface(null, Typeface.BOLD);
        gestureHudTv.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 8),
                UiHelper.dp(this, 16), UiHelper.dp(this, 8));
        gestureHudTv.setBackground(UiHelper.roundRectPx(this, Color.argb(215, 20, 25, 38), 16));
        gestureHudTv.setVisibility(View.GONE);
        FrameLayout.LayoutParams hudLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        hudLp.topMargin = UiHelper.dp(this, 96);
        gestureHudTv.setLayoutParams(hudLp);
        rootLayout.addView(gestureHudTv);

        // Graphical Volume & Brightness OSD card docked cleanly to screen edges (left=Brightness, right=Volume)
        swipeOsdView = new SwipeOsdView(this);
        FrameLayout.LayoutParams osdLp = new FrameLayout.LayoutParams(
                UiHelper.dp(this, 64), UiHelper.dp(this, 198),
                Gravity.LEFT | Gravity.CENTER_VERTICAL);
        osdLp.leftMargin = UiHelper.dp(this, 18);
        swipeOsdView.setLayoutParams(osdLp);
        swipeOsdView.setClickable(true);
        swipeOsdView.setContentDescription("Brightness. Tap to toggle automatic brightness.");
        swipeOsdView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (swipeOsdView != null && swipeOsdView.isBrightnessMode()) {
                    toggleAutoBrightness();
                }
            }
        });
        swipeOsdView.setVisibility(View.GONE);
        rootLayout.addView(swipeOsdView);

        // YouTube-style Video Frame Preview Card shown while dragging seekbar
        seekPreviewCard = new FrameLayout(this);
        seekPreviewCard.setBackground(UiHelper.borderedRectPx(
                this, amoledMode ? Color.BLACK : Color.parseColor("#0A0E19"), UiHelper.ACCENT, 2, 12));
        seekPreviewCard.setElevation(UiHelper.dp(this, 10));
        final float pvRadius = UiHelper.dp(this, 12);
        seekPreviewCard.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), pvRadius);
            }
        });
        seekPreviewCard.setClipToOutline(true);
        FrameLayout.LayoutParams spcLp = new FrameLayout.LayoutParams(
                UiHelper.dp(this, 164), UiHelper.dp(this, 96), Gravity.BOTTOM | Gravity.START);
        spcLp.bottomMargin = UiHelper.dp(this, 104);
        seekPreviewCard.setLayoutParams(spcLp);
        seekPreviewCard.setVisibility(View.GONE);

        seekPreviewIv = new ImageView(this);
        seekPreviewIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        seekPreviewIv.setBackgroundColor(amoledMode ? Color.BLACK : Color.parseColor("#0B101D"));
        seekPreviewIv.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        seekPreviewCard.addView(seekPreviewIv);

        View pvScrim = new View(this);
        pvScrim.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{Color.argb(220, 4, 6, 12), Color.TRANSPARENT}));
        FrameLayout.LayoutParams pvsLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 36), Gravity.BOTTOM);
        pvScrim.setLayoutParams(pvsLp);
        seekPreviewCard.addView(pvScrim);

        seekPreviewTimeTv = new TextView(this);
        seekPreviewTimeTv.setText("0:00");
        seekPreviewTimeTv.setTextColor(Color.WHITE);
        seekPreviewTimeTv.setTextSize(12);
        seekPreviewTimeTv.setTypeface(null, Typeface.BOLD);
        seekPreviewTimeTv.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 2),
                UiHelper.dp(this, 8), UiHelper.dp(this, 4));
        seekPreviewTimeTv.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        seekPreviewCard.addView(seekPreviewTimeTv);
        rootLayout.addView(seekPreviewCard);

        // Ultra-transparent Frosted Glass Bottom Dock (Seekbar + 6 uncluttered essential actions)
        bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable kmpBottomBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(52, 8, 12, 22), Color.argb(88, 6, 9, 16)});
        kmpBottomBg.setCornerRadius(UiHelper.dp(this, 22));
        kmpBottomBg.setStroke(UiHelper.dp(this, 1), Color.argb(74, 255, 255, 255));
        bottomBar.setBackground(kmpBottomBg);
        bottomBar.setElevation(UiHelper.dp(this, 8));
        bottomBar.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 11),
                UiHelper.dp(this, 14), UiHelper.dp(this, 11));
        FrameLayout.LayoutParams bbDockLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        bbDockLp.leftMargin = UiHelper.dp(this, 10);
        bbDockLp.rightMargin = UiHelper.dp(this, 10);
        bbDockLp.bottomMargin = UiHelper.dp(this, 10);
        bottomBar.setLayoutParams(bbDockLp);

        LinearLayout seekRow = new LinearLayout(this);
        seekRow.setOrientation(LinearLayout.HORIZONTAL);
        seekRow.setGravity(Gravity.CENTER_VERTICAL);

        currentTimeTv = new TextView(this);
        currentTimeTv.setText("0:00");
        currentTimeTv.setTextColor(Color.WHITE);
        currentTimeTv.setTextSize(12);
        seekRow.addView(currentTimeTv);

        seekBar = new SeekBar(this);
        seekBar.setContentDescription("Video playback position");
        styleCinemaSeekBar(seekBar, UiHelper.ACCENT);
        currentTimeTv.setContentDescription("Elapsed video time");
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        sbLp.leftMargin = UiHelper.dp(this, 8);
        sbLp.rightMargin = UiHelper.dp(this, 8);
        seekBar.setLayoutParams(sbLp);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser && activePrepared()) {
                    String posStr = VideoItem.formatDuration(progress);
                    currentTimeTv.setText(posStr);
                    if (!isCurrentAudio()) {
                        showSeekPreview(sb, progress);
                    } else {
                        showHud(posStr + " / " + totalTimeTv.getText());
                    }
                }
            }
            @Override
            public void onStartTrackingTouch(SeekBar sb) {
                isSeeking = true;
                handler.removeCallbacks(hideControlsRunnable);
                if (!isCurrentAudio() && activePrepared()) {
                    gestureHudTv.setVisibility(View.GONE);
                    showSeekPreview(sb, sb.getProgress());
                }
            }
            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                isSeeking = false;
                hideSeekPreview();
                if (isServiceAudioActive()) {
                    MusicPlaybackService.getInstance().seekTo(sb.getProgress());
                } else if (isPrepared && mediaPlayer != null) {
                    mediaPlayer.seekTo(sb.getProgress());
                }
                scheduleHideControls();
            }
        });
        seekRow.addView(seekBar);

        totalTimeTv = new TextView(this);
        totalTimeTv.setText("0:00");
        totalTimeTv.setTextColor(Color.parseColor("#CBD5E1"));
        totalTimeTv.setTextSize(12);
        totalTimeTv.setContentDescription("Toggle remaining time and total duration");
        totalTimeTv.setPadding(UiHelper.dp(this, 4), UiHelper.dp(this, 2),
                UiHelper.dp(this, 4), UiHelper.dp(this, 2));
        totalTimeTv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                showRemainingTime = !showRemainingTime;
                updateProgress();
                showHud(showRemainingTime ? "Showing Remaining Time" : "Showing Total Duration");
            }
        });
        seekRow.addView(totalTimeTv);

        aspectBtn = new TextView(this);
        final boolean initIconOnly = isIconOnlyUi();
        aspectBtn.setText(initIconOnly ? "⛶" : ("⛶ " + ASPECT_LABELS[aspectMode]));
        aspectBtn.setContentDescription("Screen fit and crop: " + ASPECT_LABELS[aspectMode]);
        aspectBtn.setTextColor(Color.WHITE);
        aspectBtn.setTextSize(initIconOnly ? 13 : 11);
        aspectBtn.setTypeface(null, Typeface.BOLD);
        aspectBtn.setGravity(Gravity.CENTER);
        aspectBtn.setPadding(UiHelper.dp(this, initIconOnly ? 8 : 8), UiHelper.dp(this, 4),
                UiHelper.dp(this, initIconOnly ? 8 : 6), UiHelper.dp(this, 4));
        aspectBtn.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(58, 14, 20, 34), Color.argb(72, 255, 255, 255), 1, 10));
        UiHelper.attachTvFocusHighlight(aspectBtn, 10);
        LinearLayout.LayoutParams asLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        asLp.leftMargin = UiHelper.dp(this, 8);
        aspectBtn.setLayoutParams(asLp);
        aspectBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cycleAspect(); }
        });
        // Tap cycles quickly; long-press opens the full fit/crop chooser.
        aspectBtn.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) { showAspectDialog(); return true; }
        });
        seekRow.addView(aspectBtn);
        bottomBar.addView(seekRow);

        // KMPlayer 6-Action Transport Strip (Lock, Rotate, Audio Track, Subtitles, Speed Sheet, Enhance HD)
        bottomActionRow = new LinearLayout(this);
        LinearLayout btnRow = bottomActionRow;
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = UiHelper.dp(this, 8);
        btnRow.setLayoutParams(brLp);

        TextView lockActionBtn = makePremiumBottomAction(GLYPH_LOCK, "Lock", Color.parseColor("#FBBF24"));
        lockActionBtn.setContentDescription("Lock player controls");
        lockActionBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setScreenLocked(true); }
        });
        btnRow.addView(lockActionBtn);

        TextView rotateActionBtn = makePremiumBottomAction(GLYPH_ROTATE, "Rotate", Color.parseColor("#38BDF8"));
        rotateActionBtn.setContentDescription("Change screen orientation");
        rotateActionBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cycleOrientation(); }
        });
        btnRow.addView(rotateActionBtn);

        audioTrackBtn = makePremiumBottomAction(GLYPH_AUDIO, "Audio", Color.parseColor("#C084FC"));
        audioTrackBtn.setContentDescription("Select audio track");
        audioTrackBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showAudioAndSubtitleDialog(); }
        });
        btnRow.addView(audioTrackBtn);

        subBtn = makePremiumBottomAction(GLYPH_SUB, "CC", Color.parseColor("#34D399"));
        subBtn.setContentDescription("Select subtitles or load a subtitle file");
        subBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showSubtitleTrackDialog(); }
        });
        btnRow.addView(subBtn);

        TextView advBtn = makePremiumBottomAction(GLYPH_MORE, "Adv", Color.parseColor("#60A5FA"));
        advBtn.setContentDescription("Open 5-row advanced player functions next to CC");
        advBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showAdvancedToolsSheet(); }
        });
        btnRow.addView(advBtn);

        speedBtn = makePremiumBottomAction(GLYPH_SPEED, SPEEDS[speedIndex] + "x", Color.parseColor("#E2E8F0"));
        speedBtn.setContentDescription("Change playback speed");
        speedBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showVideoSpeedSheet(); }
        });
        btnRow.addView(speedBtn);

        // Keep enhanceBtn / quickToolsTriggerBtn off the bottom dock (consolidated inside Adv 5-row panel)
        enhanceBtn = new TextView(this);
        enhanceBtn.setVisibility(View.GONE);
        quickToolsTriggerBtn = new TextView(this);
        quickToolsTriggerBtn.setVisibility(View.GONE);
        btnRow.setGravity(Gravity.CENTER);
        bottomBar.addView(btnRow);
        rootLayout.addView(bottomBar);

        // Floating Unlock button (shown when screen is locked)
        unlockBtn = new TextView(this);
        unlockBtn.setText("🔒 Screen Locked · Tap to Unlock");
        unlockBtn.setTextColor(Color.WHITE);
        unlockBtn.setTextSize(13);
        unlockBtn.setTypeface(null, Typeface.BOLD);
        unlockBtn.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 10),
                UiHelper.dp(this, 16), UiHelper.dp(this, 10));
        unlockBtn.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(92, 12, 16, 28), UiHelper.ACCENT, 1, 20));
        FrameLayout.LayoutParams ulLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        ulLp.bottomMargin = UiHelper.dp(this, 32);
        unlockBtn.setLayoutParams(ulLp);
        unlockBtn.setVisibility(View.GONE);
        unlockBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setScreenLocked(false); }
        });
        rootLayout.addView(unlockBtn);

        // Live IPTV Connecting / Buffering Pill
        iptvLoadingBox = new LinearLayout(this);
        iptvLoadingBox.setOrientation(LinearLayout.HORIZONTAL);
        iptvLoadingBox.setGravity(Gravity.CENTER_VERTICAL);
        iptvLoadingBox.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(104, 8, 12, 22), UiHelper.ACCENT, 1, 20));
        iptvLoadingBox.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 10),
                UiHelper.dp(this, 18), UiHelper.dp(this, 10));
        iptvLoadingBox.setElevation(UiHelper.dp(this, 8));
        ProgressBar pb = new ProgressBar(this);
        pb.setIndeterminate(true);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                UiHelper.dp(this, 22), UiHelper.dp(this, 22));
        pbLp.rightMargin = UiHelper.dp(this, 10);
        pb.setLayoutParams(pbLp);
        iptvLoadingBox.addView(pb);
        iptvLoadingTv = new TextView(this);
        iptvLoadingTv.setText("📡 Connecting channel…");
        iptvLoadingTv.setTextColor(Color.WHITE);
        iptvLoadingTv.setTextSize(13);
        iptvLoadingTv.setTypeface(null, Typeface.BOLD);
        iptvLoadingBox.addView(iptvLoadingTv);
        iptvLoadingBox.setVisibility(View.GONE);
        rootLayout.addView(iptvLoadingBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        // Subtle YouTube-style bottom swipe-up hint pill for IPTV
        iptvSwipeHintTv = new TextView(this);
        iptvSwipeHintTv.setText("⌃ Swipe up for Similar Channels");
        iptvSwipeHintTv.setTextColor(Color.WHITE);
        iptvSwipeHintTv.setTextSize(11);
        iptvSwipeHintTv.setTypeface(null, Typeface.BOLD);
        iptvSwipeHintTv.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 5),
                UiHelper.dp(this, 12), UiHelper.dp(this, 5));
        iptvSwipeHintTv.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(175, 10, 14, 24), UiHelper.withAlpha(UiHelper.ACCENT, 130), 1, 16));
        iptvSwipeHintTv.setVisibility(View.GONE);
        iptvSwipeHintTv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showSimilarChannelsSheet(); }
        });
        FrameLayout.LayoutParams shLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        shLp.bottomMargin = UiHelper.dp(this, 14);
        rootLayout.addView(iptvSwipeHintTv, shLp);

        // Persistent compact top-left clock & battery text while video/IPTV plays (no background)
        cornerStatusBar = new LinearLayout(this);
        cornerStatusBar.setOrientation(LinearLayout.HORIZONTAL);
        cornerStatusBar.setGravity(Gravity.CENTER_VERTICAL);
        cornerStatusBar.setPadding(0, 0, 0, 0);
        cornerStatusBar.setBackgroundColor(Color.TRANSPARENT);
        cornerStatusBar.setClickable(false);
        cornerStatusBar.setFocusable(false);

        cornerTimeTv = new TextView(this);
        cornerTimeTv.setTextColor(Color.parseColor("#F8FAFC"));
        cornerTimeTv.setTextSize(10f);
        cornerTimeTv.setTypeface(null, Typeface.BOLD);
        cornerTimeTv.setSingleLine(true);
        cornerTimeTv.setShadowLayer(3f, 0f, 1.5f, Color.BLACK);
        cornerStatusBar.addView(cornerTimeTv);

        cornerBatteryTv = new TextView(this);
        cornerBatteryTv.setTextColor(Color.parseColor("#D1FAE5"));
        cornerBatteryTv.setTextSize(9.5f);
        cornerBatteryTv.setSingleLine(true);
        cornerBatteryTv.setShadowLayer(3f, 0f, 1.5f, Color.BLACK);
        cornerBatteryTv.setPadding(UiHelper.dp(this, 5), 0, 0, 0);
        cornerStatusBar.addView(cornerBatteryTv);

        cornerStatusBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams csLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.LEFT);
        // Start with a safe margin (status bar height); the insets listener refines it for
        // notches / punch-hole cameras / rounded corners on every device.
        csLp.leftMargin = UiHelper.dp(this, 12);
        csLp.topMargin = statusBarHeightCompat() + UiHelper.dp(this, 12);
        rootLayout.addView(cornerStatusBar, csLp);

        // Blackout Audio Comfort Mode overlay (pure black screen while video audio continues)
        blackoutOverlay = new FrameLayout(this);
        blackoutOverlay.setBackgroundColor(Color.BLACK);
        blackoutOverlay.setVisibility(View.GONE);
        blackoutOverlay.setClickable(true);
        blackoutHintTv = new TextView(this);
        blackoutHintTv.setText("🌙  Screen Blacked Out (Audio Active)\nDouble-tap anywhere to wake");
        blackoutHintTv.setTextColor(Color.argb(135, 255, 255, 255));
        blackoutHintTv.setTextSize(13);
        blackoutHintTv.setGravity(Gravity.CENTER);
        blackoutOverlay.addView(blackoutHintTv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        final GestureDetector blackoutDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                if (blackoutHintTv != null) {
                    blackoutHintTv.animate().cancel();
                    blackoutHintTv.setAlpha(1f);
                    blackoutHintTv.animate().alpha(0.18f).setStartDelay(1600).setDuration(600).start();
                }
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) {
                disableBlackoutMode();
                return true;
            }
        });
        blackoutOverlay.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent event) {
                blackoutDetector.onTouchEvent(event);
                return true;
            }
        });
        rootLayout.addView(blackoutOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Overlay container
        overlayContainer = new FrameLayout(this);
        overlayContainer.setBackgroundColor(Color.argb(180, 0, 0, 0));
        overlayContainer.setVisibility(View.GONE);
        overlayContainer.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { hideOverlay(); }
        });
        rootLayout.addView(overlayContainer);

        rootLayout.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top = 0;
                int bottom = 0;
                int left = 0;
                int right = 0;
                if (Build.VERSION.SDK_INT >= 30) {
                    Insets sys = insets.getInsets(
                            WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                    top = sys.top;
                    bottom = sys.bottom;
                    left = sys.left;
                    right = sys.right;
                } else {
                    top = insets.getSystemWindowInsetTop();
                    bottom = insets.getSystemWindowInsetBottom();
                }
                if (topBar != null) {
                    topBar.setPadding(
                            left + UiHelper.dp(PlayerActivity.this, 8),
                            top + UiHelper.dp(PlayerActivity.this, 8),
                            right + UiHelper.dp(PlayerActivity.this, 8),
                            UiHelper.dp(PlayerActivity.this, 10));
                }
                if (cornerStatusBar != null) {
                    // The player is immersive & draws into display cutouts, so systemBars().top
                    // becomes 0 while the bars are hidden and the overlay gets clipped by a notch.
                    // Reserve the status-bar height even when hidden, plus the real cutout insets,
                    // so the clock/battery text always stays inside the phone's visible frame.
                    int cornerTop = top;
                    int cornerLeft = left;
                    if (Build.VERSION.SDK_INT >= 30) {
                        Insets barsIgnoring = insets.getInsetsIgnoringVisibility(
                                WindowInsets.Type.statusBars() | WindowInsets.Type.displayCutout());
                        Insets cutout = insets.getInsets(WindowInsets.Type.displayCutout());
                        cornerTop = Math.max(top, Math.max(barsIgnoring.top, cutout.top));
                        cornerLeft = Math.max(left, cutout.left);
                    } else {
                        cornerTop = Math.max(top, statusBarHeightCompat());
                    }
                    FrameLayout.LayoutParams csLp = (FrameLayout.LayoutParams) cornerStatusBar.getLayoutParams();
                    csLp.leftMargin = cornerLeft + UiHelper.dp(PlayerActivity.this, 12);
                    csLp.topMargin = cornerTop + UiHelper.dp(PlayerActivity.this, 12);
                    cornerStatusBar.setLayoutParams(csLp);
                }
                if (quickToolsPopover != null && quickToolsPopover.getLayoutParams() instanceof FrameLayout.LayoutParams) {
                    boolean landNow = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
                    FrameLayout.LayoutParams qLp = (FrameLayout.LayoutParams) quickToolsPopover.getLayoutParams();
                    qLp.bottomMargin = bottom + UiHelper.dp(PlayerActivity.this, landNow ? 96 : 118);
                    qLp.leftMargin = left + UiHelper.dp(PlayerActivity.this, 12);
                    qLp.rightMargin = right + UiHelper.dp(PlayerActivity.this, 12);
                    quickToolsPopover.setLayoutParams(qLp);
                }
                if (bottomBar != null) {
                    bottomBar.setPadding(
                            left + UiHelper.dp(PlayerActivity.this, 12),
                            UiHelper.dp(PlayerActivity.this, 12),
                            right + UiHelper.dp(PlayerActivity.this, 12),
                            bottom + UiHelper.dp(PlayerActivity.this, 12));
                }
                if (musicInfoDeck != null) {
                    boolean landNow = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
                    if (isCurrentAudio() && landNow) {
                        musicInfoDeck.setPadding(
                                UiHelper.dp(PlayerActivity.this, 16),
                                UiHelper.dp(PlayerActivity.this, 8),
                                right + UiHelper.dp(PlayerActivity.this, 16),
                                bottom + UiHelper.dp(PlayerActivity.this, 10));
                    } else {
                        musicInfoDeck.setPadding(
                                left + UiHelper.dp(PlayerActivity.this, 20),
                                UiHelper.dp(PlayerActivity.this, 8),
                                right + UiHelper.dp(PlayerActivity.this, 20),
                                bottom + UiHelper.dp(PlayerActivity.this, 24));
                    }
                }
                return insets;
            }
        });
        setContentView(rootLayout);
        UiHelper.enableFullDisplayWindow(this);
        rootLayout.requestApplyInsets();
        rootLayout.post(new Runnable() {
            @Override public void run() { hideSystemBars(); }
        });
        refreshHeaderState();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemBars();
    }

    private void showPlayerMoreMenu(View anchor) {
        overflowMenuOpen = true;
        handler.removeCallbacks(hideControlsRunnable);
        PopupMenu menu = new PopupMenu(this, anchor);
        if (!isCurrentAudio()) {
            menu.getMenu().add(0, 1, 0, "⟳  Rotate Screen");
            menu.getMenu().add(0, 2, 1, "🔒  Lock Screen");
            menu.getMenu().add(0, 3, 2, "✨  Video Enhance HD");
            menu.getMenu().add(0, 9, 3, "📸  Capture HD Frame");
            menu.getMenu().add(0, 28, 3, "⛶  Screen Fit & Crop (" + ASPECT_LABELS[aspectMode] + ")");
            menu.getMenu().add(0, 10, 4, "🔍  Zoom & Mirror (" + String.format(Locale.US, "%.1fx", videoZoom) + (videoMirrored ? " Flip" : "") + ")");
            menu.getMenu().add(0, 11, 5, "⏱  Jump / Frame Step");
            menu.getMenu().add(0, 12, 6, "🔖  Video Bookmarks");
            menu.getMenu().add(0, 6, 7, "🎧  Listen Audio Only");
            menu.getMenu().add(0, 17, 7, "📂  Load Subtitle (.srt/.ass)");
            menu.getMenu().add(0, 18, 7, "🔄  Subtitle & Audio Delay Sync");
            menu.getMenu().add(0, 19, 7, "📑  Video Chapters");
            menu.getMenu().add(0, 24, 7, "📊  Playback & Codec Stats");
            menu.getMenu().add(0, 22, 7, "📺  Video Quality (" + (selectedQualityHeight > 0 ? selectedQualityHeight + "p" : "Auto") + ")");
            menu.getMenu().add(0, 30, 7, "⚙  Decoder (" + getCurrentDecoderLabel() + ")");
            menu.getMenu().add(0, 31, 7, "≡  Playback Queue (" + queueUris.size() + ")");
            if (isCurrentIptvStream()) {
                menu.getMenu().add(0, 25, 7, "📡  Live Channel Switcher");
            }
        } else {
            menu.getMenu().add(0, 32, 0, "🏷  Edit Song & Tags");
            menu.getMenu().add(0, 7, 1, "🎨  Studio Covers (25)");
            menu.getMenu().add(0, 13, 2, "🎛  Mood, Speed & Pitch");
            menu.getMenu().add(0, 14, 3, "🎤  Lyrics & Codec Info");
            menu.getMenu().add(0, 15, 4, "🌊  Visualizer Studio (" + VIS_MODE_NAMES.length + " Modes)");
            menu.getMenu().add(0, 21, 5, settings.isSpatial8dEnabled() ? "🌌  8D Spatial Orbit (ON)" : "🌌  8D Spatial Orbit");
            menu.getMenu().add(0, 23, 6, settings.isMusicSwipeTrackEnabled() ? "↔  Swipe Left/Right Track (ON)" : "↔  Swipe Left/Right Track (OFF)");
            menu.getMenu().add(0, 29, 6, settings.isCoverFlowEnabled() ? "🗂  3-Deck CoverFlow (ON)" : "🗂  3-Deck CoverFlow (OFF)");
        }
        String boostMenuLbl = "🔊  Volume Booster (" + activeAtmosEngine().getVolumeBoostPct() + "%)";
        menu.getMenu().add(0, 26, 7, boostMenuLbl);
        String favLabel = isCurrentFav() ? "★  Remove from Favourite" : "☆  Add to Favourite";
        menu.getMenu().add(0, 16, 7, favLabel);
        String abLabel = abLoopStartMs < 0
                ? "🔁  A-B Loop (Set Point A)"
                : (abLoopEndMs < 0 ? "🔁  A-B Loop (Set Point B)" : "🔁  Clear A-B Loop");
        menu.getMenu().add(0, 8, 8, abLabel);
        menu.getMenu().add(0, 4, 9, "⏱  Sleep Timer" + (stopAfterCurrentTrack ? " (End of Track)" : (sleepMinutes > 0 ? " (" + sleepMinutes + "m)" : "")));
        menu.getMenu().add(0, 5, 10, "Player Settings");
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem item) {
                int id = item.getItemId();
                if (id == 1) cycleOrientation();
                else if (id == 2) setScreenLocked(true);
                else if (id == 3) showVideoEnhanceOverlay();
                else if (id == 4) showSleepTimerDialog();
                else if (id == 5) startActivity(new Intent(PlayerActivity.this, SettingsActivity.class));
                else if (id == 6) switchVideoToAudioOnly();
                else if (id == 7) showStudioCoverGalleryDialog();
                else if (id == 8) handleAbLoopTap();
                else if (id == 9) captureVideoFrame();
                else if (id == 10) showZoomMirrorDialog();
                else if (id == 28) showAspectDialog();
                else if (id == 11) showJumpAndFrameDialog();
                else if (id == 12) showBookmarksDialog();
                else if (id == 13) showMoodSpeedPitchDialog();
                else if (id == 14) showLyricsAndCodecDialog();
                else if (id == 15) {
                    showVisualizerStudioDialog();
                } else if (id == 16) {
                    toggleCurrentFavourite();
                } else if (id == 17) {
                    openSubtitlePicker();
                } else if (id == 18) {
                    showSyncDelayDialog();
                } else if (id == 19) {
                    showChaptersDialog();
                } else if (id == 21) {
                    toggle8dOrbit();
                } else if (id == 22) {
                    showVideoQualityDialog();
                } else if (id == 24) {
                    showVideoMediaStatsDialog();
                } else if (id == 25) {
                    showLiveChannelBrowserDialog();
                } else if (id == 26) {
                    showVolumeBoosterDialog();
                } else if (id == 27) {
                    boolean nextShow = !settings.isCompactQuickBarExpanded();
                    settings.setCompactQuickBarExpanded(nextShow);
                    updateModeVisibility();
                    showHud(nextShow ? "🧰 Quick Tools Bar ON" : "Quick Tools Bar Hidden");
                } else if (id == 23) {
                    boolean nextSwipe = !settings.isMusicSwipeTrackEnabled();
                    settings.setMusicSwipeTrackEnabled(nextSwipe);
                    showHud(nextSwipe ? "↔ Music Swipe Left/Right ON" : "↔ Music Swipe Left/Right OFF");
                } else if (id == 29) {
                    boolean nextCf = !settings.isCoverFlowEnabled();
                    settings.setCoverFlowEnabled(nextCf);
                    updateCoverFlowVisibility();
                    refreshCoverFlowDecks();
                    showHud(nextCf ? "🗂 3-Deck CoverFlow ON" : "Classic Single Cover");
                } else if (id == 30) {
                    cycleDecoderMode();
                } else if (id == 31) {
                    showQueueOverlay();
                } else if (id == 32) {
                    openEditTagsDialog(false);
                }
                return true;
            }
        });
        menu.setOnDismissListener(new PopupMenu.OnDismissListener() {
            @Override public void onDismiss(PopupMenu m) {
                overflowMenuOpen = false;
                if (controlsVisible && !isCurrentAudio()) {
                    scheduleHideControls();
                }
            }
        });
        menu.show();
    }

    private void notifyPartySyncFromPlayer(boolean playing, long posMs) {
        // Music-share feature removed.
    }

    private void showCoverQuickActionsMenu() {
        if (!isCurrentAudio() || currentIndex < 0 || currentIndex >= queueUris.size()) {
            showVisualizerStudioDialog();
            return;
        }
        String uriStr = queueUris.get(currentIndex);
        Uri uri = Uri.parse(uriStr);
        String t = musicTitleTv != null && musicTitleTv.getText() != null
                ? musicTitleTv.getText().toString()
                : (currentIndex < queueTitles.size() ? queueTitles.get(currentIndex) : "");
        String a = musicArtistTv != null && musicArtistTv.getText() != null
                ? musicArtistTv.getText().toString()
                : (currentIndex < queueArtists.size() ? queueArtists.get(currentIndex) : "");
        String codec = (musicResolvedCodecLabel != null) ? musicResolvedCodecLabel : "";
        MusicPlaybackService svc = isServiceAudioActive() ? MusicPlaybackService.getInstance() : null;
        Bitmap bmp = (cfCurrentArtBmp != null && !cfCurrentArtBmp.isRecycled())
                ? cfCurrentArtBmp
                : (svc != null ? svc.getCachedArtBitmap() : null);
        EditTagsDialogHelper.showCoverQuickActionsDialog(this, uri, t, a, codec, bmp, buildEditTagsCallbacks());
    }

    private void openEditTagsDialog(boolean pickCoverImmediately) {
        if (!isCurrentAudio() || currentIndex < 0 || currentIndex >= queueUris.size()) {
            Toast.makeText(this, "Open a song to edit its tags", Toast.LENGTH_SHORT).show();
            return;
        }
        String uriStr = queueUris.get(currentIndex);
        Uri uri = Uri.parse(uriStr);
        String t = musicTitleTv != null && musicTitleTv.getText() != null
                ? musicTitleTv.getText().toString()
                : (currentIndex < queueTitles.size() ? queueTitles.get(currentIndex) : "");
        String a = musicArtistTv != null && musicArtistTv.getText() != null
                ? musicArtistTv.getText().toString()
                : (currentIndex < queueArtists.size() ? queueArtists.get(currentIndex) : "");
        MusicPlaybackService svc = isServiceAudioActive() ? MusicPlaybackService.getInstance() : null;
        Bitmap bmp = (cfCurrentArtBmp != null && !cfCurrentArtBmp.isRecycled())
                ? cfCurrentArtBmp
                : (svc != null ? svc.getCachedArtBitmap() : null);
        activeEditTagsSession = EditTagsDialogHelper.showEditTagsDialog(
                this, uri, t, a, bmp, pickCoverImmediately, buildEditTagsCallbacks());
    }

    private EditTagsDialogHelper.HostCallbacks buildEditTagsCallbacks() {
        return new EditTagsDialogHelper.HostCallbacks() {
            @Override public void onPickCoverImage() {
                try {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("image/*");
                    startActivityForResult(i, REQ_PICK_COVER);
                } catch (Throwable t) {
                    try {
                        Intent g = new Intent(Intent.ACTION_GET_CONTENT);
                        g.setType("image/*");
                        startActivityForResult(g, REQ_PICK_COVER);
                    } catch (Throwable ignored) {
                        Toast.makeText(PlayerActivity.this, "No photo picker available", Toast.LENGTH_SHORT).show();
                    }
                }
            }

            @Override public void onReloadMetadata(Uri uri) {
                if (uri == null || currentIndex < 0 || currentIndex >= queueUris.size()) return;
                final String uriStr = uri.toString();
                new Thread(new Runnable() {
                    @Override public void run() {
                        final AudioTagEditor.TagData td = AudioTagEditor.readTags(
                                PlayerActivity.this, uri,
                                currentIndex < queueTitles.size() ? queueTitles.get(currentIndex) : "",
                                currentIndex < queueArtists.size() ? queueArtists.get(currentIndex) : "");
                        final Bitmap reloaded = (td.coverBytes != null && td.coverBytes.length > 0 && !td.coverCleared)
                                ? AudioTagEditor.decodeSampledBytes(td.coverBytes, 720) : null;
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (isFinishing() || isDestroyed()) return;
                                applyUpdatedTagsInUi(uriStr, td.title, td.artist, reloaded, td.coverCleared);
                                showHud("↻ Metadata reloaded");
                            }
                        });
                    }
                }).start();
            }

            @Override public void onOpenVisualizerStudio() {
                showVisualizerStudioDialog();
            }

            @Override public void onTagsSaved(Uri uri, String title, String artist, String album,
                                              Bitmap newCover, boolean coverCleared, AudioTagEditor.SaveResult result) {
                if (uri == null) return;
                applyUpdatedTagsInUi(uri.toString(), title, artist, newCover, coverCleared);
                showHud(result != null && result.wroteToFile ? "🏷 Tags saved to file" : "🏷 Tags saved in iPlay");
            }
        };
    }

    private void applyUpdatedTagsInUi(String uriStr, String title, String artist, Bitmap newCover, boolean coverCleared) {
        if (uriStr == null) return;
        for (int i = 0; i < queueUris.size(); i++) {
            if (uriStr.equals(queueUris.get(i))) {
                if (title != null && !title.isEmpty() && i < queueTitles.size()) queueTitles.set(i, title);
                if (artist != null && !artist.isEmpty() && i < queueArtists.size()) queueArtists.set(i, artist);
            }
        }
        if (currentIndex >= 0 && currentIndex < queueUris.size() && uriStr.equals(queueUris.get(currentIndex))) {
            if (musicTitleTv != null && title != null && !title.isEmpty()) {
                musicTitleTv.setText(title);
                musicTitleTv.setContentDescription("Song: " + title);
            }
            if (musicArtistTv != null && artist != null && !artist.isEmpty()) {
                musicArtistTv.setText(artist);
                musicArtistTv.setContentDescription("Artist: " + artist);
            }
            if (coverCleared) {
                cfCurrentArtBmp = null;
                if (musicArtIv != null) musicArtIv.setImageDrawable(null);
                if (musicCenterArtIv != null) musicCenterArtIv.setImageDrawable(null);
                applyAdaptiveMusicBackdrop(null);
            } else if (newCover != null && !newCover.isRecycled()) {
                cfCurrentArtBmp = newCover;
                if (musicArtIv != null) musicArtIv.setImageBitmap(newCover);
                if (musicCenterArtIv != null) musicCenterArtIv.setImageBitmap(newCover);
                applyAdaptiveMusicBackdrop(newCover);
            }
            refreshCoverFlowDecks();
        }
        MusicPlaybackService svc = isServiceAudioActive() ? MusicPlaybackService.getInstance() : null;
        if (svc != null) {
            svc.updateTrackTags(uriStr, title, artist, newCover, coverCleared);
        }
    }

    private void showStudioCoverGalleryDialog() {
        final String[] labels = {
                "Dolby Atmos Default", "Liquid Glass Aurora", "Aurora Vinyl", "Cyberwave Synth",
                "Crimson Cinema", "Emerald Zen", "Cosmic Nebula", "Obsidian Gold",
                "Sunset Synth", "Midnight Sapphire", "Violet Prism", "Neon Tokyo",
                "Solar Flare", "Arctic Crystal", "Ruby Velvet", "Jade Lotus",
                "Cobalt Atmos", "Rose Quartz", "Eclipse Halo", "Electric Lime",
                "Amber Lounge", "Deep Ocean", "Platinum Frost", "Midnight Bloom", "Velvet Indigo"
        };
        int cur = settings.getStudioCoverIndex();
        new AlertDialog.Builder(this)
                .setTitle("🎨 Select HD Studio Cover (" + labels.length + ")")
                .setSingleChoiceItems(labels, cur, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        settings.setStudioCoverIndex(which);
                        Bitmap bmp = loadAssetBitmap(SettingsStore.STUDIO_COVERS[which], 2);
                        if (bmp != null) {
                            if (musicFallbackArtIv != null) musicFallbackArtIv.setImageBitmap(bmp);
                            if (musicCenterFallbackIv != null) musicCenterFallbackIv.setImageBitmap(bmp);
                        }
                        dialog.dismiss();
                        showHud("🎨 " + labels[which]);
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void applyVideoTransform() {
        if (videoTextureView == null) return;
        videoTextureView.setScaleX((videoMirrored ? -1f : 1f) * videoZoom);
        videoTextureView.setScaleY(videoZoom);
    }

    @SuppressWarnings("deprecation")
    private void captureVideoFrame() {
        if (isCurrentAudio() || videoTextureView == null || !surfaceReady) return;
        final Bitmap bmp = videoTextureView.getBitmap();
        if (bmp == null) {
            Toast.makeText(this, "No frame available to capture", Toast.LENGTH_SHORT).show();
            return;
        }
        showHud("📸 Frame Captured!");
        previewExecutor.execute(new Runnable() {
            @Override
            public void run() {
                boolean saved = false;
                String fileName = "iPlay_" + System.currentTimeMillis() + ".jpg";
                try {
                    if (Build.VERSION.SDK_INT >= 29) {
                        ContentValues cv = new ContentValues();
                        cv.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
                        cv.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                        cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/iPlay");
                        cv.put(MediaStore.Images.Media.IS_PENDING, 1);
                        Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                        if (uri != null) {
                            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                                if (out != null) bmp.compress(Bitmap.CompressFormat.JPEG, 94, out);
                            }
                            ContentValues done = new ContentValues();
                            done.put(MediaStore.Images.Media.IS_PENDING, 0);
                            getContentResolver().update(uri, done, null, null);
                            saved = true;
                        }
                    } else {
                        File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "iPlay");
                        if (!dir.exists()) dir.mkdirs();
                        File f = new File(dir, fileName);
                        try (OutputStream out = new FileOutputStream(f)) {
                            bmp.compress(Bitmap.CompressFormat.JPEG, 94, out);
                        }
                        MediaScannerConnection.scanFile(PlayerActivity.this, new String[]{f.getAbsolutePath()}, new String[]{"image/jpeg"}, null);
                        saved = true;
                    }
                } catch (Throwable ignored) {
                } finally {
                    try { bmp.recycle(); } catch (Throwable ignored) {}
                }
                final boolean ok = saved;
                handler.post(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(PlayerActivity.this,
                                ok ? "Saved HD Snapshot to Pictures/iPlay" : "Failed to save snapshot",
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    private void showZoomMirrorDialog() {
        String[] opts = {
                "Zoom 1.0x (Default)",
                "Zoom 1.25x",
                "Zoom 1.5x",
                "Zoom 2.0x",
                "Zoom 2.5x",
                (videoMirrored ? "✓ Mirror Flip ON (Tap to Disable)" : "⇄ Mirror / Flip Horizontal"),
                "Reset Zoom & Mirror"
        };
        new AlertDialog.Builder(this)
                .setTitle("🔍 Video Zoom & Mirror")
                .setItems(opts, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) videoZoom = 1.0f;
                        else if (which == 1) videoZoom = 1.25f;
                        else if (which == 2) videoZoom = 1.5f;
                        else if (which == 3) videoZoom = 2.0f;
                        else if (which == 4) videoZoom = 2.5f;
                        else if (which == 5) videoMirrored = !videoMirrored;
                        else { videoZoom = 1.0f; videoMirrored = false; }
                        applyVideoTransform();
                        showHud("🔍 " + String.format(Locale.US, "%.2fx", videoZoom) + (videoMirrored ? " • Mirror ON" : ""));
                    }
                })
                .show();
    }

    private void showJumpAndFrameDialog() {
        final UniversalPlayer mp = activePlayer();
        if (!activePrepared() || mp == null) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 16);
        box.setPadding(pad, UiHelper.dp(this, 10), pad, UiHelper.dp(this, 6));

        LinearLayout stepRow = new LinearLayout(this);
        stepRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] sLabs = {"◀ -1 Frame", "+1 Frame ▶", "-30s", "+30s"};
        final int[] deltas = {-42, 42, -30000, 30000};
        for (int i = 0; i < 4; i++) {
            final int d = deltas[i];
            TextView pill = UiHelper.makePill(this, sLabs[i], false);
            pill.setTextSize(11);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = UiHelper.dp(this, 5);
            pill.setLayoutParams(lp);
            pill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    seekBy(d);
                    showHud((d > 0 ? "+" : "") + (Math.abs(d) < 1000 ? d + "ms" : (d / 1000) + "s"));
                }
            });
            stepRow.addView(pill);
        }
        box.addView(stepRow);

        final EditText et = new EditText(this);
        et.setHint("Jump to MM:SS or total seconds (e.g. 12:30)");
        et.setSingleLine(true);
        LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        eLp.topMargin = UiHelper.dp(this, 12);
        box.addView(et, eLp);

        new AlertDialog.Builder(this)
                .setTitle("⏱ Jump to Time & Frame Step")
                .setView(box)
                .setPositiveButton("Jump", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        String txt = et.getText().toString().trim();
                        if (txt.isEmpty()) return;
                        try {
                            int sec = 0;
                            String[] parts = txt.split(":");
                            for (String part : parts) {
                                sec = sec * 60 + Integer.parseInt(part.trim());
                            }
                            int target = Math.max(0, Math.min(mp.getDuration(), sec * 1000));
                            mp.seekTo(target);
                            updateProgress();
                            showHud("⏱ " + VideoItem.formatDuration(target));
                        } catch (Exception e) {
                            Toast.makeText(PlayerActivity.this, "Use MM:SS or seconds", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showBookmarksDialog() {
        if (currentIndex < 0 || currentIndex >= queueUris.size()) return;
        final String uri = queueUris.get(currentIndex);
        final UniversalPlayer mp = activePlayer();
        final List<String> bms = settings.getVideoBookmarks(uri);
        List<String> items = new ArrayList<>();
        items.add("➕ Save Bookmark at Current Time");
        for (String bm : bms) {
            int bar = bm.indexOf('|');
            int ms = 0;
            if (bar > 0) {
                try { ms = Math.max(0, Integer.parseInt(bm.substring(0, bar))); } catch (NumberFormatException ignored) {}
            }
            String lbl = bar > 0 ? bm.substring(bar + 1) : "Bookmark";
            items.add("🔖 " + VideoItem.formatDuration(ms) + " • " + lbl);
        }
        if (!bms.isEmpty()) items.add("🗑 Clear All Bookmarks");
        final String[] arr = items.toArray(new String[0]);

        new AlertDialog.Builder(this)
                .setTitle("🔖 Video Bookmarks")
                .setItems(arr, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            int pos = (activePrepared() && mp != null) ? Math.max(0, mp.getCurrentPosition()) : 0;
                            settings.addVideoBookmark(uri, pos, "Scene " + (bms.size() + 1));
                            showHud("🔖 Bookmark saved at " + VideoItem.formatDuration(pos));
                        } else if (!bms.isEmpty() && which == arr.length - 1) {
                            settings.clearVideoBookmarks(uri);
                            showHud("Bookmarks cleared");
                        } else {
                            int idx = which - 1;
                            if (idx >= 0 && idx < bms.size() && activePrepared() && mp != null) {
                                int bar = bms.get(idx).indexOf('|');
                                int ms = 0;
                                if (bar > 0) {
                                    try { ms = Math.max(0, Integer.parseInt(bms.get(idx).substring(0, bar))); } catch (NumberFormatException ignored) {}
                                }
                                if (isServiceAudioActive()) MusicPlaybackService.getInstance().seekTo(ms);
                                else mp.seekTo(ms);
                                updateProgress();
                                showHud("🔖 " + VideoItem.formatDuration(ms));
                            }
                        }
                    }
                })
                .show();
    }

    private static final String[] VIS_MODE_NAMES = {
            "7.1 Orbit Stage", "Neon Spectrum Halo", "Pulse Rings", "Vinyl Turntable",
            "Aurora Mirror Bars", "Atmos Galaxy Burst", "Cyber Laser Crown", "Waveform Tunnel",
            "DTS:X Pro Speaker Dome"
    };
    private static final String[] VIS_COLOR_NAMES = {
            "Atmos Cyan", "Rainbow Prism", "Sunset Gold", "Emerald Matrix", "Crimson Beat", "Pure Platinum"
    };

    private void cycleMusicVisualizer() {
        int nextVis = (settings.getMusicVisStyle() + 1) % VIS_MODE_NAMES.length;
        settings.setMusicVisStyle(nextVis);
        syncMusicVirtualView();
        if (nextVis != 3 && musicCenterArtCard != null) musicCenterArtCard.setRotation(0f);
        showHud("🌊 Visual (" + (nextVis + 1) + "/" + VIS_MODE_NAMES.length + "): " + VIS_MODE_NAMES[nextVis]);
    }

    private void showVisualizerStudioDialog() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_MODAL, UiHelper.ACCENT_DIM, 1, 18));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 16);
        box.setPadding(pad, pad, pad, pad);
        scroll.addView(box);

        LinearLayout visHdrRow = new LinearLayout(this);
        visHdrRow.setOrientation(LinearLayout.HORIZONTAL);
        visHdrRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView head = new TextView(this);
        head.setText("🌊 " + VIS_MODE_NAMES.length + "-Mode Visualizer Studio");
        head.setTextColor(UiHelper.TEXT_PRIMARY);
        head.setTextSize(16.5f);
        head.setTypeface(null, Typeface.BOLD);
        head.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        visHdrRow.addView(head);

        final TextView visMasterPill = makeStudioTogglePill(
                settings.isMusicVisualizerOverlayEnabled() ? "ON ✓" : "OFF",
                settings.isMusicVisualizerOverlayEnabled());
        visMasterPill.setTextSize(11);
        visMasterPill.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 6),
                UiHelper.dp(this, 12), UiHelper.dp(this, 6));
        visMasterPill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean next = !settings.isMusicVisualizerOverlayEnabled();
                settings.setMusicVisualizerOverlayEnabled(next);
                styleStudioTogglePill(visMasterPill, next ? "ON ✓" : "OFF", next);
                syncMusicVirtualView();
                refreshHeaderState();
            }
        });
        visHdrRow.addView(visMasterPill);
        box.addView(visHdrRow);

        TextView sub = new TextView(this);
        sub.setText("Picking any style or color automatically activates live visualizer over your artwork.");
        sub.setTextColor(UiHelper.TEXT_SECONDARY);
        sub.setTextSize(11.5f);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = UiHelper.dp(this, 4);
        sLp.bottomMargin = UiHelper.dp(this, 10);
        sub.setLayoutParams(sLp);
        box.addView(sub);

        TextView lblModes = new TextView(this);
        lblModes.setText("Visualizer Style (" + VIS_MODE_NAMES.length + " Modes)");
        lblModes.setTextColor(UiHelper.TEXT_SECONDARY);
        lblModes.setTextSize(12);
        lblModes.setTypeface(null, Typeface.BOLD);
        box.addView(lblModes);

        final TextView[] modeBtns = new TextView[VIS_MODE_NAMES.length];
        for (int r = 0; r < (VIS_MODE_NAMES.length + 1) / 2; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.topMargin = UiHelper.dp(this, 6);
            row.setLayoutParams(rLp);
            for (int c = 0; c < 2; c++) {
                final int idx = r * 2 + c;
                if (idx >= VIS_MODE_NAMES.length) break;
                TextView p = UiHelper.makePill(this, (idx + 1) + ". " + VIS_MODE_NAMES[idx],
                        settings.getMusicVisStyle() == idx);
                p.setTextSize(11);
                p.setSingleLine(true);
                p.setPadding(UiHelper.dp(this, 6), UiHelper.dp(this, 8),
                        UiHelper.dp(this, 6), UiHelper.dp(this, 8));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (c == 1) lp.leftMargin = UiHelper.dp(this, 6);
                p.setLayoutParams(lp);
                modeBtns[idx] = p;
                p.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        settings.setMusicVisStyle(idx);
                        settings.setMusicVisualizerOverlayEnabled(true);
                        styleStudioTogglePill(visMasterPill, "ON ✓", true);
                        syncMusicVirtualView();
                        refreshHeaderState();
                        showHud("🌊 " + VIS_MODE_NAMES[idx]);
                        for (int k = 0; k < modeBtns.length; k++) {
                            boolean sel = (k == idx);
                            modeBtns[k].setTextColor(sel
                                    ? (UiHelper.isLightTheme(PlayerActivity.this) ? 0xFFFFFFFF : UiHelper.BG_DARK)
                                    : UiHelper.TEXT_SECONDARY);
                            modeBtns[k].setBackground(sel
                                    ? UiHelper.roundRectPx(PlayerActivity.this, UiHelper.ACCENT, 18)
                                    : UiHelper.borderedRectPx(PlayerActivity.this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 18));
                        }
                    }
                });
                row.addView(p);
            }
            box.addView(row);
        }

        TextView lblCol = new TextView(this);
        lblCol.setText("Visualizer Color Palette");
        lblCol.setTextColor(UiHelper.TEXT_SECONDARY);
        lblCol.setTextSize(12);
        lblCol.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams lcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lcLp.topMargin = UiHelper.dp(this, 12);
        lblCol.setLayoutParams(lcLp);
        box.addView(lblCol);

        final TextView[] colBtns = new TextView[VIS_COLOR_NAMES.length];
        for (int r = 0; r < 2; r++) {
            LinearLayout crow = new LinearLayout(this);
            crow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.topMargin = UiHelper.dp(this, 6);
            crow.setLayoutParams(rLp);
            for (int c = 0; c < 3; c++) {
                final int cIdx = r * 3 + c;
                TextView p = UiHelper.makePill(this, VIS_COLOR_NAMES[cIdx],
                        settings.getMusicVisColorTheme() == cIdx);
                p.setTextSize(10.5f);
                p.setSingleLine(true);
                p.setPadding(UiHelper.dp(this, 4), UiHelper.dp(this, 7),
                        UiHelper.dp(this, 4), UiHelper.dp(this, 7));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (c > 0) lp.leftMargin = UiHelper.dp(this, 5);
                p.setLayoutParams(lp);
                colBtns[cIdx] = p;
                p.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        settings.setMusicVisColorTheme(cIdx);
                        settings.setMusicVisualizerOverlayEnabled(true);
                        styleStudioTogglePill(visMasterPill, "ON ✓", true);
                        syncMusicVirtualView();
                        refreshHeaderState();
                        showHud("🎨 Palette: " + VIS_COLOR_NAMES[cIdx]);
                        for (int k = 0; k < colBtns.length; k++) {
                            boolean sel = (k == cIdx);
                            colBtns[k].setTextColor(sel
                                    ? (UiHelper.isLightTheme(PlayerActivity.this) ? 0xFFFFFFFF : UiHelper.BG_DARK)
                                    : UiHelper.TEXT_SECONDARY);
                            colBtns[k].setBackground(sel
                                    ? UiHelper.roundRectPx(PlayerActivity.this, UiHelper.ACCENT, 18)
                                    : UiHelper.borderedRectPx(PlayerActivity.this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 18));
                        }
                    }
                });
                crow.addView(p);
            }
            box.addView(crow);
        }

        final TextView intTv = new TextView(this);
        intTv.setText("Beat Reactivity & Glow: " + settings.getMusicVisIntensity() + "%");
        intTv.setTextColor(UiHelper.TEXT_SECONDARY);
        intTv.setTextSize(12);
        intTv.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams itLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        itLp.topMargin = UiHelper.dp(this, 12);
        intTv.setLayoutParams(itLp);
        box.addView(intTv);

        SeekBar intBar = new SeekBar(this);
        intBar.setMax(110); // 50..160
        intBar.setProgress(Math.max(0, Math.min(110, settings.getMusicVisIntensity() - 50)));
        intBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                int val = 50 + progress;
                intTv.setText("Beat Reactivity & Glow: " + val + "%");
                if (fromUser) {
                    settings.setMusicVisIntensity(val);
                    if (!settings.isMusicVisualizerOverlayEnabled()) {
                        settings.setMusicVisualizerOverlayEnabled(true);
                        styleStudioTogglePill(visMasterPill, "ON ✓", true);
                        refreshHeaderState();
                    }
                    syncMusicVirtualView();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        box.addView(intBar);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(scroll).create();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        Button doneBtn = new Button(this);
        doneBtn.setText("Done");
        doneBtn.setAllCaps(false);
        doneBtn.setTextColor(UiHelper.isLightTheme(this) ? 0xFFFFFFFF : UiHelper.BG_DARK);
        doneBtn.setBackground(UiHelper.roundRectPx(this, UiHelper.ACCENT, 12));
        LinearLayout.LayoutParams dbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 40));
        dbLp.topMargin = UiHelper.dp(this, 12);
        doneBtn.setLayoutParams(dbLp);
        doneBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
        box.addView(doneBtn);
        dlg.show();
    }

    private void showMoodSpeedPitchDialog() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_MODAL, UiHelper.ACCENT_DIM, 1, 18));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 16);
        box.setPadding(pad, pad, pad, pad);
        scroll.addView(box);

        TextView head = new TextView(this);
        head.setText("🎛 Speed, Pitch & Mood Studio");
        head.setTextColor(UiHelper.TEXT_PRIMARY);
        head.setTextSize(17);
        head.setTypeface(null, Typeface.BOLD);
        box.addView(head);

        final TextView liveTv = new TextView(this);
        float initSpd = SPEEDS[Math.max(0, Math.min(SPEEDS.length - 1, speedIndex))];
        liveTv.setText(String.format(Locale.US, "Speed: %.2fx  •  Pitch: %.2fx  •  Reverb: %s",
                initSpd, currentPitch, DolbyAudioEngine.REVERB_LABELS[activeAtmosEngine().getReverbIndex()]));
        liveTv.setTextColor(UiHelper.ACCENT);
        liveTv.setTextSize(12);
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lLp.topMargin = UiHelper.dp(this, 4);
        lLp.bottomMargin = UiHelper.dp(this, 10);
        liveTv.setLayoutParams(lLp);
        box.addView(liveTv);

        final float[] liveSpd = {initSpd};
        final float[] livePch = {currentPitch};

        final SeekBar spdBar = new SeekBar(this);
        spdBar.setMax(150); // 0.50 .. 2.00
        spdBar.setProgress(Math.max(0, Math.min(150, Math.round((initSpd - 0.5f) * 100f))));

        final SeekBar pchBar = new SeekBar(this);
        pchBar.setMax(90); // 0.60 .. 1.50
        pchBar.setProgress(Math.max(0, Math.min(90, Math.round((currentPitch - 0.6f) * 100f))));

        final String[] moodLabels = {
                "Normal 1.0x", "🌙 Slowed + Reverb", "☕ Lo-Fi 0.88x", "🌆 Vaporwave",
                "⚡ Nightcore", "🎙 Deep Vocal", "🔥 Gym 1.12x"
        };
        final float[][] moodVals = {
                {1.0f, 1.0f, 0f},
                {0.85f, 0.90f, 2f},
                {0.88f, 0.94f, 1f},
                {0.80f, 0.82f, 3f},
                {1.18f, 1.16f, 0f},
                {0.94f, 0.86f, 1f},
                {1.12f, 1.04f, 0f}
        };

        for (int r = 0; r < 2; r++) {
            LinearLayout mrow = new LinearLayout(this);
            mrow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.topMargin = UiHelper.dp(this, 5);
            mrow.setLayoutParams(rLp);
            int start = r == 0 ? 0 : 4;
            int end = r == 0 ? 4 : moodLabels.length;
            for (int m = start; m < end; m++) {
                final int mIdx = m;
                TextView mp = UiHelper.makePill(this, moodLabels[m], false);
                mp.setTextSize(10f);
                mp.setSingleLine(true);
                mp.setPadding(UiHelper.dp(this, 4), UiHelper.dp(this, 7),
                        UiHelper.dp(this, 4), UiHelper.dp(this, 7));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (m > start) lp.leftMargin = UiHelper.dp(this, 4);
                mp.setLayoutParams(lp);
                mp.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        DolbyAudioEngine eng = activeAtmosEngine();
                        liveSpd[0] = moodVals[mIdx][0];
                        livePch[0] = moodVals[mIdx][1];
                        int revIdx = (int) moodVals[mIdx][2];
                        if (revIdx > 0) eng.setAtmosEnabled(true);
                        eng.setReverbIndex(revIdx);
                        currentPitch = livePch[0];
                        settings.setAudioPitch(currentPitch);
                        spdBar.setProgress(Math.max(0, Math.min(150, Math.round((liveSpd[0] - 0.5f) * 100f))));
                        pchBar.setProgress(Math.max(0, Math.min(90, Math.round((livePch[0] - 0.6f) * 100f))));
                        applyDirectSpeedPitch(liveSpd[0], livePch[0]);
                        liveTv.setText(String.format(Locale.US, "Speed: %.2fx  •  Pitch: %.2fx  •  Reverb: %s",
                                liveSpd[0], livePch[0], DolbyAudioEngine.REVERB_LABELS[revIdx]));
                        refreshHeaderState();
                    }
                });
                mrow.addView(mp);
            }
            box.addView(mrow);
        }

        TextView spdLbl = new TextView(this);
        spdLbl.setText("Fine-Tune Tempo Speed (0.50x – 2.00x)");
        spdLbl.setTextColor(UiHelper.TEXT_SECONDARY);
        spdLbl.setTextSize(11.5f);
        LinearLayout.LayoutParams slLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slLp.topMargin = UiHelper.dp(this, 12);
        spdLbl.setLayoutParams(slLp);
        box.addView(spdLbl);
        spdBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                if (!fromUser) return;
                liveSpd[0] = 0.50f + (p / 100f);
                applyDirectSpeedPitch(liveSpd[0], livePch[0]);
                liveTv.setText(String.format(Locale.US, "Speed: %.2fx  •  Pitch: %.2fx  •  Reverb: %s",
                        liveSpd[0], livePch[0], DolbyAudioEngine.REVERB_LABELS[activeAtmosEngine().getReverbIndex()]));
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        box.addView(spdBar);

        TextView pchLbl = new TextView(this);
        pchLbl.setText("Fine-Tune Audio Pitch (0.60x – 1.50x)");
        pchLbl.setTextColor(UiHelper.TEXT_SECONDARY);
        pchLbl.setTextSize(11.5f);
        LinearLayout.LayoutParams plLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plLp.topMargin = UiHelper.dp(this, 8);
        pchLbl.setLayoutParams(plLp);
        box.addView(pchLbl);
        pchBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                if (!fromUser) return;
                livePch[0] = 0.60f + (p / 100f);
                currentPitch = livePch[0];
                settings.setAudioPitch(currentPitch);
                applyDirectSpeedPitch(liveSpd[0], livePch[0]);
                liveTv.setText(String.format(Locale.US, "Speed: %.2fx  •  Pitch: %.2fx  •  Reverb: %s",
                        liveSpd[0], livePch[0], DolbyAudioEngine.REVERB_LABELS[activeAtmosEngine().getReverbIndex()]));
                refreshHeaderState();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        box.addView(pchBar);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(scroll).create();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        Button closeBtn = new Button(this);
        closeBtn.setText("Done");
        closeBtn.setAllCaps(false);
        closeBtn.setTextColor(UiHelper.isLightTheme(this) ? 0xFFFFFFFF : UiHelper.BG_DARK);
        closeBtn.setBackground(UiHelper.roundRectPx(this, UiHelper.ACCENT, 12));
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 40));
        cbLp.topMargin = UiHelper.dp(this, 12);
        closeBtn.setLayoutParams(cbLp);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
        box.addView(closeBtn);
        dlg.show();
    }

    private void showLyricsAndCodecDialog() {
        if (currentIndex < 0 || currentIndex >= queueUris.size()) return;
        final String uriStr = queueUris.get(currentIndex);
        final String title = queueTitles.get(currentIndex);
        final String artist = currentIndex < queueArtists.size() ? queueArtists.get(currentIndex) : "Unknown";

        StringBuilder info = new StringBuilder();
        info.append("Track: ").append(title).append("\nArtist: ").append(artist);
        UniversalPlayer active = activePlayer();
        if (active != null && active.isPrepared()) {
            info.append("\n").append(active.getDetailedCodecInfo());
        }
        MediaExtractor mex = new MediaExtractor();
        String foundPath = null;
        if (!UniversalPlayer.isHttpStream(uriStr)) {
            try {
                Uri u = Uri.parse(uriStr);
                if ("file".equalsIgnoreCase(u.getScheme())) foundPath = u.getPath();
                mex.setDataSource(this, u, null);
                for (int i = 0; i < mex.getTrackCount(); i++) {
                    MediaFormat fmt = mex.getTrackFormat(i);
                    String mime = fmt.getString(MediaFormat.KEY_MIME);
                    if (mime != null && mime.startsWith("audio/")) {
                        int sr = fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE) ? fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) : 0;
                        int ch = fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT) ? fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : 0;
                        int br = fmt.containsKey(MediaFormat.KEY_BIT_RATE) ? fmt.getInteger(MediaFormat.KEY_BIT_RATE) : 0;
                        info.append("\nCodec: ").append(mime.replace("audio/", "").toUpperCase(Locale.US));
                        if (sr > 0) info.append(" • ").append(sr).append(" Hz");
                        if (ch > 0) info.append(" • ").append(ch == 2 ? "Stereo (2ch)" : (ch == 1 ? "Mono" : ch + "ch"));
                        if (br > 0) info.append(" • ").append(br / 1000).append(" kbps");
                        break;
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                try { mex.release(); } catch (Throwable ignored) {}
            }
        } else {
            try { mex.release(); } catch (Throwable ignored) {}
        }

        // Look for matching .lrc lyrics file alongside audio path
        String lrcText = null;
        if (foundPath != null) {
            int dot = foundPath.lastIndexOf('.');
            if (dot > 0) {
                File lrcFile = new File(foundPath.substring(0, dot) + ".lrc");
                if (lrcFile.exists() && lrcFile.length() > 0 && lrcFile.length() < 200_000) {
                    try (BufferedReader br = new BufferedReader(new FileReader(lrcFile))) {
                        StringBuilder sb = new StringBuilder();
                        String ln;
                        while ((ln = br.readLine()) != null) sb.append(ln).append("\n");
                        lrcText = sb.toString().trim();
                    } catch (Throwable ignored) {}
                }
            }
        }

        info.append("\n\n--- Lyrics ---\n");
        info.append(lrcText != null && !lrcText.isEmpty()
                ? lrcText
                : "No local .lrc lyric file found beside this song.\nTap 'Load .lrc File' below to browse lyrics from phone.");

        new AlertDialog.Builder(this)
                .setTitle("🎤 Lyrics & Audio Specs")
                .setMessage(info.toString())
                .setNeutralButton("Load .lrc File", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        openLyricsPicker();
                    }
                })
                .setNegativeButton("🏷 Edit Tags", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        openEditTagsDialog(false);
                    }
                })
                .setPositiveButton("Close", null)
                .show();
    }

    private void toggle8dOrbit() {
        boolean next = !settings.isSpatial8dEnabled();
        settings.setSpatial8dEnabled(next);
        spatial8dEnabled = next;
        MusicPlaybackService svc = MusicPlaybackService.getInstance();
        if (svc != null && isServiceAudioActive()) {
            svc.setSpatial8dEnabled(next);
        } else {
            DolbyAudioEngine eng = activeAtmosEngine();
            eng.setSpatial8dMode(next);
            if (!next) eng.setSpatialPan(1.0f, 1.0f);
            UniversalPlayer mp = activePlayer();
            if (mp != null) eng.applySpeakerBalance(mp);
            if (next) {
                handler.removeCallbacks(eqVisRunnable);
                handler.post(eqVisRunnable);
            }
        }
        refreshHeaderState();
        showHud(next ? "🌌 8D Spatial Orbit Active (360° Headstage)" : "🌌 8D Spatial Orbit Off");
    }

    private void openLyricsPicker() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, REQ_PICK_LRC);
        } catch (Throwable t) {
            Toast.makeText(this, "No file picker available", Toast.LENGTH_SHORT).show();
        }
    }

    private void showChaptersDialog() {
        UniversalPlayer mp = activePlayer();
        final List<UniversalPlayer.TrackOption> chaps = (mp != null) ? mp.getChapters() : new ArrayList<UniversalPlayer.TrackOption>();
        if (chaps.isEmpty()) {
            Toast.makeText(this, "No embedded chapters in this video", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[chaps.size()];
        int sel = 0;
        for (int i = 0; i < chaps.size(); i++) {
            labels[i] = chaps.get(i).label;
            if (chaps.get(i).selected) sel = i;
        }
        new AlertDialog.Builder(this)
                .setTitle("📑 Video Chapters (" + chaps.size() + ")")
                .setSingleChoiceItems(labels, sel, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        UniversalPlayer p = activePlayer();
                        if (p != null && p.jumpToChapter(chaps.get(which).id)) {
                            showHud("📑 " + chaps.get(which).label);
                        }
                        dialog.dismiss();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }


    private void cycleStudioCover() {
        int next = (settings.getStudioCoverIndex() + 1) % SettingsStore.STUDIO_COVERS.length;
        settings.setStudioCoverIndex(next);
        Bitmap bmp = loadAssetBitmap(SettingsStore.STUDIO_COVERS[next], 2);
        if (bmp != null) {
            if (musicFallbackArtIv != null) musicFallbackArtIv.setImageBitmap(bmp);
            if (musicCenterFallbackIv != null) musicCenterFallbackIv.setImageBitmap(bmp);
        }
        showHud("🎨 Studio Cover #" + (next + 1));
    }

    private void switchVideoToAudioOnly() {
        if (currentIndex < 0 || currentIndex >= queueIsAudio.size() || isCurrentAudio()) return;
        setQuickToolsOpen(false);
        queueIsAudio.set(currentIndex, true);
        if (videoTextureView != null) {
            videoTextureView.setAlpha(0f);
            videoTextureView.setVisibility(View.GONE);
        }
        if (bottomActionRow != null) bottomActionRow.setVisibility(View.GONE);
        if (centerControls != null) centerControls.setVisibility(View.GONE);
        playAtIndex(currentIndex);
        updateAudioOrientationLayout(getResources().getConfiguration());
        showHud("🎧 Audio-Only Background Mode");
    }

    private void setQuickToolsOpen(boolean open) {
        if (isCurrentAudio() || isInPipMode()) open = false;
        quickToolsOpen = open;
        if (quickToolsBackdrop != null) {
            quickToolsBackdrop.setVisibility(open ? View.VISIBLE : View.GONE);
        }
        if (quickToolsPopover != null) {
            quickToolsPopover.animate().cancel();
            if (open) {
                if (quickToolsBackdrop != null) quickToolsBackdrop.bringToFront();
                quickToolsPopover.bringToFront();
                if (videoQuickBar != null) videoQuickBar.setVisibility(View.VISIBLE);
                quickToolsPopover.setVisibility(View.VISIBLE);
                quickToolsPopover.setAlpha(0f);
                quickToolsPopover.setScaleX(0.95f);
                quickToolsPopover.setScaleY(0.95f);
                quickToolsPopover.setTranslationY(UiHelper.dp(this, 12));
                quickToolsPopover.animate()
                        .alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                        .setDuration(190)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator())
                        .start();
                handler.removeCallbacks(hideControlsRunnable);
            } else if (quickToolsPopover.getVisibility() == View.VISIBLE) {
                quickToolsPopover.animate()
                        .alpha(0f).scaleX(0.96f).scaleY(0.96f)
                        .translationY(UiHelper.dp(this, 8))
                        .setDuration(130)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator())
                        .withEndAction(new Runnable() {
                            @Override public void run() {
                                quickToolsPopover.setVisibility(View.GONE);
                                quickToolsPopover.setAlpha(1f);
                                quickToolsPopover.setScaleX(1f);
                                quickToolsPopover.setScaleY(1f);
                                quickToolsPopover.setTranslationY(0f);
                            }
                        }).start();
                if (controlsVisible) scheduleHideControls();
            }
        }
        if (quickToolsTriggerBtn != null) {
            quickToolsTriggerBtn.setAlpha(open ? 1f : 0.92f);
        }
    }

    private Bitmap createBlurredBackdrop(Bitmap src) {
        if (src == null || src.isRecycled()) return null;
        if (src == lastBlurredSrc && lastBlurredBmp != null && !lastBlurredBmp.isRecycled()) {
            return lastBlurredBmp;
        }
        try {
            int w = 48, h = 48;
            Bitmap small = Bitmap.createScaledBitmap(src, w, h, true);
            Bitmap out = small.copy(Bitmap.Config.ARGB_8888, true);
            if (small != src) small.recycle();
            int[] px = new int[w * h];
            int[] tmp = new int[w * h];
            out.getPixels(px, 0, w, 0, 0, w, h);
            for (int pass = 0; pass < 3; pass++) {
                // Horizontal box blur (radius 2)
                for (int y = 0; y < h; y++) {
                    int row = y * w;
                    for (int x = 0; x < w; x++) {
                        int r = 0, g = 0, b = 0, cnt = 0;
                        for (int dx = -2; dx <= 2; dx++) {
                            int nx = x + dx;
                            if (nx < 0) nx = 0;
                            else if (nx >= w) nx = w - 1;
                            int c = px[row + nx];
                            r += (c >> 16) & 0xFF;
                            g += (c >> 8) & 0xFF;
                            b += c & 0xFF;
                            cnt++;
                        }
                        tmp[row + x] = 0xFF000000 | ((r / cnt) << 16) | ((g / cnt) << 8) | (b / cnt);
                    }
                }
                // Vertical box blur (radius 2)
                for (int x = 0; x < w; x++) {
                    for (int y = 0; y < h; y++) {
                        int r = 0, g = 0, b = 0, cnt = 0;
                        for (int dy = -2; dy <= 2; dy++) {
                            int ny = y + dy;
                            if (ny < 0) ny = 0;
                            else if (ny >= h) ny = h - 1;
                            int c = tmp[ny * w + x];
                            r += (c >> 16) & 0xFF;
                            g += (c >> 8) & 0xFF;
                            b += c & 0xFF;
                            cnt++;
                        }
                        px[y * w + x] = 0xFF000000 | ((r / cnt) << 16) | ((g / cnt) << 8) | (b / cnt);
                    }
                }
            }
            out.setPixels(px, 0, w, 0, 0, w, h);
            lastBlurredSrc = src;
            lastBlurredBmp = out;
            return out;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void handleAbLoopTap() {
        UniversalPlayer mp = activePlayer();
        if (!activePrepared() || mp == null) return;
        int pos = Math.max(0, mp.getCurrentPosition());
        if (abLoopStartMs < 0) {
            abLoopStartMs = pos;
            abLoopEndMs = -1;
            showHud("🔁 Point A set at " + VideoItem.formatDuration(pos));
        } else if (abLoopEndMs < 0) {
            if (pos <= abLoopStartMs + 1000) {
                Toast.makeText(this, "Point B must be after Point A", Toast.LENGTH_SHORT).show();
                return;
            }
            abLoopEndMs = pos;
            showHud("🔁 Looping " + VideoItem.formatDuration(abLoopStartMs) + " – " + VideoItem.formatDuration(abLoopEndMs));
        } else {
            abLoopStartMs = -1;
            abLoopEndMs = -1;
            showHud("🔁 A-B Loop Cleared");
        }
    }

    private static final int GLYPH_BACK = 1;
    private static final int GLYPH_PIP = 2;
    private static final int GLYPH_STAR_OUTLINE = 3;
    private static final int GLYPH_STAR_FILLED = 4;
    private static final int GLYPH_SLEEP = 5;
    private static final int GLYPH_QUEUE = 6;
    private static final int GLYPH_MORE = 7;
    private static final int GLYPH_PREV = 8;
    private static final int GLYPH_NEXT = 9;
    private static final int GLYPH_REW10 = 10;
    private static final int GLYPH_FWD10 = 11;
    private static final int GLYPH_PLAY = 12;
    private static final int GLYPH_PAUSE = 13;
    private static final int GLYPH_LOCK = 14;
    private static final int GLYPH_ROTATE = 15;
    private static final int GLYPH_AUDIO = 16;
    private static final int GLYPH_SUB = 17;
    private static final int GLYPH_SPEED = 18;
    private static final int GLYPH_ENHANCE = 19;
    private static final int GLYPH_HEART = 20;
    private static final int GLYPH_HEART_FILLED = 21;
    private static final int GLYPH_QUOTES = 22;
    private static final int GLYPH_EQ_SLIDERS = 23;
    private static final int GLYPH_SHUFFLE = 24;
    private static final int GLYPH_REPEAT = 25;
    private static final int GLYPH_REPEAT_ONE = 26;
    private static final int GLYPH_CAST = 27;

    private TextView makeHeroActionCircleBtn(int glyph, int sizeDp, int tintColor) {
        TextView tv = new TextView(this);
        tv.setGravity(Gravity.CENTER);
        tv.setLayoutParams(new LinearLayout.LayoutParams(
                UiHelper.dp(this, sizeDp), UiHelper.dp(this, sizeDp)));
        tv.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(30, 255, 255, 255), Color.argb(24, 255, 255, 255), 1, sizeDp / 2));
        setButtonGlyph(tv, glyph, Math.max(18, Math.round(sizeDp * 0.41f)), tintColor);
        return tv;
    }

    private TextView makeUtilityCardBtn(int glyph) {
        TextView tv = new TextView(this);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(26, 255, 255, 255), Color.argb(20, 255, 255, 255), 1, 16));
        setCenteredCardGlyph(tv, glyph, 20, Color.parseColor("#E5DED8"));
        tv.setPadding(0, 0, 0, 0);
        return tv;
    }

    private void setCenteredCardGlyph(TextView tv, int glyph, int sizeDp, int tintColor) {
        if (tv == null) return;
        Drawable g = new PlayerGlyphDrawable(this, glyph, sizeDp, tintColor);
        g.setBounds(0, 0, g.getIntrinsicWidth(), g.getIntrinsicHeight());
        tv.setCompoundDrawables(null, null, null, null);
        SpannableStringBuilder ssb = new SpannableStringBuilder(" ");
        ssb.setSpan(new ImageSpan(g, ImageSpan.ALIGN_CENTER), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        tv.setText(ssb);
        tv.setGravity(Gravity.CENTER);
    }

    private View makeUtilityDot(int color) {
        View dot = new View(this);
        int sz = UiHelper.dp(this, 5);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                sz, sz, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lp.bottomMargin = UiHelper.dp(this, 5);
        dot.setLayoutParams(lp);
        dot.setBackground(UiHelper.roundRectPx(this, color, 4));
        dot.setVisibility(View.GONE);
        return dot;
    }

    private void attachPressFeedback(final View v) {
        if (v == null) return;
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View view, MotionEvent ev) {
                int a = ev.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    view.animate().cancel();
                    view.animate().scaleX(0.94f).scaleY(0.94f).setDuration(75).start();
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    view.animate().cancel();
                    view.animate().scaleX(1f).scaleY(1f).setDuration(110).start();
                }
                return false;
            }
        });
    }

    private void enableBlackoutMode() {
        if (isCurrentAudio() || blackoutOverlay == null) return;
        isBlackoutMode = true;
        setControlsVisible(false);
        blackoutOverlay.setVisibility(View.VISIBLE);
        if (blackoutHintTv != null) {
            blackoutHintTv.animate().cancel();
            blackoutHintTv.setAlpha(1f);
            blackoutHintTv.animate().alpha(0.18f).setStartDelay(2200).setDuration(700).start();
        }
    }

    private void disableBlackoutMode() {
        isBlackoutMode = false;
        if (blackoutOverlay != null) blackoutOverlay.setVisibility(View.GONE);
        setControlsVisible(true);
        scheduleHideControls();
        showHud("☀ Screen Restored");
    }

    private void applyAdaptiveMusicBackdrop(Bitmap bmp) {
        final boolean amoled = UiHelper.isPureBlackAmoled(this);
        final boolean dynamicOn = settings != null && settings.isDynamicArtThemeEnabled();
        int darkTone = amoled ? Color.BLACK : Color.parseColor("#18100C");
        int accentTone = UiHelper.ACCENT;
        if (dynamicOn && bmp != null && !bmp.isRecycled()) {
            try {
                Bitmap tiny = Bitmap.createScaledBitmap(bmp, 12, 12, true);
                long rSum = 0, gSum = 0, bSum = 0, wSum = 0;
                for (int y = 2; y < 12; y++) {
                    for (int x = 0; x < 12; x++) {
                        int px = tiny.getPixel(x, y);
                        int r = Color.red(px), g = Color.green(px), b = Color.blue(px);
                        int maxC = Math.max(r, Math.max(g, b));
                        int minC = Math.min(r, Math.min(g, b));
                        int w = 2 + (maxC - minC) / 24 + (y >= 7 ? 3 : 0);
                        rSum += (long) r * w;
                        gSum += (long) g * w;
                        bSum += (long) b * w;
                        wSum += w;
                    }
                }
                if (tiny != bmp) tiny.recycle();
                if (wSum > 0) {
                    int avgR = (int) (rSum / wSum);
                    int avgG = (int) (gSum / wSum);
                    int avgB = (int) (bSum / wSum);
                    float[] hsv = new float[3];
                    Color.RGBToHSV(avgR, avgG, avgB, hsv);
                    float[] accentHsv = new float[]{hsv[0], Math.min(0.82f, Math.max(0.45f, hsv[1] * 1.25f)), 0.90f};
                    accentTone = Color.HSVToColor(accentHsv);
                    hsv[1] = Math.min(0.68f, hsv[1] * 1.15f);
                    hsv[2] = amoled ? Math.min(0.08f, Math.max(0.03f, hsv[2] * 0.14f))
                            : Math.min(0.16f, Math.max(0.08f, hsv[2] * 0.24f));
                    int extracted = Color.HSVToColor(hsv);
                    darkTone = amoled ? UiHelper.blendColor(Color.BLACK, extracted, 0.45f)
                            : UiHelper.blendColor(Color.parseColor("#0D0907"), extracted, 0.72f);
                }
            } catch (Throwable ignored) {}
        }
        final boolean blurredOn = settings == null || settings.isBlurredAudioBackdropEnabled();
        final boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        Bitmap blurredBmp = (blurredOn && bmp != null && !bmp.isRecycled()) ? createBlurredBackdrop(bmp) : null;
        if (musicFallbackArtIv != null) {
            if (blurredBmp != null) {
                musicFallbackArtIv.setImageBitmap(blurredBmp);
                musicFallbackArtIv.setAlpha(amoled ? 0.28f : 0.48f);
            } else {
                musicFallbackArtIv.setAlpha(amoled ? 0.14f : 0.24f);
            }
        }
        if (musicArtIv != null) {
            if (blurredBmp != null) {
                musicArtIv.setImageBitmap(blurredBmp);
                musicArtIv.setAlpha(amoled ? 0.18f : 0.30f);
            } else {
                musicArtIv.setAlpha(amoled ? 0.12f : 0.20f);
            }
            if (Build.VERSION.SDK_INT >= 31) {
                try { musicArtIv.setRenderEffect(null); } catch (Throwable ignored) {}
            }
        }
        musicAdaptiveAccentColor = accentTone;
        if (musicArtFrameBorder != null) {
            musicArtFrameBorder.setBackground(UiHelper.borderedRectPx(
                    this, Color.TRANSPARENT, UiHelper.withAlpha(accentTone, 96), 1, 24));
        }
        if (musicPlayPauseBtn != null) {
            try {
                // Sculpted adaptive-accent frosted capsule harmonizing seamlessly with album artwork
                GradientDrawable ppGrad = new GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        new int[]{UiHelper.withAlpha(accentTone, 196),
                                UiHelper.withAlpha(UiHelper.blendColor(accentTone, Color.parseColor("#6366F1"), 0.55f), 210)});
                ppGrad.setCornerRadius(UiHelper.dp(this, 26));
                ppGrad.setStroke(UiHelper.dp(this, 1), Color.argb(105, 255, 255, 255));
                musicPlayPauseBtn.setBackground(ppGrad);
            } catch (Throwable ignored) {}
        }
        musicAdaptiveDarkColor = darkTone;
        if (musicCardView != null) musicCardView.setBackgroundColor(darkTone);
        if (musicStageFrame != null) musicStageFrame.setBackgroundColor(Color.TRANSPARENT);
        // Issue #64: Preserve rounded dark backing & outline on musicCenterArtCard (do NOT reset to rectangular TRANSPARENT!)
        if (musicCenterArtCard != null) {
            musicCenterArtCard.setBackground(UiHelper.roundRectPx(this, Color.parseColor("#0B0E14"), 24));
            applyRoundedOutline(musicCenterArtCard, UiHelper.dp(this, 24));
        }
        if (musicInfoDeck != null) {
            musicInfoDeck.setBackground(UiHelper.borderedRectPx(
                    this,
                    blurredOn ? UiHelper.withAlpha(darkTone, land ? 175 : 186) : darkTone,
                    UiHelper.withAlpha(accentTone, 70), 1, land ? 24 : 26));
        }
        if (musicBottomScrim != null) {
            if (land) {
                musicBottomScrim.setVisibility(View.GONE);
            } else {
                musicBottomScrim.setVisibility(View.VISIBLE);
                int scrimBase = UiHelper.blendColor(darkTone, Color.BLACK, 0.25f);
                GradientDrawable sg = new GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{
                                Color.TRANSPARENT,
                                UiHelper.withAlpha(scrimBase, 42),
                                UiHelper.withAlpha(scrimBase, 128)
                        });
                float sr = UiHelper.dp(this, 24);
                sg.setCornerRadii(new float[]{0, 0, 0, 0, sr, sr, sr, sr});
                musicBottomScrim.setBackground(sg);
            }
        }
        if (musicVirtualView != null) musicVirtualView.bringToFront();
    }

    /** Sleek Cinema SeekBar: thin rounded glowing track, translucent bg, crisp circular thumb. */
    private void styleCinemaSeekBar(SeekBar sb, int accentColor) {
        if (sb == null) return;
        try {
            int trackH = UiHelper.dp(this, 4);
            int rad = UiHelper.dp(this, 2);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.argb(72, 255, 255, 255));
            bg.setCornerRadius(rad);

            GradientDrawable sec = new GradientDrawable();
            sec.setColor(Color.argb(115, 255, 255, 255));
            sec.setCornerRadius(rad);

            GradientDrawable prog = new GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{accentColor, UiHelper.blendColor(accentColor, Color.WHITE, 0.28f)});
            prog.setCornerRadius(rad);

            android.graphics.drawable.LayerDrawable ld = new android.graphics.drawable.LayerDrawable(new Drawable[]{
                    bg,
                    new android.graphics.drawable.ClipDrawable(sec, Gravity.LEFT, android.graphics.drawable.ClipDrawable.HORIZONTAL),
                    new android.graphics.drawable.ClipDrawable(prog, Gravity.LEFT, android.graphics.drawable.ClipDrawable.HORIZONTAL)
            });
            ld.setId(0, android.R.id.background);
            ld.setId(1, android.R.id.secondaryProgress);
            ld.setId(2, android.R.id.progress);
            if (Build.VERSION.SDK_INT >= 23) {
                ld.setLayerHeight(0, trackH);
                ld.setLayerHeight(1, trackH);
                ld.setLayerHeight(2, trackH);
                ld.setLayerGravity(0, Gravity.CENTER_VERTICAL);
                ld.setLayerGravity(1, Gravity.CENTER_VERTICAL);
                ld.setLayerGravity(2, Gravity.CENTER_VERTICAL);
            }
            sb.setProgressDrawable(ld);

            GradientDrawable thumb = new GradientDrawable();
            thumb.setShape(GradientDrawable.OVAL);
            int thSz = UiHelper.dp(this, 14);
            thumb.setSize(thSz, thSz);
            thumb.setColor(Color.WHITE);
            thumb.setStroke(UiHelper.dp(this, 2), accentColor);
            sb.setThumb(thumb);
            sb.setThumbOffset(0);
            sb.setMinimumHeight(UiHelper.dp(this, 28));
            sb.setPadding(UiHelper.dp(this, 8), 0, UiHelper.dp(this, 8), 0);
            sb.setSplitTrack(false);
        } catch (Throwable ignored) {}
    }

    private void probeMusicCodecBadgeAsync(final String uriStr) {
        if (uriStr == null || uriStr.isEmpty() || uriStr.equals(lastProbedAudioUri)) return;
        lastProbedAudioUri = uriStr;
        musicResolvedCodecLabel = "Audio • HD";
        updateMusicCodecPillText();
        if (UniversalPlayer.isHttpStream(uriStr)) {
            musicResolvedCodecLabel = "Stream • HD";
            updateMusicCodecPillText();
            return;
        }
        previewExecutor.execute(new Runnable() {
            @Override public void run() {
                String resolved = "Audio • HD";
                MediaExtractor mex = new MediaExtractor();
                try {
                    mex.setDataSource(PlayerActivity.this, Uri.parse(uriStr), null);
                    for (int i = 0; i < mex.getTrackCount(); i++) {
                        MediaFormat fmt = mex.getTrackFormat(i);
                        String mime = fmt.getString(MediaFormat.KEY_MIME);
                        if (mime != null && mime.startsWith("audio/")) {
                            String rawC = mime.replace("audio/", "").toUpperCase(Locale.US);
                            if (rawC.contains("MPEG")) rawC = "MP3";
                            else if (rawC.contains("MP4A") || rawC.contains("AAC")) rawC = "AAC";
                            else if (rawC.contains("FLAC")) rawC = "FLAC";
                            else if (rawC.contains("OPUS")) rawC = "OPUS";
                            else if (rawC.contains("RAW")) rawC = "WAV";
                            int br = fmt.containsKey(MediaFormat.KEY_BIT_RATE) ? fmt.getInteger(MediaFormat.KEY_BIT_RATE) : 0;
                            int sr = fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE) ? fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) : 0;
                            if ("FLAC".equals(rawC) || "ALAC".equals(rawC) || "WAV".equals(rawC)) {
                                resolved = rawC + (sr >= 48000 ? " • Hi-Res" : " • Lossless");
                            } else if (br > 0) {
                                int kbps = Math.max(64, Math.round(br / 1000f));
                                resolved = rawC + " • " + kbps + " kbps";
                            } else if (sr > 0) {
                                resolved = rawC + " • " + (sr / 1000) + " kHz";
                            } else {
                                resolved = rawC + " • HD";
                            }
                            break;
                        }
                    }
                } catch (Throwable ignored) {
                } finally {
                    try { mex.release(); } catch (Throwable ignored) {}
                }
                final String finalLabel = resolved;
                handler.post(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        if (uriStr.equals(lastProbedAudioUri)) {
                            musicResolvedCodecLabel = finalLabel;
                            updateMusicCodecPillText();
                        }
                    }
                });
            }
        });
    }

    private void updateMusicCodecPillText() {
        if (musicCodecPillTv == null || !isCurrentAudio()) return;
        DolbyAudioEngine eng = activeAtmosEngine();
        DolbyAudioEngine.OutputRouteInfo route = eng.getActiveOutputRoute();
        String prefix = route.isBluetooth ? "BT • " : (route.isHeadphones ? "Wired • " : "");
        musicCodecPillTv.setText(prefix + musicResolvedCodecLabel + "  ›");
    }

    private void showMusicStudioControlSheet() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_MODAL, Color.argb(65, 255, 255, 255), 1, 22));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 16);
        box.setPadding(pad, pad, pad, pad);
        scroll.addView(box);

        final DolbyAudioEngine eng = activeAtmosEngine();
        DolbyAudioEngine.OutputRouteInfo route = eng.getActiveOutputRoute();

        LinearLayout hdrRow = new LinearLayout(this);
        hdrRow.setOrientation(LinearLayout.HORIZONTAL);
        hdrRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView head = new TextView(this);
        head.setText("🎛 Sound & Studio Controls");
        head.setTextColor(UiHelper.TEXT_PRIMARY);
        head.setTextSize(17);
        head.setTypeface(null, Typeface.BOLD);
        head.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hdrRow.addView(head);

        TextView routeTag = new TextView(this);
        routeTag.setText(route.shortBadge);
        routeTag.setTextSize(10.5f);
        routeTag.setTypeface(null, Typeface.BOLD);
        routeTag.setTextColor(route.isBluetooth ? Color.parseColor("#34D399") : UiHelper.ACCENT);
        routeTag.setPadding(UiHelper.dp(this, 9), UiHelper.dp(this, 4),
                UiHelper.dp(this, 9), UiHelper.dp(this, 4));
        routeTag.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_ELEVATED, route.isBluetooth ? Color.parseColor("#34D399") : UiHelper.ACCENT_DIM, 1, 14));
        hdrRow.addView(routeTag);
        box.addView(hdrRow);

        TextView eqLbl = new TextView(this);
        eqLbl.setText("Quick Sound Modes");
        eqLbl.setTextColor(UiHelper.TEXT_SECONDARY);
        eqLbl.setTextSize(11.5f);
        eqLbl.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams elLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elLp.topMargin = UiHelper.dp(this, 12);
        elLp.bottomMargin = UiHelper.dp(this, 6);
        eqLbl.setLayoutParams(elLp);
        box.addView(eqLbl);

        HorizontalScrollView eqScroll = new HorizontalScrollView(this);
        eqScroll.setHorizontalScrollBarEnabled(false);
        TextView labLbl = new TextView(this);
        labLbl.setText("Sound Lab (Spatial Audio Engines)");
        labLbl.setTextColor(UiHelper.TEXT_SECONDARY);
        labLbl.setTextSize(11.5f);
        labLbl.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams sllLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sllLp.topMargin = UiHelper.dp(this, 10);
        sllLp.bottomMargin = UiHelper.dp(this, 6);
        labLbl.setLayoutParams(sllLp);
        box.addView(labLbl);

        HorizontalScrollView labScroll = new HorizontalScrollView(this);
        labScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout labRow = new LinearLayout(this);
        labRow.setOrientation(LinearLayout.HORIZONTAL);
        final TextView[] labPills = new TextView[DolbyAudioEngine.SOUND_LAB_ENGINES.length];
        for (int i = 0; i < DolbyAudioEngine.SOUND_LAB_ENGINES.length; i++) {
            final int li = i;
            final String engName = DolbyAudioEngine.SOUND_LAB_ENGINES[i];
            boolean sel = eng.isAtmosEnabled() && engName.equals(eng.getSoundEngine());
            TextView pill = UiHelper.makePill(this, engName, sel);
            pill.setTextSize(11);
            pill.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 7),
                    UiHelper.dp(this, 12), UiHelper.dp(this, 7));
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) plp.leftMargin = UiHelper.dp(this, 6);
            pill.setLayoutParams(plp);
            labPills[i] = pill;
            pill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    UniversalPlayer ap = activePlayer();
                    int sid = (ap != null && activePrepared()) ? ap.getAudioSessionId() : 0;
                    DolbyDialogHelper.showEngineStudioDialog(
                            PlayerActivity.this, eng, engName, sid, new Runnable() {
                                @Override public void run() {
                                    syncSoundLabLive(true);
                                    for (int k = 0; k < labPills.length; k++) {
                                        boolean onPill = eng.isAtmosEnabled()
                                                && DolbyAudioEngine.SOUND_LAB_ENGINES[k].equals(eng.getSoundEngine());
                                        labPills[k].setTextColor(onPill
                                                ? (UiHelper.isLightTheme(PlayerActivity.this) ? 0xFFFFFFFF : UiHelper.BG_DARK)
                                                : UiHelper.TEXT_SECONDARY);
                                        labPills[k].setBackground(onPill
                                                ? UiHelper.roundRectPx(PlayerActivity.this, UiHelper.ACCENT, 18)
                                                : UiHelper.borderedRectPx(PlayerActivity.this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 18));
                                    }
                                }
                            }, true);
                }
            });
            labRow.addView(pill);
        }
        labScroll.addView(labRow);
        box.addView(labScroll);

        LinearLayout eqRow = new LinearLayout(this);
        eqRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] eqNames = {"Dolby Movie", "Deep Bass", "Clear Vocal", "Live Concert", "Flat"};
        final int[] eqBass = {720, 920, 260, 620, 0};
        final int[] eqVirt = {860, 740, 520, 960, 0};
        for (int i = 0; i < eqNames.length; i++) {
            final int ei = i;
            boolean sel = eqNames[i].equals(eng.getProfile()) || (i == 4 && !eng.isAtmosEnabled());
            TextView pill = UiHelper.makePill(this, eqNames[i], sel);
            pill.setTextSize(11);
            pill.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 7),
                    UiHelper.dp(this, 12), UiHelper.dp(this, 7));
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) plp.leftMargin = UiHelper.dp(this, 6);
            pill.setLayoutParams(plp);
            pill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (ei == 4) {
                        eng.setAtmosEnabled(false);
                    } else {
                        eng.setAtmosEnabled(true);
                        eng.setAtmos71Enabled(true);
                        eng.setProfile(eqNames[ei]);
                        eng.setBassStrength(eqBass[ei]);
                        eng.setSurroundStrength(eqVirt[ei]);
                    }
                    eng.applyCurrentSettings();
                    refreshHeaderState();
                    showHud("🎛 Sound: " + eqNames[ei]);
                }
            });
            eqRow.addView(pill);
        }
        eqScroll.addView(eqRow);
        box.addView(eqScroll);

        // 2x2 Quick Studio Toggles
        LinearLayout gridRow1 = new LinearLayout(this);
        gridRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams g1Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        g1Lp.topMargin = UiHelper.dp(this, 12);
        gridRow1.setLayoutParams(g1Lp);

        final TextView atmosTogglePill = makeStudioTogglePill(
                "🎧 Dolby 7.1: " + (eng.isAtmosEnabled() ? "ON" : "OFF"), eng.isAtmosEnabled());
        atmosTogglePill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                toggle3dSound();
                boolean on = eng.isAtmosEnabled();
                styleStudioTogglePill(atmosTogglePill, "🎧 Dolby 7.1: " + (on ? "ON" : "OFF"), on);
            }
        });
        gridRow1.addView(atmosTogglePill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView orbitTogglePill = makeStudioTogglePill(
                "🌌 8D Orbit: " + (settings.isSpatial8dEnabled() ? "ON" : "OFF"), settings.isSpatial8dEnabled());
        LinearLayout.LayoutParams otLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        otLp.leftMargin = UiHelper.dp(this, 8);
        orbitTogglePill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                toggle8dOrbit();
                boolean on = settings.isSpatial8dEnabled();
                styleStudioTogglePill(orbitTogglePill, "🌌 8D Orbit: " + (on ? "ON" : "OFF"), on);
            }
        });
        gridRow1.addView(orbitTogglePill, otLp);
        box.addView(gridRow1);

        LinearLayout gridRow2 = new LinearLayout(this);
        gridRow2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams g2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        g2Lp.topMargin = UiHelper.dp(this, 8);
        gridRow2.setLayoutParams(g2Lp);

        boolean visOn = settings.isMusicVisualizerOverlayEnabled();
        final TextView visTogglePill = makeStudioTogglePill(
                "🌊 Visualizer: " + (visOn ? "ON" : "OFF"), visOn);
        visTogglePill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean next = !settings.isMusicVisualizerOverlayEnabled();
                settings.setMusicVisualizerOverlayEnabled(next);
                syncMusicVirtualView();
                refreshHeaderState();
                styleStudioTogglePill(visTogglePill, "🌊 Visualizer: " + (next ? "ON" : "OFF"), next);
                showHud(next ? "🌊 Visualizer Overlay ON" : "🖼 Clean Hero Poster");
            }
        });
        gridRow2.addView(visTogglePill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        boolean bgOn = settings.isBackgroundAudio() && !settings.isZeroBackgroundBattery();
        final TextView bgTogglePill = makeStudioTogglePill(
                "▶ Bg Play: " + (bgOn ? "ON" : "OFF"), bgOn);
        LinearLayout.LayoutParams btLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btLp.leftMargin = UiHelper.dp(this, 8);
        bgTogglePill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                toggleBackgroundAudio();
                boolean curBg = settings.isBackgroundAudio() && !settings.isZeroBackgroundBattery();
                styleStudioTogglePill(bgTogglePill, "▶ Bg Play: " + (curBg ? "ON" : "OFF"), curBg);
            }
        });
        gridRow2.addView(bgTogglePill, btLp);
        box.addView(gridRow2);

        // Seekbar Style Quick Selector
        TextView tlLbl = new TextView(this);
        tlLbl.setText("Progress Bar Style");
        tlLbl.setTextColor(UiHelper.TEXT_SECONDARY);
        tlLbl.setTextSize(11.5f);
        tlLbl.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams tllLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tllLp.topMargin = UiHelper.dp(this, 12);
        tllLp.bottomMargin = UiHelper.dp(this, 6);
        tlLbl.setLayoutParams(tllLp);
        box.addView(tlLbl);

        HorizontalScrollView tlScroll = new HorizontalScrollView(this);
        tlScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tlRow = new LinearLayout(this);
        tlRow.setOrientation(LinearLayout.HORIZONTAL);
        final TextView[] tlPills = new TextView[SettingsStore.TIMELINE_STYLES.length];
        for (int i = 0; i < SettingsStore.TIMELINE_STYLES.length; i++) {
            final int idx = i;
            TextView p = UiHelper.makePill(this, SettingsStore.TIMELINE_STYLES[i], settings.getTimelineStyle() == i);
            p.setTextSize(11);
            p.setPadding(UiHelper.dp(this, 11), UiHelper.dp(this, 6),
                    UiHelper.dp(this, 11), UiHelper.dp(this, 6));
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) plp.leftMargin = UiHelper.dp(this, 6);
            p.setLayoutParams(plp);
            tlPills[i] = p;
            p.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    settings.setTimelineStyle(idx);
                    syncMusicVirtualView();
                    for (int k = 0; k < tlPills.length; k++) {
                        boolean sel = (k == idx);
                        tlPills[k].setTextColor(sel
                                ? (UiHelper.isLightTheme(PlayerActivity.this) ? 0xFFFFFFFF : UiHelper.BG_DARK)
                                : UiHelper.TEXT_SECONDARY);
                        tlPills[k].setBackground(sel
                                ? UiHelper.roundRectPx(PlayerActivity.this, UiHelper.ACCENT, 18)
                                : UiHelper.borderedRectPx(PlayerActivity.this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 18));
                    }
                }
            });
            tlRow.addView(p);
        }
        tlScroll.addView(tlRow);
        box.addView(tlScroll);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(scroll).create();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        // Studio Action Rows
        String[] actTitles = {
                "🎛  Open Full Sound Lab (7 Engines)",
                "⚡  Open " + eng.getShortEngineBadge() + " Controls",
                "🎚  Mood, Tempo Speed & Pitch Studio",
                "🌊  " + VIS_MODE_NAMES.length + "-Mode Visualizer Style & Colors",
                "🎨  25 HD Studio Covers",
                "☰  Up Next Queue (" + queueTitles.size() + " tracks)",
                "⏱  Sleep Timer"
        };
        for (int i = 0; i < actTitles.length; i++) {
            final int aIdx = i;
            TextView rowTv = new TextView(this);
            rowTv.setText(actTitles[i]);
            rowTv.setTextColor(UiHelper.TEXT_PRIMARY);
            rowTv.setTextSize(13.5f);
            rowTv.setTypeface(null, Typeface.BOLD);
            rowTv.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 11),
                    UiHelper.dp(this, 12), UiHelper.dp(this, 11));
            rowTv.setBackground(UiHelper.borderedRectPx(
                    this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 12));
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.topMargin = UiHelper.dp(this, 7);
            rowTv.setLayoutParams(rLp);
            rowTv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    dlg.dismiss();
                    if (aIdx == 0) {
                        UniversalPlayer mp = activePlayer();
                        int sid = (mp != null && activePrepared()) ? mp.getAudioSessionId() : 0;
                        DolbyDialogHelper.showSoundLabDialog(PlayerActivity.this, activeAtmosEngine(), sid, new Runnable() {
                            @Override public void run() {
                                syncSoundLabLive(true);
                            }
                        });
                    } else if (aIdx == 1) showAtmosOverlay();
                    else if (aIdx == 2) showMoodSpeedPitchDialog();
                    else if (aIdx == 3) showVisualizerStudioDialog();
                    else if (aIdx == 4) showStudioCoverGalleryDialog();
                    else if (aIdx == 5) showQueueOverlay();
                    else showSleepTimerDialog();
                }
            });
            box.addView(rowTv);
        }

        Button closeBtn = new Button(this);
        closeBtn.setText("Done");
        closeBtn.setAllCaps(false);
        closeBtn.setTextColor(UiHelper.isLightTheme(this) ? 0xFFFFFFFF : UiHelper.BG_DARK);
        closeBtn.setBackground(UiHelper.roundRectPx(this, UiHelper.ACCENT, 12));
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 42));
        cbLp.topMargin = UiHelper.dp(this, 12);
        closeBtn.setLayoutParams(cbLp);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
        box.addView(closeBtn);
        dlg.show();
    }

    private TextView makeStudioTogglePill(String text, boolean on) {
        TextView tv = new TextView(this);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(12);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 10),
                UiHelper.dp(this, 8), UiHelper.dp(this, 10));
        styleStudioTogglePill(tv, text, on);
        return tv;
    }

    private void styleStudioTogglePill(TextView tv, String text, boolean on) {
        tv.setText(text);
        tv.setTextColor(on ? (UiHelper.isLightTheme(this) ? Color.WHITE : UiHelper.BG_DARK) : UiHelper.TEXT_PRIMARY);
        tv.setBackground(on
                ? UiHelper.roundRectPx(this, UiHelper.ACCENT, 12)
                : UiHelper.borderedRectPx(this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 12));
    }

    private TextView makeTopIconBtn(int glyph, int tintColor) {
        TextView tv = new TextView(this);
        tv.setGravity(Gravity.CENTER);
        int sz = UiHelper.dp(this, 32);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sz, sz);
        lp.leftMargin = UiHelper.dp(this, 4);
        tv.setLayoutParams(lp);
        tv.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(62, 12, 18, 32), UiHelper.withAlpha(tintColor, 118), 1, 16));
        setButtonGlyph(tv, glyph, 16, tintColor);
        UiHelper.attachTvFocusHighlight(tv, 16);
        return tv;
    }

    private TextView makeCircleIconBtn(int glyph, int sizeDp, boolean primaryOrb) {
        TextView tv = new TextView(this);
        tv.setGravity(Gravity.CENTER);
        tv.setLayoutParams(new LinearLayout.LayoutParams(
                UiHelper.dp(this, sizeDp), UiHelper.dp(this, sizeDp)));
        if (primaryOrb) {
            GradientDrawable orb = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{UiHelper.withAlpha(UiHelper.ACCENT, 210), Color.argb(210, 99, 102, 241)});
            orb.setCornerRadius(UiHelper.dp(this, sizeDp / 2));
            orb.setStroke(UiHelper.dp(this, 2), Color.argb(190, 255, 255, 255));
            tv.setBackground(orb);
            tv.setElevation(UiHelper.dp(this, 6));
            setButtonGlyph(tv, glyph, 26, Color.BLACK);
        } else {
            tv.setBackground(UiHelper.borderedRectPx(
                    this, Color.argb(68, 12, 16, 28), Color.argb(115, 255, 255, 255), 1, sizeDp / 2));
            tv.setElevation(UiHelper.dp(this, 3));
            setButtonGlyph(tv, glyph, 22, Color.WHITE);
        }
        UiHelper.attachTvFocusHighlight(tv, sizeDp / 2);
        return tv;
    }

    private TextView makeSkipCircleBtn(int glyph, String label, int sizeDp) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(9.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setCompoundDrawablePadding(UiHelper.dp(this, 1));
        tv.setPadding(0, UiHelper.dp(this, 5), 0, UiHelper.dp(this, 5));
        tv.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(68, 12, 16, 28), Color.argb(110, 255, 255, 255), 1, sizeDp / 2));
        tv.setLayoutParams(new LinearLayout.LayoutParams(
                UiHelper.dp(this, sizeDp), UiHelper.dp(this, sizeDp)));
        Drawable g = new PlayerGlyphDrawable(this, glyph, 16, Color.parseColor("#7DD3FC"));
        g.setBounds(0, 0, g.getIntrinsicWidth(), g.getIntrinsicHeight());
        tv.setCompoundDrawables(null, g, null, null);
        return tv;
    }

    private TextView makePremiumBottomAction(int glyph, String label) {
        return makePremiumBottomAction(glyph, label, Color.WHITE);
    }

    private boolean isIconOnlyUi() {
        return settings != null && settings.isIconOnlyControls();
    }

    private String toMonoControlGlyph(String label) {
        if (label == null) return "•";
        String lo = label.toLowerCase(Locale.US);
        if (lo.contains("quality")) return "◈";
        if (lo.contains("channel")) return "☰";
        if (lo.contains("auto") || lo.contains("bright")) return "☼";
        if (lo.contains("boost")) return "▲";
        if (lo.contains("fav")) return lo.contains("★") ? "★" : "☆";
        if (lo.contains("reload") || lo.contains("sync")) return "↻";
        if (lo.contains("similar")) return "≡";
        if (lo.contains("+85") || lo.contains("skip")) return "»";
        if (lo.contains("voice")) return "◉";
        if (lo.contains("stats")) return "▤";
        if (lo.contains("zoom")) return "⊕";
        if (lo.contains("mirror")) return "⇆";
        if (lo.contains("snap")) return "▣";
        if (lo.contains("a-b")) return "⇄";
        if (lo.contains("audio")) return "♪";
        if (lo.contains("mark")) return "⚑";
        if (lo.contains("step")) return "◷";
        if (lo.contains("sub")) return "▤";
        if (lo.contains("dark")) return "☾";
        return "●";
    }

    private TextView makePremiumBottomAction(int glyph, final String label, int tintColor) {
        final boolean iconOnly = isIconOnlyUi();
        TextView tv = new TextView(this);
        tv.setText(iconOnly ? "" : label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(9.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setSingleLine(true);
        tv.setGravity(Gravity.CENTER);
        if (iconOnly) {
            int sz = UiHelper.dp(this, 42);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sz, sz);
            lp.leftMargin = UiHelper.dp(this, 5);
            lp.rightMargin = UiHelper.dp(this, 5);
            tv.setLayoutParams(lp);
            tv.setPadding(0, UiHelper.dp(this, 12), 0, 0);
            tv.setCompoundDrawablePadding(0);
            tv.setBackground(UiHelper.borderedRectPx(
                    this, Color.argb(56, 10, 14, 24), Color.argb(72, 255, 255, 255), 1, 21));
            Drawable g = new PlayerGlyphDrawable(this, glyph, 17, Color.parseColor("#E2E8F0"));
            g.setBounds(0, 0, g.getIntrinsicWidth(), g.getIntrinsicHeight());
            tv.setCompoundDrawables(null, g, null, null);
            tv.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    Toast.makeText(PlayerActivity.this, label, Toast.LENGTH_SHORT).show();
                    return true;
                }
            });
            UiHelper.attachTvFocusHighlight(tv, 21);
        } else {
            tv.setMinHeight(UiHelper.dp(this, 42));
            tv.setCompoundDrawablePadding(UiHelper.dp(this, 2));
            tv.setPadding(UiHelper.dp(this, 2), UiHelper.dp(this, 5),
                    UiHelper.dp(this, 2), UiHelper.dp(this, 4));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.leftMargin = UiHelper.dp(this, 3);
            lp.rightMargin = UiHelper.dp(this, 3);
            tv.setLayoutParams(lp);
            tv.setBackground(UiHelper.borderedRectPx(
                    this, Color.argb(56, 10, 14, 24),
                    UiHelper.withAlpha(tintColor, 86), 1, 18));
            Drawable g = new PlayerGlyphDrawable(this, glyph, 15, tintColor);
            g.setBounds(0, 0, g.getIntrinsicWidth(), g.getIntrinsicHeight());
            tv.setCompoundDrawables(null, g, null, null);
            UiHelper.attachTvFocusHighlight(tv, 18);
        }
        tv.setContentDescription(label);
        return tv;
    }

    private void setButtonGlyph(TextView tv, int glyph, int sizeDp, int tintColor) {
        if (tv == null) return;
        Drawable g = new PlayerGlyphDrawable(this, glyph, sizeDp, tintColor);
        g.setBounds(0, 0, g.getIntrinsicWidth(), g.getIntrinsicHeight());
        tv.setCompoundDrawables(g, null, null, null);
        int pad = Math.max(0, (UiHelper.dp(this, 32) - g.getIntrinsicWidth()) / 2);
        if (tv.getLayoutParams() != null && tv.getLayoutParams().width > 0) {
            pad = Math.max(0, (tv.getLayoutParams().width - g.getIntrinsicWidth()) / 2);
        }
        tv.setPadding(pad, 0, pad, 0);
    }

    private TextView makeTopAction(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(17);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(UiHelper.dp(this, 6), UiHelper.dp(this, 6),
                UiHelper.dp(this, 6), UiHelper.dp(this, 6));
        return tv;
    }

    private TextView makeCircleBtn(String label, int sizeDp, int textSize) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(textSize);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(175, 20, 25, 38), UiHelper.BORDER_SUBTLE, 1, sizeDp / 2));
        tv.setLayoutParams(new LinearLayout.LayoutParams(
                UiHelper.dp(this, sizeDp), UiHelper.dp(this, sizeDp)));
        return tv;
    }

    private TextView makeBottomAction(String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(11);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(UiHelper.dp(this, 2), UiHelper.dp(this, 7),
                UiHelper.dp(this, 2), UiHelper.dp(this, 7));
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return tv;
    }

    private TextView makeKmpChip(final String label, View.OnClickListener click) {
        final boolean iconOnly = isIconOnlyUi();
        String display = iconOnly ? toMonoControlGlyph(label) : label;
        TextView tv = new TextView(this);
        tv.setText(display);
        tv.setTextColor(Color.parseColor("#E2E8F0"));
        tv.setTextSize(iconOnly ? 14f : 10f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setSingleLine(true);
        tv.setGravity(Gravity.CENTER);
        tv.setMinHeight(UiHelper.dp(this, iconOnly ? 34 : 30));
        if (iconOnly) tv.setMinWidth(UiHelper.dp(this, 34));
        tv.setPadding(UiHelper.dp(this, iconOnly ? 6 : 9), UiHelper.dp(this, 4),
                UiHelper.dp(this, iconOnly ? 6 : 9), UiHelper.dp(this, 4));
        tv.setBackground(UiHelper.borderedRectPx(
                this,
                Color.argb(iconOnly ? 72 : 64, 10, 14, 24),
                Color.argb(iconOnly ? 96 : 82, 226, 232, 240), 1, iconOnly ? 17 : 15));
        tv.setFocusable(true);
        UiHelper.attachTvFocusHighlight(tv, iconOnly ? 17 : 15);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = UiHelper.dp(this, 5);
        tv.setLayoutParams(lp);
        tv.setContentDescription(label);
        tv.setOnClickListener(click);
        if (iconOnly) {
            tv.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    Toast.makeText(PlayerActivity.this, label, Toast.LENGTH_SHORT).show();
                    return true;
                }
            });
        }
        return tv;
    }

    private String getCurrentDecoderLabel() {
        String[] dNames = {"Auto", "HW", "HW+", "SW"};
        UniversalPlayer mp = activePlayer();
        int idx = mp != null ? mp.getDecoderMode() : settings.getDefaultVideoDecoder();
        return dNames[Math.max(0, Math.min(dNames.length - 1, idx))];
    }

    private void cycleDecoderMode() {
        UniversalPlayer mp = activePlayer();
        if (mp == null || isCurrentAudio()) return;
        int cur = mp.getDecoderMode();
        int next = (cur + 1) % 4;
        mp.switchDecoderMode(next);
        settings.setDefaultVideoDecoder(next);
        String[] dNames = {"Auto (HW + VLC)", "HW MediaPlayer", "LibVLC HW+", "LibVLC SW FFmpeg"};
        refreshHeaderState();
        showHud("Decoder: " + dNames[next]);
        scheduleHideControls();
    }

    private void openSubtitlePicker() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, REQ_PICK_SUB);
        } catch (Throwable t) {
            Toast.makeText(this, "No file picker available", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_SUB && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri subUri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(subUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Throwable ignored) {}
            if (mediaPlayer != null) {
                mediaPlayer.addExternalSubtitle(subUri);
                showHud("💬 External Subtitle Loaded");
            }
        } else if (requestCode == REQ_PICK_LRC && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri lrcUri = data.getData();
            StringBuilder lrcSb = new StringBuilder();
            try (InputStream is = getContentResolver().openInputStream(lrcUri);
                 BufferedReader br = new BufferedReader(new InputStreamReader(is, "UTF-8"))) {
                String ln;
                int count = 0;
                while ((ln = br.readLine()) != null && count < 400) {
                    lrcSb.append(ln).append("\n");
                    count++;
                }
            } catch (Throwable ignored) {}
            String txt = lrcSb.toString().trim();
            if (txt.isEmpty()) {
                Toast.makeText(this, "Could not read .lrc file", Toast.LENGTH_SHORT).show();
            } else {
                new AlertDialog.Builder(this)
                        .setTitle("🎤 Synced Lyrics")
                        .setMessage(txt)
                        .setPositiveButton("Close", null)
                        .show();
            }
        } else if (requestCode == REQ_PICK_COVER && resultCode == RESULT_OK && data != null && data.getData() != null) {
            EditTagsDialogHelper.EditSession session = (activeEditTagsSession != null && activeEditTagsSession.isShowing())
                    ? activeEditTagsSession
                    : EditTagsDialogHelper.getActiveSession();
            if (session != null) {
                activeEditTagsSession = session;
                session.onPickedImageUri(data.getData());
            }
        }
    }

    /** Translucent frosted-glass 5-row Advanced Player Functions panel for Offline Video & IPTV. */
    private void showAdvancedToolsSheet() {
        final android.app.Dialog dlg = new android.app.Dialog(this);
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 12);
        card.setPadding(pad, UiHelper.dp(this, 10), pad, UiHelper.dp(this, 10));
        GradientDrawable glassBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(118, 10, 14, 24), Color.argb(148, 6, 9, 16)});
        glassBg.setCornerRadius(UiHelper.dp(this, 20));
        glassBg.setStroke(UiHelper.dp(this, 1), Color.argb(88, 255, 255, 255));
        card.setBackground(glassBg);

        // Compact header with title + close button
        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setPadding(UiHelper.dp(this, 2), 0, UiHelper.dp(this, 2), UiHelper.dp(this, 6));
        TextView title = new TextView(this);
        title.setText(isCurrentIptvStream() ? "⚙ Live TV & Player Tools" : "⚙ Advanced Player Functions");
        title.setTextColor(Color.WHITE);
        title.setTextSize(14.5f);
        title.setTypeface(null, Typeface.BOLD);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(title);
        TextView closeBtn = new TextView(this);
        closeBtn.setText("Done");
        closeBtn.setTextColor(UiHelper.ACCENT);
        closeBtn.setTextSize(12.5f);
        closeBtn.setTypeface(null, Typeface.BOLD);
        closeBtn.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 4),
                UiHelper.dp(this, 12), UiHelper.dp(this, 4));
        closeBtn.setBackground(UiHelper.borderedRectPx(
                this, Color.argb(54, 255, 255, 255), UiHelper.withAlpha(UiHelper.ACCENT, 120), 1, 14));
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
        hdr.addView(closeBtn);
        card.addView(hdr);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        final boolean iptv = isCurrentIptvStream();
        String[][] rows = {
                {"Fit/Crop", "Zoom", "Mirror", "Rotate", "Lock", "PiP"},
                {"Speed", "A-B Loop", "Frame Step", "Bookmarks", "Intro +85s", "Sleep", "Repeat"},
                {"Audio", "Voice Clear", "Vol Boost", "CC", "+Subtitle", "Sub Sync", "Audio Only"},
                {"Enhance HD", "Quality", "Decoder", "Snapshot", "Stats", "Blackout", "Sound Lab"},
                iptv
                        ? new String[]{"Channels", "Prev Ch", "Next Ch", "Reload", "Fav Ch", "Similar", "Cast", "Party"}
                        : new String[]{"Sound Lab", "Cast", "Party", "Queue", "Favourite", "Brightness", "Channels"}
        };
        View.OnClickListener[] baseActions = {
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showAspectDialog(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showZoomMirrorDialog(); } },
                new View.OnClickListener() { @Override public void onClick(View v) {
                    dlg.dismiss();
                    videoMirrored = !videoMirrored; applyVideoTransform();
                    showHud(videoMirrored ? "🪞 Mirror ON" : "Mirror Normal");
                } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); cycleOrientation(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); setScreenLocked(true); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); enterVideoPipMode(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showVideoSpeedSheet(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); handleAbLoopTap(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showJumpAndFrameDialog(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showBookmarksDialog(); } },
                new View.OnClickListener() { @Override public void onClick(View v) {
                    dlg.dismiss();
                    seekBy(85_000);
                    showHud("⏭ Skipped Intro (+85s)");
                } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showSleepTimerDialog(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); cycleRepeatMode(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showAudioAndSubtitleDialog(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); toggleVoiceClearPreset(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showVolumeBoosterDialog(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showSubtitleTrackDialog(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); openSubtitlePicker(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showSyncDelayDialog(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); switchVideoToAudioOnly(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showVideoEnhanceOverlay(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showVideoQualityDialog(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); cycleDecoderMode(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); captureVideoFrame(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showVideoMediaStatsDialog(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); enableBlackoutMode(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showAtmosOverlay(); } }
        };
        View.OnClickListener[] row5Actions = iptv ? new View.OnClickListener[]{
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showLiveChannelBrowserDialog(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); playPrev(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); playNext(true); } },
                new View.OnClickListener() { @Override public void onClick(View v) {
                    dlg.dismiss();
                    showHud("🔄 Reconnecting stream…");
                    playAtIndex(currentIndex);
                } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); toggleCurrentIptvFav(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showSimilarChannelsSheet(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showCastDialog(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showPartyDialog(); } }
        } : new View.OnClickListener[]{
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showAtmosOverlay(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showCastDialog(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showPartyDialog(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showQueueOverlay(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); toggleCurrentFavourite(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); toggleAutoBrightness(); } },
                new View.OnClickListener() { @Override public void onClick(View v) { dlg.dismiss(); showLiveChannelBrowserDialog(); } }
        };

        int idx = 0;
        String[] rowTitles = {"Display & View", "Playback Tools", "Audio & Subtitles", "Picture & Sound",
                iptv ? "IPTV & Share" : "Share & More"};
        for (int r = 0; r < rows.length; r++) {
            TextView h = new TextView(this);
            h.setText((r + 1) + ". " + rowTitles[r]);
            h.setTextColor(UiHelper.ACCENT);
            h.setTextSize(10f);
            h.setTypeface(null, Typeface.BOLD);
            h.setPadding(UiHelper.dp(this, 2), UiHelper.dp(this, r == 0 ? 0 : 6), 0, UiHelper.dp(this, 3));
            root.addView(h);

            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout strip = new LinearLayout(this);
            strip.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < rows[r].length; c++) {
                View.OnClickListener cl = (r == 4) ? row5Actions[c] : baseActions[idx++];
                TextView chip = makeKmpChip(rows[r][c], cl);
                chip.setBackground(UiHelper.borderedRectPx(
                        this, Color.argb(66, 16, 22, 36), Color.argb(92, 255, 255, 255), 1, 14));
                strip.addView(chip);
            }
            hs.addView(strip);
            root.addView(hs);
        }
        scroll.addView(root);
        card.addView(scroll);
        dlg.setContentView(card);
        android.view.Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            w.setDimAmount(0.22f);
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int maxW = Math.min(screenW - UiHelper.dp(this, 36), UiHelper.dp(this, 680));
            w.setLayout(maxW, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    /** Watch Party room controls (Wi-Fi LAN + 6-digit online room) via PartySyncManager. */
    private void showPartyDialog() {
        final PartySyncManager mgr = new PartySyncManager(this);
        final List<VideoItem> fallback = new ArrayList<>();
        for (int i = 0; i < queueUris.size(); i++) {
            VideoItem vi = new VideoItem();
            vi.uriString = queueUris.get(i);
            vi.title = i < queueTitles.size() ? queueTitles.get(i) : ("Track " + (i + 1));
            vi.displayName = vi.title;
            vi.isAudio = i < queueIsAudio.size() && queueIsAudio.get(i);
            fallback.add(vi);
        }
        final int startIdx = Math.max(0, Math.min(currentIndex, fallback.size() - 1));
        mgr.setListener(new PartySyncManager.Listener() {
            @Override public void onStateChanged() {}
            @Override public void onHostsDiscovered(List<PartySyncManager.DiscoveredHost> hosts) {
                if (!hosts.isEmpty()) {
                    showHud("🎉 Found " + hosts.size() + " nearby party host(s)");
                }
            }
            @Override public void onLog(String msg) { showHud(msg); }
        });
        String status = "Status: " + mgr.getStatusText();
        final String[] items = {"👥 Offline Music Sync (Up to 20 Speakers)",
                "🎉 Host Party on Wi-Fi (Browser)",
                "🔍 Find Nearby Hosts", "⏹ Stop Party"};
        new android.app.AlertDialog.Builder(this)
                .setTitle("Music Share & Party")
                .setMessage(status)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        switch (which) {
                            case 0:
                                com.buddyapps.iplay.sync.PartySyncController.seedLibrarySongs(fallback);
                                Intent syncI = new Intent(PlayerActivity.this,
                                        com.buddyapps.iplay.sync.PartySyncActivity.class);
                                syncI.putExtra(com.buddyapps.iplay.sync.PartySyncController.EXTRA_AUTO_SYNC, true);
                                startActivity(syncI);
                                break;
                            case 1: mgr.startWifiHost(fallback, startIdx); showHud("🎉 Wi-Fi Party started"); break;
                            case 2: mgr.startDiscovery(); showHud("🔍 Scanning for nearby parties…"); break;
                            case 3: mgr.stopAll(); PartySyncManager.setHostPlaybackDelegate(null);
                                showHud("Party stopped"); break;
                        }
                    }
                })
                .setPositiveButton("Close", null)
                .show();
    }

    private void showPartyJoinCodeDialog(final PartySyncManager mgr) {
        final EditText codeEt = new EditText(this);
        codeEt.setHint("6-digit room code");
        codeEt.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        codeEt.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(6)});
        int p = UiHelper.dp(this, 16);
        codeEt.setPadding(p, UiHelper.dp(this, 8), p, UiHelper.dp(this, 8));
        codeEt.setTextColor(UiHelper.TEXT_PRIMARY);
        codeEt.setHintTextColor(UiHelper.TEXT_SECONDARY);
        new android.app.AlertDialog.Builder(this)
                .setTitle("Join Online Party")
                .setView(codeEt)
                .setPositiveButton("Join", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        String code = codeEt.getText().toString().trim();
                        if (code.isEmpty()) return;
                        mgr.joinOnlineRoom(code);
                        showHud("🔑 Joining room " + code + "…");
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showVideoSpeedSheet() {
        overlayContainer.removeAllViews();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_MODAL, UiHelper.ACCENT_DIM, 1, 18));
        int pad = UiHelper.dp(this, 16);
        box.setPadding(pad, pad, pad, pad);
        box.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {} });

        final TextView hdr = new TextView(this);
        hdr.setText("⚡ Playback Speed: " + SPEEDS[speedIndex] + "x");
        hdr.setTextColor(UiHelper.TEXT_PRIMARY);
        hdr.setTextSize(16);
        hdr.setTypeface(null, Typeface.BOLD);
        box.addView(hdr);

        final SeekBar bar = new SeekBar(this);
        bar.setMax(375); // 0.25x to 4.00x
        bar.setProgress(Math.round((SPEEDS[speedIndex] - 0.25f) * 100f));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bLp.topMargin = UiHelper.dp(this, 12);
        bar.setLayoutParams(bLp);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) {
                    float spd = Math.round((0.25f + progress / 100f) * 20f) / 20f;
                    hdr.setText(String.format(Locale.US, "⚡ Playback Speed: %.2fx", spd));
                    applyDirectSpeedPitch(spd, currentPitch);
                    if (speedBtn != null) {
                        speedBtn.setContentDescription(String.format(Locale.US, "Playback speed: %.2fx", spd));
                        speedBtn.setText(isIconOnlyUi() ? "" : String.format(Locale.US, "%.2fx", spd));
                    }
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        box.addView(bar);

        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cLp.topMargin = UiHelper.dp(this, 12);
        chips.setLayoutParams(cLp);
        final float[] quick = {0.5f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f};
        for (int i = 0; i < quick.length; i++) {
            final float q = quick[i];
            TextView pill = UiHelper.makePill(this, q + "x", false);
            pill.setTextSize(11);
            pill.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) pLp.leftMargin = UiHelper.dp(this, 4);
            pill.setLayoutParams(pLp);
            pill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    for (int k = 0; k < SPEEDS.length; k++) {
                        if (Math.abs(SPEEDS[k] - q) < 0.05f) { speedIndex = k; break; }
                    }
                    bar.setProgress(Math.round((q - 0.25f) * 100f));
                    hdr.setText("⚡ Playback Speed: " + q + "x");
                    applyDirectSpeedPitch(q, currentPitch);
                    if (speedBtn != null) {
                        speedBtn.setContentDescription("Playback speed: " + q + "x");
                        speedBtn.setText(isIconOnlyUi() ? "" : (q + "x"));
                    }
                    showHud("Speed " + q + "x");
                }
            });
            chips.addView(pill);
        }
        box.addView(chips);

        Button done = new Button(this);
        done.setText("Done");
        done.setAllCaps(false);
        done.setTextColor(UiHelper.BG_DARK);
        done.setBackground(UiHelper.roundRectPx(this, UiHelper.ACCENT, 12));
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 40));
        dLp.topMargin = UiHelper.dp(this, 14);
        done.setLayoutParams(dLp);
        done.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { hideOverlay(); } });
        box.addView(done);

        overlayContainer.addView(box, new FrameLayout.LayoutParams(
                UiHelper.dp(this, 352), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        overlayContainer.setVisibility(View.VISIBLE);
        handler.removeCallbacks(hideControlsRunnable);
    }

    private void showSyncDelayDialog() {
        final UniversalPlayer mp = activePlayer();
        if (mp == null || !activePrepared()) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 16);
        box.setPadding(pad, UiHelper.dp(this, 10), pad, UiHelper.dp(this, 6));

        final TextView subTv = new TextView(this);
        subTv.setText("Subtitle Delay: " + mp.getSubtitleDelayMs() + " ms");
        subTv.setTypeface(null, Typeface.BOLD);
        box.addView(subTv);

        LinearLayout subRow = new LinearLayout(this);
        subRow.setOrientation(LinearLayout.HORIZONTAL);
        long[] deltas = {-500, -100, 100, 500};
        for (int i = 0; i < deltas.length; i++) {
            final long d = deltas[i];
            TextView p = UiHelper.makePill(this, (d > 0 ? "+" : "") + d + "ms", false);
            p.setTextSize(11);
            p.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = UiHelper.dp(this, 4);
            p.setLayoutParams(lp);
            p.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mp.setSubtitleDelayMs(mp.getSubtitleDelayMs() + d);
                    subTv.setText("Subtitle Delay: " + mp.getSubtitleDelayMs() + " ms");
                }
            });
            subRow.addView(p);
        }
        LinearLayout.LayoutParams srLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        srLp.topMargin = UiHelper.dp(this, 6);
        box.addView(subRow, srLp);

        final TextView audTv = new TextView(this);
        audTv.setText("Audio Sync Delay: " + mp.getAudioDelayMs() + " ms");
        audTv.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams atLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        atLp.topMargin = UiHelper.dp(this, 14);
        box.addView(audTv, atLp);

        LinearLayout audRow = new LinearLayout(this);
        audRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < deltas.length; i++) {
            final long d = deltas[i];
            TextView p = UiHelper.makePill(this, (d > 0 ? "+" : "") + d + "ms", false);
            p.setTextSize(11);
            p.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = UiHelper.dp(this, 4);
            p.setLayoutParams(lp);
            p.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mp.setAudioDelayMs(mp.getAudioDelayMs() + d);
                    audTv.setText("Audio Sync Delay: " + mp.getAudioDelayMs() + " ms");
                }
            });
            audRow.addView(p);
        }
        box.addView(audRow, srLp);

        new AlertDialog.Builder(this)
                .setTitle("🔄 Subtitle & Audio Delay Sync")
                .setView(box)
                .setNeutralButton("Reset 0ms", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        mp.setSubtitleDelayMs(0);
                        mp.setAudioDelayMs(0);
                        showHud("Sync Reset to 0 ms");
                    }
                })
                .setPositiveButton("Done", null)
                .show();
    }

    private void setupTouchGestures(View touchLayer) {
        final ScaleGestureDetector scaleDetector = new ScaleGestureDetector(
                this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                if (isScreenLocked || isCurrentAudio() || !settings.isPinchZoomEnabled()) return false;
                videoZoom = Math.max(1.0f, Math.min(3.0f, videoZoom * d.getScaleFactor()));
                applyVideoTransform();
                showHud(String.format(java.util.Locale.US, "🔍 %.2fx", videoZoom));
                return true;
            }
        });

        final GestureDetector detector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                if (isScreenLocked) {
                    showUnlockButtonTemporarily();
                    return true;
                }
                if (overlayContainer.getVisibility() == View.VISIBLE) {
                    hideOverlay();
                } else if (!isCurrentAudio()) {
                    setControlsVisible(!controlsVisible);
                    if (controlsVisible) scheduleHideControls();
                }
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (isScreenLocked || !settings.isDoubleTapSeek()) return true;
                int stepSec = settings.getSeekStepSec();
                int w = rootLayout.getWidth();
                if (e.getX() < w * 0.45f) {
                    seekBy(-stepSec * 1000);
                    showHud("⟲ -" + stepSec + "s");
                } else if (e.getX() > w * 0.55f) {
                    seekBy(stepSec * 1000);
                    showHud("+" + stepSec + "s ⟳");
                } else {
                    togglePlayPause();
                }
                return true;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                if (isScreenLocked || isCurrentAudio() || isCurrentIptvStream() || !settings.isHold2xSpeedEnabled()) return;
                hold2xActive = true;
                applyDirectSpeedPitch(2.0f, currentPitch);
                if (touchLayer != null) touchLayer.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                showHud("⏩ 2.0x Hold Speed");
            }
        });

        final int[] swipeStartPosMs = {0};
        touchLayer.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (!isScreenLocked && !isCurrentAudio()) {
                    scaleDetector.onTouchEvent(event);
                }
                detector.onTouchEvent(event);
                int action = event.getActionMasked();
                if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)) {
                    if (hold2xActive) {
                        hold2xActive = false;
                        applyDirectSpeedPitch(SPEEDS[speedIndex], currentPitch);
                        showHud("▶ Speed " + SPEEDS[speedIndex] + "x");
                        return true;
                    }
                    if (swipingHorizontal) {
                        swipingHorizontal = false;
                        if (action == MotionEvent.ACTION_UP) {
                            UniversalPlayer mp = activePlayer();
                            if (activePrepared() && mp != null && !isCurrentIptvStream()) {
                                mp.seekTo(swipeSeekTargetMs);
                                updateProgress();
                            }
                        }
                        scheduleHideControls();
                        return true;
                    }
                }
                if (isScreenLocked || !settings.isSwipeGestures() || isCurrentAudio()) return true;
                if (hold2xActive || scaleDetector.isInProgress() || event.getPointerCount() > 1) return true;
                if (action == MotionEvent.ACTION_DOWN) {
                    swipeStartX = event.getX();
                    swipeStartY = event.getY();
                    swipingVertical = false;
                    swipingHorizontal = false;
                    swipingSimilarTriggered = false;
                    startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
                    UniversalPlayer mp = activePlayer();
                    swipingVolBoostPct = (mp != null) ? Math.max(100, mp.getSoftwareVolumePercent()) : 100;
                    swipeStartPosMs[0] = (activePrepared() && mp != null) ? Math.max(0, mp.getCurrentPosition()) : 0;
                    swipeSeekTargetMs = swipeStartPosMs[0];
                    startBrightness = getCurrentWindowBrightness();
                } else if (action == MotionEvent.ACTION_MOVE) {
                    float dx = event.getX() - swipeStartX;
                    float dy = swipeStartY - event.getY();
                    int thresh = UiHelper.dp(PlayerActivity.this, 24);
                    if (!swipingVertical && !swipingHorizontal) {
                        if (Math.abs(dy) > thresh && Math.abs(dy) > Math.abs(dx) * 1.35f) {
                            swipingVertical = true;
                        } else if (!isCurrentIptvStream() && Math.abs(dx) > thresh && Math.abs(dx) > Math.abs(dy) * 1.35f) {
                            swipingHorizontal = true;
                        }
                    }
                    if (swipingHorizontal) {
                        UniversalPlayer mp = activePlayer();
                        if (activePrepared() && mp != null) {
                            int dur = Math.max(0, mp.getDuration());
                            if (dur > 0) {
                                int w = Math.max(1, rootLayout.getWidth());
                                // Duration-aware sensitivity: crisp on short clips, practical on full movies
                                float windowMs = Math.max(20000f, Math.min(180000f, dur * 0.28f));
                                int deltaMs = Math.round((dx / (float) w) * windowMs);
                                swipeSeekTargetMs = Math.max(0, Math.min(dur, swipeStartPosMs[0] + deltaMs));
                                int diffSec = (swipeSeekTargetMs - swipeStartPosMs[0]) / 1000;
                                String sign = diffSec >= 0 ? "+" : "-";
                                showHud((diffSec >= 0 ? "⏩ " : "⏪ ")
                                        + sign + Math.abs(diffSec) + "s   •   "
                                        + VideoItem.formatDuration(swipeSeekTargetMs)
                                        + " / " + VideoItem.formatDuration(dur));
                            }
                        }
                    } else if (swipingVertical) {
                        int h = Math.max(1, rootLayout.getHeight());
                        int w = Math.max(1, rootLayout.getWidth());
                        // #55: Isolate right-side (volume) and left-side (brightness) vertical swipes!
                        // Similar Channels swipe-up only triggers from bottom-center zone on real registered IPTV channels.
                        boolean inBottomCenter = swipeStartX >= w * 0.30f && swipeStartX <= w * 0.70f
                                && swipeStartY >= h * 0.74f;
                        if (isCurrentRegisteredIptvChannel() && inBottomCenter
                                && dy > UiHelper.dp(PlayerActivity.this, 36)) {
                            if (!swipingSimilarTriggered) {
                                swipingSimilarTriggered = true;
                                showSimilarChannelsSheet();
                            }
                            return true;
                        }
                        if (swipingSimilarTriggered) return true;
                        float delta = dy / (h * 0.65f);
                        if (swipeStartX < rootLayout.getWidth() * 0.5f) {
                            if (!manualBrightnessOverride) {
                                manualBrightnessOverride = true;
                                if (swipeOsdView != null) swipeOsdView.setAutoBrightness(false);
                                showHud("Auto brightness paused · manual control");
                            }
                            float nb = Math.max(0.05f, Math.min(1.0f, startBrightness + delta));
                            WindowManager.LayoutParams wlp = getWindow().getAttributes();
                            wlp.screenBrightness = nb;
                            getWindow().setAttributes(wlp);
                            lastAppliedAutoBrightness = nb;
                            int pct = Math.round(nb * 100);
                            showSwipeOsd(true, nb, pct);
                        } else {
                            int maxVol = Math.max(1, audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
                            UniversalPlayer mp = activePlayer();
                            boolean canBoost = (mp != null && mp.isUsingVlc());
                            float basePct = (startVolume >= maxVol && canBoost && swipingVolBoostPct > 100)
                                    ? swipingVolBoostPct
                                    : (startVolume * 100f) / maxVol;
                            float maxPct = canBoost ? 200f : 100f;
                            int targetPct = Math.max(0, Math.min(Math.round(maxPct), Math.round(basePct + delta * 140f)));
                            if (targetPct <= 100) {
                                int nv = Math.max(0, Math.min(maxVol, Math.round((targetPct / 100f) * maxVol)));
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nv, 0);
                                if (canBoost) mp.setSoftwareVolumePercent(100);
                                float frac = nv / (float) maxVol;
                                showSwipeOsd(false, frac, Math.round(frac * 100f));
                            } else {
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxVol, 0);
                                mp.setSoftwareVolumePercent(targetPct);
                                showSwipeOsd(false, 1.0f, targetPct);
                            }
                        }
                    }
                }
                return true;
            }
        });
    }

    private void updateStatusInfo() {
        String timeText = "";
        try {
            String pattern = android.text.format.DateFormat.is24HourFormat(this) ? "HH:mm" : "h:mm";
            java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat(pattern, java.util.Locale.getDefault());
            timeText = fmt.format(new java.util.Date());
        } catch (Throwable ignored) {}
        String batteryText = "";
        try {
            IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent b = registerReceiver(null, f);
            if (b != null) {
                int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                int status = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                if (level >= 0 && scale > 0) {
                    int pct = Math.round((level * 100f) / scale);
                    boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
                    batteryText = (charging ? "⚡" : "🔋") + pct + "%";
                }
            }
        } catch (Throwable ignored) {}
        if (batteryText.isEmpty()) batteryText = "🔋--";
        if (statusTimeTv != null) statusTimeTv.setText(timeText);
        if (statusBatteryTv != null) statusBatteryTv.setText(batteryText);
        if (cornerTimeTv != null) cornerTimeTv.setText(timeText);
        if (cornerBatteryTv != null) cornerBatteryTv.setText(batteryText);
    }

    private void updateCornerStatusVisibility() {
        if (cornerStatusBar == null) return;
        boolean show = settings.isShowClockBattery()
                && !isCurrentAudio()
                && !controlsVisible
                && !isInPipMode()
                && !isBlackoutMode;
        cornerStatusBar.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) updateStatusInfo();
    }

    private void showHud(String text) {
        if (isInPipMode()) return;
        gestureHudTv.setText(text);
        gestureHudTv.animate().cancel();
        if (gestureHudTv.getVisibility() != View.VISIBLE) {
            gestureHudTv.setAlpha(0f);
            gestureHudTv.setScaleX(0.92f);
            gestureHudTv.setScaleY(0.92f);
            gestureHudTv.setVisibility(View.VISIBLE);
            gestureHudTv.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(140)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        } else {
            gestureHudTv.setAlpha(1f);
            gestureHudTv.setScaleX(1f);
            gestureHudTv.setScaleY(1f);
        }
        handler.removeCallbacks(hideHudRunnable);
        handler.postDelayed(hideHudRunnable, 950);
    }

    private void showSwipeOsd(boolean brightness, float fraction, int pct) {
        if (swipeOsdView == null || isInPipMode()) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) swipeOsdView.getLayoutParams();
        int desiredGravity = (brightness ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL;
        int sideMargin = UiHelper.dp(this, 18);
        int wantLeft = brightness ? sideMargin : 0;
        int wantRight = brightness ? 0 : sideMargin;
        if (lp.gravity != desiredGravity || lp.leftMargin != wantLeft || lp.rightMargin != wantRight) {
            lp.gravity = desiredGravity;
            lp.leftMargin = wantLeft;
            lp.rightMargin = wantRight;
            swipeOsdView.setLayoutParams(lp);
        }
        swipeOsdView.animate().cancel();
        swipeOsdView.setAlpha(1f);
        swipeOsdView.setAutoBrightness(!manualBrightnessOverride);
        swipeOsdView.setState(brightness, fraction, pct);
        if (swipeOsdView.getVisibility() != View.VISIBLE) {
            swipeOsdView.setVisibility(View.VISIBLE);
        }
        handler.removeCallbacks(hideSwipeOsdRunnable);
        handler.postDelayed(hideSwipeOsdRunnable, 950);
    }

    private void refreshHeaderState() {
        if (currentIndex >= 0 && currentIndex < queueTitles.size()) {
            if (titleTv != null) titleTv.setText(queueTitles.get(currentIndex));
            if (queueCountTv != null) {
                if (!isCurrentAudio() && isCurrentRegisteredIptvChannel()) {
                    queueCountTv.setText("● LIVE  •  " + (currentIndex + 1) + " / " + queueUris.size());
                    queueCountTv.setTextColor(Color.parseColor("#F87171"));
                } else {
                    queueCountTv.setText((currentIndex + 1) + " / " + queueUris.size());
                    queueCountTv.setTextColor(Color.parseColor("#B8C4D6"));
                }
            }
            if (musicQueuePositionTv != null) {
                musicQueuePositionTv.setText("NOW PLAYING  •  " + (currentIndex + 1) + " OF " + queueUris.size());
                musicQueuePositionTv.setContentDescription(
                        "Track " + (currentIndex + 1) + " of " + queueUris.size() + " in queue. Open playback queue.");
            }
        }
        DolbyAudioEngine eng = activeAtmosEngine();
        boolean on = eng.isAtmosEnabled();
        final boolean iconOnlyHdr = isIconOnlyUi();
        String fullAtmosLabel = on ? eng.getShortEngineBadge() + " · " + eng.getProfile() : "Sound Lab OFF";
        if (atmosBadgeTv != null) {
            atmosBadgeTv.setContentDescription(fullAtmosLabel);
            atmosBadgeTv.setText(iconOnlyHdr ? "◎" : fullAtmosLabel);
        }
        eng.applySpeakerBalance(activePlayer());
        if (atmosBadgeTv != null && on) {
            atmosBadgeTv.setTextColor(Color.WHITE);
            atmosBadgeTv.setBackground(UiHelper.borderedRectPx(
                    this, Color.argb(68, 56, 189, 248), Color.argb(140, 125, 211, 252), 1, 14));
        } else if (atmosBadgeTv != null) {
            atmosBadgeTv.setTextColor(Color.parseColor("#CBD5E1"));
            atmosBadgeTv.setBackground(UiHelper.borderedRectPx(
                    this, Color.argb(56, 20, 21, 26), Color.argb(56, 255, 255, 255), 1, 14));
        }

        int step = settings.getSeekStepSec();
        if (rwBtn != null) rwBtn.setText("-" + step + "s");
        if (ffBtn != null) ffBtn.setText("+" + step + "s");
        boolean is8d = settings.isSpatial8dEnabled();
        spatial8dEnabled = is8d;

        boolean shufOn = settings.isShuffle();
        if (shuffleBtn != null) {
            setCenteredCardGlyph(shuffleBtn, GLYPH_SHUFFLE, 20,
                    shufOn ? Color.WHITE : Color.parseColor("#C2B8B0"));
            shuffleBtn.setBackground(UiHelper.borderedRectPx(
                    this,
                    Color.argb(shufOn ? 46 : 26, 255, 255, 255),
                    Color.argb(shufOn ? 65 : 20, 255, 255, 255), 1, 16));
        }
        if (musicShuffleDot != null) {
            musicShuffleDot.setVisibility(shufOn ? View.VISIBLE : View.GONE);
        }

        boolean fxActive = on || is8d || settings.isMusicVisualizerOverlayEnabled()
                || Math.abs(currentPitch - 1.0f) > 0.02f;
        if (musicFxStudioBtn != null) {
            setCenteredCardGlyph(musicFxStudioBtn, GLYPH_EQ_SLIDERS, 20,
                    fxActive ? Color.parseColor("#E6B89C") : Color.parseColor("#C2B8B0"));
            musicFxStudioBtn.setBackground(UiHelper.borderedRectPx(
                    this,
                    fxActive ? Color.argb(42, 230, 155, 100) : Color.argb(26, 255, 255, 255),
                    fxActive ? Color.argb(50, 230, 155, 100) : Color.argb(20, 255, 255, 255), 1, 16));
        }
        if (musicFxActiveDot != null) {
            musicFxActiveDot.setVisibility(fxActive ? View.VISIBLE : View.GONE);
        }

        String rep = settings.getRepeatMode();
        boolean repOff = SettingsStore.REPEAT_OFF.equals(rep);
        if (repeatBtn != null) {
            int repGlyph = SettingsStore.REPEAT_ONE.equals(rep) ? GLYPH_REPEAT_ONE : GLYPH_REPEAT;
            setCenteredCardGlyph(repeatBtn, repGlyph, 20,
                    repOff ? Color.parseColor("#C2B8B0") : Color.WHITE);
            repeatBtn.setBackground(UiHelper.borderedRectPx(
                    this,
                    Color.argb(repOff ? 26 : 46, 255, 255, 255),
                    Color.argb(repOff ? 20 : 65, 255, 255, 255), 1, 16));
        }
        if (musicRepeatDot != null) {
            musicRepeatDot.setVisibility(repOff ? View.GONE : View.VISIBLE);
        }
        if (enhanceBtn != null) {
            String enh = settings.getVideoEnhancePreset();
            enhanceBtn.setText(isIconOnlyUi() ? "" : (SettingsStore.ENH_STANDARD.equals(enh) ? "HD" : enh));
            enhanceBtn.setContentDescription("Video Enhance: " + enh);
            int col = SettingsStore.ENH_STANDARD.equals(enh) ? Color.WHITE : UiHelper.ACCENT;
            enhanceBtn.setTextColor(col);
            Drawable g = new PlayerGlyphDrawable(this, GLYPH_ENHANCE, isIconOnlyUi() ? 18 : 17, col);
            g.setBounds(0, 0, g.getIntrinsicWidth(), g.getIntrinsicHeight());
            enhanceBtn.setCompoundDrawables(null, g, null, null);
        }
        if (clockBatteryTv != null) clockBatteryTv.setVisibility(View.GONE);
        if (statusInfoBar != null) {
            boolean show = settings.isShowClockBattery() && !isCurrentAudio();
            statusInfoBar.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) updateStatusInfo();
        }
        if (quickVolBoostChipTv != null) quickVolBoostChipTv.setVisibility(isCurrentAudio() ? View.GONE : View.VISIBLE);
        updateVolBoostChipLabel();
        updateCornerStatusVisibility();
        if (decoderChipTv != null) {
            UniversalPlayer ap = activePlayer();
            decoderChipTv.setVisibility(isCurrentAudio() ? View.GONE : View.VISIBLE);
            String decLabel = ap != null ? ap.getShortEngineBadge() : "HW";
            decoderChipTv.setContentDescription("Decoder: " + decLabel);
            decoderChipTv.setText(isIconOnlyUi() ? "⚙" : decLabel);
        }
        if (quickIptvFavChipTv != null && !isCurrentAudio() && isCurrentIptvStream()
                && currentIndex >= 0 && currentIndex < queueUris.size()) {
            boolean chFav = new IptvStore(this).isFavourite(queueUris.get(currentIndex));
            quickIptvFavChipTv.setText(chFav ? "★ Fav" : "☆ Fav");
            quickIptvFavChipTv.setTextColor(chFav ? UiHelper.AMBER : Color.parseColor("#E2E8F0"));
        }
        if (quickVoiceChipTv != null && !isCurrentAudio()) {
            boolean voiceOn = on && DolbyAudioEngine.PROFILE_VOICE.equals(eng.getProfile());
            quickVoiceChipTv.setText(isIconOnlyUi() ? "◉" : (voiceOn ? "🎙 Voice ON" : "🎙 Voice"));
            quickVoiceChipTv.setContentDescription(voiceOn ? "Clear Voice ON" : "Clear Voice OFF");
            quickVoiceChipTv.setTextColor(voiceOn ? UiHelper.ACCENT : Color.parseColor("#E2E8F0"));
        }
        updateAutoBrightnessUi();
        updateMusicCodecPillText();
        if (isServiceAudioActive()) {
            MusicPlaybackService.getInstance().refreshNotification();
        }
        syncMusicVirtualView();
        refreshFavIcon();
    }

    private void syncMusicVirtualView() {
        UniversalPlayer mp = activePlayer();
        boolean playing = false;
        try {
            playing = isForeground && isCurrentAudio() && activePrepared() && mp != null && mp.isPlaying();
        } catch (Exception ignored) {}
        DolbyAudioEngine eng = activeAtmosEngine();
        String mode = DolbyAudioEngine.VIRTUAL_MODES[eng.getVirtualModeIndex()];
        if (musicVirtualView != null) {
            boolean dtsxProActive = eng.isAtmosEnabled()
                    && DolbyAudioEngine.ENGINE_DTS_X.equals(eng.getSoundEngine());
            // Visualizer visibility is controlled by the user's Visualizer toggle.
            // DTS:X Pro renders its own speaker-field overlay only when the visualizer is shown,
            // so "Visualizer: OFF" / style switching are never locked by the sound engine.
            boolean showVis = isCurrentAudio() && settings.isMusicVisualizerOverlayEnabled();
            musicVirtualView.setVisibility(showVis ? View.VISIBLE : View.GONE);
            musicVirtualView.setVisStyle(settings.getMusicVisStyle());
            musicVirtualView.setColorTheme(settings.getMusicVisColorTheme());
            musicVirtualView.setIntensityPct(settings.getMusicVisIntensity());
            musicVirtualView.setState(playing, eng.isAtmosEnabled(), eng.isAtmos71Enabled(),
                    mode, eng.getSurroundStrength() / 1000f, dtsxProActive && showVis);
        }
        if (musicCenterArtCard != null && !playing) {
            musicCenterArtCard.setScaleX(1.0f);
            musicCenterArtCard.setScaleY(1.0f);
        }
        if (musicWaveSeekBar != null) {
            musicWaveSeekBar.setTimelineStyle(settings.getTimelineStyle());
            musicWaveSeekBar.setPlaying(playing);
        }
    }

    private void toggle3dSound() {
        DolbyAudioEngine eng = activeAtmosEngine();
        boolean currentlyOn = eng.isAtmosEnabled() && eng.isAtmos71Enabled();
        if (currentlyOn) {
            eng.setAtmosEnabled(false);
            showHud("🎧 3D Sound OFF");
        } else {
            eng.setAtmos71Enabled(true);
            eng.setAtmosEnabled(true);
            showHud("🎧 3D Sound ON (Dolby Atmos 7.1)");
        }
        refreshHeaderState();
    }

    private boolean isCurrentFav() {
        if (currentIndex < 0 || currentIndex >= queueUris.size()) return false;
        String uri = queueUris.get(currentIndex);
        if (isCurrentAudio() && UniversalPlayer.isHttpStream(uri)) {
            return new RadioStore(this).isFavourite(uri);
        }
        if (!isCurrentAudio() && isCurrentIptvStream()) {
            return new IptvStore(this).isFavourite(uri);
        }
        if (playlistStore == null) return false;
        for (PlaylistStore.Playlist p : playlistStore.getAll()) {
            if (PlaylistStore.ID_FAVOURITE.equals(p.id)) {
                return p.videoUris.contains(uri);
            }
        }
        return false;
    }

    private void refreshFavIcon() {
        boolean fav = isCurrentFav();
        if (musicFavBtn != null) {
            musicFavBtn.setText("");
            setButtonGlyph(musicFavBtn, fav ? GLYPH_HEART_FILLED : GLYPH_HEART, 18,
                    fav ? Color.parseColor("#FF4D6D") : Color.WHITE);
            musicFavBtn.setContentDescription(fav ? "Remove song from favourites" : "Add song to favourites");
        }
        if (topFavBtn != null) {
            setButtonGlyph(topFavBtn, fav ? GLYPH_STAR_FILLED : GLYPH_STAR_OUTLINE, 18,
                    fav ? UiHelper.AMBER : Color.WHITE);
            topFavBtn.setContentDescription(fav ? "Remove from favourites" : "Add to favourites");
        }
    }

    private void toggleCurrentFavourite() {
        if (currentIndex < 0 || currentIndex >= queueUris.size()) return;
        String uri = queueUris.get(currentIndex);
        if (isCurrentAudio() && UniversalPlayer.isHttpStream(uri)) {
            RadioStore.Station st = new RadioStore.Station();
            st.streamUrl = uri;
            st.name = currentIndex < queueTitles.size() ? queueTitles.get(currentIndex) : "Live Radio";
            st.country = currentIndex < queueArtists.size() ? queueArtists.get(currentIndex) : "Radio";
            st.faviconUrl = currentIndex < queueArtUrls.size() ? queueArtUrls.get(currentIndex) : "";
            boolean added = new RadioStore(this).toggleFavourite(st);
            if (playlistStore != null) {
                playlistStore.removeVideoFromPlaylist(PlaylistStore.ID_FAVOURITE, uri);
            }
            showHud(added ? "★ Station Added to Radio Favourites" : "Removed from Radio Favourites");
            refreshFavIcon();
            return;
        }
        if (!isCurrentAudio() && isCurrentIptvStream()) {
            toggleCurrentIptvFav();
            return;
        }
        if (playlistStore == null) return;
        if (isCurrentFav()) {
            playlistStore.removeVideoFromPlaylist(PlaylistStore.ID_FAVOURITE, uri);
            showHud(isCurrentAudio() ? "Removed from Music Favourites" : "Removed from Video Favourites");
        } else {
            playlistStore.addVideoToPlaylist(PlaylistStore.ID_FAVOURITE, uri);
            showHud(isCurrentAudio() ? "Added to Music Favourites ♥" : "Added to Video Favourites ★");
        }
        refreshFavIcon();
    }

    private boolean isCurrentIptvStream() {
        if (currentIndex < 0 || currentIndex >= queueUris.size()) return false;
        return UniversalPlayer.isHttpStream(queueUris.get(currentIndex));
    }

    private boolean isCurrentRegisteredIptvChannel() {
        if (!isCurrentIptvStream()) return false;
        String url = queueUris.get(currentIndex);
        if (url == null || url.trim().isEmpty()) return false;
        String target = url.trim();
        try {
            for (IptvStore.Channel ch : getIptvCatalogCached()) {
                if (ch != null && ch.url != null && target.equals(ch.url.trim())) {
                    return true;
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private void updateModeVisibility() {
        boolean audio = isCurrentAudio();
        boolean iptv = !audio && isCurrentIptvStream();
        videoTextureView.setAlpha(audio ? 0f : 1f);
        videoTextureView.setVisibility(audio ? View.GONE : View.VISIBLE);
        musicCardView.setVisibility(audio ? View.VISIBLE : View.GONE);
        if (audio) {
            setQuickToolsOpen(false);
            updateAudioOrientationLayout(getResources().getConfiguration());
        }
        if (isBlackoutMode && audio) {
            isBlackoutMode = false;
            if (blackoutOverlay != null) blackoutOverlay.setVisibility(View.GONE);
        }
        if (topBar != null) {
            topBar.setBackground(new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    audio
                            ? new int[]{Color.argb(58, 0, 0, 0), Color.TRANSPARENT}
                            : new int[]{Color.argb(56, 0, 0, 0), Color.argb(14, 0, 0, 0), Color.TRANSPARENT}));
        }
        if (topBarTitleBox != null) topBarTitleBox.setVisibility(audio ? View.GONE : View.VISIBLE);
        if (topBarMusicSpacer != null) topBarMusicSpacer.setVisibility(audio ? View.VISIBLE : View.GONE);
        if (atmosBadgeTv != null) atmosBadgeTv.setVisibility(audio ? View.GONE : View.VISIBLE);
        if (castTopBtn != null) castTopBtn.setVisibility(View.VISIBLE);
        aspectBtn.setVisibility(audio ? View.GONE : View.VISIBLE);
        if (pipBtn != null) pipBtn.setVisibility(audio ? View.GONE : View.VISIBLE);
        if (queueTopBtn != null) {
            // Issue #63: Avoid duplicate Queue (≡) buttons in audio mode — bottom utility bar keeps Queue,
            // while this top slot becomes a convenient Sleep Timer trigger during music playback.
            if (audio) {
                queueTopBtn.setCompoundDrawables(null, null, null, null);
                queueTopBtn.setPadding(0, 0, 0, 0);
                queueTopBtn.setText("◷");
                queueTopBtn.setTextColor(Color.parseColor("#FBBF24"));
                queueTopBtn.setContentDescription("Sleep timer");
            } else {
                queueTopBtn.setText("");
                setButtonGlyph(queueTopBtn, GLYPH_QUEUE, 16, Color.parseColor("#34D399"));
                queueTopBtn.setContentDescription("Open playback queue / playlist");
            }
        }
        boolean isRadioStream = audio && currentIndex >= 0 && currentIndex < queueUris.size()
                && UniversalPlayer.isHttpStream(queueUris.get(currentIndex));
        if (musicRadioRecordBtn != null) {
            musicRadioRecordBtn.setVisibility(isRadioStream ? View.VISIBLE : View.GONE);
            syncRadioRecordButtonState();
        }
        if (musicShareTopBtn != null) {
            boolean showShare = audio && !isRadioStream && (settings == null || settings.isMusicShareEnabled());
            musicShareTopBtn.setVisibility(showShare ? View.VISIBLE : View.GONE);
            if (showShare) {
                boolean live = com.buddyapps.iplay.sync.PartySyncController.isSessionActive();
                musicShareTopBtn.setImageDrawable(UiHelper.makeMusicShareDrawable(
                        this, 20, live ? UiHelper.ACCENT : Color.WHITE, live));
                musicShareTopBtn.setBackground(UiHelper.borderedRectPx(
                        this,
                        live ? UiHelper.withAlpha(UiHelper.ACCENT, 65) : Color.argb(60, 255, 255, 255),
                        live ? UiHelper.withAlpha(UiHelper.ACCENT, 150) : Color.argb(55, 255, 255, 255),
                        1, 18));
            }
        }
        if (topFavBtn != null) topFavBtn.setVisibility(View.GONE);
        if (decoderChipTv != null) decoderChipTv.setVisibility(audio ? View.GONE : View.VISIBLE);
        if (qualityChipTv != null) qualityChipTv.setVisibility(audio ? View.GONE : View.VISIBLE);
        if (quickQualityChipTv != null) quickQualityChipTv.setVisibility(audio ? View.GONE : View.VISIBLE);
        if (quickChannelsChipTv != null) quickChannelsChipTv.setVisibility(iptv ? View.VISIBLE : View.GONE);
        if (quickIptvFavChipTv != null) quickIptvFavChipTv.setVisibility(iptv ? View.VISIBLE : View.GONE);
        if (quickIptvReconnectChipTv != null) quickIptvReconnectChipTv.setVisibility(iptv ? View.VISIBLE : View.GONE);
        if (quickSimilarChipTv != null) quickSimilarChipTv.setVisibility(iptv ? View.VISIBLE : View.GONE);
        if (quickIntroSkipChipTv != null) quickIntroSkipChipTv.setVisibility((!audio && !iptv) ? View.VISIBLE : View.GONE);
        if (quickVoiceChipTv != null) quickVoiceChipTv.setVisibility(audio ? View.GONE : View.VISIBLE);
        if (quickStatsChipTv != null) quickStatsChipTv.setVisibility(audio ? View.GONE : View.VISIBLE);
        if (iptvSwipeHintTv != null && !iptv) iptvSwipeHintTv.setVisibility(View.GONE);
        if (videoQuickBar != null) {
            videoQuickBar.setVisibility(quickToolsOpen && !audio && !isInPipMode() ? View.VISIBLE : View.GONE);
        }
        if (quickVolBoostChipTv != null) quickVolBoostChipTv.setVisibility(isCurrentAudio() ? View.GONE : View.VISIBLE);
        updateVolBoostChipLabel();
        updateCornerStatusVisibility();
        refreshFavIcon();
        if (bottomActionRow != null) bottomActionRow.setVisibility(audio ? View.GONE : View.VISIBLE);
        if (audioTrackBtn != null) audioTrackBtn.setVisibility(audio ? View.GONE : View.VISIBLE);
        if (enhanceBtn != null) enhanceBtn.setVisibility(audio ? View.GONE : View.VISIBLE);
        if (subBtn != null) subBtn.setVisibility(audio ? View.GONE : View.VISIBLE);
        if (audio) {
            hideSeekPreview();
            setControlsVisible(true);
            centerControls.setVisibility(View.GONE);
            String safeTitle = (currentIndex >= 0 && currentIndex < queueTitles.size())
                    ? queueTitles.get(currentIndex) : "";
            String safeArtist = (currentIndex >= 0 && currentIndex < queueArtists.size())
                    ? queueArtists.get(currentIndex) : "";
            MusicPlaybackService svc = isServiceAudioActive() ? MusicPlaybackService.getInstance() : null;
            if (svc != null && svc.hasQueue()) {
                safeTitle = svc.getCurrentTitle();
                safeArtist = svc.getCurrentArtist();
            } else if (currentIndex >= 0 && currentIndex < queueUris.size()) {
                String curU = queueUris.get(currentIndex);
                safeTitle = AudioTagEditor.getOverrideTitle(this, curU, safeTitle);
                safeArtist = AudioTagEditor.getOverrideArtist(this, curU, safeArtist);
            }
            musicTitleTv.setText(safeTitle);
            musicTitleTv.setContentDescription("Song: " + safeTitle);
            musicArtistTv.setText(safeArtist);
            musicArtistTv.setContentDescription("Artist: " + safeArtist);
            refreshFavIcon();
            if (musicStageFrame != null) {
                boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
                boolean tallEnough = land || getResources().getConfiguration().screenHeightDp >= 420;
                musicStageFrame.setVisibility(tallEnough ? View.VISIBLE : View.GONE);
            }
            if (currentIndex >= 0 && currentIndex < queueUris.size()) {
                Bitmap svcBmp = svc != null ? svc.getCachedArtBitmap() : null;
                if (svcBmp != null && !svcBmp.isRecycled()) {
                    if (musicArtIv != null) musicArtIv.setImageBitmap(svcBmp);
                    if (musicCenterArtIv != null) musicCenterArtIv.setImageBitmap(svcBmp);
                    cfCurrentArtBmp = svcBmp;
                    applyAdaptiveMusicBackdrop(svcBmp);
                } else {
                    VideoItem dummy = new VideoItem();
                    dummy.isAudio = true;
                    dummy.uriString = queueUris.get(currentIndex);
                    dummy.albumId = (currentIndex < queueAlbumIds.size()) ? queueAlbumIds.get(currentIndex) : 0L;
                    dummy.artUrl = (svc != null && !svc.getCurrentArtUrl().isEmpty())
                            ? svc.getCurrentArtUrl()
                            : ((currentIndex < queueArtUrls.size()) ? queueArtUrls.get(currentIndex) : "");
                    cfCurrentArtBmp = null;
                    applyAdaptiveMusicBackdrop(null);
                    ThumbnailLoader.loadFullArt(this, dummy, musicArtIv, musicCenterArtIv, new ThumbnailLoader.ArtLoadedCallback() {
                        @Override public void onArtLoaded(Bitmap bitmap) {
                            if (!isFinishing() && !isDestroyed() && isCurrentAudio()) {
                                cfCurrentArtBmp = bitmap;
                                refreshCoverFlowDecks();
                                applyAdaptiveMusicBackdrop(bitmap);
                            }
                        }
                    });
                }
                updateCoverFlowVisibility();
                refreshCoverFlowDecks();
                probeMusicCodecBadgeAsync(queueUris.get(currentIndex));
            }
        }
    }

    /** Real status-bar height from platform resources, used as a safe-area floor on older Android. */
    private int statusBarHeightCompat() {
        try {
            int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
            if (id > 0) return getResources().getDimensionPixelSize(id);
        } catch (Throwable ignored) {}
        return UiHelper.dp(this, 28);
    }

    private void updateClockBattery(boolean force) {
        if (!settings.isShowClockBattery()) return;
        long now = System.currentTimeMillis();
        if (!force && (now - lastClockBatteryMs) < 15000L) return;
        lastClockBatteryMs = now;
        String time = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());
        int pct = -1;
        try {
            Intent bat = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bat != null) {
                int level = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                if (level >= 0 && scale > 0) pct = Math.round((level * 100f) / scale);
            }
        } catch (Throwable ignored) {}
        clockBatteryTv.setText(pct >= 0 ? time + " • " + pct + "%" : time);
    }

    private void applyConfiguredOrientation() {
        if (manualRotateState == 1) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            return;
        } else if (manualRotateState == 2) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            return;
        }

        if (isCurrentAudio()) {
            if (settings == null || !settings.isAudioRotateWithSensor()) {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
                return;
            }
        }

        String mode = settings.getRotateMode();
        if (SettingsStore.ROTATE_LANDSCAPE.equals(mode)) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        } else if (SettingsStore.ROTATE_PORTRAIT.equals(mode)) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        } else if (SettingsStore.ROTATE_MATCH_VIDEO.equals(mode)) {
            if (!isCurrentAudio() && isPrepared && videoWidth > videoHeight) {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            } else if (!isCurrentAudio() && isPrepared && videoHeight > videoWidth) {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);
            } else {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR);
            }
        } else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR);
        }
    }

    private void cycleOrientation() {
        manualRotateState = (manualRotateState + 1) % 3;
        applyConfiguredOrientation();
        String msg = manualRotateState == 0 ? "Auto-Rotation ON"
                : (manualRotateState == 1 ? "Landscape Lock" : "Portrait Lock");
        showHud(msg);
        scheduleHideControls();
    }

    private void playAtIndex(int index) {
        if (queueUris.isEmpty()) return;
        RadioRecorder.stopIfRecording("Track changed");
        syncRadioRecordButtonState();
        saveCurrentPosition();
        abLoopStartMs = -1;
        abLoopEndMs = -1;
        videoZoom = 1.0f;
        videoMirrored = false;
        hold2xActive = false;
        isBlackoutMode = false;
        if (blackoutOverlay != null) blackoutOverlay.setVisibility(View.GONE);
        applyVideoTransform();
        hideSeekPreview();
        if (seekPreviewIv != null) seekPreviewIv.setImageDrawable(null);
        lastFetchedTargetMs = -1;
        releasePlayer();
        isPrepared = false;
        int nextIdx = (index + queueUris.size()) % queueUris.size();
        if (nextIdx != backupTriedForIndex) backupTriedForIndex = -1;
        currentIndex = nextIdx;
        refreshHeaderState();
        updateModeVisibility();

        final boolean audio = isCurrentAudio();
        if (audio) {
            com.buddyapps.iplay.sync.PartySyncController.disconnectReceivingIfActive();
            MusicPlaybackService.setListener(serviceListener);
            MusicPlaybackService.playQueue(
                    this, queueUris, queueTitles, queueArtists,
                    queueIsAudio, queueAlbumIds, queueArtUrls, currentIndex, SPEEDS[speedIndex]);
            if (isPartySyncHostActive()) {
                VideoItem curSync = com.buddyapps.iplay.sync.PartySyncController.get(this).player.getCurrentSong();
                if (curSync != null) partySyncUiListener.onTrackChanged(curSync);
            } else if (MusicPlaybackService.getInstance() != null) {
                MusicPlaybackService.getInstance().setPlaybackPitch(currentPitch);
            }
            if (settings.isBackgroundAudio() && !settings.isZeroBackgroundBattery()) {
                requestNotificationPermissionOnce();
            }
            return;
        }
        // Opening a Video / IPTV / non-audio file: always stop active music & party sync immediately!
        com.buddyapps.iplay.sync.PartySyncController.stopIfActive();
        try {
            PartySyncManager pm = PartySyncManager.getActiveInstance();
            if (pm != null) pm.stopAll();
        } catch (Throwable ignored) {}
        if (MusicPlaybackService.getInstance() != null) {
            MusicPlaybackService.stopPlayback(this);
        }
        if (settings != null) settings.clearAudioSession();
        if (!surfaceReady) return;

        final String uriStr = queueUris.get(currentIndex);
        final String curTitle = (currentIndex >= 0 && currentIndex < queueTitles.size())
                ? queueTitles.get(currentIndex) : "Live Channel";
        final boolean isHttpLive = UniversalPlayer.isHttpStream(uriStr);
        handler.removeCallbacks(iptvTimeoutRunnable);
        iptvErrorPopupShown = false;
        iptvPlayStartMs = System.currentTimeMillis();
        if (iptvLoadingBox != null) {
            if (isHttpLive && !isInPipMode()) {
                if (iptvLoadingTv != null) iptvLoadingTv.setText(AppLang.tr(this, "📡 Connecting " + curTitle + "…"));
                iptvLoadingBox.setVisibility(View.VISIBLE);
            } else {
                iptvLoadingBox.setVisibility(View.GONE);
            }
        }
        mediaPlayer = new UniversalPlayer(this, audio);
        mediaPlayer.setBufferingListener(new UniversalPlayer.BufferingListener() {
            @Override public void onBuffering(final boolean buffering) {
                handler.post(new Runnable() {
                    @Override public void run() {
                        if (iptvLoadingBox == null || isCurrentAudio() || !isCurrentIptvStream()) return;
                        if (isInPipMode()) {
                            iptvLoadingBox.setVisibility(View.GONE);
                            return;
                        }
                        if (buffering) {
                            if (iptvLoadingTv != null) iptvLoadingTv.setText(AppLang.tr(PlayerActivity.this, "📡 Buffering…"));
                            iptvLoadingBox.setVisibility(View.VISIBLE);
                        } else if (isPrepared) {
                            iptvLoadingBox.setVisibility(View.GONE);
                        }
                    }
                });
            }
        });
        if (!audio && surfaceReady && videoSurface != null && videoSurface.isValid()) {
            mediaPlayer.setSurfaceContainerSize(rootLayout.getWidth(), rootLayout.getHeight());
            mediaPlayer.setSurface(videoSurface);
        }
        mediaPlayer.setCallbacks(new UniversalPlayer.Callbacks() {
            @Override
            public void onPrepared(UniversalPlayer p) {
                if (isFinishing() || isDestroyed() || mediaPlayer != p) return;
                isPrepared = true;
                handler.removeCallbacks(iptvTimeoutRunnable);
                if (iptvLoadingBox != null) iptvLoadingBox.setVisibility(View.GONE);
                final boolean httpLive = UniversalPlayer.isHttpStream(uriStr);
                if (httpLive && !isCurrentAudio() && !isCurrentRegisteredIptvChannel()) {
                    // #55: Safe runtime check — only auto-switch to Audio Player when the stream has
                    // ZERO video tracks AND zero dimensions after buffering settles (never kills slow video streams!).
                    final UniversalPlayer preparedRef = p;
                    handler.postDelayed(new Runnable() {
                        @Override public void run() {
                            if (isFinishing() || isDestroyed() || mediaPlayer != preparedRef || isCurrentAudio()) return;
                            try {
                                int vw = preparedRef.getVideoWidth();
                                int vh = preparedRef.getVideoHeight();
                                if (vw <= 0 && vh <= 0 && !preparedRef.hasVideoTrack()
                                        && preparedRef.isPlaying()
                                        && preparedRef.getAudioTracks().size() > 0) {
                                    switchVideoToAudioOnly();
                                    showHud("🎵 Audio-only stream — switched to Audio Player");
                                }
                            } catch (Throwable ignored) {}
                        }
                    }, 4500L);
                }
                if (isCurrentRegisteredIptvChannel() && iptvSwipeHintTv != null && !isInPipMode()) {
                    iptvSwipeHintTv.setVisibility(View.VISIBLE);
                    iptvSwipeHintTv.setAlpha(1f);
                    handler.postDelayed(new Runnable() {
                        @Override public void run() {
                            if (isFinishing() || isDestroyed()) return;
                            if (iptvSwipeHintTv != null && iptvSwipeHintTv.getVisibility() == View.VISIBLE) {
                                iptvSwipeHintTv.animate().alpha(0f).setDuration(350).withEndAction(new Runnable() {
                                    @Override public void run() {
                                        if (iptvSwipeHintTv != null) iptvSwipeHintTv.setVisibility(View.GONE);
                                    }
                                }).start();
                            }
                        }
                    }, 3600L);
                }
                // Attach Atmos DSP + non-zero speaker gain BEFORE starting AudioTrack so EffectChain
                // never latches an initial (0, 0) track volume on AIDL HAL devices.
                autoSelectPreferredAudioTrack(p);
                int sid = p.getAudioSessionId();
                if (atmosEngine != null) {
                    if (sid > 0) atmosEngine.attachToSession(sid);
                    atmosEngine.applySpeakerBalance(p);
                    p.setSoftwareVolumePercent(atmosEngine.getVolumeBoostPct());
                }
                if (httpLive) {
                    requestAudioFocus();
                    p.start();
                    if (settings != null && settings.isPrefetchNextChannel() && queueUris.size() > 1) {
                        final int nextIdx = (currentIndex + 1) % queueUris.size();
                        final String nextUrl = queueUris.get(nextIdx);
                        if (nextUrl != null && UniversalPlayer.isHttpStream(nextUrl)) {
                            handler.postDelayed(new Runnable() {
                                @Override public void run() {
                                    if (isFinishing() || isDestroyed() || !settings.isPrefetchNextChannel()) return;
                                    new Thread(new Runnable() {
                                        @Override public void run() {
                                            java.net.HttpURLConnection conn = null;
                                            try {
                                                conn = (java.net.HttpURLConnection) new java.net.URL(nextUrl).openConnection();
                                                conn.setRequestMethod("HEAD");
                                                conn.setConnectTimeout(2500);
                                                conn.setReadTimeout(2500);
                                                conn.setRequestProperty("User-Agent", IptvStore.DEFAULT_STREAM_UA);
                                                conn.getResponseCode();
                                            } catch (Throwable ignored) {
                                            } finally {
                                                if (conn != null) try { conn.disconnect(); } catch (Throwable ignored) {}
                                            }
                                        }
                                    }, "iPlayPrefetch").start();
                                }
                            }, 3500L);
                        }
                    }
                    // Warm the quality menu after playback is already running, so the tiny
                    // master-playlist fetch never competes with the first live frames.
                    handler.postDelayed(new Runnable() {
                        @Override public void run() {
                            if (isFinishing() || isDestroyed()) return;
                            if (mediaPlayer == p && UniversalPlayer.isHttpStream(p.getMasterUriStr())) {
                                loadVariantsThen(null);
                            }
                        }
                    }, 6000L);
                }
                if (!audio) {
                    int pw = p.getVideoWidth();
                    int ph = p.getVideoHeight();
                    if (pw > 0 && ph > 0) {
                        videoWidth = pw;
                        videoHeight = ph;
                        updateSurfaceSize();
                    }
                    applyVideoEnhanceFilter();
                    if (manualRotateState == 0 && SettingsStore.ROTATE_MATCH_VIDEO.equals(settings.getRotateMode())) {
                        applyConfiguredOrientation();
                    }
                    updateQualityChipLabel();
                    applyInitialSubtitleState(p);
                    if (httpLive) {
                        new Thread(new Runnable() {
                            @Override public void run() {
                                IptvStore st = new IptvStore(PlayerActivity.this);
                                st.markChannelResult(uriStr, true);
                                st.recordRecentChannel(uriStr);
                            }
                        }).start();
                    }
                }
                int dur = Math.max(0, p.getDuration());
                if (seekBar != null) seekBar.setMax(dur);
                if (totalTimeTv != null) totalTimeTv.setText(VideoItem.formatDuration(dur));

                if (!httpLive) {
                    if (!p.consumeSuppressResumeRestore()) {
                        int saved = settings.getSavedPosition(uriStr);
                        if (saved > 2000 && saved < dur - 3000) {
                            int rwMs = settings.getAutoRewindOnResumeSec() * 1000;
                            p.seekTo(Math.max(0, saved - rwMs));
                        }
                    }
                    requestAudioFocus();
                    p.start();
                }

                // Re-commit non-zero speaker balance right after start()
                atmosEngine.applySpeakerBalance(p);
                applySpeed();
                refreshHeaderState();
                handler.removeCallbacks(routeReattachRunnable);
                handler.postDelayed(new Runnable() {
                    @Override public void run() {
                        if (isPrepared && mediaPlayer != null && atmosEngine != null) {
                            if (atmosEngine.getActiveOutputRoute().isBluetooth) {
                                atmosEngine.reattachSession();
                            } else {
                                atmosEngine.applyCurrentSettings();
                            }
                            atmosEngine.applySpeakerBalance(mediaPlayer);
                        }
                    }
                }, 240);
                updatePlayPauseLabels();
                scheduleHideControls();
                scheduleSystemAudioBlockCheck();
                if (!audio && !isInPipMode()) {
                    applyAmbientBrightness();
                }
            }

            @Override
            public void onVideoSizeChanged(UniversalPlayer p, int width, int height) {
                if (!audio && width > 0 && height > 0) {
                    videoWidth = width;
                    videoHeight = height;
                    updateSurfaceSize();
                    updateQualityChipLabel();
                    applyInitialSubtitleState(p);
                }
            }

            @Override
            public void onCompletion(UniversalPlayer p) {
                if (mediaPlayer != p) return;
                settings.savePosition(uriStr, p.getDuration(), p.getDuration());
                if (stopAfterCurrentTrack) {
                    stopAfterCurrentTrack = false;
                    updateSleepBtnLabel();
                    updatePlayPauseLabels();
                    setControlsVisible(true);
                    showHud("⏱ Stopped After Track");
                    return;
                }
                String rep = settings.getRepeatMode();
                if (SettingsStore.REPEAT_ONE.equals(rep)) {
                    playAtIndex(currentIndex);
                } else if (settings.isAutoPlayNext()) {
                    if (SettingsStore.REPEAT_ALL.equals(rep) || currentIndex < queueUris.size() - 1 || settings.isShuffle()) {
                        playNext(false);
                    } else {
                        updatePlayPauseLabels();
                        setControlsVisible(true);
                    }
                } else {
                    updatePlayPauseLabels();
                    setControlsVisible(true);
                }
            }

            @Override
            public void onError(UniversalPlayer p, final String message) {
                if (isFinishing() || isDestroyed() || mediaPlayer != p) return;
                handler.removeCallbacks(iptvTimeoutRunnable);
                if (UniversalPlayer.isHttpStream(uriStr)) {
                    final int failedIdx = currentIndex;
                    final UniversalPlayer failedPlayer = p;
                    new Thread(new Runnable() {
                        @Override public void run() {
                            IptvStore store = new IptvStore(PlayerActivity.this);
                            store.markChannelResult(uriStr, false);
                            final String backup = (backupTriedForIndex != failedIdx)
                                    ? store.findBackupChannelUrl(curTitle, uriStr) : null;
                            if (backup != null && !backup.isEmpty()) {
                                handler.post(new Runnable() {
                                    @Override public void run() {
                                        if (isFinishing() || isDestroyed() || mediaPlayer != failedPlayer || isPrepared) return;
                                        if (failedIdx >= 0 && failedIdx < queueUris.size()) {
                                            backupTriedForIndex = failedIdx;
                                            queueUris.set(failedIdx, backup);
                                            playAtIndex(failedIdx);
                                        }
                                    }
                                });
                            }
                        }
                    }).start();
                    long elapsed = Math.max(0L, System.currentTimeMillis() - iptvPlayStartMs);
                    long delayMs = Math.max(0L, 5200L - elapsed);
                    if (iptvLoadingBox != null && delayMs > 0L) {
                        if (iptvLoadingTv != null) iptvLoadingTv.setText(AppLang.tr(PlayerActivity.this, "📡 Checking stream…"));
                        iptvLoadingBox.setVisibility(View.VISIBLE);
                    }
                    handler.postDelayed(new Runnable() {
                        @Override public void run() {
                            if (isFinishing() || isDestroyed() || mediaPlayer != failedPlayer || isPrepared) return;
                            if (iptvLoadingBox != null) iptvLoadingBox.setVisibility(View.GONE);
                            showIptvErrorSimilarPopup(uriStr, curTitle, message);
                        }
                    }, delayMs);
                } else {
                    if (iptvLoadingBox != null) iptvLoadingBox.setVisibility(View.GONE);
                    Toast.makeText(PlayerActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onPlayStateChanged(boolean playing) {
                if (isFinishing() || isDestroyed() || mediaPlayer == null) return;
                updatePlayPauseLabels();
            }
        });
        selectedQualityHeight = 0;
        currentStreamVariants.clear();
        variantsFetchInFlight = false;
        pendingVariantAction = null;
        updateModeVisibility();
        updateQualityChipLabel();
        updateAutoBrightnessUi();
        if (isHttpLive) {
            handler.postDelayed(iptvTimeoutRunnable, 12500L);
        }
        mediaPlayer.openAndPrepareAsync(uriStr);
    }

    private List<IptvStore.Channel> getIptvCatalogCached() {
        if (cachedIptvCatalog == null || cachedIptvCatalog.isEmpty()) {
            cachedIptvCatalog = new IptvStore(this).getChannelsOrdered("All", "", false);
        }
        return cachedIptvCatalog;
    }

    private String resolveCurrentIptvCategory(String curUri, String curArtist) {
        for (IptvStore.Channel ch : getIptvCatalogCached()) {
            if (curUri != null && curUri.equals(ch.url)) {
                return ch.group != null ? ch.group : "General";
            }
        }
        if (curArtist != null && curArtist.contains("• IPTV")) {
            return curArtist.replace("• IPTV", "").trim();
        }
        return "";
    }

    private List<IptvStore.Channel> findSimilarIptvChannels(String curUri, String curTitle, String curArtist, int limit, boolean padWithOthers) {
        List<IptvStore.Channel> all = getIptvCatalogCached();
        String curCat = resolveCurrentIptvCategory(curUri, curArtist);
        String[] words = (curTitle != null ? curTitle : "").toLowerCase(Locale.US)
                .replaceAll("[^a-z0-9\\s]", " ").trim().split("\\s+");
        List<IptvStore.Channel> sameWord = new ArrayList<>();
        List<IptvStore.Channel> sameCat = new ArrayList<>();
        List<IptvStore.Channel> others = new ArrayList<>();
        for (IptvStore.Channel ch : all) {
            if (ch.url == null || ch.url.equals(curUri) || ch.verifiedLive == 0) continue;
            boolean catMatch = !curCat.isEmpty() && ch.group != null && ch.group.equalsIgnoreCase(curCat);
            boolean wordMatch = false;
            String nLo = ch.name != null ? ch.name.toLowerCase(Locale.US) : "";
            for (String w : words) {
                if (w.length() >= 3 && !w.equals("1080p") && !w.equals("720p") && !w.equals("576p")
                        && !w.equals("live") && !w.equals("india") && nLo.contains(w)) {
                    wordMatch = true;
                    break;
                }
            }
            if (wordMatch) sameWord.add(ch);
            else if (catMatch) sameCat.add(ch);
            else if (padWithOthers) others.add(ch);
        }
        List<IptvStore.Channel> out = new ArrayList<>();
        out.addAll(sameWord);
        out.addAll(sameCat);
        if (padWithOthers && out.size() < limit) {
            out.addAll(others);
        }
        if (limit > 0 && out.size() > limit) {
            return new ArrayList<>(out.subList(0, limit));
        }
        return out;
    }

    private void switchToIptvChannel(IptvStore.Channel ch) {
        if (ch == null || ch.url == null || ch.url.isEmpty()) return;
        QueueTransfer.putStreamHeaders(ch.url, ch.userAgent, ch.referrer);
        hideOverlay();
        for (int i = 0; i < queueUris.size(); i++) {
            if (ch.url.equals(queueUris.get(i))) {
                playAtIndex(i);
                return;
            }
        }
        queueUris.add(ch.url);
        queueTitles.add(ch.name != null ? ch.name : "Live Channel");
        queueArtists.add((ch.group != null && !ch.group.isEmpty() ? ch.group : "Live TV") + " • IPTV");
        queueIsAudio.add(false);
        queueAlbumIds.add(0L);
        playAtIndex(queueUris.size() - 1);
    }

    private void toggleCurrentIptvFav() {
        if (currentIndex < 0 || currentIndex >= queueUris.size()) return;
        String uri = queueUris.get(currentIndex);
        boolean added = new IptvStore(this).toggleFavourite(uri);
        if (playlistStore != null) {
            playlistStore.removeVideoFromPlaylist(PlaylistStore.ID_FAVOURITE, uri);
        }
        refreshHeaderState();
        refreshFavIcon();
        showHud(added ? "★ Channel Added to IPTV Favourites" : "Removed from IPTV Favourites");
    }

    private void toggleVoiceClearPreset() {
        DolbyAudioEngine eng = activeAtmosEngine();
        boolean isVoiceOn = eng.isAtmosEnabled() && DolbyAudioEngine.PROFILE_VOICE.equals(eng.getProfile());
        if (isVoiceOn) {
            eng.setProfile(DolbyAudioEngine.PROFILE_MOVIE);
            eng.setBassStrength(680);
            eng.setSurroundStrength(820);
            showHud("🎙 Voice Clarity OFF (Cinema Balanced)");
        } else {
            eng.setAtmosEnabled(true);
            eng.setAtmos71Enabled(true);
            eng.setProfile(DolbyAudioEngine.PROFILE_VOICE);
            eng.setBassStrength(280);
            eng.setDialogueBoost(920);
            eng.setSurroundStrength(520);
            showHud("🎙 Clear Voice Dialogue Boost ON");
        }
        syncSoundLabLive(true);
    }

    private void showVideoMediaStatsDialog() {
        UniversalPlayer mp = activePlayer();
        DolbyAudioEngine eng = activeAtmosEngine();
        DolbyAudioEngine.OutputRouteInfo route = eng.getActiveOutputRoute();
        String uriStr = (currentIndex >= 0 && currentIndex < queueUris.size()) ? queueUris.get(currentIndex) : "";
        String title = (currentIndex >= 0 && currentIndex < queueTitles.size()) ? queueTitles.get(currentIndex) : "Media";
        String engineName = (mp != null) ? mp.getShortEngineBadge() : "HW";
        String streamTag = (mp != null && activePrepared()) ? mp.getDetailedCodecInfo() : "Preparing…";
        String resStr = (videoWidth > 0 && videoHeight > 0) ? (videoWidth + " × " + videoHeight + " px") : "Audio / Auto";
        String durStr = (mp != null && activePrepared() && mp.getDuration() > 0)
                ? VideoItem.formatDuration(mp.getDuration())
                : (UniversalPlayer.isHttpStream(uriStr) ? "Live Stream" : "—");
        String msg = "Title: " + title
                + "\nType: " + (isCurrentIptvStream() ? "Live IPTV Stream" : "Video File")
                + "\nResolution: " + resStr
                + "\nAspect Ratio: " + ASPECT_LABELS[aspectMode] + (videoZoom > 1.02f ? (" (" + String.format(Locale.US, "%.2fx Zoom", videoZoom) + ")") : "")
                + "\nDecoder: " + engineName + ((mp != null && mp.isUsingVlc()) ? " (LibVLC FFmpeg)" : " (Android Hardware)")
                + "\nSpeed / Pitch: " + SPEEDS[speedIndex] + "x  /  " + String.format(Locale.US, "%.2fx", currentPitch)
                + "\nDuration: " + durStr
                + "\nAudio Route: " + route.shortBadge
                + "\nDolby Atmos: " + (eng.isAtmosEnabled() ? (eng.getProfile() + (eng.isAtmos71Enabled() ? " 7.1" : "")) : "OFF")
                + "\nStream Info: " + streamTag
                + (uriStr.isEmpty() ? "" : "\nSource: " + uriStr);
        new AlertDialog.Builder(this)
                .setTitle("📊 Video & Stream Stats")
                .setMessage(msg)
                .setNeutralButton("Switch Decoder", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) { cycleDecoderMode(); }
                })
                .setPositiveButton("Close", null)
                .show();
    }

    private void showLiveChannelBrowserDialog() {
        if (isCurrentAudio()) return;
        IptvStore store = new IptvStore(this);
        final List<IptvStore.Channel> allChs = store.getChannelsOrdered("All", "", false);
        if (allChs.isEmpty()) {
            Toast.makeText(this, "No IPTV channels available", Toast.LENGTH_SHORT).show();
            return;
        }
        final List<IptvStore.Channel> recentChs = store.getRecentChannels(8);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_MODAL, UiHelper.ACCENT_DIM, 1, 18));
        int pad = UiHelper.dp(this, 14);
        box.setPadding(pad, pad, pad, pad);

        TextView hdr = new TextView(this);
        hdr.setText("📡 Live Channel Switcher (" + allChs.size() + ")");
        hdr.setTextColor(UiHelper.TEXT_PRIMARY);
        hdr.setTextSize(16);
        hdr.setTypeface(null, Typeface.BOLD);
        box.addView(hdr);

        EditText searchBox = new EditText(this);
        searchBox.setHint("Search channel name or category…");
        searchBox.setTextColor(UiHelper.TEXT_PRIMARY);
        searchBox.setHintTextColor(UiHelper.TEXT_SECONDARY);
        searchBox.setTextSize(13);
        searchBox.setSingleLine(true);
        searchBox.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 9),
                UiHelper.dp(this, 12), UiHelper.dp(this, 9));
        searchBox.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 12));
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sbLp.topMargin = UiHelper.dp(this, 8);
        box.addView(searchBox, sbLp);

        final List<IptvStore.Channel> shown = new ArrayList<>();
        final AlertDialog dlg = new AlertDialog.Builder(this).setView(box).create();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        final ListView lv = new ListView(this);
        lv.setDividerHeight(UiHelper.dp(this, 1));
        final BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return shown.size(); }
            @Override public Object getItem(int pos) { return shown.get(pos); }
            @Override public long getItemId(int pos) { return pos; }
            @Override public View getView(int pos, View cv, ViewGroup parent) {
                LinearLayout row = (cv instanceof LinearLayout) ? (LinearLayout) cv : new LinearLayout(PlayerActivity.this);
                row.removeAllViews();
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(UiHelper.dp(PlayerActivity.this, 6), UiHelper.dp(PlayerActivity.this, 8),
                        UiHelper.dp(PlayerActivity.this, 6), UiHelper.dp(PlayerActivity.this, 8));
                IptvStore.Channel ch = shown.get(pos);
                TextView tv = new TextView(PlayerActivity.this);
                String tag = ch.isFavourite ? "★ " : (ch.verifiedLive == 1 ? "● " : "");
                tv.setText(tag + ch.name);
                tv.setTextColor(UiHelper.TEXT_PRIMARY);
                tv.setTextSize(13.5f);
                tv.setTypeface(null, Typeface.BOLD);
                tv.setSingleLine(true);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(tv);

                TextView grp = new TextView(PlayerActivity.this);
                grp.setText(ch.group != null ? ch.group : "Live");
                grp.setTextColor(UiHelper.ACCENT);
                grp.setTextSize(10.5f);
                row.addView(grp);
                return row;
            }
        };
        lv.setAdapter(adapter);
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                if (pos >= 0 && pos < shown.size()) {
                    dlg.dismiss();
                    switchToIptvChannel(shown.get(pos));
                }
            }
        });

        final Runnable[] refreshList = new Runnable[1];
        final int[] filterMode = {0}; // 0=All, 1=Recent, 2=Favs
        final String[] queryHolder = {""};
        refreshList[0] = new Runnable() {
            @Override public void run() {
                shown.clear();
                String q = queryHolder[0].toLowerCase(Locale.US).trim();
                List<IptvStore.Channel> src = (filterMode[0] == 1 && !recentChs.isEmpty()) ? recentChs : allChs;
                for (IptvStore.Channel ch : src) {
                    if (filterMode[0] == 2 && !ch.isFavourite) continue;
                    if (!q.isEmpty()) {
                        String n = ch.name != null ? ch.name.toLowerCase(Locale.US) : "";
                        String g = ch.group != null ? ch.group.toLowerCase(Locale.US) : "";
                        if (!n.contains(q) && !g.contains(q)) continue;
                    }
                    shown.add(ch);
                    if (shown.size() >= 120) break;
                }
                adapter.notifyDataSetChanged();
            }
        };

        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trLp.topMargin = UiHelper.dp(this, 8);
        tabRow.setLayoutParams(trLp);
        final String[] tabNames = {"All Live", "🕒 Recent", "★ Favourites"};
        final TextView[] tabPills = new TextView[3];
        for (int i = 0; i < 3; i++) {
            final int ti = i;
            TextView p = UiHelper.makePill(this, tabNames[i], i == 0);
            p.setTextSize(11);
            p.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = UiHelper.dp(this, 6);
            p.setLayoutParams(lp);
            tabPills[i] = p;
            p.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    filterMode[0] = ti;
                    for (int k = 0; k < 3; k++) {
                        boolean sel = (k == ti);
                        tabPills[k].setTextColor(sel
                                ? (UiHelper.isLightTheme(PlayerActivity.this) ? 0xFFFFFFFF : UiHelper.BG_DARK)
                                : UiHelper.TEXT_SECONDARY);
                        tabPills[k].setBackground(sel
                                ? UiHelper.roundRectPx(PlayerActivity.this, UiHelper.ACCENT, 18)
                                : UiHelper.borderedRectPx(PlayerActivity.this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 18));
                    }
                    refreshList[0].run();
                }
            });
            tabRow.addView(p);
        }
        box.addView(tabRow);

        LinearLayout.LayoutParams lvLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 290));
        lvLp.topMargin = UiHelper.dp(this, 8);
        box.addView(lv, lvLp);

        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                queryHolder[0] = s != null ? s.toString() : "";
                refreshList[0].run();
            }
        });
        refreshList[0].run();

        Button closeBtn = new Button(this);
        closeBtn.setText("Close");
        closeBtn.setAllCaps(false);
        closeBtn.setTextColor(UiHelper.isLightTheme(this) ? 0xFFFFFFFF : UiHelper.BG_DARK);
        closeBtn.setBackground(UiHelper.roundRectPx(this, UiHelper.ACCENT, 12));
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 38));
        cbLp.topMargin = UiHelper.dp(this, 8);
        closeBtn.setLayoutParams(cbLp);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
        box.addView(closeBtn);
        dlg.show();
    }

    private void showIptvErrorSimilarPopup(final String failedUri, final String failedTitle, String reason) {
        if (isFinishing() || isDestroyed() || iptvErrorPopupShown) return;
        iptvErrorPopupShown = true;
        if (iptvLoadingBox != null) iptvLoadingBox.setVisibility(View.GONE);

        overlayContainer.removeAllViews();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_MODAL, UiHelper.blendColor(UiHelper.BORDER_SUBTLE, Color.parseColor("#EF4444"), 0.5f), 1, 18));
        int pad = UiHelper.dp(this, 16);
        card.setPadding(pad, pad, pad, pad);
        card.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {} });

        TextView titleTv = new TextView(this);
        titleTv.setText("📡 Channel Abhi Kaam Nahi Kar Raha");
        titleTv.setTextColor(UiHelper.TEXT_PRIMARY);
        titleTv.setTextSize(16);
        titleTv.setTypeface(null, Typeface.BOLD);
        card.addView(titleTv);

        TextView msgTv = new TextView(this);
        msgTv.setText("“" + failedTitle + "” abhi nahi chal raha hai (internet problem ya stream offline ho sakta hai). Aap koi dusra next ya similar channel dekhein:");
        msgTv.setTextColor(UiHelper.TEXT_SECONDARY);
        msgTv.setTextSize(12.5f);
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mLp.topMargin = UiHelper.dp(this, 6);
        msgTv.setLayoutParams(mLp);
        card.addView(msgTv);

        String curArtist = (currentIndex >= 0 && currentIndex < queueArtists.size()) ? queueArtists.get(currentIndex) : "";
        List<IptvStore.Channel> sims = findSimilarIptvChannels(failedUri, failedTitle, curArtist, 6, true);
        if (!sims.isEmpty()) {
            TextView simLbl = new TextView(this);
            simLbl.setText("📺 Similar Channels");
            simLbl.setTextColor(UiHelper.ACCENT);
            simLbl.setTextSize(12);
            simLbl.setTypeface(null, Typeface.BOLD);
            LinearLayout.LayoutParams slLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slLp.topMargin = UiHelper.dp(this, 10);
            slLp.bottomMargin = UiHelper.dp(this, 6);
            simLbl.setLayoutParams(slLp);
            card.addView(simLbl);

            ScrollView sv = new ScrollView(this);
            sv.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 196)));
            LinearLayout simList = new LinearLayout(this);
            simList.setOrientation(LinearLayout.VERTICAL);
            for (final IptvStore.Channel ch : sims) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(UiHelper.borderedRectPx(
                        this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 12));
                row.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 7),
                        UiHelper.dp(this, 10), UiHelper.dp(this, 7));
                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rLp.bottomMargin = UiHelper.dp(this, 6);
                row.setLayoutParams(rLp);

                FrameLayout logoTile = new FrameLayout(this);
                logoTile.setBackground(UiHelper.roundRectPx(this,
                        UiHelper.isPureBlackAmoled(this) ? Color.parseColor("#14141C") : Color.parseColor("#F3F3F7"), 8));
                logoTile.setClipToOutline(true);
                logoTile.setLayoutParams(new LinearLayout.LayoutParams(UiHelper.dp(this, 40), UiHelper.dp(this, 28)));
                TextView mono = new TextView(this);
                mono.setTextSize(11);
                mono.setTypeface(null, Typeface.BOLD);
                mono.setGravity(Gravity.CENTER);
                logoTile.addView(mono, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                ImageView iv = new ImageView(this);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                logoTile.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                IptvLogoLoader.loadLogo(this, ch.name, ch.logo, iv, mono);
                row.addView(logoTile);

                LinearLayout tCol = new LinearLayout(this);
                tCol.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams tcLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                tcLp.leftMargin = UiHelper.dp(this, 10);
                tCol.setLayoutParams(tcLp);
                TextView cName = new TextView(this);
                cName.setText(ch.name);
                cName.setTextColor(UiHelper.TEXT_PRIMARY);
                cName.setTextSize(13);
                cName.setTypeface(null, Typeface.BOLD);
                cName.setSingleLine(true);
                cName.setEllipsize(TextUtils.TruncateAt.END);
                tCol.addView(cName);
                TextView cGrp = new TextView(this);
                cGrp.setText(ch.group != null ? ch.group : "Live TV");
                cGrp.setTextColor(UiHelper.TEXT_SECONDARY);
                cGrp.setTextSize(10.5f);
                tCol.addView(cGrp);
                row.addView(tCol);

                TextView playPill = UiHelper.makePill(this, "▶ Play", true);
                playPill.setTextSize(11);
                playPill.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 4), UiHelper.dp(this, 10), UiHelper.dp(this, 4));
                row.addView(playPill);

                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { switchToIptvChannel(ch); }
                });
                simList.addView(row);
            }
            sv.addView(simList);
            card.addView(sv);
        }

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = UiHelper.dp(this, 10);
        btnRow.setLayoutParams(brLp);

        TextView nextBtn = UiHelper.makePill(this, "⏭ Next Channel", true);
        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f);
        nLp.rightMargin = UiHelper.dp(this, 6);
        nextBtn.setLayoutParams(nLp);
        nextBtn.setPadding(0, UiHelper.dp(this, 9), 0, UiHelper.dp(this, 9));
        nextBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                hideOverlay();
                playNext(true);
            }
        });
        btnRow.addView(nextBtn);

        TextView retryBtn = UiHelper.makePill(this, "🔄 Retry", false);
        LinearLayout.LayoutParams rtLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rtLp.rightMargin = UiHelper.dp(this, 6);
        retryBtn.setLayoutParams(rtLp);
        retryBtn.setPadding(0, UiHelper.dp(this, 9), 0, UiHelper.dp(this, 9));
        retryBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                hideOverlay();
                playAtIndex(currentIndex);
            }
        });
        btnRow.addView(retryBtn);

        TextView closeBtn = UiHelper.makePill(this, "✕", false);
        closeBtn.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 9), UiHelper.dp(this, 14), UiHelper.dp(this, 9));
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { hideOverlay(); }
        });
        btnRow.addView(closeBtn);
        card.addView(btnRow);

        int maxW = Math.min(UiHelper.dp(this, 390), Math.max(UiHelper.dp(this, 300), rootLayout.getWidth() - UiHelper.dp(this, 24)));
        overlayContainer.addView(card, new FrameLayout.LayoutParams(
                maxW, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        overlayContainer.setVisibility(View.VISIBLE);
        handler.removeCallbacks(hideControlsRunnable);
    }

    /** YouTube-style swipe-up bottom sheet showing Similar / Favourite / All Live channels. */
    private void showSimilarChannelsSheet() {
        if (!isCurrentIptvStream() || isCurrentAudio()) return;
        long nowMs = android.os.SystemClock.uptimeMillis();
        if (overlayContainer != null && overlayContainer.getVisibility() == View.VISIBLE) return;
        if (nowMs - lastSimilarSheetMs < 600L) return;
        lastSimilarSheetMs = nowMs;
        overlayContainer.removeAllViews();
        final String curUri = (currentIndex >= 0 && currentIndex < queueUris.size()) ? queueUris.get(currentIndex) : "";
        final String curTitle = (currentIndex >= 0 && currentIndex < queueTitles.size()) ? queueTitles.get(currentIndex) : "";
        final String curArtist = (currentIndex >= 0 && currentIndex < queueArtists.size()) ? queueArtists.get(currentIndex) : "";
        final String curCat = resolveCurrentIptvCategory(curUri, curArtist);

        final LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        float r = UiHelper.dp(this, 22);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(UiHelper.BG_MODAL);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        bg.setStroke(UiHelper.dp(this, 1), UiHelper.blendColor(UiHelper.BORDER_SUBTLE, UiHelper.ACCENT, 0.35f));
        sheet.setBackground(bg);
        sheet.setElevation(UiHelper.dp(this, 16));
        sheet.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 8),
                UiHelper.dp(this, 14), UiHelper.dp(this, 10));
        sheet.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {} });

        // Drag handle bar (swipe down to close)
        LinearLayout handleWrap = new LinearLayout(this);
        handleWrap.setOrientation(LinearLayout.VERTICAL);
        handleWrap.setGravity(Gravity.CENTER_HORIZONTAL);
        handleWrap.setPadding(0, UiHelper.dp(this, 2), 0, UiHelper.dp(this, 6));
        View handle = new View(this);
        handle.setBackground(UiHelper.roundRectPx(this, UiHelper.TEXT_SECONDARY, 3));
        handle.setAlpha(0.55f);
        handle.setLayoutParams(new LinearLayout.LayoutParams(UiHelper.dp(this, 44), UiHelper.dp(this, 4)));
        handleWrap.addView(handle);

        LinearLayout hdrRow = new LinearLayout(this);
        hdrRow.setOrientation(LinearLayout.HORIZONTAL);
        hdrRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams hrLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hrLp.topMargin = UiHelper.dp(this, 6);
        hdrRow.setLayoutParams(hrLp);

        TextView hdr = new TextView(this);
        hdr.setText("📺 Similar Channels" + (curCat.isEmpty() ? "" : (" • " + curCat)));
        hdr.setTextColor(UiHelper.TEXT_PRIMARY);
        hdr.setTextSize(15.5f);
        hdr.setTypeface(null, Typeface.BOLD);
        hdr.setSingleLine(true);
        hdr.setEllipsize(TextUtils.TruncateAt.END);
        hdr.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hdrRow.addView(hdr);

        TextView closeTv = UiHelper.makePill(this, "✕", false);
        closeTv.setTextSize(12);
        closeTv.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 4), UiHelper.dp(this, 10), UiHelper.dp(this, 4));
        closeTv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { hideOverlay(); }
        });
        hdrRow.addView(closeTv);
        handleWrap.addView(hdrRow);

        // Swipe down on header/handle to dismiss sheet
        final float[] dragDownY = {0f};
        handleWrap.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent ev) {
                if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    dragDownY[0] = ev.getRawY();
                } else if (ev.getActionMasked() == MotionEvent.ACTION_MOVE) {
                    float d = ev.getRawY() - dragDownY[0];
                    if (d > 0) sheet.setTranslationY(d);
                } else if (ev.getActionMasked() == MotionEvent.ACTION_UP || ev.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                    float d = ev.getRawY() - dragDownY[0];
                    if (d > UiHelper.dp(PlayerActivity.this, 72)) {
                        hideOverlay();
                    } else {
                        sheet.animate().translationY(0f).setDuration(150).start();
                    }
                }
                return false;
            }
        });
        sheet.addView(handleWrap);

        // Mode tabs (Similar | Favourite | All Live) + Search
        final int[] sheetMode = {0};
        final String[] searchQ = {""};
        final List<IptvStore.Channel> shownChannels = new ArrayList<>();

        final LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trLp.bottomMargin = UiHelper.dp(this, 6);
        tabRow.setLayoutParams(trLp);

        EditText searchBox = new EditText(this);
        searchBox.setHint("🔍 Search channels…");
        searchBox.setHintTextColor(UiHelper.TEXT_SECONDARY);
        searchBox.setTextColor(UiHelper.TEXT_PRIMARY);
        searchBox.setTextSize(13);
        searchBox.setSingleLine(true);
        searchBox.setBackground(UiHelper.borderedRectPx(this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 12));
        searchBox.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 7), UiHelper.dp(this, 10), UiHelper.dp(this, 7));
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sbLp.bottomMargin = UiHelper.dp(this, 6);
        searchBox.setLayoutParams(sbLp);

        final ListView lv = new ListView(this);
        lv.setDivider(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        lv.setDividerHeight(UiHelper.dp(this, 6));
        final boolean isAmoled = UiHelper.isPureBlackAmoled(this);
        final BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return shownChannels.size(); }
            @Override public Object getItem(int position) { return shownChannels.get(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                LinearLayout row;
                FrameLayout logoTile;
                TextView mono, nameTv, metaTv, playBadge;
                if (convertView == null) {
                    row = new LinearLayout(PlayerActivity.this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(UiHelper.dp(PlayerActivity.this, 8), UiHelper.dp(PlayerActivity.this, 7),
                            UiHelper.dp(PlayerActivity.this, 8), UiHelper.dp(PlayerActivity.this, 7));

                    logoTile = new FrameLayout(PlayerActivity.this);
                    logoTile.setBackground(UiHelper.roundRectPx(PlayerActivity.this,
                            isAmoled ? Color.parseColor("#14141C") : Color.parseColor("#F3F3F7"), 8));
                    logoTile.setClipToOutline(true);
                    logoTile.setLayoutParams(new LinearLayout.LayoutParams(
                            UiHelper.dp(PlayerActivity.this, 44), UiHelper.dp(PlayerActivity.this, 30)));
                    mono = new TextView(PlayerActivity.this);
                    mono.setTextSize(11);
                    mono.setTypeface(null, Typeface.BOLD);
                    mono.setGravity(Gravity.CENTER);
                    logoTile.addView(mono, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    ImageView iv = new ImageView(PlayerActivity.this);
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    logoTile.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    row.addView(logoTile);

                    LinearLayout col = new LinearLayout(PlayerActivity.this);
                    col.setOrientation(LinearLayout.VERTICAL);
                    LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    cLp.leftMargin = UiHelper.dp(PlayerActivity.this, 10);
                    col.setLayoutParams(cLp);
                    nameTv = new TextView(PlayerActivity.this);
                    nameTv.setTextColor(UiHelper.TEXT_PRIMARY);
                    nameTv.setTextSize(13.5f);
                    nameTv.setTypeface(null, Typeface.BOLD);
                    nameTv.setSingleLine(true);
                    nameTv.setEllipsize(TextUtils.TruncateAt.END);
                    col.addView(nameTv);
                    metaTv = new TextView(PlayerActivity.this);
                    metaTv.setTextColor(UiHelper.TEXT_SECONDARY);
                    metaTv.setTextSize(10.5f);
                    col.addView(metaTv);
                    row.addView(col);

                    playBadge = UiHelper.makeBadge(PlayerActivity.this, "▶ Watch", UiHelper.ACCENT_DIM, UiHelper.ACCENT);
                    row.addView(playBadge);
                    row.setTag(new Object[]{logoTile, mono, iv, nameTv, metaTv, playBadge});
                } else {
                    row = (LinearLayout) convertView;
                    Object[] tag = (Object[]) row.getTag();
                    mono = (TextView) tag[1];
                    nameTv = (TextView) tag[3];
                    metaTv = (TextView) tag[4];
                    playBadge = (TextView) tag[5];
                    IptvStore.Channel ch = shownChannels.get(position);
                    IptvLogoLoader.loadLogo(PlayerActivity.this, ch.name, ch.logo, (ImageView) tag[2], mono);
                }
                IptvStore.Channel ch = shownChannels.get(position);
                if (convertView == null) {
                    Object[] tag = (Object[]) row.getTag();
                    IptvLogoLoader.loadLogo(PlayerActivity.this, ch.name, ch.logo, (ImageView) tag[2], mono);
                }
                boolean isCur = curUri.equals(ch.url);
                row.setBackground(UiHelper.borderedRectPx(PlayerActivity.this,
                        isCur ? UiHelper.blendColor(UiHelper.BG_ELEVATED, UiHelper.ACCENT, 0.16f) : UiHelper.BG_ELEVATED,
                        isCur ? UiHelper.ACCENT : UiHelper.BORDER_SUBTLE, 1, 11));
                nameTv.setText(ch.name);
                metaTv.setText((ch.group != null ? ch.group : "Live TV") + (ch.isFavourite ? " • ★ Fav" : ""));
                playBadge.setText(isCur ? "● Playing" : "▶ Watch");
                return row;
            }
        };

        final Runnable refreshSheetList = new Runnable() {
            @Override public void run() {
                shownChannels.clear();
                String q = searchQ[0].trim().toLowerCase(Locale.US);
                List<IptvStore.Channel> src;
                if (sheetMode[0] == 1) {
                    src = new IptvStore(PlayerActivity.this).getChannelsOrdered("All", q, true);
                } else if (sheetMode[0] == 2) {
                    src = new IptvStore(PlayerActivity.this).getChannelsOrdered("All", q, false);
                } else {
                    List<IptvStore.Channel> sims = findSimilarIptvChannels(curUri, curTitle, curArtist, 80, true);
                    if (q.isEmpty()) {
                        src = sims;
                    } else {
                        src = new ArrayList<>();
                        for (IptvStore.Channel c : sims) {
                            if ((c.name != null && c.name.toLowerCase(Locale.US).contains(q))
                                    || (c.group != null && c.group.toLowerCase(Locale.US).contains(q))) {
                                src.add(c);
                            }
                        }
                    }
                }
                shownChannels.addAll(src);
                adapter.notifyDataSetChanged();
            }
        };

        final Runnable[] rebuildTabs = new Runnable[1];
        rebuildTabs[0] = new Runnable() {
            @Override public void run() {
                tabRow.removeAllViews();
                String[] tNames = {"📺 Similar", "★ Favourite", "🌐 All Live"};
                for (int i = 0; i < 3; i++) {
                    final int idx = i;
                    TextView p = UiHelper.makePill(PlayerActivity.this, tNames[i], sheetMode[0] == idx);
                    p.setTextSize(11);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    if (i > 0) lp.leftMargin = UiHelper.dp(PlayerActivity.this, 6);
                    p.setLayoutParams(lp);
                    p.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            sheetMode[0] = idx;
                            rebuildTabs[0].run();
                            refreshSheetList.run();
                        }
                    });
                    tabRow.addView(p);
                }
            }
        };
        rebuildTabs[0].run();
        sheet.addView(tabRow);

        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQ[0] = s != null ? s.toString() : "";
                refreshSheetList.run();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        sheet.addView(searchBox);

        lv.setAdapter(adapter);
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < shownChannels.size()) {
                    switchToIptvChannel(shownChannels.get(position));
                }
            }
        });
        lv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        sheet.addView(lv);

        refreshSheetList.run();

        int screenW = rootLayout.getWidth() > 0 ? rootLayout.getWidth() : getResources().getDisplayMetrics().widthPixels;
        int screenH = rootLayout.getHeight() > 0 ? rootLayout.getHeight() : getResources().getDisplayMetrics().heightPixels;
        int sheetW = Math.min(screenW, UiHelper.dp(this, 560));
        int sheetH = Math.round(screenH * 0.62f);
        overlayContainer.addView(sheet, new FrameLayout.LayoutParams(
                sheetW, sheetH, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        overlayContainer.setVisibility(View.VISIBLE);
        handler.removeCallbacks(hideControlsRunnable);

        sheet.setTranslationY(sheetH);
        sheet.animate().translationY(0f).setDuration(240).setInterpolator(new DecelerateInterpolator()).start();
    }

    private void updateVolBoostChipLabel() {
        if (quickVolBoostChipTv == null) return;
        int pct = activeAtmosEngine().getVolumeBoostPct();
        quickVolBoostChipTv.setContentDescription(pct > 100 ? ("Volume Boost " + pct + "%") : "Volume Boost");
        quickVolBoostChipTv.setText(isIconOnlyUi() ? "▲" : (pct > 100 ? ("🔊 " + pct + "%") : "🔊 Boost"));
        quickVolBoostChipTv.setTextColor(pct > 100 ? UiHelper.ACCENT : Color.WHITE);
    }

    private void showVolumeBoosterDialog() {
        final DolbyAudioEngine eng = activeAtmosEngine();
        final int[] curPct = {eng.getVolumeBoostPct()};
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 16);
        box.setPadding(pad, UiHelper.dp(this, 10), pad, UiHelper.dp(this, 8));

        final TextView pctTv = new TextView(this);
        pctTv.setText("Boost Level: " + curPct[0] + "%");
        pctTv.setTextSize(15);
        pctTv.setTypeface(null, Typeface.BOLD);
        pctTv.setTextColor(UiHelper.ACCENT);
        box.addView(pctTv);

        final SeekBar sb = new SeekBar(this);
        sb.setMax(100); // 100% .. 200%
        sb.setProgress(Math.max(0, Math.min(100, curPct[0] - 100)));
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sbLp.topMargin = UiHelper.dp(this, 10);
        sb.setLayoutParams(sbLp);
        box.addView(sb);

        LinearLayout presetRow = new LinearLayout(this);
        presetRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams prLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        prLp.topMargin = UiHelper.dp(this, 10);
        presetRow.setLayoutParams(prLp);

        final int[] presets = {100, 125, 150, 175, 200};
        final Runnable applyBoost = new Runnable() {
            @Override public void run() {
                int pct = curPct[0];
                pctTv.setText(pct == 100 ? "Boost Level: 100% (Normal)" : ("Boost Level: " + pct + "%"));
                eng.setVolumeBoostPct(pct);
                if (isServiceAudioActive()) {
                    MusicPlaybackService.getInstance().setVolumeBoostPercent(pct);
                } else if (mediaPlayer != null) {
                    mediaPlayer.setSoftwareVolumePercent(pct);
                    eng.applySpeakerBalance(mediaPlayer);
                }
                updateVolBoostChipLabel();
            }
        };

        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    curPct[0] = 100 + progress;
                    applyBoost.run();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        for (int i = 0; i < presets.length; i++) {
            final int p = presets[i];
            TextView pill = UiHelper.makePill(this, p == 100 ? "Off" : (p + "%"), p == curPct[0]);
            pill.setTextSize(11);
            pill.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) plp.leftMargin = UiHelper.dp(this, 4);
            pill.setLayoutParams(plp);
            pill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    curPct[0] = p;
                    sb.setProgress(p - 100);
                    applyBoost.run();
                }
            });
            presetRow.addView(pill);
        }
        box.addView(presetRow);

        new AlertDialog.Builder(this)
                .setTitle("🔊 Volume Booster (100% – 200%)")
                .setView(box)
                .setPositiveButton("Done", null)
                .show();
    }

    private void updateQualityChipLabel() {
        final boolean iconOnly = isIconOnlyUi();
        if (qualityChipTv != null) {
            if (selectedQualityHeight > 0) {
                qualityChipTv.setContentDescription("Video quality: " + selectedQualityHeight + "p");
                qualityChipTv.setText(iconOnly ? "◈" : (selectedQualityHeight + "p"));
                qualityChipTv.setTextColor(UiHelper.ACCENT);
            } else if (videoHeight >= 144) {
                int qh = (videoHeight >= 1000 ? 1080 : (videoHeight >= 680 ? 720 : (videoHeight >= 450 ? 480 : (videoHeight >= 320 ? 360 : 240))));
                qualityChipTv.setContentDescription("Video quality: Auto " + qh + "p");
                qualityChipTv.setText(iconOnly ? "◈" : ("Auto · " + qh + "p"));
                qualityChipTv.setTextColor(Color.WHITE);
            } else {
                qualityChipTv.setContentDescription("Video quality: Auto");
                qualityChipTv.setText(iconOnly ? "◈" : "Auto");
                qualityChipTv.setTextColor(Color.WHITE);
            }
        }
        if (quickQualityChipTv != null) {
            quickQualityChipTv.setContentDescription(selectedQualityHeight > 0
                    ? ("Video quality: " + selectedQualityHeight + "p") : "Video quality");
            quickQualityChipTv.setText(iconOnly ? "◈" : (selectedQualityHeight > 0
                    ? ("📺 " + selectedQualityHeight + "p") : "📺 Quality"));
        }
    }

    private void applyQualityRenderResolution(int targetH) {
        if (videoTextureView == null || isCurrentAudio()) return;
        try {
            SurfaceTexture st = videoTextureView.getSurfaceTexture();
            if (st == null) return;
            int srcW = videoWidth > 0 ? videoWidth : 1280;
            int srcH = videoHeight > 0 ? videoHeight : 720;
            if (targetH <= 0) {
                st.setDefaultBufferSize(srcW, srcH);
            } else {
                int outH = targetH;
                int outW = Math.max(160, Math.round(outH * (srcW / (float) Math.max(1, srcH))));
                st.setDefaultBufferSize(outW, outH);
            }
        } catch (Throwable ignored) {}
    }

    private UniversalPlayer.StreamVariant findVariantForTier(int targetH, String fallbackUrl) {
        UniversalPlayer.StreamVariant best = null;
        int bestDiff = Integer.MAX_VALUE;
        for (UniversalPlayer.StreamVariant v : currentStreamVariants) {
            if (v.height <= 0 || v.url == null || v.url.isEmpty()) continue;
            int diff = Math.abs(v.height - targetH);
            if (diff < bestDiff) {
                bestDiff = diff;
                best = v;
            }
        }
        if (best != null && bestDiff <= 180) return best;
        return null;
    }

    /** Fetches HLS variants in the background, then runs the given action on the UI thread. */
    private void loadVariantsThen(final Runnable action) {
        if (mediaPlayer == null) return;
        if (currentStreamVariants.size() > 1) {
            if (action != null) action.run();
            return;
        }
        if (action != null) pendingVariantAction = action;
        if (variantsFetchInFlight) return;
        variantsFetchInFlight = true;
        final UniversalPlayer mp = mediaPlayer;
        mp.fetchHlsVariantsAsync(new UniversalPlayer.VariantCallback() {
            @Override public void onVariantsLoaded(List<UniversalPlayer.StreamVariant> variants) {
                variantsFetchInFlight = false;
                if (mediaPlayer != mp) return;
                currentStreamVariants.clear();
                if (variants != null) currentStreamVariants.addAll(variants);
                updateQualityChipLabel();
                Runnable next = pendingVariantAction;
                pendingVariantAction = null;
                if (next != null) next.run();
            }
        });
    }

    private void showVideoQualityDialog() {
        String master = mediaPlayer != null ? mediaPlayer.getMasterUriStr() : "";
        if (currentStreamVariants.isEmpty() && mediaPlayer != null
                && UniversalPlayer.isHttpStream(master)) {
            loadVariantsThen(null);
        }
        final int[] tiers = {0, 1080, 720, 480, 360, 240};
        final String[] tierTitles = {
                "Auto (Recommended)", "1080p Full HD", "720p HD",
                "480p SD", "360p", "240p Data Saver"
        };
        final List<UniversalPlayer.StreamVariant> options = new ArrayList<>();
        for (int i = 0; i < tiers.length; i++) {
            int h = tiers[i];
            if (h == 0) {
                options.add(new UniversalPlayer.StreamVariant(tierTitles[i], 0, 0, master));
            } else {
                UniversalPlayer.StreamVariant match = findVariantForTier(h, master);
                String url = (match != null && match.url != null && !match.url.isEmpty()) ? match.url : master;
                String lbl = tierTitles[i] + (match != null ? " • HLS" : "");
                options.add(new UniversalPlayer.StreamVariant(lbl, h, match != null ? match.bandwidth : 0, url));
            }
        }
        String[] labels = new String[options.size()];
        int checked = 0;
        for (int i = 0; i < options.size(); i++) {
            UniversalPlayer.StreamVariant v = options.get(i);
            boolean isSel = (v.height == selectedQualityHeight);
            if (isSel) checked = i;
            String note = (i == 0 && videoHeight >= 144) ? " (" + videoHeight + "p)" : "";
            labels[i] = v.label + note + (isSel ? "  ✓" : "");
        }
        new AlertDialog.Builder(this)
                .setTitle("📺 Video Quality (240p – 1080p)")
                .setSingleChoiceItems(labels, checked, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        UniversalPlayer.StreamVariant chosen = options.get(which);
                        selectedQualityHeight = chosen.height;
                        updateQualityChipLabel();
                        if (mediaPlayer != null) {
                            if (UniversalPlayer.isHttpStream(mediaPlayer.getMasterUriStr())) {
                                mediaPlayer.switchStreamQuality(chosen.height, chosen.url);
                            }
                            applyQualityRenderResolution(chosen.height);
                            showHud("📺 Quality: " + chosen.label);
                        }
                        dialog.dismiss();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void autoSelectPreferredAudioTrack(UniversalPlayer mp) {
        String pref = settings.getPreferredAudioLang();
        if (SettingsStore.AUDIO_LANG_AUTO.equals(pref) || mp == null) return;
        String targetCode = SettingsStore.AUDIO_LANG_HINDI.equals(pref) ? "hi" : "en";
        try {
            List<UniversalPlayer.TrackOption> tracks = mp.getAudioTracks();
            for (UniversalPlayer.TrackOption t : tracks) {
                if ((t.language != null && t.language.toLowerCase(Locale.US).startsWith(targetCode))
                        || (t.label != null && t.label.toLowerCase(Locale.US).contains(targetCode))) {
                    if (!t.selected) mp.selectAudioTrack(t.id);
                    return;
                }
            }
        } catch (Throwable ignored) {}
    }

    private void showAudioAndSubtitleDialog() {
        if (!isPrepared || mediaPlayer == null) {
            Toast.makeText(this, "Player not ready yet", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            final List<UniversalPlayer.TrackOption> tracks = mediaPlayer.getAudioTracks();
            if (tracks.isEmpty()) {
                Toast.makeText(this, "Only 1 default audio stream in this file", Toast.LENGTH_SHORT).show();
                return;
            }
            final String[] labels = new String[tracks.size()];
            for (int i = 0; i < tracks.size(); i++) {
                UniversalPlayer.TrackOption t = tracks.get(i);
                labels[i] = t.label + (t.selected ? "  ✓" : "");
            }
            new AlertDialog.Builder(this)
                    .setTitle("Select Audio Track")
                    .setItems(labels, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            UniversalPlayer.TrackOption chosen = tracks.get(which);
                            if (mediaPlayer != null && mediaPlayer.selectAudioTrack(chosen.id)) {
                                showHud("Audio: " + chosen.label);
                            } else {
                                Toast.makeText(PlayerActivity.this,
                                        "Could not switch audio track", Toast.LENGTH_SHORT).show();
                            }
                        }
                    })
                    .show();
        } catch (Throwable t) {
            Toast.makeText(this, "Audio tracks unavailable", Toast.LENGTH_SHORT).show();
        }
    }

    private void applyInitialSubtitleState(UniversalPlayer mp) {
        if (mp == null || isCurrentAudio()) return;
        try {
            List<UniversalPlayer.TrackOption> tracks = mp.getSubtitleTracks();
            if (tracks == null || tracks.isEmpty()) {
                if (subBtn != null) subBtn.setText(isIconOnlyUi() ? "" : "CC");
                return;
            }
            if (settings != null && settings.isAutoSubtitleEnabled()) {
                String prefLang = settings.getPreferredSubtitleLang().toLowerCase(Locale.US);
                UniversalPlayer.TrackOption pick = tracks.get(0);
                if (!prefLang.isEmpty()) {
                    for (UniversalPlayer.TrackOption t : tracks) {
                        String tl = t.language != null ? t.language.toLowerCase(Locale.US) : "";
                        String lbl = t.label != null ? t.label.toLowerCase(Locale.US) : "";
                        if ((!tl.isEmpty() && tl.startsWith(prefLang)) || lbl.contains(prefLang)) {
                            pick = t;
                            break;
                        }
                    }
                }
                if (!pick.selected) {
                    mp.selectSubtitleTrack(pick.id);
                }
                if (subBtn != null) {
                    subBtn.setContentDescription("Subtitles ON: " + pick.label);
                    subBtn.setText(isIconOnlyUi() ? "" : "CC ✓");
                }
                showHud("💬 Subtitles ON: " + pick.label);
            } else {
                if (subBtn != null) {
                    subBtn.setContentDescription("Subtitles (" + tracks.size() + " tracks)");
                    subBtn.setText(isIconOnlyUi() ? "" : ("CC (" + tracks.size() + ")"));
                }
                // Turn off default first embedded track only if system auto-attached it while user disabled auto-subs
                for (UniversalPlayer.TrackOption t : tracks) {
                    if (t.selected) {
                        mp.selectSubtitleTrack(-1);
                        break;
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    private void showSubtitleTrackDialog() {
        if (!isPrepared || mediaPlayer == null) return;
        try {
            final List<UniversalPlayer.TrackOption> tracks = mediaPlayer.getSubtitleTracks();
            final boolean autoOn = settings != null && settings.isAutoSubtitleEnabled();
            final String[] labels = new String[tracks.size() + 4];
            labels[0] = "Off (No Subtitles)";
            labels[1] = autoOn ? "✓ Keep Subtitles ON Across Videos (Active)" : "Keep Subtitles ON Across Videos";
            labels[2] = "📂  Load External Subtitle (.srt / .ass / .vtt)";
            labels[3] = "🔄  Subtitle & Audio Delay Sync (" + mediaPlayer.getSubtitleDelayMs() + " ms)";
            for (int i = 0; i < tracks.size(); i++) {
                UniversalPlayer.TrackOption t = tracks.get(i);
                labels[i + 4] = t.label + (t.selected ? "  ✓" : "");
            }
            new AlertDialog.Builder(this)
                    .setTitle("💬 Subtitles (" + (autoOn ? "Auto-Carry ON" : "Manual") + ")")
                    .setItems(labels, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            if (mediaPlayer == null) return;
                            if (which == 0) {
                                mediaPlayer.selectSubtitleTrack(-1);
                                if (settings != null) settings.setAutoSubtitleEnabled(false);
                                if (subBtn != null) subBtn.setText(isIconOnlyUi() ? "" : (tracks.isEmpty() ? "CC" : ("CC (" + tracks.size() + ")")));
                                showHud("Subtitles OFF (Saved)");
                            } else if (which == 1) {
                                boolean next = !autoOn;
                                if (settings != null) settings.setAutoSubtitleEnabled(next);
                                if (next && !tracks.isEmpty()) {
                                    UniversalPlayer.TrackOption first = tracks.get(0);
                                    mediaPlayer.selectSubtitleTrack(first.id);
                                    if (subBtn != null) subBtn.setText(isIconOnlyUi() ? "" : "CC ✓");
                                }
                                showHud(next ? "💬 Auto-Subtitles Across Videos ON" : "Auto-Subtitles OFF");
                            } else if (which == 2) {
                                openSubtitlePicker();
                            } else if (which == 3) {
                                showSyncDelayDialog();
                            } else {
                                UniversalPlayer.TrackOption chosen = tracks.get(which - 4);
                                mediaPlayer.selectSubtitleTrack(chosen.id);
                                if (settings != null) {
                                    settings.setAutoSubtitleEnabled(true);
                                    if (chosen.language != null && !chosen.language.trim().isEmpty()) {
                                        settings.setPreferredSubtitleLang(chosen.language.trim());
                                    }
                                }
                                if (subBtn != null) subBtn.setText("CC ✓");
                                showHud(chosen.label + " (Kept ON)");
                            }
                        }
                    })
                    .show();
        } catch (Throwable ignored) {
            Toast.makeText(this, "No embedded subtitles found", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateSurfaceSize() {
        if (isCurrentAudio()) return;
        int containerW = rootLayout.getWidth();
        int containerH = rootLayout.getHeight();
        if (containerW <= 0 || containerH <= 0 || videoWidth <= 0 || videoHeight <= 0) return;

        float targetRatio;
        if (aspectMode == ASPECT_16_9) targetRatio = 16f / 9f;
        else if (aspectMode == ASPECT_4_3) targetRatio = 4f / 3f;
        else targetRatio = (float) videoWidth / (float) videoHeight;

        int outW;
        int outH;
        boolean inPip = Build.VERSION.SDK_INT >= 26 && isInPictureInPictureMode();
        boolean stretchFull = (aspectMode == ASPECT_FULL_STRETCH && !inPip);
        boolean cropFill = (aspectMode == ASPECT_CROP_FILL && !inPip);
        boolean fixedBoxRatio = (!inPip && (aspectMode == ASPECT_16_9 || aspectMode == ASPECT_4_3));
        if (stretchFull) {
            // Stretch video edge-to-edge to full screen without cropping
            outW = containerW;
            outH = containerH;
        } else if (cropFill) {
            // Proportional edge-to-edge center crop (fills full AMOLED screen without stretching)
            float containerRatio = (float) containerW / (float) containerH;
            if (targetRatio > containerRatio) {
                outH = containerH;
                outW = Math.round(containerH * targetRatio);
            } else {
                outW = containerW;
                outH = Math.round(containerW / targetRatio);
            }
        } else {
            float containerRatio = (float) containerW / (float) containerH;
            if (targetRatio > containerRatio) {
                outW = containerW;
                outH = Math.round(containerW / targetRatio);
            } else {
                outH = containerH;
                outW = Math.round(containerH * targetRatio);
            }
        }
        ViewGroup.LayoutParams curLp = videoTextureView.getLayoutParams();
        // Adaptive live streams change resolution by a pixel or two; ignore those micro-changes
        // so the TextureView surface buffer is not constantly reallocated (visible stutter).
        if (curLp == null
                || Math.abs(curLp.width - outW) > Math.max(4, outW * 0.02f)
                || Math.abs(curLp.height - outH) > Math.max(4, outH * 0.02f)) {
            videoTextureView.setLayoutParams(new FrameLayout.LayoutParams(outW, outH, Gravity.CENTER));
        }
        if (mediaPlayer != null) {
            mediaPlayer.setSurfaceContainerSize(outW, outH);
            mediaPlayer.setDisplayAspectMode(stretchFull || fixedBoxRatio, outW, outH);
        }
    }

    private void togglePlayPause() {
        if (isPartySyncHostActive()) {
            com.buddyapps.iplay.sync.PartySyncController.get(this).player.playPause();
            updatePlayPauseLabels();
            return;
        }
        if (isServiceAudioActive()) {
            MusicPlaybackService.getInstance().togglePlayPause();
            updatePlayPauseLabels();
            return;
        }
        if (!isPrepared || mediaPlayer == null) return;
        if (mediaPlayer.isPlaying()) {
            mediaPlayer.pause();
            RadioRecorder.stopIfRecording("Playback paused");
            syncRadioRecordButtonState();
            handler.removeCallbacks(hideControlsRunnable);
            if (isInPipMode()) {
                hideAllUiForPip();
            } else {
                setControlsVisible(true);
            }
        } else {
            int dur = Math.max(0, mediaPlayer.getDuration());
            if (dur > 1000 && mediaPlayer.getCurrentPosition() >= dur - 800) {
                mediaPlayer.seekTo(0);
            }
            requestAudioFocus();
            mediaPlayer.start();
            scheduleHideControls();
        }
        updatePlayPauseLabels();
    }

    private void updatePlayPauseLabels() {
        boolean playing = false;
        try {
            if (isPartySyncHostActive()) {
                playing = com.buddyapps.iplay.sync.PartySyncController.get(this).player.isPlaying();
            } else {
                UniversalPlayer mp = activePlayer();
                playing = activePrepared() && mp != null && mp.isPlaying();
            }
        } catch (Exception ignored) {}
        setButtonGlyph(playPauseCenterBtn, playing ? GLYPH_PAUSE : GLYPH_PLAY, 26, Color.BLACK);
        if (musicPlayPauseBtn != null) {
            Drawable pGlyph = new PlayerGlyphDrawable(this, playing ? GLYPH_PAUSE : GLYPH_PLAY, 16, Color.WHITE);
            pGlyph.setBounds(0, 0, pGlyph.getIntrinsicWidth(), pGlyph.getIntrinsicHeight());
            SpannableStringBuilder ssb = new SpannableStringBuilder("  " + (playing ? "Pause" : "Play"));
            ssb.setSpan(new ImageSpan(pGlyph, ImageSpan.ALIGN_CENTER), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            musicPlayPauseBtn.setText(ssb);
            musicPlayPauseBtn.setContentDescription(playing ? "Pause music" : "Play music");
        }

        boolean keepScreen = isForeground && playing && (!isCurrentAudio() || settings.isKeepScreenAwakeInMusic());
        if (keepScreen) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }

        handler.removeCallbacks(progressRunnable);
        handler.removeCallbacks(eqVisRunnable);
        if (isForeground && playing) {
            handler.post(progressRunnable);
            if (isCurrentAudio()) {
                handler.post(eqVisRunnable);
            }
        }
        syncMusicVirtualView();
        notifyPartySyncFromPlayer(playing, activePlayer() != null ? activePlayer().getCurrentPosition() : 0L);
        if (Build.VERSION.SDK_INT >= 26 && isInPictureInPictureMode()) {
            try { setPictureInPictureParams(buildPipParams(playing)); } catch (Throwable ignored) {}
        }
    }

    private Bitmap loadAssetBitmap(String name, int sampleSize) {
        try {
            InputStream is = getAssets().open(name);
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sampleSize;
            Bitmap bmp = BitmapFactory.decodeStream(is, null, opts);
            is.close();
            return bmp;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void updateSleepBtnLabel() {
        if (sleepBtn == null) return;
        if (stopAfterCurrentTrack) {
            sleepBtn.setCompoundDrawables(null, null, null, null);
            sleepBtn.setPadding(0, 0, 0, 0);
            sleepBtn.setText("End");
            sleepBtn.setTextSize(10);
            sleepBtn.setTextColor(UiHelper.ACCENT);
            sleepBtn.setTypeface(null, Typeface.BOLD);
        } else if (sleepMinutes > 0) {
            sleepBtn.setCompoundDrawables(null, null, null, null);
            sleepBtn.setPadding(0, 0, 0, 0);
            sleepBtn.setText(sleepMinutes + "m");
            sleepBtn.setTextSize(10.5f);
            sleepBtn.setTextColor(UiHelper.ACCENT);
            sleepBtn.setTypeface(null, Typeface.BOLD);
        } else {
            sleepBtn.setText("");
            setButtonGlyph(sleepBtn, GLYPH_SLEEP, 18, Color.WHITE);
        }
    }

    private void showSleepTimerDialog() {
        final String[] opts = {"Off", "After This Track", "15 minutes", "30 minutes", "45 minutes", "60 minutes"};
        final int[] mins = {0, -1, 15, 30, 45, 60};
        new AlertDialog.Builder(this)
                .setTitle("Sleep Timer")
                .setItems(opts, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        handler.removeCallbacks(sleepStopRunnable);
                        int choice = mins[which];
                        if (choice == -1) {
                            sleepMinutes = 0;
                            stopAfterCurrentTrack = true;
                            if (isServiceAudioActive()) {
                                MusicPlaybackService.getInstance().setSleepTimerMinutes(0);
                                MusicPlaybackService.getInstance().setStopAfterTrack(true);
                            }
                            updateSleepBtnLabel();
                            showHud("⏱ Will stop after this track");
                        } else {
                            stopAfterCurrentTrack = false;
                            sleepMinutes = choice;
                            if (isServiceAudioActive()) {
                                MusicPlaybackService.getInstance().setStopAfterTrack(false);
                                MusicPlaybackService.getInstance().setSleepTimerMinutes(sleepMinutes);
                            } else if (sleepMinutes > 0) {
                                handler.postDelayed(sleepStopRunnable, sleepMinutes * 60L * 1000L);
                            }
                            updateSleepBtnLabel();
                            showHud(sleepMinutes > 0 ? ("Sleep Timer: " + sleepMinutes + "m") : "Sleep Timer Off");
                        }
                    }
                })
                .show();
    }

    private void seekBy(int deltaMs) {
        UniversalPlayer mp = activePlayer();
        if (!activePrepared() || mp == null) return;
        int dur = Math.max(0, mp.getDuration());
        int target = Math.max(0, Math.min(dur, mp.getCurrentPosition() + deltaMs));
        if (isServiceAudioActive()) {
            MusicPlaybackService.getInstance().seekTo(target);
        } else {
            mp.seekTo(target);
        }
        updateProgress();
        scheduleHideControls();
    }

    private void resetArtCardPosition() {
        if (musicCenterArtCard == null) return;
        musicCenterArtCard.animate()
                .translationX(0f)
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(180)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void animateSwipeTrackSwitch(final boolean goNext) {
        if (musicCenterArtCard == null) {
            if (goNext) playNext(true);
            else playPrev();
            return;
        }
        final float slideOut = goNext ? -UiHelper.dp(this, 130) : UiHelper.dp(this, 130);
        final float slideIn = -slideOut;
        musicCenterArtCard.animate()
                .translationX(slideOut)
                .alpha(0f)
                .setDuration(130)
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        if (goNext) {
                            playNext(true);
                            showHud("⏭ Next Track");
                        } else {
                            playPrev();
                            showHud("⏮ Previous Track");
                        }
                        if (musicCenterArtCard != null) {
                            musicCenterArtCard.setTranslationX(slideIn);
                            musicCenterArtCard.setAlpha(0f);
                            musicCenterArtCard.setScaleX(0.95f);
                            musicCenterArtCard.setScaleY(0.95f);
                            resetArtCardPosition();
                        }
                    }
                })
                .start();
    }

    private void playNext(boolean userInitiated) {
        if (isPartySyncHostActive()) {
            com.buddyapps.iplay.sync.PartySyncController.get(this).player.next();
            return;
        }
        if (isServiceAudioActive()) {
            MusicPlaybackService.getInstance().playNext(userInitiated);
            return;
        }
        if (queueUris.size() <= 1) {
            if (!userInitiated && SettingsStore.REPEAT_ALL.equals(settings.getRepeatMode())) {
                playAtIndex(currentIndex);
            }
            return;
        }
        if (settings.isShuffle()) {
            int next = currentIndex;
            while (next == currentIndex) {
                next = random.nextInt(queueUris.size());
            }
            playAtIndex(next);
        } else {
            playAtIndex(currentIndex + 1);
        }
    }

    private void playPrev() {
        if (isPartySyncHostActive()) {
            com.buddyapps.iplay.sync.PartySyncController.get(this).player.previous();
            return;
        }
        if (isServiceAudioActive()) {
            MusicPlaybackService.getInstance().playPrev();
            return;
        }
        if (queueUris.size() <= 1) return;
        playAtIndex(currentIndex - 1);
    }

    private void cycleSpeed() {
        speedIndex = (speedIndex + 1) % SPEEDS.length;
        applySpeed();
        speedBtn.setText(SPEEDS[speedIndex] + "x");
        showHud("Speed " + SPEEDS[speedIndex] + "x");
        scheduleHideControls();
    }

    private void applySpeed() {
        applyDirectSpeedPitch(SPEEDS[speedIndex], currentPitch);
        if (speedBtn != null) {
            speedBtn.setContentDescription("Playback speed: " + SPEEDS[speedIndex] + "x");
            speedBtn.setText(isIconOnlyUi() ? "" : (SPEEDS[speedIndex] + "x"));
        }
    }

    private void applyDirectSpeedPitch(float spd, float pch) {
        if (isServiceAudioActive()) {
            MusicPlaybackService.getInstance().setPlaybackSpeed(spd);
            MusicPlaybackService.getInstance().setPlaybackPitch(pch);
            return;
        }
        if (isPrepared && mediaPlayer != null) {
            mediaPlayer.setSpeedAndPitch(spd, pch);
        }
    }

    private void cycleAspect() {
        aspectMode = (aspectMode + 1) % ASPECT_LABELS.length;
        if (aspectBtn != null) {
            aspectBtn.setText(isIconOnlyUi() ? "⛶" : ("⛶ " + ASPECT_LABELS[aspectMode]));
            aspectBtn.setContentDescription("Screen fit and crop: " + ASPECT_LABELS[aspectMode]);
        }
        updateSurfaceSize();
        showHud("Display: " + ASPECT_LABELS[aspectMode]);
        scheduleHideControls();
    }

    /** Clear chooser so any video can be set to fill the screen (crop), fit, stretch or a fixed ratio. */
    private void showAspectDialog() {
        new AlertDialog.Builder(this)
                .setTitle("⛶ Screen Fit & Crop")
                .setSingleChoiceItems(ASPECT_LABELS, aspectMode, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        aspectMode = which;
                        if (aspectBtn != null) {
                            aspectBtn.setText(isIconOnlyUi() ? "⛶" : ("⛶ " + ASPECT_LABELS[aspectMode]));
                            aspectBtn.setContentDescription("Screen fit and crop: " + ASPECT_LABELS[aspectMode]);
                        }
                        updateSurfaceSize();
                        showHud("Display: " + ASPECT_LABELS[aspectMode]);
                        d.dismiss();
                        scheduleHideControls();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void cycleRepeatMode() {
        String cur = settings.getRepeatMode();
        int nextIdx = 0;
        for (int i = 0; i < SettingsStore.REPEAT_MODES.length; i++) {
            if (SettingsStore.REPEAT_MODES[i].equals(cur)) {
                nextIdx = (i + 1) % SettingsStore.REPEAT_MODES.length;
                break;
            }
        }
        String next = SettingsStore.REPEAT_MODES[nextIdx];
        settings.setRepeatMode(next);
        refreshHeaderState();
        showHud("Repeat: " + next);
    }

    private void scheduleSystemAudioBlockCheck() {
        handler.removeCallbacks(audioBlockCheckRunnable);
        handler.postDelayed(audioBlockCheckRunnable, 1400L);
    }

    private void requestAudioFocus() {
        if (audioManager == null) return;
        try {
            boolean curAud = isCurrentAudio();
            if (Build.VERSION.SDK_INT >= 26) {
                if (audioFocusRequest == null || audioFocusForAudio != curAud) {
                    if (audioFocusRequest != null) {
                        try { audioManager.abandonAudioFocusRequest(audioFocusRequest); } catch (Throwable ignored) {}
                    }
                    audioFocusForAudio = curAud;
                    audioFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                            .setAudioAttributes(DolbyAudioEngine.buildMediaAudioAttributes(curAud))
                            .setWillPauseWhenDucked(false)
                            .setOnAudioFocusChangeListener(focusListener)
                            .build();
                }
                audioManager.requestAudioFocus(audioFocusRequest);
            } else {
                audioManager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
            }
        } catch (Throwable ignored) {}
    }

    private void abandonAudioFocus() {
        if (audioManager == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 26 && audioFocusRequest != null) {
                audioManager.abandonAudioFocusRequest(audioFocusRequest);
            } else {
                audioManager.abandonAudioFocus(focusListener);
            }
        } catch (Throwable ignored) {}
    }

    private void applyVideoEnhanceFilter() {
        if (videoTextureView == null) return;
        String preset = settings.getVideoEnhancePreset();
        if (SettingsStore.ENH_STANDARD.equals(preset)
                && settings.getVideoBrightness() == 0
                && settings.getVideoContrastPct() == 100
                && settings.getVideoSaturationPct() == 100
                && settings.getVideoWarmth() == 0) {
            videoTextureView.setLayerPaint(null);
            videoTextureView.setLayerType(View.LAYER_TYPE_NONE, null);
            return;
        }
        float bright = settings.getVideoBrightness(); // -40 .. +40
        float contrast = settings.getVideoContrastPct() / 100f; // 0.75 .. 1.45
        float sat = settings.getVideoSaturationPct() / 100f; // 0.60 .. 1.60
        float warmth = settings.getVideoWarmth(); // -25 .. +25

        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(sat);

        float translate = (-0.5f * contrast + 0.5f) * 255f + bright * 1.5f;
        float rScale = contrast + (warmth > 0 ? warmth * 0.005f : 0f);
        float gScale = contrast;
        float bScale = contrast + (warmth < 0 ? (-warmth) * 0.005f : (warmth > 0 ? -warmth * 0.004f : 0f));
        ColorMatrix contrastWarmth = new ColorMatrix(new float[]{
                rScale, 0, 0, 0, translate + Math.max(0f, warmth) * 0.6f,
                0, gScale, 0, 0, translate,
                0, 0, bScale, 0, translate + Math.max(0f, -warmth) * 0.6f,
                0, 0, 0, 1, 0
        });
        cm.postConcat(contrastWarmth);
        enhancePaint.setColorFilter(new ColorMatrixColorFilter(cm));
        videoTextureView.setLayerType(View.LAYER_TYPE_NONE, null);
        videoTextureView.setLayerPaint(enhancePaint);
    }

    private void showVideoEnhanceOverlay() {
        overlayContainer.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_MODAL, UiHelper.ACCENT_DIM, 1, 16));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiHelper.dp(this, 16);
        box.setPadding(pad, pad, pad, pad);
        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {}
        });
        scroll.addView(box);

        TextView hdr = new TextView(this);
        hdr.setText("✨ Video Enhance HD Studio");
        hdr.setTextColor(UiHelper.TEXT_PRIMARY);
        hdr.setTextSize(16);
        hdr.setTypeface(null, Typeface.BOLD);
        box.addView(hdr);

        final TextView subTv = new TextView(this);
        subTv.setText("Preset: " + settings.getVideoEnhancePreset() + " • Real-time GPU Picture Engine");
        subTv.setTextColor(UiHelper.ACCENT);
        subTv.setTextSize(11);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.bottomMargin = UiHelper.dp(this, 10);
        subTv.setLayoutParams(sLp);
        box.addView(subTv);

        final TextView[] presetBtns = new TextView[SettingsStore.VIDEO_ENHANCE_PRESETS.length];
        final SeekBar[] bars = new SeekBar[4];
        final TextView[] valTvs = new TextView[4];

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r2Lp.topMargin = UiHelper.dp(this, 6);
        row2.setLayoutParams(r2Lp);

        for (int i = 0; i < SettingsStore.VIDEO_ENHANCE_PRESETS.length; i++) {
            final String p = SettingsStore.VIDEO_ENHANCE_PRESETS[i];
            TextView pill = UiHelper.makePill(this, p, p.equals(settings.getVideoEnhancePreset()));
            pill.setTextSize(11);
            pill.setPadding(UiHelper.dp(this, 4), UiHelper.dp(this, 6),
                    UiHelper.dp(this, 4), UiHelper.dp(this, 6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            boolean firstInRow = (i == 0 || i == 4);
            if (!firstInRow) lp.leftMargin = UiHelper.dp(this, 4);
            pill.setLayoutParams(lp);
            presetBtns[i] = pill;
            pill.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    settings.setVideoEnhancePreset(p);
                    applyVideoEnhanceFilter();
                    refreshHeaderState();
                    syncEnhanceUi(presetBtns, bars, valTvs, subTv);
                }
            });
            if (i < 4) row1.addView(pill);
            else row2.addView(pill);
        }
        box.addView(row1);
        box.addView(row2);

        String[] names = {"Brightness", "Contrast", "HD Color Boost", "Warmth / Eye Care"};
        int[] maxes = {80, 70, 100, 50};
        final int[] offsets = {-40, 75, 60, -25};
        int[] curVals = {
                settings.getVideoBrightness() + 40,
                settings.getVideoContrastPct() - 75,
                settings.getVideoSaturationPct() - 60,
                settings.getVideoWarmth() + 25
        };

        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView lbl = new TextView(this);
            lbl.setText(names[i]);
            lbl.setTextColor(UiHelper.TEXT_SECONDARY);
            lbl.setTextSize(12);
            LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lLp.topMargin = UiHelper.dp(this, 10);
            lbl.setLayoutParams(lLp);
            box.addView(lbl);

            LinearLayout slRow = new LinearLayout(this);
            slRow.setOrientation(LinearLayout.HORIZONTAL);
            slRow.setGravity(Gravity.CENTER_VERTICAL);

            SeekBar sb = new SeekBar(this);
            sb.setMax(maxes[i]);
            sb.setProgress(Math.max(0, Math.min(maxes[i], curVals[i])));
            sb.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            bars[i] = sb;
            slRow.addView(sb);

            TextView valTv = new TextView(this);
            valTv.setTextColor(UiHelper.ACCENT);
            valTv.setTextSize(11);
            valTv.setGravity(Gravity.END);
            valTv.setLayoutParams(new LinearLayout.LayoutParams(
                    UiHelper.dp(this, 48), ViewGroup.LayoutParams.WRAP_CONTENT));
            valTvs[i] = valTv;
            slRow.addView(valTv);
            box.addView(slRow);

            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser) {
                        int b = bars[0].getProgress() - 40;
                        int c = bars[1].getProgress() + 75;
                        int s = bars[2].getProgress() + 60;
                        int w = bars[3].getProgress() - 25;
                        settings.setCustomVideoEnhance(b, c, s, w);
                        applyVideoEnhanceFilter();
                        refreshHeaderState();
                        syncEnhanceUi(presetBtns, bars, valTvs, subTv);
                    }
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
        }
        syncEnhanceUi(presetBtns, bars, valTvs, subTv);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = UiHelper.dp(this, 14);
        btnRow.setLayoutParams(brLp);

        android.widget.Button resetBtn = new android.widget.Button(this);
        resetBtn.setText("Reset Standard");
        resetBtn.setAllCaps(false);
        resetBtn.setTextSize(12);
        resetBtn.setTextColor(UiHelper.TEXT_PRIMARY);
        resetBtn.setBackground(UiHelper.borderedRectPx(
                this, UiHelper.BG_ELEVATED, UiHelper.ACCENT, 1, 10));
        resetBtn.setLayoutParams(new LinearLayout.LayoutParams(0, UiHelper.dp(this, 40), 1f));
        resetBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                settings.setVideoEnhancePreset(SettingsStore.ENH_STANDARD);
                applyVideoEnhanceFilter();
                refreshHeaderState();
                syncEnhanceUi(presetBtns, bars, valTvs, subTv);
            }
        });
        btnRow.addView(resetBtn);

        android.widget.Button doneBtn = new android.widget.Button(this);
        doneBtn.setText("Done");
        doneBtn.setAllCaps(false);
        doneBtn.setTextSize(12);
        doneBtn.setTextColor(UiHelper.isLightTheme(this) ? Color.WHITE : UiHelper.BG_DARK);
        doneBtn.setBackground(UiHelper.roundRectPx(this, UiHelper.ACCENT, 10));
        LinearLayout.LayoutParams dbLp = new LinearLayout.LayoutParams(
                UiHelper.dp(this, 96), UiHelper.dp(this, 40));
        dbLp.leftMargin = UiHelper.dp(this, 8);
        doneBtn.setLayoutParams(dbLp);
        doneBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { hideOverlay(); }
        });
        btnRow.addView(doneBtn);
        box.addView(btnRow);

        overlayContainer.addView(scroll, new FrameLayout.LayoutParams(
                UiHelper.dp(this, 360), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        overlayContainer.setVisibility(View.VISIBLE);
        handler.removeCallbacks(hideControlsRunnable);
    }

    private void syncEnhanceUi(TextView[] presetBtns, SeekBar[] bars, TextView[] valTvs, TextView subTv) {
        String active = settings.getVideoEnhancePreset();
        subTv.setText("Preset: " + active + " • Real-time GPU Picture Engine");
        for (int i = 0; i < SettingsStore.VIDEO_ENHANCE_PRESETS.length; i++) {
            boolean sel = SettingsStore.VIDEO_ENHANCE_PRESETS[i].equals(active);
            presetBtns[i].setTextColor(sel
                    ? (UiHelper.isLightTheme(this) ? Color.WHITE : UiHelper.BG_DARK)
                    : UiHelper.TEXT_SECONDARY);
            presetBtns[i].setBackground(sel
                    ? UiHelper.roundRectPx(this, UiHelper.ACCENT, 18)
                    : UiHelper.borderedRectPx(this, UiHelper.BG_ELEVATED, UiHelper.BORDER_SUBTLE, 1, 18));
        }
        int b = settings.getVideoBrightness();
        int c = settings.getVideoContrastPct();
        int s = settings.getVideoSaturationPct();
        int w = settings.getVideoWarmth();
        if (bars[0].getProgress() != b + 40) bars[0].setProgress(b + 40);
        if (bars[1].getProgress() != c - 75) bars[1].setProgress(c - 75);
        if (bars[2].getProgress() != s - 60) bars[2].setProgress(s - 60);
        if (bars[3].getProgress() != w + 25) bars[3].setProgress(w + 25);
        valTvs[0].setText((b >= 0 ? "+" : "") + b);
        valTvs[1].setText(c + "%");
        valTvs[2].setText(s + "%");
        valTvs[3].setText((w >= 0 ? "+" : "") + w);
    }

    private void showAtmosOverlay() {
        UniversalPlayer mp = activePlayer();
        int sessionId = (mp != null && activePrepared()) ? mp.getAudioSessionId() : 0;
        final DolbyAudioEngine eng = activeAtmosEngine();
        DolbyDialogHelper.showEngineStudioDialog(
                this, eng, eng.getSoundEngine(), sessionId,
                new Runnable() {
                    @Override public void run() {
                        syncSoundLabLive(true);
                    }
                }, true);
    }

    private void showQueueOverlay() {
        overlayContainer.removeAllViews();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        boolean glass = settings != null && settings.isGlassQueueEnabled();
        box.setBackground(UiHelper.borderedRectPx(
                this,
                glass ? UiHelper.withAlpha(UiHelper.BG_MODAL, 202) : UiHelper.BG_MODAL,
                glass ? UiHelper.withAlpha(UiHelper.ACCENT, 90) : UiHelper.BORDER_SUBTLE,
                1, 18));
        if (glass) box.setElevation(UiHelper.dp(this, 10));
        int pad = UiHelper.dp(this, 14);
        box.setPadding(pad, pad, pad, pad);
        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {}
        });

        LinearLayout hdrRow = new LinearLayout(this);
        hdrRow.setOrientation(LinearLayout.HORIZONTAL);
        hdrRow.setGravity(Gravity.CENTER_VERTICAL);
        hdrRow.setPadding(0, 0, 0, UiHelper.dp(this, 8));

        final TextView hdr = new TextView(this);
        hdr.setText("Up Next (" + queueTitles.size() + ")");
        hdr.setTextColor(UiHelper.TEXT_PRIMARY);
        hdr.setTextSize(16);
        hdr.setTypeface(null, Typeface.BOLD);
        hdr.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hdrRow.addView(hdr);

        final TextView shufPill = new TextView(this);
        shufPill.setText(settings.isShuffle() ? "🔀 Shuffle ON" : "🔀 Shuffle");
        shufPill.setTextColor(settings.isShuffle() ? Color.WHITE : UiHelper.ACCENT);
        shufPill.setTextSize(11);
        shufPill.setTypeface(null, Typeface.BOLD);
        shufPill.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 5),
                UiHelper.dp(this, 10), UiHelper.dp(this, 5));
        shufPill.setBackground(UiHelper.borderedRectPx(this,
                settings.isShuffle() ? UiHelper.ACCENT : UiHelper.BG_ELEVATED,
                UiHelper.ACCENT, 1, 14));
        shufPill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean next = !settings.isShuffle();
                settings.setShuffle(next);
                shufPill.setText(next ? "🔀 Shuffle ON" : "🔀 Shuffle");
                shufPill.setTextColor(next ? Color.WHITE : UiHelper.ACCENT);
                shufPill.setBackground(UiHelper.borderedRectPx(PlayerActivity.this,
                        next ? UiHelper.ACCENT : UiHelper.BG_ELEVATED, UiHelper.ACCENT, 1, 14));
                refreshHeaderState();
                showHud(next ? "🔀 Shuffle ON" : "🔀 Shuffle OFF");
            }
        });
        hdrRow.addView(shufPill);
        box.addView(hdrRow);

        TextView tip = new TextView(this);
        tip.setText("Tap to play • Long-press for Play Next or Remove");
        tip.setTextColor(UiHelper.TEXT_SECONDARY);
        tip.setTextSize(11);
        tip.setPadding(0, 0, 0, UiHelper.dp(this, 8));
        box.addView(tip);

        ListView lv = new ListView(this);
        lv.setDividerHeight(UiHelper.dp(this, 1));
        final BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return queueTitles.size(); }
            @Override public Object getItem(int position) { return queueTitles.get(position); }
            @Override public long getItemId(int position) { return position; }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                LinearLayout row;
                ImageView thumbIv;
                TextView fallbackTv;
                TextView titleTv;
                TextView subTv;
                if (convertView instanceof LinearLayout && convertView.getTag() instanceof Object[]) {
                    row = (LinearLayout) convertView;
                    Object[] tags = (Object[]) row.getTag();
                    thumbIv = (ImageView) tags[0];
                    fallbackTv = (TextView) tags[1];
                    titleTv = (TextView) tags[2];
                    subTv = (TextView) tags[3];
                } else {
                    row = new LinearLayout(PlayerActivity.this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(UiHelper.dp(PlayerActivity.this, 8), UiHelper.dp(PlayerActivity.this, 7),
                            UiHelper.dp(PlayerActivity.this, 8), UiHelper.dp(PlayerActivity.this, 7));

                    FrameLayout thumbBox = new FrameLayout(PlayerActivity.this);
                    thumbBox.setClipToOutline(true);
                    thumbBox.setBackground(UiHelper.roundRectPx(PlayerActivity.this, UiHelper.BG_ELEVATED, 8));
                    int sz = UiHelper.dp(PlayerActivity.this, 42);
                    thumbBox.setLayoutParams(new LinearLayout.LayoutParams(sz, sz));

                    fallbackTv = new TextView(PlayerActivity.this);
                    fallbackTv.setGravity(Gravity.CENTER);
                    fallbackTv.setTextSize(15);
                    fallbackTv.setTextColor(UiHelper.TEXT_SECONDARY);
                    fallbackTv.setLayoutParams(new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    thumbBox.addView(fallbackTv);

                    thumbIv = new ImageView(PlayerActivity.this);
                    thumbIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    thumbIv.setLayoutParams(new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    thumbBox.addView(thumbIv);
                    row.addView(thumbBox);

                    LinearLayout col = new LinearLayout(PlayerActivity.this);
                    col.setOrientation(LinearLayout.VERTICAL);
                    LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    cLp.leftMargin = UiHelper.dp(PlayerActivity.this, 10);
                    col.setLayoutParams(cLp);

                    titleTv = new TextView(PlayerActivity.this);
                    titleTv.setTextSize(13f);
                    titleTv.setTypeface(null, Typeface.BOLD);
                    titleTv.setSingleLine(true);
                    titleTv.setEllipsize(TextUtils.TruncateAt.END);
                    col.addView(titleTv);

                    subTv = new TextView(PlayerActivity.this);
                    subTv.setTextSize(10.5f);
                    subTv.setSingleLine(true);
                    subTv.setEllipsize(TextUtils.TruncateAt.END);
                    col.addView(subTv);
                    row.addView(col);
                    row.setTag(new Object[]{thumbIv, fallbackTv, titleTv, subTv});
                }

                boolean active = position == currentIndex;
                boolean isAud = position < queueIsAudio.size() && queueIsAudio.get(position);
                String uri = position < queueUris.size() ? queueUris.get(position) : "";
                String title = position < queueTitles.size() ? queueTitles.get(position) : "Media";
                String artist = position < queueArtists.size() ? queueArtists.get(position) : "";
                long aid = position < queueAlbumIds.size() ? queueAlbumIds.get(position) : 0L;
                String artUrl = position < queueArtUrls.size() ? queueArtUrls.get(position) : "";

                row.setBackground(active
                        ? UiHelper.roundRectPx(PlayerActivity.this, UiHelper.ACCENT_DIM, 10)
                        : null);
                titleTv.setText((active ? "▶ " : (position + 1) + ". ") + title);
                titleTv.setTextColor(active ? UiHelper.ACCENT : UiHelper.TEXT_PRIMARY);
                subTv.setText(active ? "Now Playing" : (!artist.isEmpty() ? artist : (isAud ? "Audio Track" : "Video")));
                subTv.setTextColor(active ? UiHelper.ACCENT : UiHelper.TEXT_SECONDARY);
                fallbackTv.setText(active ? "▶" : (isAud ? "♫" : "🎬"));

                if (!uri.isEmpty() && (!UniversalPlayer.isHttpStream(uri) || !artUrl.isEmpty())) {
                    VideoItem qItem = new VideoItem();
                    qItem.uriString = uri;
                    qItem.title = title;
                    qItem.isAudio = isAud;
                    qItem.albumId = aid;
                    qItem.artUrl = artUrl;
                    ThumbnailLoader.load(PlayerActivity.this, qItem, thumbIv);
                } else {
                    thumbIv.setTag(null);
                    thumbIv.setImageDrawable(null);
                }
                return row;
            }
        };
        lv.setAdapter(adapter);
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                hideOverlay();
                playAtIndex(position);
            }
        });
        lv.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, final int position, long id) {
                if (position == currentIndex || queueTitles.size() <= 1) return true;
                String[] acts = {"⏭ Play Next", "🗑 Remove from Queue"};
                new AlertDialog.Builder(PlayerActivity.this)
                        .setTitle(queueTitles.get(position))
                        .setItems(acts, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                if (w == 0) {
                                    int target = position < currentIndex ? currentIndex : currentIndex + 1;
                                    if (isServiceAudioActive()) {
                                        MusicPlaybackService svc = MusicPlaybackService.getInstance();
                                        svc.moveQueueItemToNext(position);
                                        syncQueueFromService(svc);
                                    } else if (position != target) {
                                        String u = queueUris.remove(position);
                                        String t = queueTitles.remove(position);
                                        String a = queueArtists.remove(position);
                                        boolean ia = queueIsAudio.remove(position);
                                        long aid = queueAlbumIds.remove(position);
                                        if (position < currentIndex) currentIndex--;
                                        int ins = Math.min(queueUris.size(), currentIndex + 1);
                                        queueUris.add(ins, u);
                                        queueTitles.add(ins, t);
                                        queueArtists.add(ins, a);
                                        queueIsAudio.add(ins, ia);
                                        queueAlbumIds.add(ins, aid);
                                    }
                                    showHud("⏭ Moved to Play Next");
                                } else {
                                    if (isPartySyncHostActive()) {
                                        com.buddyapps.iplay.sync.PartySyncEngine eng =
                                                com.buddyapps.iplay.sync.PartySyncController.get(PlayerActivity.this).player;
                                        eng.removeQueueItem(position);
                                        syncQueueFromPartySync(eng);
                                        showHud("Removed from Music Share");
                                    } else if (isServiceAudioActive()) {
                                        MusicPlaybackService svc = MusicPlaybackService.getInstance();
                                        svc.removeQueueItem(position);
                                        syncQueueFromService(svc);
                                        showHud("Removed from queue");
                                    } else {
                                        queueUris.remove(position);
                                        queueTitles.remove(position);
                                        queueArtists.remove(position);
                                        queueIsAudio.remove(position);
                                        queueAlbumIds.remove(position);
                                        if (position < currentIndex) currentIndex--;
                                        showHud("Removed from queue");
                                    }
                                }
                                hdr.setText("Up Next (" + queueTitles.size() + ")");
                                adapter.notifyDataSetChanged();
                            }
                        })
                        .show();
                return true;
            }
        });
        lv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 300)));
        box.addView(lv);

        overlayContainer.addView(box, new FrameLayout.LayoutParams(
                UiHelper.dp(this, 344), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        overlayContainer.setVisibility(View.VISIBLE);
        handler.removeCallbacks(hideControlsRunnable);
    }

    private void syncQueueFromService(MusicPlaybackService svc) {
        if (svc == null) return;
        queueUris.clear(); queueUris.addAll(svc.getQueueUris());
        queueTitles.clear(); queueTitles.addAll(svc.getQueueTitles());
        queueArtists.clear(); queueArtists.addAll(svc.getQueueArtists());
        queueIsAudio.clear(); queueIsAudio.addAll(svc.getQueueIsAudio());
        queueAlbumIds.clear(); queueAlbumIds.addAll(svc.getQueueAlbumIds());
        currentIndex = svc.getCurrentIndex();
    }

    private void syncQueueFromPartySync(com.buddyapps.iplay.sync.PartySyncEngine eng) {
        if (eng == null) return;
        queueUris.clear(); queueTitles.clear(); queueArtists.clear();
        queueIsAudio.clear(); queueAlbumIds.clear();
        synchronized (eng.queue) {
            for (VideoItem v : eng.queue) {
                if (v == null || v.uriString == null) continue;
                queueUris.add(v.uriString);
                queueTitles.add(v.title != null ? v.title : v.displayName);
                queueArtists.add(v.artist != null ? v.artist : "");
                queueIsAudio.add(Boolean.TRUE);
                queueAlbumIds.add(v.albumId);
            }
        }
        currentIndex = queueUris.isEmpty() ? 0 : Math.max(0, Math.min(eng.index, queueUris.size() - 1));
        refreshHeaderState();
    }

    private void hideOverlay() {
        overlayContainer.setVisibility(View.GONE);
        overlayContainer.removeAllViews();
        scheduleHideControls();
    }

    private void setScreenLocked(boolean locked) {
        isScreenLocked = locked;
        if (locked) {
            handler.removeCallbacks(hideSwipeOsdRunnable);
            if (swipeOsdView != null) swipeOsdView.setVisibility(View.GONE);
            setControlsVisible(false);
            showUnlockButtonTemporarily();
            showHud("Screen Locked");
        } else {
            handler.removeCallbacks(hideUnlockRunnable);
            if (unlockBtn != null) unlockBtn.setVisibility(View.GONE);
            setControlsVisible(true);
            scheduleHideControls();
            showHud("Screen Unlocked");
        }
    }

    private void showUnlockButtonTemporarily() {
        if (unlockBtn == null) return;
        unlockBtn.setVisibility(View.VISIBLE);
        handler.removeCallbacks(hideUnlockRunnable);
        handler.postDelayed(hideUnlockRunnable, 2500);
    }

    private boolean isInPipMode() {
        return Build.VERSION.SDK_INT >= 26 && isInPictureInPictureMode();
    }

    private void hideAllUiForPip() {
        controlsVisible = false;
        handler.removeCallbacks(hideControlsRunnable);
        handler.removeCallbacks(hideHudRunnable);
        handler.removeCallbacks(hideSwipeOsdRunnable);
        handler.removeCallbacks(hideUnlockRunnable);
        setQuickToolsOpen(false);
        if (topBar != null) { topBar.animate().cancel(); topBar.setVisibility(View.GONE); }
        if (videoQuickBar != null) { videoQuickBar.animate().cancel(); videoQuickBar.setVisibility(View.GONE); }
        if (bottomBar != null) { bottomBar.animate().cancel(); bottomBar.setVisibility(View.GONE); }
        if (centerControls != null) { centerControls.animate().cancel(); centerControls.setVisibility(View.GONE); }
        if (gestureHudTv != null) gestureHudTv.setVisibility(View.GONE);
        if (swipeOsdView != null) { swipeOsdView.animate().cancel(); swipeOsdView.setVisibility(View.GONE); }
        hideSeekPreview();
        if (unlockBtn != null) unlockBtn.setVisibility(View.GONE);
        if (overlayContainer != null) overlayContainer.setVisibility(View.GONE);
        if (blackoutOverlay != null) blackoutOverlay.setVisibility(View.GONE);
        if (iptvLoadingBox != null) iptvLoadingBox.setVisibility(View.GONE);
        if (iptvSwipeHintTv != null) { iptvSwipeHintTv.animate().cancel(); iptvSwipeHintTv.setVisibility(View.GONE); }
        if (cornerStatusBar != null) cornerStatusBar.setVisibility(View.GONE);
    }

    private void setControlsVisible(final boolean visible) {
        if (visible && isInPipMode()) {
            hideAllUiForPip();
            return;
        }
        controlsVisible = visible;
        if (visible) updateProgress();
        final boolean audio = isCurrentAudio();
        if (visible) {
            topBar.animate().cancel();
            topBar.setVisibility(View.VISIBLE);
            topBar.animate().alpha(1f).setDuration(150).withEndAction(null).start();
            if (!audio) {
                bottomBar.animate().cancel();
                bottomBar.setVisibility(View.VISIBLE);
                bottomBar.animate().alpha(1f).setDuration(150).withEndAction(null).start();
                centerControls.animate().cancel();
                centerControls.setVisibility(View.VISIBLE);
                centerControls.animate().alpha(1f).setDuration(150).withEndAction(null).start();
            } else {
                setQuickToolsOpen(false);
                bottomBar.setVisibility(View.GONE);
                centerControls.setVisibility(View.GONE);
            }
        } else {
            setQuickToolsOpen(false);
            topBar.animate().alpha(0f).setDuration(150).withEndAction(new Runnable() {
                @Override public void run() { if (!controlsVisible) topBar.setVisibility(View.GONE); }
            }).start();
            bottomBar.animate().alpha(0f).setDuration(150).withEndAction(new Runnable() {
                @Override public void run() { if (!controlsVisible) bottomBar.setVisibility(View.GONE); }
            }).start();
            centerControls.animate().alpha(0f).setDuration(150).withEndAction(new Runnable() {
                @Override public void run() { if (!controlsVisible || isCurrentAudio()) centerControls.setVisibility(View.GONE); }
            }).start();
        }
        if (quickVolBoostChipTv != null) quickVolBoostChipTv.setVisibility(isCurrentAudio() ? View.GONE : View.VISIBLE);
        updateVolBoostChipLabel();
        updateCornerStatusVisibility();
    }

    private void scheduleHideControls() {
        handler.removeCallbacks(hideControlsRunnable);
        if (!isCurrentAudio() && !overflowMenuOpen && !quickToolsOpen
                && (settings == null || !settings.isStickyPlayerControls())) {
            handler.postDelayed(hideControlsRunnable, settings.getControlsHideSec() * 1000L);
        }
    }

    // ===== #51: Optional 3-Deck CoverFlow Artwork Carousel =====
    private void applyRoundedOutline(View v, final float radiusPx) {
        if (v == null || Build.VERSION.SDK_INT < 21) return;
        v.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radiusPx);
            }
        });
        v.setClipToOutline(true);
    }

    private void buildCoverFlowCarousel(Bitmap fallbackArt) {
        cfTouchSlop = android.view.ViewConfiguration.get(this).getScaledTouchSlop();
        float radiusPx = UiHelper.dp(this, 20);
        int centerSize = UiHelper.dp(this, 224);
        int sideSize = UiHelper.dp(this, 168);
        int reflHeight = UiHelper.dp(this, 64);

        final float[] cfDrag = new float[3]; // [downX, downY, activeFlag]
        coverFlowContainer = new FrameLayout(this) {
            @Override
            public boolean onInterceptTouchEvent(MotionEvent ev) {
                if (settings == null || !settings.isCoverFlowDragEnabled()) return false;
                int a = ev.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    cfDrag[0] = ev.getRawX();
                    cfDrag[1] = ev.getRawY();
                    cfDrag[2] = 0f;
                    return false;
                } else if (a == MotionEvent.ACTION_MOVE) {
                    float dx = Math.abs(ev.getRawX() - cfDrag[0]);
                    float dy = Math.abs(ev.getRawY() - cfDrag[1]);
                    if (dx > cfTouchSlop && dx > dy * 1.2f) {
                        cfDrag[2] = 1f;
                        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                }
                return false;
            }
        };
        coverFlowContainer.setClipChildren(false);
        coverFlowContainer.setClipToPadding(false);
        coverFlowContainer.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Left side deck (NO floor reflection!)
        cfLeftCard = new FrameLayout(this);
        FrameLayout.LayoutParams lLp = new FrameLayout.LayoutParams(sideSize, sideSize, Gravity.CENTER);
        lLp.bottomMargin = UiHelper.dp(this, 28);
        cfLeftCard.setLayoutParams(lLp);
        cfLeftCard.setTranslationX(-UiHelper.dp(this, 118));
        cfLeftCard.setScaleX(0.86f);
        cfLeftCard.setScaleY(0.86f);
        cfLeftCard.setRotationY(16f);
        cfLeftCard.setAlpha(0.76f);
        cfLeftCard.setElevation(UiHelper.dp(this, 4));
        applyRoundedOutline(cfLeftCard, radiusPx);
        cfLeftIv = new ImageView(this);
        cfLeftIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (fallbackArt != null) cfLeftIv.setImageBitmap(fallbackArt);
        cfLeftCard.addView(cfLeftIv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        cfLeftCard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (currentIndex > 0) {
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    playPrev();
                }
            }
        });
        coverFlowContainer.addView(cfLeftCard);

        // Right side deck (NO floor reflection!)
        cfRightCard = new FrameLayout(this);
        FrameLayout.LayoutParams rLp = new FrameLayout.LayoutParams(sideSize, sideSize, Gravity.CENTER);
        rLp.bottomMargin = UiHelper.dp(this, 28);
        cfRightCard.setLayoutParams(rLp);
        cfRightCard.setTranslationX(UiHelper.dp(this, 118));
        cfRightCard.setScaleX(0.86f);
        cfRightCard.setScaleY(0.86f);
        cfRightCard.setRotationY(-16f);
        cfRightCard.setAlpha(0.76f);
        cfRightCard.setElevation(UiHelper.dp(this, 4));
        applyRoundedOutline(cfRightCard, radiusPx);
        cfRightIv = new ImageView(this);
        cfRightIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (fallbackArt != null) cfRightIv.setImageBitmap(fallbackArt);
        cfRightCard.addView(cfRightIv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        cfRightCard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (currentIndex < queueUris.size() - 1) {
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    playNext(true);
                }
            }
        });
        coverFlowContainer.addView(cfRightCard);

        // Center-ONLY seamless alpha-masked floor reflection (NO opaque dark box!)
        FrameLayout reflWrap = new FrameLayout(this);
        FrameLayout.LayoutParams rfLp = new FrameLayout.LayoutParams(centerSize, reflHeight, Gravity.CENTER);
        rfLp.topMargin = centerSize / 2 + reflHeight / 2 - UiHelper.dp(this, 22);
        reflWrap.setLayoutParams(rfLp);
        reflWrap.setBackgroundColor(Color.TRANSPARENT);
        cfCenterReflectionIv = new ImageView(this);
        cfCenterReflectionIv.setScaleType(ImageView.ScaleType.FIT_XY);
        cfCenterReflectionIv.setBackgroundColor(Color.TRANSPARENT);
        Bitmap initRefl = makeTransparentReflectionBitmap(fallbackArt, centerSize, reflHeight, radiusPx);
        if (initRefl != null) cfCenterReflectionIv.setImageBitmap(initRefl);
        reflWrap.addView(cfCenterReflectionIv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        coverFlowContainer.addView(reflWrap);

        // Active Center Deck
        cfCenterCard = new FrameLayout(this);
        FrameLayout.LayoutParams cLp = new FrameLayout.LayoutParams(centerSize, centerSize, Gravity.CENTER);
        cLp.bottomMargin = UiHelper.dp(this, 28);
        cfCenterCard.setLayoutParams(cLp);
        cfCenterCard.setElevation(UiHelper.dp(this, 12));
        applyRoundedOutline(cfCenterCard, radiusPx);
        cfCenterIv = new ImageView(this);
        cfCenterIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (fallbackArt != null) cfCenterIv.setImageBitmap(fallbackArt);
        cfCenterCard.addView(cfCenterIv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        cfCenterCard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (musicCenterArtCard != null) musicCenterArtCard.performClick();
            }
        });
        cfCenterCard.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                showCoverQuickActionsMenu();
                return true;
            }
        });
        coverFlowContainer.addView(cfCenterCard);

        // Interactive horizontal drag-to-switch (touch slop + nested scroll safe + boundary rubber-banding)
        coverFlowContainer.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent ev) {
                if (settings == null || !settings.isCoverFlowDragEnabled()) return false;
                int action = ev.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    cfDrag[0] = ev.getRawX();
                    cfDrag[1] = ev.getRawY();
                    cfDrag[2] = 0f;
                    return false;
                } else if (action == MotionEvent.ACTION_MOVE) {
                    float dx = ev.getRawX() - cfDrag[0];
                    float dy = ev.getRawY() - cfDrag[1];
                    if (cfDrag[2] == 0f) {
                        if (Math.abs(dy) > cfTouchSlop && Math.abs(dy) > Math.abs(dx)) {
                            return false;
                        }
                        if (Math.abs(dx) > cfTouchSlop && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                            cfDrag[2] = 1f;
                            if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
                        }
                    }
                    if (cfDrag[2] == 1f) {
                        boolean atStart = (currentIndex <= 0 && dx > 0f);
                        boolean atEnd = (currentIndex >= queueUris.size() - 1 && dx < 0f);
                        float effDx = (atStart || atEnd) ? dx * 0.28f : dx;
                        float frac = Math.max(-1f, Math.min(1f, effDx / Math.max(1f, v.getWidth() * 0.6f)));
                        if (cfCenterCard != null) {
                            cfCenterCard.setTranslationX(effDx * 0.72f);
                            cfCenterCard.setScaleX(1f - Math.abs(frac) * 0.14f);
                            cfCenterCard.setScaleY(1f - Math.abs(frac) * 0.14f);
                            cfCenterCard.setRotationY(-frac * 14f);
                        }
                        float sideBase = UiHelper.dp(PlayerActivity.this, 118);
                        if (cfLeftCard != null && cfLeftCard.getVisibility() == View.VISIBLE) {
                            cfLeftCard.setTranslationX(-sideBase + effDx * 0.45f);
                            cfLeftCard.setScaleX(0.86f + Math.max(0f, frac) * 0.12f);
                            cfLeftCard.setScaleY(0.86f + Math.max(0f, frac) * 0.12f);
                        }
                        if (cfRightCard != null && cfRightCard.getVisibility() == View.VISIBLE) {
                            cfRightCard.setTranslationX(sideBase + effDx * 0.45f);
                            cfRightCard.setScaleX(0.86f + Math.max(0f, -frac) * 0.12f);
                            cfRightCard.setScaleY(0.86f + Math.max(0f, -frac) * 0.12f);
                        }
                        return true;
                    }
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    if (cfDrag[2] == 1f) {
                        float dx = ev.getRawX() - cfDrag[0];
                        float thresh = Math.max(UiHelper.dp(PlayerActivity.this, 68), v.getWidth() * 0.22f);
                        cfDrag[2] = 0f;
                        resetCoverFlowTransforms(true);
                        if (action == MotionEvent.ACTION_UP) {
                            if (dx > thresh && currentIndex > 0) {
                                playPrev();
                            } else if (dx < -thresh && currentIndex < queueUris.size() - 1) {
                                playNext(true);
                            }
                        }
                        return true;
                    }
                }
                return false;
            }
        });
        coverFlowContainer.setVisibility(View.GONE);
    }

    private void resetCoverFlowTransforms(boolean animate) {
        float sideBase = UiHelper.dp(this, 118);
        if (cfCenterCard != null) {
            if (animate) cfCenterCard.animate().translationX(0f).scaleX(1f).scaleY(1f).rotationY(0f).setDuration(180).start();
            else { cfCenterCard.setTranslationX(0f); cfCenterCard.setScaleX(1f); cfCenterCard.setScaleY(1f); cfCenterCard.setRotationY(0f); }
        }
        if (cfLeftCard != null) {
            if (animate) cfLeftCard.animate().translationX(-sideBase).scaleX(0.86f).scaleY(0.86f).rotationY(16f).setDuration(180).start();
            else { cfLeftCard.setTranslationX(-sideBase); cfLeftCard.setScaleX(0.86f); cfLeftCard.setScaleY(0.86f); cfLeftCard.setRotationY(16f); }
        }
        if (cfRightCard != null) {
            if (animate) cfRightCard.animate().translationX(sideBase).scaleX(0.86f).scaleY(0.86f).rotationY(-16f).setDuration(180).start();
            else { cfRightCard.setTranslationX(sideBase); cfRightCard.setScaleX(0.86f); cfRightCard.setScaleY(0.86f); cfRightCard.setRotationY(-16f); }
        }
    }

    private void updateCoverFlowVisibility() {
        boolean cfOn = isCurrentAudio() && settings != null && settings.isCoverFlowEnabled();
        if (coverFlowContainer != null) coverFlowContainer.setVisibility(cfOn ? View.VISIBLE : View.GONE);
        if (musicCenterArtCard != null) musicCenterArtCard.setVisibility(cfOn ? View.GONE : View.VISIBLE);
        if (musicBottomScrim != null) musicBottomScrim.setVisibility(cfOn ? View.GONE : View.VISIBLE);
        if (musicVirtualView != null) musicVirtualView.bringToFront();
    }

    /** #52: Creates a true transparent alpha-faded flipped reflection (zero dark rectangle artifacts). */
    private Bitmap makeTransparentReflectionBitmap(Bitmap src, int outW, int outH, float cornerPx) {
        if (src == null || src.isRecycled() || outW <= 0 || outH <= 0) return null;
        try {
            int sw = src.getWidth();
            int sh = src.getHeight();
            if (sw <= 0 || sh <= 0) return null;
            int sliceH = Math.max(1, Math.min(sh, Math.round(sh * (outH / (float) Math.max(1, outW)))));
            Bitmap flipped = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(flipped);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            android.graphics.Matrix m = new android.graphics.Matrix();
            m.postScale(outW / (float) sw, -outH / (float) sliceH);
            m.postTranslate(0f, outH * (sh / (float) sliceH));
            android.graphics.Path roundClip = new android.graphics.Path();
            roundClip.addRoundRect(new RectF(0, 0, outW, outH),
                    new float[]{cornerPx, cornerPx, cornerPx, cornerPx, 0f, 0f, 0f, 0f},
                    Path.Direction.CW);
            c.save();
            c.clipPath(roundClip);
            c.drawBitmap(src, m, paint);
            c.restore();

            Paint fade = new Paint(Paint.ANTI_ALIAS_FLAG);
            fade.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
            fade.setShader(new LinearGradient(0f, 0f, 0f, outH,
                    Color.argb(85, 255, 255, 255), Color.argb(0, 255, 255, 255),
                    Shader.TileMode.CLAMP));
            c.drawRect(0f, 0f, outW, outH, fade);
            return flipped;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void loadNeighborCover(int qIdx, final ImageView target) {
        if (target == null || qIdx < 0 || qIdx >= queueUris.size()) return;
        final Bitmap fallback = loadAssetBitmap(SettingsStore.STUDIO_COVERS[settings.getStudioCoverIndex()], 2);
        VideoItem item = new VideoItem();
        item.isAudio = true;
        item.uriString = queueUris.get(qIdx);
        item.title = qIdx < queueTitles.size() ? queueTitles.get(qIdx) : "";
        item.albumId = qIdx < queueAlbumIds.size() ? queueAlbumIds.get(qIdx) : 0L;
        item.artUrl = qIdx < queueArtUrls.size() ? queueArtUrls.get(qIdx) : "";
        // #52 Fix: pass `target` as primary arg (was null, causing immediate return in ThumbnailLoader!)
        ThumbnailLoader.loadFullArt(this, item, target, null, new ThumbnailLoader.ArtLoadedCallback() {
            @Override public void onArtLoaded(Bitmap bitmap) {
                if (bitmap == null || bitmap.isRecycled()) {
                    if (fallback != null && !fallback.isRecycled()) {
                        target.setImageBitmap(fallback);
                    }
                }
            }
        });
    }

    private void refreshCoverFlowDecks() {
        if (coverFlowContainer == null || settings == null || !settings.isCoverFlowEnabled()) return;
        int qSize = queueUris.size();
        // Strict queue boundary clamping: ZERO phantom covers at index 0 or last index!
        boolean hasPrev = currentIndex > 0 && qSize > 1;
        boolean hasNext = currentIndex >= 0 && currentIndex < qSize - 1 && qSize > 1;
        if (cfLeftCard != null) {
            cfLeftCard.setVisibility(hasPrev ? View.VISIBLE : View.INVISIBLE);
            if (hasPrev) loadNeighborCover(currentIndex - 1, cfLeftIv);
        }
        if (cfRightCard != null) {
            cfRightCard.setVisibility(hasNext ? View.VISIBLE : View.INVISIBLE);
            if (hasNext) loadNeighborCover(currentIndex + 1, cfRightIv);
        }
        Bitmap centerBmp = (cfCurrentArtBmp != null && !cfCurrentArtBmp.isRecycled())
                ? cfCurrentArtBmp
                : loadAssetBitmap(SettingsStore.STUDIO_COVERS[settings.getStudioCoverIndex()], 2);
        if (centerBmp != null && !centerBmp.isRecycled()) {
            if (cfCenterIv != null) cfCenterIv.setImageBitmap(centerBmp);
            if (cfCenterReflectionIv != null) {
                int cSz = UiHelper.dp(this, 224);
                int rH = UiHelper.dp(this, 64);
                Bitmap refl = makeTransparentReflectionBitmap(centerBmp, cSz, rH, UiHelper.dp(this, 20));
                cfCenterReflectionIv.setImageBitmap(refl);
            }
        }
        resetCoverFlowTransforms(false);
    }

    private void updateProgress() {
        if (isPartySyncHostActive() && !isSeeking) {
            try {
                com.buddyapps.iplay.sync.PartySyncEngine eng =
                        com.buddyapps.iplay.sync.PartySyncController.get(this).player;
                int pos = (int) Math.max(0L, eng.getPositionMs());
                int dur = (int) Math.max(0L, eng.getDurationMs());
                String posStr = VideoItem.formatDuration(pos);
                if (musicCurrentTimeTv != null) musicCurrentTimeTv.setText(posStr);
                if (musicTotalTimeTv != null && dur > 0) {
                    musicTotalTimeTv.setText(musicShowRemaining
                            ? "-" + VideoItem.formatDuration(Math.max(0, dur - pos))
                            : VideoItem.formatDuration(dur));
                }
                if (musicWaveSeekBar != null) {
                    musicWaveSeekBar.setProgress(pos, dur);
                }
            } catch (Throwable ignored) {}
            return;
        }
        UniversalPlayer mp = activePlayer();
        if (activePrepared() && mp != null && !isSeeking) {
            try {
                boolean needVideoBar = controlsVisible || abLoopStartMs >= 0;
                boolean needAudioUi = isCurrentAudio();
                if (!needVideoBar && !needAudioUi) return;
                int pos = mp.getCurrentPosition();
                int dur = Math.max(0, mp.getDuration());
                if (abLoopStartMs >= 0 && abLoopEndMs > abLoopStartMs + 500 && pos >= abLoopEndMs) {
                    if (isServiceAudioActive()) MusicPlaybackService.getInstance().seekTo(abLoopStartMs);
                    else mp.seekTo(abLoopStartMs);
                    pos = abLoopStartMs;
                }
                if (controlsVisible) {
                    if (dur > 0 && seekBar.getMax() != dur) {
                        seekBar.setMax(dur);
                    }
                    seekBar.setProgress(pos);
                    String posStr = VideoItem.formatDuration(pos);
                    currentTimeTv.setText(posStr);
                    if (totalTimeTv != null && dur > 0) {
                        totalTimeTv.setText(showRemainingTime
                                ? "-" + VideoItem.formatDuration(Math.max(0, dur - pos))
                                : VideoItem.formatDuration(dur));
                    }
                }
                if (needAudioUi) {
                    String posStr = VideoItem.formatDuration(pos);
                    if (musicCurrentTimeTv != null) musicCurrentTimeTv.setText(posStr);
                    if (musicTotalTimeTv != null && dur > 0) {
                        musicTotalTimeTv.setText(musicShowRemaining
                                ? "-" + VideoItem.formatDuration(Math.max(0, dur - pos))
                                : VideoItem.formatDuration(dur));
                    }
                    if (musicWaveSeekBar != null) {
                        musicWaveSeekBar.setProgress(pos, dur);
                    }
                }
            } catch (Exception ignored) {}
        }
    }

    private void saveCurrentPosition() {
        if (isServiceAudioActive()) {
            MusicPlaybackService.getInstance().saveCurrentPosition();
            return;
        }
        if (isPrepared && mediaPlayer != null && currentIndex >= 0 && currentIndex < queueUris.size()) {
            try {
                settings.savePosition(
                        queueUris.get(currentIndex),
                        mediaPlayer.getCurrentPosition(),
                        mediaPlayer.getDuration());
            } catch (Exception ignored) {}
        }
    }

    @SuppressWarnings("deprecation")
    private void hideSystemBars() {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                View decor = getWindow().getDecorView();
                WindowInsetsController ctrl = decor != null ? decor.getWindowInsetsController() : null;
                if (ctrl != null) {
                    ctrl.setSystemBarsBehavior(
                            WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    ctrl.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                }
            } else {
                View decor = getWindow().getDecorView();
                decor.setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                                | View.SYSTEM_UI_FLAG_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture st, int width, int height) {
        if (videoSurface != null) {
            try { videoSurface.release(); } catch (Throwable ignored) {}
        }
        videoSurface = new Surface(st);
        surfaceReady = true;
        if (mediaPlayer == null && !isCurrentAudio()) {
            playAtIndex(currentIndex);
        } else if (!isCurrentAudio() && mediaPlayer != null) {
            mediaPlayer.setSurfaceContainerSize(width, height);
            mediaPlayer.setSurface(videoSurface);
        }
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture st, int width, int height) {
        updateSurfaceSize();
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
        surfaceReady = false;
        final Surface oldSurface = videoSurface;
        videoSurface = null;
        if (mediaPlayer != null) {
            try {
                mediaPlayer.setSurface(null, new Runnable() {
                    @Override public void run() {
                        if (oldSurface != null) {
                            try { oldSurface.release(); } catch (Throwable ignored) {}
                        }
                    }
                });
            } catch (Throwable ignored) {
                if (oldSurface != null) try { oldSurface.release(); } catch (Throwable ignored2) {}
            }
        } else if (oldSurface != null) {
            try { oldSurface.release(); } catch (Throwable ignored) {}
        }
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture st) {}

    @Override
    public void onBackPressed() {
        if (overlayContainer != null && overlayContainer.getVisibility() == View.VISIBLE) {
            hideOverlay();
            if (controlsVisible && playPauseCenterBtn != null && !isCurrentAudio()) {
                playPauseCenterBtn.requestFocus();
            }
            return;
        }
        if (UpdateChecker.isTvDevice(this) && !isCurrentAudio() && controlsVisible) {
            setControlsVisible(false);
            return;
        }
        super.onBackPressed();
    }

    private void releasePlayer() {
        handler.removeCallbacks(iptvTimeoutRunnable);
        if (iptvLoadingBox != null) iptvLoadingBox.setVisibility(View.GONE);
        spatial8dEnabled = false;
        activeAtmosEngine().setSpatialPan(1.0f, 1.0f);
        abandonAudioFocus();
        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }
        atmosEngine.releaseEffects();
    }

    @Override
    protected void onPause() {
        super.onPause();
        isForeground = false;
        unregisterAmbientLightListener();
        if (autoRotateListener != null) { try { autoRotateListener.disable(); } catch (Throwable ignored) {} }
        handler.removeCallbacks(statusClockRunnable);
        handler.removeCallbacks(progressRunnable);
        handler.removeCallbacks(eqVisRunnable);
        try {
            com.buddyapps.iplay.sync.PartySyncController.get(this).player.removeListener(partySyncUiListener);
        } catch (Throwable ignored) {}
        if (!isServiceAudioActive()) {
            activeAtmosEngine().setSpatial8dMode(false);
            activeAtmosEngine().setSpatialPan(1.0f, 1.0f);
            UniversalPlayer curP = activePlayer();
            if (curP != null) activeAtmosEngine().applySpeakerBalance(curP);
        }
        handler.removeCallbacks(hideControlsRunnable);
        handler.removeCallbacks(hideHudRunnable);
        handler.removeCallbacks(hideSwipeOsdRunnable);
        if (musicVirtualView != null) {
            musicVirtualView.setState(false, false, false, "Auto 3D", 0f, false);
        }
        if (musicWaveSeekBar != null) {
            musicWaveSeekBar.setPlaying(false);
        }
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        saveCurrentPosition();
        boolean inPip = Build.VERSION.SDK_INT >= 26 && isInPictureInPictureMode();
        boolean keepPlaying = !settings.isZeroBackgroundBattery()
                && isCurrentAudio() && settings.isBackgroundAudio();
        UniversalPlayer mp = activePlayer();
        if (!inPip && !keepPlaying && activePrepared() && mp != null) {
            try {
                if (mp.isPlaying()) {
                    mp.pause();
                    RadioRecorder.stopIfRecording("Playback paused");
                    syncRadioRecordButtonState();
                }
            } catch (Exception ignored) {}
            if (isServiceAudioActive()) {
                MusicPlaybackService.getInstance().refreshNotification();
            }
            updatePlayPauseLabels();
        }
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (!isCurrentAudio()
                && settings.isPipEnabled()
                && !isScreenLocked
                && isPrepared
                && mediaPlayer != null
                && mediaPlayer.isPlaying()
                && overlayContainer.getVisibility() != View.VISIBLE) {
            enterVideoPipMode();
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        if (isInPictureInPictureMode) {
            sPipActivityRef = new java.lang.ref.WeakReference<>(this);
            hideAllUiForPip();
            boolean playing = isPrepared && mediaPlayer != null && mediaPlayer.isPlaying();
            try { setPictureInPictureParams(buildPipParams(playing)); } catch (Throwable ignored) {}
            rootLayout.post(new Runnable() {
                @Override public void run() { updateSurfaceSize(); }
            });
        } else {
            if (sPipActivityRef != null && sPipActivityRef.get() == this) {
                sPipActivityRef = null;
            }
            rootLayout.post(new Runnable() {
                @Override public void run() {
                    updateSurfaceSize();
                    updatePlayPauseLabels();
                    if (!isCurrentAudio() && !isInPipMode()) {
                        setControlsVisible(true);
                        scheduleHideControls();
                    }
                }
            });
        }
    }

    private void enterVideoPipMode() {
        if (isCurrentAudio() || isFinishing()) return;
        if (Build.VERSION.SDK_INT < 26
                || !getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            Toast.makeText(this, "Pop-up (PiP) not supported on this device", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            hideAllUiForPip();
            boolean playing = isPrepared && mediaPlayer != null && mediaPlayer.isPlaying();
            enterPictureInPictureMode(buildPipParams(playing));
        } catch (Throwable t) {
            Toast.makeText(this, "Enable Picture-in-Picture permission in system settings", Toast.LENGTH_SHORT).show();
        }
    }

    private PictureInPictureParams buildPipParams(boolean playing) {
        int w = Math.max(1, videoWidth);
        int h = Math.max(1, videoHeight);
        float ratio = (float) w / (float) h;
        if (ratio < 0.42f) {
            w = 42;
            h = 100;
        } else if (ratio > 2.38f) {
            w = 238;
            h = 100;
        }
        ArrayList<RemoteAction> actions = new ArrayList<>();
        actions.add(makePipAction(android.R.drawable.ic_media_previous, "Previous", PIP_CMD_PREV, 201));
        actions.add(makePipAction(
                playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                playing ? "Pause" : "Play", PIP_CMD_TOGGLE, 202));
        actions.add(makePipAction(android.R.drawable.ic_media_next, "Next", PIP_CMD_NEXT, 203));
        return new PictureInPictureParams.Builder()
                .setAspectRatio(new Rational(w, h))
                .setActions(actions)
                .build();
    }

    private RemoteAction makePipAction(int iconRes, String title, int cmd, int reqCode) {
        Intent i = new Intent(ACTION_PIP_CONTROL).setPackage(getPackageName());
        i.putExtra(EXTRA_PIP_CMD, cmd);
        PendingIntent pi = PendingIntent.getBroadcast(
                this, reqCode, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new RemoteAction(Icon.createWithResource(this, iconRes), title, title, pi);
    }

    private void showSeekPreview(SeekBar sb, int progressMs) {
        if (seekPreviewCard == null || seekPreviewTimeTv == null || isCurrentAudio()) return;
        seekPreviewTimeTv.setText(VideoItem.formatDuration(progressMs));

        int cardW = UiHelper.dp(this, 164);
        int[] sbLoc = new int[2];
        int[] rootLoc = new int[2];
        sb.getLocationInWindow(sbLoc);
        rootLayout.getLocationInWindow(rootLoc);
        int sbLeft = sbLoc[0] - rootLoc[0] + sb.getPaddingLeft();
        int sbUsable = Math.max(1, sb.getWidth() - sb.getPaddingLeft() - sb.getPaddingRight());
        float frac = sb.getMax() > 0 ? Math.max(0f, Math.min(1f, progressMs / (float) sb.getMax())) : 0f;
        float thumbX = sbLeft + frac * sbUsable;
        int margin = UiHelper.dp(this, 10);
        int maxX = Math.max(margin, rootLayout.getWidth() - cardW - margin);
        float x = Math.max(margin, Math.min(maxX, thumbX - cardW * 0.5f));

        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) seekPreviewCard.getLayoutParams();
        int desiredBottom = Math.max(UiHelper.dp(this, 94), bottomBar.getHeight() + UiHelper.dp(this, 8));
        if (lp.bottomMargin != desiredBottom) {
            lp.bottomMargin = desiredBottom;
            seekPreviewCard.setLayoutParams(lp);
        }
        seekPreviewCard.setTranslationX(x);
        if (seekPreviewCard.getVisibility() != View.VISIBLE) {
            seekPreviewCard.setVisibility(View.VISIBLE);
        }
        requestVideoPreviewFrame(progressMs);
    }

    private void hideSeekPreview() {
        pendingPreviewMs = -1;
        if (seekPreviewCard != null && seekPreviewCard.getVisibility() == View.VISIBLE) {
            seekPreviewCard.setVisibility(View.GONE);
        }
    }

    private void requestVideoPreviewFrame(int targetMs) {
        if (currentIndex < 0 || currentIndex >= queueUris.size() || isCurrentAudio()) return;
        final String uriStr = queueUris.get(currentIndex);
        if (UniversalPlayer.isHttpStream(uriStr)) return;
        long now = System.currentTimeMillis();
        pendingPreviewMs = targetMs;
        if (previewWorkerRunning.get()) return;
        if (now - lastPreviewFetchMs < 85 && Math.abs(targetMs - lastFetchedTargetMs) < 1200) return;
        previewWorkerRunning.set(true);
        previewExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    while (!isFinishing() && isSeeking && pendingPreviewMs >= 0) {
                        int reqMs = pendingPreviewMs;
                        pendingPreviewMs = -1;
                        Bitmap frame = null;
                        synchronized (previewLock) {
                            try {
                                if (previewRetriever == null || !uriStr.equals(previewRetrieverUri)) {
                                    if (previewRetriever != null) {
                                        try { previewRetriever.release(); } catch (Throwable ignored) {}
                                    }
                                    previewRetriever = new MediaMetadataRetriever();
                                    previewRetriever.setDataSource(PlayerActivity.this, Uri.parse(uriStr));
                                    previewRetrieverUri = uriStr;
                                }
                                Bitmap raw = (Build.VERSION.SDK_INT >= 27)
                                        ? previewRetriever.getScaledFrameAtTime(
                                                reqMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 320, 220)
                                        : previewRetriever.getFrameAtTime(
                                                reqMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                                if (raw != null) {
                                    int tw = 320;
                                    int th = Math.max(180, Math.round(raw.getHeight() * (tw / (float) Math.max(1, raw.getWidth()))));
                                    frame = Bitmap.createScaledBitmap(raw, tw, th, true);
                                    if (frame != raw) raw.recycle();
                                }
                            } catch (Throwable ignored) {}
                        }
                        lastPreviewFetchMs = System.currentTimeMillis();
                        lastFetchedTargetMs = reqMs;
                        if (frame != null) {
                            final Bitmap showBmp = frame;
                            handler.post(new Runnable() {
                                @Override
                                public void run() {
                                    if (!isFinishing() && !isDestroyed()
                                            && isSeeking && !isCurrentAudio()
                                            && seekPreviewIv != null && !showBmp.isRecycled()) {
                                        seekPreviewIv.setImageBitmap(showBmp);
                                    }
                                }
                            });
                        }
                    }
                } finally {
                    previewWorkerRunning.set(false);
                }
            }
        });
    }

    private void releasePreviewRetriever() {
        synchronized (previewLock) {
            if (previewRetriever != null) {
                try { previewRetriever.release(); } catch (Throwable ignored) {}
                previewRetriever = null;
            }
            previewRetrieverUri = "";
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            android.view.View focus = getCurrentFocus();
            boolean textEditing = focus instanceof android.widget.EditText;
            boolean overlayOpen = overlayContainer != null && overlayContainer.getVisibility() == View.VISIBLE;
            switch (event.getKeyCode()) {
                case KeyEvent.KEYCODE_DPAD_UP:
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    if (!textEditing && !overlayOpen && !controlsVisible) {
                        setControlsVisible(true);
                        scheduleHideControls();
                        if (!isCurrentAudio() && playPauseCenterBtn != null) playPauseCenterBtn.requestFocus();
                        else if (musicPlayPauseBtn != null) musicPlayPauseBtn.requestFocus();
                        return true;
                    }
                    if (!textEditing && !overlayOpen && controlsVisible && (focus == null || focus == rootLayout)) {
                        if (!isCurrentAudio() && playPauseCenterBtn != null) playPauseCenterBtn.requestFocus();
                        else if (musicPlayPauseBtn != null) musicPlayPauseBtn.requestFocus();
                        return true;
                    }
                    if (controlsVisible) scheduleHideControls();
                    return super.dispatchKeyEvent(event);
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                    if (textEditing || overlayOpen) {
                        return super.dispatchKeyEvent(event);
                    }
                    if (controlsVisible && focus != null && focus != rootLayout && focus.isShown()) {
                        scheduleHideControls();
                        return super.dispatchKeyEvent(event);
                    }
                    if (UpdateChecker.isTvDevice(this) && !isCurrentAudio() && !controlsVisible) {
                        setControlsVisible(true);
                        scheduleHideControls();
                        if (playPauseCenterBtn != null) playPauseCenterBtn.requestFocus();
                        return true;
                    }
                    togglePlayPause();
                    return true;
                case KeyEvent.KEYCODE_CHANNEL_UP:
                    if (isCurrentIptvStream()) {
                        playNext(true);
                        showHud("▲ Channel Up");
                        return true;
                    }
                    break;
                case KeyEvent.KEYCODE_CHANNEL_DOWN:
                    if (isCurrentIptvStream()) {
                        playPrev();
                        showHud("▼ Channel Down");
                        return true;
                    }
                    break;
                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                    togglePlayPause();
                    return true;
                case KeyEvent.KEYCODE_DPAD_LEFT:
                case KeyEvent.KEYCODE_MEDIA_REWIND:
                    if (textEditing || overlayOpen || (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT && controlsVisible)) {
                        return super.dispatchKeyEvent(event);
                    }
                    seekBy(-10000);
                    return true;
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                    if (textEditing || overlayOpen || (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_RIGHT && controlsVisible)) {
                        return super.dispatchKeyEvent(event);
                    }
                    seekBy(10000);
                    return true;
                case KeyEvent.KEYCODE_VOLUME_UP:
                    if (audioManager != null) {
                        audioManager.adjustStreamVolume(
                                AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0);
                        showSwipeOsd(false,
                                Math.min(1f, audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                        / (float) Math.max(1, audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC))),
                                Math.round(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f
                                        / Math.max(1, audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC))));
                        return true;
                    }
                    break;
                case KeyEvent.KEYCODE_VOLUME_DOWN:
                    if (audioManager != null) {
                        audioManager.adjustStreamVolume(
                                AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0);
                        showSwipeOsd(false,
                                Math.min(1f, audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                        / (float) Math.max(1, audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC))),
                                Math.round(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f
                                        / Math.max(1, audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC))));
                        return true;
                    }
                    break;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    protected void onStop() {
        super.onStop();
        boolean inPip = Build.VERSION.SDK_INT >= 26 && isInPictureInPictureMode();
        boolean keepPlaying = !settings.isZeroBackgroundBattery()
                && isCurrentAudio() && settings.isBackgroundAudio();
        if (!keepPlaying && !isCurrentAudio() && isPrepared && mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) mediaPlayer.pause();
            } catch (Exception ignored) {}
            updatePlayPauseLabels();
        }
        if (!keepPlaying && !isServiceAudioActive()) {
            atmosEngine.releaseEffects();
        }
        if (inPip && !isFinishing()) {
            if (sPipActivityRef != null && sPipActivityRef.get() == this) {
                sPipActivityRef = null;
            }
            finish();
        }
    }

    @Override
    protected void onDestroy() {
        if (sPipActivityRef != null && sPipActivityRef.get() == this) {
            sPipActivityRef = null;
        }
        unregisterAmbientLightListener();
        saveCurrentPosition();
        handler.removeCallbacksAndMessages(null);
        if (pipReceiverRegistered) {
            try { unregisterReceiver(pipReceiver); } catch (Throwable ignored) {}
            pipReceiverRegistered = false;
        }
        if (noisyRegistered) {
            try { unregisterReceiver(noisyReceiver); } catch (Throwable ignored) {}
            noisyRegistered = false;
        }
        if (deviceCbRegistered && audioManager != null) {
            try { audioManager.unregisterAudioDeviceCallback(audioDeviceCallback); } catch (Throwable ignored) {}
            deviceCbRegistered = false;
        }
        previewExecutor.shutdownNow();
        releasePreviewRetriever();
        MusicPlaybackService.setListener(null);
        PartySyncManager.setHostPlaybackDelegate(null);
        releasePlayer();
        boolean keepService = isCurrentAudio()
                && settings.isBackgroundAudio()
                && !settings.isZeroBackgroundBattery();
        if (!keepService && MusicPlaybackService.getInstance() != null) {
            MusicPlaybackService.stopPlayback(this);
        }
        if (!keepService) {
            RadioRecorder.stopIfRecording("Playback stopped");
        }
        RadioRecorder.getInstance().setListener(null);
        if (castManager != null) {
            castManager.release();
            castManager = null;
        }
        if (lastBlurredBmp != null && !lastBlurredBmp.isRecycled()) {
            try { lastBlurredBmp.recycle(); } catch (Throwable ignored) {}
        }
        lastBlurredBmp = null;
        lastBlurredSrc = null;
        super.onDestroy();
    }

    private void syncRadioRecordButtonState() {
        RadioRecorder rr = RadioRecorder.getInstance();
        rr.setListener(radioRecorderListener);
        if (musicRadioRecordBtn == null) return;
        if (rr.isRecording()) {
            long sec = rr.getElapsedMs() / 1000L;
            long bytes = rr.getRecordedBytes();
            String kb = (bytes >= 1048576L)
                    ? String.format(Locale.US, "%.1fMB", bytes / 1048576.0)
                    : (bytes / 1024L) + "KB";
            musicRadioRecordBtn.setText(String.format(Locale.US, "⏹ REC %d:%02d • %s",
                    sec / 60, sec % 60, kb));
            musicRadioRecordBtn.setTextColor(Color.WHITE);
        } else {
            musicRadioRecordBtn.setText("⏺ Record");
            musicRadioRecordBtn.setTextColor(Color.parseColor("#FCA5A5"));
        }
    }

    private void toggleRadioRecording() {
        RadioRecorder rr = RadioRecorder.getInstance();
        if (rr.isRecording()) {
            rr.stopRecording("Stopped");
            syncRadioRecordButtonState();
            return;
        }
        if (currentIndex < 0 || currentIndex >= queueUris.size()) return;
        String url = queueUris.get(currentIndex);
        if (!UniversalPlayer.isHttpStream(url)) {
            Toast.makeText(this, "Recording is available for live radio streams", Toast.LENGTH_SHORT).show();
            return;
        }
        UniversalPlayer mp = activePlayer();
        boolean currentlyPlaying = activePrepared() && mp != null && mp.isPlaying();
        if (!currentlyPlaying) {
            Toast.makeText(this, "Start radio playback before recording", Toast.LENGTH_SHORT).show();
            return;
        }
        String title = (currentIndex < queueTitles.size()) ? queueTitles.get(currentIndex) : "Radio";
        if (musicRadioRecordBtn != null) {
            musicRadioRecordBtn.setText("⏹ REC 0:00");
            musicRadioRecordBtn.setTextColor(Color.WHITE);
        }
        rr.startRecording(this, url, title, radioRecorderListener);
        if (isServiceAudioActive()) {
            MusicPlaybackService.getInstance().refreshNotification();
        }
    }

    private void showCastDialog() {
        if (castManager == null) castManager = new CastManager(this);
        final String curUri = (currentIndex >= 0 && currentIndex < queueUris.size()) ? queueUris.get(currentIndex) : "";
        final String curTitle = (currentIndex >= 0 && currentIndex < queueTitles.size()) ? queueTitles.get(currentIndex) : "iPlay Media";
        final boolean isAudio = isCurrentAudio();

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(UiHelper.dp(this, 18), UiHelper.dp(this, 14), UiHelper.dp(this, 18), UiHelper.dp(this, 10));

        final TextView statusTv = new TextView(this);
        statusTv.setText(castManager.isConnected()
                ? "Connected to: " + castManager.getConnectedDevice().name
                : "Scanning Wi-Fi for Smart TVs / DLNA renderers…");
        statusTv.setTextColor(Color.parseColor("#6EE7B7"));
        statusTv.setTextSize(13f);
        statusTv.setTypeface(null, Typeface.BOLD);
        box.addView(statusTv);

        final LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lbLp.topMargin = UiHelper.dp(this, 10);
        listBox.setLayoutParams(lbLp);
        box.addView(listBox);

        if (castManager.isConnected()) {
            LinearLayout ctrlRow = new LinearLayout(this);
            ctrlRow.setOrientation(LinearLayout.HORIZONTAL);
            ctrlRow.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            crLp.topMargin = UiHelper.dp(this, 10);
            ctrlRow.setLayoutParams(crLp);

            final String[] btns = {"▶ Play", "⏸ Pause", "⏹ Stop"};
            for (int i = 0; i < btns.length; i++) {
                final int idx = i;
                TextView b = UiHelper.makePill(this, btns[i], false);
                LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                bLp.rightMargin = UiHelper.dp(this, 6);
                b.setLayoutParams(bLp);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        CastManager.ActionCallback cb = new CastManager.ActionCallback() {
                            @Override public void onResult(boolean ok, String msg) {
                                Toast.makeText(PlayerActivity.this, msg, Toast.LENGTH_SHORT).show();
                            }
                        };
                        if (idx == 0) castManager.sendPlay(cb);
                        else if (idx == 1) castManager.sendPause(cb);
                        else {
                            castManager.sendStopAndDisconnect(cb);
                            statusTv.setText("Disconnected from TV");
                        }
                    }
                });
                ctrlRow.addView(b);
            }
            box.addView(ctrlRow);
        }

        final AlertDialog dlg = new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Cast to Smart TV")
                .setView(box)
                .setNeutralButton("System Cast / Miracast", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        try {
                            startActivity(new Intent(android.provider.Settings.ACTION_CAST_SETTINGS));
                        } catch (Throwable t) {
                            Toast.makeText(PlayerActivity.this, "Open Android Settings → Cast", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton("Close", null)
                .create();
        dlg.show();

        castManager.discoverDevicesAsync(new CastManager.DiscoveryCallback() {
            @Override public void onDevicesFound(java.util.List<CastManager.CastDevice> devices) {
                if (isFinishing() || isDestroyed() || !dlg.isShowing()) return;
                listBox.removeAllViews();
                if (devices.isEmpty()) {
                    statusTv.setText("No DLNA/UPnP TVs found on Wi-Fi. Use System Cast / Miracast below.");
                    statusTv.setTextColor(Color.parseColor("#CBD5E1"));
                    return;
                }
                statusTv.setText("Found " + devices.size() + " TV(s) — tap to cast:");
                for (final CastManager.CastDevice dev : devices) {
                    TextView row = new TextView(PlayerActivity.this);
                    row.setText("📺  " + dev.name);
                    row.setTextColor(Color.WHITE);
                    row.setTextSize(14f);
                    row.setPadding(UiHelper.dp(PlayerActivity.this, 12), UiHelper.dp(PlayerActivity.this, 10),
                            UiHelper.dp(PlayerActivity.this, 12), UiHelper.dp(PlayerActivity.this, 10));
                    row.setBackground(UiHelper.borderedRectPx(
                            PlayerActivity.this, Color.parseColor("#1E293B"), Color.parseColor("#334155"), 1, 10));
                    LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rLp.bottomMargin = UiHelper.dp(PlayerActivity.this, 6);
                    row.setLayoutParams(rLp);
                    row.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            statusTv.setText("Sending to " + dev.name + "…");
                            castManager.castMediaAsync(dev, curUri, curTitle, isAudio, new CastManager.ActionCallback() {
                                @Override public void onResult(boolean ok, String msg) {
                                    Toast.makeText(PlayerActivity.this, msg, Toast.LENGTH_SHORT).show();
                                    if (ok) dlg.dismiss();
                                }
                            });
                        }
                    });
                    listBox.addView(row);
                }
            }
        });
    }

    /** Sleek frosted graphical vertical OSD for Brightness & Volume swipe gestures. */
    private static final class SwipeOsdView extends View {
        private final float density;
        private boolean isBrightness = true;
        private boolean autoBrightness = true;
        private float level = 0.5f;
        private int percent = 50;
        private int gradHeight = -1;
        private boolean gradBrightness = true;

        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint trackBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint trackBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arcBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pctPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private final RectF cardRect = new RectF();
        private final RectF trackRect = new RectF();
        private final RectF fillRect = new RectF();
        private final RectF arcRect = new RectF();
        private final Path trackPath = new Path();
        private final Path speakerPath = new Path();
        private int lastGradStateKey = -1;

        SwipeOsdView(Context ctx) {
            super(ctx);
            density = ctx.getResources().getDisplayMetrics().density;
            bgPaint.setColor(Color.argb(220, 12, 17, 29));
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(dp(1.25f));
            trackBgPaint.setColor(Color.argb(46, 255, 255, 255));
            trackBorderPaint.setStyle(Paint.Style.STROKE);
            trackBorderPaint.setStrokeWidth(dp(0.8f));
            trackBorderPaint.setColor(Color.argb(38, 255, 255, 255));
            knobPaint.setColor(Color.WHITE);
            iconPaint.setStrokeCap(Paint.Cap.ROUND);
            iconPaint.setStrokeJoin(Paint.Join.ROUND);
            arcBgPaint.setStyle(Paint.Style.STROKE);
            arcBgPaint.setStrokeCap(Paint.Cap.ROUND);
            arcBgPaint.setStrokeWidth(dp(2.0f));
            arcBgPaint.setColor(Color.argb(45, 255, 255, 255));
            pctPaint.setColor(Color.WHITE);
            pctPaint.setTypeface(Typeface.DEFAULT_BOLD);
            pctPaint.setTextAlign(Paint.Align.CENTER);
            pctPaint.setTextSize(dp(14.5f));
            subPaint.setColor(Color.parseColor("#94A3B8"));
            subPaint.setTypeface(Typeface.DEFAULT_BOLD);
            subPaint.setTextAlign(Paint.Align.CENTER);
            subPaint.setTextSize(dp(9.2f));
            subPaint.setLetterSpacing(0.08f);
        }

        private float dp(float v) {
            return v * density;
        }

        void setState(boolean brightness, float fraction, int pct) {
            isBrightness = brightness;
            level = Math.max(0f, Math.min(1f, fraction));
            percent = Math.max(0, Math.min(200, pct));
            invalidate();
        }

        boolean isBrightnessMode() {
            return isBrightness;
        }

        void setAutoBrightness(boolean enabled) {
            autoBrightness = enabled;
            setContentDescription("Brightness " + (enabled ? "automatic" : "manual")
                    + ". Tap to toggle.");
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;

            float pad = dp(1.5f);
            float radius = dp(22f);
            cardRect.set(pad, pad, w - pad, h - pad);
            canvas.drawRoundRect(cardRect, radius, radius, bgPaint);

            boolean isBoost = !isBrightness && percent > 100;
            int accent = isBrightness
                    ? Color.parseColor("#FBBF24")
                    : (percent == 0 ? Color.parseColor("#F87171")
                    : (isBoost ? Color.parseColor("#E879F9") : Color.parseColor("#22D3EE")));
            borderPaint.setColor(Color.argb(120, Color.red(accent), Color.green(accent), Color.blue(accent)));
            canvas.drawRoundRect(cardRect, radius, radius, borderPaint);

            float cx = w * 0.5f;
            float iconCy = dp(26f);
            if (isBrightness) {
                drawSunIcon(canvas, cx, iconCy, accent);
            } else {
                drawVolumeIcon(canvas, cx, iconCy, accent);
            }

            float trackW = dp(8f);
            float trackTop = dp(50f);
            float trackBottom = h - dp(43f);
            float trackR = trackW * 0.5f;
            trackRect.set(cx - trackR, trackTop, cx + trackR, trackBottom);
            canvas.drawRoundRect(trackRect, trackR, trackR, trackBgPaint);
            canvas.drawRoundRect(trackRect, trackR, trackR, trackBorderPaint);

            if (level > 0.005f) {
                int ih = (int) h;
                int stateKey = (isBrightness ? 2 : 0) | (isBoost ? 1 : 0);
                if (gradHeight != ih || gradBrightness != (stateKey != 0) || (lastGradStateKey != stateKey)) {
                    gradHeight = ih;
                    gradBrightness = (stateKey != 0);
                    lastGradStateKey = stateKey;
                    int cBottom = isBrightness ? Color.parseColor("#EA580C") : Color.parseColor("#0284C7");
                    int cTop = isBrightness ? Color.parseColor("#FDE047")
                            : (isBoost ? Color.parseColor("#F0ABFC") : Color.parseColor("#67E8F9"));
                    fillPaint.setShader(new LinearGradient(
                            0f, trackBottom, 0f, trackTop, cBottom, cTop, Shader.TileMode.CLAMP));
                }
                float fillTop = trackBottom - (trackBottom - trackTop) * level;
                trackPath.reset();
                trackPath.addRoundRect(trackRect, trackR, trackR, Path.Direction.CW);
                canvas.save();
                canvas.clipPath(trackPath);
                fillRect.set(trackRect.left, fillTop, trackRect.right, trackBottom);
                canvas.drawRect(fillRect, fillPaint);
                canvas.restore();

                float knobY = Math.max(trackTop + dp(2f), Math.min(trackBottom - dp(2f), fillTop));
                haloPaint.setColor(Color.argb(95, Color.red(accent), Color.green(accent), Color.blue(accent)));
                canvas.drawCircle(cx, knobY, dp(8.5f), haloPaint);
                canvas.drawCircle(cx, knobY, dp(4.5f), knobPaint);
            }

            pctPaint.setTextSize(dp(12.8f));
            subPaint.setTextSize(dp(8.3f));
            String valStr = (!isBrightness && percent == 0) ? "MUTE" : (percent + "%");
            canvas.drawText(valStr, cx, h - dp(21f), pctPaint);
            canvas.drawText(isBrightness
                            ? (autoBrightness ? "AUTO" : "MANUAL")
                            : (isBoost ? "BOOST" : "VOLUME"),
                    cx, h - dp(9.5f), subPaint);
        }

        private void drawSunIcon(Canvas canvas, float cx, float cy, int color) {
            haloPaint.setColor(Color.argb((int) (28 + 48 * level), 251, 191, 36));
            canvas.drawCircle(cx, cy, dp(15.5f), haloPaint);

            iconPaint.setStyle(Paint.Style.FILL);
            iconPaint.setColor(color);
            canvas.drawCircle(cx, cy, dp(5.0f + 1.0f * level), iconPaint);

            iconPaint.setStyle(Paint.Style.STROKE);
            iconPaint.setStrokeWidth(dp(2.0f));
            float rIn = dp(8.2f);
            float rOut = dp(11.0f + 2.2f * level);
            for (int i = 0; i < 8; i++) {
                double rad = Math.toRadians(i * 45.0);
                float cos = (float) Math.cos(rad);
                float sin = (float) Math.sin(rad);
                canvas.drawLine(cx + cos * rIn, cy + sin * rIn, cx + cos * rOut, cy + sin * rOut, iconPaint);
            }
        }

        private void drawVolumeIcon(Canvas canvas, float cx, float cy, int color) {
            haloPaint.setColor(Color.argb(percent == 0 ? 34 : 44,
                    Color.red(color), Color.green(color), Color.blue(color)));
            canvas.drawCircle(cx, cy, dp(15.5f), haloPaint);

            float sx = percent == 0 ? (cx - dp(2f)) : (cx - dp(4.5f));
            speakerPath.reset();
            speakerPath.moveTo(sx - dp(8.5f), cy - dp(3.8f));
            speakerPath.lineTo(sx - dp(3.5f), cy - dp(3.8f));
            speakerPath.lineTo(sx + dp(2.8f), cy - dp(8.8f));
            speakerPath.lineTo(sx + dp(2.8f), cy + dp(8.8f));
            speakerPath.lineTo(sx - dp(3.5f), cy + dp(3.8f));
            speakerPath.lineTo(sx - dp(8.5f), cy + dp(3.8f));
            speakerPath.close();

            iconPaint.setStyle(Paint.Style.FILL);
            iconPaint.setColor(color);
            canvas.drawPath(speakerPath, iconPaint);

            iconPaint.setStyle(Paint.Style.STROKE);
            iconPaint.setStrokeWidth(dp(2.1f));
            if (percent == 0) {
                canvas.drawLine(sx + dp(6.0f), cy - dp(3.6f), sx + dp(12.2f), cy + dp(3.6f), iconPaint);
                canvas.drawLine(sx + dp(12.2f), cy - dp(3.6f), sx + dp(6.0f), cy + dp(3.6f), iconPaint);
            } else {
                float ox = sx + dp(2.2f);
                float[] radii = {dp(5.6f), dp(9.4f), dp(13.2f)};
                int[] thresholds = {1, 34, 68};
                for (int i = 0; i < radii.length; i++) {
                    float r = radii[i];
                    arcRect.set(ox - r, cy - r, ox + r, cy + r);
                    canvas.drawArc(arcRect, -42f, 84f, false,
                            percent >= thresholds[i] ? iconPaint : arcBgPaint);
                }
            }
        }
    }

    /** Live animated 3D Virtual Soundstage effect displayed in Music Player during playback. */
    private static final class MusicVirtualEffectView extends View {
        private final float density;
        private boolean playing = false;
        private boolean atmosOn = true;
        private boolean atmos71 = true;
        private boolean dtsxProActive = false;
        private String virtualMode = "Auto 3D";
        private float strength = 0.85f;
        private float phase = 0f;
        private int visStyle = 0;
        private int colorTheme = 0;
        private float intensityScale = 1.0f;

        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint nodePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint beamPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path polyPath = new Path();
        private final RectF ovalRect = new RectF();
        private final float[] hsvTmp = new float[3];

        MusicVirtualEffectView(Context ctx) {
            super(ctx);
            density = ctx.getResources().getDisplayMetrics().density;
            ringPaint.setStyle(Paint.Style.STROKE);
            beamPaint.setStyle(Paint.Style.STROKE);
            beamPaint.setStrokeCap(Paint.Cap.ROUND);
            barPaint.setStyle(Paint.Style.STROKE);
            barPaint.setStrokeCap(Paint.Cap.ROUND);
            barPaint.setStrokeWidth(dp(2.5f));
            labelPaint.setTextAlign(Paint.Align.CENTER);
            labelPaint.setTypeface(Typeface.DEFAULT_BOLD);
            labelPaint.setTextSize(dp(10.5f));
            labelPaint.setLetterSpacing(0.10f);
        }

        private float dp(float v) { return v * density; }

        void setVisStyle(int style) {
            int clamped = ((style % 9) + 9) % 9;
            if (this.visStyle != clamped) {
                this.visStyle = clamped;
                if (playing) postInvalidateOnAnimation();
                else invalidate();
            }
        }

        void setColorTheme(int themeIdx) {
            int clamped = ((themeIdx % 6) + 6) % 6;
            if (this.colorTheme != clamped) {
                this.colorTheme = clamped;
                if (playing) postInvalidateOnAnimation();
                else invalidate();
            }
        }

        void setIntensityPct(int pct) {
            float sc = Math.max(0.5f, Math.min(1.6f, pct / 100f));
            if (Math.abs(this.intensityScale - sc) > 0.01f) {
                this.intensityScale = sc;
                if (playing) postInvalidateOnAnimation();
                else invalidate();
            }
        }

        private int pickColor(int slot, float stepPhase) {
            if (colorTheme == 1) {
                hsvTmp[0] = ((slot * 28f) + stepPhase * 45f) % 360f;
                hsvTmp[1] = 0.85f;
                hsvTmp[2] = 0.98f;
                return Color.HSVToColor(hsvTmp);
            }
            if (colorTheme == 2) {
                return (slot % 3 == 0) ? Color.parseColor("#FBBF24")
                        : ((slot % 3 == 1) ? Color.parseColor("#F97316") : Color.parseColor("#FB7185"));
            }
            if (colorTheme == 3) {
                return (slot % 3 == 0) ? Color.parseColor("#34D399")
                        : ((slot % 3 == 1) ? Color.parseColor("#10B981") : Color.parseColor("#22D3EE"));
            }
            if (colorTheme == 4) {
                return (slot % 3 == 0) ? Color.parseColor("#FB7185")
                        : ((slot % 3 == 1) ? Color.parseColor("#EF4444") : Color.parseColor("#F59E0B"));
            }
            if (colorTheme == 5) {
                return (slot % 3 == 0) ? Color.parseColor("#F8FAFC")
                        : ((slot % 3 == 1) ? Color.parseColor("#CBD5E1") : Color.parseColor("#38BDF8"));
            }
            return (slot % 3 == 0) ? Color.parseColor("#22D3EE")
                    : ((slot % 3 == 1) ? Color.parseColor("#818CF8") : Color.parseColor("#EC4899"));
        }

        void setState(boolean isPlaying, boolean atmosEnabled, boolean is71, String vMode, float str,
                      boolean isDtsxProActive) {
            boolean wasPlaying = this.playing;
            this.playing = isPlaying;
            this.atmosOn = atmosEnabled;
            this.atmos71 = is71;
            this.dtsxProActive = isDtsxProActive;
            this.virtualMode = vMode != null ? vMode : "Auto 3D";
            this.strength = Math.max(0.2f, Math.min(1f, str));
            if (isPlaying && !wasPlaying) {
                postInvalidateOnAnimation();
            } else {
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;

            float cx = w * 0.5f;
            float cy = h * 0.50f;
            float artRadius = Math.max(dp(54f), Math.min(dp(92f), Math.min(w, h) * 0.23f));

            if (playing) {
                phase = (phase + 0.045f * Math.max(0.75f, intensityScale)) % 628.318f;
            }

            boolean spatial = atmosOn && atmos71;
            float intensity = (playing ? (spatial ? (0.72f + 0.32f * strength) : 0.56f) : 0.36f) * intensityScale;

            // Subtle radial contrast halo so all 9 modes & 6 palettes stay crisp over bright or dark hero artwork
            int glowCol = pickColor(0, phase);
            glowPaint.setStyle(Paint.Style.FILL);
            glowPaint.setShader(new RadialGradient(
                    cx, cy, artRadius * 2.15f,
                    new int[]{
                            Color.argb(145, 6, 8, 14),
                            Color.argb(Math.min(125, Math.round(74 * intensity)),
                                    Color.red(glowCol), Color.green(glowCol), Color.blue(glowCol)),
                            Color.TRANSPARENT
                    },
                    new float[]{0f, 0.58f, 1f},
                    Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, artRadius * 2.15f, glowPaint);
            glowPaint.setShader(null);

            if (dtsxProActive || visStyle == 8) {
                drawDtsxProSpeakerField(canvas, cx, cy, artRadius, w, h);
                if (playing && isAttachedToWindow() && getVisibility() == View.VISIBLE) postInvalidateOnAnimation();
                return;
            }

            if (visStyle == 3) {
                // Vinyl Turntable Mode: translucent glossy spinning platter + grooves + themed strobe rim + tonearm
                glowPaint.setColor(Color.argb(155, 10, 12, 18));
                canvas.drawCircle(cx, cy, artRadius + dp(34f), glowPaint);
                float spinDeg = (phase * 58f) % 360f;
                ovalRect.set(cx - artRadius, cy - artRadius, cx + artRadius, cy + artRadius);
                ringPaint.setStrokeWidth(dp(12f));
                ringPaint.setColor(Color.argb(95, Color.red(glowCol), Color.green(glowCol), Color.blue(glowCol)));
                canvas.drawArc(ovalRect, spinDeg, 55f, false, ringPaint);
                canvas.drawArc(ovalRect, spinDeg + 180f, 55f, false, ringPaint);
                nodePaint.setColor(Color.argb(230, Color.red(glowCol), Color.green(glowCol), Color.blue(glowCol)));
                canvas.drawCircle(cx, cy, dp(16f), nodePaint);
                nodePaint.setColor(Color.WHITE);
                canvas.drawCircle(cx, cy, dp(4.5f), nodePaint);
                ringPaint.setStrokeWidth(dp(1.4f));
                for (int g = 1; g <= 4; g++) {
                    ringPaint.setColor(Color.argb(playing ? 92 : 42, 255, 255, 255));
                    canvas.drawCircle(cx, cy, artRadius + dp(g * 9f), ringPaint);
                }
                int dots = 24;
                float rimR = artRadius + dp(40f);
                for (int d = 0; d < dots; d++) {
                    double a = (Math.PI * 2.0 * d) / dots + (playing ? phase * 0.45f : 0f);
                    int dc = pickColor(d, phase);
                    nodePaint.setColor(Color.argb(playing ? 235 : 110, Color.red(dc), Color.green(dc), Color.blue(dc)));
                    canvas.drawCircle(cx + (float) Math.cos(a) * rimR, cy + (float) Math.sin(a) * rimR, dp(2.4f), nodePaint);
                }
                // Stylus arm from top-right resting near edge
                float pivX = Math.min(w - dp(18f), cx + artRadius + dp(38f));
                float pivY = Math.max(dp(18f), cy - artRadius - dp(24f));
                float tipX = cx + artRadius * 0.72f;
                float tipY = cy - artRadius * 0.12f;
                beamPaint.setStrokeWidth(dp(2.8f));
                beamPaint.setColor(Color.argb(235, 241, 245, 249));
                canvas.drawLine(pivX, pivY, tipX, tipY, beamPaint);
                nodePaint.setColor(glowCol);
                canvas.drawCircle(pivX, pivY, dp(5.5f), nodePaint);
                canvas.drawCircle(tipX, tipY, dp(3.5f), nodePaint);
                if (playing && isAttachedToWindow() && getVisibility() == View.VISIBLE) postInvalidateOnAnimation();
                return;
            }

            if (visStyle == 4) {
                // Aurora Mirror Bars: symmetric horizontal EQ wings + rising particles
                int sideBars = 18;
                float startXOffset = artRadius + dp(14f);
                float maxWing = Math.max(dp(22f), (w * 0.5f) - startXOffset - dp(10f));
                float stepX = maxWing / sideBars;
                for (int i = 0; i < sideBars; i++) {
                    float sym = (float) Math.abs(Math.sin(phase * 2.8f + i * 0.48f) * Math.cos(phase * 1.6f - i * 0.25f));
                    float halfH = dp(8f) + sym * dp(54f) * Math.min(1.4f, intensityScale);
                    float xOff = startXOffset + i * stepX;
                    int c = pickColor(i, phase);
                    barPaint.setStrokeWidth(Math.max(dp(2.4f), stepX * 0.55f));
                    barPaint.setColor(Color.argb(Math.round((playing ? 230 : 85) * (0.45f + 0.55f * sym)),
                            Color.red(c), Color.green(c), Color.blue(c)));
                    canvas.drawLine(cx - xOff, cy - halfH, cx - xOff, cy + halfH, barPaint);
                    canvas.drawLine(cx + xOff, cy - halfH, cx + xOff, cy + halfH, barPaint);
                }
                barPaint.setStrokeWidth(dp(2.5f));
                if (playing && isAttachedToWindow() && getVisibility() == View.VISIBLE) postInvalidateOnAnimation();
                return;
            }

            if (visStyle == 5) {
                // Atmos Galaxy Burst: radial streaming particle stars + dual elliptical orbit rings
                for (int p = 0; p < 28; p++) {
                    float t = ((phase * 0.24f) + (p * 0.137f)) % 1.0f;
                    double ang = (Math.PI * 2.0 * p) / 28.0 + (p % 2 == 0 ? 0.2f : -0.15f);
                    float dist = artRadius * (1.05f + t * 1.15f * Math.min(1.3f, intensityScale));
                    float px = cx + (float) Math.cos(ang) * dist;
                    float py = cy + (float) Math.sin(ang) * dist;
                    int c = pickColor(p, phase);
                    int alpha = Math.round((1f - t) * (playing ? 235 : 70));
                    nodePaint.setColor(Color.argb(alpha, Color.red(c), Color.green(c), Color.blue(c)));
                    canvas.drawCircle(px, py, dp(2.0f + (1f - t) * 2.5f), nodePaint);
                }
                ringPaint.setStrokeWidth(dp(1.6f));
                for (int o = 0; o < 2; o++) {
                    canvas.save();
                    canvas.translate(cx, cy);
                    canvas.rotate((o == 0 ? 28f : -28f) + (playing ? phase * (o == 0 ? 12f : -12f) : 0f));
                    int oc = pickColor(o, phase);
                    ringPaint.setColor(Color.argb(playing ? 150 : 50, Color.red(oc), Color.green(oc), Color.blue(oc)));
                    ovalRect.set(-artRadius * 1.38f, -artRadius * 0.92f, artRadius * 1.38f, artRadius * 0.92f);
                    canvas.drawOval(ovalRect, ringPaint);
                    canvas.restore();
                }
                if (playing && isAttachedToWindow() && getVisibility() == View.VISIBLE) postInvalidateOnAnimation();
                return;
            }

            if (visStyle == 6) {
                // Cyber Laser Crown: counter-rotating neon polygons + crisp radial laser spokes
                for (int layer = 0; layer < 2; layer++) {
                    int sides = layer == 0 ? 8 : 6;
                    float r = artRadius * (1.16f + layer * 0.24f)
                            + (playing ? dp(6f) * (float) Math.sin(phase * 2.4f + layer) * intensityScale : 0f);
                    double rot = (layer == 0 ? 1 : -1) * phase * 0.45f;
                    polyPath.reset();
                    for (int s = 0; s < sides; s++) {
                        double a = rot + (Math.PI * 2.0 * s) / sides;
                        float px = cx + (float) Math.cos(a) * r;
                        float py = cy + (float) Math.sin(a) * r;
                        if (s == 0) polyPath.moveTo(px, py);
                        else polyPath.lineTo(px, py);
                    }
                    polyPath.close();
                    int lc = pickColor(layer, phase);
                    ringPaint.setStrokeWidth(dp(2.0f));
                    ringPaint.setColor(Color.argb(playing ? 210 : 75, Color.red(lc), Color.green(lc), Color.blue(lc)));
                    canvas.drawPath(polyPath, ringPaint);
                }
                int spokes = 16;
                for (int s = 0; s < spokes; s++) {
                    double a = (Math.PI * 2.0 * s) / spokes + phase * 0.35f;
                    float pulse = (float) Math.abs(Math.sin(phase * 2.5f + s * 0.6f));
                    float r0 = artRadius + dp(6f);
                    float r1 = r0 + dp(12f + 22f * pulse * intensityScale);
                    int sc = pickColor(s, phase);
                    beamPaint.setStrokeWidth(dp(1.6f));
                    beamPaint.setColor(Color.argb(playing ? 185 : 55, Color.red(sc), Color.green(sc), Color.blue(sc)));
                    canvas.drawLine(cx + (float) Math.cos(a) * r0, cy + (float) Math.sin(a) * r0,
                            cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1, beamPaint);
                }
                if (playing && isAttachedToWindow() && getVisibility() == View.VISIBLE) postInvalidateOnAnimation();
                return;
            }

            if (visStyle == 7) {
                // Waveform Tunnel: concentric harmonic audio rings modulated by multi-wave oscillations
                int rings = 5;
                int segs = 36;
                for (int r = 0; r < rings; r++) {
                    float t = ((phase * 0.25f) + r * (1f / rings)) % 1.0f;
                    float baseRad = artRadius * (1.06f + t * 0.92f);
                    polyPath.reset();
                    for (int s = 0; s <= segs; s++) {
                        double a = (Math.PI * 2.0 * s) / segs;
                        float wob = (float) Math.sin(a * 6.0 + phase * 3.0f + r) * dp(5.5f) * intensityScale;
                        float rad = baseRad + wob;
                        float px = cx + (float) Math.cos(a) * rad;
                        float py = cy + (float) Math.sin(a) * rad;
                        if (s == 0) polyPath.moveTo(px, py);
                        else polyPath.lineTo(px, py);
                    }
                    int tc = pickColor(r, phase);
                    ringPaint.setStrokeWidth(dp(1.7f));
                    ringPaint.setColor(Color.argb(Math.round((1f - t) * (playing ? 210 : 60)),
                            Color.red(tc), Color.green(tc), Color.blue(tc)));
                    canvas.drawPath(polyPath, ringPaint);
                }
                if (playing && isAttachedToWindow() && getVisibility() == View.VISIBLE) postInvalidateOnAnimation();
                return;
            }

            // Classic Modes 0, 1, 2 (7.1 Orbit Stage, Neon Spectrum Halo, Pulse Rings) with dynamic Color Palette & Reactivity
            int ringCount = (visStyle == 2) ? 5 : 3;
            for (int r = 0; r < ringCount; r++) {
                float t = ((phase * 0.28f) + r * (1f / ringCount)) % 1.0f;
                float radius = artRadius * (1.06f + t * (spatial ? 0.98f : 0.68f));
                int alpha = Math.round((1f - t) * (playing ? (spatial ? 175 : 115) : 35));
                int rc = pickColor(r, phase);
                ringPaint.setStrokeWidth(dp(r == 0 ? 1.9f : 1.4f));
                ringPaint.setColor(Color.argb(alpha, Color.red(rc), Color.green(rc), Color.blue(rc)));
                canvas.drawCircle(cx, cy, radius, ringPaint);
            }

            if (visStyle == 2) {
                if (playing && isAttachedToWindow() && getVisibility() == View.VISIBLE) postInvalidateOnAnimation();
                return;
            }

            int barCount = (visStyle == 1) ? 64 : 44;
            for (int i = 0; i < barCount; i++) {
                double ang = (Math.PI * 2.0 * i) / barCount - Math.PI * 0.5;
                float sym = (visStyle == 1) ? (float) Math.abs(Math.sin(phase * 2.8f + Math.abs(i - barCount / 2f) * 0.42f))
                        : (float) Math.abs(Math.sin(phase * 2.2f + i * 0.55f) * Math.cos(phase * 1.3f - i * 0.32f));
                float barLen = dp(4f) + sym * dp((visStyle == 1 || spatial) ? 24f : 14f) * (0.5f + 0.5f * strength) * intensityScale;
                float r0 = artRadius + dp(6f);
                float r1 = r0 + barLen;
                float cos = (float) Math.cos(ang);
                float sin = (float) Math.sin(ang);
                int c = pickColor(i, phase);
                barPaint.setColor(Color.argb(Math.round((playing ? 228 : 85) * (0.55f + 0.45f * sym)),
                        Color.red(c), Color.green(c), Color.blue(c)));
                canvas.drawLine(cx + cos * r0, cy + sin * r0, cx + cos * r1, cy + sin * r1, barPaint);
            }

            if (visStyle == 0 && spatial) {
                String[] chLabels = {"FL", "FR", "SR", "RR", "RL", "SL", "LFE"};
                int nodes = chLabels.length;
                float orbitRx = Math.min(w * 0.44f, artRadius * 1.84f);
                float orbitRy = Math.min(h * 0.44f, artRadius * 1.56f);
                labelPaint.setTextSize(dp(8f));
                for (int n = 0; n < nodes; n++) {
                    double a = (Math.PI * 2.0 * n) / nodes + (playing ? phase * 0.22f : 0f);
                    float nx = cx + (float) Math.cos(a) * orbitRx;
                    float ny = cy + (float) Math.sin(a) * orbitRy;
                    float pulse = playing ? (0.55f + 0.45f * (float) Math.sin(phase * 2.6f + n)) : 0.35f;
                    int nc = pickColor(n, phase);

                    beamPaint.setStrokeWidth(dp(1.2f));
                    beamPaint.setColor(Color.argb(Math.round(75 * pulse), Color.red(nc), Color.green(nc), Color.blue(nc)));
                    canvas.drawLine(nx, ny, cx, cy, beamPaint);

                    nodePaint.setColor(Color.argb(Math.round(230 * pulse), Color.red(nc), Color.green(nc), Color.blue(nc)));
                    canvas.drawCircle(nx, ny, dp(3.6f + 1.4f * pulse), nodePaint);
                    labelPaint.setColor(Color.argb(Math.round(180 * pulse), 226, 232, 240));
                    canvas.drawText(chLabels[n], nx, ny - dp(6.5f), labelPaint);
                }
                labelPaint.setTextSize(dp(10.5f));
            }

            if (playing && isAttachedToWindow() && getVisibility() == View.VISIBLE) {
                postInvalidateOnAnimation();
            }
        }

        private void drawDtsxProSpeakerField(Canvas canvas, float cx, float cy, float artRadius,
                                             float w, float h) {
            float rx = Math.min(w * 0.43f, artRadius * 1.92f);
            float ry = Math.min(h * 0.40f, artRadius * 1.68f);
            int orange = Color.parseColor("#F97316");
            int blue = Color.parseColor("#3B82F6");
            int green = Color.parseColor("#22C55E");
            int teal = Color.parseColor("#14B8A6");
            float breathe = playing ? (float) Math.sin(phase * 2.1f) : 0f;

            String[] outer = {"C", "Rc", "R", "Rw", "Rss", "Rs", "Rsr", "Cs", "Lsr", "Ls", "Lss", "Lw", "L", "Lc"};
            String[] height = {"Ch", "Rh", "Rhs", "Rhr", "Chr", "Lhr", "Lhs", "Lh"};
            String[] top = {"Ltf", "Rtf", "Rtr", "Ltr"};
            String[] lfe = {"LFE1", "LFE2"};
            int totalNodes = outer.length + height.length + top.length + lfe.length;
            int activeNode = playing ? ((int) (phase * 1.55f) % totalNodes) : -1;

            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeWidth(dp(1.6f));
            ringPaint.setColor(Color.argb(playing ? 190 : 100,
                    Color.red(orange), Color.green(orange), Color.blue(orange)));
            ovalRect.set(cx - rx, cy - ry, cx + rx, cy + ry);
            canvas.drawOval(ovalRect, ringPaint);
            ringPaint.setStrokeWidth(dp(1.1f));
            ringPaint.setColor(Color.argb(playing ? 165 : 78,
                    Color.red(blue), Color.green(blue), Color.blue(blue)));
            ovalRect.set(cx - rx * 0.62f, cy - ry * 0.62f,
                    cx + rx * 0.62f, cy + ry * 0.62f);
            canvas.drawOval(ovalRect, ringPaint);
            ringPaint.setColor(Color.argb(playing ? 150 : 65,
                    Color.red(green), Color.green(green), Color.blue(green)));
            ovalRect.set(cx - rx * 0.31f, cy - ry * 0.31f,
                    cx + rx * 0.31f, cy + ry * 0.31f);
            canvas.drawOval(ovalRect, ringPaint);

            String activeName = "";
            labelPaint.setTextSize(dp(6.8f));
            for (int i = 0; i < outer.length; i++) {
                double a = -Math.PI * 0.5 + Math.PI * 2.0 * i / outer.length;
                float nx = cx + (float) Math.cos(a) * rx;
                float ny = cy + (float) Math.sin(a) * ry;
                float pulse = playing ? 0.58f + 0.42f * (float) Math.sin(phase * 2.5f + i * 0.6f) : 0.42f;
                boolean active = activeNode == i;
                if (active) activeName = outer[i];
                beamPaint.setStrokeWidth(dp(active ? 1.4f : 0.9f));
                beamPaint.setColor(Color.argb(active ? 245 : Math.round(95 + 85 * pulse),
                        Color.red(orange), Color.green(orange), Color.blue(orange)));
                canvas.drawLine(cx, cy, nx, ny, beamPaint);
                if (active) {
                    nodePaint.setColor(Color.argb(110, 255, 255, 255));
                    canvas.drawCircle(nx, ny, dp(7.5f + Math.max(0f, breathe) * 2f), nodePaint);
                }
                nodePaint.setColor(active ? Color.WHITE
                        : Color.argb(220, Color.red(orange), Color.green(orange), Color.blue(orange)));
                canvas.drawCircle(nx, ny, dp((active ? 4.4f : 3.0f) + Math.max(0f, breathe) * 1.1f), nodePaint);
                labelPaint.setColor(active ? Color.WHITE : Color.argb(230, 255, 247, 237));
                canvas.drawText(outer[i], nx, ny - dp(5.5f), labelPaint);
            }

            labelPaint.setTextSize(dp(6.5f));
            for (int i = 0; i < height.length; i++) {
                double a = -Math.PI * 0.5 + Math.PI * 2.0 * i / height.length;
                float nx = cx + (float) Math.cos(a) * rx * 0.62f;
                float ny = cy + (float) Math.sin(a) * ry * 0.62f;
                int idx = outer.length + i;
                boolean active = activeNode == idx;
                if (active) activeName = height[i];
                beamPaint.setStrokeWidth(dp(active ? 1.3f : 0.85f));
                beamPaint.setColor(Color.argb(active ? 250 : 155,
                        Color.red(blue), Color.green(blue), Color.blue(blue)));
                canvas.drawLine(cx, cy, nx, ny, beamPaint);
                if (active) {
                    nodePaint.setColor(Color.argb(105, 255, 255, 255));
                    canvas.drawCircle(nx, ny, dp(6.8f), nodePaint);
                }
                nodePaint.setColor(active ? Color.WHITE
                        : Color.argb(235, Color.red(blue), Color.green(blue), Color.blue(blue)));
                canvas.drawCircle(nx, ny, dp(active ? 4.2f : 2.9f), nodePaint);
                labelPaint.setColor(active ? Color.WHITE : Color.parseColor("#BFDBFE"));
                canvas.drawText(height[i], nx, ny - dp(5f), labelPaint);
            }

            for (int i = 0; i < top.length; i++) {
                double a = -Math.PI * 0.75 + Math.PI * 0.5 * i;
                float nx = cx + (float) Math.cos(a) * rx * 0.31f;
                float ny = cy + (float) Math.sin(a) * ry * 0.31f;
                int idx = outer.length + height.length + i;
                boolean active = activeNode == idx;
                if (active) activeName = top[i];
                if (active) {
                    nodePaint.setColor(Color.argb(110, 255, 255, 255));
                    canvas.drawCircle(nx, ny, dp(6.5f), nodePaint);
                }
                nodePaint.setColor(active ? Color.WHITE
                        : Color.argb(235, Color.red(green), Color.green(green), Color.blue(green)));
                canvas.drawCircle(nx, ny, dp(active ? 4.0f : 2.8f), nodePaint);
                labelPaint.setColor(active ? Color.WHITE : Color.parseColor("#BBF7D0"));
                canvas.drawText(top[i], nx, ny - dp(4.5f), labelPaint);
            }

            for (int i = 0; i < lfe.length; i++) {
                float nx = cx + (i == 0 ? -rx * 0.96f : rx * 0.96f);
                float ny = cy - ry * 0.86f;
                int idx = outer.length + height.length + top.length + i;
                boolean active = activeNode == idx;
                if (active) activeName = lfe[i];
                nodePaint.setColor(active ? Color.WHITE : teal);
                canvas.drawCircle(nx, ny, dp(active ? 5.2f : 3.8f + Math.max(0f, breathe) * 1.2f), nodePaint);
                labelPaint.setColor(active ? Color.WHITE : Color.parseColor("#99F6E4"));
                canvas.drawText(lfe[i], nx, ny - dp(6f), labelPaint);
            }

            nodePaint.setColor(Color.argb(235, Color.red(green), Color.green(green), Color.blue(green)));
            canvas.drawCircle(cx, cy, dp(8.5f + Math.max(0f, breathe) * 1.8f), nodePaint);
            labelPaint.setTextSize(dp(6.5f));
            labelPaint.setColor(Color.rgb(4, 25, 20));
            canvas.drawText("0h", cx, cy + dp(2.4f), labelPaint);
            labelPaint.setTextSize(dp(8f));
            labelPaint.setColor(Color.WHITE);
            String activeText = playing
                    ? "VIRTUAL • " + activeName
                    : "PAUSED • VIRTUAL STAGE";
            canvas.drawText(activeText, cx, cy + ry + dp(14f), labelPaint);
            labelPaint.setTextSize(dp(10.5f));
        }
    }

    /**
     * Music Progress SeekBar with live Up & Down animated virtual waveform bars
     * across the played portion up to the current playback position.
     */
    private static final class MusicWaveSeekBarView extends View {
        interface SeekCb {
            void onSeekPreview(int posMs);
            void onSeekCommit(int posMs);
            void onSeekCancel();
        }

        private static final int BAR_COUNT = 46;
        private final SeekCb cb;
        private final float density;

        private int durationMs = 0;
        private int positionMs = 0;
        private float fraction = 0f;
        private int dragStartPositionMs = 0;
        private boolean playing = false;
        private boolean dragging = false;
        private int timelineStyle = 0;
        private float phase = 0f;
        private int lastW = -1;

        private final Paint playedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint unplayedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbHaloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint waveLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint virtualGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint virtualCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint virtualTrailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path wavePath = new Path();
        private final RectF barRect = new RectF();

        MusicWaveSeekBarView(Context ctx, SeekCb cb) {
            super(ctx);
            this.cb = cb;
            this.density = ctx.getResources().getDisplayMetrics().density;
            unplayedPaint.setColor(Color.argb(72, 203, 213, 225));
            thumbHaloPaint.setColor(Color.argb(95, 34, 211, 238));
            thumbPaint.setColor(Color.WHITE);
            waveLinePaint.setStyle(Paint.Style.STROKE);
            waveLinePaint.setStrokeCap(Paint.Cap.ROUND);
            virtualGlowPaint.setStyle(Paint.Style.FILL);
            virtualCorePaint.setStyle(Paint.Style.FILL);
            virtualTrailPaint.setStyle(Paint.Style.STROKE);
            virtualTrailPaint.setStrokeCap(Paint.Cap.ROUND);
        }

        private float dp(float v) { return v * density; }

        void setTimelineStyle(int st) {
            if (this.timelineStyle != st) {
                this.timelineStyle = st;
                invalidate();
            }
        }

        void setProgress(int posMs, int durMs) {
            if (dragging) return;
            this.durationMs = Math.max(0, durMs);
            this.positionMs = Math.max(0, Math.min(this.durationMs, posMs));
            this.fraction = this.durationMs > 0 ? (this.positionMs / (float) this.durationMs) : 0f;
            invalidate();
        }

        void setPlaying(boolean isPlaying) {
            boolean was = this.playing;
            this.playing = isPlaying;
            if (isPlaying && !was) {
                postInvalidateOnAnimation();
            } else {
                invalidate();
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int w = getWidth();
            if (w <= 0 || durationMs <= 0) return true;
            float padH = dp(6f);
            float trackW = Math.max(1f, w - padH * 2f);
            float f = Math.max(0f, Math.min(1f, (event.getX() - padH) / trackW));
            int targetMs = Math.round(f * durationMs);

            int act = event.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                dragging = true;
                dragStartPositionMs = positionMs;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                fraction = f;
                positionMs = targetMs;
                if (cb != null) cb.onSeekPreview(targetMs);
                invalidate();
            } else if (act == MotionEvent.ACTION_MOVE) {
                fraction = f;
                positionMs = targetMs;
                if (cb != null) cb.onSeekPreview(targetMs);
                invalidate();
            } else if (act == MotionEvent.ACTION_UP) {
                dragging = false;
                fraction = f;
                positionMs = targetMs;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                if (cb != null) cb.onSeekCommit(targetMs);
                invalidate();
            } else if (act == MotionEvent.ACTION_CANCEL) {
                dragging = false;
                positionMs = dragStartPositionMs;
                fraction = durationMs > 0 ? positionMs / (float) durationMs : 0f;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                if (cb != null) cb.onSeekCancel();
                invalidate();
            }
            return true;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;

            if (playing) {
                phase = (phase + 0.085f) % 628.318f;
            }

            float padH = dp(6f);
            float trackW = Math.max(1f, w - padH * 2f);
            float cy = h * 0.5f;
            float maxHalfH = h * 0.42f;
            float minHalfH = dp(2.2f);

            int iw = (int) w;
            if (lastW != iw) {
                lastW = iw;
                playedPaint.setShader(new LinearGradient(
                        padH, 0f, padH + trackW, 0f,
                        new int[]{
                                Color.parseColor("#22D3EE"),
                                Color.parseColor("#818CF8"),
                                Color.parseColor("#EC4899")
                        },
                        null, Shader.TileMode.CLAMP));
            }

            if (timelineStyle == 6) {
                // Hero Capsule: thick 6dp smooth track, crisp white played fill, tall pill thumb, right end dot
                float barH = dp(6f);
                float endX = padH + fraction * trackW;
                barRect.set(padH, cy - barH * 0.5f, padH + trackW, cy + barH * 0.5f);
                unplayedPaint.setColor(Color.argb(48, 255, 255, 255));
                canvas.drawRoundRect(barRect, barH * 0.5f, barH * 0.5f, unplayedPaint);
                if (endX > padH + 1f) {
                    thumbPaint.setColor(Color.WHITE);
                    barRect.set(padH, cy - barH * 0.5f, endX, cy + barH * 0.5f);
                    canvas.drawRoundRect(barRect, barH * 0.5f, barH * 0.5f, thumbPaint);
                }
                // Subtle dot near end of track when thumb isn't covering it
                if (fraction < 0.94f) {
                    thumbHaloPaint.setColor(Color.argb(120, 255, 255, 255));
                    canvas.drawCircle(padH + trackW - dp(3f), cy, dp(1.8f), thumbHaloPaint);
                }
            } else if (timelineStyle == 1) {
                // Squiggly continuous sine wave
                float splitX = padH + fraction * trackW;
                waveLinePaint.setStrokeWidth(dp(2.6f));
                waveLinePaint.setShader(playedPaint.getShader());
                wavePath.reset();
                for (float x = padH; x <= splitX; x += dp(2.5f)) {
                    float y = cy + (float) Math.sin((x - padH) * 0.14f - phase * 2.4f) * dp(playing ? 4.8f : 2.6f);
                    if (x == padH) wavePath.moveTo(x, y);
                    else wavePath.lineTo(x, y);
                }
                canvas.drawPath(wavePath, waveLinePaint);
                waveLinePaint.setShader(null);
                waveLinePaint.setColor(Color.argb(80, 203, 213, 225));
                canvas.drawLine(splitX, cy, padH + trackW, cy, waveLinePaint);
            } else if (timelineStyle == 2 || timelineStyle == 3 || timelineStyle == 5) {
                // Slim (2), Precision Ring (3), or Laser Filament (5)
                float lineH = dp(timelineStyle == 2 ? 4f : (timelineStyle == 3 ? 2.5f : 3f));
                barRect.set(padH, cy - lineH * 0.5f, padH + trackW, cy + lineH * 0.5f);
                canvas.drawRoundRect(barRect, lineH, lineH, unplayedPaint);
                float endX = padH + fraction * trackW;
                if (timelineStyle == 5) {
                    canvas.drawCircle(endX, cy, dp(11f), thumbHaloPaint);
                }
                barRect.set(padH, cy - lineH * 0.5f, endX, cy + lineH * 0.5f);
                canvas.drawRoundRect(barRect, lineH, lineH, playedPaint);
            } else if (timelineStyle == 4) {
                // Segmented stepped blocks
                int segs = 14;
                float segGap = dp(4f);
                float segW = Math.max(dp(4f), (trackW - segGap * (segs - 1)) / segs);
                float segH = dp(5f);
                for (int s = 0; s < segs; s++) {
                    float sx = padH + s * (segW + segGap);
                    boolean on = ((s + 0.5f) / segs) <= fraction;
                    barRect.set(sx, cy - segH * 0.5f, sx + segW, cy + segH * 0.5f);
                    canvas.drawRoundRect(barRect, dp(2f), dp(2f), on ? playedPaint : unplayedPaint);
                }
            } else {
                // Default 0: Animated Up & Down Wavy Bars
                float slotW = trackW / BAR_COUNT;
                float barW = Math.max(dp(2.2f), slotW * 0.56f);
                float radius = barW * 0.5f;

                for (int i = 0; i < BAR_COUNT; i++) {
                    float barFrac = (i + 0.5f) / BAR_COUNT;
                    float cxBar = padH + barFrac * trackW;
                    boolean played = (barFrac <= fraction);

                    float env = 0.28f + 0.34f * Math.abs((float) Math.sin(i * 0.65f))
                            + 0.20f * Math.abs((float) Math.cos(i * 1.18f));

                    float amp;
                    if (played) {
                        if (playing) {
                            float osc = 0.5f + 0.5f * (float) (Math.sin(phase * 3.6f + i * 0.55f)
                                    * Math.cos(phase * 1.9f - i * 0.34f));
                            amp = Math.max(0.22f, Math.min(1f, env * 0.55f + osc * 0.65f));
                        } else {
                            amp = Math.max(0.24f, Math.min(0.85f, env));
                        }
                    } else {
                        amp = 0.16f + 0.26f * env;
                    }

                    float halfH = Math.max(minHalfH, maxHalfH * amp);
                    barRect.set(cxBar - barW * 0.5f, cy - halfH, cxBar + barW * 0.5f, cy + halfH);
                    canvas.drawRoundRect(barRect, radius, radius, played ? playedPaint : unplayedPaint);
                }
            }

            float thumbX = padH + fraction * trackW;
            if (timelineStyle == 6) {
                float pillW = dp(4.5f);
                float pillH = dp(dragging ? 25f : 21f);
                barRect.set(thumbX - pillW * 0.5f, cy - pillH * 0.5f,
                        thumbX + pillW * 0.5f, cy + pillH * 0.5f);
                thumbPaint.setColor(Color.WHITE);
                canvas.drawRoundRect(barRect, pillW * 0.5f, pillW * 0.5f, thumbPaint);
            } else if (timelineStyle == 3) {
                waveLinePaint.setShader(null);
                waveLinePaint.setStrokeWidth(dp(2.2f));
                waveLinePaint.setColor(Color.WHITE);
                canvas.drawCircle(thumbX, cy, dp(6.5f), waveLinePaint);
            } else {
                canvas.drawCircle(thumbX, cy, dp(8.5f), thumbHaloPaint);
                canvas.drawCircle(thumbX, cy, dp(4.8f), thumbPaint);
            }

            if (playing && isAttachedToWindow() && getVisibility() == View.VISIBLE) {
                postInvalidateOnAnimation();
            }
            if (timelineStyle != 6) {
                drawVirtualPlayhead(canvas, padH + fraction * trackW, cy);
            }
        }

        private void drawVirtualPlayhead(Canvas canvas, float x, float y) {
            float pulse = playing ? 0.5f + 0.5f * (float) Math.sin(phase * 1.8f) : 0.18f;
            float glowRadius = dp(4f + pulse * 2.4f);
            virtualGlowPaint.setColor(Color.argb(Math.round(32 + pulse * 42), 34, 211, 238));
            canvas.drawCircle(x, y, glowRadius * 2.2f, virtualGlowPaint);
            virtualCorePaint.setColor(Color.argb(Math.round(145 + pulse * 95), 125, 225, 255));
            canvas.drawCircle(x, y, dp(1.5f + pulse * 0.8f), virtualCorePaint);
            if (playing) {
                float tail = dp(7f + pulse * 5f);
                virtualTrailPaint.setStrokeWidth(dp(1f));
                virtualTrailPaint.setColor(Color.argb(Math.round(24 + pulse * 30), 186, 230, 253));
                canvas.drawLine(Math.max(dp(6f), x - tail), y, x, y, virtualTrailPaint);
            }
        }
    }

    /** Glossy custom vector drawable for crisp flagship video player icons. */
    private static final class PlayerGlyphDrawable extends Drawable {
        private final int type;
        private final int sizePx;
        private final float d;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rf = new RectF();

        PlayerGlyphDrawable(Context ctx, int type, int sizeDp, int color) {
            this.type = type;
            this.d = ctx.getResources().getDisplayMetrics().density;
            this.sizePx = Math.round(sizeDp * d);
            paint.setColor(color);
            paint.setStyle(Paint.Style.FILL);
            stroke.setColor(color);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeJoin(Paint.Join.ROUND);
            stroke.setStrokeWidth(Math.max(1.8f, sizeDp * d * 0.11f));
        }

        @Override public int getIntrinsicWidth() { return sizePx; }
        @Override public int getIntrinsicHeight() { return sizePx; }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); stroke.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) {
            paint.setColorFilter(cf);
            stroke.setColorFilter(cf);
        }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }

        @Override
        public void draw(Canvas canvas) {
            int w = getBounds().width() > 0 ? getBounds().width() : sizePx;
            int h = getBounds().height() > 0 ? getBounds().height() : sizePx;
            float cx = w * 0.5f, cy = h * 0.5f;
            float u = Math.min(w, h) * 0.42f;

            switch (type) {
                case GLYPH_BACK:
                    path.reset();
                    path.moveTo(cx + u * 0.25f, cy - u * 0.72f);
                    path.lineTo(cx - u * 0.48f, cy);
                    path.lineTo(cx + u * 0.25f, cy + u * 0.72f);
                    canvas.drawPath(path, stroke);
                    canvas.drawLine(cx - u * 0.42f, cy, cx + u * 0.72f, cy, stroke);
                    break;
                case GLYPH_PIP:
                    rf.set(cx - u * 0.85f, cy - u * 0.65f, cx + u * 0.85f, cy + u * 0.65f);
                    canvas.drawRoundRect(rf, u * 0.22f, u * 0.22f, stroke);
                    rf.set(cx + u * 0.02f, cy + u * 0.02f, cx + u * 0.66f, cy + u * 0.48f);
                    canvas.drawRoundRect(rf, u * 0.12f, u * 0.12f, paint);
                    break;
                case GLYPH_STAR_OUTLINE:
                case GLYPH_STAR_FILLED:
                    path.reset();
                    for (int i = 0; i < 10; i++) {
                        double a = Math.toRadians(-90 + i * 36);
                        float r = (i % 2 == 0) ? u * 0.88f : u * 0.38f;
                        float px = cx + (float) Math.cos(a) * r;
                        float py = cy + (float) Math.sin(a) * r;
                        if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
                    }
                    path.close();
                    canvas.drawPath(path, type == GLYPH_STAR_FILLED ? paint : stroke);
                    break;
                case GLYPH_SLEEP:
                    rf.set(cx - u * 0.78f, cy - u * 0.78f, cx + u * 0.78f, cy + u * 0.78f);
                    canvas.drawArc(rf, 45f, 220f, false, stroke);
                    canvas.drawCircle(cx + u * 0.42f, cy - u * 0.42f, u * 0.14f, paint);
                    break;
                case GLYPH_QUEUE:
                    for (int k = -1; k <= 1; k++) {
                        float yy = cy + k * u * 0.48f;
                        canvas.drawLine(cx - u * 0.72f, yy, cx + (k == 1 ? u * 0.32f : u * 0.72f), yy, stroke);
                    }
                    break;
                case GLYPH_MORE:
                    float dr = Math.max(2f, u * 0.17f);
                    canvas.drawCircle(cx, cy - u * 0.56f, dr, paint);
                    canvas.drawCircle(cx, cy, dr, paint);
                    canvas.drawCircle(cx, cy + u * 0.56f, dr, paint);
                    break;
                case GLYPH_PREV:
                    canvas.drawLine(cx - u * 0.55f, cy - u * 0.55f, cx - u * 0.55f, cy + u * 0.55f, stroke);
                    path.reset();
                    path.moveTo(cx + u * 0.55f, cy - u * 0.58f);
                    path.lineTo(cx - u * 0.25f, cy);
                    path.lineTo(cx + u * 0.55f, cy + u * 0.58f);
                    path.close();
                    canvas.drawPath(path, paint);
                    break;
                case GLYPH_NEXT:
                    canvas.drawLine(cx + u * 0.55f, cy - u * 0.55f, cx + u * 0.55f, cy + u * 0.55f, stroke);
                    path.reset();
                    path.moveTo(cx - u * 0.55f, cy - u * 0.58f);
                    path.lineTo(cx + u * 0.25f, cy);
                    path.lineTo(cx - u * 0.55f, cy + u * 0.58f);
                    path.close();
                    canvas.drawPath(path, paint);
                    break;
                case GLYPH_REW10:
                    rf.set(cx - u * 0.72f, cy - u * 0.72f, cx + u * 0.72f, cy + u * 0.72f);
                    canvas.drawArc(rf, -50f, 250f, false, stroke);
                    path.reset();
                    path.moveTo(cx - u * 0.22f, cy - u * 0.92f);
                    path.lineTo(cx - u * 0.62f, cy - u * 0.52f);
                    path.lineTo(cx - u * 0.14f, cy - u * 0.38f);
                    path.close();
                    canvas.drawPath(path, paint);
                    break;
                case GLYPH_FWD10:
                    rf.set(cx - u * 0.72f, cy - u * 0.72f, cx + u * 0.72f, cy + u * 0.72f);
                    canvas.drawArc(rf, 230f, -250f, false, stroke);
                    path.reset();
                    path.moveTo(cx + u * 0.22f, cy - u * 0.92f);
                    path.lineTo(cx + u * 0.62f, cy - u * 0.52f);
                    path.lineTo(cx + u * 0.14f, cy - u * 0.38f);
                    path.close();
                    canvas.drawPath(path, paint);
                    break;
                case GLYPH_PLAY:
                    path.reset();
                    path.moveTo(cx - u * 0.42f, cy - u * 0.68f);
                    path.lineTo(cx + u * 0.68f, cy);
                    path.lineTo(cx - u * 0.42f, cy + u * 0.68f);
                    path.close();
                    canvas.drawPath(path, paint);
                    break;
                case GLYPH_PAUSE:
                    rf.set(cx - u * 0.52f, cy - u * 0.62f, cx - u * 0.14f, cy + u * 0.62f);
                    canvas.drawRoundRect(rf, u * 0.14f, u * 0.14f, paint);
                    rf.set(cx + u * 0.14f, cy - u * 0.62f, cx + u * 0.52f, cy + u * 0.62f);
                    canvas.drawRoundRect(rf, u * 0.14f, u * 0.14f, paint);
                    break;
                case GLYPH_LOCK:
                    rf.set(cx - u * 0.42f, cy - u * 0.85f, cx + u * 0.42f, cy - u * 0.05f);
                    canvas.drawArc(rf, 180f, 180f, false, stroke);
                    rf.set(cx - u * 0.64f, cy - u * 0.20f, cx + u * 0.64f, cy + u * 0.75f);
                    canvas.drawRoundRect(rf, u * 0.20f, u * 0.20f, stroke);
                    canvas.drawCircle(cx, cy + u * 0.28f, u * 0.13f, paint);
                    break;
                case GLYPH_ROTATE:
                    rf.set(cx - u * 0.76f, cy - u * 0.76f, cx + u * 0.76f, cy + u * 0.76f);
                    canvas.drawArc(rf, -40f, 250f, false, stroke);
                    path.reset();
                    path.moveTo(cx + u * 0.78f, cy - u * 0.78f);
                    path.lineTo(cx + u * 0.78f, cy - u * 0.25f);
                    path.lineTo(cx + u * 0.25f, cy - u * 0.35f);
                    path.close();
                    canvas.drawPath(path, paint);
                    break;
                case GLYPH_AUDIO:
                    float[] heights = {0.42f, 0.86f, 0.56f, 0.92f, 0.38f};
                    for (int k = 0; k < 5; k++) {
                        float bx = cx + (k - 2) * u * 0.36f;
                        float hh = u * heights[k];
                        canvas.drawLine(bx, cy - hh * 0.7f, bx, cy + hh * 0.7f, stroke);
                    }
                    break;
                case GLYPH_SUB:
                    rf.set(cx - u * 0.85f, cy - u * 0.58f, cx + u * 0.85f, cy + u * 0.58f);
                    canvas.drawRoundRect(rf, u * 0.22f, u * 0.22f, stroke);
                    canvas.drawLine(cx - u * 0.45f, cy + u * 0.12f, cx + u * 0.10f, cy + u * 0.12f, stroke);
                    canvas.drawLine(cx + u * 0.30f, cy + u * 0.12f, cx + u * 0.50f, cy + u * 0.12f, stroke);
                    break;
                case GLYPH_SPEED:
                    rf.set(cx - u * 0.82f, cy - u * 0.55f, cx + u * 0.82f, cy + u * 0.95f);
                    canvas.drawArc(rf, 190f, 160f, false, stroke);
                    canvas.drawLine(cx, cy + u * 0.28f, cx + u * 0.46f, cy - u * 0.26f, stroke);
                    canvas.drawCircle(cx, cy + u * 0.28f, u * 0.14f, paint);
                    break;
                case GLYPH_ENHANCE:
                    path.reset();
                    path.moveTo(cx, cy - u * 0.86f);
                    path.quadTo(cx, cy, cx + u * 0.86f, cy);
                    path.quadTo(cx, cy, cx, cy + u * 0.86f);
                    path.quadTo(cx, cy, cx - u * 0.86f, cy);
                    path.quadTo(cx, cy, cx, cy - u * 0.86f);
                    path.close();
                    canvas.drawPath(path, paint);
                    break;
                case GLYPH_HEART:
                case GLYPH_HEART_FILLED:
                    path.reset();
                    path.moveTo(cx, cy + u * 0.72f);
                    path.cubicTo(cx - u * 1.05f, cy + u * 0.12f,
                            cx - u * 0.95f, cy - u * 0.82f,
                            cx, cy - u * 0.28f);
                    path.cubicTo(cx + u * 0.95f, cy - u * 0.82f,
                            cx + u * 1.05f, cy + u * 0.12f,
                            cx, cy + u * 0.72f);
                    path.close();
                    canvas.drawPath(path, type == GLYPH_HEART_FILLED ? paint : stroke);
                    break;
                case GLYPH_QUOTES:
                    float qR = u * 0.24f;
                    canvas.drawCircle(cx - u * 0.36f, cy - u * 0.18f, qR, paint);
                    rf.set(cx - u * 0.60f, cy - u * 0.42f, cx - u * 0.12f, cy + u * 0.52f);
                    canvas.drawArc(rf, -10f, 110f, false, stroke);
                    canvas.drawCircle(cx + u * 0.36f, cy - u * 0.18f, qR, paint);
                    rf.set(cx + u * 0.12f, cy - u * 0.42f, cx + u * 0.60f, cy + u * 0.52f);
                    canvas.drawArc(rf, -10f, 110f, false, stroke);
                    break;
                case GLYPH_EQ_SLIDERS:
                    float[] sy = {cy - u * 0.52f, cy, cy + u * 0.52f};
                    float[] kx = {cx + u * 0.32f, cx - u * 0.34f, cx + u * 0.18f};
                    for (int k = 0; k < 3; k++) {
                        canvas.drawLine(cx - u * 0.78f, sy[k], cx + u * 0.78f, sy[k], stroke);
                        canvas.drawCircle(kx[k], sy[k], u * 0.21f, paint);
                    }
                    break;
                case GLYPH_SHUFFLE:
                    path.reset();
                    path.moveTo(cx - u * 0.75f, cy + u * 0.44f);
                    path.cubicTo(cx - u * 0.1f, cy + u * 0.44f, cx + u * 0.1f, cy - u * 0.44f, cx + u * 0.72f, cy - u * 0.44f);
                    canvas.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(cx - u * 0.75f, cy - u * 0.44f);
                    path.cubicTo(cx - u * 0.1f, cy - u * 0.44f, cx + u * 0.1f, cy + u * 0.44f, cx + u * 0.72f, cy + u * 0.44f);
                    canvas.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(cx + u * 0.46f, cy - u * 0.68f);
                    path.lineTo(cx + u * 0.80f, cy - u * 0.44f);
                    path.lineTo(cx + u * 0.46f, cy - u * 0.20f);
                    canvas.drawPath(path, stroke);
                    path.reset();
                    path.moveTo(cx + u * 0.46f, cy + u * 0.20f);
                    path.lineTo(cx + u * 0.80f, cy + u * 0.44f);
                    path.lineTo(cx + u * 0.46f, cy + u * 0.68f);
                    canvas.drawPath(path, stroke);
                    break;
                case GLYPH_REPEAT:
                case GLYPH_REPEAT_ONE:
                    rf.set(cx - u * 0.72f, cy - u * 0.48f, cx + u * 0.72f, cy + u * 0.48f);
                    canvas.drawRoundRect(rf, u * 0.34f, u * 0.34f, stroke);
                    path.reset();
                    path.moveTo(cx + u * 0.16f, cy - u * 0.72f);
                    path.lineTo(cx + u * 0.48f, cy - u * 0.48f);
                    path.lineTo(cx + u * 0.16f, cy - u * 0.24f);
                    canvas.drawPath(path, stroke);
                    if (type == GLYPH_REPEAT_ONE) {
                        canvas.drawLine(cx, cy - u * 0.22f, cx, cy + u * 0.22f, stroke);
                    }
                    break;
                case GLYPH_CAST:
                    rf.set(cx - u * 0.84f, cy - u * 0.62f, cx + u * 0.84f, cy + u * 0.62f);
                    canvas.drawRoundRect(rf, u * 0.16f, u * 0.16f, stroke);
                    canvas.drawCircle(cx - u * 0.60f, cy + u * 0.42f, u * 0.10f, paint);
                    rf.set(cx - u * 0.92f, cy + u * 0.10f, cx - u * 0.28f, cy + u * 0.74f);
                    canvas.drawArc(rf, -90f, 90f, false, stroke);
                    rf.set(cx - u * 1.15f, cy - u * 0.12f, cx - u * 0.05f, cy + u * 0.96f);
                    canvas.drawArc(rf, -90f, 90f, false, stroke);
                    break;
            }
        }
    }
}
