package com.hatkid.mkxpz.gamepad;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.view.LayoutInflater;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.animation.AlphaAnimation;
import android.widget.RelativeLayout;

import com.hatkid.mkxpz.R;
import com.hatkid.mkxpz.utils.ViewUtils;

/**
 * Gamepad BS2 v1 (ala Coffin, disesuaikan VX Ace).
 *
 * Perubahan dari bawaan upstream:
 *  - Joystick analog (GamepadJoystick) + D-Pad (double-tap-to-run), satu slot
 *    kiri-bawah, bergantian per mode di pengaturan.
 *  - Tombol aksi hanya yang dipakai game: A (Z -> Input::C, serang/confirm),
 *    B (X -> Input::B, batal/menu), L/R (Q/W, page up/down), LARI
 *    (SHIFT_LEFT -> Input::A, dash) + tombol panel pengaturan (≡, tanpa key).
 *  - DIHAPUS: C (tombol mati di RGSS3 — C hanya terikat untuk RGSS1),
 *    X/Y/Z/CTRL/ALT (tidak dipakai script game; CTRL hanya ITEM_KEEPER 100x).
 *  - Label tombol = nama gamepad (A/B/L/R/LARI/≡), bukan nama key keyboard.
 *  - Ukuran diterapkan dengan re-inflate layout (ViewUtils.resize bersifat
 *    multiplikatif, tidak idempotent — rebuild bersih lebih aman).
 */
public class Gamepad
{
    private GamepadConfig mGamepadConfig = null;
    private boolean mInvisible = false;

    private Context mContext = null;
    private ViewGroup mParent = null;

    private OnKeyDownListener mOnKeyDownListener = key -> {};
    private OnKeyUpListener mOnKeyUpListener = key -> {};

    public interface OnKeyDownListener
    {
        void onKeyDown(int key);
    }

    public interface OnKeyUpListener
    {
        void onKeyUp(int key);
    }

    public void setOnKeyDownListener(OnKeyDownListener onKeyDownListener)
    {
        mOnKeyDownListener = onKeyDownListener;
    }

    public void setOnKeyUpListener(OnKeyUpListener onKeyUpListener)
    {
        mOnKeyUpListener = onKeyUpListener;
    }

    private Runnable mOnSettingsClickListener = () -> {};

    public void setOnSettingsClickListener(Runnable listener)
    {
        mOnSettingsClickListener = (listener != null) ? listener : () -> {};
    }

    private RelativeLayout mGamepadLayout;

    // Gamepad controls
    private GamepadJoystick gpadJoystick;
    private GamepadDPad gpadDPad;
    private GamepadButton gpadBtnA;
    private GamepadButton gpadBtnB;
    private GamepadButton gpadBtnL;
    private GamepadButton gpadBtnR;
    private GamepadButton gpadBtnSHIFT;
    private GamepadButton gpadBtnSettings;

    public void init(GamepadConfig gpadConfig, boolean invisible)
    {
        mGamepadConfig = gpadConfig;
        mInvisible = invisible;
    }

    public GamepadConfig getConfig()
    {
        return mGamepadConfig;
    }

    @SuppressLint("ClickableViewAccessibility")
    public void attachTo(Context context, ViewGroup viewGroup)
    {
        mContext = context;
        mParent = viewGroup;

        // Setup layout of in-screen gamepad
        LayoutInflater inflater = (LayoutInflater) context.getSystemService(Context.LAYOUT_INFLATER_SERVICE);
        ViewGroup layout = (ViewGroup) inflater.inflate(R.layout.gamepad_layout, viewGroup);
        mGamepadLayout = layout.findViewById(R.id.gamepad_layout);

        if (mInvisible) {
            mGamepadLayout.setAlpha(0);
        }

        // Setup joystick, D-Pad and buttons
        gpadJoystick = layout.findViewById(R.id.joystick);
        gpadDPad = layout.findViewById(R.id.dpad);
        gpadBtnA = layout.findViewById(R.id.button_A);
        gpadBtnB = layout.findViewById(R.id.button_B);
        gpadBtnL = layout.findViewById(R.id.button_L);
        gpadBtnR = layout.findViewById(R.id.button_R);
        gpadBtnSHIFT = layout.findViewById(R.id.button_SHIFT);
        gpadBtnSettings = layout.findViewById(R.id.button_SETTINGS);

        // Setup in-screen gamepad listeners
        mGamepadLayout.setOnTouchListener((view, motionEvent) -> false);
        gpadJoystick.setOnKeyDownListener(key -> mOnKeyDownListener.onKeyDown(key));
        gpadJoystick.setOnKeyUpListener(key -> mOnKeyUpListener.onKeyUp(key));
        gpadDPad.setOnKeyDownListener(key -> mOnKeyDownListener.onKeyDown(key));
        gpadDPad.setOnKeyUpListener(key -> mOnKeyUpListener.onKeyUp(key));

        // Configure gamepad
        gpadDPad.isDiagonal = mGamepadConfig.diagonalMovement;
        gpadJoystick.setVibrateEnabled(mGamepadConfig.vibrate);

        // Setup buttons for gamepad
        initGamepadButtons();

        // Apply mode, scale and opacity from gamepad config
        applyMode();
        ViewUtils.resize(mGamepadLayout, mGamepadConfig.scale);
        ViewUtils.changeOpacity(mGamepadLayout, mGamepadConfig.opacity);
    }

    /**
     * Re-inflate layout dari XML (dipakai saat ukuran tombol berubah).
     * ViewUtils.resize mengalikan ukuran saat ini, jadi penerapan ulang dari
     * XML asli adalah satu-satunya cara yang idempotent.
     */
    public void rebuild()
    {
        if (mContext == null || mParent == null || mGamepadLayout == null)
            return;

        mParent.removeView(mGamepadLayout);
        mGamepadLayout = null;
        attachTo(mContext, mParent);
    }

