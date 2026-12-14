package com.termux.app.custom;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/**
 * REZMUX STUDIO — 3-Tab Native Translucent Live Overlay.
 * Bagian atas 100% transparan menampilkan terminal Rezmux ASLI secara live (tanpa gimmick).
 *
 * Tab 1: WALLPAPER (Foto, Scale Mode, Kegelapan, Overlay Color Tint, Extra Keys Dim)
 * Tab 2: TEMA & FONT (8 Preset Tema, Ukuran Teks Live A-/A+, Gaya Kursor, Warna Custom, Font TTF/OTF)
 * Tab 3: EXTRA & INFO (Tombol Cepat RZ, Preset Extra Keys, Quick Command, Reset & Kredit Dev Asli)
 */
public class CustomThemeActivity extends Activity {

    private static final int REQ_PICK_BG = 4101;
    private static final int REQ_PICK_FONT = 4102;

    private static final int COL_SHEET_BG = 0xED0B101D;
    private static final int COL_CARD_BG = 0xFF141B2D;
    private static final int COL_CARD_BORDER = 0xFF26334F;
    private static final int COL_TEXT_PRIMARY = 0xFFF1F5F9;
    private static final int COL_TEXT_MUTED = 0xFF94A3B8;
    private static final int COL_ACCENT = 0xFF00E5FF;
    private static final int COL_ACCENT2 = 0xFFA855F7;
    private static final int COL_DANGER = 0xFFEF4444;
    private static final int COL_LIVE_BADGE_BG = 0xCC0A1120;

    private LinearLayout sheetContainer;
    private LinearLayout tabBar;
    private ScrollView sheetScroll;
    private TextView btnToggleHeight;
    private boolean isPeekMode = false;
    private boolean isSyncingUi = false;

    private TextView[] tabButtons = new TextView[3];
    private LinearLayout[] tabPanels = new LinearLayout[3];
    private int activeTab = 0;

    // Tab 1 controls
    private Switch switchBg;
    private TextView txtBgStatus;
    private SeekBar seekDim;
    private TextView txtDimVal;
    private SeekBar seekToolbarDim;
    private TextView txtToolbarDimVal;
    private TextView btnScaleCrop;
    private TextView btnScaleFit;

    // Tab 2 controls
    private Switch switchColors;
    private EditText editTextColor;
    private EditText editBgColor;
    private EditText editCursorColor;
    private View swatchText;
    private View swatchBg;
    private View swatchCursor;
    private TextView txtFontStatus;
    private TextView btnCurBlock;
    private TextView btnCurBar;
    private TextView btnCurUnderline;

    // Tab 3 controls
    private Switch switchQuickPill;
    private TextView txtExtraKeysStatus;

    private String pendingAnsiBlock = null;
    private String pendingPresetName = "Custom";
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window w = getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        if (Build.VERSION.SDK_INT >= 21) {
            w.setStatusBarColor(Color.TRANSPARENT);
            w.setNavigationBarColor(0xFF0B101D);
        }

        CustomThemeManager.closeLiveDrawer();

        FrameLayout outer = new FrameLayout(this);
        outer.setBackgroundColor(Color.TRANSPARENT);

        // Area transparan atas untuk lihat terminal asli & ketuk untuk mode Intip
        View tapTopArea = new View(this);
        tapTopArea.setBackgroundColor(Color.TRANSPARENT);
        tapTopArea.setOnClickListener(v -> togglePeekMode());
        outer.addView(tapTopArea, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Pill live indicator di atas layar
        TextView livePill = new TextView(this);
        livePill.setText("● REZMUX LIVE  •  Ketuk layar untuk intip");
        livePill.setTextColor(0xFFE0F7FA);
        livePill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        livePill.setTypeface(Typeface.DEFAULT_BOLD);
        livePill.setPadding(dp(12), dp(5), dp(12), dp(5));
        livePill.setBackground(roundRect(COL_LIVE_BADGE_BG, 0x8800E5FF, 20));
        FrameLayout.LayoutParams pillLp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pillLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        pillLp.topMargin = dp(10);
        livePill.setLayoutParams(pillLp);
        livePill.setOnClickListener(v -> togglePeekMode());
        outer.addView(livePill);

        // Bottom Sheet Container
        sheetContainer = new LinearLayout(this);
        sheetContainer.setOrientation(LinearLayout.VERTICAL);
        sheetContainer.setBackground(topRoundedSheet(COL_SHEET_BG, COL_CARD_BORDER, 22));
        sheetContainer.setClickable(true);

        FrameLayout.LayoutParams sheetLp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, getNormalSheetHeight());
        sheetLp.gravity = Gravity.BOTTOM;
        sheetContainer.setLayoutParams(sheetLp);

        // Header + 3-Tab Switcher
        sheetContainer.addView(buildSheetHeader());
        tabBar = buildTabBar();
        sheetContainer.addView(tabBar);

