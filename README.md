# Canon EOS 2000D (`1.2.1`) - Magic Lantern Port

A **Magic Lantern** port and reverse-engineering workspace for the **Canon EOS 2000D** (**Rebel T7 / Kiss X90**), firmware **`1.2.1`**.

Magic Lantern is **booting and running on physical Canon EOS 2000D `1.2.1` hardware**, with verified active stubs, Live View overlays, Expo/White Balance/Bracketing/Bulb/Focus menus (`CONFIG_PROP_REQUEST_CHANGE`), in-camera help pages, and a zero-UI **Clean HDMI** mode (`Display → Clear overlays → No UI (HDMI)`).

- **Full feature & TODO tracker:** [notes/2000D_FEATURE_STATUS.md](notes/2000D_FEATURE_STATUS.md)
- **Reverse-engineering log (addresses, stubs, dumps):** [notes/2000D_RE_LOG.md](notes/2000D_RE_LOG.md)

> **Warnings  
> - Experimental Port:** Running custom firmware carries risk. This port is built strictly for **Canon EOS 2000D firmware `1.2.1`**. **Do NOT run it on firmware `1.3.0`** (factory-installed on late-2024+ bodies) or any other firmware version, and never downgrade a factory `1.3.0` camera.
> - This is very much a "Vibecoded AI project", I am not an expert in any way, reverse engineering a Canon Camera. Some things will not work, or might not have been implemented yet. This project has only been tested on a single 2000D camera.
---

## Repository Structure

```text
canon-2000d-magiclantern/
├── patches/
│   ├── magiclantern_simplified-2000D-1.2.1.patch   # Full 2000D.121 port + Clean HDMI + Python 3 doc fixes
│   └── qemu-eos-2000D.patch                        # 2000D machine & GDB config for qemu-eos
├── scripts/
│   ├── setup_dev.sh                                # Clones pinned upstream repos & applies patches
│   └── export_patches.sh                           # Refreshes patches/ from local working trees
├── smoke_test/
│   ├── led_blink.S                                 # 108-byte ARMv5TE LED-blink hardware smoke test
│   └── Makefile
├── ghidra/
│   ├── README.md                                   # Ghidra 12.2 + OpenJDK 25 setup instructions
│   └── scripts/SetupCanon2000D.java                # Headless ROM1/RAM/MMIO/stubs import script
├── dumps/
│   └── README.md                                   # Place local ROM1.BIN / CCF26121.FIR here (gitignored)
└── notes/
    ├── 2000D_FEATURE_STATUS.md                     # Implemented vs. pending features
    └── 2000D_RE_LOG.md                             # Detailed RE findings and verification log
```

*(Upstream clones `magiclantern_simplified/`, `qemu-eos/`, build outputs, QEMU disk images, Ghidra databases, and proprietary Canon firmware dumps are all excluded by `.gitignore`.)*

---

## 1. Setting Up Magic Lantern on a New Canon EOS 2000D

### Prerequisites
1. **Verify exact firmware version:** Open Canon's **Menu → Firmware Ver.** and confirm it reads **`1.2.1`**.
   - If your camera is on an older version (e.g. `1.0.2` / `1.1.0`), update to official Canon `1.2.1` (`CCF26121.FIR`) first.
   - If your camera shipped with **`1.3.0`**, stop - `2000D.121` will not run on `1.3.0`.
2. **SD card:** Use a dedicated **≤ 32 GB SDHC card** formatted as **FAT32 inside the camera** (some older Canon bootloaders have quirks booting `AUTOEXEC.BIN` from exFAT cards).
3. **Full battery** and a **Mini-USB cable** to connect the camera to your computer.
4. **Built release files:** Build `magiclantern.zip` (and optionally `smoke_test/autoexec.bin`) using Section 2 below - **always built with `CONFIG_QEMU=n`**.

### Step 1: Enable the Camera Bootflag (`BOOTDISK`) Over USB
You do **not** need a custom `.FIR` installer. Canon 2000D `1.2.1` exposes `EnableBootDisk` over USB/PTP natively:

