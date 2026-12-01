package com.hatkid.mkxpz;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PathEffect;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;

/**
 * Sistem desain UI Black Souls II — gaya hand-drawn dari mockup owner
 * (Black_Souls_II___Mockup_UI_0_6kg8.html): font Patrick Hand / Patrick Hand SC,
 * kertas perkamen, tinta, lavender, darah, dan jamur. Dipakai launcher
 * (GameInstallerActivity) dan panel Pengaturan (GamepadSettings).
 *
 * Font Patrick Hand (OFL) dibundel sebagai aset APK di assets/fonts/.
 * Sudut "goyang" (irregular border-radius) + rotasi kecil memberi kesan
 * gambar tangan; filter turbulence SVG dari mockup tidak bisa direplikasi
 * di Android dan sengaja tidak ditiru.
 */
public final class Bs2Style {
    private Bs2Style() {
    }

    // --- Warna (dari :root mockup) ---
    public static final int INK = 0xFF21170F;          // tinta
    public static final int PAPER = 0xFFE8E0C8;        // kertas
    public static final int PAPER2 = 0xFFD6CDB0;       // kertas gelap (batang jamur)
    public static final int LAVENDER = 0xFFB7C1EC;     // catatan tempel + seg aktif
    public static final int CREAM = 0xFFEFE3A2;        // selotip + bintik jamur
    public static final int MOSS = 0xFF6F9A52;         // hijau lumut
    public static final int BLOOD = 0xFFA3161C;        // merah darah
    public static final int BLOOD_DARK = 0xFF7E1015;   // darah (ditekan)
    public static final int BG = 0xFF2B2622;           // latar gelap
    public static final int BG_DARK = 0xFF1A1613;      // latar halaman
    public static final int MUTED = 0xFFA39A86;        // abu-abu hangat
    public static final int MUTED_DARK = 0xFF6B604E;   // cokelat redup (tab nonaktif)
    public static final int FOOT = 0xFF7D7463;         // teks kaki
    public static final int TITLE_CREAM = 0xFFF6F2E6;  // judul
    public static final int LINK = 0xFFCFC6AE;         // tautan ZIP
    public static final int LINK_LINE = 0xFF6F6556;    // garis bawah tautan
    public static final int OK_GREEN = 0xFF3F6A2B;     // "dipakai"
    public static final int MUSHROOM_CAP = 0xFFC9A24A; // tudung jamur
    public static final int DIVIDER = 0x5933170F;      // garis putus panel (tinta 35%)

    // --- Font (cache per proses; fallback ke default bila aset hilang) ---
    private static Typeface sHand;
    private static Typeface sHandSc;

    /** Patrick Hand (tulisan tangan biasa). */
    public static Typeface hand(Context ctx) {
        if (sHand == null) {
            try {
                sHand = Typeface.createFromAsset(ctx.getAssets(),
                        "fonts/PatrickHand-Regular.ttf");
            } catch (Exception e) {
                sHand = Typeface.DEFAULT;
            }
        }
        return sHand;
    }

    /** Patrick Hand SC (tulisan tangan kapital kecil — judul). */
    public static Typeface handSc(Context ctx) {
        if (sHandSc == null) {
            try {
                sHandSc = Typeface.createFromAsset(ctx.getAssets(),
                        "fonts/PatrickHandSC-Regular.ttf");
            } catch (Exception e) {
                sHandSc = Typeface.DEFAULT_BOLD;
            }
        }
        return sHandSc;
    }

    public static int dp(Context ctx, float v) {
        return (int) (v * ctx.getResources().getDisplayMetrics().density + 0.5f);
    }

    // --- Latar ---

    /** Latar gelap launcher: #2b2622 + gradien radial (lumut/lavender/darah) + garis arsir. */
    public static Drawable backdrop() {
        return new BackdropDrawable();
    }

    /** Panel kertas: isi perkamen, garis tinta 3dp, sudut goyang. */
    public static GradientDrawable paperPanel(Context ctx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(PAPER);
        d.setStroke(dp(ctx, 3), INK);
        // sudut goyang mockup: 1cqw .5cqw 1.2cqw .6cqw (kiri-atas, kanan-atas, kanan-bawah, kiri-bawah)
        float tl = dp(ctx, 10), tr = dp(ctx, 5), br = dp(ctx, 12), bl = dp(ctx, 6);
        d.setCornerRadii(new float[]{tl, tl, tr, tr, br, br, bl, bl});
        return d;
    }

