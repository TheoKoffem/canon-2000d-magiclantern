# Canon EOS 2000D (`K432`, FW `1.2.1`) — Magic Lantern Feature Status

Complete overview of implemented, enabled (needs hardware test), not-yet-implemented, and hardware-inapplicable features for the `2000D.121` port.

- **Current hardware build:** `magiclantern_simplified/platform/2000D.121/build/autoexec.bin` (`442,304` bytes, `CONFIG_QEMU=n`, SHA-256 `258fcdb40f746ae1b403ac9a71777af569c7d91592e043186ab3fd428bde304f`)
- **Current package:** `magiclantern_simplified/platform/2000D.121/build/magiclantern.zip` (`4,054,079` bytes, SHA-256 `65494e29e8dfadd30fc74f5e55d15737de23d444a8ed397967e7c979e76a5a21`)
- **Detailed RE log:** [2000D_RE_LOG.md](2000D_RE_LOG.md)
- **Physical dump baseline:** `dumps/ROM1.BIN`, `dumps/RESCUE.LOG` (`FIR=0 BOOT=0` at dump time), stock `dumps/CCF26121.FIR` (kept untouched)

---

## Status Legend
- **Verified on HW** — tested and confirmed working on the physical Canon 2000D `1.2.1`
- **Implemented (test on HW)** — compiled into `autoexec.bin` and QEMU-verified; awaiting full verification on physical hardware
- **Partial / Uncalibrated** — enabled or partially wired, but relies on placeholder calibration or incomplete hooks
- **Not implemented / Disabled** — intentionally disabled or blocked on missing RE/calibration
- **N/A (Hardware)** — hardware feature not present on the Canon EOS 2000D

---

## 1. Core Platform & Bootloader

| Item | Status | Notes |
| :--- | :--- | :--- |
| Bootflag activation without `.FIR` | **Verified on HW** | USB/PTP `EnableBootDisk` (`0xFE11F968`, writes `-1` to `0xF8000004`) via `mlinstall`; SD card flagged with `EOS_DEVELOP` + `BOOTDISK` (FAT32) |
| Minimal LED-blink smoke test (`smoke_test/autoexec.bin`) | **Verified on HW** | 108 bytes, 5 card LED blinks (`0xC022D1E0`: `0x93D800`/`0x83DC00`) + clean handoff to `0xFE0C0000` |
| Full Magic Lantern boot (`CONFIG_QEMU=n`) | **Verified on HW** | Boots via `boot-d45-ch.c` (`HIJACK_CACHE_HACK`, `RESTARTSTART=0xC80000`) on physical 2000D `1.2.1` |
| Active `stubs.S` entries | **Implemented (verified in ROM1)** | 100% of active stubs used by the build are verified against `ROM1.BIN` (only 3 unused stubs remain `TODO`) |
| `EVF_STATE` sync (`CONFIG_EVF_STATE_SYNC`) | **Implemented (test on HW)** | `EVF_STATE = 0x37890` verified in QEMU |
| `LiveViewApp_handler` relocation (`CONFIG_LVAPP_HACK_RELOC`) | **Implemented (test on HW)** | Relocates handler to RAM and patches `BL JudgeBottomInfoDispTimerState` to `mov r0, #0` |
| `CONFIG_RESTORE_AFTER_FORMAT` | **Implemented (test on HW)** | Both `DIALOG_MnCardFormatBegin` (`0x46404 + 4`) and `DIALOG_MnCardFormatExecute` (`0x49D68 + 4`) verified in `ROM1.BIN`; `sd_device` (`0x490F8`) & `fsuDecodePartitionTable` (`0xFE544FC8`) verified |
| `CONFIG_PROP_REQUEST_CHANGE` | **Implemented (test on HW)** | Property IDs verified against `ROM1.BIN` PTP table (`0xFE8CF50C..0xFE8CF7E4`); runtime length checks active in `src/property.c` |
| In-camera Help (`ML/doc/*.bmh`) | **Implemented (test on HW)** | 154 pages + `menuidx.dat` built from source and bundled in `magiclantern.zip` |
| Crash logging (`CONFIG_CRASH_LOG`) | **Implemented (test on HW)** | `DRYOS_ASSERT_HANDLER = 0x35890` verified |
| `.FIR` installer (`ML-SETUP.FIR`) | **Not implemented** | `dumper/build_fir.py` is not publicly included in `magiclantern_simplified`; USB `EnableBootDisk` + `AUTOEXEC.BIN` is used instead |
| FW `1.3.0` support (`2000D.130`) | **Not implemented** | Requires a `1.3.0` `ROM1.BIN` dump; never run `2000D.121` on `1.3.0` |

