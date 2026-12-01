package com.hatkid.mkxpz.gamepad;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.KeyEvent;

/**
 * Konfigurasi gamepad BS2 — tersimpan di SharedPreferences "bs2_gamepad"
 * (bertahan antar sesi; panel pengaturan mengubahnya).
 *
 * Default baru (v1 gamepad BS2): mode joystick, opacity 70, scale 100,
 * diagonal mati, getar nyala, FPS mati. (Bawaan upstream: opacity 30 —
 * terlalu samar untuk tombol bertema baru.)
 *
 * Pemetaan key (DIBUKTIKAN dari mkxp-z keybindings.cpp, RGSS2+):
 *  Z -> Input::C (confirm/serang), X -> Input::B (batal/menu),
 *  Q -> Input::L, W -> Input::R (page up/down menu),
 *  SHIFT_LEFT -> Input::A (lari/dash) + Shift.
 * Tombol C (KEYCODE_C) TIDAK dipakai: C hanya terikat untuk RGSS1.
 */
public class GamepadConfig
{
    public static final String PREFS_NAME = "bs2_gamepad";
    public static final String MODE_JOYSTICK = "joystick";
    public static final String MODE_DPAD = "dpad";

    /** In-screen gamepad settings **/

    // Opacity of view elements in percentage (default: 70)
    public Integer opacity = 70;

    // View elements scale in percentage (default: 100)
    public Integer scale = 100;

    // Whether use diagonal (8-way) movement on D-Pad (default: false)
    public Boolean diagonalMovement = false;

    // Movement mode: "joystick" (default) or "dpad"
    public String mode = MODE_JOYSTICK;

    // Vibrate briefly when entering run on the joystick (default: true)
    public Boolean vibrate = true;

    // Show the FPS counter (default: false)
    public Boolean showFps = false;

    /** Key bindings for each RGSS input **/
    public final Integer keycodeA = KeyEvent.KEYCODE_Z;
    public final Integer keycodeB = KeyEvent.KEYCODE_X;
    public final Integer keycodeL = KeyEvent.KEYCODE_Q;
    public final Integer keycodeR = KeyEvent.KEYCODE_W;
    public final Integer keycodeSHIFT = KeyEvent.KEYCODE_SHIFT_LEFT;

    public GamepadConfig()
    {
    }

    public GamepadConfig(Context context)
    {
        load(context);
    }

    public void load(Context context)
    {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        opacity = prefs.getInt("opacity", 70);
        scale = prefs.getInt("scale", 100);
        diagonalMovement = prefs.getBoolean("diagonal", false);
        mode = prefs.getString("mode", MODE_JOYSTICK);
        vibrate = prefs.getBoolean("vibrate", true);
        showFps = prefs.getBoolean("showFps", false);

        if (opacity < 10) opacity = 10;
        if (opacity > 100) opacity = 100;
        // Rentang ukuran tombol mengikuti mockup owner (slider 50..150)
        if (scale < 50) scale = 50;
        if (scale > 150) scale = 150;
        if (!MODE_JOYSTICK.equals(mode) && !MODE_DPAD.equals(mode))
            mode = MODE_JOYSTICK;
    }

    public void save(Context context)
    {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit()
            .putInt("opacity", opacity)
            .putInt("scale", scale)
            .putBoolean("diagonal", diagonalMovement)
            .putString("mode", mode)
            .putBoolean("vibrate", vibrate)
            .putBoolean("showFps", showFps)
            .apply();
    }
}
