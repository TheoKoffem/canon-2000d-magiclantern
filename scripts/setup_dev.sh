#!/usr/bin/env bash
# Clones upstream Magic Lantern (magiclantern_simplified) and qemu-eos at the
# pinned base commits and applies the Canon EOS 2000D (FW 1.2.1) patches.
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

ML_REPO="https://github.com/reticulatedpines/magiclantern_simplified.git"
ML_COMMIT="142472e95054d73640f50789ac0fd66325499d82"
ML_PATCH="$ROOT_DIR/patches/magiclantern_simplified-2000D-1.2.1.patch"

QEMU_REPO="https://github.com/reticulatedpines/qemu-eos.git"
QEMU_COMMIT="4b667a1d3c08ab7a55835d15ddbd884fa754946d"
QEMU_PATCH="$ROOT_DIR/patches/qemu-eos-2000D.patch"

if [ ! -d "$ROOT_DIR/magiclantern_simplified" ]; then
    echo "==> Cloning magiclantern_simplified..."
    git clone "$ML_REPO" "$ROOT_DIR/magiclantern_simplified"
    git -C "$ROOT_DIR/magiclantern_simplified" checkout "$ML_COMMIT"
    echo "==> Applying 2000D 1.2.1 patch to magiclantern_simplified..."
    git -C "$ROOT_DIR/magiclantern_simplified" apply "$ML_PATCH"
else
    echo "==> magiclantern_simplified/ already exists, skipping clone/patch."
fi

if [ ! -d "$ROOT_DIR/qemu-eos" ]; then
    echo "==> Cloning qemu-eos..."
    git clone --branch qemu-eos-v4.2.1 "$QEMU_REPO" "$ROOT_DIR/qemu-eos"
    git -C "$ROOT_DIR/qemu-eos" checkout "$QEMU_COMMIT"
    echo "==> Applying 2000D patch to qemu-eos..."
    git -C "$ROOT_DIR/qemu-eos" apply "$QEMU_PATCH"
else
    echo "==> qemu-eos/ already exists, skipping clone/patch."
fi

mkdir -p "$ROOT_DIR/qemu-eos-build" "$ROOT_DIR/roms/2000D/121" "$ROOT_DIR/sdcard"

echo ""
echo "Done! Next steps:"
echo "  1. Build Magic Lantern for hardware (NEVER use CONFIG_QEMU=y for real cameras):"
echo "       cd magiclantern_simplified/platform/2000D.121 && make CONFIG_QEMU=n -j\$(nproc)"
echo "  2. Build smoke-test LED blink binary:"
echo "       cd smoke_test && make"
echo "  3. (Optional) Place your dumped ROM1.BIN in dumps/ and symlink it into roms/2000D/ for QEMU."
