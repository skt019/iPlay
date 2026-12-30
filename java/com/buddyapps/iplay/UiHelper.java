package com.buddyapps.iplay;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.BitmapFactory;
import android.graphics.Insets;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.CharacterStyle;
import android.text.style.ForegroundColorSpan;
import android.text.style.ImageSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.UpdateAppearance;
import android.util.TypedValue;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Dynamic theme colors, rounded drawables, and system-bar inset helpers.
 */
public class UiHelper {
    public static int BG_DARK = Color.parseColor("#0A0A0D");
    public static int BG_CARD = Color.parseColor("#14151A");
    public static int BG_MODAL = Color.parseColor("#16171D");
    public static int BG_ELEVATED = Color.parseColor("#1E2028");
    public static int BG_NAV = Color.parseColor("#0E0F14");
    public static int ACCENT = Color.parseColor("#3EA6FF");
    public static int ACCENT_DIM = Color.parseColor("#162638");
    public static int PURPLE = Color.parseColor("#7E8DA3");
    public static int TEXT_PRIMARY = Color.parseColor("#F5F7FA");
    public static int TEXT_SECONDARY = Color.parseColor("#9AA3B2");
    public static int BORDER_SUBTLE = Color.parseColor("#272A34");
    public static int GREEN = Color.parseColor("#2EC27E");
    public static int AMBER = Color.parseColor("#E5A50A");

    public static void applyTheme(Context ctx) {
        int[] p = resolvePalette(new SettingsStore(ctx).getTheme());
        BG_DARK = p[0];
        BG_CARD = p[1];
        BG_MODAL = p[2];
        BG_ELEVATED = p[3];
        BG_NAV = p[4];
        ACCENT = p[5];
        ACCENT_DIM = p[6];
        PURPLE = p[7];
        TEXT_PRIMARY = p[8];
        TEXT_SECONDARY = p[9];
        BORDER_SUBTLE = p[10];
    }

    /** Returns preview {bgDark, bgCard, accent, purple} for Settings Theme Studio swatches. */
    public static int[] getThemeSwatch(String t) {
        int[] p = resolvePalette(t);
        return new int[]{p[0], p[1], p[5], p[7]};
    }

    private static int[] resolvePalette(String t) {
        if (SettingsStore.THEME_GLASS.equals(t)) {
            return new int[]{
                    Color.parseColor("#07090D"),
                    Color.argb(36, 255, 255, 255),
                    Color.argb(236, 14, 16, 22),
                    Color.argb(56, 255, 255, 255),
                    Color.argb(212, 12, 14, 19),
                    Color.parseColor("#E2E8F0"),
                    Color.argb(58, 226, 232, 240),
                    Color.parseColor("#94A3B8"),
                    Color.parseColor("#FFFFFF"),
                    Color.parseColor("#CBD5E1"),
                    Color.argb(72, 255, 255, 255)
            };
        }
        int bgDark, bgCard, bgModal, bgElev, bgNav, accent, accentDim, purple, txtPri, txtSec, border;
        if (SettingsStore.THEME_DARK_BLACK_AMOLED.equals(t) || SettingsStore.THEME_AMOLED.equals(t)) {
            bgDark = Color.parseColor("#000000");
            bgCard = Color.parseColor("#0A0A0D");
            bgModal = Color.parseColor("#111216");
            bgElev = Color.parseColor("#16181F");
            bgNav = Color.parseColor("#000000");
            accent = Color.parseColor("#3EA6FF");
            accentDim = Color.parseColor("#102235");
            purple = Color.parseColor("#7E8DA3");
            txtPri = Color.parseColor("#F5F7FA");
            txtSec = Color.parseColor("#8F98A8");
            border = Color.parseColor("#20222B");
            return new int[]{bgDark, bgCard, bgModal, bgElev, bgNav, accent, accentDim, purple, txtPri, txtSec, border};
        } else if (SettingsStore.THEME_OBSIDIAN_GOLD.equals(t)) {
            bgDark = Color.parseColor("#09090B");
            bgCard = Color.parseColor("#131316");
            bgElev = Color.parseColor("#1C1D22");
            bgNav = Color.parseColor("#0C0C0F");
            accent = Color.parseColor("#D4B06A");
            accentDim = Color.parseColor("#272115");
            purple = Color.parseColor("#8F887A");
            txtPri = Color.parseColor("#F7F5F0");
            txtSec = Color.parseColor("#9B978E");
            border = Color.parseColor("#282621");
        } else if (SettingsStore.THEME_OCEAN.equals(t)) {
            bgDark = Color.parseColor("#080E14");
            bgCard = Color.parseColor("#101922");
            bgElev = Color.parseColor("#172431");
            bgNav = Color.parseColor("#0A1219");
            accent = Color.parseColor("#4EA8DE");
            accentDim = Color.parseColor("#122B3B");
            purple = Color.parseColor("#6E8FA6");
            txtPri = Color.parseColor("#F2F6FA");
            txtSec = Color.parseColor("#93A7B8");
            border = Color.parseColor("#213242");
        } else if (SettingsStore.THEME_PURPLE.equals(t)) {
            bgDark = Color.parseColor("#0C0A11");
            bgCard = Color.parseColor("#15121D");
            bgElev = Color.parseColor("#201B2B");
            bgNav = Color.parseColor("#100D16");
            accent = Color.parseColor("#A78BFA");
            accentDim = Color.parseColor("#251D3D");
            purple = Color.parseColor("#8D7BA6");
            txtPri = Color.parseColor("#F7F5FC");
            txtSec = Color.parseColor("#A69EB8");
            border = Color.parseColor("#2C253B");
        } else if (SettingsStore.THEME_CRIMSON.equals(t)) {
            bgDark = Color.parseColor("#0C090A");
            bgCard = Color.parseColor("#151113");
            bgElev = Color.parseColor("#211A1D");
            bgNav = Color.parseColor("#0F0B0D");
            accent = Color.parseColor("#E50914");
            accentDim = Color.parseColor("#331216");
            purple = Color.parseColor("#9E7B80");
            txtPri = Color.parseColor("#F8F5F6");
            txtSec = Color.parseColor("#A8989B");
            border = Color.parseColor("#2E2326");
        } else if (SettingsStore.THEME_EMERALD.equals(t)) {
            bgDark = Color.parseColor("#080E0B");
            bgCard = Color.parseColor("#101915");
            bgElev = Color.parseColor("#18251F");
            bgNav = Color.parseColor("#0A120E");
            accent = Color.parseColor("#34B383");
            accentDim = Color.parseColor("#122D22");
            purple = Color.parseColor("#6D9486");
            txtPri = Color.parseColor("#F2F7F5");
            txtSec = Color.parseColor("#92A89E");
            border = Color.parseColor("#21342B");
        } else if (SettingsStore.THEME_AMBER.equals(t)) {
            bgDark = Color.parseColor("#0D0B08");
            bgCard = Color.parseColor("#17130E");
            bgElev = Color.parseColor("#231D15");
            bgNav = Color.parseColor("#100D0A");
            accent = Color.parseColor("#E59F3D");
            accentDim = Color.parseColor("#33240F");
            purple = Color.parseColor("#9E8D74");
            txtPri = Color.parseColor("#F8F6F2");
            txtSec = Color.parseColor("#ABA191");
            border = Color.parseColor("#32291E");
        } else if (SettingsStore.THEME_CYBER.equals(t)) {
            bgDark = Color.parseColor("#090A10");
            bgCard = Color.parseColor("#12131D");
            bgElev = Color.parseColor("#1B1D2B");
            bgNav = Color.parseColor("#0C0D15");
            accent = Color.parseColor("#38C8B8");
            accentDim = Color.parseColor("#102E2C");
            purple = Color.parseColor("#8A7CA6");
            txtPri = Color.parseColor("#F4F6FA");
            txtSec = Color.parseColor("#989DB3");
            border = Color.parseColor("#272A3D");
        } else if (SettingsStore.THEME_ACID.equals(t)) {
            bgDark = Color.parseColor("#000000");
            bgCard = Color.parseColor("#0B0D08");
            bgElev = Color.parseColor("#14180E");
            bgNav = Color.parseColor("#000000");
            accent = Color.parseColor("#C6FF00");
            accentDim = Color.parseColor("#202B00");
            purple = Color.parseColor("#FF2E88");
            txtPri = Color.parseColor("#F7FFE5");
            txtSec = Color.parseColor("#9CA88F");
            border = Color.parseColor("#26321A");
        } else if (SettingsStore.THEME_COBALT.equals(t)) {
            bgDark = Color.parseColor("#080B12");
            bgCard = Color.parseColor("#111622");
            bgElev = Color.parseColor("#1A2131");
            bgNav = Color.parseColor("#0A0E17");
            accent = Color.parseColor("#5C9CE6");
            accentDim = Color.parseColor("#152942");
            purple = Color.parseColor("#788DA8");
            txtPri = Color.parseColor("#F3F6FB");
            txtSec = Color.parseColor("#95A2B8");
            border = Color.parseColor("#232E42");
        } else if (SettingsStore.THEME_ROSEGOLD.equals(t)) {
            bgDark = Color.parseColor("#0F0C0E");
            bgCard = Color.parseColor("#191417");
            bgElev = Color.parseColor("#241D21");
            bgNav = Color.parseColor("#120E11");
            accent = Color.parseColor("#D99CB8");
            accentDim = Color.parseColor("#331E28");
            purple = Color.parseColor("#9B868F");
            txtPri = Color.parseColor("#F8F4F6");
            txtSec = Color.parseColor("#AD9BA4");
            border = Color.parseColor("#33282E");
        } else if (SettingsStore.THEME_LIGHT.equals(t)) {
            bgDark = Color.parseColor("#F6F7F9");
            bgCard = Color.parseColor("#FFFFFF");
            bgElev = Color.parseColor("#ECEDF0");
            bgNav = Color.parseColor("#FFFFFF");
            accent = Color.parseColor("#0F172A");
            accentDim = Color.parseColor("#E2E8F0");
            purple = Color.parseColor("#64748B");
            txtPri = Color.parseColor("#0F172A");
            txtSec = Color.parseColor("#525866");
            border = Color.parseColor("#DCDEE4");
        } else if (SettingsStore.THEME_LAVENDER.equals(t)) {
            bgDark = Color.parseColor("#F5F4F8");
            bgCard = Color.parseColor("#FFFFFF");
            bgElev = Color.parseColor("#ECEAF3");
            bgNav = Color.parseColor("#FAFAFC");
            accent = Color.parseColor("#6D4FC2");
            accentDim = Color.parseColor("#E5DFF6");
            purple = Color.parseColor("#7D7496");
            txtPri = Color.parseColor("#1C192E");
            txtSec = Color.parseColor("#5E5A75");
            border = Color.parseColor("#D7D3E3");
        } else { // Midnight Dark (calm Netflix / YouTube / MX Player obsidian)
            bgDark = Color.parseColor("#0A0A0D");
            bgCard = Color.parseColor("#14151A");
            bgElev = Color.parseColor("#1E2028");
            bgNav = Color.parseColor("#0E0F14");
            accent = Color.parseColor("#3EA6FF");
            accentDim = Color.parseColor("#162638");
            purple = Color.parseColor("#7E8DA3");
            txtPri = Color.parseColor("#F5F7FA");
            txtSec = Color.parseColor("#9AA3B2");
            border = Color.parseColor("#272A34");
        }
        return new int[]{bgDark, bgCard, bgCard == bgElev ? bgCard : (SettingsStore.THEME_LIGHT.equals(t) || SettingsStore.THEME_LAVENDER.equals(t) ? bgCard : blendColor(bgCard, Color.WHITE, 0.03f)), bgElev, bgNav, accent, accentDim, purple, txtPri, txtSec, border};
    }

