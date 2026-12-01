package com.hatkid.mkxpz.gamepad;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import com.hatkid.mkxpz.Bs2Lang;
import com.hatkid.mkxpz.Bs2Style;
import com.hatkid.mkxpz.GameInstall;
import com.hatkid.mkxpz.R;

/**
 * Panel pengaturan gamepad BS2 — mengikuti mockup owner
 * (gaya hand-drawn: panel kertas perkamen, font Patrick Hand, tinta,
 * lavender, darah).
 *
 * Tab:
 *  - Kontrol: mode Joystick/D-Pad, ukuran tombol, transparansi,
 *    gerak diagonal, getar.
 *  - Bahasa: English / Bahasa Indonesia — baris bisa diketuk untuk
 *    BERGANTI bahasa (seperti Coffin). Beralih = repack Game.rgss3a
 *    di latar (GameInstall.applyPreferredLanguage); bahasa PANEL berubah
 *    langsung, bahasa GAME berlaku setelah game ditutup dan dibuka lagi
 *    (database + script sudah dimuat ke memori).
 *  - Game: tampilkan FPS + tutup game + catatan ganti file game.
 *
 * TIDAK ada tab Suara: engine tidak mengekspos API volume ke Java
 * (volume BGM/BGS/SE diatur dari menu Options dalam game).
 * TIDAK ada navigasi langsung "Ganti file game" dari dalam game: Ruby VM
 * tidak bisa re-init (MainActivity.onDestroy memanggil System.exit(0)),
 * jadi jalur aman = tutup game -> buka lagi aplikasi -> layar pasang file.
 */
public class GamepadSettings
{
    private static final String TAB_KONTROL = "kontrol";
    private static final String TAB_BAHASA = "bahasa";
    private static final String TAB_GAME = "game";

    public interface Listener
    {
        void onShowFpsChanged(boolean show);
        void onCloseGame();
    }

    private final Context mContext;
    private final GamepadConfig mConfig;
    private final Gamepad mGamepad;
    private final Listener mListener;
    private final float mDensity;

    private ViewGroup mParent;
    private FrameLayout mOverlay;
    private LinearLayout mPanel;
    private TextView mTabKontrol;
    private TextView mTabBahasa;
    private TextView mTabGame;
    private LinearLayout mViewKontrol;
    private LinearLayout mViewBahasa;
    private LinearLayout mViewGame;
    private Button mOptJoystick;
    private Button mOptDpad;
    private TextView mModeHint;
    private String mCurrentTab = TAB_KONTROL;

    // Bahasa
    private LinearLayout mLangEnRow;
    private LinearLayout mLangIdRow;
    private TextView mLangEnTag;
    private TextView mLangIdTag;
    private TextView mLangHint;
    private Button mLangRestartBtn;
    private boolean mSwitching = false;

    public GamepadSettings(Context context, GamepadConfig config, Gamepad gamepad, Listener listener)
    {
        mContext = context;
        mConfig = config;
        mGamepad = gamepad;
        mListener = listener;

        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        mDensity = metrics.density;
    }

    private int dp(float v)
    {
        return Math.round(v * mDensity);
    }

    private String L(String key, Object... args)
    {
        return Bs2Lang.get(mContext, key, args);
    }

    private TextView makeLabel(String text, int sizeSp, int color, boolean bold)
    {
        TextView t = new TextView(mContext);
        t.setText(text);
        t.setTypeface(Bs2Style.hand(mContext));
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        return t;
    }

    private TextView makeHint(String text)
    {
        TextView t = makeLabel(text, 13, Bs2Style.MUTED_DARK, false);
        t.setLineSpacing(0, 1.4f);
        return t;
    }

    private TextView makeSection(String text)
    {
        TextView t = makeLabel(text, 15, Bs2Style.MUTED_DARK, false);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(12);
        p.bottomMargin = dp(6);
        t.setLayoutParams(p);
        return t;
    }

