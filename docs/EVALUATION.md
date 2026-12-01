# Black Souls II — Evaluasi runtime RGSS3 untuk Android
Tanggal: 30 Nov 2026 ~22:20 WIB. Evaluator: Abdullah (muse-2).
Game: BLACK SOULS II.zip, SHA-256 fc5b6633…, 1.415 file, 2.080.439.724 byte.
Engine game (terverifikasi dari file): RPG Maker VX Ace, RGSS301.dll,
Game.ini Title=BLACK SOULS II full ver., Game.rgss3a 699.880.039 byte
header RGSSAD v3, 2.591 entri, 410 map (Map001–Map410), 224 script,
50.143 baris Ruby, System.rvdata2 RPG::System (title1 black, title2 Heroess).

## Kandidat: mkxp-z-android (thehatkid/mkxp-z-android)
Port Android dari mkxp-z upstream 2.4.2 (GPL-2.0+; bila build dengan
openssl default, biner menjadi GPLv3 — patuhi lisensi bila APK disebar).
Repo dibaca dari source (clone depth-1, 30 Nov 2026), bukan dari APK
pihak ketiga. Status port: "almost works, experimental" menurut README-nya
sendiri, versionName 0.1.1, versionCode 11.

Bukti dari source yang dibaca:
- RGSS3A dibaca native: upstream src/crypto/rgssad.cpp punya
  RGSS3_Archiver, verifyHeader(io, 3), baseMagic=(baseMagic*9)+3,
  XOR chain magic=magic*7+3; sharedstate.cpp gameArchExt() rgssVer 3
  -> ".rgss3a". TIDAK perlu ekstrak Game.rgss3a. Diverifikasi mandiri:
  skrip Python rgss3a_list.py / rgss3a_extract.py berhasil membaca
  entry table (2.591 entri) dan mendekripsi Scripts/System.rvdata2
  dengan logika yang sama — jadi formatnya terbukti, bukan asumsi.
- Win32API: mkxp-z mendefinisikan Win32API lewat MiniFFI
  (binding/miniffi-binding.cpp:281 rb_define_const "Win32API").
  MiniFFI native: SDL_LoadObject('steam_api') gagal di Android ->
  throw RuntimeError saat Win32API.new. ITU AKAN CRASH GAME bila
  tidak ditangani, karena script steam_acheivement memanggil
  Win32API.new di body class (baris 82-83, 383-404) saat script dimuat.
  Penanganannya: preload script upstream scripts/preload/win32_wrap.rb
  (CC0) — Win32API didefinisikan ulang di Ruby, initialize menahan
  kegagalan native, call() mengembalikan 0 bila TOLERATE_ERRORS=true
  (default). SteamUserStatsLite#initialize lalu melihat
  SteamAPI_Init.call == 0 -> @initted=false, semua panggilan Steam
  di-guard `if initted?` -> no-op. Achievements mati, game jalan.
  SYARAT: win32_wrap.rb HARUS dimuat sebagai preloadScript di mkxp.json,
  karena Android port TIDAK menyertakan folder scripts/preload
  (dicek: app/jni/mkxp-z/ tidak punya scripts/) dan mkxp.json
  bawaannya menonaktifkan preloadScript (baris 264, commented out).
  Jalur preload: binding-mri.cpp:1039 runCustomScript() untuk tiap
  entri conf.preloadScripts SEBELUM game scripts dieksekusi.
  TIDAK ada script game lain yang memakai Win32API / GetKeyState /
  user32 / kernel32 / MKXP. — hanya steam_acheivement (1 dari 224).
- Audio: OGG via vorbissource.cpp (libvorbis), WAV/MP3 via
  sdlsoundsource.cpp (SDL_sound 2.0.1, Sound_NewSample by extension).
  Game: ogg 675, wav 86, mp3 123 (mp3 kebanyakan di Audio/BGS ambience),
  .mid 0 file — jadi TIDAK butuh soundfont MIDI. Risiko sisa: MP3
  belum terbukti jalan sampai uji boot; bila SDL_sound Android tidak
  membawa decoder MP3, BGS mp3 akan sunyi/gagal (bukan crash fatal
  bila di-handle — perlu diuji).
- Movie: graphics.cpp pakai theoraplay (libtheora) untuk
  Graphics.play_movie. Game punya Movies/ya6vq-bvs2s.ogg dan
  ノイズ .ogv; script A1 + Game_Interpreter memanggil play_movie.
  Harusnya jalan; uji boot akan membuktikan.
