package com.buddyapps.iplay;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

/**
 * Polished AMOLED UI for Issue #65:
 * - Long-Press Cover Art Floating Quick Actions menu
 * - Edit Song & Tags Studio dialog with live square cover art preview
 * - Interactive 1:1 Square Cover Cropper (drag, pinch/slider zoom, rotate 90°, rule-of-thirds)
 * - Draft state with Save/Cancel guards & live unsaved indicator
 */
public final class EditTagsDialogHelper {

    public static volatile EditSession sActiveSession = null;

    public static EditSession getActiveSession() {
        EditSession s = sActiveSession;
        return (s != null && s.isShowing()) ? s : null;
    }

    public interface HostCallbacks {
        void onPickCoverImage();
        void onReloadMetadata(Uri uri);
        void onOpenVisualizerStudio();
        void onTagsSaved(Uri uri, String title, String artist, String album, Bitmap newCover, boolean coverCleared, AudioTagEditor.SaveResult result);
    }

    public static final class EditSession {
        private final Activity activity;
        private final Uri uri;
        private final HostCallbacks callbacks;
        private final Handler main = new Handler(Looper.getMainLooper());

        private Dialog dialog;
        private ImageView previewIv;
        private LinearLayout emptyPlaceholder;
        private TextView coverBadgeTv;
        private TextView unsavedBadgeTv;
        private TextView modeHintTv;
        private EditText titleEt, artistEt, albumEt;
        private TextView saveBtn, cancelBtn;
        private TextView cropBtn, exportBtn, deleteBtn;

        private String origTitle = "", origArtist = "", origAlbum = "";
        private Bitmap origCoverBmp = null;
        private Bitmap draftCoverBmp = null;
        private boolean coverChanged = false;
        private boolean coverCleared = false;
        private boolean saving = false;
        private boolean launchPickerImmediately = false;
        private String formatLabel = "AUDIO";
        private boolean mp3Writable = false;

        EditSession(Activity activity, Uri uri, String curTitle, String curArtist, Bitmap curBmp,
                    boolean launchPickerImmediately, HostCallbacks callbacks) {
            this.activity = activity;
            this.uri = uri;
            this.origTitle = curTitle != null ? curTitle : "";
            this.origArtist = curArtist != null ? curArtist : "";
            this.origCoverBmp = (curBmp != null && !curBmp.isRecycled()) ? curBmp : null;
            this.draftCoverBmp = this.origCoverBmp;
            this.launchPickerImmediately = launchPickerImmediately;
            this.callbacks = callbacks;
        }