        // Scrollable Tab Host
        sheetScroll = new ScrollView(this);
        sheetScroll.setFillViewport(true);
        FrameLayout tabHost = new FrameLayout(this);
        tabHost.setPadding(dp(14), dp(8), dp(14), dp(22));

        tabPanels[0] = buildWallpaperTab();
        tabPanels[1] = buildThemeAndFontTab();
        tabPanels[2] = buildExtraAndInfoTab();

        for (LinearLayout panel : tabPanels) {
            tabHost.addView(panel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        sheetScroll.addView(tabHost, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        sheetContainer.addView(sheetScroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));

        outer.addView(sheetContainer);
        setContentView(outer);

        selectTab(0);
        syncUiFromPrefs();
        CustomThemeManager.applyLiveNow(false);
    }

    private int getNormalSheetHeight() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        return Math.round(dm.heightPixels * 0.54f);
    }

    private void togglePeekMode() {
        isPeekMode = !isPeekMode;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) sheetContainer.getLayoutParams();
        if (isPeekMode) {
            tabBar.setVisibility(View.GONE);
            sheetScroll.setVisibility(View.GONE);
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            btnToggleHeight.setText("Buka Studio");
        } else {
            tabBar.setVisibility(View.VISIBLE);
            sheetScroll.setVisibility(View.VISIBLE);
            lp.height = getNormalSheetHeight();
            btnToggleHeight.setText("Intip");
        }
        sheetContainer.setLayoutParams(lp);
    }

    private View buildSheetHeader() {
        LinearLayout headerWrap = new LinearLayout(this);
        headerWrap.setOrientation(LinearLayout.VERTICAL);
        headerWrap.setPadding(dp(14), dp(8), dp(14), dp(8));

        View handle = new View(this);
        handle.setBackground(roundRect(0xFF3B4D70, 0, 4));
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(dp(44), dp(4));
        hLp.gravity = Gravity.CENTER_HORIZONTAL;
        hLp.bottomMargin = dp(8);
        handle.setLayoutParams(hLp);
        headerWrap.addView(handle);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView title = new TextView(this);
        title.setText("REZMUX STUDIO");
        title.setTextColor(COL_ACCENT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLetterSpacing(0.06f);
        titles.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Live custom terminal UI & tools");
        sub.setTextColor(COL_TEXT_MUTED);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        titles.addView(sub);
        bar.addView(titles);

        btnToggleHeight = new TextView(this);
        btnToggleHeight.setText("Intip");
        btnToggleHeight.setTextColor(COL_TEXT_PRIMARY);
        btnToggleHeight.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnToggleHeight.setTypeface(Typeface.DEFAULT_BOLD);
        btnToggleHeight.setPadding(dp(11), dp(6), dp(11), dp(6));
        btnToggleHeight.setBackground(roundRect(0xFF1E293B, COL_CARD_BORDER, 8));
        LinearLayout.LayoutParams togLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        togLp.rightMargin = dp(8);
        btnToggleHeight.setLayoutParams(togLp);
        btnToggleHeight.setOnClickListener(v -> togglePeekMode());
        bar.addView(btnToggleHeight);

        TextView btnDone = new TextView(this);
        btnDone.setText("Selesai");
        btnDone.setTextColor(0xFF041016);
        btnDone.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnDone.setTypeface(Typeface.DEFAULT_BOLD);
        btnDone.setPadding(dp(12), dp(6), dp(12), dp(6));
        btnDone.setBackground(roundRect(COL_ACCENT, 0, 8));
        btnDone.setOnClickListener(v -> {
            finish();
            overridePendingTransition(0, 0);
        });
        bar.addView(btnDone);

        headerWrap.addView(bar);
        return headerWrap;
    }

    private LinearLayout buildTabBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(dp(14), dp(2), dp(14), dp(6));

        String[] names = new String[]{"WALLPAPER", "TEMA & FONT", "EXTRA & INFO"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView tv = new TextView(this);
            tv.setText(names[i]);
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setPadding(dp(6), dp(8), dp(6), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            if (i < 2) lp.rightMargin = dp(6);
            tv.setLayoutParams(lp);
            tv.setOnClickListener(v -> selectTab(idx));
            tabButtons[i] = tv;
            bar.addView(tv);
        }
        return bar;
    }

    private void selectTab(int index) {
        activeTab = index;
        for (int i = 0; i < 3; i++) {
            boolean sel = (i == index);
            tabPanels[i].setVisibility(sel ? View.VISIBLE : View.GONE);
            tabButtons[i].setTextColor(sel ? 0xFF041016 : COL_TEXT_MUTED);
            tabButtons[i].setBackground(roundRect(
                sel ? COL_ACCENT : 0xFF141B2D,
                sel ? 0 : COL_CARD_BORDER,
                10));
        }
        sheetScroll.scrollTo(0, 0);
    }

    // ==================== TAB 1: WALLPAPER & OVERLAY ====================
    private LinearLayout buildWallpaperTab() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);

        LinearLayout card = makeCard("Wallpaper Background");

        switchBg = makeSwitchRow(card, "Aktifkan Wallpaper Background");
        switchBg.setOnCheckedChangeListener((btn, isChecked) -> {
            if (isSyncingUi) return;
            CustomThemeManager.setBgEnabled(this, isChecked);
            refreshStatusLabels();
        });

        txtBgStatus = new TextView(this);
        txtBgStatus.setTextColor(COL_TEXT_MUTED);
        txtBgStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stLp.topMargin = dp(4);
        stLp.bottomMargin = dp(10);
        txtBgStatus.setLayoutParams(stLp);
        card.addView(txtBgStatus);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        Button btnPick = makeButton("Pilih Foto Galeri", COL_ACCENT, 0xFF041016);
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, dp(40), 1.4f);
        p1.rightMargin = dp(8);
        btnPick.setLayoutParams(p1);
        btnPick.setOnClickListener(v -> launchPicker("image/*", REQ_PICK_BG));
        btnRow.addView(btnPick);

        Button btnClear = makeButton("Hapus", 0xFF232E47, COL_TEXT_PRIMARY);
        btnClear.setLayoutParams(new LinearLayout.LayoutParams(0, dp(40), 0.9f));
        btnClear.setOnClickListener(v -> {
            CustomThemeManager.clearBackground(this);
            syncUiFromPrefs();
            Toast.makeText(this, "Wallpaper dihapus", Toast.LENGTH_SHORT).show();
        });
        btnRow.addView(btnClear);
        card.addView(btnRow);

        // Scale Mode
        makeSliderLabel(card, "Mode Skala Wallpaper");
        LinearLayout scaleRow = new LinearLayout(this);
        scaleRow.setOrientation(LinearLayout.HORIZONTAL);
        btnScaleCrop = makeChipButton("Isi Penuh (Crop)");
        LinearLayout.LayoutParams sc1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        sc1.rightMargin = dp(8);
        btnScaleCrop.setLayoutParams(sc1);
        btnScaleCrop.setOnClickListener(v -> {
            CustomThemeManager.setBgScale(this, 0);
            refreshScaleChips();
        });
        scaleRow.addView(btnScaleCrop);

        btnScaleFit = makeChipButton("Pas Layar (Fit)");
        btnScaleFit.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        btnScaleFit.setOnClickListener(v -> {
            CustomThemeManager.setBgScale(this, 1);
            refreshScaleChips();
        });
        scaleRow.addView(btnScaleFit);
        card.addView(scaleRow);

        // Overlay Dim Slider
        txtDimVal = makeSliderLabel(card, "Kegelapan Overlay: 55%");
        seekDim = new SeekBar(this);
        seekDim.setMax(95);
        seekDim.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                txtDimVal.setText("Kegelapan Overlay: " + progress + "%");
                if (fromUser && !isSyncingUi) {
                    CustomThemeManager.setBgDim(CustomThemeActivity.this, progress);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        card.addView(seekDim);

        // Overlay Color Tint
        makeSliderLabel(card, "Nuansa Tint Overlay (Live)");
        LinearLayout tintRow = new LinearLayout(this);
        tintRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[][] tints = new String[][]{
            {"Hitam", "#000000"},
            {"Cyber", "#051933"},
            {"Ungu", "#1B0933"},
            {"Matrix", "#042112"},
            {"Crimson", "#290710"}
        };
        for (int i = 0; i < tints.length; i++) {
            final String[] t = tints[i];
            TextView chip = new TextView(this);
            chip.setText(t[0]);
            chip.setGravity(Gravity.CENTER);
            chip.setTextColor(COL_TEXT_PRIMARY);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            chip.setPadding(dp(4), dp(8), dp(4), dp(8));
            chip.setBackground(roundRect(Color.parseColor(t[1]), COL_CARD_BORDER, 8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            if (i < tints.length - 1) lp.rightMargin = dp(5);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                CustomThemeManager.setOverlayTint(this, t[1]);
                Toast.makeText(this, "Tint: " + t[0], Toast.LENGTH_SHORT).show();
            });
            tintRow.addView(chip);
        }
        card.addView(tintRow);

        // Extra Keys Toolbar Dim
        txtToolbarDimVal = makeSliderLabel(card, "Gelap Bar Extra Keys: 55%");
        seekToolbarDim = new SeekBar(this);
        seekToolbarDim.setMax(100);
        seekToolbarDim.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                txtToolbarDimVal.setText("Gelap Bar Extra Keys: " + progress + "%");
                if (fromUser && !isSyncingUi) {
                    CustomThemeManager.setToolbarDim(CustomThemeActivity.this, progress);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        card.addView(seekToolbarDim);

        wrap.addView(card);
        return wrap;
    }

    // ==================== TAB 2: TEMA, WARNA, UKURAN, KURSOR, FONT ====================
    private LinearLayout buildThemeAndFontTab() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);

        // 8 Preset Tema Eksklusif Rezmux
        LinearLayout presetCard = makeCard("8 Preset Tema Rezmux (Live 1-Klik)");
        final String[][] presets = new String[][]{
            {"Rezmux Cyber", "#E0F7FA", "#0A0F1D", "#00E5FF", "1",
                "color0=#0F172A\ncolor1=#FF3B6B\ncolor2=#00F5A0\ncolor3=#FFD166\ncolor4=#00E5FF\ncolor5=#A855F7\ncolor6=#22D3EE\ncolor7=#E0F7FA"},
            {"AMOLED Pure", "#F8FAFC", "#000000", "#38BDF8", "1",
                "color0=#0A0A0A\ncolor1=#F43F5E\ncolor2=#22C55E\ncolor3=#FACC15\ncolor4=#38BDF8\ncolor5=#C084FC\ncolor6=#2DD4BF\ncolor7=#F8FAFC"},
            {"Matrix Neon", "#00FF66", "#050A05", "#00FF66", "1",
                "color0=#071407\ncolor1=#FF4D4D\ncolor2=#00FF66\ncolor3=#B8FF00\ncolor4=#00CC88\ncolor5=#39FF14\ncolor6=#00FFAA\ncolor7=#CCFFDD"},
            {"Dracula", "#F8F8F2", "#282A36", "#FF79C6", "1",
                "color0=#21222C\ncolor1=#FF5555\ncolor2=#50FA7B\ncolor3=#F1FA8C\ncolor4=#BD93F9\ncolor5=#FF79C6\ncolor6=#8BE9FD\ncolor7=#F8F8F2"},
            {"Tokyo Night", "#C0CAF5", "#1A1B26", "#7AA2F7", "1",
                "color0=#15161E\ncolor1=#F7768E\ncolor2=#9ECE6A\ncolor3=#E0AF68\ncolor4=#7AA2F7\ncolor5=#BB9AF7\ncolor6=#7DCFFF\ncolor7=#A9B1D6"},
            {"Sakura Dark", "#FFE4EC", "#1A1016", "#FF6B9D", "1",
                "color0=#23141D\ncolor1=#FF5C8A\ncolor2=#7EE787\ncolor3=#FFD166\ncolor4=#FF9EBB\ncolor5=#E0A3FF\ncolor6=#9AE6E6\ncolor7=#FFE4EC"},
            {"Sunset Amber", "#FEF3C7", "#1C120C", "#F59E0B", "1",
                "color0=#261810\ncolor1=#FB7185\ncolor2=#4ADE80\ncolor3=#FBBF24\ncolor4=#60A5FA\ncolor5=#F472B6\ncolor6=#2DD4BF\ncolor7=#FEF3C7"},
            {"Default", "#FFFFFF", "#000000", "#FFFFFF", "0", ""}
        };

        for (int i = 0; i < presets.length; i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.topMargin = dp(7);
            row.setLayoutParams(rLp);

            for (int j = i; j < i + 2 && j < presets.length; j++) {
                final String[] pr = presets[j];
                LinearLayout chip = new LinearLayout(this);
                chip.setOrientation(LinearLayout.HORIZONTAL);
                chip.setGravity(Gravity.CENTER_VERTICAL);
                chip.setPadding(dp(10), dp(9), dp(10), dp(9));
                chip.setBackground(roundRect(0xFF1C253B, COL_CARD_BORDER, 10));
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
                if (j == i) cLp.rightMargin = dp(7);
                chip.setLayoutParams(cLp);

                View dot = new View(this);
                dot.setBackground(roundRect(Color.parseColor(pr[3]), 0xFFFFFFFF, 8));
                LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(13), dp(13));
                dLp.rightMargin = dp(8);
                dot.setLayoutParams(dLp);
                chip.addView(dot);

                TextView lbl = new TextView(this);
                lbl.setText(pr[0]);
                lbl.setTextColor(COL_TEXT_PRIMARY);
                lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                chip.addView(lbl);

                chip.setOnClickListener(v -> {
                    boolean enable = "1".equals(pr[4]);
                    pendingPresetName = pr[0];
                    pendingAnsiBlock = pr[5];
                    isSyncingUi = true;
                    switchColors.setChecked(enable);
                    editTextColor.setText(pr[1]);
                    editBgColor.setText(pr[2]);
                    editCursorColor.setText(pr[3]);
                    isSyncingUi = false;
                    updateSwatches();
                    CustomThemeManager.saveColors(
                        this, enable, pr[1], pr[2], pr[3], pr[0], pr[5]);
                });
                row.addView(chip);
            }
            presetCard.addView(row);
        }
        wrap.addView(presetCard);

        // Ukuran Teks & Gaya Kursor Live
        LinearLayout typoCard = makeCard("Ukuran Teks & Gaya Kursor (Live)");
        LinearLayout sizeRow = new LinearLayout(this);
        sizeRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams szLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        szLp.topMargin = dp(8);
        sizeRow.setLayoutParams(szLp);

        Button btnSmaller = makeButton("A-  Perkecil Teks", 0xFF232E47, COL_TEXT_PRIMARY);
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, dp(38), 1.0f);
        b1.rightMargin = dp(8);
        btnSmaller.setLayoutParams(b1);
        btnSmaller.setOnClickListener(v -> CustomThemeManager.adjustFontSizeLive(false));
        sizeRow.addView(btnSmaller);

        Button btnLarger = makeButton("A+  Perbesar Teks", 0xFF232E47, COL_ACCENT);
        btnLarger.setLayoutParams(new LinearLayout.LayoutParams(0, dp(38), 1.0f));
        btnLarger.setOnClickListener(v -> CustomThemeManager.adjustFontSizeLive(true));
        sizeRow.addView(btnLarger);
        typoCard.addView(sizeRow);

        makeSliderLabel(typoCard, "Bentuk Kursor Terminal");
        LinearLayout curRow = new LinearLayout(this);
        curRow.setOrientation(LinearLayout.HORIZONTAL);
        btnCurBlock = makeChipButton("Block █");
        btnCurBar = makeChipButton("Bar ▏");
        btnCurUnderline = makeChipButton("Underline _");

        LinearLayout.LayoutParams cl1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        cl1.rightMargin = dp(6);
        btnCurBlock.setLayoutParams(cl1);
        LinearLayout.LayoutParams cl2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        cl2.rightMargin = dp(6);
        btnCurBar.setLayoutParams(cl2);
        btnCurUnderline.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        btnCurBlock.setOnClickListener(v -> {
            CustomThemeManager.setCursorStyle(this, "block");
            refreshCursorChips();
        });
        btnCurBar.setOnClickListener(v -> {
            CustomThemeManager.setCursorStyle(this, "bar");
            refreshCursorChips();
        });
        btnCurUnderline.setOnClickListener(v -> {
            CustomThemeManager.setCursorStyle(this, "underline");
            refreshCursorChips();
        });
        curRow.addView(btnCurBlock);
        curRow.addView(btnCurBar);
        curRow.addView(btnCurUnderline);
        typoCard.addView(curRow);

        // Custom Font
        txtFontStatus = makeSliderLabel(typoCard, "Font aktif: Default Monospace");
        LinearLayout fontRow = new LinearLayout(this);
        fontRow.setOrientation(LinearLayout.HORIZONTAL);
        Button btnPickFont = makeButton("Pilih Font (.ttf/.otf)", COL_ACCENT2, COL_TEXT_PRIMARY);
        LinearLayout.LayoutParams fp1 = new LinearLayout.LayoutParams(0, dp(38), 1.4f);
        fp1.rightMargin = dp(8);
        btnPickFont.setLayoutParams(fp1);
        btnPickFont.setOnClickListener(v -> launchPicker("*/*", REQ_PICK_FONT));
        fontRow.addView(btnPickFont);

        Button btnResetFont = makeButton("Default", 0xFF232E47, COL_TEXT_MUTED);
        btnResetFont.setLayoutParams(new LinearLayout.LayoutParams(0, dp(38), 0.8f));
        btnResetFont.setOnClickListener(v -> {
            CustomThemeManager.resetFont(this);
            syncUiFromPrefs();
            Toast.makeText(this, "Font dikembalikan ke Default", Toast.LENGTH_SHORT).show();
        });
        fontRow.addView(btnResetFont);
        typoCard.addView(fontRow);
        wrap.addView(typoCard);

        // Custom Hex Colors Card
        LinearLayout colCard = makeCard("Custom Warna Manual (#RRGGBB)");
        switchColors = makeSwitchRow(colCard, "Aktifkan Warna Custom");
        switchColors.setOnCheckedChangeListener((btn, isChecked) -> {
            if (isSyncingUi) return;
            CustomThemeManager.setColorsEnabled(this, isChecked);
        });

        editTextColor = addColorInputRow(colCard, "Warna Teks",
            new String[]{"#FFFFFF", "#00FF66", "#00E5FF", "#FFD166", "#FF79C6", "#C0CAF5"},
            v -> swatchText = v);
        editBgColor = addColorInputRow(colCard, "Background Solid",
            new String[]{"#000000", "#0A0F1D", "#1A1B26", "#282A36", "#1A1016", "#071407"},
            v -> swatchBg = v);
        editCursorColor = addColorInputRow(colCard, "Warna Kursor",
            new String[]{"#00E5FF", "#A855F7", "#00FF66", "#FF79C6", "#FFD166", "#FFFFFF"},
            v -> swatchCursor = v);
        wrap.addView(colCard);

        return wrap;
    }

    // ==================== TAB 3: EXTRA KEYS, QUICK TOOLS & INFO ====================
    private LinearLayout buildExtraAndInfoTab() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);

        // Tombol Cepat & Extra Keys
        LinearLayout extraCard = makeCard("Tombol Cepat & Preset Extra Keys");

        switchQuickPill = makeSwitchRow(extraCard, "Tampilkan Tombol Cepat 'RZ' di Terminal");
        switchQuickPill.setOnCheckedChangeListener((btn, isChecked) -> {
            if (isSyncingUi) return;
            CustomThemeManager.setQuickPillEnabled(this, isChecked);
        });

        txtExtraKeysStatus = makeSliderLabel(extraCard, "Preset Extra Keys aktif: Default");

        final String[][] ekPresets = new String[][]{
            {"Developer Pro",
                "[['ESC','/','-','HOME','UP','END','PGUP'],['TAB','CTRL','ALT','LEFT','DOWN','RIGHT','PGDN']]"},
            {"Coding Brackets",
                "[['ESC','{','}','[',']','(',')'],['TAB','CTRL','ALT','LEFT','DOWN','UP','RIGHT']]"},
            {"Minimalis",
                "[['ESC','TAB','CTRL','ALT','-','/','|','UP','DOWN']]"}
        };
        for (final String[] ek : ekPresets) {
            Button b = makeButton("Pakai Extra Keys: " + ek[0], 0xFF1E293B, COL_TEXT_PRIMARY);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
            lp.topMargin = dp(6);
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> {
                CustomThemeManager.applyExtraKeysPreset(this, ek[0], ek[1]);
                txtExtraKeysStatus.setText("Preset Extra Keys aktif: " + ek[0]);
                Toast.makeText(this, "Extra Keys '" + ek[0] + "' diterapkan!", Toast.LENGTH_SHORT).show();
            });
            extraCard.addView(b);
        }
        wrap.addView(extraCard);

        // Quick Shell Actions
        LinearLayout quickCard = makeCard("Aksi Cepat Terminal (1-Klik)");
        LinearLayout qRow1 = new LinearLayout(this);
        qRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams qrLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qrLp.topMargin = dp(8);
        qRow1.setLayoutParams(qrLp);

        Button qClear = makeButton("Clear Layar", 0xFF232E47, COL_ACCENT);
        LinearLayout.LayoutParams ql1 = new LinearLayout.LayoutParams(0, dp(38), 1.0f);
        ql1.rightMargin = dp(8);
        qClear.setLayoutParams(ql1);
        qClear.setOnClickListener(v -> CustomThemeManager.sendQuickCommand("clear\n"));
        qRow1.addView(qClear);

        Button qStorage = makeButton("Cek Storage", 0xFF232E47, COL_TEXT_PRIMARY);
        qStorage.setLayoutParams(new LinearLayout.LayoutParams(0, dp(38), 1.0f));
        qStorage.setOnClickListener(v -> CustomThemeManager.sendQuickCommand("df -h ~ /storage/emulated/0\n"));
        qRow1.addView(qStorage);
        quickCard.addView(qRow1);

        LinearLayout qRow2 = new LinearLayout(this);
        qRow2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams qr2Lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qr2Lp.topMargin = dp(8);
        qRow2.setLayoutParams(qr2Lp);

        Button qReload = makeButton("Reload Styling", 0xFF232E47, COL_TEXT_PRIMARY);
        LinearLayout.LayoutParams ql2 = new LinearLayout.LayoutParams(0, dp(38), 1.0f);
        ql2.rightMargin = dp(8);
        qReload.setLayoutParams(ql2);
        qReload.setOnClickListener(v -> {
            CustomThemeManager.reloadLiveStyling();
            Toast.makeText(this, "Styling & properties direload!", Toast.LENGTH_SHORT).show();
        });
        qRow2.addView(qReload);

        Button qPkg = makeButton("Pkg Update", 0xFF232E47, COL_ACCENT2);
        qPkg.setLayoutParams(new LinearLayout.LayoutParams(0, dp(38), 1.0f));
        qPkg.setOnClickListener(v -> CustomThemeManager.sendQuickCommand("pkg update\n"));
        qRow2.addView(qPkg);
        quickCard.addView(qRow2);
        wrap.addView(quickCard);

        // Info & Reset Card
        LinearLayout creditCard = makeCard("Tentang Rezmux & Developer Asli");
        TextView credit = new TextView(this);
        credit.setText(CustomSettingsHelper.CREDIT_DIALOG_MESSAGE);
        credit.setTextColor(COL_TEXT_MUTED);
        credit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        credit.setLineSpacing(dp(3), 1.0f);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cLp.topMargin = dp(8);
        cLp.bottomMargin = dp(12);
        credit.setLayoutParams(cLp);
        creditCard.addView(credit);

        Button btnResetAll = makeButton("Reset Semua ke Bawaan", 0xFF2A161A, COL_DANGER);
        btnResetAll.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
        btnResetAll.setOnClickListener(v -> {
            CustomThemeManager.resetAll(this);
            syncUiFromPrefs();
            Toast.makeText(this, "Semua pengaturan dikembalikan ke bawaan", Toast.LENGTH_SHORT).show();
        });
        creditCard.addView(btnResetAll);
        wrap.addView(creditCard);

        return wrap;
    }

    private interface SwatchSetter {
        void set(View v);
    }

    private EditText addColorInputRow(
        LinearLayout parent,
        String label,
        final String[] quickHexes,
        SwatchSetter swatchSetter
    ) {
        makeSliderLabel(parent, label);

        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);

        View swatch = new View(this);
        swatch.setBackground(roundRect(Color.WHITE, COL_CARD_BORDER, 8));
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(dp(30), dp(30));
        swLp.rightMargin = dp(10);
        swatch.setLayoutParams(swLp);
        swatchSetter.set(swatch);
        inputRow.addView(swatch);

        final EditText et = new EditText(this);
        et.setSingleLine(true);
        et.setTextColor(COL_TEXT_PRIMARY);
        et.setHintTextColor(COL_TEXT_MUTED);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        et.setTypeface(Typeface.MONOSPACE);
        et.setPadding(dp(10), dp(5), dp(10), dp(5));
        et.setBackground(roundRect(0xFF0B101D, COL_CARD_BORDER, 8));
        et.setLayoutParams(new LinearLayout.LayoutParams(0, dp(36), 1.0f));
        et.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (isSyncingUi) return;
                updateSwatches();
                if (CustomThemeManager.isStrictHex6(s.toString())) {
                    pendingPresetName = "Custom";
                    pendingAnsiBlock = null;
                    if (!switchColors.isChecked()) {
                        isSyncingUi = true;
                        switchColors.setChecked(true);
                        isSyncingUi = false;
                    }
                    applyCurrentHexColorsLive();
                }
            }
        });
        inputRow.addView(et);
        parent.addView(inputRow);

        LinearLayout dots = new LinearLayout(this);
        dots.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams dRowLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dRowLp.topMargin = dp(6);
        dots.setLayoutParams(dRowLp);

        for (final String hex : quickHexes) {
            View dot = new View(this);
            dot.setBackground(roundRect(Color.parseColor(hex), 0xFF475569, 13));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(25), dp(25));
            dlp.rightMargin = dp(8);
            dot.setLayoutParams(dlp);
            dot.setOnClickListener(v -> et.setText(hex));
            dots.addView(dot);
        }
        parent.addView(dots);

        return et;
    }

    private void applyCurrentHexColorsLive() {
        String fg = CustomThemeManager.normalizeHex(editTextColor.getText().toString(), "#E0F7FA");
        String bg = CustomThemeManager.normalizeHex(editBgColor.getText().toString(), "#0A0F1D");
        String cur = CustomThemeManager.normalizeHex(editCursorColor.getText().toString(), "#00E5FF");
        CustomThemeManager.saveColors(this, true, fg, bg, cur, pendingPresetName, pendingAnsiBlock);
    }

    private void syncUiFromPrefs() {
        isSyncingUi = true;
        switchBg.setChecked(CustomThemeManager.isBgEnabled(this));
        int dim = CustomThemeManager.getBgDim(this);
        seekDim.setProgress(dim);
        txtDimVal.setText("Kegelapan Overlay: " + dim + "%");

        int tbDim = CustomThemeManager.getToolbarDim(this);
        seekToolbarDim.setProgress(tbDim);
        txtToolbarDimVal.setText("Gelap Bar Extra Keys: " + tbDim + "%");

        switchColors.setChecked(CustomThemeManager.isColorsEnabled(this));
        editTextColor.setText(CustomThemeManager.getTextColor(this));
        editBgColor.setText(CustomThemeManager.getBgColor(this));
        editCursorColor.setText(CustomThemeManager.getCursorColor(this));
        txtFontStatus.setText("Font aktif: " + CustomThemeManager.getFontName(this));

        switchQuickPill.setChecked(CustomThemeManager.isQuickPillEnabled(this));
        txtExtraKeysStatus.setText("Preset Extra Keys aktif: " + CustomThemeManager.getExtraKeysPreset(this));
        isSyncingUi = false;

        refreshStatusLabels();
        refreshScaleChips();
        refreshCursorChips();
        updateSwatches();
    }

    private void refreshStatusLabels() {
        boolean bgOn = switchBg.isChecked();
        boolean hasFile = CustomThemeManager.getBackgroundFile(this).exists();
        txtBgStatus.setText(hasFile
            ? "Status: Wallpaper tersimpan (" + (bgOn ? "Aktif Live" : "Nonaktif") + ")"
            : "Status: Belum ada foto wallpaper dipilih");
    }

    private void refreshScaleChips() {
        int mode = CustomThemeManager.getBgScale(this);
        styleChip(btnScaleCrop, mode == 0);
        styleChip(btnScaleFit, mode == 1);
    }

    private void refreshCursorChips() {
        String style = CustomThemeManager.getCursorStyle(this);
        styleChip(btnCurBlock, "block".equals(style));
        styleChip(btnCurBar, "bar".equals(style));
        styleChip(btnCurUnderline, "underline".equals(style));
    }

    private void styleChip(TextView tv, boolean active) {
        if (tv == null) return;
        tv.setTextColor(active ? 0xFF041016 : COL_TEXT_PRIMARY);
        tv.setBackground(roundRect(active ? COL_ACCENT : 0xFF1E293B, active ? 0 : COL_CARD_BORDER, 8));
    }

    private void updateSwatches() {
        int fg = CustomThemeManager.parseColorSafe(editTextColor.getText().toString(), 0xFFE0F7FA);
        int bg = CustomThemeManager.parseColorSafe(editBgColor.getText().toString(), 0xFF0A0F1D);
        int cur = CustomThemeManager.parseColorSafe(editCursorColor.getText().toString(), 0xFF00E5FF);

        if (swatchText != null) swatchText.setBackground(roundRect(fg, COL_CARD_BORDER, 8));
        if (swatchBg != null) swatchBg.setBackground(roundRect(bg, COL_CARD_BORDER, 8));
        if (swatchCursor != null) swatchCursor.setBackground(roundRect(cur, COL_CARD_BORDER, 8));
    }

    private void launchPicker(String mime, int reqCode) {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType(mime);
            startActivityForResult(intent, reqCode);
        } catch (Throwable t) {
            try {
                Intent fallback = new Intent(Intent.ACTION_GET_CONTENT);
                fallback.addCategory(Intent.CATEGORY_OPENABLE);
                fallback.setType(mime);
                startActivityForResult(fallback, reqCode);
            } catch (Throwable t2) {
                Toast.makeText(this, "Tidak ada file picker yang tersedia", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();

        if (requestCode == REQ_PICK_BG) {
            boolean ok = CustomThemeManager.importBackgroundFromUri(this, uri);
            syncUiFromPrefs();
            mainHandler.postDelayed(() -> CustomThemeManager.applyLiveNow(false), 120);
            Toast.makeText(this,
                ok ? "Wallpaper langsung aktif!" : "Gagal memuat gambar. Pilih JPG/PNG/WebP.",
                Toast.LENGTH_SHORT).show();
        } else if (requestCode == REQ_PICK_FONT) {
            String name = queryDisplayName(uri);
            boolean ok = CustomThemeManager.importFontFromUri(this, uri, name);
            syncUiFromPrefs();
            mainHandler.postDelayed(() -> CustomThemeManager.applyLiveNow(true), 120);
            Toast.makeText(this,
                ok ? "Font '" + name + "' langsung aktif!" : "File bukan font TTF/OTF yang valid.",
                Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
        overridePendingTransition(0, 0);
    }

    private String queryDisplayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) return c.getString(idx);
            }
        } catch (Throwable ignored) {
        }
        String last = uri.getLastPathSegment();
        return last != null ? last : "custom_font.ttf";
    }

    private LinearLayout makeCard(String titleText) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        card.setBackground(roundRect(COL_CARD_BG, COL_CARD_BORDER, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        card.setLayoutParams(lp);

        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextColor(COL_TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(title);
        return card;
    }

    private Switch makeSwitchRow(LinearLayout parent, String label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        row.setLayoutParams(lp);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(COL_TEXT_PRIMARY);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        row.addView(tv);

        Switch sw = new Switch(this);
        row.addView(sw);
        parent.addView(row);
        return sw;
    }

    private TextView makeSliderLabel(LinearLayout parent, String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(COL_TEXT_MUTED);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        lp.bottomMargin = dp(4);
        tv.setLayoutParams(lp);
        parent.addView(tv);
        return tv;
    }

    private TextView makeChipButton(String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(8), dp(8), dp(8), dp(8));
        return tv;
    }

    private Button makeButton(String label, int bgColor, int textColor) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(textColor);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(roundRect(bgColor, 0, 10));
        return b;
    }

    private GradientDrawable roundRect(int fillColor, int strokeColor, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) {
            gd.setStroke(dp(1), strokeColor);
        }
        return gd;
    }

    private GradientDrawable topRoundedSheet(int fillColor, int strokeColor, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        float r = dp(radiusDp);
        gd.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        gd.setStroke(dp(1), strokeColor);
        return gd;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
