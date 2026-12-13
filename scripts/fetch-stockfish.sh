#!/usr/bin/env bash
# Downloads the official Android (ARM64) Stockfish and places it in the APK as libstockfish.so.
# Android only runs binaries from nativeLibraryDir, hence the "lib*.so" name.
set -euo pipefail

VERSION="${1:-sf_17.1}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DEST="$ROOT/app/src/main/jniLibs/arm64-v8a"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

URL="https://github.com/official-stockfish/Stockfish/releases/download/$VERSION/stockfish-android-armv8.tar"
echo "Downloading $URL"
curl -fSL -o "$TMP/sf.tar" "$URL"
tar -xf "$TMP/sf.tar" -C "$TMP"
mkdir -p "$DEST"
cp "$TMP/stockfish/stockfish-android-armv8" "$DEST/libstockfish.so"
chmod +x "$DEST/libstockfish.so"
echo "Stockfish installed at $DEST/libstockfish.so"
