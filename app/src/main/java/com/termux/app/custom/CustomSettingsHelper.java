package com.termux.app.custom;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;

import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

/**
 * Menghubungkan menu Rezmux Settings ke Rezmux Studio (live native overlay)
 * serta dialog informasi aplikasi & developer Rezmux.
 */
public final class CustomSettingsHelper {

    public static final String CREDIT_DIALOG_MESSAGE =
        "REZMUX — Terminal & Environment Suite\n\n"
            + "Developer: Aziz (aziz333</>)\n"
            + "Organisasi: REZZZ\n"
            + "Package ID: com.rezmux\n\n"
            + "Fitur Utama Rezmux:\n"
            + "• Lingkungan Terminal & Package Manager Rezmux (com.rezmux)\n"
            + "• Ikon, Sidebar Dark Glass, & Tombol Cepat 'RZ'\n"
            + "• Rezmux Studio 3-Tab (Live Preview Asli)\n"
            + "• Wallpaper Background, Scale Mode, & Overlay Color Tint\n"
            + "• 8 Preset Tema, Ukuran Teks Live, Gaya Kursor, Font Custom, & Preset Extra Keys";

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
                        .setTitle("Tentang Rezmux & Developer")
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
