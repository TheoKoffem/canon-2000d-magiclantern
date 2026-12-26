#!/usr/bin/env bash
# Regenerates patches/ from your working trees in magiclantern_simplified/ and qemu-eos/
# without modifying either repository's real git index.
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
mkdir -p "$ROOT_DIR/patches"

(
    cd "$ROOT_DIR/magiclantern_simplified"
    TMP_IDX="$(mktemp /tmp/ml_export.XXXXXX)"
    trap 'rm -f "$TMP_IDX"' EXIT
    cp .git/index "$TMP_IDX"
    GIT_INDEX_FILE="$TMP_IDX" git add -N $(find platform/2000D.121 -type f -not -path "*/build/*")
    GIT_INDEX_FILE="$TMP_IDX" git diff --binary HEAD -- \
        doc/menuindex.py doc/mkdoc-cam.py doc/ug-template-cam.tex \
        src/edmac-memcpy.c src/fps-engio.c src/fw-signature.h src/raw.c src/tasks.h src/tweaks.c src/zebra.c \
        platform/2000D.121 \
        ':!platform/2000D.121/build' \
        > "$ROOT_DIR/patches/magiclantern_simplified-2000D-1.2.1.patch"
)

(
    cd "$ROOT_DIR/qemu-eos"
    TMP_IDX="$(mktemp /tmp/qemu_export.XXXXXX)"
    trap 'rm -f "$TMP_IDX"' EXIT
    cp .git/index "$TMP_IDX"
    GIT_INDEX_FILE="$TMP_IDX" git add -N magiclantern/cam_config/2000D/debugmsg.gdb
    GIT_INDEX_FILE="$TMP_IDX" git diff --binary HEAD -- \
        hw/eos/engine.c hw/eos/eos.c hw/eos/model_list.c hw/eos/model_list.h hw/eos/mpu.c \
        magiclantern/cam_config/2000D/debugmsg.gdb \
        > "$ROOT_DIR/patches/qemu-eos-2000D.patch"
)

ls -lh "$ROOT_DIR/patches/"