- Resolusi: TIDAK ada resize_screen di script mana pun — game jalan
  di default VX Ace 544x416. Di HP 2400x1080 landscape akan
  di-scale dengan fixedAspectRatio=true (default mkxp.json),
  letterbox, pixelated. Bukan bug — itu sifat VX Ace.
- Font: game bawa Fonts/VL-Gothic; mkxp-z memuat folder Fonts
  otomatis (README upstream). Script Fonts hanya 1 baris
  (Font.default_size = 23).
- Kontrol: MainActivity.java (365 baris) sudah punya Gamepad
  on-screen (mGamepad, GamepadConfig, DPad + tombol, muncul saat
  touch, sembunyi di Android TV/Chromebook). Bukan gamepad JS Coffin.
  Manifest: sensorLandscape, OpenGL ES 2.0, largeHeap,
  MANAGE_EXTERNAL_STORAGE (minSdk 30), gamepad/USB host features.
- Game path: GAME_PATH_DEFAULT = external storage /mkxp-z.
  APK-nya engine saja (TIDAK berisi data game). Model kirim:
  shell APK (engine) + ZIP game terpisah, seperti Coffin.
  ZIP HP: isi folder game di root (tanpa wrapper SteamGG),
  + mkxp.json kustom (preloadScript win32_wrap.rb, rgssVersion 3)
  + win32_wrap.rb. Buang _Redist + Bonus + steam_api.dll dari ZIP HP.
- Build: AGP 7.3.1, Gradle 7.4, compileSdk 33, targetSdk 33,
  minSdk 21, ABI armeabi-v7a + arm64-v8a, universalApk true,
  ndkBuild (jni/Android.mk), 14 dependensi native via get_deps.sh
  (libogg 1.3.5, libvorbis 1.3.7, libtheora 1.1.1, libiconv 1.17,
  uchardet 0.0.8, pixman 0.42.2, physfs 3.2.0, openal-soft 1.23.0,
  SDL2 2.26.3, SDL2_image 2.6.3, SDL2_ttf 2.20.2, SDL_sound 2.0.1,
  OpenSSL 1.1.1t, Ruby 3.1.0 patched mkxp-z-3.1).
  EVOX (dicek 30 Nov 22:19 WIB): Android SDK C:\Android\Sdk,
  build-tools 34.0.0, platforms android-34, JDK Temurin 21.0.12.1,
  disk C bebas 151,8 GB — TAPI ndk KOSONG, cmake KOSONG,
  ANDROID_NDK_HOME kosong. WAJIB instal NDK dulu (AGP 7.3.1
  default NDK 25.1.8937393). README port mencatat masalah kompilasi
  ekstensi Ruby di Windows MSYS2 — build Windows berisiko; bila
  gagal, fallback build di VM Linux.
- Lisensi: jangan sebar APK tanpa memenuhi GPL (sediakan source /
  tawarkan source). Repo perubahan kecil (applicationId, ikon,
  mkxp.json) dipisah dari aset game, seperti pola Coffin-Android.

## Keputusan
Kandidat DINYATAKAN LAYAK UJI (bukan layak jual): semua prasyarat
inti terpenuhi di source + terbukti dari file game. Satu-satunya
blocker keras (Win32API/Steam) punya perbaikan yang jelas
(win32_wrap preload). Langkah berikut, sesuai perintah owner
("tidak perlu konfirmasi, evaluasi sendiri, cek bila shell+zip ada"):
1. Instal NDK 25.1.8937393 di EVOX via sdkmanager.
2. Jalankan get_deps.sh (Git Bash) + build Gradle mkxp-z-android
   (stock dulu, tanpa rebrand) sampai APK.
3. Siapkan ZIP HP (game + mkxp.json + win32_wrap.rb).
4. Uji boot di HP (user pasang APK + salin folder game).
5. Bila boot lolos: rebrand (com.lo.blacksouls2, nama, ikon),
   lalu serah terima shell + ZIP.
Risiko yang masih terbuka: MP3 BGS, movie ogv, performa 410 map
+ gambar parallax besar (cek batas tekstur GPU Mali), dan
kompatibilitas script Jepang kustom — semuanya hanya terbukti
lewat uji boot di HP, bukan dari bacaan source.