---

## 2. Clean HDMI & Focus Box

| Feature | Status | Notes |
| :--- | :--- | :--- |
| `Display → Clear overlays → No UI (HDMI)` (`clearscreen == 5`) | **Implemented (test on HW)** | Mutes entire `LCD_Palette` (`0x536A0`, `2×256×3` words verified at `0xFE117F0C`) via `bmp_off()` in LiveView even during/after AF and recording; re-applies every 100 ms; restores UI via `bmp_on()` in ML menu and outside LiveView |
| `Prefs → Focus box settings → Display → Hide (Clean HDMI)` | **Partial (AF box persisted in earlier build)** | Earlier build (before adding `SetLvAfFrameColorToWinSystem`) still showed the focus box after AF. Latest build adds `0xFE5BA9F8` (`SetLvAfFrameColorToWinSystem`) alongside `0xFE5BA21C`, `0xFE5BC524`, `0xFE5BCCDC`, `0xFE5BD304` — retest on HW |
| `Display → Clear overlays` (`HalfShutter`, `WhenIdle`, `Always`, `Recording`) | **Implemented (test on HW)** | Standard ML overlay clearing modes |
| `FEATURE_FORCE_HDMI_VGA` | **Not implemented / Disabled** | `#undef` in `features.h` pending HDMI cable testing (`ChangeHDMIOutputSizeToFULLHD`/`VGA` stubs are verified) |
| `HOTPLUG_VIDEO_OUT_*` | **N/A / Not present** | Not present on 1300D/2000D (`taskHotPlug` differs from older DIGIC 4/5) |

---

## 3. Implemented & Enabled Features (Compiled in `autoexec.bin`)

Defined via `#define CONFIG_PROP_REQUEST_CHANGE` + `#include "all_features.h"` in `platform/2000D.121/features.h`.

### Expo Menu
- `FEATURE_EXPO_ISO_DIGIC`
- `FEATURE_WHITE_BALANCE` (Kelvin WB / WBShift)
- `FEATURE_EXPO_ISO`
- `FEATURE_EXPO_SHUTTER`
- `FEATURE_EXPO_APERTURE`
- `FEATURE_PICSTYLE` & `FEATURE_REC_PICSTYLE`
- `FEATURE_EXPO_LOCK`
- `FEATURE_EXPO_PRESET`
- `FEATURE_EXPO_OVERRIDE`
- *(Note: `CONFIG_EXPSIM` is not enabled in `internals.h`, so `FEATURE_EXPSIM` and `FEATURE_LV_ZOOM_AUTO_EXPOSURE` are excluded.)*

### Overlay Menu
- `FEATURE_GLOBAL_DRAW`
- `FEATURE_ZEBRA` & `FEATURE_ZEBRA_FAST`
- `FEATURE_FOCUS_PEAK`
- `FEATURE_MAGIC_ZOOM` & `FEATURE_MAGIC_ZOOM_FULL_SCREEN`
- `FEATURE_CROPMARKS`
- `FEATURE_GHOST_IMAGE`
- `FEATURE_SPOTMETER`
- `FEATURE_FALSE_COLOR`
- `FEATURE_HISTOGRAM`
- `FEATURE_WAVEFORM`
- `FEATURE_VECTORSCOPE`
- `FEATURE_OVERLAYS_IN_PLAYBACK_MODE`
- `FEATURE_RAW_HISTOGRAM`, `FEATURE_RAW_SPOTMETER`, `FEATURE_RAW_ZEBRAS` — **Partial / Uncalibrated** (`CONFIG_RAW_PHOTO` is enabled, but `src/raw.c` still uses temporary `1300D` matrix/dynamic range/crop margins)