        public void show() {
            if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

            dialog = new Dialog(activity);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            dialog.setCancelable(true);

            ScrollView scroll = new ScrollView(activity);
            scroll.setFillViewport(false);
            scroll.setVerticalScrollBarEnabled(false);

            LinearLayout card = new LinearLayout(activity);
            card.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable cardBg = new GradientDrawable();
            cardBg.setColor(Color.parseColor("#0D1017"));
            cardBg.setCornerRadius(UiHelper.dp(activity, 24));
            cardBg.setStroke(UiHelper.dp(activity, 1), Color.argb(46, 255, 255, 255));
            card.setBackground(cardBg);
            int pad = UiHelper.dp(activity, 18);
            card.setPadding(pad, UiHelper.dp(activity, 16), pad, UiHelper.dp(activity, 16));

            // Header Row
            LinearLayout hdr = new LinearLayout(activity);
            hdr.setOrientation(LinearLayout.HORIZONTAL);
            hdr.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout titleCol = new LinearLayout(activity);
            titleCol.setOrientation(LinearLayout.VERTICAL);
            titleCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView heading = new TextView(activity);
            heading.setText("Edit Song & Tags");
            heading.setTextColor(Color.WHITE);
            heading.setTextSize(18f);
            heading.setTypeface(null, Typeface.BOLD);
            titleCol.addView(heading);

            modeHintTv = new TextView(activity);
            modeHintTv.setText("Reading track metadata…");
            modeHintTv.setTextColor(Color.parseColor("#9AA3B5"));
            modeHintTv.setTextSize(11.5f);
            titleCol.addView(modeHintTv);
            hdr.addView(titleCol);

            unsavedBadgeTv = new TextView(activity);
            unsavedBadgeTv.setText("● Unsaved");
            unsavedBadgeTv.setTextColor(Color.parseColor("#FFB547"));
            unsavedBadgeTv.setTextSize(11f);
            unsavedBadgeTv.setTypeface(null, Typeface.BOLD);
            unsavedBadgeTv.setPadding(UiHelper.dp(activity, 9), UiHelper.dp(activity, 4),
                    UiHelper.dp(activity, 9), UiHelper.dp(activity, 4));
            GradientDrawable ubBg = new GradientDrawable();
            ubBg.setColor(Color.argb(38, 255, 181, 71));
            ubBg.setCornerRadius(UiHelper.dp(activity, 10));
            ubBg.setStroke(UiHelper.dp(activity, 1), Color.argb(90, 255, 181, 71));
            unsavedBadgeTv.setBackground(ubBg);
            unsavedBadgeTv.setVisibility(View.GONE);
            hdr.addView(unsavedBadgeTv);
            card.addView(hdr);

            // Live Square Cover Art Preview Stage
            FrameLayout stage = new FrameLayout(activity);
            LinearLayout.LayoutParams stageLp = new LinearLayout.LayoutParams(
                    UiHelper.dp(activity, 196), UiHelper.dp(activity, 196));
            stageLp.gravity = Gravity.CENTER_HORIZONTAL;
            stageLp.topMargin = UiHelper.dp(activity, 14);
            stage.setLayoutParams(stageLp);
            GradientDrawable stageBg = new GradientDrawable();
            stageBg.setColor(Color.parseColor("#161B26"));
            stageBg.setCornerRadius(UiHelper.dp(activity, 18));
            stageBg.setStroke(UiHelper.dp(activity, 1), Color.argb(55, 255, 255, 255));
            stage.setBackground(stageBg);
            stage.setClipToOutline(true);
            stage.setElevation(UiHelper.dp(activity, 8));

            emptyPlaceholder = new LinearLayout(activity);
            emptyPlaceholder.setOrientation(LinearLayout.VERTICAL);
            emptyPlaceholder.setGravity(Gravity.CENTER);
            TextView epIcon = new TextView(activity);
            epIcon.setText("♪");
            epIcon.setTextColor(Color.parseColor("#6B7487"));
            epIcon.setTextSize(42f);
            epIcon.setGravity(Gravity.CENTER);
            emptyPlaceholder.addView(epIcon);
            TextView epTxt = new TextView(activity);
            epTxt.setText("No Cover Art");
            epTxt.setTextColor(Color.parseColor("#7D879B"));
            epTxt.setTextSize(12f);
            epTxt.setGravity(Gravity.CENTER);
            emptyPlaceholder.addView(epTxt);
            stage.addView(emptyPlaceholder, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            previewIv = new ImageView(activity);
            previewIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            stage.addView(previewIv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            previewIv.setOnClickListener(v -> {
                if (draftCoverBmp != null && !draftCoverBmp.isRecycled() && !coverCleared) {
                    openCropDialog();
                } else {
                    if (callbacks != null) callbacks.onPickCoverImage();
                }
            });

            coverBadgeTv = new TextView(activity);
            coverBadgeTv.setTextColor(Color.WHITE);
            coverBadgeTv.setTextSize(10f);
            coverBadgeTv.setTypeface(null, Typeface.BOLD);
            coverBadgeTv.setPadding(UiHelper.dp(activity, 8), UiHelper.dp(activity, 3),
                    UiHelper.dp(activity, 8), UiHelper.dp(activity, 3));
            GradientDrawable cbBg = new GradientDrawable();
            cbBg.setColor(Color.argb(175, 10, 12, 18));
            cbBg.setCornerRadius(UiHelper.dp(activity, 8));
            cbBg.setStroke(1, Color.argb(60, 255, 255, 255));
            coverBadgeTv.setBackground(cbBg);
            FrameLayout.LayoutParams cbLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            cbLp.bottomMargin = UiHelper.dp(activity, 8);
            stage.addView(coverBadgeTv, cbLp);
            card.addView(stage);

            // Cover Action Pills: Change | Crop | Export | Delete
            LinearLayout actRow = new LinearLayout(activity);
            actRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams arLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            arLp.topMargin = UiHelper.dp(activity, 12);
            actRow.setLayoutParams(arLp);

            TextView changeBtn = makePillBtn("Change", "#1F2A3E", "#DCEBFF", v -> {
                if (callbacks != null) callbacks.onPickCoverImage();
            });
            cropBtn = makePillBtn("Crop 1:1", "#1B2230", "#E8ECF4", v -> openCropDialog());
            exportBtn = makePillBtn("Export", "#1B2230", "#E8ECF4", v -> exportCurrentCover());
            deleteBtn = makePillBtn("Delete", "#2D1820", "#FF8EA1", v -> {
                draftCoverBmp = null;
                coverCleared = true;
                coverChanged = true;
                refreshPreviewUi();
                refreshSaveGuard();
            });
            actRow.addView(changeBtn, pillLp(0, 4));
            actRow.addView(cropBtn, pillLp(3, 3));
            actRow.addView(exportBtn, pillLp(3, 3));
            actRow.addView(deleteBtn, pillLp(4, 0));
            card.addView(actRow);

            // Metadata Input Fields
            titleEt = addLabeledField(card, "TITLE", origTitle, "Song title");
            artistEt = addLabeledField(card, "ARTIST", origArtist, "Artist name");
            albumEt = addLabeledField(card, "ALBUM", origAlbum, "Album name");

            TextWatcher watcher = new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) { refreshSaveGuard(); }
            };
            titleEt.addTextChangedListener(watcher);
            artistEt.addTextChangedListener(watcher);
            albumEt.addTextChangedListener(watcher);

            // Bottom Action Bar: Cancel | Save
            LinearLayout btnRow = new LinearLayout(activity);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            brLp.topMargin = UiHelper.dp(activity, 18);
            btnRow.setLayoutParams(brLp);

            cancelBtn = makeFooterBtn("Cancel", "#181C26", "#C8D0DF", v -> {
                if (!saving && dialog != null) dialog.dismiss();
            });
            saveBtn = makeFooterBtn("Save Changes", "#E52E4D", "#FFFFFF", v -> commitSave());
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 44), 1f);
            cLp.rightMargin = UiHelper.dp(activity, 6);
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 44), 1.3f);
            sLp.leftMargin = UiHelper.dp(activity, 6);
            btnRow.addView(cancelBtn, cLp);
            btnRow.addView(saveBtn, sLp);
            card.addView(btnRow);

            scroll.addView(card);
            dialog.setContentView(scroll);
            Window w = dialog.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                int maxW = Math.min(activity.getResources().getDisplayMetrics().widthPixels - UiHelper.dp(activity, 28),
                        UiHelper.dp(activity, 420));
                w.setLayout(maxW, ViewGroup.LayoutParams.WRAP_CONTENT);
                w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            }
            dialog.show();
            dialog.setOnDismissListener(d -> {
                if (sActiveSession == EditSession.this) sActiveSession = null;
            });
            sActiveSession = this;

            refreshPreviewUi();
            refreshSaveGuard();
            loadTagsAsync();

            if (launchPickerImmediately) {
                launchPickerImmediately = false;
                main.postDelayed(() -> {
                    if (callbacks != null && dialog != null && dialog.isShowing()) {
                        callbacks.onPickCoverImage();
                    }
                }, 160);
            }
        }

        private void loadTagsAsync() {
            new Thread(() -> {
                final AudioTagEditor.TagData td = AudioTagEditor.readTags(activity, uri, origTitle, origArtist);
                final Bitmap loadedBmp = (td.coverBytes != null && td.coverBytes.length > 0)
                        ? AudioTagEditor.decodeSampledBytes(td.coverBytes, 900) : null;
                main.post(() -> {
                    if (dialog == null || !dialog.isShowing() || activity.isFinishing() || activity.isDestroyed()) return;
                    formatLabel = td.formatLabel;
                    mp3Writable = td.mp3Writable;
                    origTitle = td.title != null ? td.title : "";
                    origArtist = td.artist != null ? td.artist : "";
                    origAlbum = td.album != null ? td.album : "";
                    if (!isDirtyTextOnly()) {
                        titleEt.setText(origTitle);
                        artistEt.setText(origArtist);
                        albumEt.setText(origAlbum);
                    }
                    if (!coverChanged) {
                        origCoverBmp = loadedBmp;
                        draftCoverBmp = loadedBmp;
                        coverCleared = td.coverCleared || loadedBmp == null;
                    }
                    String hint = td.formatLabel + " · " + (td.mp3Writable
                            ? "Direct ID3v2.3 file write"
                            : "Saves safely inside iPlay");
                    if (td.fromOverride) hint += " · Edited";
                    modeHintTv.setText(hint);
                    refreshPreviewUi();
                    refreshSaveGuard();
                });
            }, "iplay-tag-read").start();
        }

        public void onPickedImageUri(Uri imgUri) {
            if (imgUri == null || dialog == null || !dialog.isShowing()) return;
            modeHintTv.setText("Loading selected image…");
            new Thread(() -> {
                final Bitmap bmp = AudioTagEditor.decodeSampledUri(activity, imgUri, 1200);
                main.post(() -> {
                    if (dialog == null || !dialog.isShowing()) return;
                    if (bmp == null) {
                        modeHintTv.setText(formatLabel + " · Could not decode selected image");
                        Toast.makeText(activity, "Could not load selected image", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    draftCoverBmp = bmp;
                    coverChanged = true;
                    coverCleared = false;
                    modeHintTv.setText(formatLabel + " · Tap Crop 1:1 to frame cover");
                    refreshPreviewUi();
                    refreshSaveGuard();
                });
            }, "iplay-cover-load").start();
        }

        private void openCropDialog() {
            if (draftCoverBmp == null || draftCoverBmp.isRecycled() || coverCleared) {
                Toast.makeText(activity, "Select a cover image first", Toast.LENGTH_SHORT).show();
                return;
            }
            showSquareCropDialog(activity, draftCoverBmp, cropped -> {
                draftCoverBmp = cropped;
                coverChanged = true;
                coverCleared = false;
                refreshPreviewUi();
                refreshSaveGuard();
            });
        }

        private void exportCurrentCover() {
            if (draftCoverBmp == null || draftCoverBmp.isRecycled() || coverCleared) {
                Toast.makeText(activity, "No cover image to export", Toast.LENGTH_SHORT).show();
                return;
            }
            final Bitmap snap = draftCoverBmp;
            final String title = titleEt.getText() != null ? titleEt.getText().toString() : origTitle;
            new Thread(() -> {
                final String saved = AudioTagEditor.exportCoverToGallery(activity, snap, title);
                main.post(() -> {
                    if (saved != null) {
                        Toast.makeText(activity, "Exported to " + saved, Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(activity, "Could not export cover image", Toast.LENGTH_SHORT).show();
                    }
                });
            }, "iplay-cover-export").start();
        }

        private void commitSave() {
            if (saving || !hasChanges()) return;
            saving = true;
            refreshSaveGuard();
            saveBtn.setText("Saving…");

            final String t = titleEt.getText() != null ? titleEt.getText().toString().trim() : "";
            final String a = artistEt.getText() != null ? artistEt.getText().toString().trim() : "";
            final String al = albumEt.getText() != null ? albumEt.getText().toString().trim() : "";
            final Bitmap snapBmp = (!coverCleared && coverChanged && draftCoverBmp != null && !draftCoverBmp.isRecycled())
                    ? draftCoverBmp : null;
            final boolean chg = coverChanged;
            final boolean clr = coverCleared;

            new Thread(() -> {
                byte[] jpeg = null;
                if (snapBmp != null) {
                    jpeg = AudioTagEditor.compressBitmapToJpeg(snapBmp, 800, 90);
                }
                final AudioTagEditor.SaveResult res = AudioTagEditor.saveTags(
                        activity, uri, t, a, al, jpeg, chg, clr);
                final Bitmap finalArt = clr ? null : (snapBmp != null ? snapBmp : origCoverBmp);
                main.post(() -> {
                    saving = false;
                    if (res.ok) {
                        ThumbnailLoader.invalidateUri(activity, uri);
                        if (callbacks != null) {
                            callbacks.onTagsSaved(uri, t, a, al, finalArt, clr, res);
                        }
                        Toast.makeText(activity, res.message, Toast.LENGTH_SHORT).show();
                        if (dialog != null && dialog.isShowing()) dialog.dismiss();
                    } else {
                        saveBtn.setText("Save Changes");
                        refreshSaveGuard();
                        Toast.makeText(activity, res.message, Toast.LENGTH_LONG).show();
                    }
                });
            }, "iplay-tag-save").start();
        }

        private boolean isDirtyTextOnly() {
            String t = titleEt != null && titleEt.getText() != null ? titleEt.getText().toString() : "";
            String a = artistEt != null && artistEt.getText() != null ? artistEt.getText().toString() : "";
            String al = albumEt != null && albumEt.getText() != null ? albumEt.getText().toString() : "";
            return !t.equals(origTitle) || !a.equals(origArtist) || !al.equals(origAlbum);
        }

        private boolean hasChanges() {
            return isDirtyTextOnly() || coverChanged;
        }

        private void refreshPreviewUi() {
            boolean hasImg = !coverCleared && draftCoverBmp != null && !draftCoverBmp.isRecycled();
            if (hasImg) {
                previewIv.setImageBitmap(draftCoverBmp);
                previewIv.setVisibility(View.VISIBLE);
                emptyPlaceholder.setVisibility(View.GONE);
                int w = draftCoverBmp.getWidth(), h = draftCoverBmp.getHeight();
                String ratio = (Math.abs(w - h) <= Math.max(w, h) * 0.05f) ? "1:1" : String.format(Locale.US, "%.2f:1", (float) w / Math.max(1, h));
                coverBadgeTv.setText(ratio + " · " + w + "×" + h + (coverChanged ? " *" : ""));
                coverBadgeTv.setVisibility(View.VISIBLE);
            } else {
                previewIv.setImageDrawable(null);
                previewIv.setVisibility(View.GONE);
                emptyPlaceholder.setVisibility(View.VISIBLE);
                coverBadgeTv.setText(coverCleared ? "Will clear on Save" : "No cover");
                coverBadgeTv.setVisibility(View.VISIBLE);
            }
            if (cropBtn != null) { cropBtn.setEnabled(hasImg); cropBtn.setAlpha(hasImg ? 1f : 0.4f); }
            if (exportBtn != null) { exportBtn.setEnabled(hasImg); exportBtn.setAlpha(hasImg ? 1f : 0.4f); }
            if (deleteBtn != null) { deleteBtn.setEnabled(hasImg); deleteBtn.setAlpha(hasImg ? 1f : 0.4f); }
        }

        private void refreshSaveGuard() {
            boolean dirty = hasChanges();
            boolean canSave = dirty && !saving;
            if (saveBtn != null) {
                saveBtn.setEnabled(canSave);
                saveBtn.setAlpha(canSave ? 1f : 0.42f);
            }
            if (cancelBtn != null) {
                cancelBtn.setEnabled(!saving);
                cancelBtn.setAlpha(saving ? 0.45f : 1f);
            }
            if (unsavedBadgeTv != null) {
                unsavedBadgeTv.setVisibility(dirty ? View.VISIBLE : View.GONE);
            }
        }

        private LinearLayout.LayoutParams pillLp(int leftDp, int rightDp) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 34), 1f);
            lp.leftMargin = UiHelper.dp(activity, leftDp);
            lp.rightMargin = UiHelper.dp(activity, rightDp);
            return lp;
        }

        private TextView makePillBtn(String text, String bgHex, String fgHex, View.OnClickListener cl) {
            TextView tv = new TextView(activity);
            tv.setText(text);
            tv.setTextColor(Color.parseColor(fgHex));
            tv.setTextSize(11.5f);
            tv.setTypeface(null, Typeface.BOLD);
            tv.setGravity(Gravity.CENTER);
            GradientDrawable gd = new GradientDrawable();
            gd.setColor(Color.parseColor(bgHex));
            gd.setCornerRadius(UiHelper.dp(activity, 10));
            gd.setStroke(1, Color.argb(40, 255, 255, 255));
            tv.setBackground(gd);
            tv.setOnClickListener(cl);
            return tv;
        }

        private TextView makeFooterBtn(String text, String bgHex, String fgHex, View.OnClickListener cl) {
            TextView tv = new TextView(activity);
            tv.setText(text);
            tv.setTextColor(Color.parseColor(fgHex));
            tv.setTextSize(13.5f);
            tv.setTypeface(null, Typeface.BOLD);
            tv.setGravity(Gravity.CENTER);
            GradientDrawable gd = new GradientDrawable();
            gd.setColor(Color.parseColor(bgHex));
            gd.setCornerRadius(UiHelper.dp(activity, 13));
            gd.setStroke(1, Color.argb(38, 255, 255, 255));
            tv.setBackground(gd);
            tv.setOnClickListener(cl);
            return tv;
        }

        private EditText addLabeledField(LinearLayout parent, String label, String value, String hint) {
            TextView lbl = new TextView(activity);
            lbl.setText(label);
            lbl.setTextColor(Color.parseColor("#8E98AC"));
            lbl.setTextSize(10.5f);
            lbl.setTypeface(null, Typeface.BOLD);
            lbl.setLetterSpacing(0.08f);
            LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lLp.topMargin = UiHelper.dp(activity, 12);
            lLp.bottomMargin = UiHelper.dp(activity, 4);
            parent.addView(lbl, lLp);

            EditText et = new EditText(activity);
            et.setText(value);
            et.setHint(hint);
            et.setHintTextColor(Color.parseColor("#545E72"));
            et.setTextColor(Color.WHITE);
            et.setTextSize(14f);
            et.setSingleLine(true);
            et.setPadding(UiHelper.dp(activity, 12), UiHelper.dp(activity, 10),
                    UiHelper.dp(activity, 12), UiHelper.dp(activity, 10));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.parseColor("#141925"));
            bg.setCornerRadius(UiHelper.dp(activity, 12));
            bg.setStroke(UiHelper.dp(activity, 1), Color.argb(45, 255, 255, 255));
            et.setBackground(bg);
            parent.addView(et, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return et;
        }

        public boolean isShowing() {
            return dialog != null && dialog.isShowing();
        }
    }

    public static EditSession showEditTagsDialog(Activity activity, Uri uri, String curTitle, String curArtist,
                                                 Bitmap curBmp, boolean launchPickerImmediately,
                                                 HostCallbacks callbacks) {
        EditSession session = new EditSession(activity, uri, curTitle, curArtist, curBmp, launchPickerImmediately, callbacks);
        session.show();
        return session;
    }

    // ---------- Long-Press Cover Art Floating Quick Actions Menu ----------

    public static void showCoverQuickActionsDialog(Activity activity, Uri uri, String title, String artist,
                                                   String codecBadge, Bitmap coverBmp, HostCallbacks callbacks) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        final Dialog dlg = new Dialog(activity);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout sheet = new LinearLayout(activity);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable sBg = new GradientDrawable();
        sBg.setColor(Color.parseColor("#0E1119"));
        sBg.setCornerRadius(UiHelper.dp(activity, 22));
        sBg.setStroke(UiHelper.dp(activity, 1), Color.argb(56, 255, 255, 255));
        sheet.setBackground(sBg);
        int p = UiHelper.dp(activity, 14);
        sheet.setPadding(p, p, p, p);

        // Mini track header
        LinearLayout hdr = new LinearLayout(activity);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setPadding(UiHelper.dp(activity, 4), 0, UiHelper.dp(activity, 4), UiHelper.dp(activity, 10));

        ImageView thumb = new ImageView(activity);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable tBg = new GradientDrawable();
        tBg.setColor(Color.parseColor("#1A202E"));
        tBg.setCornerRadius(UiHelper.dp(activity, 10));
        thumb.setBackground(tBg);
        thumb.setClipToOutline(true);
        if (coverBmp != null && !coverBmp.isRecycled()) thumb.setImageBitmap(coverBmp);
        hdr.addView(thumb, new LinearLayout.LayoutParams(UiHelper.dp(activity, 44), UiHelper.dp(activity, 44)));

        LinearLayout info = new LinearLayout(activity);
        info.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        iLp.leftMargin = UiHelper.dp(activity, 12);
        TextView tTv = new TextView(activity);
        tTv.setText(title != null && !title.isEmpty() ? title : "Now Playing");
        tTv.setTextColor(Color.WHITE);
        tTv.setTextSize(14.5f);
        tTv.setTypeface(null, Typeface.BOLD);
        tTv.setSingleLine(true);
        tTv.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(tTv);
        TextView aTv = new TextView(activity);
        String sub = (artist != null && !artist.isEmpty() ? artist : "Unknown Artist")
                + (codecBadge != null && !codecBadge.isEmpty() ? "  ·  " + codecBadge : "");
        aTv.setText(sub);
        aTv.setTextColor(Color.parseColor("#9AA3B5"));
        aTv.setTextSize(11.5f);
        aTv.setSingleLine(true);
        aTv.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(aTv);
        hdr.addView(info, iLp);
        sheet.addView(hdr);

        View div = new View(activity);
        div.setBackgroundColor(Color.argb(30, 255, 255, 255));
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1);
        dLp.bottomMargin = UiHelper.dp(activity, 6);
        sheet.addView(div, dLp);

        // Action rows
        addQuickActionRow(activity, sheet, "🏷", "Edit Song & Tags", "Live cover preview, crop, Title / Artist / Album", v -> {
            dlg.dismiss();
            showEditTagsDialog(activity, uri, title, artist, coverBmp, false, callbacks);
        });
        addQuickActionRow(activity, sheet, "🖼", "Change Cover Art", "Pick & frame a new square cover photo", v -> {
            dlg.dismiss();
            showEditTagsDialog(activity, uri, title, artist, coverBmp, true, callbacks);
        });
        addQuickActionRow(activity, sheet, "📁", "Locate in Folder", "Inspect exact path & copy location", v -> {
            dlg.dismiss();
            showLocateInFolderDialog(activity, uri, title);
        });
        addQuickActionRow(activity, sheet, "↻", "Reload Metadata", "Clear artwork cache & refresh from file", v -> {
            dlg.dismiss();
            ThumbnailLoader.invalidateUri(activity, uri);
            if (callbacks != null) callbacks.onReloadMetadata(uri);
        });
        addQuickActionRow(activity, sheet, "🌊", "Visualizer Studio", "Customize spectrum overlays & motion style", v -> {
            dlg.dismiss();
            if (callbacks != null) callbacks.onOpenVisualizerStudio();
        });

        dlg.setContentView(sheet);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int maxW = Math.min(activity.getResources().getDisplayMetrics().widthPixels - UiHelper.dp(activity, 36),
                    UiHelper.dp(activity, 360));
            w.setLayout(maxW, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        sheet.setAlpha(0f);
        sheet.setScaleX(0.94f);
        sheet.setScaleY(0.94f);
        dlg.show();
        sheet.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(190).start();
    }

    private static void addQuickActionRow(Activity activity, LinearLayout parent, String icon,
                                          String label, String desc, View.OnClickListener cl) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiHelper.dp(activity, 10), UiHelper.dp(activity, 10),
                UiHelper.dp(activity, 10), UiHelper.dp(activity, 10));
        GradientDrawable rBg = new GradientDrawable();
        rBg.setColor(Color.TRANSPARENT);
        rBg.setCornerRadius(UiHelper.dp(activity, 12));
        row.setBackground(rBg);
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(cl);

        TextView ic = new TextView(activity);
        ic.setText(icon);
        ic.setTextSize(17f);
        ic.setGravity(Gravity.CENTER);
        GradientDrawable icBg = new GradientDrawable();
        icBg.setColor(Color.parseColor("#181E2B"));
        icBg.setCornerRadius(UiHelper.dp(activity, 10));
        icBg.setStroke(1, Color.argb(35, 255, 255, 255));
        ic.setBackground(icBg);
        row.addView(ic, new LinearLayout.LayoutParams(UiHelper.dp(activity, 36), UiHelper.dp(activity, 36)));

        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cLp.leftMargin = UiHelper.dp(activity, 12);
        TextView lt = new TextView(activity);
        lt.setText(label);
        lt.setTextColor(Color.WHITE);
        lt.setTextSize(13.5f);
        lt.setTypeface(null, Typeface.BOLD);
        col.addView(lt);
        TextView dt = new TextView(activity);
        dt.setText(desc);
        dt.setTextColor(Color.parseColor("#8A93A6"));
        dt.setTextSize(11f);
        col.addView(dt);
        row.addView(col, cLp);

        TextView arrow = new TextView(activity);
        arrow.setText("›");
        arrow.setTextColor(Color.parseColor("#6E778C"));
        arrow.setTextSize(19f);
        row.addView(arrow);

        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private static void showLocateInFolderDialog(Activity activity, Uri uri, String title) {
        final String path = AudioTagEditor.resolvePathFromUri(activity, uri);
        final String display = (path != null && !path.isEmpty()) ? path : (uri != null ? uri.toString() : "Unknown location");
        String folder = display;
        int sl = display.lastIndexOf('/');
        if (sl > 0) folder = display.substring(0, sl);
        final String folderFinal = folder;
        new AlertDialog.Builder(activity)
                .setTitle("📁 File Location")
                .setMessage((title != null ? title + "\n\n" : "") + "Folder:\n" + folder + "\n\nFile:\n" + display)
                .setPositiveButton("Copy Path", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Track path", display));
                    Toast.makeText(activity, "Path copied", Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("Copy Folder", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Folder path", folderFinal));
                    Toast.makeText(activity, "Folder path copied", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Close", null)
                .show();
    }

    // ---------- Interactive 1:1 Square Cover Art Cropper ----------

    public interface CropCallback {
        void onCropped(Bitmap croppedSquare);
    }

    private static void showSquareCropDialog(Activity activity, Bitmap source, CropCallback cb) {
        final Dialog dlg = new Dialog(activity);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable rBg = new GradientDrawable();
        rBg.setColor(Color.parseColor("#0B0D14"));
        rBg.setCornerRadius(UiHelper.dp(activity, 22));
        rBg.setStroke(1, Color.argb(55, 255, 255, 255));
        root.setBackground(rBg);
        int p = UiHelper.dp(activity, 14);
        root.setPadding(p, p, p, p);

        TextView ttl = new TextView(activity);
        ttl.setText("Crop Cover (1:1 Square)");
        ttl.setTextColor(Color.WHITE);
        ttl.setTextSize(16f);
        ttl.setTypeface(null, Typeface.BOLD);
        root.addView(ttl);

        TextView sub = new TextView(activity);
        sub.setText("Drag to reposition · Pinch or slide to zoom");
        sub.setTextColor(Color.parseColor("#8F98AB"));
        sub.setTextSize(11.5f);
        root.addView(sub);

        final SquareCropView cropView = new SquareCropView(activity, source);
        LinearLayout.LayoutParams cvLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(activity, 290));
        cvLp.topMargin = UiHelper.dp(activity, 10);
        root.addView(cropView, cvLp);

        // Zoom Slider
        LinearLayout zRow = new LinearLayout(activity);
        zRow.setOrientation(LinearLayout.HORIZONTAL);
        zRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams zLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        zLp.topMargin = UiHelper.dp(activity, 10);
        TextView zLbl = new TextView(activity);
        zLbl.setText("Zoom");
        zLbl.setTextColor(Color.parseColor("#C2CAD8"));
        zLbl.setTextSize(12f);
        zRow.addView(zLbl);
        final SeekBar zSeek = new SeekBar(activity);
        zSeek.setMax(200); // 1.0x to 3.0x
        zSeek.setProgress(0);
        zSeek.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        zSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) cropView.setUserZoom(1f + (progress / 100f));
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        zRow.addView(zSeek);
        root.addView(zRow, zLp);

        // Rotate / Reset controls
        LinearLayout toolRow = new LinearLayout(activity);
        toolRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trLp.topMargin = UiHelper.dp(activity, 8);
        TextView rotBtn = makeChip(activity, "⟳ Rotate 90°", "#192030", "#DCE6F8", v -> cropView.rotate90());
        TextView rstBtn = makeChip(activity, "↺ Reset Frame", "#192030", "#DCE6F8", v -> {
            cropView.resetTransform();
            zSeek.setProgress(0);
        });
        LinearLayout.LayoutParams r1 = new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 34), 1f);
        r1.rightMargin = UiHelper.dp(activity, 5);
        LinearLayout.LayoutParams r2 = new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 34), 1f);
        r2.leftMargin = UiHelper.dp(activity, 5);
        toolRow.addView(rotBtn, r1);
        toolRow.addView(rstBtn, r2);
        root.addView(toolRow, trLp);

        // Cancel / Apply Crop
        LinearLayout foot = new LinearLayout(activity);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fLp.topMargin = UiHelper.dp(activity, 12);
        TextView cBtn = makeChip(activity, "Cancel", "#181C26", "#C8D0DF", v -> dlg.dismiss());
        TextView aBtn = makeChip(activity, "Apply Crop", "#E52E4D", "#FFFFFF", v -> {
            Bitmap out = cropView.renderCroppedSquare(800);
            if (out != null && cb != null) cb.onCropped(out);
            dlg.dismiss();
        });
        LinearLayout.LayoutParams cf1 = new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 42), 1f);
        cf1.rightMargin = UiHelper.dp(activity, 6);
        LinearLayout.LayoutParams cf2 = new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 42), 1.3f);
        cf2.leftMargin = UiHelper.dp(activity, 6);
        foot.addView(cBtn, cf1);
        foot.addView(aBtn, cf2);
        root.addView(foot, fLp);

        dlg.setContentView(root);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int maxW = Math.min(activity.getResources().getDisplayMetrics().widthPixels - UiHelper.dp(activity, 24),
                    UiHelper.dp(activity, 400));
            w.setLayout(maxW, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    private static TextView makeChip(Context ctx, String txt, String bgHex, String fgHex, View.OnClickListener cl) {
        TextView tv = new TextView(ctx);
        tv.setText(txt);
        tv.setTextColor(Color.parseColor(fgHex));
        tv.setTextSize(12.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(bgHex));
        gd.setCornerRadius(UiHelper.dp(ctx, 11));
        gd.setStroke(1, Color.argb(38, 255, 255, 255));
        tv.setBackground(gd);
        tv.setOnClickListener(cl);
        return tv;
    }

    private static final class SquareCropView extends View {
        private Bitmap src;
        private float userZoom = 1f;
        private float offsetX = 0f, offsetY = 0f;
        private float lastX = 0f, lastY = 0f;
        private boolean dragging = false;
        private final ScaleGestureDetector scaleDet;
        private final Paint imgPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint dimPaint = new Paint();
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cornerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF cropRect = new RectF();
        private final Matrix drawMatrix = new Matrix();
        private final Path clipOut = new Path();

        SquareCropView(Context ctx, Bitmap bmp) {
            super(ctx);
            this.src = bmp;
            dimPaint.setColor(Color.argb(175, 5, 7, 12));
            borderPaint.setColor(Color.argb(190, 255, 255, 255));
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(UiHelper.dp(ctx, 2));
            gridPaint.setColor(Color.argb(75, 255, 255, 255));
            gridPaint.setStrokeWidth(1f);
            cornerPaint.setColor(Color.parseColor("#FF4D6D"));
            cornerPaint.setStyle(Paint.Style.STROKE);
            cornerPaint.setStrokeWidth(UiHelper.dp(ctx, 3));
            cornerPaint.setStrokeCap(Paint.Cap.ROUND);
            scaleDet = new ScaleGestureDetector(ctx, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override public boolean onScale(ScaleGestureDetector d) {
                    setUserZoom(userZoom * d.getScaleFactor());
                    return true;
                }
            });
            setBackgroundColor(Color.parseColor("#07080D"));
        }

        void setUserZoom(float z) {
            userZoom = Math.max(1f, Math.min(3f, z));
            clampOffsets();
            invalidate();
        }

        void resetTransform() {
            userZoom = 1f;
            offsetX = 0f;
            offsetY = 0f;
            invalidate();
        }

        void rotate90() {
            if (src == null || src.isRecycled()) return;
            Matrix m = new Matrix();
            m.postRotate(90f);
            src = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
            offsetX = 0f;
            offsetY = 0f;
            invalidate();
        }

        private float baseScale() {
            if (src == null || cropRect.width() <= 0) return 1f;
            return Math.max(cropRect.width() / src.getWidth(), cropRect.height() / src.getHeight());
        }

        private void clampOffsets() {
            if (src == null || cropRect.width() <= 0) return;
            float sc = baseScale() * userZoom;
            float halfW = (src.getWidth() * sc) / 2f;
            float halfH = (src.getHeight() * sc) / 2f;
            float maxX = Math.max(0f, halfW - cropRect.width() / 2f);
            float maxY = Math.max(0f, halfH - cropRect.height() / 2f);
            offsetX = Math.max(-maxX, Math.min(maxX, offsetX));
            offsetY = Math.max(-maxY, Math.min(maxY, offsetY));
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            float side = Math.min(w, h) * 0.84f;
            float left = (w - side) / 2f;
            float top = (h - side) / 2f;
            cropRect.set(left, top, left + side, top + side);
            clampOffsets();
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            scaleDet.onTouchEvent(e);
            int act = e.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                lastX = e.getX();
                lastY = e.getY();
                dragging = true;
                return true;
            } else if (act == MotionEvent.ACTION_MOVE && dragging && !scaleDet.isInProgress()) {
                offsetX += (e.getX() - lastX);
                offsetY += (e.getY() - lastY);
                lastX = e.getX();
                lastY = e.getY();
                clampOffsets();
                invalidate();
                return true;
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                dragging = false;
            }
            return true;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (src != null && !src.isRecycled() && cropRect.width() > 0) {
                float sc = baseScale() * userZoom;
                drawMatrix.reset();
                drawMatrix.postTranslate(-src.getWidth() / 2f, -src.getHeight() / 2f);
                drawMatrix.postScale(sc, sc);
                drawMatrix.postTranslate(cropRect.centerX() + offsetX, cropRect.centerY() + offsetY);
                canvas.drawBitmap(src, drawMatrix, imgPaint);
            }
            // Dim outside crop frame
            clipOut.reset();
            clipOut.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW);
            clipOut.addRect(cropRect, Path.Direction.CCW);
            canvas.drawPath(clipOut, dimPaint);

            // Rule of thirds
            float third = cropRect.width() / 3f;
            canvas.drawLine(cropRect.left + third, cropRect.top, cropRect.left + third, cropRect.bottom, gridPaint);
            canvas.drawLine(cropRect.left + third * 2, cropRect.top, cropRect.left + third * 2, cropRect.bottom, gridPaint);
            canvas.drawLine(cropRect.left, cropRect.top + third, cropRect.right, cropRect.top + third, gridPaint);
            canvas.drawLine(cropRect.left, cropRect.top + third * 2, cropRect.right, cropRect.top + third * 2, gridPaint);

            canvas.drawRect(cropRect, borderPaint);

            // Corner brackets
            float bl = UiHelper.dp(getContext(), 18);
            float l = cropRect.left, t = cropRect.top, r = cropRect.right, b = cropRect.bottom;
            canvas.drawLine(l, t, l + bl, t, cornerPaint);
            canvas.drawLine(l, t, l, t + bl, cornerPaint);
            canvas.drawLine(r, t, r - bl, t, cornerPaint);
            canvas.drawLine(r, t, r, t + bl, cornerPaint);
            canvas.drawLine(l, b, l + bl, b, cornerPaint);
            canvas.drawLine(l, b, l, b - bl, cornerPaint);
            canvas.drawLine(r, b, r - bl, b, cornerPaint);
            canvas.drawLine(r, b, r, b - bl, cornerPaint);
        }

        Bitmap renderCroppedSquare(int outSize) {
            if (src == null || src.isRecycled() || cropRect.width() <= 0) return null;
            Bitmap out = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            float ratio = outSize / cropRect.width();
            float sc = baseScale() * userZoom * ratio;
            Matrix m = new Matrix();
            m.postTranslate(-src.getWidth() / 2f, -src.getHeight() / 2f);
            m.postScale(sc, sc);
            m.postTranslate(outSize / 2f + offsetX * ratio, outSize / 2f + offsetY * ratio);
            c.drawBitmap(src, m, imgPaint);
            return out;
        }
    }
}
