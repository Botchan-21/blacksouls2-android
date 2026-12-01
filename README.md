# BLACK SOULS II for Android

An unofficial native Android port of *BLACK SOULS II* (RPG Maker VX Ace / RGSS3), with touch joystick/D-pad controls and an English/Indonesian language switch.

The game runs on the RGSS3 runtime [mkxp-z](https://github.com/mkxp-z/mkxp-z) (Android port by [thehatkid](https://github.com/thehatkid/mkxp-z-android)). No emulator is involved. The APK itself contains no game data: it loads the game from a ZIP file you provide (see [Installation](#installation)).

> **Note**
> This project does not include any game assets. You must provide the files from your own legally acquired copy of the game — as a ZIP file — to play.

## Download

- **APK:** [GitHub Releases](https://github.com/Botchan-21/blacksouls2-android/releases) — the app, package `com.hatkid.mkxpz` (rebrand to `com.lo.blacksouls2` planned). Latest: build #10 (gamepad v1 + Indonesian translation v1 + UI redesign).

## Installation

1. Install the APK from GitHub Releases.
2. Open **BLACK SOULS II**. On first run the app asks for the game file: select the ZIP file (the original game ZIP, or the Android ZIP), then play. The app extracts the ZIP once, verifies the game can boot, then starts the game.
3. The game runs in Indonesian by default (translation v1, applied automatically on first launch by repacking `Game.rgss3a` on the phone). Switch language from the in-game **≡ panel → Bahasa** (Indonesia / English). The panel and the launcher follow the selected language immediately; the game's language applies after closing and reopening the game.
4. Reinstalling a different game ZIP keeps your saves (the installer preserves `Save*.rvdata2` + `Config.rvdata2`).

A new release installs over the previous one without uninstalling, and saves are preserved.

## How it works

- The game archive `Game.rgss3a` (RGSSAD v3) is read natively by mkxp-z — no extraction of the archive is needed.
- The game's only Win32API use is the Steam achievements script. A preload script (`win32_wrap.rb`, CC0, bundled in the APK) redefines `Win32API` so those calls become guarded no-ops; achievements are dead, the game runs.
- Installing a game ZIP is atomic: files are extracted to a temporary folder, the boot files are verified (`Game.rgss3a` + `mkxp.json`), and only then is the folder moved into place. If anything fails, the previous game stays untouched. The original MediaFire ZIP is accepted directly (its wrapper folder is flattened, `_Redist/` and `Bonus/` are skipped, `mkxp.json` + `win32_wrap.rb` are injected when missing).
- The Indonesian translation is applied by repacking `Game.rgss3a` on the phone (the APK carries the patched `Data/*.rvdata2` files as `data-id.zip`; the installer repacks the archive, verifies the entry table, and swaps it atomically). Loose `Data/*.rvdata2` files do **not** override the archive (mkxp-z mounts the archive first), which is why the repack is needed. Switching back to English repacks from a backup (`.translation-en.zip`, created once from the original archive).
- The game makes no network requests of its own.

## Features

### Touch controls

- **Joystick or D-pad**: switch between the two from the **≡ panel → Kontrol**. The joystick is a draggable stick with a knob. **Run** by pushing the joystick past ~80% of its travel (walk below ~65%), or double-tap then hold a D-pad direction.
- **A / B / L / R / LARI buttons** on screen. A is the large green button (confirm/attack), B the red button (cancel/menu), L/R jump a full page in long lists (and switch party members in the Equip menu), LARI is dash. Holding L during dialogue hides the message window so the art behind it is visible.
- **≡ panel (Kontrol / Bahasa / Game)**: switch movement mode, adjust button **size** (50–150%) and **transparency**, toggle diagonal movement and vibration, switch the game language, show the FPS counter, and close the game.
- There is no fast-forward button: mkxp-z 2.4.2 has no fast-forward support.

### Language

- **Indonesia / English** — the launcher and the **≡ panel** follow the selected language immediately. The game's language (dialogue, choices, menus, items) applies after closing and reopening the game, because the database and scripts are already loaded in memory.
- The translation (v1) covers 12,413 dialogue rows and 4,581 item/system rows (37,674 string replacements in 359 files). Four enemy-database separator entries stay in English (they are never displayed in play).
- The translation source (an `.xlsx` in the Coffin dialogue format) is not in this repo; `tools/translation/` holds the scripts that build the installable pack (`data-id.zip`) from it.

### Saves

- Saves live in the app's private game folder, so they carry across releases installed over each other.
- The launcher can **export** saves to a ZIP file (SAF file picker) — backup before switching phones or reinstalling. Import (restore) is planned.

## System Requirements

- **Android** 5.0 or newer (minSdk 21).
- **Storage**: the APK (~16 MB) plus ~2 GB for the extracted game files.
- **Memory**: 2 GB or more recommended.
- Tested on an Infinix phone (Helio G99, 8 GB RAM, Android 14, 2400×1080 landscape).

## Building

Building requires a Linux PC (Ubuntu 24.04, 2 vCPU / 8 GB RAM is enough). The build has three stages: native dependencies, native libraries, then Gradle.

### 1. Clone the repository

```
git clone https://github.com/Botchan-21/blacksouls2-android.git
cd blacksouls2-android
```

### 2. Install the toolchain

- JDK 17 (Temurin), Android SDK (platform android-33, build-tools 33.0.0), NDK 23.1.7779620 (the NDK AGP 7.3.1 uses by default).
- Host tools: `build-essential autoconf automake libtool pkg-config bison cmake ruby`.
- Or run `tools/vm-setup.sh` on a fresh Ubuntu VM for the host tools (it does not install the Android SDK/NDK).

### 3. Download the native dependencies

```
cd app/jni
sh get_deps.sh
```

This downloads the 14 dependency sources (SDL2, SDL2_image, SDL2_sound, SDL2_ttf, OpenAL, OpenSSL, pixman, PhysFS, libtheora, libvorbis, libogg, libiconv, uchardet, Ruby 3.1). They are **not** in this repo — `get_deps.sh` fetches them.

### 4. Build the native libraries (per ABI, before Gradle)

```
export ARCH=linux-x86_64
export PATH=$PWD/../../toolchain-shim:$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin:$PATH
# armeabi-v7a (defaults): make && make   (run twice: the first ends in Ruby's
#   gem-install permission error, which is expected; the second exits 0)
# arm64-v8a:
export HOST=aarch64-linux-android TARGET=aarch64-linux-android ABI=arm64-v8a
make clean && make && make
```

Rules that must not be broken (learned from three failures):

- Pass `HOST`/`TARGET`/`ABI`/`API` via **environment**, never as `make` arguments — a command-line `TARGET=...` propagates to Ruby's extension sub-makes and breaks their `TARGET = <extname>`.
- `make clean` is required between ABIs.
- The `as` dispatcher in `toolchain-shim/as` must be **first** on `PATH` when Gradle runs: pixman is built with `-fno-integrated-as`, so clang calls the bare assembler `as`, and the NDK has no bare `as` binary. The dispatcher picks the right GNU assembler from the `-o` output path (arm64-v8a → `aarch64-linux-android-as`, armeabi-v7a → `arm-linux-androideabi-as`).

### 5. Build the APK

```
export JAVA_HOME=<jdk-17>
export ANDROID_HOME=<sdk>
export ANDROID_NDK_HOME=<sdk>/ndk/23.1.7779620
export PATH=$PWD/toolchain-shim:$JAVA_HOME/bin:$PATH
chmod +x gradlew toolchain-shim/as app/jni/get_deps.sh app/jni/mkxp-z/make_xxd.sh
./gradlew assembleDebug
```

> **Note:** a fresh clone needs the `chmod +x` line above — the executable bit
> is not preserved by the GitHub web upload used to publish this repo.

The APKs land in `app/build/outputs/apk/debug/` (`mkxp-z-0.1.1-arm64-v8a-debug.apk`, `...-armeabi-v7a-debug.apk`, `...-universal-debug.apk`).

> **Signing**: releases must all be signed with the same keystore, or a new release cannot install over the old one (and saves will be lost). The repository does not include a keystore — keep yours safe and reuse it for every build.

## Credits

- *BLACK SOULS II* by Eeny, meeny, miny, moe? / Sushi Hero Toro.
- RPG Maker VX Ace / RGSS3 by KADOKAWA.
- [mkxp-z](https://github.com/mkxp-z/mkxp-z) (RGSS3 runtime) and the [Android port](https://github.com/thehatkid/mkxp-z-android) by thehatkid.
- Ported by Botchan21.

*BLACK SOULS II* is a trademark of its respective owners. This project is not affiliated with or endorsed by them.

## License

GPL-2.0 (see [LICENSE](LICENSE)). mkxp-z is GPL-2.0; built with the default OpenSSL option the resulting binary is effectively GPL-3.0. If you distribute the APK, offer the corresponding source.
