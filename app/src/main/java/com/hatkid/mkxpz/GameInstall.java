package com.hatkid.mkxpz;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Helper pemasangan game ala Coffin: file ZIP game dipilih user lewat
 * Storage Access Framework (ACTION_OPEN_DOCUMENT), lalu diekstrak ke
 * penyimpanan privat aplikasi (getFilesDir()/game). Tidak butuh
 * All Files Access / MANAGE_EXTERNAL_STORAGE dan tidak butuh user
 * menyalin file manual di Android 14.
 *
 * Game dianggap terpasang bila Game.rgss3a + mkxp.json ada di folder game.
 * Pemasangan ulang (ganti file game) mengekstrak ke folder sementara
 * (game.tmp) lalu menukar dengan folder lama — save (Save*.rvdata2) dan
 * Config.rvdata2 dari pemasangan lama dipindahkan dulu sehingga
 * progres tidak hilang (save-safe, seperti "Ganti file game" di Coffin).
 */
public class GameInstall {
    private static final String TAG = "mkxp-z[Install]";

    public static final String GAME_DIR_NAME = "game";
    public static final String GAME_TMP_DIR_NAME = "game.tmp";
    public static final String RGSS_ARCHIVE = "Game.rgss3a";
    public static final String CONFIG_JSON = "mkxp.json";

    /** Isi mkxp.json standar (sama seperti di ZIP HP): RGSS3 + preload win32_wrap.rb. */
    private static final String MKXP_JSON_CONTENT =
            "{\"rgssVersion\":3,\"preloadScript\":[\"win32_wrap.rb\"],"
            + "\"fullscreen\":true,\"fixedAspectRatio\":true,"
            + "\"smoothScaling\":false,\"vsync\":false}";

    private static final int BUFFER_SIZE = 131072; // 128 KB

    public interface ProgressListener {
        void onProgress(long bytesRead, long totalBytes, int entriesDone, String currentEntry);
        void onFinished(boolean ok, String message);
    }

    public static File getGameDir(Context ctx) {
        return new File(ctx.getFilesDir(), GAME_DIR_NAME);
    }

    public static File getGameTmpDir(Context ctx) {
        return new File(ctx.getFilesDir(), GAME_TMP_DIR_NAME);
    }

    public static boolean isGameInstalled(Context ctx) {
        File dir = getGameDir(ctx);
        return new File(dir, RGSS_ARCHIVE).exists()
                && new File(dir, CONFIG_JSON).exists();
    }

    // --- Paket bahasa (data-id.zip, aset APK) + cadangan Inggris ---
    // Arsip game TIDAK bisa ditimpa file lepas (mkxp-z memuat Game.rgss3a
    // lebih dulu daripada folder game — dibuktikan dari physfs 3.2.0:
    // addPath arsip dulu, lalu "." — jadi file Data lepas tidak menang).
    // Karena itu bahasa dipasang dengan REPACK arsip di HP:
    // data-id.zip (aset APK, berisi .rvdata2 yang sudah diterjemahkan)
    // diekstrak ke folder sementara, lalu Rgss3aPacker menulis Game.rgss3a
    // baru (entri tak tersentuh disalin enkripsinya verbatim), diverifikasi
    // (tabel + ukuran entri), lalu ditukar secara atomik. Marker
    // .translation-id di folder game mencatat versi paket yang terpasang
    // (ada = Indonesia, tidak ada = Inggris asli).
    //
    // Beralih kembali ke Inggris: sebelum paket Indonesia pertama kali
    // diterapkan, file Data Inggris asli yang akan diganti dicadangkan ke
    // .translation-en.zip (dibuat dari arsip yang terpasang, ~2,6 MB).
    // Beralih bahasa = repack dengan paket yang sesuai (data-id.zip untuk
    // Indonesia, .translation-en.zip untuk Inggris). Bahasa GAME baru
    // berlaku setelah game ditutup dan dibuka lagi (database + script
    // sudah dimuat ke memori); bahasa PANEL + LAUNCHER berubah langsung
    // (UI Java dibaca ulang dari preferensi, lihat Bs2Lang).
    public static final String TRANSLATION_PACK_ASSET = "data-id.zip";
    public static final String TRANSLATION_VERSION_ASSET = "data-id-version.txt";
    public static final String TRANSLATION_TMP_DIR_NAME = "game.tmp-data";
    public static final String TRANSLATION_MARKER = ".translation-id";
    public static final String TRANSLATION_BACKUP_EN = ".translation-en.zip";
    public static final String TRANSLATION_NEW_ARCHIVE = "Game.rgss3a.new";
    public static final String TRANSLATION_BACKUP_ARCHIVE = "Game.rgss3a.bak";

