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
- `bash -n vm-setup.sh` → (hasil dicatat setelah pengecekan)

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

_(Diisi setelah pengujian; URL, HTTP status, byte, waktu, dan host redirect
dicatat persis.)_

## Network test §2(b) — upload Google Drive 50 MB

_(Diisi setelah pengujian; jika Drive tidak terkoneksi, dicatat sebagai
blocker [TANYA]: Drive belum terkoneksi, upload belum diuji, perlu user
menghubungkan Drive.)_

## Blocker

- (Diisi bila ada; format: deskripsi — alternatif gratis / tindakan yang dibutuhkan.)