    public static boolean isGlassTheme(Context ctx) {
        return SettingsStore.THEME_GLASS.equals(new SettingsStore(ctx).getTheme());
    }

    public static boolean isPureBlackAmoled(Context ctx) {
        String t = new SettingsStore(ctx).getTheme();
        return SettingsStore.THEME_DARK_BLACK_AMOLED.equals(t) || SettingsStore.THEME_AMOLED.equals(t);
    }

    public static int withAlpha(int color, int alpha) {
        int a = Math.max(0, Math.min(255, alpha));
        return (color & 0x00FFFFFF) | (a << 24);
    }

    public static int blendColor(int c1, int c2, float ratio) {
        float t = Math.max(0f, Math.min(1f, ratio));
        float inv = 1f - t;
        int a = Math.round(Color.alpha(c1) * inv + Color.alpha(c2) * t);
        int r = Math.round(Color.red(c1) * inv + Color.red(c2) * t);
        int g = Math.round(Color.green(c1) * inv + Color.green(c2) * t);
        int b = Math.round(Color.blue(c1) * inv + Color.blue(c2) * t);
        return Color.argb(a, r, g, b);
    }

    public static int contrastTextOn(int bgColor) {
        double lum = (0.299 * Color.red(bgColor)
                + 0.587 * Color.green(bgColor)
                + 0.114 * Color.blue(bgColor)) / 255.0;
        return lum > 0.56 ? Color.parseColor("#070A12") : Color.WHITE;
    }

    public static void applyRootBackdrop(View root, Context ctx) {
        if (root == null) return;
        if (isGlassTheme(ctx)) {
            root.setBackground(new GlassBackdropDrawable());
        } else if (isPureBlackAmoled(ctx)) {
            root.setBackgroundColor(Color.BLACK);
        } else {
            boolean light = isLightTheme(ctx);
            root.setBackground(new ProThemeBackdropDrawable(BG_DARK, ACCENT, PURPLE, light, false));
        }
    }

    public static void applyGlassDock(View dock, Context ctx, boolean topRounded) {
        if (dock == null) return;
        float r = dp(ctx, topRounded ? 22 : 18);
        float[] radii = topRounded
                ? new float[]{r, r, r, r, 0, 0, 0, 0}
                : new float[]{0, 0, 0, 0, r, r, r, r};
        if (isPureBlackAmoled(ctx)) {
            GradientDrawable base = new GradientDrawable();
            base.setColor(Color.BLACK);
            base.setCornerRadii(radii);
            base.setStroke(dp(ctx, 1), BORDER_SUBTLE);
            dock.setBackground(base);
            dock.setElevation(0f);
            return;
        }
        if (isGlassTheme(ctx)) {
            GradientDrawable base = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{Color.argb(196, 20, 22, 29), Color.argb(228, 10, 12, 16)});
            base.setCornerRadii(radii);
            base.setStroke(dp(ctx, 1), Color.argb(68, 255, 255, 255));

            GradientDrawable specular = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{Color.argb(26, 255, 255, 255), Color.TRANSPARENT});
            specular.setCornerRadii(radii);