### Movie Menu
- `FEATURE_NITRATE` (bitrate control — `mvr_config=0x38A3C`, `mvrFixQScale`, `mvrSetDefQScale`, `mvrSetFullHDOptSize`, `mvrSetGopOptSizeFULLHD`, `MVR_FRAME_NUMBER=+0x1F8`, `MVR_BYTES_WRITTEN=+0x128` all verified in `ROM1.BIN`)
- `FEATURE_REC_INDICATOR`
- `FEATURE_MOVIE_LOGGING`
- `FEATURE_MOVIE_RESTART`
- `FEATURE_REC_NOTIFY`
- `FEATURE_MOVIE_REC_KEY`
- `FEATURE_FORCE_LIVEVIEW`
- `FEATURE_SHUTTER_LOCK`
- `FEATURE_IMAGE_EFFECTS`
- `FEATURE_VIGNETTING_CORRECTION`

### Shoot Menu
- `FEATURE_HDR_BRACKETING`
- `FEATURE_INTERVALOMETER`
- `FEATURE_BULB_TIMER` & `FEATURE_BULB_TIMER_SHOW_PREVIOUS_PIC`
- `FEATURE_MOTION_DETECT`
- `FEATURE_FLASH_TWEAKS` & `FEATURE_FLASH_NOFLASH`
- `FEATURE_SNAP_SIM`

### Focus Menu
- `FEATURE_FOLLOW_FOCUS`
- `FEATURE_RACK_FOCUS`
- `FEATURE_FOCUS_STACKING`
- `FEATURE_AF_PATTERNS`

### Display Menu
- `FEATURE_DIGIC_FOCUS_PEAKING`
- `FEATURE_LV_BRIGHTNESS_CONTRAST`
- `FEATURE_LV_SATURATION`
- `FEATURE_LV_CRAZY_COLORS`
- `FEATURE_LV_DISPLAY_GAIN` (`LVAE_DISP_GAIN` `+0x26` verified)
- `FEATURE_COLOR_SCHEME`
- `FEATURE_CLEAR_OVERLAYS` (incl. custom `No UI (HDMI)` mode)
- `FEATURE_DEFISHING_PREVIEW`
- `FEATURE_ANAMORPHIC_PREVIEW`
- `FEATURE_SCREEN_LAYOUT`
- `FEATURE_IMAGE_POSITION`
- `FEATURE_UPSIDE_DOWN`

### Prefs Menu
- `FEATURE_SET_MAINDIAL`
- `FEATURE_PLAY_EXPOSURE_FUSION`
- `FEATURE_PLAY_COMPARE_IMAGES`
- `FEATURE_PLAY_TIMELAPSE`
- `FEATURE_PLAY_EXPOSURE_ADJUST`
- `FEATURE_IMAGE_REVIEW_PLAY`
- `FEATURE_QUICK_ZOOM` (`IMGPLAY_ZOOM_LEVEL_ADDR = 0x3B050 + 12` verified)
- `FEATURE_LV_BUTTON_PROTECT`, `FEATURE_LV_BUTTON_RATE`, `FEATURE_LV_BUTTON_RATE_UPDOWN`
- `FEATURE_QUICK_ERASE`
- `FEATURE_LV_ZOOM_SETTINGS` & `FEATURE_LV_ZOOM_SHARP_CONTRAST`
- `FEATURE_LV_FOCUS_BOX_FAST`, `FEATURE_LV_FOCUS_BOX_SNAP`, `FEATURE_LV_FOCUS_BOX_AUTOHIDE`
- `FEATURE_STICKY_DOF` & `FEATURE_STICKY_HALFSHUTTER`
- `FEATURE_WARNINGS_FOR_BAD_SETTINGS`
- `FEATURE_POWERSAVE_LIVEVIEW`
- `FEATURE_LV_DISPLAY_PRESETS`
- `FEATURE_FLEXINFO`

### Debug Menu
- `FEATURE_SCREENSHOT`
- `FEATURE_DONT_CLICK_ME`
- `FEATURE_SHOW_TASKS`, `FEATURE_SHOW_CPU_USAGE`, `FEATURE_SHOW_GUI_EVENTS` (`CONFIG_TSKMON`)
- `FEATURE_SHOW_IMAGE_BUFFERS_INFO`
- `FEATURE_SHOW_FREE_MEMORY` (`MALLOC_STRUCT_ADDR = 0x65DE0` verified)
- `FEATURE_SHOW_SHUTTER_COUNT`
- `FEATURE_SHOW_CMOS_TEMPERATURE`
- `FEATURE_SHOW_EDMAC_INFO`

---

## 4. Not Implemented / Disabled Yet

### Blocked on Missing `ROM1.BIN` / Runtime Calibration Addresses

