package com.hatkid.mkxpz;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Map;

/**
 * Bahasa UI Black Souls II (launcher + panel Pengaturan) — Indonesia / Inggris.
 *
 * Pilihan bahasa disimpan di SharedPreferences yang sama dengan konfigurasi
 * gamepad ("bs2_gamepad", kunci "language": "id" / "en", bawaan "id").
 *
 * Berbeda dengan Coffin (paket JSON yang dimuat ulang saat boot), data game
 * VX Ace dibaca dari Game.rgss3a — mengganti bahasa game berarti repack
 * arsip (lihat GameInstall.applyPreferredLanguage). Karena database + script
 * sudah dimuat ke memori saat game jalan, bahasa GAME baru berlaku setelah
 * game ditutup dan dibuka lagi; bahasa PANEL + LAUNCHER berubah langsung
 * (UI Java dibaca ulang dari preferensi).
 */
public final class Bs2Lang {
    private Bs2Lang() {
    }

    public static final String LANG_ID = "id";
    public static final String LANG_EN = "en";

    private static final String PREFS = "bs2_gamepad";
    private static final String KEY_LANGUAGE = "language";

    private static final Map<String, String[]> STRINGS = new HashMap<>();

    static {
        // Launcher
        put("app_subtitle", "mkxp-z, RPG Maker VX Ace", "mkxp-z, RPG Maker VX Ace");
        put("status_installed", "Game terpasang. Selamat bermain.", "Game installed. Have fun.");
        put("status_not_installed", "Game belum terpasang.\nPasang file ZIP game untuk mulai bermain.",
                "Game not installed.\nInstall the game ZIP file to start playing.");
        put("status_installing", "Memasang file game, mohon tunggu…", "Installing game, please wait…");
        put("status_applying", "Menerapkan bahasa, mohon tunggu…", "Applying language, please wait…");
        put("btn_play", "Main", "Play");
        put("btn_install_zip", "Pasang file game (ZIP)", "Install game file (ZIP)");
        put("btn_export_save", "Ekstrak save", "Export save");
        put("footer_hint", "Pilih BLACK_SOULS_II-android.zip dari penyimpanan HP. Memasang ulang tidak menghapus save.",
                "Choose BLACK_SOULS_II-android.zip from your phone storage. Reinstalling does not delete saves.");
        put("note_id_installed", "Terjemahan Indonesia v%s terpasang", "Indonesian translation v%s installed");
        put("note_id_available", "Terjemahan Indonesia v%s tersedia — diterapkan otomatis saat %s ditekan.",
                "Indonesian translation v%s available — applied automatically when %s is pressed.");
        put("note_en_will_apply", "Bahasa Inggris akan dipakai — diterapkan otomatis saat %s ditekan.",
                "English will be used — applied automatically when %s is pressed.");
        put("note_en_installed", "Bahasa Inggris dipakai", "English is in use");
        put("apply_ok_id", "Terjemahan Indonesia v%s terpasang.", "Indonesian translation v%s installed.");
        put("apply_ok_en", "Bahasa Inggris terpasang.", "English installed.");
        put("apply_fail", "Gagal menerapkan bahasa: %s", "Failed to apply language: %s");
        put("apply_fail_hint", "Game tetap bisa dimainkan dengan bahasa yang terpasang.",
                "You can still play with the installed language.");
        put("export_save_ok", "Save diekstrak (%s file).", "Saves exported (%s files).");
        put("export_save_fail", "Gagal mengekstrak save: %s", "Failed to export saves: %s");
        put("export_save_none", "Tidak ada save untuk diekstrak.", "No saves to export.");
        put("export_save_name", "BlackSoulsII-save-%s.zip", "BlackSoulsII-save-%s.zip");
        put("export_save_progress", "Mengekstrak save…", "Exporting saves…");
        put("phase_extract_id", "Mengekstrak paket terjemahan…", "Extracting translation pack…");
        put("phase_apply_id", "Menerapkan terjemahan ke arsip game…", "Applying translation to the game archive…");
        put("phase_extract_en", "Mengekstrak cadangan bahasa Inggris…", "Extracting English backup…");
        put("phase_apply_en", "Menerapkan bahasa Inggris ke arsip game…", "Applying English to the game archive…");
        put("backup_en_missing", "Cadangan bahasa Inggris tidak ditemukan. Pasang ulang file game (ZIP) untuk mengembalikan bahasa Inggris.",
                "English backup not found. Reinstall the game file (ZIP) to restore English.");
        // Panel Pengaturan
        put("settings_title", "Pengaturan", "Settings");
        put("tab_controls", "Kontrol", "Controls");
        put("tab_language", "Bahasa", "Language");
        put("tab_game", "Game", "Game");
        put("controls_movement", "Cara bergerak", "Movement");
        put("hint_joystick", "Dorong joystick jauh untuk lari.", "Push the joystick far to run.");
        put("hint_dpad", "Ketuk D-Pad 2x lalu tahan arah untuk lari.", "Double-tap the D-Pad, then hold a direction to run.");
        put("controls_size", "Ukuran tombol", "Button size");
        put("controls_opacity", "Transparansi", "Opacity");
        put("controls_diagonal", "Gerak diagonal (D-Pad 8 arah)", "Diagonal movement (8-way D-Pad)");
        put("controls_vibrate", "Getar saat mulai lari", "Vibrate when starting to run");
        put("lang_title", "Bahasa game", "Game language");
        put("lang_in_use", "dipakai", "in use");
        put("lang_not_in_use", "tidak dipakai", "not in use");
        put("lang_hint_id", "Dialog, pilihan, dan menu tampil dalam Bahasa Indonesia.",
                "Dialogue, choices, and menus appear in Indonesian.");
        put("lang_hint_en", "Dialog, pilihan, dan menu tampil dalam bahasa Inggris.",
                "Dialogue, choices, and menus appear in English.");
        put("lang_switching", "Mengganti bahasa…", "Switching language…");
        put("lang_switched_restart", "Bahasa diubah ke %s. Tutup game lalu buka lagi untuk memakai bahasa ini.",
                "Language changed to %s. Close the game and reopen it to use this language.");
        put("lang_switch_fail", "Gagal mengganti bahasa: %s", "Failed to switch language: %s");
        put("lang_restart_btn", "Mulai ulang game", "Restart game");
        put("lang_tap_to_switch", "Ketuk bahasa lain untuk beralih", "Tap another language to switch");
        put("game_show_fps", "Tampilkan FPS", "Show FPS");
        put("game_close", "Tutup game", "Close game");
        put("game_close_hint", "Menutup aplikasi sepenuhnya. Mau ganti file game? Tutup game, buka lagi aplikasi, lalu pilih ZIP baru. Save aman.",
                "Closes the app completely. Want to change the game file? Close the game, reopen the app, then pick a new ZIP. Saves are safe.");
        put("game_version", "Gamepad BS2 v1, mkxp-z 2.4.2, RGSS3", "Gamepad BS2 v1, mkxp-z 2.4.2, RGSS3");
    }

    private static void put(String key, String id, String en) {
        STRINGS.put(key, new String[]{id, en});
    }

    /** Bahasa UI yang dipilih ("id" / "en"). */
    public static String getLanguage(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String lang = p.getString(KEY_LANGUAGE, LANG_ID);
        return LANG_EN.equals(lang) ? LANG_EN : LANG_ID;
    }

    public static void setLanguage(Context ctx, String lang) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        p.edit().putString(KEY_LANGUAGE, LANG_EN.equals(lang) ? LANG_EN : LANG_ID).apply();
    }

    /** Nama tampilan sebuah bahasa ("Bahasa Indonesia" / "English"). */
    public static String displayName(String lang) {
        return LANG_EN.equals(lang) ? "English" : "Bahasa Indonesia";
    }

    /** String untuk bahasa yang dipilih; %s diisi argumen secara berurutan. */
    public static String get(Context ctx, String key, Object... args) {
        String[] pair = STRINGS.get(key);
        String template = pair == null ? key : (LANG_EN.equals(getLanguage(ctx)) ? pair[1] : pair[0]);
        if (args == null || args.length == 0) {
            return template;
        }
        try {
            return String.format(template, args);
        } catch (Exception e) {
            return template;
        }
    }
}