1. Download **`mlinstall`** from <https://github.com/petabyt/mlinstall> (Linux, macOS, or Windows).
2. Connect the powered-on 2000D via USB (close any app holding the camera, e.g. `gvfs-gphoto2-volume-monitor` on Linux or EOS Utility on Windows).
3. Read the camera info in `mlinstall` and confirm it reports firmware **`1.2.1`**.
4. Click **Enable Boot Disk** (invokes Canon's native `EnableBootDisk` eventproc, flipping the internal `BOOTDISK` flag at `0xF8000004`).
   - This does **not** modify flash ROM. Non-bootable SD cards still boot stock Canon firmware normally, and you can revert anytime with `DisableBootDisk`.

### Step 2: Make the SD Card Bootable
1. Format the ≤ 32 GB SD card **in the camera** (FAT32).
2. Insert the card into your computer's card reader and write the **`EOS_DEVELOP`** and **`BOOTDISK`** bootsector flags using either:
   - **`mlinstall`** (Write card boot flags), **or**
   - The included Python script (Linux):
     ```bash
     # Replace /dev/sdX1 with your SD card's partition (check with lsblk!)
     sudo python3 magiclantern_simplified/tools/card-flags/edit_card_flags.py \
         --eos-develop --bootdisk /dev/sdX1
     ```

### Step 3: (Optional, but recommmended) Run the LED-Blink Smoke Test First
Before booting full Magic Lantern on a fresh camera/card, verify the boot chain safely:
1. Build the 108-byte smoke test (`cd smoke_test && make`) and copy `smoke_test/autoexec.bin` to the root of the SD card as `Autoexec.bin`.
2. Insert the card and power on - you should see **5 distinct blinks of the card access LED**, followed by the normal Canon firmware booting up.

### Step 4: Install Magic Lantern
1. Extract `magiclantern.zip` from the releases page, to the **root** of the same boot-flagged FAT32 SD card (overwriting the smoke-test `AUTOEXEC.BIN`), so the card root contains `autoexec.bin` and `ML/`.
2. Safely unmount, insert into the camera, and power on.
   - **If anything freezes or stays black:** Pull the battery. Removing the SD card (or deleting `autoexec.bin`) always boots stock Canon firmware cleanly.

### Basic Controls & Clean HDMI
- **Open Magic Lantern menu:** Press **Delete / Trash**
- **In-camera help:** Press **DISP** while an item is highlighted
- **Zero-UI Clean HDMI output:** Enter **Live View** → open ML menu → **Display → Clear overlays → `No UI (HDMI)`** (hides all Canon UI including focus boxes during/after autofocus and recording; opening the ML menu or exiting Live View automatically restores UI).
- **Focus-box-only hide (keeps Canon info bars):** **Prefs → Focus box settings → Display → `Hide (Clean HDMI)`**.

---

## 2. Setting Up the Development Environment

Tested on **Debian 13 (Trixie, x86_64)**.

### Step 1: Install Linux Dependencies
```bash
sudo apt update
sudo apt install -y \
    git \
    build-essential \
    gcc-arm-none-eabi \
    binutils-arm-none-eabi \
    libnewlib-arm-none-eabi \
    gdb-multiarch \
    python3 \
    python3-pip \
    python3-venv \
    python3-docutils \
    python3-numpy \
    python3-pil \
    pkg-config \
    libglib2.0-dev \
    libpixman-1-dev \
    libgtk-3-dev \
    zlib1g-dev \
    flex \
    bison \
    zip \
    unzip \
    mtools \
    parted \
    dosfstools \
    binwalk \
    openjdk-25-jdk
```

*(Optional, only needed if rebuilding the 154 in-camera help pages from LaTeX/RST source: `texlive-latex-base texlive-latex-extra pandoc poppler-utils ruby`.)*

### Step 2: Clone Upstream Repos & Apply 2000D Patches
```bash
./scripts/setup_dev.sh
```

This clones the pinned commits of `reticulatedpines/magiclantern_simplified` and `reticulatedpines/qemu-eos` and applies both patches from `patches/`.

### Step 3: Build Magic Lantern

**For physical 2000D hardware (ALWAYS use `CONFIG_QEMU=n`):**
```bash
cd magiclantern_simplified/platform/2000D.121
make clean
make CONFIG_QEMU=n -j$(nproc)
```
Outputs:
- `build/autoexec.bin`
- `build/magiclantern.zip`

> **Important:** Never run a `CONFIG_QEMU=y` build on a physical camera (`src/qemu-util.h` explicitly warns that QEMU builds will not run on hardware). Always run `make clean` when switching between `CONFIG_QEMU=n` and `CONFIG_QEMU=y`.

**For `qemu-eos` debugging (with QEMU semihosting logs & SD image):**
```bash
cd magiclantern_simplified/platform/2000D.121
make clean
make CONFIG_QEMU=y -j$(nproc)
make CONFIG_QEMU=y disk_image
```

**LED-blink smoke test:**
```bash
cd smoke_test
make
```

### Step 4: Build & Run `qemu-eos` (Optional, Requires Your Own `ROM1.BIN`)
1. Dump `ROM0.BIN`, `ROM1.BIN`, and `RESCUE.LOG` from your own camera (see [dumps/README.md](dumps/README.md)) and place them in `dumps/`.
2. Symlink `ROM1.BIN` into `roms/`:
   ```bash
   mkdir -p roms/2000D/121
   ln -sf "$(pwd)/dumps/ROM1.BIN" roms/2000D/ROM1.BIN
   ln -sf "$(pwd)/dumps/ROM1.BIN" roms/2000D/121/ROM1.BIN
   ```
3. Build `qemu-eos` out-of-tree:
   ```bash
   cd qemu-eos-build
   ../qemu-eos/configure \
       --target-list=arm-softmmu \
       --enable-plugins \
       --disable-docs \
       --enable-vnc \
       --enable-gtk \
       --disable-vte \
       --disable-werror
   make -j$(nproc)
   make plugins
   cp tests/plugin/libmagiclantern.so arm-softmmu/plugins/
   ```
4. Launch the 2000D machine with a bootable SD image (and a dummy `cf.qcow2` image in `roms/`):
   ```bash
   QEMU_EOS_WORKDIR="$(pwd)/roms" \
     ./qemu-eos-build/arm-softmmu/qemu-system-arm \
     -M 2000D,firmware=boot=1 \
     -drive if=sd,format=qcow2,file=magiclantern_simplified/platform/2000D.121/build/sd.qcow2 \
     -drive if=ide,format=qcow2,file=roms/cf.qcow2
   ```

### Step 5: Ghidra Static Analysis (Optional)
Download **Ghidra 12.2+** from <https://github.com/NationalSecurityAgency/ghidra/releases> (requires `openjdk-25-jdk`) and follow [ghidra/README.md](ghidra/README.md) to import `dumps/ROM1.BIN` and run `ghidra/scripts/SetupCanon2000D.java`.
