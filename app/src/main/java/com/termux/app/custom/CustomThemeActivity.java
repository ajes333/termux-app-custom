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
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Panel Custom Tampilan Termux berbentuk Translucent Native Bottom-Sheet Overlay.
 * Bagian atas layar 100% transparan menampilkan TermuxActivity ASLI yang sedang berjalan,
 * sehingga setiap perubahan wallpaper, opacity, preset, warna teks/bg/kursor, dan font
 * terlihat LIVE secara native di terminal sesungguhnya (tanpa preview palsu/gimmick).
 */
public class CustomThemeActivity extends Activity {

    private static final int REQ_PICK_BG = 4101;
    private static final int REQ_PICK_FONT = 4102;

    private static final int COL_SHEET_BG = 0xEB0E1117;
    private static final int COL_CARD_BG = 0xFF171C26;
    private static final int COL_CARD_BORDER = 0xFF2B3548;
    private static final int COL_TEXT_PRIMARY = 0xFFF1F5F9;
    private static final int COL_TEXT_MUTED = 0xFF94A3B8;
    private static final int COL_ACCENT = 0xFF00D4FF;
    private static final int COL_DANGER = 0xFFEF4444;
    private static final int COL_LIVE_BADGE_BG = 0xCC0B1320;

    private LinearLayout sheetContainer;
    private ScrollView sheetScroll;
    private TextView btnToggleHeight;
    private boolean isPeekMode = false;
    private boolean isSyncingUi = false;

    private Switch switchBg;
    private Switch switchColors;
    private SeekBar seekDim;
    private TextView txtDimVal;
    private SeekBar seekToolbarDim;
    private TextView txtToolbarDimVal;

