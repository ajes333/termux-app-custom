package com.termux.app.custom;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;

import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

/**
 * Menghubungkan menu Rezmux Settings ke Rezmux Studio (live native overlay)
 * serta dialog kredit developer asli Termux (GPLv3).
 */
public final class CustomSettingsHelper {

    public static final String CREDIT_DIALOG_MESSAGE =
        "REZMUX — Custom UI Edition\n\n"
            + "Hasil modif tampilan & GUI saja tanpa mengubah core atau sistem Termux.\n"
            + "Tambahan UI/Fitur Rezmux:\n"
            + "• Ikon & Sidebar Dark Glass Rezmux\n"
            + "• Tombol Cepat 'RZ' + Rezmux Studio 3-Tab (Live Preview Asli)\n"
            + "• Wallpaper Background, Scale Mode, & Overlay Color Tint\n"
            + "• 8 Preset Tema, Ukuran Teks Live, Gaya Kursor, Font Custom, & Preset Extra Keys\n\n"
            + "Developer Termux Asli:\n"
            + "• Pencipta (2015): Fredrik Fornwall (@fornwall)\n"
            + "• Maintainer & Tim: Termux Development Team "
            + "(agnostic-apollo, Henrik Grimler, Vishal Biswas, Leonid Plyushch, & komunitas)\n"
            + "• Repositori Resmi: https://github.com/termux/termux-app\n"
            + "• Lisensi: GNU GPLv3";

    private CustomSettingsHelper() {
    }

    public static void attachPreferences(PreferenceFragmentCompat fragment, final Context context) {
        if (fragment == null || context == null) return;
        try {
            Preference customPref = fragment.findPreference("custom_appearance");
            if (customPref != null) {
                customPref.setOnPreferenceClickListener(preference -> {
                    CustomThemeManager.closeLiveDrawer();

                    Intent intent = new Intent(context, CustomThemeActivity.class);
                    context.startActivity(intent);

                    if (context instanceof Activity) {
                        Activity act = (Activity) context;
                        act.overridePendingTransition(0, 0);
                        act.finish();
                    }
                    return true;
                });
            }

            Preference creditPref = fragment.findPreference("mod_credit_info");
            if (creditPref != null) {
                creditPref.setOnPreferenceClickListener(preference -> {
                    new AlertDialog.Builder(context)
                        .setTitle("Tentang Rezmux & Developer Asli")
                        .setMessage(CREDIT_DIALOG_MESSAGE)
                        .setPositiveButton("Tutup", null)
                        .show();
                    return true;
                });
            }
        } catch (Throwable ignored) {
        }
    }
}
