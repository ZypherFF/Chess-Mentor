#!/usr/bin/env bash
# Baixa o Stockfish oficial para Android (ARM64) e o coloca no APK como libstockfish.so.
# O Android só deixa executar binários que vêm em nativeLibraryDir, por isso o nome "lib*.so".
set -euo pipefail

VERSION="${1:-sf_17.1}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DEST="$ROOT/app/src/main/jniLibs/arm64-v8a"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

URL="https://github.com/official-stockfish/Stockfish/releases/download/$VERSION/stockfish-android-armv8.tar"
echo "Baixando $URL"
curl -fSL -o "$TMP/sf.tar" "$URL"
tar -xf "$TMP/sf.tar" -C "$TMP"
mkdir -p "$DEST"
cp "$TMP/stockfish/stockfish-android-armv8" "$DEST/libstockfish.so"
chmod +x "$DEST/libstockfish.so"
echo "Stockfish instalado em $DEST/libstockfish.so"
