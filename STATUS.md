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

## Update 2026-11-30 12:34 WIB — Gate A transfer + Gate B spike dimulai

### Transfer game (Gate A §4) — BERJALAN, akses OK
- Akses baca `museagent` ke `C:\Games\BLACK SOULS II`: OK, tanpa icacls tambahan. icacls: BUILTIN\Users:(RX), Authenticated Users:(M). Remote shell PowerShell.
- Game.rgss3a terukur: 699.880.039 byte. ver.txt = `1.1`. Audio total remote: 883 file, 1.145.104.051 byte.
- Laju terukur: steam_api.dll 5.012.392 byte dalam 84,4 dtk = 59.388 B/s (~58 KB/s). Estimasi: Graphics ~29 mnt, rgss3a ~3,2 jam, sisa Audio ~5 jam. Dua sesi paralel berbagi pipa (~40 KB/s gabungan).
- Metode: rsync TIDAK dipakai (gagal karena wrapper ssh hardcode user@host; rsync remote di Windows belum diverifikasi). Yang jalan: sftp via shim `~/workspace/tools/ssh_evox_sub.sh`, path remote `/C:/Games/BLACK SOULS II/...`, `reget`/`reget -R` resumable + retry.
- SHA-256 cocok 3/3 sejauh ini: Game.ini 98 B d893dd11...effa038, ver.txt 3 B b05e2447...e66d0, steam_api.dll 7e5f58ae...c64b6 (remote via Get-FileHash).
- Job latar belakang (hidup, dicek 12:34 WIB): Job A rgss3a PID 6010/sftp 6012, log transfer-rgss3a.log, 8,4 MB (~1,2%); Job B subset PID 6183/sftp 6185, log transfer-subset.log, Graphics mulai masuk. Job C sisa Audio BELUM mulai — auto-start setelah Job B verifikasi, via transfer-audio.sh. Bonus/ TIDAK PERNAH ditransfer.
- CATATAN BUG transfer (perlu perbaikan saat verifikasi Job B): sftp `reget -R Graphics` membuat nesting ganda `BLACK SOULS II/Graphics/Graphics/Animations` — file ada tapi path salah satu level. Perbaiki/cek ulang sebelum audit.
- Tidak ada file `*Title*` di Audio/BGM; sampel title memakai OP.ogg + Theme1.ogg. Format audio terkonfirmasi: ogg (BGM), wav, mp3 (BGS, mis. chilly_hell.mp3).
- Log lengkap: `~/workspace/game-staging/TRANSFER.md` (lokal VM, bukan repo).

### Gate B spike — riset player SELESAI, build/audit BELUM
- Riset lengkap: `~/workspace/gateb-research/RESEARCH.md` (252 baris).
- Rekomendasi #1: fork BookerRues9/mkxp-z-android-reworked (last push 2026-11-29, GPL-3.0 di LICENSE — README menyebut GPL v2-or-later, perlakukan sebagai GPL-3.0). Port Android penuh CI-built, NDK r25c, analisis Game.rgss3a + Win32API, kontrol sentuh, SAF. Caveat: teruji tuntas hanya OneShot (RGSS1); boot RGSS3 BELUM DIVERIFIKASI.
- #2 upstream mkxp-z untuk leg desktop; #3 Plan B white-axe libretro core + frontend sendiri.
- Estimasi: Plan A 1-2 minggu ke APK bootable pertama bila RGSS3 boot bersih, +2-4 minggu bila perlu perbaikan engine/shim Win32API.
- Workflow draft (belum di-push, belum pernah jalan di CI): `~/workspace/gateb-research/workflows/build-desktop.yml` (120 baris, YAML OK) dan `build-android-ndk.yml` (188 baris, YAML OK; Job 1 ndk-hello wajib lulus, Job 2 mkxpz-native-spike continue-on-error).
- Audit Scripts.rvdata2: BLOCKED — Game.rgss3a belum lengkap di staging. Metode sudah didokumentasikan di RESEARCH.md §5.
- Langkah berikut: tunggu transfer, perbaiki nesting Graphics, verifikasi SHA-256 rgss3a, audit script, push workflow ke repo dan jalankan di Actions (desktop + NDK paralel).

