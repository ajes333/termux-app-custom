package com.termux.app.custom;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.drawerlayout.widget.DrawerLayout;

import com.termux.app.TermuxActivity;
import com.termux.app.terminal.TermuxTerminalSessionClient;
import com.termux.app.terminal.TermuxTerminalViewClient;
import com.termux.shared.termux.TermuxConstants;
import com.termux.terminal.TerminalSession;
import com.termux.view.TerminalView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Rezmux Core Studio Engine:
 * - Native 60fps Live Wallpaper + Scale Mode + Color Tint Overlay
 * - Floating Quick-Access Pill ("RZ") on live terminal screen (toggleable)
 * - Live Colors / 8 Rezmux Theme Presets / Live Text Size / Cursor Style / Custom Font
 * - 1-Click Extra Keys Presets & Quick Shell Commands
 *
 * Hasil modif tampilan & GUI saja tanpa mengubah core Termux.
 * Developer Termux asli: Fredrik Fornwall & Termux Team (https://github.com/termux/termux-app, GPLv3).
 */
public final class CustomThemeManager {

    private static final String PREFS_NAME = "rezmux_custom_theme";
    private static final String KEY_BG_ENABLED = "bg_enabled";
    private static final String KEY_BG_DIM = "bg_dim";
    private static final String KEY_BG_SCALE = "bg_scale";
    private static final String KEY_OVERLAY_TINT = "overlay_tint";
    private static final String KEY_TOOLBAR_DIM = "toolbar_dim";
    private static final String KEY_COLORS_ENABLED = "colors_enabled";
    private static final String KEY_TEXT_COLOR = "text_color";
    private static final String KEY_BG_COLOR = "bg_color";
    private static final String KEY_CURSOR_COLOR = "cursor_color";
    private static final String KEY_CURSOR_STYLE = "cursor_style";
    private static final String KEY_PRESET_NAME = "preset_name";
    private static final String KEY_FONT_NAME = "font_name";
    private static final String KEY_QUICK_PILL = "quick_pill";
    private static final String KEY_EXTRA_KEYS_PRESET = "extra_keys_preset";
    private static final String KEY_COLOR_REV = "color_rev";

    private static final String TAG_BG_IMAGE = "rezmux_bg_image";
    private static final String TAG_BG_DIM = "rezmux_bg_dim";
    private static final String TAG_QUICK_PILL = "rezmux_quick_pill";
    private static final String BG_FILENAME = "rezmux_bg.jpg";

    private static WeakReference<TermuxActivity> sActiveActivity = new WeakReference<>(null);
    private static Bitmap sCachedBitmap = null;
    private static long sCachedStamp = -1L;
    private static int sLastAppliedColorRev = -1;

    private CustomThemeManager() {
    }

    public static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static File getBackgroundFile(Context ctx) {
        return new File(ctx.getApplicationContext().getFilesDir(), BG_FILENAME);
    }

    public static boolean isBgEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_BG_ENABLED, false);
    }

    public static void setBgEnabled(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_BG_ENABLED, enabled).apply();
        applyLiveNow(false);
    }

    public static int getBgDim(Context ctx) {
        return prefs(ctx).getInt(KEY_BG_DIM, 55);
    }

    public static void setBgDim(Context ctx, int dimPercent) {
        int clamped = Math.max(0, Math.min(95, dimPercent));
        prefs(ctx).edit().putInt(KEY_BG_DIM, clamped).apply();
        applyLiveNow(false);
    }

    public static int getBgScale(Context ctx) {
        return prefs(ctx).getInt(KEY_BG_SCALE, 0);
    }

    public static void setBgScale(Context ctx, int mode) {
        prefs(ctx).edit().putInt(KEY_BG_SCALE, mode == 1 ? 1 : 0).apply();
        applyLiveNow(false);
    }

    public static String getOverlayTint(Context ctx) {
        return prefs(ctx).getString(KEY_OVERLAY_TINT, "#000000");
    }

    public static void setOverlayTint(Context ctx, String hex) {
        prefs(ctx).edit().putString(KEY_OVERLAY_TINT, normalizeHex(hex, "#000000")).apply();
        applyLiveNow(false);
    }

    public static int getToolbarDim(Context ctx) {
        return prefs(ctx).getInt(KEY_TOOLBAR_DIM, 55);
    }

    public static void setToolbarDim(Context ctx, int dimPercent) {
        int clamped = Math.max(0, Math.min(100, dimPercent));
        prefs(ctx).edit().putInt(KEY_TOOLBAR_DIM, clamped).apply();
        applyLiveNow(false);
    }

    public static boolean isQuickPillEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_QUICK_PILL, true);
    }

    public static void setQuickPillEnabled(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_QUICK_PILL, enabled).apply();
        applyLiveNow(false);
    }

    public static boolean isColorsEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_COLORS_ENABLED, false);
    }

    public static void setColorsEnabled(Context ctx, boolean enabled) {
        SharedPreferences p = prefs(ctx);
        int nextRev = p.getInt(KEY_COLOR_REV, 0) + 1;
        p.edit()
            .putBoolean(KEY_COLORS_ENABLED, enabled)
            .putInt(KEY_COLOR_REV, nextRev)
            .apply();
        writeColorsProperties(
            enabled,
            getTextColor(ctx),
            getBgColor(ctx),
            getCursorColor(ctx),
            null
        );
        applyLiveNow(true);
    }

    public static String getTextColor(Context ctx) {
        return prefs(ctx).getString(KEY_TEXT_COLOR, "#E0F7FA");
    }

    public static String getBgColor(Context ctx) {
        return prefs(ctx).getString(KEY_BG_COLOR, "#0A0E1A");
    }

    public static String getCursorColor(Context ctx) {
        return prefs(ctx).getString(KEY_CURSOR_COLOR, "#00E5FF");
    }

    public static String getCursorStyle(Context ctx) {
        return prefs(ctx).getString(KEY_CURSOR_STYLE, "block");
    }

    public static String getPresetName(Context ctx) {
        return prefs(ctx).getString(KEY_PRESET_NAME, "Rezmux Cyber");
    }

    public static String getFontName(Context ctx) {
        return prefs(ctx).getString(KEY_FONT_NAME, "Default Monospace");
    }

    public static String getExtraKeysPreset(Context ctx) {
        return prefs(ctx).getString(KEY_EXTRA_KEYS_PRESET, "Default");
    }

    public static boolean isStrictHex6(String raw) {
        if (raw == null) return false;
        String s = raw.trim();
        if (s.length() != 7 || s.charAt(0) != '#') return false;
        for (int i = 1; i < 7; i++) {
            char c = s.charAt(i);
            boolean ok = (c >= '0' && c <= '9')
                || (c >= 'a' && c <= 'f')
                || (c >= 'A' && c <= 'F');
            if (!ok) return false;
        }
        return true;
    }

    public static String normalizeHex(String raw, String fallback) {
        if (raw == null) return fallback;
        String s = raw.trim();
        if (!s.startsWith("#")) s = "#" + s;
        if (s.length() == 4) {
            char r = s.charAt(1);
            char g = s.charAt(2);
            char b = s.charAt(3);
            s = "#" + r + r + g + g + b + b;
        }
        try {
            Color.parseColor(s);
            return s.toUpperCase();
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    public static int parseColorSafe(String hex, int fallback) {
        try {
            return Color.parseColor(normalizeHex(hex, "#FFFFFF"));
        } catch (Throwable t) {
            return fallback;
        }
    }

    public static void saveColors(
        Context ctx,
        boolean enabled,
        String textHex,
        String bgHex,
        String cursorHex,
        String presetName,
        String extraAnsiBlock
    ) {
        String fg = normalizeHex(textHex, "#E0F7FA");
        String bg = normalizeHex(bgHex, "#0A0E1A");
        String cur = normalizeHex(cursorHex, "#00E5FF");

        SharedPreferences p = prefs(ctx);
        int nextRev = p.getInt(KEY_COLOR_REV, 0) + 1;
        p.edit()
            .putBoolean(KEY_COLORS_ENABLED, enabled)
            .putString(KEY_TEXT_COLOR, fg)
            .putString(KEY_BG_COLOR, bg)
            .putString(KEY_CURSOR_COLOR, cur)
            .putString(KEY_PRESET_NAME, presetName != null ? presetName : "Custom")
            .putInt(KEY_COLOR_REV, nextRev)
            .apply();

        writeColorsProperties(enabled, fg, bg, cur, extraAnsiBlock);
        applyLiveNow(true);
    }

    private static void writeColorsProperties(
        boolean enabled,
        String fg,
        String bg,
        String cur,
        String extraAnsiBlock
    ) {
        try {
            File file = TermuxConstants.TERMUX_COLOR_PROPERTIES_FILE;
            File dir = file.getParentFile();
            if (dir != null && !dir.exists()) {
                dir.mkdirs();
            }
            if (!enabled) {
                if (file.exists()) {
                    file.delete();
                }
                return;
            }
            StringBuilder sb = new StringBuilder();
            sb.append("# Generated by Rezmux Studio\n");
            sb.append("# Developer Termux asli: Fredrik Fornwall & Termux Team\n");
            sb.append("foreground=").append(fg).append("\n");
            sb.append("background=").append(bg).append("\n");
            sb.append("cursor=").append(cur).append("\n");
            if (extraAnsiBlock != null && !extraAnsiBlock.trim().isEmpty()) {
                sb.append(extraAnsiBlock.trim()).append("\n");
            }
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(sb.toString().getBytes(StandardCharsets.UTF_8));
                fos.flush();
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Perbarui satu key di ~/.termux/termux.properties tanpa merusak baris lain milik user.
     */
    private static void upsertTermuxProperty(String key, String value) {
        try {
            File file = TermuxConstants.TERMUX_PROPERTIES_PRIMARY_FILE;
            File dir = file.getParentFile();
            if (dir != null && !dir.exists()) dir.mkdirs();

            List<String> lines = new ArrayList<>();
            boolean replaced = false;
            if (file.isFile()) {
                try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        String trimmed = line.trim();
                        if (!trimmed.startsWith("#") && trimmed.startsWith(key)) {
                            int eq = trimmed.indexOf('=');
                            if (eq > 0 && trimmed.substring(0, eq).trim().equals(key)) {
                                if (!replaced) {
                                    lines.add(key + " = " + value);
                                    replaced = true;
                                }
                                continue;
                            }
                        }
                        lines.add(line);
                    }
                }
            }
            if (!replaced) {
                lines.add(key + " = " + value);
            }

            StringBuilder sb = new StringBuilder();
            for (String l : lines) {
                sb.append(l).append('\n');
            }
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(sb.toString().getBytes(StandardCharsets.UTF_8));
                fos.flush();
            }
        } catch (Throwable ignored) {
        }
    }

    public static void setCursorStyle(Context ctx, String style) {
        String clean = "bar".equals(style) ? "bar" : ("underline".equals(style) ? "underline" : "block");
        prefs(ctx).edit().putString(KEY_CURSOR_STYLE, clean).apply();
        upsertTermuxProperty("terminal-cursor-style", clean);
        reloadLiveStyling();
    }

    public static void applyExtraKeysPreset(Context ctx, String presetName, String extraKeysValue) {
        prefs(ctx).edit().putString(KEY_EXTRA_KEYS_PRESET, presetName).apply();
        upsertTermuxProperty("extra-keys", extraKeysValue);
        reloadLiveStyling();
    }

    public static void adjustFontSizeLive(final boolean increase) {
        final TermuxActivity activity = sActiveActivity.get();
        if (activity == null || activity.isFinishing()) return;
        activity.runOnUiThread(() -> {
            try {
                TermuxTerminalViewClient vc = activity.getTermuxTerminalViewClient();
                if (vc != null) {
                    vc.changeFontSize(increase);
                }
            } catch (Throwable ignored) {
            }
        });
    }

    public static void sendQuickCommand(final String command) {
        final TermuxActivity activity = sActiveActivity.get();
        if (activity == null || activity.isFinishing()) return;
        activity.runOnUiThread(() -> {
            try {
                TerminalSession session = activity.getCurrentSession();
                if (session != null && session.isRunning()) {
                    session.write(command);
                }
            } catch (Throwable ignored) {
            }
        });
    }

    public static void reloadLiveStyling() {
        final TermuxActivity activity = sActiveActivity.get();
        if (activity == null || activity.isFinishing()) return;
        activity.runOnUiThread(() -> {
            try {
                activity.reloadActivityStyling();
                applyBackgroundOverlay(activity);
                TerminalView tv = activity.getTerminalView();
                if (tv != null) {
                    tv.invalidate();
                    tv.postInvalidate();
                }
            } catch (Throwable ignored) {
            }
        });
    }

    public static boolean importBackgroundFromUri(Context ctx, Uri uri) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in1 = ctx.getContentResolver().openInputStream(uri)) {
                if (in1 == null) return false;
                BitmapFactory.decodeStream(in1, null, bounds);
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false;

            int sample = 1;
            int maxDim = 2160;
            while ((bounds.outWidth / sample) > maxDim || (bounds.outHeight / sample) > maxDim) {
                sample *= 2;
            }

            BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
            decodeOpts.inSampleSize = sample;
            Bitmap bmp;
            try (InputStream in2 = ctx.getContentResolver().openInputStream(uri)) {
                if (in2 == null) return false;
                bmp = BitmapFactory.decodeStream(in2, null, decodeOpts);
            }
            if (bmp == null) return false;

            File outFile = getBackgroundFile(ctx);
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                bmp.compress(Bitmap.CompressFormat.JPEG, 92, fos);
                fos.flush();
            }
            sCachedBitmap = bmp;
            sCachedStamp = outFile.lastModified();
            prefs(ctx).edit().putBoolean(KEY_BG_ENABLED, true).apply();
            applyLiveNow(false);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void clearBackground(Context ctx) {
        try {
            File f = getBackgroundFile(ctx);
            if (f.exists()) f.delete();
        } catch (Throwable ignored) {
        }
        sCachedBitmap = null;
        sCachedStamp = -1L;
        prefs(ctx).edit().putBoolean(KEY_BG_ENABLED, false).apply();
        applyLiveNow(true);
    }

    public static Bitmap loadBackgroundBitmap(Context ctx) {
        try {
            File f = getBackgroundFile(ctx);
            if (!f.exists() || f.length() == 0) {
                sCachedBitmap = null;
                sCachedStamp = -1L;
                return null;
            }
            long stamp = f.lastModified();
            if (sCachedBitmap != null && !sCachedBitmap.isRecycled() && sCachedStamp == stamp) {
                return sCachedBitmap;
            }
            Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath());
            if (bmp != null) {
                sCachedBitmap = bmp;
                sCachedStamp = stamp;
            }
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    public static boolean importFontFromUri(Context ctx, Uri uri, String displayName) {
        try {
            File dest = TermuxConstants.TERMUX_FONT_FILE;
            File dir = dest.getParentFile();
            if (dir != null && !dir.exists()) dir.mkdirs();

            File tmp = new File(ctx.getCacheDir(), "test_font.ttf");
            try (InputStream in = ctx.getContentResolver().openInputStream(uri);
                 FileOutputStream fos = new FileOutputStream(tmp)) {
                if (in == null) return false;
                byte[] buf = new byte[8192];
                int n;
                long total = 0;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > 20 * 1024 * 1024) {
                        tmp.delete();
                        return false;
                    }
                    fos.write(buf, 0, n);
                }
                fos.flush();
            }

            Typeface tf = Typeface.createFromFile(tmp);
            if (tf == null) {
                tmp.delete();
                return false;
            }

            try (InputStream in2 = new FileInputStream(tmp);
                 FileOutputStream fos2 = new FileOutputStream(dest)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in2.read(buf)) > 0) {
                    fos2.write(buf, 0, n);
                }
                fos2.flush();
            } finally {
                tmp.delete();
            }

            SharedPreferences p = prefs(ctx);
            int nextRev = p.getInt(KEY_COLOR_REV, 0) + 1;
            p.edit()
                .putString(KEY_FONT_NAME, displayName != null && !displayName.isEmpty() ? displayName : "Custom Font")
                .putInt(KEY_COLOR_REV, nextRev)
                .apply();
            applyLiveNow(true);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void resetFont(Context ctx) {
        try {
            File dest = TermuxConstants.TERMUX_FONT_FILE;
            if (dest.exists()) dest.delete();
        } catch (Throwable ignored) {
        }
        SharedPreferences p = prefs(ctx);
        int nextRev = p.getInt(KEY_COLOR_REV, 0) + 1;
        p.edit()
            .putString(KEY_FONT_NAME, "Default Monospace")
            .putInt(KEY_COLOR_REV, nextRev)
            .apply();
        applyLiveNow(true);
    }

    public static void resetAll(Context ctx) {
        try {
            File f = getBackgroundFile(ctx);
            if (f.exists()) f.delete();
            File font = TermuxConstants.TERMUX_FONT_FILE;
            if (font.exists()) font.delete();
        } catch (Throwable ignored) {
        }
        sCachedBitmap = null;
        sCachedStamp = -1L;

        SharedPreferences p = prefs(ctx);
        int nextRev = p.getInt(KEY_COLOR_REV, 0) + 1;
        p.edit()
            .putBoolean(KEY_BG_ENABLED, false)
            .putInt(KEY_BG_DIM, 55)
            .putInt(KEY_BG_SCALE, 0)
            .putString(KEY_OVERLAY_TINT, "#000000")
            .putInt(KEY_TOOLBAR_DIM, 55)
            .putBoolean(KEY_QUICK_PILL, true)
            .putBoolean(KEY_COLORS_ENABLED, false)
            .putString(KEY_TEXT_COLOR, "#E0F7FA")
            .putString(KEY_BG_COLOR, "#0A0E1A")
            .putString(KEY_CURSOR_COLOR, "#00E5FF")
            .putString(KEY_CURSOR_STYLE, "block")
            .putString(KEY_PRESET_NAME, "Default Termux")
            .putString(KEY_FONT_NAME, "Default Monospace")
            .putString(KEY_EXTRA_KEYS_PRESET, "Default")
            .putInt(KEY_COLOR_REV, nextRev)
            .apply();
        writeColorsProperties(false, "#E0F7FA", "#0A0E1A", "#00E5FF", null);
        upsertTermuxProperty("terminal-cursor-style", "block");
        reloadLiveStyling();
    }

    public static void closeLiveDrawer() {
        final TermuxActivity activity = sActiveActivity.get();
        if (activity == null || activity.isFinishing()) return;
        activity.runOnUiThread(() -> {
            try {
                DrawerLayout drawer = activity.getDrawer();
                if (drawer != null) {
                    drawer.closeDrawers();
                }
            } catch (Throwable ignored) {
            }
        });
    }

    public static void applyLiveNow(final boolean reloadColorsAndFont) {
        final TermuxActivity activity = sActiveActivity.get();
        if (activity == null || activity.isFinishing()) return;
        activity.runOnUiThread(() -> {
            try {
                if (reloadColorsAndFont) {
                    sLastAppliedColorRev = prefs(activity).getInt(KEY_COLOR_REV, 0);
                    TermuxTerminalSessionClient client = activity.getTermuxTerminalSessionClient();
                    if (client != null) {
                        client.checkForFontAndColors();
                    }
                }
                applyBackgroundOverlay(activity);

                TerminalView tv = activity.getTerminalView();
                if (tv != null) {
                    tv.invalidate();
                    tv.postInvalidate();
                }
            } catch (Throwable ignored) {
            }
        });
    }

    public static void applyToActivity(TermuxActivity activity) {
        if (activity == null) return;
        sActiveActivity = new WeakReference<>(activity);
        try {
            int rev = prefs(activity).getInt(KEY_COLOR_REV, 0);
            if (rev != sLastAppliedColorRev) {
                sLastAppliedColorRev = rev;
                TermuxTerminalSessionClient client = activity.getTermuxTerminalSessionClient();
                if (client != null) {
                    client.checkForFontAndColors();
                }
            }
            applyBackgroundOverlay(activity);
        } catch (Throwable ignored) {
        }
    }

    public static void applyBackgroundOverlay(Activity activity) {
        if (activity == null) return;
        try {
            View contentView = activity.findViewById(android.R.id.content);
            if (!(contentView instanceof FrameLayout)) return;
            FrameLayout content = (FrameLayout) contentView;

            ImageView bgImg = content.findViewWithTag(TAG_BG_IMAGE);
            View dimView = content.findViewWithTag(TAG_BG_DIM);

            boolean bgOn = isBgEnabled(activity);
            Bitmap bmp = bgOn ? loadBackgroundBitmap(activity) : null;

            View toolbar = null;
            if (activity instanceof TermuxActivity) {
                toolbar = ((TermuxActivity) activity).getTerminalToolbarViewPager();
            }

            if (bgOn && bmp != null) {
                if (bgImg == null) {
                    bgImg = new ImageView(activity);
                    bgImg.setTag(TAG_BG_IMAGE);
                    bgImg.setClickable(false);
                    bgImg.setFocusable(false);
                    content.addView(bgImg, 0, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
                }
                if (dimView == null) {
                    dimView = new View(activity);
                    dimView.setTag(TAG_BG_DIM);
                    dimView.setClickable(false);
                    dimView.setFocusable(false);
                    content.addView(dimView, 1, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
                }

                bgImg.setScaleType(getBgScale(activity) == 1
                    ? ImageView.ScaleType.FIT_CENTER
                    : ImageView.ScaleType.CENTER_CROP);
                bgImg.setImageBitmap(bmp);
                bgImg.setVisibility(View.VISIBLE);

                int dimPercent = getBgDim(activity);
                int alpha = Math.round((dimPercent / 100.0f) * 255.0f);
                int tintRgb = parseColorSafe(getOverlayTint(activity), Color.BLACK);
                dimView.setBackgroundColor(Color.argb(
                    alpha, Color.red(tintRgb), Color.green(tintRgb), Color.blue(tintRgb)));
                dimView.setVisibility(View.VISIBLE);

                if (activity.getWindow() != null && activity.getWindow().getDecorView() != null) {
                    activity.getWindow().getDecorView().setBackgroundColor(Color.BLACK);
                }

                if (toolbar != null) {
                    int tbAlpha = Math.round((getToolbarDim(activity) / 100.0f) * 255.0f);
                    toolbar.setBackgroundColor(Color.argb(tbAlpha, 0, 0, 0));
                }
            } else {
                if (bgImg != null) {
                    bgImg.setVisibility(View.GONE);
                }
                if (dimView != null) {
                    dimView.setVisibility(View.GONE);
                }
                if (toolbar != null) {
                    toolbar.setBackgroundColor(Color.BLACK);
                }
            }

            // Floating Quick Pill "RZ" di pojok kanan atas layar terminal
            ensureQuickPill(activity, content);
        } catch (Throwable ignored) {
        }
    }

    private static void ensureQuickPill(final Activity activity, FrameLayout content) {
        if (!(activity instanceof TermuxActivity)) return;
        View existing = content.findViewWithTag(TAG_QUICK_PILL);
        boolean show = isQuickPillEnabled(activity);

        if (!show) {
            if (existing != null) existing.setVisibility(View.GONE);
            return;
        }

        if (existing == null) {
            float d = activity.getResources().getDisplayMetrics().density;
            TextView pill = new TextView(activity);
            pill.setTag(TAG_QUICK_PILL);
            pill.setText("RZ");
            pill.setTextColor(0xFF00E5FF);
            pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            pill.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            pill.setGravity(Gravity.CENTER);
            pill.setAlpha(0.75f);
            pill.setPadding(Math.round(10 * d), Math.round(5 * d), Math.round(10 * d), Math.round(5 * d));

            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xCC0D1322);
            bg.setCornerRadius(16 * d);
            bg.setStroke(Math.round(1 * d), 0x8800E5FF);
            pill.setBackground(bg);

            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.TOP | Gravity.END;
            lp.topMargin = Math.round(32 * d);
            lp.rightMargin = Math.round(10 * d);
            pill.setLayoutParams(lp);

            pill.setOnClickListener(v -> {
                closeLiveDrawer();
                Intent i = new Intent(activity, CustomThemeActivity.class);
                activity.startActivity(i);
                activity.overridePendingTransition(0, 0);
            });
            content.addView(pill);
        } else {
            existing.setVisibility(View.VISIBLE);
            existing.bringToFront();
        }
    }
}
