#!/usr/bin/env bash
# tools/vm-setup.sh — Restore the BLACK SOULS II Android porting environment
# from zero (host tools only).
#
# Run on a fresh Ubuntu VM (tested target: Ubuntu 24.04 LTS):
#   bash tools/vm-setup.sh
#
# What it does:
#   1. Installs all apt packages needed for the porting workflow
#      (git, GitHub CLI, Python 3, Ruby, CMake/Ninja/Meson, OpenJDK 17,
#      build-essential, autoconf, automake, libtool, pkg-config, bison,
#      rsync, unzip, curl, xvfb).
#   2. Verifies each tool's version.
#   3. Prints the next steps.
#
# What it does NOT do (by design):
#   - It does NOT install the Android SDK / NDK (large, ~1 GB). Install
#     them separately: SDK platform android-33 + build-tools 33.0.0, and
#     NDK 23.1.7779620 (the NDK AGP 7.3.1 uses by default). See README.md.
#   - It does NOT contain any laptop IP, hostname, username, SSH key,
#     token, or credential. The SSH wrapper to the Windows laptop
#     (~/workspace/tools/ssh_evox.sh) is NOT in this repo and must be
#     set up separately by the user.
#   - It does NOT clone any game files. Game assets are never in this repo.
#
# Idempotent: safe to re-run. Uses `set -euo pipefail`.
# Requires: sudo access and network access to Ubuntu apt mirrors.
# Cost: $0 — only free apt packages and free GitHub (public repo,
# standard free runners). No paid GitHub feature is used anywhere.

set -euo pipefail

echo "=== BLACK SOULS II Android port — tools/vm-setup.sh ==="
echo "Date: $(date -u +%Y-%m-%dT%H:%M:%SZ)"
echo "Host: $(hostname) | OS: $(grep PRETTY_NAME /etc/os-release 2>/dev/null || echo unknown)"

echo "--- Updating apt index ---"
sudo apt-get update -y

echo "--- Installing packages ---"
# git + gh: repo access
# python3: helper scripts (translation tools, RGSS3A packer)
# ruby-full: RPG Maker VX Ace tooling (Marshal parsing runs under Python,
#   but Ruby is needed by the native build's Ruby extension step)
# build-essential, autoconf, automake, libtool, pkg-config, bison, cmake:
#   native build (mkxp-z dependencies, Ruby, OpenSSL)
# openjdk-17-jdk: Android build tooling (Gradle/Android SDK need a JDK)
# rsync, unzip, curl: file transfer / archives / downloads
# xvfb: headless X server for tools that need a display
sudo apt-get install -y \
  git gh python3 python3-pip \
  ruby-full \
  build-essential autoconf automake libtool pkg-config bison \
  cmake ninja-build meson \
  openjdk-17-jdk \
  rsync unzip curl \
  xvfb

echo "--- Verifying versions ---"
git --version
gh --version | head -n 1
python3 --version
ruby --version
cmake --version | head -n 1
ninja --version
meson --version
java -version 2>&1 | head -n 1
rsync --version | head -n 1
unzip -v | head -n 1
curl --version | head -n 1
Xvfb -help 2>&1 | head -n 1 || true

echo "--- Disk / memory ---"
df -h ~ | tail -n 1
free -h | head -n 2

echo "=== tools/vm-setup.sh DONE ==="
echo "Next steps (see README.md):"
echo "  1. Install the Android SDK (platform android-33, build-tools 33.0.0)"
echo "     and NDK 23.1.7779620."
echo "  2. cd app/jni && sh get_deps.sh   (downloads the 14 native deps)"
echo "  3. make per ABI (see README.md — HOST/TARGET via environment,"
echo "     toolchain-shim/as first on PATH), then ./gradlew assembleDebug."
echo "  4. GitHub usage for this project is FREE ONLY: public repo,"
echo "     standard free runners, no paid features."
