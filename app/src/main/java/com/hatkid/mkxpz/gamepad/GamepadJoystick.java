package com.hatkid.mkxpz.gamepad;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import com.hatkid.mkxpz.utils.DirectionUtils;
import com.hatkid.mkxpz.utils.DirectionUtils.Direction;

/**
 * Joystick analog untuk gamepad BS2 (ala Coffin, disesuaikan VX Ace).
 *
 * Mekanika (diambil persis dari virtual-gamepad.js v21 Coffin):
 *  - dead zone 0.15 (di bawah itu = tidak ada arah)
 *  - lari: masuk magnitudo >= 0.80, kembali jalan < 0.65 (hysteresis)
 *  - arah 4-way sumbu dominan (VX Ace pakai dir4 untuk gerak pemain)
 *  - lari = tahan KEYCODE_SHIFT_LEFT (RGSS Input::A / Shift)
 *  - getar 15 ms saat masuk lari (bila getar aktif)
 *
 * Arah dikirim sebagai KEYCODE_DPAD_* (jalur yang sama dengan GamepadDPad,
 * SDL Android memetakannya ke arrow scancode -> RGSS arah).
 */
public class GamepadJoystick extends View
{
    private static final float DEAD_ZONE = 0.15f;
    private static final float RUN_ENTER = 0.80f;
    private static final float RUN_EXIT = 0.65f;

    // Tema BS2: hitam + putih tulang + merah darah
    private static final int COLOR_BASE_FILL = Color.rgb(0x14, 0x14, 0x17);
    private static final int COLOR_BASE_RING = Color.rgb(0x3A, 0x3A, 0x42);
    private static final int COLOR_KNOB = Color.rgb(0xE8, 0xE6, 0xDF);
    private static final int COLOR_KNOB_STROKE = Color.WHITE;
    private static final int COLOR_RUN = Color.rgb(0x9E, 0x1B, 0x1B);

    private final Paint mBaseFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mBaseRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mKnobFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mKnobStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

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

    private boolean mVibrateEnabled = true;

    public void setVibrateEnabled(boolean enabled)
    {
        mVibrateEnabled = enabled;
    }

    // Geometri (dihitung di onSizeChanged)
    private float mCenterX;
    private float mCenterY;
    private float mBaseRadius;
    private float mKnobRadius;
    private float mTravelRadius;

    // Status sentuhan + arah
    private int mActivePointerId = -1;
    private float mKnobOffsetX;
    private float mKnobOffsetY;
    private Direction mCurrentDir = Direction.UNKNOWN;
    private boolean mRunning = false;

    public GamepadJoystick(Context context)
    {
        super(context);
        initPaints();
    }

    public GamepadJoystick(Context context, AttributeSet attrs)
    {
        super(context, attrs);
        initPaints();
    }

    public GamepadJoystick(Context context, AttributeSet attrs, int defStyleAttr)
    {
        super(context, attrs, defStyleAttr);
        initPaints();
    }

    public GamepadJoystick(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes)
    {
        super(context, attrs, defStyleAttr, defStyleRes);
        initPaints();
    }

    private void initPaints()
    {
        mBaseFillPaint.setStyle(Paint.Style.FILL);
        mBaseFillPaint.setColor(COLOR_BASE_FILL);

        mBaseRingPaint.setStyle(Paint.Style.STROKE);
        mBaseRingPaint.setColor(COLOR_BASE_RING);

        mKnobFillPaint.setStyle(Paint.Style.FILL);
        mKnobFillPaint.setColor(COLOR_KNOB);

        mKnobStrokePaint.setStyle(Paint.Style.STROKE);
        mKnobStrokePaint.setColor(COLOR_KNOB_STROKE);
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight)
    {
        super.onSizeChanged(width, height, oldWidth, oldHeight);

        mCenterX = width / 2f;
        mCenterY = height / 2f;
        mBaseRadius = Math.min(width, height) / 2f * 0.98f;
        mKnobRadius = mBaseRadius * 0.38f;
        mTravelRadius = mBaseRadius - mKnobRadius;

        mBaseRingPaint.setStrokeWidth(Math.max(2f, mBaseRadius * 0.045f));
        mKnobStrokePaint.setStrokeWidth(Math.max(2f, mKnobRadius * 0.08f));
    }