### Gate B — push workflow GAGAL: token tanpa workflow scope (2026-11-30 ~12:35 WIB)
- Verifikasi akses: `github_api.py me` -> 200, login Botchan-21, id 241688794. Repo Botchan-21/blacksouls2-android publik, branch main.
- Push via Contents API (`put-json-file`) ke `.github/workflows/build-desktop.yml` dan `.github/workflows/build-android-ndk.yml`: keduanya **404 Not Found** (`"message":"Not Found"`, dokumentasi create-or-update-file-contents).
- Bukti scope, bukan path: `PUT .github/test.txt` -> **201**; `PUT .github/workflows/test.txt` -> **404**. Jadi GitHub memblokir tulis ke `.github/workflows/` untuk token ini.
- Coba Git Data API: `POST /git/blobs` kedua workflow -> **201** (blob d64e4271448811b68944b8d2f45689feb0e949eb, c6d342516e073270d279f8a45498c34d7c1322ba); `POST /git/trees` berisi path `.github/workflows/*` -> **404**; tree yang sama tanpa path workflow -> **201**. Blobs yatim, tidak direferensikan commit mana pun.
- Bersih-bersih: file probe (PROBE.txt, .github/test.txt) dihapus lewat Git Data API, commit ad97cd92a5d48f573e81f1df0a387cdc88be485d. Root repo kembali 4 file: .gitignore, README.md, STATUS.md, vm-setup.sh. HEAD main = ad97cd92a5d48f573e81f1df0a387cdc88be485d.
- Akibat: **tidak ada run Actions sama sekali** (tidak ada run id, tidak ada log, tidak ada artifact). Workflow belum pernah jalan di CI. Penyebab paling mungkin: token custom.github dibuat tanpa `workflow` scope (classic PAT) / tanpa izin Actions read-write (fine-grained PAT). GitHub sengaja mengembalikan 404 untuk tulis workflow tanpa scope itu.
- Yang dibutuhkan: token baru dengan `workflow` scope / izin Actions, ATAU koneksi OAuth GitHub connector + instalasi app. Jangan pakai runner/fitur berbayar; repo tetap publik.
- Workflow tetap lokal di `~/workspace/gateb-research/workflows/` (tidak diubah): build-desktop.yml (120 baris) dan build-android-ndk.yml (188 baris), YAML-validated.
- Langkah berikut: setelah akses workflow beres, push kedua workflow, pantau run desktop (timeout 60 mnt) dan NDK spike (timeout 120 mnt, job mkxpz-native-spike continue-on-error), lalu audit Scripts.rvdata2 setelah Game.rgss3a lengkap di staging.


---

## Verifikasi anti-bayar — 2026-11-30 19:51 WIB (diperiksa ulang atas permintaan user)

Diverifikasi langsung, bukan asumsi:

- Repo: `private: false`, `visibility: public`, bukan fork, branch `main` (GET /repos → 200).
- Semua job di kedua workflow memakai `runs-on: ubuntu-latest` saja (3 job total, tidak ada `self-hosted`, `macos`, `windows`, atau runner lebih besar).
- Action yang dipakai hanya yang gratis/publik: `actions/checkout@v4`, `actions/setup-java@v4`, `android-actions/setup-android@v3`, `actions/upload-artifact@v4` (retention 30 hari), `actions/cache@v4`.
- Dokumen billing GitHub: "GitHub Actions usage is free for self-hosted runners and for public repositories that use standard GitHub-hosted runners." Pengecualian satu-satunya yang relevan: "Larger runners are always charged for, even when used by public repositories" — dan proyek ini TIDAK memakai larger runner.
- Artifact/cache saat ini kecil (binary .so, binary mkxp-z, log) dan retention 30 hari — jauh di bawah allowance cache 10 GB per repo. Bila suatu saat artifact/cache mendekati batas, hapus artifact lama, jangan beli storage.
- ATURAN TETAP: repo harus tetap PUBLIC, runner hanya `ubuntu-latest` standar, dilarang private repo, larger runner, add-on berbayar, dan kuota berbayar. Setiap workflow baru WAJIB dicek `runs-on`-nya sebelum di-push. Jika ada langkah yang berpotensi menimbulkan biaya, JANGAN LAKUKAN — catat sebagai blocker beserta alternatif gratisnya.
