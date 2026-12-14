# Termux Custom Appearance (Built from Official v0.118.3 Source)

> **Catatan:** Hasil modif saja tanpa mengubah apapun pada core/sistem Termux.
> **Developer Termux asli:** **Fredrik Fornwall** (`@fornwall`) & **Termux Development Team** (`https://github.com/termux/termux-app`, lisensi **GNU GPLv3**).

## Fitur Modifikasi Tampilan
1. **Menu Settings → `Custom Tampilan (Background & Teks)`**
   - **100% Native Live Preview Asli:** panel bottom-sheet transparan langsung di atas layar terminal Termux asli (tanpa preview palsu/gimmick) + tombol **`Intip`** untuk melihat terminal penuh.
   - **Custom Wallpaper Background:** pilih foto dari galeri, toggle on/off, slider **Kegelapan Overlay (0–95%)**, slider **Gelap Bar Extra Keys (0–100%)**.
   - **6 Preset Tema 1-Klik:** Default, Cyber Neon, Matrix, Dracula, Tokyo Night, Sakura Dark.
   - **Custom Warna Manual:** atur warna teks (`foreground`), background solid (`background`), dan kursor (`cursor`) dengan hex `#RRGGBB` + quick color swatches (live update ke terminal asli + sinkron ke `~/.termux/colors.properties`).
   - **Custom Font (`.ttf` / `.otf`):** pilih & validasi font langsung dari penyimpanan HP + tombol reset default.
   - **Reset Semua** ke bawaan Termux 1 klik.
2. **Menu Settings → `Info Modifikasi & Developer Asli`**
   - Menampilkan keterangan *"Hasil modif saja tanpa mengubah apapun — Developer Termux asli: Fredrik Fornwall & Termux Team (github.com/termux)"*.

## File yang Ditambahkan / Dimodifikasi
- `app/src/main/java/com/termux/app/custom/CustomThemeManager.java`
- `app/src/main/java/com/termux/app/custom/CustomThemeActivity.java`
- `app/src/main/java/com/termux/app/custom/CustomSettingsHelper.java`
- `app/src/main/java/com/termux/app/TermuxActivity.java` (1 baris hook di `onResume`)
- `app/src/main/java/com/termux/app/terminal/TermuxTerminalSessionClient.java` (1 baris hook di `updateBackgroundColor`)
- `app/src/main/java/com/termux/app/activities/SettingsActivity.java` (1 baris hook di `onCreatePreferences`)
- `app/src/main/res/xml/root_preferences.xml`
- `app/src/main/res/values/strings.xml`
- `app/src/main/AndroidManifest.xml`
- `app/proguard-rules.pro`
- `.github/workflows/debug_build.yml`

## Cara Build APK dari Source Ini

### Cara 1 — Build Otomatis via GitHub Actions (Paling Mudah, Tanpa Install SDK di HP)
1. Buat repository baru di GitHub (misal `termux-app-custom`).
2. Push folder ini ke GitHub:
   ```bash
   cd ~/termux-app-custom
   git remote set-url origin https://github.com/<username>/termux-app-custom.git
   git push -u origin main
   ```
3. Buka tab **Actions** di GitHub → workflow **Build** jalan otomatis (~3 menit) → download artifact `termux-app_..._arm64-v8a` (atau `universal`)!

### Cara 2 — Build Lokal di PC / Laptop (Android SDK 30 + NDK 22 + JDK 11)
```bash
./gradlew assembleDebug
# Output APK ada di: app/build/outputs/apk/debug/
```