    /**
     * Terapkan mode (joystick/dpad), diagonal + getar + opacity tanpa rebuild.
     */
    public void applySettings()
    {
        if (mGamepadLayout == null)
            return;

        if (gpadDPad != null)
            gpadDPad.isDiagonal = mGamepadConfig.diagonalMovement;
        if (gpadJoystick != null)
            gpadJoystick.setVibrateEnabled(mGamepadConfig.vibrate);

        applyMode();
        ViewUtils.changeOpacity(mGamepadLayout, mGamepadConfig.opacity);
    }

    private void applyMode()
    {
        if (gpadJoystick == null || gpadDPad == null)
            return;

        boolean useJoystick = GamepadConfig.MODE_JOYSTICK.equals(mGamepadConfig.mode);
        gpadJoystick.setVisibility(useJoystick ? View.VISIBLE : View.GONE);
        gpadDPad.setVisibility(useJoystick ? View.GONE : View.VISIBLE);
    }

    private void setGamepadButtonKey(GamepadButton gpadBtn, Integer keycode, String label, int bgResId)
    {
        gpadBtn.setBackgroundResource(bgResId);
        gpadBtn.setForegroundText(label);
        gpadBtn.setKey(keycode);
        gpadBtn.setOnKeyDownListener(key -> mOnKeyDownListener.onKeyDown(key));
        gpadBtn.setOnKeyUpListener(key -> mOnKeyUpListener.onKeyUp(key));
    }

    public void showView()
    {
        if (mGamepadLayout != null) {
            if (mGamepadLayout.getAlpha() == 0)
                mGamepadLayout.setAlpha(1);

            AlphaAnimation anim = new AlphaAnimation(0.0f, 1.0f);
            anim.setDuration(250);
            anim.setFillAfter(true);
            mGamepadLayout.startAnimation(anim);
        }
    }

    public void hideView()
    {
        if (mGamepadLayout != null) {
            AlphaAnimation anim = new AlphaAnimation(1.0f, 0.0f);
            anim.setDuration(500);
            anim.setFillAfter(true);
            mGamepadLayout.startAnimation(anim);
        }
    }

    private void initGamepadButtons()
    {
        // A = serang/confirm (Z -> Input::C), B = batal/menu (X -> Input::B)
        setGamepadButtonKey(gpadBtnA, mGamepadConfig.keycodeA, "A", R.drawable.gamepad_button_a);
        setGamepadButtonKey(gpadBtnB, mGamepadConfig.keycodeB, "B", R.drawable.gamepad_button_b);
        // L/R = page up/down di menu (Q/W -> Input::L/R)
        setGamepadButtonKey(gpadBtnL, mGamepadConfig.keycodeL, "L", R.drawable.gamepad_button_dark);
        setGamepadButtonKey(gpadBtnR, mGamepadConfig.keycodeR, "R", R.drawable.gamepad_button_dark);
        // LARI = dash (SHIFT_LEFT -> Input::A)
        setGamepadButtonKey(gpadBtnSHIFT, mGamepadConfig.keycodeSHIFT, "LARI", R.drawable.gamepad_button_square_dark);

        // Tombol panel pengaturan (tanpa key — membuka panel, bukan input game)
        gpadBtnSettings.setBackgroundResource(R.drawable.gamepad_button_dark);
        gpadBtnSettings.setForegroundText("\u2261");
        gpadBtnSettings.setOnKeyDownListener(key -> mOnSettingsClickListener.run());
        gpadBtnSettings.setOnKeyUpListener(key -> {});
    }

    public boolean processGamepadEvent(KeyEvent evt)
    {
        InputDevice device = evt.getDevice();

        if (device == null)
            return false;

        int sources = device.getSources();

        if (
            ((sources & InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD) &&
            ((sources & InputDevice.SOURCE_DPAD) != InputDevice.SOURCE_DPAD)
        )
            return false;

        int keycode = evt.getKeyCode();

        switch (evt.getAction())
        {
            case MotionEvent.ACTION_DOWN:
                mOnKeyDownListener.onKeyDown(keycode);
                break;

            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP:
                mOnKeyUpListener.onKeyUp(keycode);
                break;
        }

        return true;
    }

    public boolean processDPadEvent(MotionEvent evt)
    {
        InputDevice device = evt.getDevice();

        if (device == null)
            return false;

        int sources = device.getSources();

        if (((sources & InputDevice.SOURCE_DPAD) != InputDevice.SOURCE_DPAD))
            return false;

        float xAxis = evt.getAxisValue(MotionEvent.AXIS_HAT_X);
        float yAxis = evt.getAxisValue(MotionEvent.AXIS_HAT_Y);

        Integer keycode = null;

        if (Float.compare(yAxis, -1.0f) == 0)
            keycode = KeyEvent.KEYCODE_DPAD_UP;
        else if (Float.compare(yAxis, 1.0f) == 0)
            keycode = KeyEvent.KEYCODE_DPAD_DOWN;
        else if (Float.compare(xAxis, -1.0f) == 0)
            keycode = KeyEvent.KEYCODE_DPAD_LEFT;
        else if (Float.compare(xAxis, 1.0f) == 0)
            keycode = KeyEvent.KEYCODE_DPAD_RIGHT;

        if (keycode == null)
            return false;

        switch (evt.getAction())
        {
            case MotionEvent.ACTION_DOWN:
                mOnKeyDownListener.onKeyDown(keycode);
                break;

            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP:
                mOnKeyUpListener.onKeyUp(keycode);
                break;
        }

        return true;
    }
}