| Missing Address / Constant | Unlocks | Current State |
| :--- | :--- | :--- |
| `VIDEO_PARAMETERS_SRC_3` (`FRAME_ISO`, `FRAME_SHUTTER`, `FRAME_APERTURE`, `FRAME_SHUTTER_TIMER`, `FRAME_BV`) | `CONFIG_FRAME_ISO_OVERRIDE`, `CONFIG_FRAME_SHUTTER_OVERRIDE`, `FEATURE_HDR_VIDEO`, `FEATURE_GRADUAL_EXPOSURE`, `FEATURE_SHUTTER_FINE_TUNING`, `FEATURE_FPS_OVERRIDE`, `FEATURE_FPS_RAMPING` | Commented out in `consts.h` (old `0x6A95C` had 0 refs in `ROM1.BIN`) |
| `FOCUS_CONFIRMATION` (2000D `focusinfo` struct is `0x36E24`, byte table `0x5B3CC`) | `FEATURE_TRAP_FOCUS` | Set to `0`; `FEATURE_TRAP_FOCUS` `#undef` in `features.h` |
| `ISO_ADJUSTMENT_ACTIVE` | Idle powersave wakeup during ISO change; full `LV_BOTTOM_BAR_DISPLAYED` | Commented out in `consts.h` (old `0x3830C` had 0 refs in `ROM1.BIN`) |
| `IMGPLAY_ZOOM_POS_X` / `IMGPLAY_ZOOM_POS_Y` | Playback zoom center tracking (`tweaks.c`) | Commented out in `consts.h` (old `0x6FCC4` had 0 refs in `ROM1.BIN`; `tweaks.c` writes to it) |
| `FRAME_SHUTTER_BLANKING_ZOOM` / `NOZOOM` (`0x40481B20`/`0x40481B24`) | Accurate shutter override / FPS ramping | Unverified on real hardware |
| `MVR_BUFFER_USAGE` | Real movie buffer usage meter | Hardcoded to `70` (placeholder) |
| `YUV422_LV_BUFFER_1/2/3`, `YUV422_HD_BUFFER_1..5` | Verified buffer cycling | Still using `1300D`/legacy values (`YUV422_LV_BUFFER_DISPLAY_ADDR` `0x318CC` verified in QEMU) |

### RAW LiveView & RAW Video

| Item | Status | What's needed |
| :--- | :--- | :--- |
| `CONFIG_RAW_LIVEVIEW` | **Disabled** | Enable in `internals.h` and verify on physical camera |
| `CONFIG_EDMAC_RAW_SLURP` | **Disabled** | Verify EDMAC raw channel and timing on physical camera |
| 24MP sensor calibration in `src/raw.c` | **Placeholder** | Currently borrows `1300D` `CAM_COLORMATRIX1`, `dynamic_ranges[]`, and LV `skip_left`/`skip_top` crop margins — needs a real 24MP (`6000×4000` / `6000×3368`) raw dump from the camera |
| Modules: `raw_video`, `crop_rec`, `lv_rec`, `dual_iso`, `silent`, `raw_twk` | **Not included** | Only `arkanoid` is in `modules.included` right now; SD card write bandwidth also limits sustained raw video resolution/FPS |

### Audio & Beeps

| Item | Status | What's needed |
| :--- | :--- | :--- |
| `CONFIG_AUDIO_CONTROLS` (`FEATURE_ANALOG_GAIN`, `DIGITAL_GAIN`, `AGC_TOGGLE`, `WIND_FILTER`, `INPUT_SOURCE`, `MIC_POWER`, `HEADPHONE_*`) | **Disabled** | 2000D uses a **pointer-based** AudioIC serial API (`_audio_ic_write` `0xFE2B36F4` takes `uint32_t *cmds_neg1_term`, not a single value) — needs a wrapper/adaptation |
| `FEATURE_AUDIO_METERS` | **Disabled** | `#undef` in `features.h` until ASIF DMA is tested on physical hardware (`sounddev` & ASIF stubs are verified) |
| `FEATURE_WAV_RECORDING`, `FEATURE_FPS_WAV_RECORD`, `FEATURE_VOICE_TAGS`, `FEATURE_AUDIO_REMOTE_SHOT` | **Disabled** | Depend on audio controls / physical audio testing |
| `CONFIG_BEEP` / `FEATURE_BEEP` | **Disabled** | `#undef` in `internals.h` (ASIF DMA stubs are verified; needs hardware test) |