            LayerDrawable ld = new LayerDrawable(new Drawable[]{base, specular});
            int inset = dp(ctx, 1);
            ld.setLayerInset(1, inset, inset, inset, inset);
            dock.setBackground(ld);
            dock.setElevation(dp(ctx, 8));
            return;
        }
        boolean light = isLightTheme(ctx);
        int topTint = light ? BG_NAV : blendColor(BG_NAV, BG_CARD, 0.45f);
        GradientDrawable base = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{topTint, BG_NAV});
        base.setCornerRadii(radii);
        base.setStroke(dp(ctx, 1), BORDER_SUBTLE);

        GradientDrawable rim = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(light ? 90 : 12, 255, 255, 255), Color.TRANSPARENT});
        rim.setCornerRadii(radii);

        LayerDrawable ld = new LayerDrawable(new Drawable[]{base, rim});
        int inset = dp(ctx, 1);
        ld.setLayerInset(1, inset, inset, inset, inset);
        dock.setBackground(ld);
        dock.setElevation(dp(ctx, 8));
    }

    /** Deep dark-rainbow gradient applied cleanly onto the developer's name. */
    public static void applyDarkRainbowDevText(final TextView tv, String fullText, final String devName) {
        if (tv == null || fullText == null) return;
        final int[] darkRainbow = new int[]{
                Color.parseColor("#DC2626"),
                Color.parseColor("#D97706"),
                Color.parseColor("#65A30D"),
                Color.parseColor("#0284C7"),
                Color.parseColor("#4338CA"),
                Color.parseColor("#7E22CE")
        };
        int start = fullText.indexOf(devName);
        if (start < 0) {
            tv.setText(fullText);
            return;
        }
        SpannableString ss = new SpannableString(fullText);
        ss.setSpan(new CharacterStyle() {
            @Override
            public void updateDrawState(TextPaint tp) {
                tp.setFakeBoldText(true);
                float w = Math.max(120f, tp.measureText(devName));
                tp.setShader(new LinearGradient(
                        0f, 0f, w, 0f, darkRainbow, null, Shader.TileMode.MIRROR));
            }
        }, start, start + devName.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        tv.setText(ss);
    }

    public static void applyRainbowHeartDevName(TextView tv) {
        if (tv == null) return;
        String text = "Santosh ❤️ Thakur";
        SpannableString styled = new SpannableString(text);
        final int[] rainbow = {
                Color.parseColor("#EF4444"), Color.parseColor("#F59E0B"),
                Color.parseColor("#84CC16"), Color.parseColor("#06B6D4"),
                Color.parseColor("#3B82F6"), Color.parseColor("#A855F7")
        };
        String[] names = {"Santosh", "Thakur"};
        for (String name : names) {
            int start = text.indexOf(name);
            int end = start + name.length();
            styled.setSpan(new CharacterStyle() {
                @Override public void updateDrawState(TextPaint paint) {
                    paint.setFakeBoldText(true);
                    paint.setShader(new LinearGradient(
                            0f, 0f, Math.max(100f, paint.measureText(name)), 0f,
                            rainbow, null, Shader.TileMode.CLAMP));
                }
            }, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        int heartStart = text.indexOf("❤️");
        styled.setSpan(new ForegroundColorSpan(Color.RED), heartStart, heartStart + 2,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        styled.setSpan(new RelativeSizeSpan(1.2f), heartStart, heartStart + 2,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        tv.setText(styled);
    }

    /**
     * Animated rainbow "Santosh ❤️ Thakur" signature view with a pulsing red heartbeat elevation glow
     * in the middle — used on the welcome screen so it matches the website and browser speaker page.
     */
    public static LinearLayout makeRainbowHeartbeatDevView(Context ctx, float textSizeSp) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);

        final int[] rainbow = {
                Color.parseColor("#FF4D4D"), Color.parseColor("#F59E0B"),
                Color.parseColor("#84CC16"), Color.parseColor("#06B6D4"),
                Color.parseColor("#3B82F6"), Color.parseColor("#A855F7")
        };

        TextView left = new TextView(ctx);
        left.setText("Santosh");
        left.setTextSize(textSizeSp);
        left.setTypeface(null, Typeface.BOLD);
        left.setLetterSpacing(0.03f);
        left.getPaint().setShader(new LinearGradient(
                0f, 0f, Math.max(80f, left.getPaint().measureText("Santosh")), 0f,
                rainbow, null, Shader.TileMode.CLAMP));
        row.addView(left);

        final TextView heart = new TextView(ctx);
        heart.setText("❤️");
        heart.setTextSize(textSizeSp * 1.05f);
        heart.setTextColor(Color.parseColor("#FF2D55"));
        heart.setPadding(dp(ctx, 5), 0, dp(ctx, 5), 0);
        heart.setShadowLayer(dp(ctx, 6), 0f, 0f, Color.argb(190, 255, 45, 85));
        heart.setElevation(dp(ctx, 4));
        row.addView(heart);

        TextView right = new TextView(ctx);
        right.setText("Thakur");
        right.setTextSize(textSizeSp);
        right.setTypeface(null, Typeface.BOLD);
        right.setLetterSpacing(0.03f);
        right.getPaint().setShader(new LinearGradient(
                0f, 0f, Math.max(80f, right.getPaint().measureText("Thakur")), 0f,
                rainbow, null, Shader.TileMode.CLAMP));
        row.addView(right);

        // Smooth lub-dub heartbeat animation (scale + alpha glow pulse)
        ObjectAnimator sx = ObjectAnimator.ofFloat(heart, View.SCALE_X, 1f, 1.32f, 0.96f, 1.24f, 1f);
        ObjectAnimator sy = ObjectAnimator.ofFloat(heart, View.SCALE_Y, 1f, 1.32f, 0.96f, 1.24f, 1f);
        ObjectAnimator al = ObjectAnimator.ofFloat(heart, View.ALPHA, 0.72f, 1f, 0.8f, 1f, 0.72f);
        for (ObjectAnimator a : new ObjectAnimator[]{sx, sy, al}) {
            a.setDuration(1250L);
            a.setRepeatCount(ObjectAnimator.INFINITE);
        }
        AnimatorSet pulse = new AnimatorSet();
        pulse.playTogether(sx, sy, al);
        pulse.start();

        return row;
    }

    private static volatile Bitmap cachedMarkBitmap;

    public static void applyRainbowDevNameWithMark(Context ctx, TextView tv, int markSizeDp) {
        if (ctx == null || tv == null) return;
        try {
            Bitmap bitmap = cachedMarkBitmap;
            if (bitmap == null || bitmap.isRecycled()) {
                try (java.io.InputStream in = ctx.getAssets().open("branding/santosh_mark.png")) {
                    bitmap = BitmapFactory.decodeStream(in);
                    if (bitmap != null) {
                        cachedMarkBitmap = bitmap;
                    }
                }
            }
            if (bitmap == null) {
                applyRainbowHeartDevName(tv);
                return;
            }
            String text = "Santosh ◉ Thakur";
            SpannableString styled = new SpannableString(text);
            final int[] rainbow = {
                    Color.parseColor("#EF4444"), Color.parseColor("#F59E0B"),
                    Color.parseColor("#84CC16"), Color.parseColor("#06B6D4"),
                    Color.parseColor("#3B82F6"), Color.parseColor("#A855F7")
            };
            for (final String name : new String[]{"Santosh", "Thakur"}) {
                int start = text.indexOf(name);
                styled.setSpan(new CharacterStyle() {
                    private Shader cachedShader;
                    private float cachedW = -1f;
                    @Override public void updateDrawState(TextPaint paint) {
                        paint.setFakeBoldText(true);
                        float w = Math.max(100f, paint.measureText(name));
                        if (cachedShader == null || Math.abs(w - cachedW) > 1f) {
                            cachedW = w;
                            cachedShader = new LinearGradient(
                                    0f, 0f, w, 0f, rainbow, null, Shader.TileMode.CLAMP);
                        }
                        paint.setShader(cachedShader);
                    }
                }, start, start + name.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            int iconIndex = text.indexOf("◉");
            BitmapDrawable mark = new BitmapDrawable(ctx.getResources(), bitmap);
            int size = dp(ctx, markSizeDp);
            mark.setBounds(0, 0, size, size);
            styled.setSpan(new ImageSpan(mark, ImageSpan.ALIGN_CENTER),
                    iconIndex, iconIndex + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            tv.setText(styled);
        } catch (Throwable e) {
            applyRainbowHeartDevName(tv);
        }
    }

    private static final class GlassBackdropDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int cachedW = -1;
        private int cachedH = -1;
        private Shader orb1, orb2, orb3, orb4, sweep;

        private void ensureShaders(int w, int h) {
            if (w == cachedW && h == cachedH && orb1 != null) return;
            cachedW = w;
            cachedH = h;
            float maxDim = Math.max(w, h);
            orb1 = new RadialGradient(
                    w * 0.14f, h * 0.08f, maxDim * 0.56f,
                    new int[]{Color.argb(40, 148, 163, 184), Color.argb(12, 71, 85, 105), Color.TRANSPARENT},
                    null, Shader.TileMode.CLAMP);
            orb2 = new RadialGradient(
                    w * 0.88f, h * 0.14f, maxDim * 0.42f,
                    new int[]{Color.argb(24, 56, 189, 248), Color.argb(6, 14, 116, 144), Color.TRANSPARENT},
                    null, Shader.TileMode.CLAMP);
            orb3 = new RadialGradient(
                    w * 0.86f, h * 0.50f, maxDim * 0.52f,
                    new int[]{Color.argb(28, 100, 116, 139), Color.argb(8, 30, 41, 59), Color.TRANSPARENT},
                    null, Shader.TileMode.CLAMP);
            orb4 = new RadialGradient(
                    w * 0.18f, h * 0.88f, maxDim * 0.48f,
                    new int[]{Color.argb(18, 148, 163, 184), Color.TRANSPARENT},
                    null, Shader.TileMode.CLAMP);
            sweep = new LinearGradient(
                    0f, 0f, 0f, h,
                    new int[]{
                            Color.argb(18, 255, 255, 255),
                            Color.TRANSPARENT,
                            Color.argb(28, 0, 0, 0)
                    },
                    new float[]{0f, 0.32f, 1f},
                    Shader.TileMode.CLAMP);
        }

        @Override
        public void draw(Canvas canvas) {
            int w = getBounds().width();
            int h = getBounds().height();
            if (w <= 0 || h <= 0) return;
            ensureShaders(w, h);

            paint.setShader(null);
            paint.setColor(Color.parseColor("#07090D"));
            canvas.drawRect(0, 0, w, h, paint);

            paint.setShader(orb1);
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(orb2);
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(orb3);
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(orb4);
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(sweep);
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter colorFilter) {}
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    /** Subtle ambient vignette backdrop applied across Pro non-glass themes. */
    private static final class ProThemeBackdropDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int baseColor;
        private final int accentColor;
        private final int secondaryColor;
        private final boolean light;
        private final boolean amoled;
        private int cachedW = -1;
        private int cachedH = -1;
        private Shader g1, g2, g3, sheen;

        ProThemeBackdropDrawable(int baseColor, int accentColor, int secondaryColor, boolean light, boolean amoled) {
            this.baseColor = baseColor;
            this.accentColor = accentColor;
            this.secondaryColor = secondaryColor;
            this.light = light;
            this.amoled = amoled;
        }

        private void ensureShaders(int w, int h) {
            if (w == cachedW && h == cachedH && g1 != null) return;
            cachedW = w;
            cachedH = h;
            float maxDim = Math.max(w, h);
            int a1 = light ? 10 : (amoled ? 10 : 18);
            int a2 = light ? 8 : (amoled ? 6 : 12);
            int a3 = light ? 0 : 8;
            g1 = new RadialGradient(
                    w * 0.16f, h * 0.06f, maxDim * 0.56f,
                    new int[]{withAlpha(accentColor, a1), Color.TRANSPARENT},
                    null, Shader.TileMode.CLAMP);
            g2 = new RadialGradient(
                    w * 0.90f, h * 0.36f, maxDim * 0.46f,
                    new int[]{withAlpha(secondaryColor, a2), Color.TRANSPARENT},
                    null, Shader.TileMode.CLAMP);
            g3 = new RadialGradient(
                    w * 0.28f, h * 0.92f, maxDim * 0.44f,
                    new int[]{withAlpha(accentColor, a3), Color.TRANSPARENT},
                    null, Shader.TileMode.CLAMP);
            sheen = (!light && !amoled)
                    ? new LinearGradient(
                            0f, 0f, 0f, h * 0.40f,
                            new int[]{Color.argb(8, 255, 255, 255), Color.TRANSPARENT},
                            null, Shader.TileMode.CLAMP)
                    : null;
        }

        @Override
        public void draw(Canvas canvas) {
            int w = getBounds().width();
            int h = getBounds().height();
            if (w <= 0 || h <= 0) return;
            ensureShaders(w, h);

            paint.setShader(null);
            paint.setColor(baseColor);
            canvas.drawRect(0, 0, w, h, paint);

            paint.setShader(g1);
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(g2);
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(g3);
            canvas.drawRect(0, 0, w, h, paint);
            if (sheen != null) {
                paint.setShader(sheen);
                canvas.drawRect(0, 0, w, h, paint);
            }
            paint.setShader(null);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter colorFilter) {}
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    public static boolean isLightTheme(Context ctx) {
        String t = new SettingsStore(ctx).getTheme();
        return SettingsStore.THEME_LIGHT.equals(t) || SettingsStore.THEME_LAVENDER.equals(t);
    }

    public static int dp(Context ctx, int dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, ctx.getResources().getDisplayMetrics()));
    }

    public static GradientDrawable roundRect(int fillColor, int radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(radiusPx);
        return d;
    }

    public static GradientDrawable roundRectPx(Context ctx, int fillColor, int radiusDp) {
        return roundRect(fillColor, dp(ctx, radiusDp));
    }

    /** Wraps any drawable in a smooth Material ripple without mutating its resting appearance. */
    public static Drawable wrapRipple(Context ctx, Drawable content, int radiusDp) {
        if (ctx == null || content == null) return content;
        boolean light = isLightTheme(ctx);
        int rippleColor = light
                ? withAlpha(ACCENT, 46)
                : withAlpha(Color.WHITE, 38);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(dp(ctx, radiusDp));
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    /** Subtle tactile press scale micro-interaction for cards, buttons, and floating pills. */
    public static void attachPressScale(final View view) {
        if (view == null) return;
        view.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                int a = event.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    v.animate().cancel();
                    v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90)
                            .setInterpolator(new DecelerateInterpolator()).start();
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    v.animate().cancel();
                    v.animate().scaleX(1.0f).scaleY(1.0f).setDuration(140)
                            .setInterpolator(new DecelerateInterpolator()).start();
                }
                return false;
            }
        });
    }

    /** Smoothly animates a view into visibility with subtle fade + vertical lift. */
    public static void smoothShow(final View v, long durationMs) {
        if (v == null) return;
        v.animate().cancel();
        if (v.getVisibility() != View.VISIBLE) {
            v.setAlpha(0f);
            v.setTranslationY(dp(v.getContext(), 6));
            v.setVisibility(View.VISIBLE);
        }
        v.animate().alpha(1f).translationY(0f).setDuration(durationMs)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    /** Smoothly fades out a view and sets visibility to GONE. */
    public static void smoothHide(final View v, long durationMs) {
        if (v == null || v.getVisibility() != View.VISIBLE) return;
        v.animate().cancel();
        v.animate().alpha(0f).setDuration(durationMs)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        v.setVisibility(View.GONE);
                        v.setAlpha(1f);
                        v.setTranslationY(0f);
                    }
                }).start();
    }

    public static Drawable makeGradientCard(Context ctx, int startCol, int endCol, int strokeCol, int strokeDp, int radiusDp) {
        Drawable base;
        if (isPureBlackAmoled(ctx)) {
            GradientDrawable amoledBody = new GradientDrawable();
            amoledBody.setColor(blendColor(Color.BLACK, startCol, 0.22f));
            amoledBody.setCornerRadius(dp(ctx, radiusDp));
            amoledBody.setStroke(dp(ctx, strokeDp), blendColor(BORDER_SUBTLE, strokeCol, 0.35f));
            base = amoledBody;
        } else {
            int rad = dp(ctx, radiusDp);
            GradientDrawable body = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{startCol, endCol});
            body.setCornerRadius(rad);
            body.setStroke(dp(ctx, strokeDp), strokeCol);
            base = body;
        }
        return wrapRipple(ctx, base, radiusDp);
    }

    public static Drawable makeGradientPill(Context ctx, int startCol, int endCol, int strokeCol, int radiusDp) {
        GradientDrawable body = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{startCol, endCol});
        body.setCornerRadius(dp(ctx, radiusDp));
        if (strokeCol != Color.TRANSPARENT) {
            body.setStroke(dp(ctx, 1), strokeCol);
        }
        return wrapRipple(ctx, body, radiusDp);
    }

    public static Drawable borderedRectPx(Context ctx, int fillColor, int strokeColor, int strokeDp, int radiusDp) {
        if (isGlassTheme(ctx) && (fillColor == BG_CARD || fillColor == BG_ELEVATED || fillColor == BG_MODAL)) {
            int rad = dp(ctx, radiusDp);
            int[] bodyColors;
            if (fillColor == BG_MODAL) {
                bodyColors = new int[]{Color.argb(242, 22, 24, 30), Color.argb(238, 12, 14, 18)};
            } else if (fillColor == BG_ELEVATED) {
                bodyColors = new int[]{Color.argb(60, 255, 255, 255), Color.argb(34, 255, 255, 255)};
            } else {
                bodyColors = new int[]{Color.argb(38, 255, 255, 255), Color.argb(20, 255, 255, 255)};
            }
            GradientDrawable body = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, bodyColors);
            body.setCornerRadius(rad);
            body.setStroke(dp(ctx, strokeDp), withAlpha(strokeColor, Math.min(Color.alpha(strokeColor), 90)));
            return fillColor == BG_MODAL ? body : wrapRipple(ctx, body, radiusDp);
        }
        if (isPureBlackAmoled(ctx) && (fillColor == BG_CARD || fillColor == BG_ELEVATED || fillColor == BG_MODAL)) {
            GradientDrawable d = new GradientDrawable();
            d.setColor(fillColor);
            d.setStroke(dp(ctx, strokeDp), strokeColor);
            d.setCornerRadius(dp(ctx, radiusDp));
            return fillColor == BG_MODAL ? d : wrapRipple(ctx, d, radiusDp);
        }
        if (fillColor == BG_CARD || fillColor == BG_ELEVATED || fillColor == BG_MODAL) {
            boolean light = isLightTheme(ctx);
            GradientDrawable d = new GradientDrawable();
            int alpha = (fillColor == BG_MODAL) ? 250 : (light ? 255 : 238);
            d.setColor(withAlpha(fillColor, alpha));
            d.setStroke(dp(ctx, strokeDp), withAlpha(strokeColor, light ? 210 : 190));
            d.setCornerRadius(dp(ctx, radiusDp));
            return fillColor == BG_MODAL ? d : wrapRipple(ctx, d, radiusDp);
        }
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setStroke(dp(ctx, strokeDp), strokeColor);
        d.setCornerRadius(dp(ctx, radiusDp));
        return wrapRipple(ctx, d, radiusDp);
    }

    public static TextView makePill(Context ctx, String text, boolean active) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(11.5f);
        tv.setGravity(Gravity.CENTER);
        int ph = dp(ctx, 12);
        int pv = dp(ctx, 6);
        tv.setPadding(ph, pv, ph, pv);
        if (active) {
            boolean light = isLightTheme(ctx);
            int pillBg = light ? Color.parseColor("#0F172A") : Color.parseColor("#F1F5F9");
            tv.setTextColor(light ? Color.WHITE : Color.parseColor("#0A0A0D"));
            tv.setTypeface(null, Typeface.BOLD);
            GradientDrawable activeBg = new GradientDrawable();
            activeBg.setColor(pillBg);
            activeBg.setCornerRadius(dp(ctx, 16));
            tv.setBackground(wrapRipple(ctx, activeBg, 16));
            tv.setElevation(0f);
        } else {
            tv.setTextColor(TEXT_PRIMARY);
            tv.setAlpha(0.84f);
            tv.setBackground(borderedRectPx(ctx, BG_ELEVATED, BORDER_SUBTLE, 1, 16));
        }
        return tv;
    }

    public static TextView makeBadge(Context ctx, String text, int bgColor, int textColor) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(10);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(textColor);
        GradientDrawable d = new GradientDrawable();
        d.setColor(bgColor);
        d.setCornerRadius(dp(ctx, 7));
        d.setStroke(dp(ctx, 1), withAlpha(textColor, 55));
        tv.setBackground(d);
        tv.setPadding(dp(ctx, 7), dp(ctx, 2), dp(ctx, 7), dp(ctx, 2));
        return tv;
    }

    public static View makeDivider(Context ctx) {
        View v = new View(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 1));
        v.setLayoutParams(lp);
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.TRANSPARENT, BORDER_SUBTLE, BORDER_SUBTLE, Color.TRANSPARENT});
        v.setBackground(gd);
        return v;
    }

    public static void enableFullDisplayWindow(final Activity activity) {
        if (activity == null) return;
        try {
            final Window w = activity.getWindow();
            if (w == null) return;
            if (Build.VERSION.SDK_INT >= 28) {
                WindowManager.LayoutParams lp = w.getAttributes();
                lp.layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                w.setAttributes(lp);
            }
            w.setStatusBarColor(Color.TRANSPARENT);
            w.setNavigationBarColor(Color.TRANSPARENT);
            if (Build.VERSION.SDK_INT >= 30) {
                w.setDecorFitsSystemWindows(false);
                final View decor = w.getDecorView();
                if (decor != null) {
                    decor.post(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                WindowInsetsController ctrl = decor.getWindowInsetsController();
                                if (ctrl != null) {
                                    int flag = isLightTheme(activity)
                                            ? WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                                            : 0;
                                    ctrl.setSystemBarsAppearance(flag,
                                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                                }
                            } catch (Throwable ignored) {}
                        }
                    });
                }
            }
        } catch (Throwable ignored) {}
    }

    public static void applySystemBarInsets(final View rootView, final View topView, final View bottomView) {
        rootView.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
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
                if (topView != null) {
                    topView.setPadding(
                            left + dp(rootView.getContext(), 12),
                            top + dp(rootView.getContext(), 10),
                            right + dp(rootView.getContext(), 10),
                            dp(rootView.getContext(), 10));
                }
                if (bottomView != null) {
                    bottomView.setPadding(
                            left + dp(rootView.getContext(), 6),
                            dp(rootView.getContext(), 6),
                            right + dp(rootView.getContext(), 6),
                            bottom + dp(rootView.getContext(), 8));
                }
                return insets;
            }
        });
        rootView.requestApplyInsets();
    }

    /** Creates a rounded iPlay logo ImageView for headers, dialogs, and about footers. */
    public static ImageView makeAppLogoView(Context ctx, int sizeDp) {
        final int px = dp(ctx, sizeDp);
        final int radiusDp = Math.max(4, Math.round(sizeDp * 0.22f));
        final float radius = dp(ctx, radiusDp);
        ImageView iv = new ImageView(ctx);
        iv.setImageResource(R.drawable.ic_brand_logo);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (isLightTheme(ctx)) {
            int pad = dp(ctx, Math.max(2, sizeDp / 10));
            iv.setPadding(pad, pad, pad, pad);
            iv.setBackground(roundRectPx(ctx, Color.parseColor("#0D0820"), radiusDp));
        }
        iv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        iv.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
            }
        });
        iv.setClipToOutline(true);
        return iv;
    }

    /** Visual wireframe preview of a theme showing mini top bar, cards, and bottom dock. */
    private static final class ThemeWireframeView extends View {
        private final int bgCol;
        private final int cardCol;
        private final int accentCol;
        private final int borderCol;
        private final float dens;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        ThemeWireframeView(Context ctx, int[] pal) {
            super(ctx);
            this.bgCol = pal[0];
            this.cardCol = pal[1];
            this.accentCol = pal[5];
            this.borderCol = pal[10];
            this.dens = ctx.getResources().getDisplayMetrics().density;
        }

        private float dp(float v) { return v * dens; }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;

            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.alpha(bgCol) < 200 ? Color.parseColor("#080B12") : bgCol);
            r.set(0, 0, w, h);
            c.drawRoundRect(r, dp(10f), dp(10f), p);

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1f));
            p.setColor(withAlpha(borderCol, 180));
            c.drawRoundRect(r, dp(10f), dp(10f), p);

            // Top bar skeleton
            float pad = dp(8f);
            p.setStyle(Paint.Style.FILL);
            p.setColor(contrastTextOn(bgCol) == Color.WHITE ? Color.argb(220, 240, 244, 250) : Color.argb(220, 30, 41, 59));
            r.set(pad, pad, pad + w * 0.24f, pad + dp(4.5f));
            c.drawRoundRect(r, dp(2f), dp(2f), p);

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1f));
            p.setColor(withAlpha(accentCol, 150));
            r.set(w - pad - dp(16f), pad - dp(1f), w - pad, pad + dp(6f));
            c.drawRoundRect(r, dp(3f), dp(3f), p);

            // Two media row skeleton rectangles
            for (int i = 0; i < 2; i++) {
                float top = pad + dp(13f) + i * dp(18f);
                p.setStyle(Paint.Style.FILL);
                p.setColor(Color.alpha(cardCol) < 80 ? withAlpha(Color.WHITE, 28) : cardCol);
                r.set(pad, top, w - pad, top + dp(14f));
                c.drawRoundRect(r, dp(4f), dp(4f), p);
                p.setStyle(Paint.Style.STROKE);
                p.setColor(withAlpha(borderCol, 150));
                c.drawRoundRect(r, dp(4f), dp(4f), p);

                p.setStyle(Paint.Style.FILL);
                p.setColor(withAlpha(accentCol, 165));
                r.set(pad + dp(4f), top + dp(4f), pad + dp(12f), top + dp(10f));
                c.drawRoundRect(r, dp(2f), dp(2f), p);

                p.setColor(withAlpha(contrastTextOn(bgCol) == Color.WHITE ? Color.WHITE : Color.BLACK, 130));
                r.set(pad + dp(16f), top + dp(5f), pad + dp(16f) + (i == 0 ? w * 0.42f : w * 0.30f), top + dp(8.5f));
                c.drawRoundRect(r, dp(1.5f), dp(1.5f), p);
            }

            // Bottom dock pill + nav dots
            float dockTop = h - pad - dp(11f);
            p.setStyle(Paint.Style.FILL);
            p.setColor(withAlpha(cardCol, 220));
            r.set(pad, dockTop, w - pad, h - pad + dp(2f));
            c.drawRoundRect(r, dp(5f), dp(5f), p);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(withAlpha(borderCol, 170));
            c.drawRoundRect(r, dp(5f), dp(5f), p);

            p.setStyle(Paint.Style.FILL);
            float step = (w - pad * 2f) / 4f;
            for (int d = 0; d < 4; d++) {
                p.setColor(d == 0 ? accentCol : withAlpha(borderCol, 220));
                c.drawCircle(pad + step * (d + 0.5f), (dockTop + h - pad + dp(2f)) * 0.5f,
                        d == 0 ? dp(2.4f) : dp(1.8f), p);
            }
        }
    }

    /** 2-column Visual UI & Themes dialog with mode quick-filters and wireframe previews. */
    public static void showThemeWireframeDialog(
            final Activity activity,
            final SettingsStore settings,
            final Runnable onApplied) {
        final AlertDialog[] dlgRef = new AlertDialog[1];
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(borderedRectPx(
                activity, BG_MODAL, blendColor(BORDER_SUBTLE, ACCENT, 0.32f), 1, 20));
        int p = dp(activity, 16);
        root.setPadding(p, p, p, p);

        TextView title = new TextView(activity);
        title.setText("UI & Themes");
        title.setTextSize(18);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(TEXT_PRIMARY);
        root.addView(title);

        TextView sub = new TextView(activity);
        sub.setText("Visual theme previews — tap any card to apply across iPlay");
        sub.setTextSize(12);
        sub.setTextColor(TEXT_SECONDARY);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(activity, 2);
        sLp.bottomMargin = dp(activity, 10);
        sub.setLayoutParams(sLp);
        root.addView(sub);

        // Quick Theme Mode strip: All | AMOLED | Dark | Light (matching screenshot #8)
        final int[] filterMode = {0}; // 0=All, 1=AMOLED, 2=Dark, 3=Light
        final String[] fNames = {"All (" + SettingsStore.THEMES.length + ")", "AMOLED", "Dark", "Light"};
        final TextView[] fPills = new TextView[4];
        LinearLayout fRow = new LinearLayout(activity);
        fRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams frLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        frLp.bottomMargin = dp(activity, 10);
        fRow.setLayoutParams(frLp);

        ScrollView scroll = new ScrollView(activity);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 370)));
        final LinearLayout grid = new LinearLayout(activity);
        grid.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(grid);

        final Runnable populateGrid = new Runnable() {
            @Override public void run() {
                grid.removeAllViews();
                String activeTheme = settings.getTheme();
                java.util.List<String> shown = new java.util.ArrayList<>();
                for (String t : SettingsStore.THEMES) {
                    boolean isAmoled = SettingsStore.THEME_DARK_BLACK_AMOLED.equals(t) || SettingsStore.THEME_AMOLED.equals(t);
                    boolean isLight = SettingsStore.THEME_LIGHT.equals(t) || SettingsStore.THEME_LAVENDER.equals(t);
                    if (filterMode[0] == 1 && !isAmoled) continue;
                    if (filterMode[0] == 2 && isLight) continue;
                    if (filterMode[0] == 3 && !isLight) continue;
                    shown.add(t);
                }
                for (int i = 0; i < shown.size(); i += 2) {
                    LinearLayout row = new LinearLayout(activity);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rLp.bottomMargin = dp(activity, 8);
                    row.setLayoutParams(rLp);
                    for (int c = 0; c < 2; c++) {
                        int idx = i + c;
                        if (idx >= shown.size()) {
                            View spacer = new View(activity);
                            LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(0, 1, 1f);
                            spLp.leftMargin = dp(activity, 8);
                            spacer.setLayoutParams(spLp);
                            row.addView(spacer);
                            continue;
                        }
                        final String themeName = shown.get(idx);
                        boolean isSel = themeName.equals(activeTheme);
                        int[] pal = resolvePalette(themeName);

                        LinearLayout card = new LinearLayout(activity);
                        card.setOrientation(LinearLayout.VERTICAL);
                        card.setBackground(borderedRectPx(
                                activity,
                                isSel ? blendColor(BG_ELEVATED, pal[5], 0.14f) : BG_ELEVATED,
                                isSel ? Color.WHITE : BORDER_SUBTLE, isSel ? 2 : 1, 14));
                        int cp = dp(activity, 9);
                        card.setPadding(cp, cp, cp, cp);
                        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                        if (c == 1) cLp.leftMargin = dp(activity, 8);
                        card.setLayoutParams(cLp);

                        ThemeWireframeView preview = new ThemeWireframeView(activity, pal);
                        preview.setLayoutParams(new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 76)));
                        card.addView(preview);

                        LinearLayout lblRow = new LinearLayout(activity);
                        lblRow.setOrientation(LinearLayout.HORIZONTAL);
                        lblRow.setGravity(Gravity.CENTER_VERTICAL);
                        LinearLayout.LayoutParams lrLp = new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        lrLp.topMargin = dp(activity, 7);
                        lblRow.setLayoutParams(lrLp);

                        TextView nameTv = new TextView(activity);
                        nameTv.setText(themeName);
                        nameTv.setTextSize(12);
                        nameTv.setTypeface(null, isSel ? Typeface.BOLD : Typeface.NORMAL);
                        nameTv.setTextColor(TEXT_PRIMARY);
                        nameTv.setSingleLine(true);
                        nameTv.setEllipsize(TextUtils.TruncateAt.END);
                        nameTv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                        lblRow.addView(nameTv);

                        if (isSel) {
                            TextView chk = new TextView(activity);
                            chk.setText("✓");
                            chk.setTextSize(13);
                            chk.setTypeface(null, Typeface.BOLD);
                            chk.setTextColor(pal[5]);
                            lblRow.addView(chk);
                        }
                        card.addView(lblRow);

                        card.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                settings.setTheme(themeName);
                                applyTheme(activity);
                                if (dlgRef[0] != null) dlgRef[0].dismiss();
                                if (onApplied != null) onApplied.run();
                            }
                        });
                        row.addView(card);
                    }
                    grid.addView(row);
                }
            }
        };

        for (int i = 0; i < fNames.length; i++) {
            final int mIdx = i;
            TextView pill = makePill(activity, fNames[i], filterMode[0] == i);
            pill.setTextSize(11);
            pill.setSingleLine(true);
            pill.setPadding(dp(activity, 4), dp(activity, 6), dp(activity, 4), dp(activity, 6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = dp(activity, 5);
            pill.setLayoutParams(lp);
            fPills[i] = pill;
            pill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    filterMode[0] = mIdx;
                    for (int k = 0; k < fPills.length; k++) {
                        boolean sel = k == mIdx;
                        if (sel) {
                            boolean light = isLightTheme(activity);
                            int pillBg = light ? Color.parseColor("#0F172A") : Color.parseColor("#F1F5F9");
                            fPills[k].setTextColor(light ? Color.WHITE : Color.parseColor("#0A0A0D"));
                            fPills[k].setTypeface(null, Typeface.BOLD);
                            fPills[k].setAlpha(1f);
                            GradientDrawable activeBg = new GradientDrawable();
                            activeBg.setColor(pillBg);
                            activeBg.setCornerRadius(dp(activity, 18));
                            fPills[k].setBackground(wrapRipple(activity, activeBg, 18));
                            fPills[k].setElevation(0f);
                        } else {
                            fPills[k].setTextColor(TEXT_PRIMARY);
                            fPills[k].setTypeface(null, Typeface.NORMAL);
                            fPills[k].setAlpha(0.84f);
                            fPills[k].setBackground(borderedRectPx(activity, BG_ELEVATED, BORDER_SUBTLE, 1, 18));
                            fPills[k].setElevation(0f);
                        }
                    }
                    populateGrid.run();
                }
            });
            fRow.addView(pill);
        }
        root.addView(fRow);
        populateGrid.run();
        root.addView(scroll);

        AlertDialog dlg = new AlertDialog.Builder(activity).setView(root).create();
        dlgRef[0] = dlg;
        dlg.show();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        root.setAlpha(0f);
        root.setScaleX(0.95f);
        root.setScaleY(0.95f);
        root.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    /** Crisp custom-drawn vector Settings cogwheel icon (replaces system ⚙ emoji cleanly). */
    public static Drawable makeSettingsGearDrawable(Context ctx, int sizeDp, int color) {
        return new SettingsGearDrawable(ctx, sizeDp, color);
    }

    /** Google-style compact voice/waveform icon drawn as a crisp vector. */
    public static Drawable makeVoiceDrawable(Context ctx, int sizeDp, int color) {
        return new VoiceDrawable(ctx, sizeDp, color);
    }

    public static Drawable makeSearchDrawable(Context ctx, int sizeDp, int color) {
        return new SearchDrawable(ctx, sizeDp, color);
    }

    public static Drawable makeRefreshDrawable(Context ctx, int sizeDp, int color) {
        return new RefreshDrawable(ctx, sizeDp, color);
    }

    /** Crisp cute two-people duo icon (emoji-style silhouettes) for Music Share, with optional live dot. */
    public static Drawable makeMusicShareDrawable(Context ctx, int sizeDp, int color, boolean active) {
        return new MusicShareDuoDrawable(ctx, sizeDp, color, active);
    }

    private static final class MusicShareDuoDrawable extends Drawable {
        private final int sizePx;
        private final int baseColor;
        private final boolean active;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF oval = new RectF();

        MusicShareDuoDrawable(Context ctx, int sizeDp, int color, boolean active) {
            float d = ctx.getResources().getDisplayMetrics().density;
            sizePx = Math.round(sizeDp * d);
            baseColor = color;
            this.active = active;
        }
        @Override public int getIntrinsicWidth() { return sizePx; }
        @Override public int getIntrinsicHeight() { return sizePx; }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public void draw(Canvas canvas) {
            int w = getBounds().width() > 0 ? getBounds().width() : sizePx;
            int h = getBounds().height() > 0 ? getBounds().height() : sizePx;
            float s = Math.min(w, h);
            float ox = (w - s) * 0.5f;
            float oy = (h - s) * 0.5f;

            // Back/right person (slightly softer tint so two distinct people pop cleanly)
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(withAlpha(baseColor, 170));
            canvas.drawCircle(ox + s * 0.68f, oy + s * 0.36f, s * 0.145f, paint);
            oval.set(ox + s * 0.48f, oy + s * 0.54f, ox + s * 0.89f, oy + s * 0.90f);
            canvas.drawArc(oval, 180f, 180f, true, paint);

            // Front/left person (full crisp color)
            paint.setColor(baseColor);
            canvas.drawCircle(ox + s * 0.35f, oy + s * 0.33f, s * 0.165f, paint);
            oval.set(ox + s * 0.11f, oy + s * 0.52f, ox + s * 0.60f, oy + s * 0.92f);
            canvas.drawArc(oval, 180f, 180f, true, paint);

            // Tiny music-share note spark above right shoulder
            paint.setColor(active ? Color.rgb(34, 197, 94) : ACCENT);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(ox + s * 0.78f, oy + s * 0.21f, s * 0.085f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.5f, s * 0.06f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawLine(ox + s * 0.85f, oy + s * 0.21f, ox + s * 0.85f, oy + s * 0.04f, paint);
        }
    }

    private static final class VoiceDrawable extends Drawable {
        private final int sizePx;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        VoiceDrawable(Context ctx, int sizeDp, int color) {
            float d = ctx.getResources().getDisplayMetrics().density;
            sizePx = Math.round(sizeDp * d);
            paint.setColor(color);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }
        @Override public int getIntrinsicWidth() { return sizePx; }
        @Override public int getIntrinsicHeight() { return sizePx; }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public void draw(Canvas canvas) {
            int w = getBounds().width() > 0 ? getBounds().width() : sizePx;
            int h = getBounds().height() > 0 ? getBounds().height() : sizePx;
            float cx = w * 0.5f;
            float cy = h * 0.48f;
            float s = Math.min(w, h);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, s * 0.075f));
            float[] left = {-0.30f, -0.18f};
            float[] right = {0.18f, 0.30f};
            for (int i = 0; i < left.length; i++) {
                canvas.drawLine(cx + left[i] * s, cy - s * 0.18f,
                        cx + left[i] * s, cy + s * 0.18f, paint);
                canvas.drawLine(cx + right[i] * s, cy - s * 0.18f,
                        cx + right[i] * s, cy + s * 0.18f, paint);
            }
            canvas.drawLine(cx, cy - s * 0.34f, cx, cy + s * 0.34f, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(cx - s * 0.10f, cy - s * 0.24f,
                    cx + s * 0.10f, cy + s * 0.24f, s * 0.10f, s * 0.10f, paint);
        }
    }

    private static final class SearchDrawable extends Drawable {
        private final int sizePx;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        SearchDrawable(Context ctx, int sizeDp, int color) {
            float d = ctx.getResources().getDisplayMetrics().density;
            sizePx = Math.round(sizeDp * d);
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, sizeDp * d * 0.11f));
            paint.setStrokeCap(Paint.Cap.ROUND);
        }
        @Override public int getIntrinsicWidth() { return sizePx; }
        @Override public int getIntrinsicHeight() { return sizePx; }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public void draw(Canvas canvas) {
            int w = getBounds().width() > 0 ? getBounds().width() : sizePx;
            int h = getBounds().height() > 0 ? getBounds().height() : sizePx;
            float s = Math.min(w, h);
            canvas.drawCircle(w * 0.43f, h * 0.43f, s * 0.27f, paint);
            canvas.drawLine(w * 0.62f, h * 0.62f, w * 0.82f, h * 0.82f, paint);
        }
    }

    private static final class RefreshDrawable extends Drawable {
        private final int sizePx;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arcRect = new RectF();
        private final android.graphics.Path arrowPath = new android.graphics.Path();
        RefreshDrawable(Context ctx, int sizeDp, int color) {
            float d = ctx.getResources().getDisplayMetrics().density;
            sizePx = Math.round(sizeDp * d);
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, sizeDp * d * 0.10f));
            paint.setStrokeCap(Paint.Cap.ROUND);
        }
        @Override public int getIntrinsicWidth() { return sizePx; }
        @Override public int getIntrinsicHeight() { return sizePx; }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public void draw(Canvas canvas) {
            int w = getBounds().width() > 0 ? getBounds().width() : sizePx;
            int h = getBounds().height() > 0 ? getBounds().height() : sizePx;
            paint.setStyle(Paint.Style.STROKE);
            arcRect.set(w * 0.16f, h * 0.16f, w * 0.84f, h * 0.84f);
            canvas.drawArc(arcRect, 35f, 270f, false, paint);
            paint.setStyle(Paint.Style.FILL);
            arrowPath.reset();
            arrowPath.moveTo(w * 0.82f, h * 0.20f);
            arrowPath.lineTo(w * 0.82f, h * 0.38f);
            arrowPath.lineTo(w * 0.64f, h * 0.38f);
            arrowPath.close();
            canvas.drawPath(arrowPath, paint);
        }
    }

    private static final class SettingsGearDrawable extends Drawable {
        private final int sizePx;
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path gearPath = new android.graphics.Path();
        private int cachedW = -1;
        private int cachedH = -1;

        SettingsGearDrawable(Context ctx, int sizeDp, int color) {
            float d = ctx.getResources().getDisplayMetrics().density;
            this.sizePx = Math.round(sizeDp * d);
            stroke.setColor(color);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeJoin(Paint.Join.ROUND);
        }

        private void buildGearPath(float cx, float cy, float u) {
            gearPath.reset();
            // Crisp YouTube / Material 3 style 6-tooth outline cogwheel
            int teeth = 6;
            float rOuter = u * 0.94f;
            float rMid = u * 0.79f;
            float rValley = u * 0.65f;
            double step = (Math.PI * 2.0) / teeth;
            double offset = -Math.PI / 2.0;

            for (int i = 0; i < teeth; i++) {
                double base = offset + i * step;
                double t0 = base - step * 0.125;
                double t1 = base + step * 0.125;
                double s0 = base + step * 0.215;
                double vMid = base + step * 0.50;
                double s1 = base + step * 0.785;
                double nextT0 = offset + (i + 1) * step - step * 0.125;

                float xt0 = cx + (float) (Math.cos(t0) * rOuter);
                float yt0 = cy + (float) (Math.sin(t0) * rOuter);
                float xt1 = cx + (float) (Math.cos(t1) * rOuter);
                float yt1 = cy + (float) (Math.sin(t1) * rOuter);

                float xcOut1 = cx + (float) (Math.cos(t1 + step * 0.04) * rMid);
                float ycOut1 = cy + (float) (Math.sin(t1 + step * 0.04) * rMid);
                float xs0 = cx + (float) (Math.cos(s0) * rValley);
                float ys0 = cy + (float) (Math.sin(s0) * rValley);

                float xvMid = cx + (float) (Math.cos(vMid) * (rValley * 0.99f));
                float yvMid = cy + (float) (Math.sin(vMid) * (rValley * 0.99f));
                float xs1 = cx + (float) (Math.cos(s1) * rValley);
                float ys1 = cy + (float) (Math.sin(s1) * rValley);

                float xcOut2 = cx + (float) (Math.cos(nextT0 - step * 0.04) * rMid);
                float ycOut2 = cy + (float) (Math.sin(nextT0 - step * 0.04) * rMid);
                float xnt0 = cx + (float) (Math.cos(nextT0) * rOuter);
                float ynt0 = cy + (float) (Math.sin(nextT0) * rOuter);

                if (i == 0) {
                    gearPath.moveTo(xt0, yt0);
                }
                gearPath.lineTo(xt1, yt1);
                gearPath.quadTo(xcOut1, ycOut1, xs0, ys0);
                gearPath.quadTo(xvMid, yvMid, xs1, ys1);
                gearPath.quadTo(xcOut2, ycOut2, xnt0, ynt0);
            }
            gearPath.close();
        }

        @Override public int getIntrinsicWidth() { return sizePx; }
        @Override public int getIntrinsicHeight() { return sizePx; }
        @Override public void setAlpha(int alpha) { stroke.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { stroke.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

        @Override
        public void draw(Canvas canvas) {
            int w = getBounds().width() > 0 ? getBounds().width() : sizePx;
            int h = getBounds().height() > 0 ? getBounds().height() : sizePx;
            float cx = w * 0.5f;
            float cy = h * 0.5f;
            float u = Math.min(w, h) * 0.44f;
            stroke.setStrokeWidth(Math.max(1.8f, Math.min(w, h) * 0.088f));
            if (w != cachedW || h != cachedH) {
                cachedW = w;
                cachedH = h;
                buildGearPath(cx, cy, u);
            }
            canvas.drawPath(gearPath, stroke);
            canvas.drawCircle(cx, cy, u * 0.31f, stroke);
        }
    }

    /**
     * Attaches a crisp D-pad / TV focus ring overlay via Foreground drawable and subtle scale-up
     * without disturbing the view's existing background styling.
     */
    public static void attachTvFocusHighlight(final View view, final int radiusDp) {
        if (view == null) return;
        view.setFocusable(true);
        view.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    int ringColor = isLightTheme(v.getContext())
                            ? Color.parseColor("#0F172A")
                            : Color.parseColor("#F1F5F9");
                    GradientDrawable ring = new GradientDrawable();
                    ring.setColor(withAlpha(ringColor, 26));
                    ring.setCornerRadius(dp(v.getContext(), radiusDp));
                    ring.setStroke(dp(v.getContext(), 2), withAlpha(ringColor, 220));
                    v.setForeground(ring);
                } else {
                    v.setForeground(null);
                }
                v.animate().cancel();
                v.animate().scaleX(hasFocus ? 1.03f : 1.0f)
                        .scaleY(hasFocus ? 1.03f : 1.0f)
                        .translationZ(hasFocus ? dp(v.getContext(), 4) : 0f)
                        .setDuration(130)
                        .setInterpolator(new DecelerateInterpolator()).start();
            }
        });
    }

    /**
     * Explicit high-contrast Switch styling guaranteed readable across Light, Dark,
     * pure black AMOLED, and One UI high-contrast / monochrome display modes (#45).
     */
    public static void styleHighContrastSwitch(android.widget.Switch sw, Context ctx) {
        if (sw == null || ctx == null) return;
        boolean light = isLightTheme(ctx);
        int onTrack = light ? Color.parseColor("#0F172A") : ACCENT;
        try {
            sw.setShowText(false);
            sw.setSplitTrack(false);

            GradientDrawable onThumbDr = new GradientDrawable();
            onThumbDr.setShape(GradientDrawable.OVAL);
            onThumbDr.setColor(Color.WHITE);
            onThumbDr.setStroke(dp(ctx, 1), withAlpha(onTrack, 120));
            onThumbDr.setSize(dp(ctx, 22), dp(ctx, 22));

            GradientDrawable offThumbDr = new GradientDrawable();
            offThumbDr.setShape(GradientDrawable.OVAL);
            offThumbDr.setColor(light ? Color.WHITE : Color.parseColor("#E2E8F0"));
            offThumbDr.setStroke(dp(ctx, 1), light ? Color.parseColor("#64748B") : Color.parseColor("#475569"));
            offThumbDr.setSize(dp(ctx, 22), dp(ctx, 22));

            StateListDrawable thumbList = new StateListDrawable();
            thumbList.addState(new int[]{android.R.attr.state_checked}, onThumbDr);
            thumbList.addState(new int[]{}, offThumbDr);
            sw.setThumbDrawable(thumbList);
            sw.setThumbTintList(null);

            GradientDrawable onTrackDr = new GradientDrawable();
            onTrackDr.setShape(GradientDrawable.RECTANGLE);
            onTrackDr.setCornerRadius(dp(ctx, 14));
            onTrackDr.setColor(onTrack);
            onTrackDr.setStroke(dp(ctx, 1), light ? blendColor(onTrack, Color.BLACK, 0.25f) : withAlpha(Color.WHITE, 180));
            onTrackDr.setSize(dp(ctx, 48), dp(ctx, 26));

            GradientDrawable offTrackDr = new GradientDrawable();
            offTrackDr.setShape(GradientDrawable.RECTANGLE);
            offTrackDr.setCornerRadius(dp(ctx, 14));
            offTrackDr.setColor(light ? Color.parseColor("#E2E8F0") : Color.parseColor("#1E293B"));
            offTrackDr.setStroke(dp(ctx, 1), light ? Color.parseColor("#475569") : Color.parseColor("#64748B"));
            offTrackDr.setSize(dp(ctx, 48), dp(ctx, 26));

            StateListDrawable trackList = new StateListDrawable();
            trackList.addState(new int[]{android.R.attr.state_checked}, onTrackDr);
            trackList.addState(new int[]{}, offTrackDr);
            sw.setTrackDrawable(trackList);
            sw.setTrackTintList(null);
            sw.setMinimumWidth(dp(ctx, 50));
            sw.setMinimumHeight(dp(ctx, 30));
        } catch (Throwable ignored) {}
    }
}
