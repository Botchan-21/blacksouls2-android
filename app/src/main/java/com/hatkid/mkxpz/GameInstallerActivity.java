package com.hatkid.mkxpz;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.util.TypedValue;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Activity peluncur (launcher) ala Coffin: pasang APK, pilih file ZIP game,
 * lalu main. Game diekstrak ke penyimpanan privat aplikasi
 * (getFilesDir()/game) lewat Storage Access Framework — tidak butuh
 * All Files Access dan tidak butuh menyalin file manual di Android 14.
 *
 * Tampilan mengikuti mockup owner (gaya hand-drawn: font Patrick Hand,
 * judul + tetesan darah, catatan tempel lavender, jamur, tombol darah):
 * latar gelap bergradasi, judul besar, tombol Main merah darah, tautan
 * ZIP + Ekstrak save bergaris putus-putus.
 *
 * Bahasa UI (launcher + panel Pengaturan) mengikuti bahasa yang dipilih
 * (Bs2Lang): Indonesia / Inggris. Bahasa GAME mengikuti pilihan lewat
 * repack Game.rgss3a (GameInstall.applyPreferredLanguage) — diterapkan
 * otomatis saat Main ditekan, berlaku saat game dibuka lagi.
 *
 * Alur: bila game belum terpasang, user menekan "Pasang file game (ZIP)"
 * dan memilih ZIP lewat pemilih file sistem. Setelah ekstraksi selesai,
 * game langsung dijalankan. Bila game sudah terpasang, tampil menu
 * "Main" + "Pasang file game (ZIP)" (untuk ganti file game; save tetap
 * aman karena dipertahankan GameInstall) + "Ekstrak save" (export
 * Save*.rvdata2 + Config.rvdata2 ke ZIP lewat SAF).
 */
public class GameInstallerActivity extends Activity {
    private static final int REQUEST_PICK_ZIP = 120;
    private static final int REQUEST_EXPORT_SAVE = 121;

    private TextView tvStatus;
    private FrameLayout noteWrap;
    private TextView tvTranslation;
    private TextView tvProgress;
    private ProgressBar progressBar;
    private Button btnPlay;
    private TextView linkInstall;
    private TextView linkExportSave;