    @Override
    protected void onDraw(Canvas canvas)
    {
        super.onDraw(canvas);

        // Lingkaran dasar + cincin (merah darah saat lari)
        canvas.drawCircle(mCenterX, mCenterY, mBaseRadius, mBaseFillPaint);
        mBaseRingPaint.setColor(mRunning ? COLOR_RUN : COLOR_BASE_RING);
        mBaseRingPaint.setStrokeWidth(mRunning
                ? Math.max(3f, mBaseRadius * 0.07f)
                : Math.max(2f, mBaseRadius * 0.045f));
        canvas.drawCircle(mCenterX, mCenterY, mBaseRadius - mBaseRingPaint.getStrokeWidth() / 2f, mBaseRingPaint);

        // Knob (merah darah saat lari, putih tulang saat jalan)
        float knobX = mCenterX + mKnobOffsetX;
        float knobY = mCenterY + mKnobOffsetY;
        mKnobFillPaint.setColor(mRunning ? COLOR_RUN : COLOR_KNOB);
        canvas.drawCircle(knobX, knobY, mKnobRadius, mKnobFillPaint);
        canvas.drawCircle(knobX, knobY, mKnobRadius - mKnobStrokePaint.getStrokeWidth() / 2f, mKnobStrokePaint);
    }

    private static int dirToKeyCode(Direction dir)
    {
        switch (dir)
        {
            case UP:    return KeyEvent.KEYCODE_DPAD_UP;
            case DOWN:  return KeyEvent.KEYCODE_DPAD_DOWN;
            case LEFT:  return KeyEvent.KEYCODE_DPAD_LEFT;
            case RIGHT: return KeyEvent.KEYCODE_DPAD_RIGHT;
            default:    return 0;
        }
    }

    private static boolean runNext(float mag, boolean running)
    {
        if (!running && mag >= RUN_ENTER) return true;
        if (running && mag < RUN_EXIT) return false;
        return running;
    }

    private void applyDirection(Direction dir, boolean run)
    {
        if (dir != mCurrentDir)
        {
            int oldKey = dirToKeyCode(mCurrentDir);
            if (oldKey != 0)
                mOnKeyUpListener.onKeyUp(oldKey);

            mCurrentDir = dir;

            int newKey = dirToKeyCode(mCurrentDir);
            if (newKey != 0)
                mOnKeyDownListener.onKeyDown(newKey);
        }

        if (run != mRunning)
        {
            mRunning = run;

            if (mRunning)
            {
                mOnKeyDownListener.onKeyDown(KeyEvent.KEYCODE_SHIFT_LEFT);
                vibrateShort();
            }
            else
            {
                mOnKeyUpListener.onKeyUp(KeyEvent.KEYCODE_SHIFT_LEFT);
            }
        }

        invalidate();
    }

    private void vibrateShort()
    {
        if (!mVibrateEnabled)
            return;

        try
        {
            Vibrator vibrator = (Vibrator) getContext().getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator == null || !vibrator.hasVibrator())
                return;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                vibrator.vibrate(VibrationEffect.createOneShot(15, VibrationEffect.DEFAULT_AMPLITUDE));
            else
                vibrator.vibrate(15);
        }
        catch (Exception ignored) { }
    }

    private void handleMove(float x, float y)
    {
        float dx = x - mCenterX;
        float dy = y - mCenterY;
        float len = (float) Math.hypot(dx, dy);

        if (len > mTravelRadius && len > 0)
        {
            dx = dx * mTravelRadius / len;
            dy = dy * mTravelRadius / len;
            len = mTravelRadius;
        }

        mKnobOffsetX = dx;
        mKnobOffsetY = dy;

        float mag = (mTravelRadius > 0) ? len / mTravelRadius : 0;

        if (mag < DEAD_ZONE)
        {
            applyDirection(Direction.UNKNOWN, false);
            return;
        }

        // Sumbu dominan, 4 arah (sama seperti analogDir Coffin)
        Direction dir = DirectionUtils.getDir(dx, dy, false);
        if (dir == Direction.UNKNOWN)
        {
            applyDirection(Direction.UNKNOWN, false);
            return;
        }

        applyDirection(dir, runNext(mag, mRunning));
    }

    private void releaseAll()
    {
        mActivePointerId = -1;
        mKnobOffsetX = 0;
        mKnobOffsetY = 0;
        applyDirection(Direction.UNKNOWN, false);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent evt)
    {
        switch (evt.getActionMasked())
        {
            case MotionEvent.ACTION_DOWN:
                if (mActivePointerId == -1)
                {
                    mActivePointerId = evt.getPointerId(0);
                    handleMove(evt.getX(), evt.getY());
                }
                break;

            case MotionEvent.ACTION_POINTER_DOWN:
                // Jari kedua diabaikan (jempol satunya ada di tombol A/B)
                break;

            case MotionEvent.ACTION_MOVE:
            {
                int idx = evt.findPointerIndex(mActivePointerId);
                if (idx >= 0)
                    handleMove(evt.getX(idx), evt.getY(idx));
                break;
            }

            case MotionEvent.ACTION_POINTER_UP:
            {
                int id = evt.getPointerId(evt.getActionIndex());
                if (id == mActivePointerId)
                    releaseAll();
                break;
            }

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                releaseAll();
                break;
        }

        return true;
    }
}
