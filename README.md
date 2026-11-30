# BLACK SOULS II — Android Port

Porting **BLACK SOULS II** (RPG Maker VX Ace / RGSS3) to a playable native
Android APK.

- **Target device:** Infinix Note 30 Pro — Helio G99, Android 14, 2400×1080 landscape
- **Proposed package name:** `com.lo.blacksouls2`
- **Status:** see [STATUS.md](STATUS.md)

## Gates

- **Gate A** — Repo bootstrap, environment setup, network tests (current).
- **Gate B** — RGSS3 runtime research for Android.
- *(further gates to be defined by the coordinator)*

## No game assets in this repo

This repository contains **only** scripts, status notes, and documentation.
No game files, decrypted output, keystores, or ZIP archives are ever
committed here — `.gitignore` blocks them. Game files stay on the local
laptop / staging area.

## GitHub is FREE ONLY

> GitHub usage for this project must be **100% free, no payments at all**:
> public repo only, standard free runners for public repos, no private repo,
> no paid/larger runners, no paid add-ons or features. If a step could incur
> cost, it is not done — it is recorded as a blocker with a free alternative.
> Full rule in [STATUS.md](STATUS.md).

## Setup

On a fresh Ubuntu VM:

```bash
bash vm-setup.sh
```

This installs git, gh, python3, ruby, cmake/ninja/meson, OpenJDK 17, rsync,
unzip, curl, and xvfb, then verifies versions. It contains no credentials
and no laptop network details.
