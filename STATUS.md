# STATUS.md — BLACK SOULS II Android Port

**Tanggal:** 2026-11-30 WIB
**Repo:** https://github.com/Botchan-21/blacksouls2-android (public, branch `main`)
**Owner:** Botchan-21 (id 241688794)

---

## ⚠️ ATURAN WAJIB — GITHUB 100% GRATIS, TANPA PEMBAYARAN APAPUN

> **GitHub HARUS 100% GRATIS. TIDAK BOLEH ADA PEMBAYARAN APAPUN.**
> User (Sukinat) memiliki GitHub Pro, tetapi SEMUA yang dipakai proyek ini
> harus diatur GRATIS: repo **PUBLIC** saja, runner standar gratis untuk
> repo public, **TIDAK ADA** private repo, **TIDAK ADA** runner berbayar/
> lebih besar, **TIDAK ADA** add-on atau fitur berbayar, **TIDAK ADA**
> kuota Actions/storage berbayar. Jika ada langkah yang berpotensi
> menimbulkan biaya, **JANGAN LAKUKAN** — catat sebagai blocker beserta
> alternatif gratisnya.

---

## Tujuan proyek

Porting game **BLACK SOULS II** (RPG Maker VX Ace / RGSS3) menjadi APK
Android yang bisa dimainkan secara native.

- **Target device:** Infinix Note 30 Pro — Helio G99, Android 14, layar 2400×1080 landscape
- **Package name (proposal):** `com.lo.blacksouls2`
- **User:** Sukinat (Indonesia) — asisten: Sukijat

## Gate A — status

| Item | Status | Detail |
|---|---|---|
| Repo GitHub | ✅ DONE | Public, dibuat 2026-11-30T12:19:38Z, API status **201**, id `1477817179`, branch `main` |
| GitHub API (custom connector) | ✅ VERIFIED | `GET /user` → 200, login `Botchan-21`, id `241688794` |
| VM (tempat kerja ini) | ✅ VERIFIED | 4 CPU (`nproc`), RAM 7934 MB (ketat, ~800 MB tersedia saat pengecekan), home 150 GB (149 GB tersedia) |
| Tools di VM | ✅ VERIFIED | git 2.43, gh 2.102.0 (gh CLI **tidak** login — jangan pakai; pakai helper API), python3 3.12, xvfb-run, cmake, gcc/g++ |
| Tools BELUM ada di VM | ⏳ TODO | ruby, ninja, meson, java — akan diinstal `vm-setup.sh` |
| SSH ke laptop EVOX | ✅ VERIFIED (2026-11-30) | Via `~/workspace/tools/ssh_evox.sh` (proxy Tailscale port 3130). **Jangan** ssh langsung, jangan ping. Wrapper SSH **tidak** ada di repo ini (berisi IP laptop). |
| Network test §2(a) — download artifact/release GitHub | ⏳ LIHAT BAGIAN TEST DI BAWAH | |
| Network test §2(b) — upload Google Drive 50 MB | ⏳ LIHAT BAGIAN TEST DI BAWAH | |

## Yang sudah dilakukan (Gate A)

1. Repo public `Botchan-21/blacksouls2-android` dibuat via GitHub API helper
   (`python3 ~/workspace/custom-connectors/custom.github/bin/github_api.py`).
2. File awal di-push via GitHub Contents API: `.gitignore`, `vm-setup.sh`,
   `STATUS.md` (file ini), `README.md`.
3. `vm-setup.sh` syntax-check dengan `bash -n` (hasil di bawah).

## Perintah terakhir

- `python3 ~/workspace/custom-connectors/custom.github/bin/github_api.py me` → 200
- `python3 .../github_api.py post /user/repos '{...blacksouls2-android...}'` → **201**
- `bash -n vm-setup.sh` → **SYNTAX OK** (2026-11-30 12:19 UTC)
- Push 4 file via Contents API (`push_files.py`, lokal saja, tidak di-push ke repo):
  `.gitignore` → 201, commit `488ca5ffea990e03df0f3b2465dfd7a0c233e123`;
  `vm-setup.sh` → 201, commit `24d847bb34c87d7d016974f72958d50984e01409`;
  `STATUS.md` → 201, commit `45a005bf06776eb57dcb30af2bfbcf4d5a208cc1`;
  `README.md` → 200 (update file auto-init), commit `3a73c87e8ce72a3500ac8098b02e7b02ff8cfc8c`.
- Verifikasi tree repo (`GET /git/trees/main?recursive=1` → 200): hanya 4 file
  di atas, tidak ada file game/keystore/ZIP.

## Langkah berikutnya

1. Selesaikan network test §2(a) dan §2(b), catat hasilnya di sini.
2. Instal tool yang kurang (`bash vm-setup.sh`) bila RAM/waktu memungkinkan.
3. Lanjut ke Gate B (penelitian runtime RGSS3 di Android) — sesuai arahan koordinator.

## Hash / file game

- **Belum ada hash game.** Belum ada file game, output dekripsi, keystore,
  atau ZIP di repo ini — dan **tidak boleh ada**. Repo ini hanya berisi
  skrip, status, dan dokumentasi. File game tetap di laptop EVOX / staging
  lokal, bukan di GitHub.

## Network test §2(a) — download artifact/release GitHub

**HASIL: ✅ BERHASIL (2026-11-30 12:20 UTC)**

- URL: `https://github.com/cli/cli/releases/download/v2.74.2/gh_2.74.2_linux_amd64.tar.gz`
  (release asset publik, repo `cli/cli`)
- HTTP status: **200**
- Byte diunduh: **13.851.192 byte** (13,2 MB); `file` mengonfirmasi gzip valid
- Waktu total: **1,37 detik** (~9,8 MB/detik); time-to-connect 0,0012 detik
- Redirect: **1×** ke `release-assets.githubusercontent.com` (host redirect
  GitHub dapat dijangkau — penting karena artifact Actions juga memakai host ini)
- File uji disimpan di `/tmp/gh_test.tar.gz` lalu dihapus; bukan file game.

## Network test §2(b) — upload Google Drive 50 MB

**HASIL: ⏳ BELUM DIUJI — [TANYA] BLOCKER**

- `hatch_gws_cli drive status` (2026-11-30 12:20 UTC) → `not_connected`
  (`"google_drive is not connected"`).
- Upload 50 MB **tidak** diuji karena Drive belum terkoneksi. Subagent tidak
  dapat melakukan OAuth browser; perlu user menghubungkan Google Drive
  (parent agent yang menangani).
- Setelah Drive terkoneksi, uji dengan file 50 MB dari `dd /dev/urandom`
  (BUKAN file game), upload, catat waktu/byte/hasil, lalu hapus file uji
  dari Drive.

## Blocker

- **[TANYA] Google Drive belum terkoneksi** — upload 50 MB (§2(b)) belum
  diuji. Tindakan: user menghubungkan Google Drive, lalu uji ulang.
  Alternatif gratis sementara: unduh artifact/release via §2(a) sudah
  terbukti bisa; distribusi file besar lain ditunda sampai Drive terhubung.
- Tidak ada blocker biaya: semua langkah Gate A sejauh ini gratis
  (repo public, runner standar gratis, tanpa fitur berbayar).