    private EditText editTextColor;
    private EditText editBgColor;
    private EditText editCursorColor;
    private View swatchText;
    private View swatchBg;
    private View swatchCursor;
    private TextView txtFontStatus;
    private TextView txtBgStatus;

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
            w.setNavigationBarColor(0xFF0E1117);
        }

        // Pastikan drawer kiri Termux tertutup dan live terminal siap terlihat di atas sheet
        CustomThemeManager.closeLiveDrawer();

        FrameLayout outer = new FrameLayout(this);
        outer.setBackgroundColor(Color.TRANSPARENT);

        // Area transparan di atas sheet: tap di sini untuk toggle mode Intip (lihat terminal lebih luas)
        View tapTopArea = new View(this);
        tapTopArea.setBackgroundColor(Color.TRANSPARENT);
        tapTopArea.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePeekMode();
            }
        });
        outer.addView(tapTopArea, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Badge tipis di pojok kanan atas area transparan (indikator live native, tidak menghalangi)
        TextView livePill = new TextView(this);
        livePill.setText("● LIVE PREVIEW ASLI  •  Ketuk layar untuk intip");
        livePill.setTextColor(0xFFE2E8F0);
        livePill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        livePill.setPadding(dp(10), dp(5), dp(10), dp(5));
        livePill.setBackground(roundRect(COL_LIVE_BADGE_BG, 0xFF334155, 20));
        FrameLayout.LayoutParams pillLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pillLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        pillLp.topMargin = dp(10);
        livePill.setLayoutParams(pillLp);
        livePill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePeekMode();
            }
        });
        outer.addView(livePill);

        // Bottom Sheet Container (56% tinggi layar saat normal, 13% saat mode Intip)
        sheetContainer = new LinearLayout(this);
        sheetContainer.setOrientation(LinearLayout.VERTICAL);
        sheetContainer.setBackground(topRoundedSheet(COL_SHEET_BG, COL_CARD_BORDER, 20));
        sheetContainer.setClickable(true);

        FrameLayout.LayoutParams sheetLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, getNormalSheetHeight());
        sheetLp.gravity = Gravity.BOTTOM;
        sheetContainer.setLayoutParams(sheetLp);

        // Handle bar & header di atas bottom sheet
        sheetContainer.addView(buildSheetHeader());

        // Scrollable controls di dalam sheet
        sheetScroll = new ScrollView(this);
        sheetScroll.setFillViewport(true);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14), dp(4), dp(14), dp(24));
        sheetScroll.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        content.addView(buildBackgroundCard());
        content.addView(buildPresetsCard());
        content.addView(buildColorsCard());
        content.addView(buildFontCard());
        content.addView(buildCreditAndResetCard());

        sheetContainer.addView(sheetScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));

        outer.addView(sheetContainer);
        setContentView(outer);

        syncUiFromPrefs();
        CustomThemeManager.applyLiveNow(false);
    }

    private int getNormalSheetHeight() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        return Math.round(dm.heightPixels * 0.56f);
    }

    private void togglePeekMode() {
        isPeekMode = !isPeekMode;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) sheetContainer.getLayoutParams();
        if (isPeekMode) {
            sheetScroll.setVisibility(View.GONE);
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            btnToggleHeight.setText("Buka Panel");
        } else {
            sheetScroll.setVisibility(View.VISIBLE);
            lp.height = getNormalSheetHeight();
            btnToggleHeight.setText("Intip");
        }
        sheetContainer.setLayoutParams(lp);
    }

    private View buildSheetHeader() {
        LinearLayout headerWrap = new LinearLayout(this);
        headerWrap.setOrientation(LinearLayout.VERTICAL);
        headerWrap.setPadding(dp(14), dp(8), dp(14), dp(10));

        // Drag handle indicator
        View handle = new View(this);
        handle.setBackground(roundRect(0xFF475569, 0, 4));
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(dp(42), dp(4));
        hLp.gravity = Gravity.CENTER_HORIZONTAL;
        hLp.bottomMargin = dp(10);
        handle.setLayoutParams(hLp);
        headerWrap.addView(handle);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView title = new TextView(this);
        title.setText("Custom Tampilan");
        title.setTextColor(COL_TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        titles.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Perubahan langsung tampil live di terminal atas");
        sub.setTextColor(COL_TEXT_MUTED);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        titles.addView(sub);
        bar.addView(titles);

        btnToggleHeight = new TextView(this);
        btnToggleHeight.setText("Intip");
        btnToggleHeight.setTextColor(COL_TEXT_PRIMARY);
        btnToggleHeight.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnToggleHeight.setTypeface(Typeface.DEFAULT_BOLD);
        btnToggleHeight.setPadding(dp(12), dp(7), dp(12), dp(7));
        btnToggleHeight.setBackground(roundRect(0xFF222A3A, COL_CARD_BORDER, 8));
        LinearLayout.LayoutParams togLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        togLp.rightMargin = dp(8);
        btnToggleHeight.setLayoutParams(togLp);
        btnToggleHeight.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePeekMode();
            }
        });
        bar.addView(btnToggleHeight);

        TextView btnDone = new TextView(this);
        btnDone.setText("Selesai");
        btnDone.setTextColor(0xFF041016);
        btnDone.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnDone.setTypeface(Typeface.DEFAULT_BOLD);
        btnDone.setPadding(dp(12), dp(7), dp(12), dp(7));
        btnDone.setBackground(roundRect(COL_ACCENT, 0, 8));
        btnDone.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
                overridePendingTransition(0, 0);
            }
        });
        bar.addView(btnDone);

        headerWrap.addView(bar);
        return headerWrap;
    }

    private View buildBackgroundCard() {
        LinearLayout card = makeCard("Wallpaper Background");

        switchBg = makeSwitchRow(card, "Aktifkan Wallpaper Background");
        switchBg.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (isSyncingUi) return;
                CustomThemeManager.setBgEnabled(CustomThemeActivity.this, isChecked);
                refreshStatusLabels();
            }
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

        Button btnPick = makeButton("Pilih Foto", COL_ACCENT, 0xFF041016);
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, dp(40), 1.4f);
        p1.rightMargin = dp(8);
        btnPick.setLayoutParams(p1);
        btnPick.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                launchPicker("image/*", REQ_PICK_BG);
            }
        });
        btnRow.addView(btnPick);

        Button btnClear = makeButton("Hapus Foto", 0xFF252D3D, COL_TEXT_PRIMARY);
        btnClear.setLayoutParams(new LinearLayout.LayoutParams(0, dp(40), 1.0f));
        btnClear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                CustomThemeManager.clearBackground(CustomThemeActivity.this);
                syncUiFromPrefs();
                Toast.makeText(CustomThemeActivity.this, "Wallpaper dihapus", Toast.LENGTH_SHORT).show();
            }
        });
        btnRow.addView(btnClear);
        card.addView(btnRow);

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

        return card;
    }

    private View buildPresetsCard() {
        LinearLayout card = makeCard("Preset Tema Cepat (Live 1-Klik)");

        final String[][] presets = new String[][]{
                {"Default", "#FFFFFF", "#000000", "#FFFFFF", "0", ""},
                {"Cyber Neon", "#E0F7FA", "#0A0E1A", "#00E5FF", "1",
                        "color0=#111827\ncolor1=#FF3B6B\ncolor2=#00F5A0\ncolor3=#FFD166\ncolor4=#00D4FF\ncolor5=#C77DFF\ncolor6=#22D3EE\ncolor7=#E0F7FA"},
                {"Matrix", "#00FF66", "#050A05", "#00FF66", "1",
                        "color0=#071407\ncolor1=#FF4D4D\ncolor2=#00FF66\ncolor3=#B8FF00\ncolor4=#00CC88\ncolor5=#39FF14\ncolor6=#00FFAA\ncolor7=#CCFFDD"},
                {"Dracula", "#F8F8F2", "#282A36", "#FF79C6", "1",
                        "color0=#21222C\ncolor1=#FF5555\ncolor2=#50FA7B\ncolor3=#F1FA8C\ncolor4=#BD93F9\ncolor5=#FF79C6\ncolor6=#8BE9FD\ncolor7=#F8F8F2"},
                {"Tokyo Night", "#C0CAF5", "#1A1B26", "#7AA2F7", "1",
                        "color0=#15161E\ncolor1=#F7768E\ncolor2=#9ECE6A\ncolor3=#E0AF68\ncolor4=#7AA2F7\ncolor5=#BB9AF7\ncolor6=#7DCFFF\ncolor7=#A9B1D6"},
                {"Sakura Dark", "#FFE4EC", "#1A1016", "#FF6B9D", "1",
                        "color0=#23141D\ncolor1=#FF5C8A\ncolor2=#7EE787\ncolor3=#FFD166\ncolor4=#FF9EBB\ncolor5=#E0A3FF\ncolor6=#9AE6E6\ncolor7=#FFE4EC"}
        };

        for (int i = 0; i < presets.length; i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.topMargin = dp(8);
            row.setLayoutParams(rLp);

            for (int j = i; j < i + 2 && j < presets.length; j++) {
                final String[] pr = presets[j];
                LinearLayout chip = new LinearLayout(this);
                chip.setOrientation(LinearLayout.HORIZONTAL);
                chip.setGravity(Gravity.CENTER_VERTICAL);
                chip.setPadding(dp(10), dp(9), dp(10), dp(9));
                chip.setBackground(roundRect(0xFF202736, COL_CARD_BORDER, 10));
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
                if (j == i) cLp.rightMargin = dp(8);
                chip.setLayoutParams(cLp);

                View dot = new View(this);
                dot.setBackground(roundRect(Color.parseColor(pr[3]), 0xFFFFFFFF, 8));
                LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(14), dp(14));
                dLp.rightMargin = dp(8);
                dot.setLayoutParams(dLp);
                chip.addView(dot);

                TextView lbl = new TextView(this);
                lbl.setText(pr[0]);
                lbl.setTextColor(COL_TEXT_PRIMARY);
                lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                chip.addView(lbl);

                chip.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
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
                                CustomThemeActivity.this,
                                enable, pr[1], pr[2], pr[3], pr[0], pr[5]);
                    }
                });
                row.addView(chip);
            }
            card.addView(row);
        }

        return card;
    }

    private View buildColorsCard() {
        LinearLayout card = makeCard("Custom Warna Teks, Background & Kursor");

        switchColors = makeSwitchRow(card, "Aktifkan Warna Custom");
        switchColors.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (isSyncingUi) return;
                CustomThemeManager.setColorsEnabled(CustomThemeActivity.this, isChecked);
            }
        });

        editTextColor = addColorInputRow(card, "Warna Teks (#RRGGBB)",
                new String[]{"#FFFFFF", "#00FF66", "#00E5FF", "#FFD166", "#FF79C6", "#C0CAF5"},
                new SwatchSetter() { @Override public void set(View v) { swatchText = v; } });

        editBgColor = addColorInputRow(card, "Background Solid (#RRGGBB)",
                new String[]{"#000000", "#0D1117", "#1A1B26", "#282A36", "#1A1016", "#071407"},
                new SwatchSetter() { @Override public void set(View v) { swatchBg = v; } });

        editCursorColor = addColorInputRow(card, "Warna Kursor (#RRGGBB)",
                new String[]{"#00E5FF", "#00FF66", "#FF79C6", "#FFD166", "#FFFFFF", "#FF4D4D"},
                new SwatchSetter() { @Override public void set(View v) { swatchCursor = v; } });

        return card;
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
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(COL_TEXT_MUTED);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.topMargin = dp(10);
        tLp.bottomMargin = dp(4);
        tv.setLayoutParams(tLp);
        parent.addView(tv);

        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);

        View swatch = new View(this);
        swatch.setBackground(roundRect(Color.WHITE, COL_CARD_BORDER, 8));
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(dp(32), dp(32));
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
        et.setPadding(dp(10), dp(6), dp(10), dp(6));
        et.setBackground(roundRect(0xFF0E121B, COL_CARD_BORDER, 8));
        et.setLayoutParams(new LinearLayout.LayoutParams(0, dp(38), 1.0f));
        et.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (isSyncingUi) return;
                updateSwatches();
                // Terapkan LIVE ke terminal asli begitu hex #RRGGBB lengkap dan valid!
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
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(26), dp(26));
            dlp.rightMargin = dp(8);
            dot.setLayoutParams(dlp);
            dot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    et.setText(hex);
                }
            });
            dots.addView(dot);
        }
        parent.addView(dots);

        return et;
    }

    private void applyCurrentHexColorsLive() {
        String fg = CustomThemeManager.normalizeHex(editTextColor.getText().toString(), "#E6F1FF");
        String bg = CustomThemeManager.normalizeHex(editBgColor.getText().toString(), "#0D1117");
        String cur = CustomThemeManager.normalizeHex(editCursorColor.getText().toString(), "#00E5FF");
        CustomThemeManager.saveColors(
                this,
                true,
                fg,
                bg,
                cur,
                pendingPresetName,
                pendingAnsiBlock
        );
    }

    private View buildFontCard() {
        LinearLayout card = makeCard("Custom Font Terminal (.ttf / .otf)");

        txtFontStatus = new TextView(this);
        txtFontStatus.setTextColor(COL_TEXT_MUTED);
        txtFontStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stLp.topMargin = dp(6);
        stLp.bottomMargin = dp(10);
        txtFontStatus.setLayoutParams(stLp);
        card.addView(txtFontStatus);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        Button btnPickFont = makeButton("Pilih File Font", 0xFF252D3D, COL_TEXT_PRIMARY);
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, dp(40), 1.3f);
        p1.rightMargin = dp(8);
        btnPickFont.setLayoutParams(p1);
        btnPickFont.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                launchPicker("*/*", REQ_PICK_FONT);
            }
        });
        btnRow.addView(btnPickFont);

        Button btnResetFont = makeButton("Default", 0xFF252D3D, COL_TEXT_MUTED);
        btnResetFont.setLayoutParams(new LinearLayout.LayoutParams(0, dp(40), 0.9f));
        btnResetFont.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                CustomThemeManager.resetFont(CustomThemeActivity.this);
                syncUiFromPrefs();
                Toast.makeText(CustomThemeActivity.this, "Font dikembalikan ke Default Monospace", Toast.LENGTH_SHORT).show();
            }
        });
        btnRow.addView(btnResetFont);
        card.addView(btnRow);

        return card;
    }

    private View buildCreditAndResetCard() {
        LinearLayout card = makeCard("Info Modifikasi & Developer Asli");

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
        card.addView(credit);

        Button btnResetAll = makeButton("Reset Semua ke Bawaan Termux", 0xFF2A161A, COL_DANGER);
        btnResetAll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
        btnResetAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                CustomThemeManager.resetAll(CustomThemeActivity.this);
                syncUiFromPrefs();
                Toast.makeText(CustomThemeActivity.this,
                        "Semua tampilan dikembalikan ke bawaan Termux", Toast.LENGTH_SHORT).show();
            }
        });
        card.addView(btnResetAll);

        return card;
    }

    private void syncUiFromPrefs() {
        isSyncingUi = true;
        boolean bgOn = CustomThemeManager.isBgEnabled(this);
        switchBg.setChecked(bgOn);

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
        isSyncingUi = false;

        refreshStatusLabels();
        updateSwatches();
    }

    private void refreshStatusLabels() {
        boolean bgOn = switchBg.isChecked();
        boolean hasFile = CustomThemeManager.getBackgroundFile(this).exists();
        txtBgStatus.setText(hasFile
                ? "Status: Foto wallpaper tersimpan (" + (bgOn ? "Aktif Live" : "Nonaktif") + ")"
                : "Status: Belum ada foto wallpaper dipilih");
    }

    private void updateSwatches() {
        int fg = CustomThemeManager.parseColorSafe(editTextColor.getText().toString(), 0xFFE6F1FF);
        int bg = CustomThemeManager.parseColorSafe(editBgColor.getText().toString(), 0xFF0D1117);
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
            mainHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    CustomThemeManager.applyLiveNow(false);
                }
            }, 120);
            Toast.makeText(this,
                    ok ? "Wallpaper langsung aktif!" : "Gagal memuat gambar. Pilih JPG/PNG/WebP.",
                    Toast.LENGTH_SHORT).show();
        } else if (requestCode == REQ_PICK_FONT) {
            String name = queryDisplayName(uri);
            boolean ok = CustomThemeManager.importFontFromUri(this, uri, name);
            syncUiFromPrefs();
            mainHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    CustomThemeManager.applyLiveNow(true);
                }
            }, 120);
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
        try {
            Cursor c = getContentResolver().query(uri, null, null, null, null);
            if (c != null) {
                try {
                    if (c.moveToFirst()) {
                        int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                        if (idx >= 0) return c.getString(idx);
                    }
                } finally {
                    c.close();
                }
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
        lp.bottomMargin = dp(3);
        tv.setLayoutParams(lp);
        parent.addView(tv);
        return tv;
    }

    private Button makeButton(String label, int bgColor, int textColor) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(textColor);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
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