    public interface TranslationProgressListener {
        void onProgress(long doneBytes, long totalBytes, String phase);
        void onFinished(boolean ok, String message);
    }

    /** Baca "version=N" dari sebuah file teks versi (aset / marker). */
    private static String readVersionText(String text) {
        if (text == null) {
            return null;
        }
        for (String line : text.split("\n")) {
            line = line.trim();
            if (line.startsWith("version=")) {
                return line.substring("version=".length()).trim();
            }
        }
        return null;
    }

    private static String readAssetText(Context ctx, String assetName) {
        InputStream in = null;
        try {
            in = ctx.getAssets().open(assetName);
            byte[] buf = new byte[8192];
            StringBuilder sb = new StringBuilder();
            int n;
            while ((n = in.read(buf)) != -1) {
                sb.append(new String(buf, 0, n, java.nio.charset.StandardCharsets.UTF_8));
            }
            return sb.toString();
        } catch (Exception e) {
            return null;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    /** Versi paket terjemahan yang dibawa APK ini (null bila APK tanpa paket). */
    public static String getAssetTranslationVersion(Context ctx) {
        return readVersionText(readAssetText(ctx, TRANSLATION_VERSION_ASSET));
    }

    /** Versi paket terjemahan yang sudah terpasang di folder game (null bila belum). */
    public static String getInstalledTranslationVersion(Context ctx) {
        File marker = new File(getGameDir(ctx), TRANSLATION_MARKER);
        if (!marker.exists()) {
            return null;
        }
        try {
            FileInputStream in = new FileInputStream(marker);
            byte[] buf = new byte[(int) marker.length()];
            int pos = 0;
            while (pos < buf.length) {
                int got = in.read(buf, pos, buf.length - pos);
                if (got < 0) {
                    break;
                }
                pos += got;
            }
            in.close();
            return readVersionText(new String(buf, 0, pos,
                    java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception e) {
            return null;
        }
    }

    /** Bahasa game yang terpasang ("id" bila marker ada, "en" bila tidak). */
    public static String getInstalledLanguage(Context ctx) {
        return getInstalledTranslationVersion(ctx) != null ? Bs2Lang.LANG_ID : Bs2Lang.LANG_EN;
    }

    /** Bahasa yang dipilih user (preferensi, bawaan "id"). */
    public static String getPreferredLanguage(Context ctx) {
        return Bs2Lang.getLanguage(ctx);
    }

    /** True bila bahasa terpasang belum sesuai pilihan (atau paket Indonesia ada versi baru). */
    public static boolean isLanguageUpdateAvailable(Context ctx) {
        if (!isGameInstalled(ctx)) {
            return false;
        }
        String preferred = getPreferredLanguage(ctx);
        String installed = getInstalledLanguage(ctx);
        if (!preferred.equals(installed)) {
            return true;
        }
        if (Bs2Lang.LANG_ID.equals(preferred)) {
            String asset = getAssetTranslationVersion(ctx);
            if (asset == null) {
                return false;
            }
            String installedVer = getInstalledTranslationVersion(ctx);
            return !asset.equals(installedVer);
        }
        return false;
    }

    /**
     * Terapkan bahasa yang dipilih user (repack Game.rgss3a).
     * Dijalankan di thread latar oleh pemanggil. Aman dipanggil saat game
     * sedang berjalan: engine memegang arsip lama lewat file descriptor
     * yang tetap valid setelah rename; bahasa baru berlaku saat game
     * dibuka lagi.
     */
    public static void applyPreferredLanguage(final Context ctx,
                                              final TranslationProgressListener listener) {
        if (Bs2Lang.LANG_EN.equals(getPreferredLanguage(ctx))) {
            applyEnglishPack(ctx, listener);
        } else {
            applyTranslationPack(ctx, listener);
        }
    }

    /**
     * Terapkan paket terjemahan Indonesia ke Game.rgss3a yang terpasang.
     * Dijalankan di thread latar oleh pemanggil.
     */
    public static void applyTranslationPack(final Context ctx,
                                            final TranslationProgressListener listener) {
        File gameDir = getGameDir(ctx);
        File tmpDir = new File(ctx.getFilesDir(), TRANSLATION_TMP_DIR_NAME);
        File archive = new File(gameDir, RGSS_ARCHIVE);
        File newArchive = new File(gameDir, TRANSLATION_NEW_ARCHIVE);
        File backupArchive = new File(gameDir, TRANSLATION_BACKUP_ARCHIVE);
        try {
            String versionText = readAssetText(ctx, TRANSLATION_VERSION_ASSET);
            String version = readVersionText(versionText);
            if (version == null) {
                throw new IOException("Paket terjemahan tidak ditemukan di APK");
            }
            if (!archive.exists()) {
                throw new IOException("Game.rgss3a belum terpasang");
            }
            // 1. Ekstrak paket ke folder sementara (hanya Data/*.rvdata2)
            deleteRecursive(tmpDir);
            if (!tmpDir.mkdirs()) {
                throw new IOException("Tidak bisa membuat folder sementara");
            }
            listener.onProgress(0, 1, Bs2Lang.get(ctx, "phase_extract_id"));
            int extracted = extractTranslationPack(ctx, tmpDir);
            Log.i(TAG, "Paket terjemahan diekstrak: " + extracted + " file");
            // 1b. Cadangkan file Data Inggris asli (hanya bila arsip saat ini
            // masih Inggris — marker belum ada — dan cadangan belum ada).
            // Cadangan ini yang memungkinkan beralih kembali ke Inggris.
            File backupEn = new File(gameDir, TRANSLATION_BACKUP_EN);
            if (!backupEn.exists() && getInstalledTranslationVersion(ctx) == null) {
                java.util.Set<String> names = new java.util.HashSet<>();
                File[] patchFiles = tmpDir.listFiles();
                if (patchFiles != null) {
                    for (File f : patchFiles) {
                        if (f.isFile() && f.getName().endsWith(".rvdata2")) {
                            names.add(f.getName());
                        }
                    }
                }
                int backed = Rgss3aPacker.extractToZip(archive, backupEn, names);
                Log.i(TAG, "Cadangan Inggris dibuat: " + backed + " file");
            }
            // 2. Repack arsip (tulis ke Game.rgss3a.new dulu)
            if (newArchive.exists()) {
                newArchive.delete();
            }
            Rgss3aPacker.repack(archive, tmpDir, newArchive,
                    new Rgss3aPacker.ProgressListener() {
                        @Override
                        public void onProgress(long done, long total) {
                            listener.onProgress(done, total,
                                    Bs2Lang.get(ctx, "phase_apply_id"));
                        }
                    });
            // 3. Verifikasi arsip baru: tabel sama + ukuran entri pengganti cocok
            verifyRepackedArchive(archive, newArchive, tmpDir);
            // 4. Tukar atomik: lama -> .bak, baru -> Game.rgss3a, hapus .bak
            if (backupArchive.exists()) {
                backupArchive.delete();
            }
            if (!archive.renameTo(backupArchive)) {
                throw new IOException("Gagal mencadangkan arsip lama");
            }
            if (!newArchive.renameTo(archive)) {
                backupArchive.renameTo(archive); // pulihkan
                throw new IOException("Gagal menukar arsip baru");
            }
            backupArchive.delete();
            // 5. Tulis marker versi (isi file versi aset, apa adanya)
            OutputStream os = new BufferedOutputStream(
                    new FileOutputStream(new File(gameDir, TRANSLATION_MARKER)));
            os.write(versionText.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            os.close();
            deleteRecursive(tmpDir);
            listener.onFinished(true, Bs2Lang.get(ctx, "apply_ok_id", version));
        } catch (Exception e) {
            Log.e(TAG, "apply translation failed", e);
            deleteRecursive(tmpDir);
            if (newArchive.exists()) {
                newArchive.delete();
            }
            // Pulihkan arsip lama bila tukar gagal di tengah jalan
            if (!archive.exists() && backupArchive.exists()) {
                backupArchive.renameTo(archive);
            }
            listener.onFinished(false, Bs2Lang.get(ctx, "apply_fail", e.getMessage()));
        }
    }

    /**
     * Terapkan bahasa Inggris (repack dengan cadangan .translation-en.zip).
     * Dijalankan di thread latar oleh pemanggil.
     */
    public static void applyEnglishPack(final Context ctx,
                                        final TranslationProgressListener listener) {
        File gameDir = getGameDir(ctx);
        File tmpDir = new File(ctx.getFilesDir(), TRANSLATION_TMP_DIR_NAME);
        File archive = new File(gameDir, RGSS_ARCHIVE);
        File newArchive = new File(gameDir, TRANSLATION_NEW_ARCHIVE);
        File backupArchive = new File(gameDir, TRANSLATION_BACKUP_ARCHIVE);
        File backupEn = new File(gameDir, TRANSLATION_BACKUP_EN);
        try {
            if (!archive.exists()) {
                throw new IOException("Game.rgss3a belum terpasang");
            }
            if (!backupEn.exists()) {
                throw new IOException(Bs2Lang.get(ctx, "backup_en_missing"));
            }
            // 1. Ekstrak cadangan Inggris ke folder sementara
            deleteRecursive(tmpDir);
            if (!tmpDir.mkdirs()) {
                throw new IOException("Tidak bisa membuat folder sementara");
            }
            listener.onProgress(0, 1, Bs2Lang.get(ctx, "phase_extract_en"));
            int extracted = extractBackupEn(backupEn, tmpDir);
            Log.i(TAG, "Cadangan Inggris diekstrak: " + extracted + " file");
            // 2. Repack arsip (tulis ke Game.rgss3a.new dulu)
            if (newArchive.exists()) {
                newArchive.delete();
            }
            Rgss3aPacker.repack(archive, tmpDir, newArchive,
                    new Rgss3aPacker.ProgressListener() {
                        @Override
                        public void onProgress(long done, long total) {
                            listener.onProgress(done, total,
                                    Bs2Lang.get(ctx, "phase_apply_en"));
                        }
                    });
            // 3. Verifikasi arsip baru
            verifyRepackedArchive(archive, newArchive, tmpDir);
            // 4. Tukar atomik
            if (backupArchive.exists()) {
                backupArchive.delete();
            }
            if (!archive.renameTo(backupArchive)) {
                throw new IOException("Gagal mencadangkan arsip lama");
            }
            if (!newArchive.renameTo(archive)) {
                backupArchive.renameTo(archive); // pulihkan
                throw new IOException("Gagal menukar arsip baru");
            }
            backupArchive.delete();
            // 5. Hapus marker (tidak ada marker = bahasa Inggris terpasang)
            File marker = new File(gameDir, TRANSLATION_MARKER);
            if (marker.exists()) {
                marker.delete();
            }
            deleteRecursive(tmpDir);
            listener.onFinished(true, Bs2Lang.get(ctx, "apply_ok_en"));
        } catch (Exception e) {
            Log.e(TAG, "apply english failed", e);
            deleteRecursive(tmpDir);
            if (newArchive.exists()) {
                newArchive.delete();
            }
            if (!archive.exists() && backupArchive.exists()) {
                backupArchive.renameTo(archive);
            }
            listener.onFinished(false, Bs2Lang.get(ctx, "apply_fail", e.getMessage()));
        }
    }

    /** Ekstrak .translation-en.zip (cadangan) ke tmpDir; kembalikan jumlah file. */
    private static int extractBackupEn(File backupZip, File tmpDir) throws IOException {
        ZipInputStream zis = new ZipInputStream(
                new BufferedInputStream(new FileInputStream(backupZip)));
        ZipEntry entry;
        int count = 0;
        byte[] buf = new byte[BUFFER_SIZE];
        String tmpCanonical = tmpDir.getCanonicalPath() + File.separator;
        while ((entry = zis.getNextEntry()) != null) {
            String name = entry.getName().replace('\\', '/');
            if (name.isEmpty() || name.contains("..") || name.startsWith("/")) {
                zis.closeEntry();
                continue;
            }
            if (!name.startsWith("Data/") || !name.endsWith(".rvdata2")) {
                zis.closeEntry();
                continue;
            }
            File out = new File(tmpDir, name.substring("Data/".length()));
            if (!out.getCanonicalPath().startsWith(tmpCanonical)) {
                zis.closeEntry();
                continue;
            }
            if (entry.isDirectory()) {
                out.mkdirs();
            } else {
                File parent = out.getParentFile();
                if (parent != null) {
                    parent.mkdirs();
                }
                OutputStream os = new BufferedOutputStream(new FileOutputStream(out));
                int n;
                while ((n = zis.read(buf)) != -1) {
                    os.write(buf, 0, n);
                }
                os.close();
                count++;
            }
            zis.closeEntry();
        }
        zis.close();
        if (count == 0) {
            throw new IOException("Cadangan bahasa Inggris kosong");
        }
        return count;
    }

    // --- Ekstrak save (export) ---

    public interface SaveExportListener {
        void onFinished(boolean ok, String message, int count);
    }

    /** True bila ada file save (Save*.rvdata2) di folder game. */
    public static boolean hasSaves(Context ctx) {
        return countSaves(ctx) > 0;
    }

    /** Jumlah file save + Config.rvdata2 di folder game. */
    public static int countSaves(Context ctx) {
        File gameDir = getGameDir(ctx);
        File[] files = gameDir.listFiles();
        if (files == null) {
            return 0;
        }
        int n = 0;
        for (File f : files) {
            if (f.isFile() && isSaveOrConfig(f.getName())) {
                n++;
            }
        }
        return n;
    }

    /**
     * Ekstrak save ke ZIP di lokasi yang dipilih user (SAF ACTION_CREATE_DOCUMENT).
     * Isi ZIP: Save*.rvdata2 + Config.rvdata2 dari folder game.
     * Dijalankan di thread latar oleh pemanggil.
     */
    public static void exportSaves(final Context ctx, final android.net.Uri destUri,
                                   final SaveExportListener listener) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                File gameDir = getGameDir(ctx);
                File[] files = gameDir.listFiles();
                java.util.List<File> saves = new java.util.ArrayList<>();
                if (files != null) {
                    for (File f : files) {
                        if (f.isFile() && isSaveOrConfig(f.getName())) {
                            saves.add(f);
                        }
                    }
                }
                if (saves.isEmpty()) {
                    listener.onFinished(false, Bs2Lang.get(ctx, "export_save_none"), 0);
                    return;
                }
                try {
                    OutputStream out = new BufferedOutputStream(
                            ctx.getContentResolver().openOutputStream(destUri));
                    if (out == null) {
                        throw new IOException("Tidak bisa membuka file tujuan");
                    }
                    java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(out);
                    byte[] buf = new byte[BUFFER_SIZE];
                    for (File save : saves) {
                        java.util.zip.ZipEntry ze = new java.util.zip.ZipEntry(save.getName());
                        ze.setTime(save.lastModified());
                        zos.putNextEntry(ze);
                        InputStream in = new BufferedInputStream(new FileInputStream(save));
                        int n;
                        while ((n = in.read(buf)) != -1) {
                            zos.write(buf, 0, n);
                        }
                        in.close();
                        zos.closeEntry();
                    }
                    zos.close();
                    listener.onFinished(true,
                            Bs2Lang.get(ctx, "export_save_ok", saves.size()), saves.size());
                } catch (Exception e) {
                    Log.e(TAG, "export saves failed", e);
                    listener.onFinished(false, Bs2Lang.get(ctx, "export_save_fail", e.getMessage()), 0);
                }
            }
        }).start();
    }
    private static int extractTranslationPack(Context ctx, File tmpDir) throws IOException {
        InputStream in = ctx.getAssets().open(TRANSLATION_PACK_ASSET);
        ZipInputStream zis = new ZipInputStream(new BufferedInputStream(in));
        ZipEntry entry;
        int count = 0;
        byte[] buf = new byte[BUFFER_SIZE];
        String tmpCanonical = tmpDir.getCanonicalPath() + File.separator;
        while ((entry = zis.getNextEntry()) != null) {
            String name = entry.getName().replace('\\', '/');
            if (name.isEmpty() || name.contains("..") || name.startsWith("/")) {
                zis.closeEntry();
                continue;
            }
            // Hanya file Data/*.rvdata2 yang dipakai repack; version.txt diabaikan
            if (!name.startsWith("Data/") || !name.endsWith(".rvdata2")) {
                zis.closeEntry();
                continue;
            }
            File out = new File(tmpDir, name.substring("Data/".length()));
            if (!out.getCanonicalPath().startsWith(tmpCanonical)) {
                zis.closeEntry();
                continue;
            }
            if (entry.isDirectory()) {
                out.mkdirs();
            } else {
                File parent = out.getParentFile();
                if (parent != null) {
                    parent.mkdirs();
                }
                OutputStream os = new BufferedOutputStream(new FileOutputStream(out));
                int n;
                while ((n = zis.read(buf)) != -1) {
                    os.write(buf, 0, n);
                }
                os.close();
                count++;
            }
            zis.closeEntry();
        }
        zis.close();
        if (count == 0) {
            throw new IOException("Paket terjemahan kosong (tidak ada .rvdata2)");
        }
        return count;
    }

    /** Verifikasi arsip hasil repack sebelum ditukar: jumlah entri sama,
     *  entri pengganti ukurannya == file patch, sisanya ukurannya sama. */
    private static void verifyRepackedArchive(File oldArchive, File newArchive, File tmpDir)
            throws IOException {
        java.util.List<Rgss3aPacker.Entry> oldTable = Rgss3aPacker.readTable(oldArchive);
        java.util.List<Rgss3aPacker.Entry> newTable = Rgss3aPacker.readTable(newArchive);
        if (oldTable.size() != newTable.size()) {
            throw new IOException("Jumlah entri arsip berubah: "
                    + oldTable.size() + " -> " + newTable.size());
        }
        for (int i = 0; i < oldTable.size(); i++) {
            Rgss3aPacker.Entry o = oldTable.get(i);
            Rgss3aPacker.Entry n = newTable.get(i);
            if (!o.name.equals(n.name) || o.magic != n.magic) {
                throw new IOException("Entri arsip berubah: " + o.name);
            }
            String base = o.name.substring(o.name.lastIndexOf('\\') + 1);
            File patch = new File(tmpDir, base);
            long expect = patch.isFile() ? patch.length() : o.size;
            if (n.size != expect) {
                throw new IOException("Ukuran entri salah: " + o.name);
            }
        }
    }

    /**
     * Ekstrak ZIP game ke folder sementara lalu tukar dengan folder game.
     * Dijalankan di thread latar oleh pemanggil; callback dipanggil dari
     * thread yang sama (pemanggil yang memindahkan ke UI thread).
     *
     * @param ctx        context aplikasi
     * @param zipUri     Uri SAF dari file ZIP yang dipilih user
     * @param totalBytes ukuran terkompresi ZIP (untuk progres); <= 0 bila tak diketahui
     * @param listener   laporan progres + hasil akhir
     */
    public static void extractZip(Context ctx, Uri zipUri, long totalBytes,
                                  ProgressListener listener) {
        File tmpDir = getGameTmpDir(ctx);
        File gameDir = getGameDir(ctx);
        try {
            deleteRecursive(tmpDir);
            if (!tmpDir.mkdirs()) {
                throw new IOException("Tidak bisa membuat folder sementara");
            }

            CountingInputStream counting = new CountingInputStream(
                    new BufferedInputStream(
                            ctx.getContentResolver().openInputStream(zipUri)));
            ZipInputStream zis = new ZipInputStream(counting);
            ZipEntry entry;
            int entries = 0;
            byte[] buf = new byte[BUFFER_SIZE];
            String tmpCanonical = tmpDir.getCanonicalPath() + File.separator;
            while ((entry = zis.getNextEntry()) != null) {
                // ZIP memakai forward-slash; normalisasi bila ada backslash
                String name = entry.getName().replace('\\', '/');
                if (name.isEmpty() || name.contains("..") || name.startsWith("/")) {
                    // ZIP slip / entri tidak valid: lewati
                    zis.closeEntry();
                    continue;
                }
                // Lewati folder yang tidak dibutuhkan di Android
                // (hanya ada di ZIP asli: installer Windows + bonus)
                if (name.startsWith("_Redist/") || name.startsWith("Bonus/")) {
                    zis.closeEntry();
                    continue;
                }
                File out = new File(tmpDir, name);
                if (!out.getCanonicalPath().startsWith(tmpCanonical)) {
                    // Keluar dari folder tujuan: lewati
                    zis.closeEntry();
                    continue;
                }
                if (entry.isDirectory()) {
                    out.mkdirs();
                } else {
                    File parent = out.getParentFile();
                    if (parent != null) {
                        parent.mkdirs();
                    }
                    OutputStream os = new BufferedOutputStream(new FileOutputStream(out));
                    int n;
                    while ((n = zis.read(buf)) != -1) {
                        os.write(buf, 0, n);
                    }
                    os.close();
                }
                zis.closeEntry();
                entries++;
                listener.onProgress(counting.getCount(), totalBytes, entries, name);
            }
            zis.close();

            // ZIP asli (MediaFire) membungkus game dalam satu folder
            // ("BLACK SOULS II-SteamGG.NET/") — ratakan ke root bila perlu.
            flattenIfNeeded(tmpDir);

            if (!new File(tmpDir, RGSS_ARCHIVE).exists()) {
                throw new IOException("Game.rgss3a tidak ditemukan di dalam ZIP");
            }
            // ZIP asli tidak punya mkxp.json + win32_wrap.rb (itu yang
            // mencegah crash Steam/Win32API) — injeksikan bila tidak ada.
            injectMissingConfig(ctx, tmpDir);

            // Pindahkan save + config dari pemasangan lama (bila ada) ke hasil baru
            if (gameDir.exists()) {
                File[] oldFiles = gameDir.listFiles();
                if (oldFiles != null) {
                    for (File oldFile : oldFiles) {
                        if (isSaveOrConfig(oldFile.getName())) {
                            copyFile(oldFile, new File(tmpDir, oldFile.getName()));
                        }
                    }
                }
                deleteRecursive(gameDir);
            }

            if (!tmpDir.renameTo(gameDir)) {
                // Fallback bila rename gagal: salin lalu hapus folder sementara
                copyRecursive(tmpDir, gameDir);
                deleteRecursive(tmpDir);
                if (!isGameInstalled(ctx)) {
                    throw new IOException("Gagal memindahkan folder game");
                }
            }
            listener.onFinished(true, "Game terpasang (" + entries + " file).");
        } catch (Exception e) {
            Log.e(TAG, "extract failed", e);
            deleteRecursive(tmpDir);
            listener.onFinished(false, "Gagal memasang game: " + e.getMessage());
        }
    }

    /**
     * Bila Game.rgss3a tidak ada di root tmpDir tapi ada di dalam tepat satu
     * subfolder tingkat atas (mis. "BLACK SOULS II-SteamGG.NET/"), pindahkan
     * isi subfolder itu ke root (flatten).
     */
    private static void flattenIfNeeded(File tmpDir) throws IOException {
        if (new File(tmpDir, RGSS_ARCHIVE).exists()) {
            return;
        }
        File[] children = tmpDir.listFiles();
        if (children == null) {
            return;
        }
        File found = null;
        for (File child : children) {
            if (child.isDirectory() && new File(child, RGSS_ARCHIVE).exists()) {
                if (found != null) {
                    return; // lebih dari satu kandidat: jangan tebak
                }
                found = child;
            }
        }
        if (found == null) {
            return;
        }
        File[] inner = found.listFiles();
        if (inner != null) {
            for (File item : inner) {
                File dest = new File(tmpDir, item.getName());
                if (!item.renameTo(dest)) {
                    copyRecursive(item, dest);
                    deleteRecursive(item);
                }
            }
        }
        deleteRecursive(found);
        Log.i(TAG, "Folder game diratakan dari " + found.getName());
    }

    /** Tulis mkxp.json + win32_wrap.rb standar bila tidak ada di hasil ekstrak. */
    private static void injectMissingConfig(Context ctx, File tmpDir) throws IOException {
        File json = new File(tmpDir, CONFIG_JSON);
        if (!json.exists()) {
            OutputStream os = new BufferedOutputStream(new FileOutputStream(json));
            os.write(MKXP_JSON_CONTENT.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            os.close();
            Log.i(TAG, "mkxp.json diinjeksikan (tidak ada di ZIP)");
        }
        File wrap = new File(tmpDir, "win32_wrap.rb");
        if (!wrap.exists()) {
            InputStream in = ctx.getAssets().open("win32_wrap.rb");
            OutputStream os = new BufferedOutputStream(new FileOutputStream(wrap));
            byte[] buf = new byte[BUFFER_SIZE];
            int n;
            while ((n = in.read(buf)) != -1) {
                os.write(buf, 0, n);
            }
            os.close();
            in.close();
            Log.i(TAG, "win32_wrap.rb diinjeksikan (tidak ada di ZIP)");
        }
    }

    private static boolean isSaveOrConfig(String name) {
        if (name.equals(CONFIG_JSON)) {
            return true;
        }
        // Save01.rvdata2 .. Save99.rvdata2 (RGSS3)
        if (name.startsWith("Save") && name.endsWith(".rvdata2")) {
            String num = name.substring(4, name.length() - ".rvdata2".length());
            if (!num.isEmpty()) {
                for (int i = 0; i < num.length(); i++) {
                    if (!Character.isDigit(num.charAt(i))) {
                        return false;
                    }
                }
                return true;
            }
        }
        return false;
    }

    public static void deleteRecursive(File f) {
        if (f == null || !f.exists()) {
            return;
        }
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursive(child);
                }
            }
        }
        f.delete();
    }

    private static void copyFile(File src, File dst) throws IOException {
        File parent = dst.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        InputStream in = new BufferedInputStream(new FileInputStream(src));
        OutputStream out = new BufferedOutputStream(new FileOutputStream(dst));
        byte[] buf = new byte[BUFFER_SIZE];
        int n;
        while ((n = in.read(buf)) != -1) {
            out.write(buf, 0, n);
        }
        out.close();
        in.close();
    }

    private static void copyRecursive(File src, File dst) throws IOException {
        if (src.isDirectory()) {
            dst.mkdirs();
            File[] children = src.listFiles();
            if (children != null) {
                for (File child : children) {
                    copyRecursive(child, new File(dst, child.getName()));
                }
            }
        } else {
            copyFile(src, dst);
        }
    }

    /** InputStream yang menghitung byte yang sudah dibaca (untuk progres). */
    private static class CountingInputStream extends FilterInputStream {
        private long count = 0;

        CountingInputStream(InputStream in) {
            super(in);
        }

        @Override
        public int read() throws IOException {
            int b = super.read();
            if (b != -1) {
                count++;
            }
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int n = super.read(b, off, len);
            if (n > 0) {
                count += n;
            }
            return n;
        }

        long getCount() {
            return count;
        }
    }
}