    /** Tombol darah (Main / Tutup game): isi darah, garis tinta, sudut goyang, keadaan ditekan lebih gelap. */
    public static StateListDrawable bloodButton(Context ctx) {
        GradientDrawable normal = bloodShape(ctx, false);
        GradientDrawable pressed = bloodShape(ctx, true);
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_pressed}, pressed);
        d.addState(new int[]{}, normal);
        return d;
    }

    private static GradientDrawable bloodShape(Context ctx, boolean pressed) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(pressed ? BLOOD_DARK : BLOOD);
        d.setStroke(dp(ctx, 3), INK);
        // sudut goyang mockup tombol: .8cqw 2cqw .6cqw 1.6cqw
        float tl = dp(ctx, 8), tr = dp(ctx, 20), br = dp(ctx, 6), bl = dp(ctx, 16);
        d.setCornerRadii(new float[]{tl, tl, tr, tr, br, br, bl, bl});
        return d;
    }

    /** Tombol segmen (Joystick / D-Pad): aktif = lavender, nonaktif = transparan. */
    public static GradientDrawable segButton(Context ctx, boolean on) {
        GradientDrawable d = new GradientDrawable();
        if (on) {
            d.setColor(LAVENDER);
        }
        d.setStroke(dp(ctx, 3), INK);
        // sudut goyang mockup segmen: .8cqw 1.4cqw .7cqw 1.2cqw
        float tl = dp(ctx, 8), tr = dp(ctx, 14), br = dp(ctx, 7), bl = dp(ctx, 12);
        d.setCornerRadii(new float[]{tl, tl, tr, tr, br, br, bl, bl});
        return d;
    }

    /** Catatan tempel lavender (status terjemahan di launcher). */
    public static GradientDrawable noteBg(Context ctx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(LAVENDER);
        float r = dp(ctx, 4);
        d.setCornerRadii(new float[]{r, r, r, r, r, r, r, r});
        return d;
    }

    /** Kotak centang gambar tangan: garis tinta, sudut goyang. */
    public static GradientDrawable checkBox(Context ctx) {
        GradientDrawable d = new GradientDrawable();
        d.setStroke(dp(ctx, 3), INK);
        float tl = dp(ctx, 5), tr = dp(ctx, 9), br = dp(ctx, 5), bl = dp(ctx, 8);
        d.setCornerRadii(new float[]{tl, tl, tr, tr, br, br, bl, bl});
        return d;
    }

    /** Garis putus-putus (pembatas vertikal panel / garis bawah tautan ZIP). */
    public static Drawable dashedLine(int color, boolean vertical) {
        return new DashedLineDrawable(color, vertical);
    }

    /**
     * Garis bawah merah tab aktif (mockup: batang darah miring di bawah teks tab).
     * Dipakai sebagai BACKGROUND TextView — lebarnya mengikuti teks, jadi tidak
     * mengubah layout (tidak seperti View MATCH_PARENT di dalam LinearLayout
     * WRAP_CONTENT, yang menggelembungkan kolom tab sampai menutupi konten).
     */
    public static Drawable tabUnderline(Context ctx) {
        return new UnderlineDrawable(BLOOD, false, dp(ctx, 4), -1.5f);
    }

    /**
     * Garis bawah putus-putus (tautan ZIP / Ekstrak save di launcher).
     * Dipakai sebagai BACKGROUND TextView — lebarnya mengikuti teks.
     */
    public static Drawable dashedUnderline(Context ctx, int color) {
        return new UnderlineDrawable(color, true, 3f, 0f);
    }

    /** Latar gelap launcher — digambar di Canvas (gradien + arsir diagonal). */
    private static final class BackdropDrawable extends Drawable {
        private final Paint mPaint = new Paint();

        @Override
        public void draw(Canvas canvas) {
            android.graphics.Rect b = getBounds();
            int w = b.width();
            int h = b.height();
            if (w <= 0 || h <= 0) {
                return;
            }
            // dasar
            mPaint.setShader(null);
            mPaint.setColor(BG);
            canvas.drawRect(b, mPaint);
            // gradien radial: lumut kiri-bawah, lavender kanan-atas, darah kanan-bawah
            drawRadial(canvas, w * 0.08f, h * 1.0f, Math.max(w, h) * 0.6f,
                    0x59569A52, 0x00000000); // lumut 35%
            drawRadial(canvas, w * 0.96f, 0, Math.max(w, h) * 0.6f,
                    0x38B7C1EC, 0x00000000); // lavender 22%
            drawRadial(canvas, w * 0.85f, h * 0.95f, Math.max(w, h) * 0.45f,
                    0x59A3161C, 0x00000000); // darah 35%
            // arsir diagonal (seperti repeating-linear-gradient mockup)
            mPaint.setShader(null);
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(1f);
            drawHatch(canvas, w, h, 62f, 0x09E8E0C8, 14f);  // garis kertas 3.5%
            drawHatch(canvas, w, h, -28f, 0x24000000, 26f); // garis hitam 14%
        }

        private void drawRadial(Canvas canvas, float cx, float cy, float r,
                                int centerColor, int edgeColor) {
            mPaint.setShader(new RadialGradient(cx, cy, r,
                    new int[]{centerColor, edgeColor}, null, Shader.TileMode.CLAMP));
            canvas.drawRect(getBounds(), mPaint);
            mPaint.setShader(null);
        }

        private void drawHatch(Canvas canvas, int w, int h, float degrees, int color, float spacing) {
            canvas.save();
            canvas.translate(w / 2f, h / 2f);
            canvas.rotate(degrees);
            float diag = (float) Math.hypot(w, h);
            mPaint.setColor(color);
            for (float x = -diag; x <= diag; x += spacing) {
                canvas.drawLine(x, -diag, x, diag, mPaint);
            }
            canvas.restore();
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.OPAQUE;
        }
    }

    /** Garis putus-putus tunggal (horizontal atau vertikal). */
    private static final class DashedLineDrawable extends Drawable {
        private final Paint mPaint;
        private final boolean mVertical;

        DashedLineDrawable(int color, boolean vertical) {
            mVertical = vertical;
            mPaint = new Paint();
            mPaint.setColor(color);
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(3f);
            mPaint.setAntiAlias(true);
            PathEffect effect = new DashPathEffect(new float[]{10f, 8f}, 0f);
            mPaint.setPathEffect(effect);
        }

        @Override
        public void draw(Canvas canvas) {
            android.graphics.Rect b = getBounds();
            if (mVertical) {
                float x = b.centerX();
                canvas.drawLine(x, b.top, x, b.bottom, mPaint);
            } else {
                float y = b.centerY();
                canvas.drawLine(b.left, y, b.right, y, mPaint);
            }
        }

        @Override
        public void setAlpha(int alpha) {
            mPaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            mPaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** Garis bawah yang digambar di bawah teks (dipakai sebagai background TextView). */
    private static final class UnderlineDrawable extends Drawable {
        private final Paint mPaint;
        private final boolean mDashed;
        private final float mHeight; // tinggi batang (px); untuk garis putus = lebar stroke
        private final float mRotation;

        UnderlineDrawable(int color, boolean dashed, float heightPx, float rotation) {
            mDashed = dashed;
            mRotation = rotation;
            mPaint = new Paint();
            mPaint.setColor(color);
            mPaint.setAntiAlias(true);
            if (dashed) {
                mPaint.setStyle(Paint.Style.STROKE);
                mPaint.setStrokeWidth(heightPx);
                mPaint.setPathEffect(new DashPathEffect(new float[]{10f, 8f}, 0f));
            } else {
                mPaint.setStyle(Paint.Style.FILL);
            }
            mHeight = heightPx;
        }

        @Override
        public void draw(Canvas canvas) {
            android.graphics.Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) {
                return;
            }
            canvas.save();
            float cy = b.bottom - mHeight / 2f;
            if (mRotation != 0) {
                canvas.rotate(mRotation, b.centerX(), cy);
            }
            if (mDashed) {
                float y = b.bottom - 2f;
                canvas.drawLine(b.left, y, b.right, y, mPaint);
            } else {
                canvas.drawRect(b.left, b.bottom - mHeight, b.right, b.bottom, mPaint);
            }
            canvas.restore();
        }

        @Override
        public void setAlpha(int alpha) {
            mPaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            mPaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** Putar View sedikit (kesan gambar tangan). */
    public static void tilt(View v, float degrees) {
        v.setRotation(degrees);
    }
}