### Other Disabled / Unverified Items
- **`CONFIG_EXPSIM`** (`FEATURE_EXPSIM`, `FEATURE_LV_ZOOM_AUTO_EXPOSURE`) — commented out in `internals.h`
- **`FEATURE_FORCE_HDMI_VGA`** — `#undef` pending HDMI hardware test
- **`CONFIG_ADDITIONAL_VERSION`** — `#undef` (`additional_version` stub `0x67430` unused/unverified)
- **`CONFIG_AUTOBACKUP_ROM`** — `#undef` (ROM already dumped)
- **`FEATURE_ARROW_SHORTCUTS`** — `#undef` (2000D has no `ARROW_MODE_TOGGLE_KEY`, matching `1100D`)
- **Other unused stubs in `stubs.S`:** `ptpPropSetUILock` (`0xFE1FDBE8`, DIGIC V only), `lv_path_struct` (`0x6D418`, unreferenced)
- **Unused `state-object.h` entry:** `SSS_STATE` (commented out, unused in `src/`)
- **Loadable modules (`modules.included`):** Currently only `arkanoid` is bundled; `modules/` contains `adv_int`, `autoexpo`, `crop_rec`, `deflick`, `dot_tune`, `dual_iso`, `ettr`, `file_man`, `img_name`, `lv_rec`, `pic_view`, `raw_twk`, `raw_video`, `selftest`, `silent`, `script`/`lua` (test individually before shipping)
- **Exposure/Menu tweaks:** `CONFIG_MENU_TIMEOUT_FIX` disabled (inherited `1300D` note); `CONFIG_KILL_FLICKER` disabled

### N/A (Hardware Not Present on Canon 2000D)
- `CONFIG_MLU` / `FEATURE_MLU` / `FEATURE_MLU_HANDHELD` (disabled; matching `1100D`/`1300D` — verify CFn if present)
- `CONFIG_VARIANGLE_DISPLAY` (`FEATURE_IMAGE_ORIENTATION`, `FEATURE_AUTO_MIRRORING_HACK`) — fixed LCD
- `CONFIG_LCD_SENSOR` (`FEATURE_LCD_SENSOR_REMOTE`, `FEATURE_LCD_SENSOR_SHORTCUTS`) — no proximity sensor
- `CONFIG_ELECTRONIC_LEVEL` (`FEATURE_LEVEL_INDICATOR`) — no level sensor
- `CONFIG_AUTO_BRIGHTNESS` — no ambient light sensor
- `CONFIG_BLUE_LED` — single card access LED
- `CONFIG_FULLFRAME` — APS-C sensor
- `cf_device` — SD-only camera
- `AUDIO_MONITORING_HEADPHONES_CONNECTED` — no headphone jack

---

## 5. Planned / Side Ideas
- **Cross-platform (Linux + Windows) USB/PTP manual focus controller** (deferred): Canon 2000D `1.2.1` supports `PTP_OC_CANON_DriveLens` (`0x9155`), `GetEvfImage` (`0x9153`), `DoAutoFocus` (`0x9154`), `CancelAF` (`0x9160`), and `SetZoom`/`SetZoomPosition` (`0x915A`/`0x9158`) natively over USB — pairs with `No UI (HDMI)`.
- **Future recommended ML milestones:**
  1. Verify `No UI (HDMI)` and `CONFIG_PROP_REQUEST_CHANGE` menus (Kelvin WB, Expo overrides, Bulb Timer, Bracketing, Focus) on physical hardware.
  2. Locate **`VIDEO_PARAMETERS_SRC_3`** to unlock FPS Override, HDR Video, Gradual Exposure, and Shutter Fine-Tuning.
  3. Locate **`FOCUS_CONFIRMATION`** (Trap Focus), **`ISO_ADJUSTMENT_ACTIVE`**, and **`IMGPLAY_ZOOM_POS_X`/`Y`**.
  4. Capture a real 24MP raw dump on camera to calibrate `src/raw.c` and bring up `CONFIG_RAW_LIVEVIEW`, `CONFIG_EDMAC_RAW_SLURP`, and `raw_video` / `crop_rec`.
  5. Test `CONFIG_BEEP` / `FEATURE_AUDIO_METERS` and add a pointer-based AudioIC wrapper for `CONFIG_AUDIO_CONTROLS`.