    private boolean mExtracting = false;
    private boolean mApplyingTranslation = false;
    private boolean mExportingSave = false;
    private long mLastProgressUpdateMs = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout root = new FrameLayout(this);
        root.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Latar gelap bergradasi + arsir (mockup)
        View bg = new View(this);
        bg.setBackground(Bs2Style.backdrop());
        root.addView(bg, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Kolom tengah: judul, subjudul, status, catatan, progres, Main, tautan
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams colParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        colParams.gravity = Gravity.CENTER;
        int pad = dp(20);
        col.setPadding(pad, dp(12), pad, dp(12));
        root.addView(col, colParams);

        // Judul: BLACK SOULS (Hand SC) + II (serif), + tetesan darah selebar judul.
        // Dipakai RelativeLayout: tetesan (ImageView MATCH_PARENT) di dalam
        // LinearLayout WRAP_CONTENT akan menggelembungkan wadahnya selebar layar
        // (bug yang sama dengan garis bawah tab di panel build #9) — dengan
        // ALIGN_LEFT/RIGHT ke titleRow, tetesan tepat selebar judul.
        RelativeLayout titleWrap = new RelativeLayout(this);
        LinearLayout.LayoutParams titleWrapParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleWrap.setLayoutParams(titleWrapParams);
        col.addView(titleWrap);
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER);
        int titleRowId = View.generateViewId();
        titleRow.setId(titleRowId);
        RelativeLayout.LayoutParams titleRowParams = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleRowParams.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        titleRowParams.addRule(RelativeLayout.CENTER_HORIZONTAL);
        titleWrap.addView(titleRow, titleRowParams);
        TextView tvTitle = new TextView(this);
        tvTitle.setText("BLACK SOULS");
        tvTitle.setTypeface(Bs2Style.handSc(this));
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 60);
        tvTitle.setTextColor(Bs2Style.TITLE_CREAM);
        titleRow.addView(tvTitle);
        TextView tvTitle2 = new TextView(this);
        tvTitle2.setText("II");
        tvTitle2.setTypeface(Typeface.SERIF);
        tvTitle2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 60);
        tvTitle2.setTextColor(Bs2Style.TITLE_CREAM);
        LinearLayout.LayoutParams t2Params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        t2Params.leftMargin = dp(10);
        titleRow.addView(tvTitle2, t2Params);

        // Tetesan darah di bawah judul — selebar judul
        ImageView drip = new ImageView(this);
        drip.setImageResource(R.drawable.bs2_drip);
        drip.setScaleType(ImageView.ScaleType.FIT_XY);
        RelativeLayout.LayoutParams dripParams = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(18));
        dripParams.addRule(RelativeLayout.BELOW, titleRowId);
        dripParams.addRule(RelativeLayout.ALIGN_LEFT, titleRowId);
        dripParams.addRule(RelativeLayout.ALIGN_RIGHT, titleRowId);
        dripParams.topMargin = dp(-4);
        titleWrap.addView(drip, dripParams);

        TextView tvSub = new TextView(this);
        tvSub.setText(Bs2Lang.get(this, "app_subtitle"));
        tvSub.setTypeface(Bs2Style.hand(this));
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvSub.setTextColor(Bs2Style.MUTED);
        tvSub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subParams = wrapParams();
        subParams.topMargin = dp(10);
        col.addView(tvSub, subParams);

        tvStatus = new TextView(this);
        tvStatus.setTypeface(Bs2Style.hand(this));
        tvStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvStatus.setTextColor(Bs2Style.MUTED);
        tvStatus.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusParams = wrapParams();
        statusParams.topMargin = dp(8);
        col.addView(tvStatus, statusParams);

        // Catatan tempel lavender (status bahasa) + 2 selotip
        noteWrap = new FrameLayout(this);
        LinearLayout.LayoutParams noteWrapParams = wrapParams();
        noteWrapParams.topMargin = dp(14);
        col.addView(noteWrap, noteWrapParams);
        tvTranslation = new TextView(this);
        tvTranslation.setTypeface(Bs2Style.hand(this));
        tvTranslation.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        tvTranslation.setTextColor(Bs2Style.INK);
        tvTranslation.setGravity(Gravity.CENTER);
        tvTranslation.setBackground(Bs2Style.noteBg(this));
        tvTranslation.setPadding(dp(24), dp(8), dp(24), dp(8));
        Bs2Style.tilt(tvTranslation, -1.6f);
        FrameLayout.LayoutParams noteParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        noteParams.gravity = Gravity.CENTER;
        noteParams.topMargin = dp(9);
        noteWrap.addView(tvTranslation, noteParams);
        noteWrap.addView(makeTape(Gravity.START, -24f));
        noteWrap.addView(makeTape(Gravity.END, 22f));

        // Progres (ekstraksi / penerapan bahasa) — tersembunyi bila idle
        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setVisibility(View.GONE);
        progressBar.setProgressTintList(ColorStateList.valueOf(Bs2Style.BLOOD));
        progressBar.setProgressBackgroundTintList(
                ColorStateList.valueOf(Color.argb(64, 0x21, 0x17, 0x0F)));
        LinearLayout.LayoutParams pbParams =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        pbParams.topMargin = dp(16);
        col.addView(progressBar, pbParams);

        tvProgress = new TextView(this);
        tvProgress.setTypeface(Bs2Style.hand(this));
        tvProgress.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvProgress.setTextColor(Bs2Style.MUTED);
        tvProgress.setGravity(Gravity.CENTER);
        tvProgress.setVisibility(View.GONE);
        col.addView(tvProgress, wrapParams());

        btnPlay = new Button(this);
        btnPlay.setTypeface(Bs2Style.hand(this));
        btnPlay.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        btnPlay.setTextColor(Bs2Style.TITLE_CREAM);
        btnPlay.setBackground(Bs2Style.bloodButton(this));
        btnPlay.setShadowLayer(dp(2), dp(2), dp(2), Bs2Style.INK);
        Bs2Style.tilt(btnPlay, -1f);
        btnPlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startGame();
            }
        });
        LinearLayout.LayoutParams playParams =
                new LinearLayout.LayoutParams(dp(320), ViewGroup.LayoutParams.WRAP_CONTENT);
        playParams.topMargin = dp(20);
        playParams.gravity = Gravity.CENTER;
        col.addView(btnPlay, playParams);

        linkInstall = makeLink(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickZipFile();
            }
        });
        LinearLayout.LayoutParams linkParams = wrapParams();
        linkParams.topMargin = dp(18);
        col.addView(linkInstall, linkParams);

        linkExportSave = makeLink(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exportSave();
            }
        });
        LinearLayout.LayoutParams exportParams = wrapParams();
        exportParams.topMargin = dp(10);
        col.addView(linkExportSave, exportParams);

        // Jamur (mockup) — kanan bawah, miring 6 derajat
        ImageView mushroom = new ImageView(this);
        mushroom.setImageResource(R.drawable.bs2_mushroom);
        Bs2Style.tilt(mushroom, 6f);
        FrameLayout.LayoutParams mushParams = new FrameLayout.LayoutParams(dp(100), dp(90));
        mushParams.gravity = Gravity.BOTTOM | Gravity.END;
        mushParams.rightMargin = dp(20);
        mushParams.bottomMargin = dp(14);
        root.addView(mushroom, mushParams);

        // Kaki: petunjuk pilih ZIP
        TextView tvHint = new TextView(this);
        tvHint.setTypeface(Bs2Style.hand(this));
        tvHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvHint.setTextColor(Bs2Style.FOOT);
        tvHint.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams hintParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        hintParams.bottomMargin = dp(12);
        hintParams.leftMargin = dp(16);
        hintParams.rightMargin = dp(16);
        root.addView(tvHint, hintParams);
        // simpan referensi kaki untuk refreshState (teks via Bs2Lang)
        mFooter = tvHint;

        setContentView(root);
        refreshState();
    }

    private TextView mFooter;

    /** Selotip krem di atas catatan (mockup). */
    private View makeTape(int gravity, float rotation) {
        View tape = new View(this);
        tape.setBackgroundColor(Color.argb(179, 0xEF, 0xE3, 0xA2)); // krem 70%
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(dp(40), dp(16));
        p.gravity = Gravity.TOP | gravity;
        if ((gravity & Gravity.START) != 0) {
            p.leftMargin = dp(4);
        } else {
            p.rightMargin = dp(4);
        }
        tape.setLayoutParams(p);
        tape.setRotation(rotation);
        return tape;
    }

    /**
     * Tautan bergaris putus-putus (mockup): teks saja, garis bawah putus
     * digambar sebagai BACKGROUND teks (Bs2Style.dashedUnderline).
     * BUKAN View garis MATCH_PARENT terpisah — View seperti itu di dalam
     * LinearLayout WRAP_CONTENT menggelembungkan tautan selebar layar
     * (bug yang sama dengan garis bawah tab di panel build #9).
     */
    private TextView makeLink(View.OnClickListener listener) {
        TextView tv = new TextView(this);
        tv.setTypeface(Bs2Style.hand(this));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        tv.setTextColor(Bs2Style.LINK);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(Bs2Style.dashedUnderline(this, Bs2Style.LINK_LINE));
        tv.setPadding(0, 0, 0, dp(6));
        tv.setOnClickListener(listener);
        return tv;
    }

    private void setLinkText(TextView link, String text) {
        link.setText(text);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!mExtracting && !mApplyingTranslation && !mExportingSave) {
            refreshState();
        }
    }

    @Override
    public void onBackPressed() {
        // Jangan keluar saat ekstraksi / penerapan bahasa / ekspor save berjalan
        if (mExtracting || mApplyingTranslation || mExportingSave) {
            return;
        }
        super.onBackPressed();
    }

    private void refreshState() {
        String playLabel = Bs2Lang.get(this, "btn_play");
        btnPlay.setText(playLabel);
        setLinkText(linkInstall, Bs2Lang.get(this, "btn_install_zip"));
        setLinkText(linkExportSave, Bs2Lang.get(this, "btn_export_save"));
        mFooter.setText(Bs2Lang.get(this, "footer_hint"));
        if (GameInstall.isGameInstalled(this)) {
            tvStatus.setText(Bs2Lang.get(this, "status_installed"));
            btnPlay.setEnabled(true);
            btnPlay.setVisibility(View.VISIBLE);
            linkExportSave.setVisibility(GameInstall.hasSaves(this) ? View.VISIBLE : View.GONE);
            // Catatan bahasa
            String preferred = GameInstall.getPreferredLanguage(this);
            String installed = GameInstall.getInstalledLanguage(this);
            String note = null;
            if (Bs2Lang.LANG_ID.equals(preferred)) {
                String asset = GameInstall.getAssetTranslationVersion(this);
                String installedVer = GameInstall.getInstalledTranslationVersion(this);
                if (asset != null && !asset.equals(installedVer)) {
                    note = Bs2Lang.get(this, "note_id_available", asset, playLabel);
                } else if (installedVer != null) {
                    note = Bs2Lang.get(this, "note_id_installed", installedVer);
                }
            } else {
                if (Bs2Lang.LANG_ID.equals(installed)) {
                    note = Bs2Lang.get(this, "note_en_will_apply", playLabel);
                } else {
                    note = Bs2Lang.get(this, "note_en_installed");
                }
            }
            if (note != null) {
                tvTranslation.setText(note);
                noteWrap.setVisibility(View.VISIBLE);
            } else {
                noteWrap.setVisibility(View.GONE);
            }
        } else {
            tvStatus.setText(Bs2Lang.get(this, "status_not_installed"));
            btnPlay.setEnabled(false);
            btnPlay.setVisibility(View.GONE);
            linkExportSave.setVisibility(View.GONE);
            noteWrap.setVisibility(View.GONE);
        }
    }

    private void startGame() {
        // Bila bahasa terpasang belum sesuai pilihan (atau paket Indonesia
        // ada versi baru), terapkan dulu (repack Game.rgss3a di HP) — baru
        // jalankan game. Bila gagal, game tetap bisa dimainkan dengan
        // bahasa yang terpasang (coba lagi lain kali).
        if (GameInstall.isLanguageUpdateAvailable(this)) {
            applyLanguageThenStart();
            return;
        }
        Intent intent = new Intent(this, MainActivity.class);
        startActivity(intent);
    }

    private void applyLanguageThenStart() {
        mApplyingTranslation = true;
        btnPlay.setEnabled(false);
        linkInstall.setEnabled(false);
        linkExportSave.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setProgress(0);
        tvProgress.setVisibility(View.VISIBLE);
        tvProgress.setText(Bs2Lang.get(this, "status_applying"));
        tvStatus.setText(Bs2Lang.get(this, "status_applying"));

        new Thread(new Runnable() {
            @Override
            public void run() {
                GameInstall.applyPreferredLanguage(GameInstallerActivity.this,
                        new GameInstall.TranslationProgressListener() {
                            @Override
                            public void onProgress(final long done, final long total,
                                                   final String phase) {
                                long now = System.currentTimeMillis();
                                if (now - mLastProgressUpdateMs < 200 && done != total) {
                                    return;
                                }
                                mLastProgressUpdateMs = now;
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        if (total > 1) {
                                            int pct = (int) (done * 100 / total);
                                            progressBar.setProgress(pct);
                                            tvProgress.setText(pct + "%  •  " + phase);
                                        } else {
                                            tvProgress.setText(phase);
                                        }
                                    }
                                });
                            }

                            @Override
                            public void onFinished(final boolean ok, final String message) {
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        mApplyingTranslation = false;
                                        progressBar.setVisibility(View.GONE);
                                        tvProgress.setVisibility(View.GONE);
                                        linkInstall.setEnabled(true);
                                        linkExportSave.setEnabled(true);
                                        tvStatus.setText(message);
                                        refreshState();
                                        if (ok) {
                                            Intent intent = new Intent(GameInstallerActivity.this,
                                                    MainActivity.class);
                                            startActivity(intent);
                                        } else {
                                            // Gagal: biarkan user menekan Main lagi
                                            // (coba terapkan ulang) atau pasang ulang game.
                                            tvStatus.setText(message + "\n"
                                                    + Bs2Lang.get(GameInstallerActivity.this,
                                                            "apply_fail_hint"));
                                            btnPlay.setEnabled(true);
                                        }
                                    }
                                });
                            }
                        });
            }
        }).start();
    }

    private void pickZipFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");
        intent.putExtra(Intent.EXTRA_MIME_TYPES,
                new String[]{"application/zip", "application/x-zip-compressed"});
        startActivityForResult(intent, REQUEST_PICK_ZIP);
    }

    /** Ekstrak save: user memilih lokasi file ZIP lewat pemilih file sistem (SAF). */
    private void exportSave() {
        if (!GameInstall.hasSaves(this)) {
            tvStatus.setText(Bs2Lang.get(this, "export_save_none"));
            return;
        }
        String date = new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date());
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");
        intent.putExtra(Intent.EXTRA_TITLE,
                Bs2Lang.get(this, "export_save_name", date));
        startActivityForResult(intent, REQUEST_EXPORT_SAVE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQUEST_PICK_ZIP) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                installFromUri(data.getData());
            }
            return;
        }
        if (requestCode == REQUEST_EXPORT_SAVE) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                exportSaveToUri(data.getData());
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    private void exportSaveToUri(final Uri destUri) {
        mExportingSave = true;
        btnPlay.setEnabled(false);
        linkInstall.setEnabled(false);
        linkExportSave.setEnabled(false);
        tvStatus.setText(Bs2Lang.get(this, "export_save_progress"));
        GameInstall.exportSaves(this, destUri, new GameInstall.SaveExportListener() {
            @Override
            public void onFinished(final boolean ok, final String message, final int count) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        mExportingSave = false;
                        btnPlay.setEnabled(true);
                        linkInstall.setEnabled(true);
                        linkExportSave.setEnabled(true);
                        tvStatus.setText(message);
                        refreshState();
                    }
                });
            }
        });
    }

    private void installFromUri(final Uri zipUri) {
        long totalBytes = -1;
        try {
            ParcelFileDescriptor pfd =
                    getContentResolver().openFileDescriptor(zipUri, "r");
            if (pfd != null) {
                totalBytes = pfd.getStatSize();
                pfd.close();
            }
        } catch (Exception e) {
            totalBytes = -1;
        }
        final long total = totalBytes;

        mExtracting = true;
        btnPlay.setEnabled(false);
        linkInstall.setEnabled(false);
        linkExportSave.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setProgress(0);
        tvProgress.setVisibility(View.VISIBLE);
        tvProgress.setText(Bs2Lang.get(this, "status_installing"));
        tvStatus.setText(Bs2Lang.get(this, "status_installing"));

        new Thread(new Runnable() {
            @Override
            public void run() {
                GameInstall.extractZip(GameInstallerActivity.this, zipUri, total,
                        new GameInstall.ProgressListener() {
                            @Override
                            public void onProgress(final long bytesRead, final long totalBytes,
                                                   final int entriesDone, final String currentEntry) {
                                long now = System.currentTimeMillis();
                                if (now - mLastProgressUpdateMs < 200 && bytesRead != totalBytes) {
                                    return;
                                }
                                mLastProgressUpdateMs = now;
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        if (totalBytes > 0) {
                                            int pct = (int) (bytesRead * 100 / totalBytes);
                                            progressBar.setProgress(pct);
                                            tvProgress.setText(pct + "%  •  "
                                                    + formatSize(bytesRead) + " / "
                                                    + formatSize(totalBytes)
                                                    + "  •  " + entriesDone + " file");
                                        } else {
                                            tvProgress.setText(entriesDone + " file  •  " + currentEntry);
                                        }
                                    }
                                });
                            }

                            @Override
                            public void onFinished(final boolean ok, final String message) {
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        mExtracting = false;
                                        progressBar.setVisibility(View.GONE);
                                        tvProgress.setVisibility(View.GONE);
                                        linkInstall.setEnabled(true);
                                        linkExportSave.setEnabled(true);
                                        tvStatus.setText(message);
                                        refreshState();
                                        if (ok) {
                                            startGame();
                                        }
                                    }
                                });
                            }
                        });
            }
        }).start();
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics());
    }

    private LinearLayout.LayoutParams wrapParams() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        } else if (bytes < 1024 * 1024) {
            return String.format("%.1f KB", bytes / 1024.0);
        } else if (bytes < 1024L * 1024 * 1024) {
            return String.format("%.1f MB", bytes / (1024.0 * 1024));
        } else {
            return String.format("%.2f GB", bytes / (1024.0 * 1024 * 1024));
        }
    }
}
