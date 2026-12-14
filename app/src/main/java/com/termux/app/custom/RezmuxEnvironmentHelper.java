package com.termux.app.custom;

import android.content.Context;
import android.system.Os;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Menjaga kompatibilitas runtime & branding environment Rezmux ($PREFIX):
 * - Menghubungkan wrapper native librezmux_debpatch.so ke APT/dpkg agar pkg/apt
 *   dapat memasang paket .deb standar ke prefix /data/data/com.rezmux tanpa error.
 * - Menjaga profile.d/rezmux.sh dan MOTD tetap menggunakan identitas Rezmux.
 */
public final class RezmuxEnvironmentHelper {

    private static final String PREFIX = "/data/data/com.rezmux/files/usr";
    private static final String REZMUX_DPKG_PATH = PREFIX + "/libexec/rezmux-dpkg";
    private static final String APT_CONF_PATH = PREFIX + "/etc/apt/apt.conf.d/00-rezmux-dpkg.conf";
    private static final String PROFILE_SCRIPT_PATH = PREFIX + "/etc/profile.d/rezmux.sh";
    private static final String MOTD_PATH = PREFIX + "/etc/motd";
    private static final String MOTD_SH_PATH = PREFIX + "/etc/motd.sh";

    private static final String APT_CONF_CONTENT =
        "// Rezmux native dpkg prefix wrapper\n"
            + "Dir::Bin::dpkg \"" + REZMUX_DPKG_PATH + "\";\n";

    private static final String PROFILE_SCRIPT_CONTENT =
        "# Rezmux environment & dpkg wrapper\n"
            + "dpkg() {\n"
            + "    if [ -x \"" + REZMUX_DPKG_PATH + "\" ]; then\n"
            + "        \"" + REZMUX_DPKG_PATH + "\" \"$@\"\n"
            + "    else\n"
            + "        command dpkg \"$@\"\n"
            + "    fi\n"
            + "}\n"
            + "alias rezmux-setup-storage='termux-setup-storage'\n"
            + "alias rezmux-change-repo='termux-change-repo'\n"
            + "alias rezmux-reload-settings='termux-reload-settings'\n"
            + "alias rezmux-info='termux-info'\n"
            + "alias rezmux-open='termux-open'\n"
            + "alias rezmux-open-url='termux-open-url'\n";

    private static final String REZMUX_MOTD_CONTENT =
        "\nWelcome to Rezmux!\n"
            + "Developer: Aziz (aziz333</>)\n\n"
            + "Working with packages:\n"
            + " * Search:  pkg search <query>\n"
            + " * Install: pkg install <package>\n"
            + " * Upgrade: pkg upgrade\n"
            + " * Storage: rezmux-setup-storage\n\n";

    private RezmuxEnvironmentHelper() {
    }

    public static void ensureConfigured(Context context) {
        if (context == null) return;
        try {
            File prefixDir = new File(PREFIX);
            if (!prefixDir.isDirectory()) return;

            String nativeLibDir = context.getApplicationInfo().nativeLibraryDir;
            if (nativeLibDir != null) {
                File debpatchBin = new File(nativeLibDir, "librezmux_debpatch.so");
                if (debpatchBin.isFile()) {
                    ensureDpkgWrapperLink(debpatchBin.getAbsolutePath());
                    writeIfChanged(new File(APT_CONF_PATH), APT_CONF_CONTENT, 0644);
                }
            }

            writeIfChanged(new File(PROFILE_SCRIPT_PATH), PROFILE_SCRIPT_CONTENT, 0644);
            ensureRezmuxMotd();
        } catch (Throwable ignored) {
        }
    }

    private static void ensureDpkgWrapperLink(String targetBinaryPath) {
        try {
            File linkFile = new File(REZMUX_DPKG_PATH);
            File parent = linkFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }

            try {
                String existingTarget = Os.readlink(REZMUX_DPKG_PATH);
                if (targetBinaryPath.equals(existingTarget)) {
                    return;
                }
            } catch (Throwable ignored) {
            }

            try {
                Os.remove(REZMUX_DPKG_PATH);
            } catch (Throwable ignored) {
                //noinspection ResultOfMethodCallIgnored
                linkFile.delete();
            }

            try {
                Os.symlink(targetBinaryPath, REZMUX_DPKG_PATH);
                return;
            } catch (Throwable ignored) {
            }

            // Fallback: wrapper shell script jika symlink tidak diizinkan
            String script = "#!" + PREFIX + "/bin/sh\nexec \"" + targetBinaryPath + "\" --dpkg-wrap \"$@\"\n";
            writeIfChanged(linkFile, script, 0755);
        } catch (Throwable ignored) {
        }
    }

    private static void ensureRezmuxMotd() {
        try {
            File motdFile = new File(MOTD_PATH);
            if (motdFile.isFile()) {
                String existing = readText(motdFile);
                if (existing == null || existing.contains("Termux") || existing.contains("termux.dev")
                    || !existing.contains("Rezmux")) {
                    writeIfChanged(motdFile, REZMUX_MOTD_CONTENT, 0644);
                }
            }

            File motdShFile = new File(MOTD_SH_PATH);
            if (motdShFile.isFile()) {
                String existing = readText(motdShFile);
                if (existing != null && existing.contains("Termux")) {
                    String replaced = existing.replace("Termux", "Rezmux");
                    writeIfChanged(motdShFile, replaced, 0755);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static String readText(File file) {
        try (FileInputStream fis = new FileInputStream(file);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = fis.read(buf)) > 0) {
                baos.write(buf, 0, n);
            }
            return new String(baos.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable e) {
            return null;
        }
    }

    private static void writeIfChanged(File file, String content, int mode) {
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            if (file.isFile()) {
                String existing = readText(file);
                if (content.equals(existing)) return;
            }
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(content.getBytes(StandardCharsets.UTF_8));
            }
            try {
                Os.chmod(file.getAbsolutePath(), mode);
            } catch (Throwable ignored) {
            }
        } catch (Throwable ignored) {
        }
    }
}