    private LinearLayout makeRow()
    {
        LinearLayout row = new LinearLayout(mContext);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    /** Baris centang gambar tangan: kotak + ✕ darah bila aktif + label. */
    private interface CheckRowListener
    {
        void onToggle(boolean checked);
    }

    private LinearLayout makeCheckRow(String text, boolean checked, final CheckRowListener onToggle)
    {
        LinearLayout row = makeRow();
        row.setPadding(0, dp(6), 0, dp(6));
        final TextView box = new TextView(mContext);
        box.setBackground(Bs2Style.checkBox(mContext));
        box.setTextColor(Bs2Style.BLOOD);
        box.setTextSize(20);
        box.setGravity(Gravity.CENTER);
        box.setText(checked ? "\u2715" : "");
        LinearLayout.LayoutParams boxParams = new LinearLayout.LayoutParams(dp(28), dp(28));
        box.setLayoutParams(boxParams);
        row.addView(box);
        TextView label = makeLabel(text, 16, Bs2Style.INK, false);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelParams.leftMargin = dp(12);
        label.setLayoutParams(labelParams);
        row.addView(label);
        final boolean[] state = {checked};
        row.setOnClickListener(v -> {
            state[0] = !state[0];
            box.setText(state[0] ? "\u2715" : "");
            onToggle.onToggle(state[0]);
        });
        return row;
    }

    private void buildOverlay()
    {
        mOverlay = new FrameLayout(mContext);
        mOverlay.setBackgroundColor(Color.argb(0x80, 0x00, 0x00, 0x00));
        mOverlay.setClickable(true);
        mOverlay.setVisibility(View.GONE);
        // Tap di luar panel = tutup
        mOverlay.setOnClickListener(v -> hide());

        // Panel kertas (mockup): perkamen, garis tinta, sudut goyang, miring -0.4 derajat
        mPanel = new LinearLayout(mContext);
        mPanel.setOrientation(LinearLayout.VERTICAL);
        mPanel.setBackground(Bs2Style.paperPanel(mContext));
        mPanel.setClickable(true); // jangan teruskan sentuhan ke overlay
        mPanel.setPadding(dp(20), dp(12), dp(20), dp(14));
        mPanel.setElevation(dp(8));
        Bs2Style.tilt(mPanel, -0.4f);

        DisplayMetrics metrics = mContext.getResources().getDisplayMetrics();
        int panelWidth = (int) (metrics.widthPixels * 0.86f);
        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(
                panelWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
        panelParams.gravity = Gravity.CENTER;
        mPanel.setLayoutParams(panelParams);

        // Header: judul + tutup (✕)
        LinearLayout header = makeRow();
        TextView title = new TextView(mContext);
        title.setText(L("settings_title"));
        title.setTypeface(Bs2Style.handSc(mContext));
        title.setTextSize(28);
        title.setTextColor(Bs2Style.INK);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        title.setLayoutParams(titleParams);
        header.addView(title);
        TextView close = new TextView(mContext);
        close.setText("\u2715");
        close.setTextSize(26);
        close.setTextColor(Bs2Style.INK);
        close.setPadding(dp(8), 0, dp(4), 0);
        close.setOnClickListener(v -> hide());
        header.addView(close);
        mPanel.addView(header);

        // Badan: tab (kiri) + garis putus (tengah) + panel konten (kanan)
        LinearLayout body = new LinearLayout(mContext);
        body.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bodyParams.topMargin = dp(8);
        body.setLayoutParams(bodyParams);
        mPanel.addView(body);

        LinearLayout tabs = new LinearLayout(mContext);
        tabs.setOrientation(LinearLayout.VERTICAL);
        tabs.setPadding(0, dp(6), 0, 0);
        body.addView(tabs);
        mTabKontrol = makeTab(L("tab_controls"), TAB_KONTROL, tabs);
        mTabBahasa = makeTab(L("tab_language"), TAB_BAHASA, tabs);
        mTabGame = makeTab(L("tab_game"), TAB_GAME, tabs);

        View divider = new View(mContext);
        divider.setBackground(Bs2Style.dashedLine(Bs2Style.DIVIDER, true));
        LinearLayout.LayoutParams divParams = new LinearLayout.LayoutParams(
                dp(3), ViewGroup.LayoutParams.MATCH_PARENT);
        divParams.leftMargin = dp(12);
        divParams.rightMargin = dp(12);
        body.addView(divider, divParams);

        ScrollView scroll = new ScrollView(mContext);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        scroll.setLayoutParams(scrollParams);
        scroll.setMinimumHeight(dp(120));
        body.addView(scroll);

        LinearLayout content = new LinearLayout(mContext);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);

        mViewKontrol = buildKontrolView();
        mViewBahasa = buildBahasaView();
        mViewGame = buildGameView();
        content.addView(mViewKontrol);
        content.addView(mViewBahasa);
        content.addView(mViewGame);

        // Baris versi (mockup: kanan bawah panel)
        TextView ver = makeHint(L("game_version"));
        ver.setTextSize(11);
        ver.setGravity(Gravity.END);
        LinearLayout.LayoutParams verParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        verParams.topMargin = dp(10);
        ver.setLayoutParams(verParams);
        mPanel.addView(ver);

        mOverlay.addView(mPanel);
        showTab(mCurrentTab);
    }

    /**
     * Satu tab vertikal (teks saja). Garis bawah merah tab aktif digambar
     * sebagai BACKGROUND teks (Bs2Style.tabUnderline) — BUKAN View
     * MATCH_PARENT terpisah. View garis MATCH_PARENT di dalam LinearLayout
     * WRAP_CONTENT menggelembungkan kolom tab sampai selebar panel dan
     * mendesak ScrollView konten ke lebar 0 (isi panel hilang — bug build #9).
     */
    private TextView makeTab(String text, final String tab, LinearLayout parent)
    {
        TextView tv = new TextView(mContext);
        tv.setText(text);
        tv.setTypeface(Bs2Style.hand(mContext));
        tv.setTextSize(20);
        // padding bawah memberi ruang untuk garis bawah (background)
        tv.setPadding(dp(4), 0, dp(4), dp(8));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(8);
        params.bottomMargin = dp(8);
        tv.setLayoutParams(params);
        tv.setOnClickListener(v -> showTab(tab));
        parent.addView(tv);
        return tv;
    }

    private LinearLayout buildKontrolView()
    {
        LinearLayout v = new LinearLayout(mContext);
        v.setOrientation(LinearLayout.VERTICAL);

        v.addView(makeSection(L("controls_movement")));

        LinearLayout modeRow = makeRow();
        mOptJoystick = new Button(mContext);
        mOptJoystick.setText("Joystick");
        mOptJoystick.setTypeface(Bs2Style.hand(mContext));
        mOptJoystick.setTextSize(18);
        mOptJoystick.setTextColor(Bs2Style.INK);
        mOptJoystick.setAllCaps(false);
        mOptDpad = new Button(mContext);
        mOptDpad.setText("D-Pad");
        mOptDpad.setTypeface(Bs2Style.hand(mContext));
        mOptDpad.setTextSize(18);
        mOptDpad.setTextColor(Bs2Style.INK);
        mOptDpad.setAllCaps(false);
        LinearLayout.LayoutParams optParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        optParams.setMargins(dp(4), 0, dp(4), 0);
        mOptJoystick.setLayoutParams(optParams);
        mOptDpad.setLayoutParams(optParams);
        mOptJoystick.setOnClickListener(v2 -> setMode(GamepadConfig.MODE_JOYSTICK));
        mOptDpad.setOnClickListener(v2 -> setMode(GamepadConfig.MODE_DPAD));
        modeRow.addView(mOptJoystick);
        modeRow.addView(mOptDpad);
        v.addView(modeRow);
        updateModeButtons();

        mModeHint = makeHint("");
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = dp(6);
        mModeHint.setLayoutParams(hintParams);
        v.addView(mModeHint);
        updateModeHint();

        v.addView(makeSection(L("controls_size")));
        LinearLayout sizeRow = makeRow();
        SeekBar sizeBar = new SeekBar(mContext);
        sizeBar.setMax(100); // 50..150 (mockup)
        sizeBar.setProgress(mConfig.scale - 50);
        sizeBar.setProgressDrawable(mContext.getResources().getDrawable(R.drawable.bs2_slider_track));
        sizeBar.setThumb(mContext.getResources().getDrawable(R.drawable.bs2_slider_thumb));
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        sizeBar.setLayoutParams(barParams);
        TextView sizeVal = makeLabel(mConfig.scale + "%", 16, Bs2Style.INK, false);
        sizeVal.setMinWidth(dp(52));
        sizeVal.setGravity(Gravity.END);
        sizeRow.addView(sizeBar);
        sizeRow.addView(sizeVal);
        v.addView(sizeRow);
        sizeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener()
        {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser)
            {
                sizeVal.setText((progress + 50) + "%");
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) { }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar)
            {
                mConfig.scale = seekBar.getProgress() + 50;
                mConfig.save(mContext);
                mGamepad.rebuild();
            }
        });

        v.addView(makeSection(L("controls_opacity")));
        LinearLayout opRow = makeRow();
        SeekBar opBar = new SeekBar(mContext);
        opBar.setMax(90); // 10..100
        opBar.setProgress(mConfig.opacity - 10);
        opBar.setProgressDrawable(mContext.getResources().getDrawable(R.drawable.bs2_slider_track));
        opBar.setThumb(mContext.getResources().getDrawable(R.drawable.bs2_slider_thumb));
        opBar.setLayoutParams(barParams);
        TextView opVal = makeLabel(mConfig.opacity + "%", 16, Bs2Style.INK, false);
        opVal.setMinWidth(dp(52));
        opVal.setGravity(Gravity.END);
        opRow.addView(opBar);
        opRow.addView(opVal);
        v.addView(opRow);
        opBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener()
        {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser)
            {
                int op = progress + 10;
                opVal.setText(op + "%");
                mConfig.opacity = op;
                mGamepad.applySettings();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) { }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar)
            {
                mConfig.save(mContext);
            }
        });

        // Opsi dari panel v1 (dipertahankan, gaya centang mockup)
        v.addView(makeCheckRow(L("controls_diagonal"), mConfig.diagonalMovement, isChecked -> {
            mConfig.diagonalMovement = isChecked;
            mConfig.save(mContext);
            mGamepad.applySettings();
        }));
        v.addView(makeCheckRow(L("controls_vibrate"), mConfig.vibrate, isChecked -> {
            mConfig.vibrate = isChecked;
            mConfig.save(mContext);
            mGamepad.applySettings();
        }));

        return v;
    }

    private LinearLayout buildBahasaView()
    {
        LinearLayout v = new LinearLayout(mContext);
        v.setOrientation(LinearLayout.VERTICAL);

        v.addView(makeSection(L("lang_title")));

        // Baris bahasa bisa diketuk untuk berganti (seperti Coffin).
        // Status "dipakai" mengikuti bahasa yang TERPASANG (marker),
        // bukan sekadar preferensi — repack harus selesai dulu.
        mLangEnRow = makeLangRow("English", Bs2Lang.LANG_EN, v);
        mLangIdRow = makeLangRow("Bahasa Indonesia", Bs2Lang.LANG_ID, v);

        mLangHint = makeHint("");
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = dp(10);
        mLangHint.setLayoutParams(hintParams);
        v.addView(mLangHint);

        mLangRestartBtn = new Button(mContext);
        mLangRestartBtn.setText(L("lang_restart_btn"));
        mLangRestartBtn.setTypeface(Bs2Style.hand(mContext));
        mLangRestartBtn.setTextSize(18);
        mLangRestartBtn.setTextColor(Bs2Style.TITLE_CREAM);
        mLangRestartBtn.setBackground(Bs2Style.bloodButton(mContext));
        mLangRestartBtn.setAllCaps(false);
        mLangRestartBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnParams.topMargin = dp(12);
        mLangRestartBtn.setLayoutParams(btnParams);
        mLangRestartBtn.setOnClickListener(v2 -> {
            if (mListener != null)
                mListener.onCloseGame();
        });
        v.addView(mLangRestartBtn);

        refreshBahasaView();
        return v;
    }

    private LinearLayout makeLangRow(String name, final String lang, LinearLayout parent)
    {
        LinearLayout row = makeRow();
        row.setPadding(0, dp(8), 0, dp(8));
        TextView nameView = makeLabel(name, 18, Bs2Style.INK, false);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nameView.setLayoutParams(nameParams);
        row.addView(nameView);
        TextView tag = makeLabel("", 13, Bs2Style.MUTED_DARK, false);
        row.addView(tag);
        row.setOnClickListener(v -> switchLanguage(lang));
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(2);
        row.setLayoutParams(rowParams);
        parent.addView(row);
        if (Bs2Lang.LANG_EN.equals(lang)) {
            mLangEnTag = tag;
        } else {
            mLangIdTag = tag;
        }
        return row;
    }

    /** Perbarui baris bahasa + petunjuk sesuai bahasa yang terpasang. */
    private void refreshBahasaView()
    {
        if (mLangEnTag == null || mLangIdTag == null || mLangHint == null)
            return;
        String installed;
        String trVer = null;
        try {
            installed = GameInstall.getInstalledLanguage(mContext);
            trVer = GameInstall.getInstalledTranslationVersion(mContext);
        } catch (Exception e) {
            installed = Bs2Lang.LANG_EN;
        }
        boolean enActive = Bs2Lang.LANG_EN.equals(installed);
        mLangEnTag.setText(enActive ? L("lang_in_use") : L("lang_not_in_use"));
        mLangEnTag.setTextColor(enActive ? Bs2Style.OK_GREEN : Bs2Style.MUTED_DARK);
        String idTag = enActive ? L("lang_not_in_use")
                : L("lang_in_use") + (trVer != null ? " (v" + trVer + ")" : "");
        mLangIdTag.setText(idTag);
        mLangIdTag.setTextColor(enActive ? Bs2Style.MUTED_DARK : Bs2Style.OK_GREEN);
        // Redupkan baris yang tidak dipakai (mockup: bahasa nonaktif abu-abu)
        mLangEnRow.setAlpha(enActive ? 1f : 0.75f);
        mLangIdRow.setAlpha(enActive ? 0.75f : 1f);
        if (!mSwitching) {
            String base = enActive ? L("lang_hint_en") : L("lang_hint_id");
            mLangHint.setText(base + "\n" + L("lang_tap_to_switch") + ".");
        }
    }

    /** Berganti bahasa: simpan preferensi, repack arsip di latar, lalu render ulang panel. */
    private void switchLanguage(final String target)
    {
        if (mSwitching)
            return;
        String installed;
        try {
            installed = GameInstall.getInstalledLanguage(mContext);
        } catch (Exception e) {
            installed = Bs2Lang.LANG_EN;
        }
        if (target.equals(installed))
            return; // sudah dipakai
        mSwitching = true;
        mLangHint.setText(L("lang_switching"));
        mLangRestartBtn.setVisibility(View.GONE);
        Bs2Lang.setLanguage(mContext, target);
        final String previous = installed;
        new Thread(() -> GameInstall.applyPreferredLanguage(mContext,
                new GameInstall.TranslationProgressListener()
                {
                    @Override
                    public void onProgress(long done, long total, String phase)
                    {
                        // Petunjuk tetap "Mengganti bahasa…" selama repack
                    }

                    @Override
                    public void onFinished(boolean ok, String message)
                    {
                        // Kembali ke UI thread lewat post (panel ada di hierarki View)
                        if (mOverlay != null) {
                            mOverlay.post(() -> {
                                mSwitching = false;
                                if (ok) {
                                    // Render ulang seluruh panel dalam bahasa baru
                                    rebuildOverlay();
                                    // Tampilkan pesan mulai ulang di tab Bahasa
                                    if (mLangHint != null) {
                                        mLangHint.setText(L("lang_switched_restart",
                                                Bs2Lang.displayName(target)));
                                    }
                                    if (mLangRestartBtn != null) {
                                        mLangRestartBtn.setVisibility(View.VISIBLE);
                                    }
                                    showTab(TAB_BAHASA);
                                } else {
                                    // Gagal: kembalikan preferensi ke bahasa terpasang
                                    Bs2Lang.setLanguage(mContext, previous);
                                    if (mLangHint != null) {
                                        mLangHint.setText(L("lang_switch_fail", message));
                                    }
                                    refreshBahasaView();
                                }
                            });
                        } else {
                            mSwitching = false;
                            if (!ok) {
                                Bs2Lang.setLanguage(mContext, previous);
                            }
                        }
                    }
                })).start();
    }

    /** Bangun ulang overlay agar seluruh label panel memakai bahasa yang dipilih. */
    private void rebuildOverlay()
    {
        if (mParent == null || mOverlay == null)
            return;
        boolean wasVisible = isVisible();
        mParent.removeView(mOverlay);
        mOverlay = null;
        mPanel = null;
        buildOverlay();
        if (mOverlay.getParent() == null) {
            mParent.addView(mOverlay);
        }
        if (wasVisible) {
            show();
        }
    }

    private LinearLayout buildGameView()
    {
        LinearLayout v = new LinearLayout(mContext);
        v.setOrientation(LinearLayout.VERTICAL);

        v.addView(makeSection(L("tab_game")));

        v.addView(makeCheckRow(L("game_show_fps"), mConfig.showFps, isChecked -> {
            mConfig.showFps = isChecked;
            mConfig.save(mContext);
            if (mListener != null)
                mListener.onShowFpsChanged(isChecked);
        }));

        Button closeGame = new Button(mContext);
        closeGame.setText(L("game_close"));
        closeGame.setTypeface(Bs2Style.hand(mContext));
        closeGame.setTextSize(18);
        closeGame.setTextColor(Bs2Style.TITLE_CREAM);
        closeGame.setBackground(Bs2Style.bloodButton(mContext));
        closeGame.setAllCaps(false);
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnParams.topMargin = dp(10);
        closeGame.setLayoutParams(btnParams);
        closeGame.setOnClickListener(v2 -> {
            if (mListener != null)
                mListener.onCloseGame();
        });
        v.addView(closeGame);

        TextView hint = makeHint(L("game_close_hint"));
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = dp(10);
        hint.setLayoutParams(hintParams);
        v.addView(hint);

        return v;
    }

    private void updateModeButtons()
    {
        if (mOptJoystick == null || mOptDpad == null)
            return;

        boolean joy = GamepadConfig.MODE_JOYSTICK.equals(mConfig.mode);
        mOptJoystick.setBackground(Bs2Style.segButton(mContext, joy));
        mOptDpad.setBackground(Bs2Style.segButton(mContext, !joy));
        updateModeHint();
    }

    private void updateModeHint()
    {
        if (mModeHint == null)
            return;
        boolean joy = GamepadConfig.MODE_JOYSTICK.equals(mConfig.mode);
        mModeHint.setText(joy ? L("hint_joystick") : L("hint_dpad"));
    }

    private void setMode(String mode)
    {
        mConfig.mode = mode;
        mConfig.save(mContext);
        updateModeButtons();
        mGamepad.applySettings();
    }

    private void showTab(String tab)
    {
        mCurrentTab = tab;
        if (mTabKontrol == null)
            return;

        mTabKontrol.setTextColor(TAB_KONTROL.equals(tab) ? Bs2Style.INK : Bs2Style.MUTED_DARK);
        mTabBahasa.setTextColor(TAB_BAHASA.equals(tab) ? Bs2Style.INK : Bs2Style.MUTED_DARK);
        mTabGame.setTextColor(TAB_GAME.equals(tab) ? Bs2Style.INK : Bs2Style.MUTED_DARK);
        // Garis bawah merah = background teks tab aktif (selebar teks, bukan selebar panel)
        mTabKontrol.setBackground(TAB_KONTROL.equals(tab) ? Bs2Style.tabUnderline(mContext) : null);
        mTabBahasa.setBackground(TAB_BAHASA.equals(tab) ? Bs2Style.tabUnderline(mContext) : null);
        mTabGame.setBackground(TAB_GAME.equals(tab) ? Bs2Style.tabUnderline(mContext) : null);

        mViewKontrol.setVisibility(TAB_KONTROL.equals(tab) ? View.VISIBLE : View.GONE);
        mViewBahasa.setVisibility(TAB_BAHASA.equals(tab) ? View.VISIBLE : View.GONE);
        mViewGame.setVisibility(TAB_GAME.equals(tab) ? View.VISIBLE : View.GONE);
    }

    public void attachTo(ViewGroup parent)
    {
        mParent = parent;
        if (mOverlay == null)
            buildOverlay();

        if (mOverlay.getParent() == null)
            parent.addView(mOverlay);
    }

    public boolean isVisible()
    {
        return mOverlay != null && mOverlay.getVisibility() == View.VISIBLE;
    }

    public void show()
    {
        if (mOverlay != null)
            mOverlay.setVisibility(View.VISIBLE);
    }

    public void hide()
    {
        if (mOverlay != null)
            mOverlay.setVisibility(View.GONE);
    }

    public void toggle()
    {
        if (isVisible())
            hide();
        else
            show();
    }
}
