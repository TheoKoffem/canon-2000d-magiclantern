# Canon EOS 2000D Reverse Engineering Log

Use this file to track verified addresses, hardware constants, and findings as you analyze the 2000D firmware.

## Camera & Firmware Info
- **Model:** Canon EOS 2000D / K432 (Rebel T7 / Kiss X90)
- **Processor:** DIGIC 4+ (ARMv5TE)
- **Stock Firmware Version:** `1.2.1` (`2.4.3 20(03)`)
- **Model ID (`FIRMWARE_ID_2000D`):** `0x80000432` (`0x432`)
- **DryOS Version:** `DRYOS version 2.3, release #0058+p7`
- **Serial Flash:** None (`No serial flash.` per `RESCUE.LOG`)
- **Boot Flags (at dump time):** `FIR=0 BOOT=0 RAM=-1 UPD=-1`

## ROM Dumps (`dumps/`)
| File | Size | Base Address | MD5 | SHA-256 | Notes |
| --- | --- | --- | --- | --- | --- |
| `ROM0.BIN` | 32 MiB (`0x02000000`) | `0xF8000000` | `387d96a501c80ee5a1291e6a4bbbb636` | `776ca15c7c087423135729a606fcf961f4e3f77a9bdd01113ae4f7fb69343557` | Unmapped/empty or secondary region (score 0.0 / 0.0) |
| `ROM1.BIN` | 32 MiB (`0x02000000`) | `0xFE000000` | `76a0b655ef41f52f1145565c3936f8bf` | `9d046ad807556b237301df3d780253dc4887a549d7f23e9357eb8b2be8e00690` | **Verified exact MD5 match with `RESCUE.LOG`** — main code + assets + bootloader |

## Hardware Addresses (MMIO)
- **Card LED (`CARD_LED_ADDRESS`):** `0xC022D1E0` _(verified in `ROM1.BIN` at `0xFE8A4E28`, same as `1300D`)_
- **LEDON / LEDOFF values:** `0x93D800` / `0x83DC00`

## Memory Map & Boot Constants
- **RAM Size:** `512 MiB` (`0x20000000`, verified in `qemu-eos` — accesses `0x55400000` uncached)
- `SIG_2000D_121`: `0x721365fe`
- `AUTOEXEC_BASE`: `0x800000`
- `FIR_BASE`: `0x800120`
- `MAIN_FIRMWARE_ADDR` (`ROMBASEADDR`): `0xFE0C0000` _(confirmed by `RESCUE.LOG` & `ROM1.BIN`)_
- `HIJACK_CACHE_HACK_BSS_END_ADDR`: `0xFE0C1B74` _(verified: `mov r1, #0xd00000` → patched to `0xc80000` in `qemu-eos`)_
- `HIJACK_CACHE_HACK_INITTASK_ADDR`: `0xFE0C3B34` _(verified: patched `0xFE12A098` → `my_init_task` in `qemu-eos`)_
- ROM-to-RAM data copy: `0xFEA1D47C` → `0x00001900..0x0004E118`
- DryOS BSS: `0x0004E118..0x000844A8`
- `RESTARTSTART`: `0xC80000` _(verified working in `qemu-eos`)_

## Bootloader Functions (from `RESCUE.LOG`)
- `card_bootflags`: `0x1069ec`
- `boot_read_sector`: `0x1071e0`
- `boot_write_sector`: `0x1072d8`
- `Card init`: `0x101f70`

## Core Boot & DryOS Stubs (`stubs.S`)
- `cstart`: `0xFE0C3A38` _(verified)_
- `bzero32`: `0x29898` _(verified)_
- `create_init_task`: `0x5254` _(verified)_
- `init_task`: `0xFE12A098` _(verified)_
- `DryosDebugMsg`: `0xFE11FD48` _(verified)_
- `msleep`: `0x3780` _(verified — RAM DryOS kernel matches `1300D`)_
- `task_create`: `0x38FC` _(verified — RAM DryOS kernel matches `1300D`)_
- `task_dispatch_hook`: `0x3592C` _(verified in RAM code `0x1D04`/`0x1E9C`: `blxne [0x3592C](8, prev, next)`, +8 from `1300D`'s `0x35924`!)_
- `current_task`: `0x31170` _(verified in RAM code `0x1E94`)_
- `LCD_Palette`: `0x536A0` _(verified from `InitializeBitmapDisplayDevice`)_
- `bmp_vram_info`: `0x54EA0` _(verified: `0x536A0 + 0x1800`)_
- `DISPLAY_STATEOBJ`: `0x318BC` _(verified: `0x31818 + 0xA4` at `0xFE116B80`, +4 from `1300D`'s `0x318B8`!)_
- `CURRENT_GUI_MODE`: `0x364C4` _(verified: `SetGUIRequestMode` `0x3647C + 0x48` at `0xFE14DA20`)_
- `BFNT_CHAR_CODES` / `BITMAP_OFFSET` / `BITMAP_DATA`: `0xFF23EACC` / `0xFF241A08` / `0xFF244944` _(verified, 3023 glyphs)_
- `GMT_FUNCTABLE`: `0xFE872864` _(verified in `gui_main_task` at `0xFE0CC6E4`)_
- `CancelDateTimer`: `0xFE483A9C` _(verified: fixed `menu_task` crash on `menu_open`!)_
- `FIO_*` (all 13 stubs, delta `-0x4B4` from `1300D.110`): `_FIO_OpenFile = 0xFE2A3AE8` .. `FIO_FindClose = 0xFE2A4F1C` _(verified: ML scanned & loaded modules from SD!)_
- Memory allocators: `_AllocateMemory = 0xFE1284F8`, `_FreeMemory = 0xFE1288A4`, `_malloc = 0xFE2C6BD0`, `_free = 0xFE2C6C28`, `_alloc_dma_memory = 0xFE2C254C`, `_free_dma_memory = 0xFE2C2588` _(verified)_
- Properties (`+0x30`): `_prop_request_change = 0xFE10BE44`, `prop_deliver = 0xFE10C438`, `prop_register_slave = 0xFE10C4C0`, `_prop_cleanup = 0xFE10C5E0` _(verified)_
- GUI main (`+0x2C`): `gui_main_task = 0xFE0CC4E8`, `GUI_Control = 0xFE0CC8B8`, `GUI_ChangeMode = 0xFE0CCA74`, `gui_init_end = 0xFE0CCF28`, `gui_main_struct = 0x3136C` _(verified)_
- Debug / Timers / Eventproc: `dm_names = 0x31BF8`, `dm_set_print_level = 0xFE120048`, `dm_set_store_level = 0xFE1200B0`, `call = 0xFE120C3C`, `SetHPTimerAfterNow = 0xFE1216A0`, `SetTimerAfter = 0xFE129978`, `CancelTimer = 0xFE129A48`, `dma_memcpy = 0xFE124EB0`, `vsnprintf = 0xFE2BC8C8`, `LoadCalendarFromRTC = 0xFE11B5A4` _(verified)_
- Remaining TODOs for Ghidra: `EVF_STATE`, `FOCUS_CONFIRMATION` (confirm field inside `focusinfo` `0x36E24`), `ISO_ADJUSTMENT_ACTIVE` (`0x3830C` placeholder), `LiveViewApp_handler` (and other dialog handlers), `GetCFnData`/`SetCFnData`, `dialog_redraw`/`dialog_set_property_str`, `_mpu_send`, `raw.c` 24MP sensor params.

## Step 2 Verified `consts.h` & RAM Kernel Stubs (2026-12-24)
| Macro / Stub | Old (`1300D.110`) | Verified (`2000D.121`) | Verification |
| --- | --- | --- | --- |
| `DRYOS_ASSERT_HANDLER` | `0x35888` | `0x35890` | `DebugAssert` (`0x3CBC`, lit `0x3D00`); live QEMU ML installed `0xCAF0F0` (stock `0xFE0C18FC`) |
| `MALLOC_STRUCT_ADDR` | `0x671A8` | `0x65DE0` | `_malloc` (`0xFE2C6C5C`) & `MallocInfo` (`0xFE12B598`/`0xFE12B670`); live QEMU `total_ext=0x826C0`, `used=0x40A80`, `free=263.1 KB`, `count=134` |
| `HALFSHUTTER_PRESSED` | `0x359A0 + 0x1C` | `0x359A8 + 0x1C` (`0x359C4`) | `[MC] permit LV instant` (`0xFE12C96C`); live QEMU `0 -> 1 -> 0` on `sendkey shift 800` |
| `DISPLAY_SENSOR_POWERED` | `0x359A0 + 0x18` | `0x359A8 + 0x18` (`0x359C0`) | `ForceDisableDisplay` (`0xFE12D588`, lit `0xFE12C788 = 0x359A8`) |
| `DISPLAY_ORIENTATION` | `0x31818 + 0x7C` | `0x31818 + 0x80` (`0x31898`) | `UpdateReverseTFT` (`0xFE116A0C` / `0xFE116A20`) |
| `YUV422_LV_BUFFER_DISPLAY_ADDR` | `0x318C8` | `0x318CC` | Live QEMU `0x40D07800` |
| `WINSYS_BMP_DIRTY_BIT_NEG` | `0x3DBAC + 0x2C` | `0x3DA64 + 0x2C` (`0x3DA90`) | `0xFE40F00C` (lit `0xFE40EC20 = 0x3DA64`, sem `+0x20`, dirty flag `+0x2C`) |
| `LV_BOTTOM_BAR_STATE` | `0x3AA80` | `0x3AA44` | `0xFE2E0D28` (`0x3AA08 + 0x3C`), called by `JudgeBottomInfoDispTimerState` |
| `AE_STATE` / `AE_VALUE` | `0x3AA80 + 0x1C/0x1D` | `0x3AA44 + 0x1C/0x1D` (`0x3AA60`/`0x3AA61`) | `0xFE2E0E78` / `0xFE2E0E84` (sign-extended `int8_t`) |
| `UNAVI_FEEDBACK_TIMER_ACTIVE` | `0x3FE14 != 0x17` | `0x3FD9C != 0x17` | `Start/CancelUnaviFeedBackTimer` (`0x3FD88 + 0x14`); live QEMU `0x17` |
| `JUDGE_BOTTOM_INFO_DISP_TIMER_STATE` | `0x3FE5C` | `0x3FDE4` | `JudgeBottomInfoDispTimerState` (`0xFE48ADF4`, `0x3FD88 + 0x5C`) |
| `SHOOTING_MODE` | `0x3592C` (**collision!**) | _Removed (commented out)_ | Collided with `task_dispatch_hook = 0x3592C`; unused in `src/` (uses `PROP_SHOOTING_MODE`) |
| `FOCUS_CONFIRMATION` | `0x36EC0 + 0x4` (invalid) | `0` (TODO) | `1300D` address read `0x00820050`; `2000D` `focusinfo` struct is `0x36E24` |
| RAM kernel stubs (`stubs.S`) | unverified | **All verified** | Matched in ROM1 RAM copy (`0xFEA1D47C` -> `0x1900`): `create_named_semaphore` (`0x30C8`), `take_semaphore` (`0x3270`), `give_semaphore` (`0x3358`), `msleep` (`0x3780`), `task_create` (`0x38FC`), `task_trampoline` (`0x41DC`), `create_init_task` (`0x5254`), `msg_queue_*` (`0x7480`/`0x75D0`/`0x7814`/`0x7868`), `*RecursiveLock` (`0xBBF8`/`0xBCB8`/`0xBE28`), `_get_task_info_by_id` (`0x24C4`), `bzero32` (`0x29898`), `task_max` (`0x358E8`), `current_task` (`0x31170`), `current_interrupt` (`0x640`), `pre_isr_hook` (`0x310A0`), `post_isr_hook` (`0x310A4`) |

## Step 3 Verified State Objects, Dialog Handlers & API (2026-12-24)
- **State Objects** (`platform/2000D.121/include/platform/state-object.h`, via `CreateStateObject = 0xFE2BEA80`):
  - `DISPLAY_STATE`: `DISPLAY_STATEOBJ` (`0x318BC`, `0xFE116B78`) — live `state_matrix=0x20`
  - `EVF_STATE`: `0x37890` (`0xFE1A2BA4`, `'EvfState'`) — live `state_matrix=0x0E`
  - `MOVREC_STATE`: `0x386B0` (`0xFE2458CC`, `'MovRecState'`) — live `state_matrix=0x0A`
  - `SSS_STATE`: commented out (TODO, unused in `src/`)
- **Dialog API & `gui_task_list` (`stubs.S`):**
  - `gui_task_list`: `0x3D914` (`0xFE3EF3D4`, `+0x10='CtrlMan'`, `+0x14='CtrlMan: Use RecursiveLock'`; fixed from stale `1300D` `0x3DA5C`!)
  - `dialog_redraw`: `0xFE3F10CC` (368 BL callers)
  - `dialog_set_property_str`: `0xFE2F8EFC` (1,862 BL callers)
- **Dialog Handlers (`stubs.S`):**
  - `LiveViewApp_handler`: `0xFE48DC04` (ptr ref `0xFE48FA9C`)
  - `LiveViewApp_handler_BL_JudgeBottomInfoDispTimerState`: `0xFE48E270` (`bl 0xFE48ADC4`)
  - `LiveViewApp_handler_end`: `0xFE48F8AC` (size `0x1CA8`, exact match with `1300D`)
  - `HideUnaviFeedBack_maybe`: `0xFE48904C` (clears `0x3FD9C = 0x17`, posts msg)
  - `PlayMain_handler`: `0xFE4A96E8` (ptr ref `0xFE4AAC00`)
  - `PlayMovieGuideApp_handler`: `0xFE5E9DA8` (table `0xFE5EA3C0`)
  - `ShootOlcApp_handler`: `0xFE49CDBC` (ptr ref `0xFE49D860`)
  - `ErrForCamera_handler`: `0xFE4561DC` (ptr ref `0xFE456458`)
  - `ErrCardForLVApp_handler`: `0xFE5ACDDC` (ptr ref `0xFE5AD080`)
- **HDMI Stubs (`stubs.S`):**
  - `ChangeHDMIOutputSizeToFULLHD`: `0xFE48B47C`
  - `ChangeHDMIOutputSizeToVGA`: `0xFE48B740`
- **Enabled `CONFIG_LVAPP_HACK_RELOC = y`** in `platform/2000D.121/Makefile` — verified in `qemu-eos` (`new_LiveViewApp_handler` relocated to RAM `0xFF8C0`, patched BL `+0x66C` = `0xE3A00000` `mov r0, #0`).
- Updated `qemu-eos/magiclantern/cam_config/2000D/debugmsg.gdb`: `CreateStateObject` breakpoint `0xFE2BEA5C` → `0xFE2BEA80`.

## Step 4 Verified Audio/ASIF, H.264/MVR, LVAE, CFn & Misc Stubs (2026-12-24)
- **Audio / ASIF (`stubs.S`):**
  - `+0x30` group: `SetNextASIFADCBuffer` (`0xFE106AC8`), `SetNextASIFDACBuffer` (`0xFE106CB0`), `StartASIFDMAADC` (`0xFE105FAC`), `StartASIFDMADAC` (`0xFE106380`), `StopASIFDMADAC` (`0xFE106600`), `StopASIFDMAADC` (`0xFE106258`), `SetASIFMode` (`0xFE106728`), `SoundDevActiveIn` / `sounddev_active_in` (`0xFE108AA0`), `SoundDevShutDownIn` (`0xFE108CF8`), `sounddev_task` (`0xFE108690`)
  - `+0x9B4` group: `SetAudioVolumeOut` (`0xFE11C2EC`), `SetSamplingRate` (`0xFE11D044`), `PowerMicAmp` (`0xFE11D6B8`), `PowerAudioOutput` (`0xFE11DB80`)
  - `sounddev`: `0x31604` (verified at `0xFE107D20` / `0xFE109244`)
- **H.264 / MVR (`stubs.S` & `consts.h`):**
  - `mvr_config`: `0x38A3C` (lit `0xFE281430`)
  - `mvrSetDefQScale`: `0xFE2812F8`, `mvrSetFullHDOptSize`: `0xFE281384`, `mvrSetGopOptSizeFULLHD`: `0xFE281568` (lit `0xFE281B18`), `mvrFixQScale`: `0xFE281834`
  - `MVR_992_STRUCT`: `(*(void **)(0x315dc + 0x4))` (verified in `MVR_Initialize` `0xFE0FE8CC`)
- **LiveView AE / RAW buffer (`consts.h`):**
  - `LVAE_STRUCT`: `0x3B770` (lit `0xFE366694`)
  - `DEFAULT_RAW_BUFFER`: `MEM(MEM(0x37890 + 0x30))` (aligned with verified `EVF_STATE = 0x37890`)
- **CFn / GUI / MPU / FSU / PTP / Misc (`stubs.S`):**
  - `GetCFnData`: `0xFE7152B4`, `SetCFnData`: `0xFE7154E0` (diff `+0x22C`, matches `1300D`)
  - `GUI_SetLvMode`: `0xFE2EB9E0`, `Gui_SetSoundRecord`: `0xFE2EBC14` (`'GUI_SetSoundRec (%d)'`), `GUI_SetRollingPitchingLevelStatus`: `0xFE2EB224`
  - `_mpu_send`: `0xFE298F00` (`-0x4B4`)
  - `DispSensorStart`: `0xFE12C598` (`+0x9D0`, lit `0x359A8`)
  - `fsuDecodePartitionTable`: `0xFE544868` (`'fsuGetPart: ...'`)
  - `ptp_register_handler`: `0xFE36F604` (181 BL callers)
  - `EnableImagePhysicalScreenParameter`: `0xFE114D6C` (`'EnableImagePhysicalScreenParameter pCBR=%x'`)
  - `TryReceiveMessageQueue`: `0xFE0D48E4` (`+0x30`)
- Still marked `TODO`: `_audio_ic_read`, `_audio_ic_write`, `audio_thresholds`, `cf_device`, `sd_device`, `ptpPropSetUILock`, `lv_path_struct`, `gui_timer_struct`, `additional_version`, `SSS_STATE`, `VIDEO_PARAMETERS_SRC_3`, `FOCUS_CONFIRMATION`, `ISO_ADJUSTMENT_ACTIVE`, `DIALOG_MnCardFormat*`, `IMGPLAY_ZOOM_*`.

## Step 5: Final Stub Verification & 24MP Sensor Audit (2026-12-24)
- **Verified & updated (`stubs.S`):**
  - `audio_thresholds`: `0xFE8E3814` (41 strictly decreasing `-1 dB` entries `0x7FFF..0x147`, ref `0xFE282E3C`)
  - `gui_timer_struct`: `0x36C10` (`-0x9C`, matches `CURRENT_GUI_MODE` delta; refs `0xFE150948` / `0xFE152900`)
- **24MP Sensor Audit (`src/raw.c`):**
  - Confirmed `6000×4000` (`0xFEA51DF8`) and `6000×3368` (`0xFED80258`) tables in `ROM1.BIN`.
  - Marked `CAM_COLORMATRIX1`, `dynamic_ranges[]`, and LV crop margins (`skip_top`/`skip_left`/`skip_right`/`skip_bottom`) in `src/raw.c` as `TODO` — currently temporary 18MP `1300D` placeholders that must be calibrated from an actual raw frame dump on the physical 2000D before re-enabling `CONFIG_RAW_LIVEVIEW` or `CONFIG_EDMAC_RAW_SLURP`.
- **Remaining unverified stubs/consts (require Ghidra deep-dive or physical camera testing):**
  - `stubs.S` (**7**): `additional_version`, `_audio_ic_read`, `_audio_ic_write`, `cf_device`, `sd_device`, `ptpPropSetUILock`, `lv_path_struct`
  - `consts.h`: `VIDEO_PARAMETERS_SRC_3`, `FOCUS_CONFIRMATION` (check `focusinfo` `0x36E24` on hardware AF), `ISO_ADJUSTMENT_ACTIVE` (`0x3830C`), `DIALOG_MnCardFormatBegin`/`Execute`, `IMGPLAY_ZOOM_LEVEL_ADDR`/`IMGPLAY_ZOOM_POS_X`/`Y`
  - `state-object.h`: `SSS_STATE` (unused in `src/`)
  - `internals.h`: `CONFIG_EVF_STATE_SYNC`, `CONFIG_EDMAC_RAW_SLURP`, `CONFIG_RAW_LIVEVIEW` (keep disabled until verified on real 2000D)

## Step 6 Prep: Card Boot Stubs & Installer Readiness (2026-12-24)
- **Critical safety fixes (`stubs.S`):**
  - `sd_device`: `0x499C4` → **`0x490F8`** (verified live in `qemu-eos`: `sd_device[1]` at `0x490FC` = `0x007DBDAC`, with `[+0x00] = 0xFE636AC8` `sdReadBlk` and `[+0x04] = 0xFE6368F0` `sdWriteBlk`; parameter order `(dev, buf, block, num_blocks)` confirmed in `sdReadBlk`!)
  - `fsuDecodePartitionTable`: `0xFE544868` (was actually `fsuGetPart`!) → **`0xFE544FC8`** (verified called at `0xFE544928` with `(block + 446, &p)`)
  - `cf_device`: commented out (2000D is SD-only)
- **Remaining non-critical `stubs.S` TODOs (3, all unused in current build):** `additional_version` (`CONFIG_ADDITIONAL_VERSION` undef), `ptpPropSetUILock` (DIGIC V only), `lv_path_struct`
- **Newly verified AudioIC & Format dialog (2026-12-24):**
  - `_audio_ic_read`: **`0xFE2B3A5C`** (eventproc `ReadAudioIC` = `0xFE2B39C0`, `"Register READ[%#x]"`, signature `(uint8_t reg, uint8_t *out)`)
  - `_audio_ic_write`: **`0xFE2B36F4`** (eventproc `WriteAudioIC` = `0xFE2B3990`, takes `uint32_t *cmds` `-1`-terminated — incompatible with legacy `src/audio.h` single-word signature, so keep `CONFIG_AUDIO_CONTROLS` disabled!)
  - `DIALOG_MnCardFormatBegin`: **`(0x46404 + 4)`** (lit `0xFE587B9C = 0x46404`)
- **Installer note:** No `installer/1300D.110` exists in `magiclantern_simplified`; building `installer/2000D.121/build/ML-SETUP.FIR` requires a stock Canon `2000D` `1.2.1` `.FIR` update file (`CANON_FIR`), which is not yet present in the workspace.
- **Physical dump note:** Per `RESCUE.LOG`, `FIR=0 BOOT=0` on the camera at dump time — do **not** run unverified `autoexec.bin` or set `BOOTDISK` on the camera without a tested minimal build and a recovery plan (normal Canon `.FIR` / SD card without `BOOTDISK`).

## Stock Firmware `.FIR` (`dumps/CCF26121.FIR`)
- **Size:** `15,233,376` bytes (`0xE87160`)
- **Model ID:** `0x80000432` | **Version:** `1.2.1`
- **MD5:** `517cfe575aaab9c24b651f85607aba2e`
- **SHA-256:** `fcfebc34e41103ab779f5dbe38555f73dc625111c9928905b4de9de6f6163b85`
- **Header layout:** `0x20` outer checksum `0x8C3FEB52` (`~sum(m[0x00:0x20] + m[0x24:])`, exact match), `0x24=0xB0`, `0x28=0x120` (`FIR_BASE=0x800120`), `0x30=0x1AAAF0` (fw data), `0x38=0xE87160` (file size).
- **Note:** `installer/Makefile` needs `dumper/build_fir.py` (not included in `magiclantern_simplified`; `heptapod` repo prompts for auth).

## Bootflag & Physical Hardware Code Execution
- **Bootflag eventprocs verified in `ROM1.BIN`:** `0xFE0C1DA4` calls `0xFE11F9B0` at boot to register `EnableBootDisk` (`0xFE11F968`, writes `-1` to `0xF8000004`) and `DisableBootDisk` (`0xFE11F974`, writes `0` to `0xF8000004`), alongside `EnableFirmware`/`DisableFirmware`/`EnableMainFirm`/`DisableMainFirm`.
- **PTP factory interface verified in `ROM1.BIN`:** `PTPtoFAPI_EventProcTask` (`FactoryConnect/PTPtoFAPI/PTPtoFAPI.c`) at `0xFE32D1C4` (opcodes `0x9052`, `0x9053`, `0x9057`, `0x9058`, `0x9059`, `0x905A`, `0x905F`).
- **LED MMIO verified in bootloader (`0xFFFF3164/0xFFFF3168`):** `CARD_LED_ADDRESS = 0xC022D1E0`, `LEDON = 0x0093D800`, `LEDOFF = 0x0083DC00`.
- **Smoke test (`smoke_test/autoexec.bin`, 108 bytes, SHA-256 `515f37dd6f30c333616ade3920ae3f988ed7e2068ddcd4e9d79a725b13d8df61`):** Verified in `qemu-eos` via GDB (5 blinks + clean handoff to `0xFE0C0000`), then **verified on physical Canon EOS 2000D `1.2.1` hardware** — 5 card LED blinks followed by clean boot into stock Canon firmware!

## Progress Checklist
- [x] Installed Debian 13 dependencies
- [x] Built `qemu-eos` and added `2000D` machine
- [x] Dumped `ROM0.BIN` / `ROM1.BIN` and `RESCUE.LOG` from physical 2000D (`1.2.1`)
- [x] Booted 2000D `ROM1.BIN` all the way to `startupInitializeComplete` / `TurnOnDisplay` / Live GUI in `qemu-eos`
- [x] Extracted core boot chain, `FIO_*`, memory allocators, `prop_*`, `GUI_*`, timers, EDMAC, ResLock, ExMem, Display, ASIF stubs
- [x] Scaffolded `platform/2000D.121` and verified build (`SIG_2000D_121 = 0x721365fe`)
- [x] Booted **full Magic Lantern** (`menu_init`, `menu_redraw_task`, module loader, `ml_gui_main_task` override), fixed `font addr bad` (`BFNT`), and **visually verified tab switching & menu browsing** in `qemu-eos`!
- [x] Built all 154 in-camera help pages (`ML/doc/page-*.bmh` + `menuidx.dat`) with Python 3 & verified rendering on `DISP` (`I`) in `qemu-eos`!
- [x] Set up Ghidra project `ghidra/Canon2000D_121.gpr` with `ROM1.BIN`, `VECTORS`, `IRQ_HANDLER`, `DRYOS_RAM_DATA`, `DRYOS_BSS`, `MMIO`, `DMA1_*`, `ROMCPY_*`, and 178 labeled stubs (`TODO_1300D_*` for unverified)
- [x] Step 2: Fixed high-priority `consts.h` addresses (`DRYOS_ASSERT_HANDLER`, `MALLOC_STRUCT_ADDR`, `HALFSHUTTER_PRESSED`, `DISPLAY_SENSOR_POWERED`, `DISPLAY_ORIENTATION`, `YUV422_LV_BUFFER_DISPLAY_ADDR`, `WINSYS_BMP_DIRTY_BIT_NEG`, `LV_BOTTOM_BAR_STATE`, `AE_STATE`/`AE_VALUE`, `UNAVI_FEEDBACK_TIMER_ACTIVE`, `JUDGE_BOTTOM_INFO_DISP_TIMER_STATE`), removed colliding `SHOOTING_MODE`, cleared invalid `FOCUS_CONFIRMATION`, verified all RAM kernel stubs, rebuilt & verified live in `qemu-eos` (`boot=1`)
- [x] Step 3: Ported State Objects (`DISPLAY_STATE`, `EVF_STATE`, `MOVREC_STATE`), `gui_task_list` (`0x3D914`), Dialog API (`dialog_redraw`, `dialog_set_property_str`), all 9 dialog handlers (`LiveViewApp_handler*`, `HideUnaviFeedBack_maybe`, `PlayMain_handler`, `PlayMovieGuideApp_handler`, `ShootOlcApp_handler`, `ErrForCamera_handler`, `ErrCardForLVApp_handler`), HDMI output stubs (`ChangeHDMIOutputSizeToFULLHD`/`VGA`), and enabled `CONFIG_LVAPP_HACK_RELOC = y` — verified live in `qemu-eos` (`boot=1`)
- [x] Step 4: Verified & updated 29 Audio/ASIF, H.264/MVR, LVAE, CFn, GUI, MPU, FSU, PTP, and Misc stubs/consts (`stubs.S` & `consts.h`), rebuilt & verified live in `qemu-eos` (`boot=1`)
- [x] Step 5: Verified `audio_thresholds` (`0xFE8E3814`) & `gui_timer_struct` (`0x36C10`), audited `src/raw.c` (`6000×4000` 24MP tables confirmed in `ROM1.BIN`), flagged remaining 7 stubs + hardware-dependent consts, rebuilt & verified in `qemu-eos` (`boot=1`)
- [x] Final active stubs audit: verified `_audio_ic_read` (`0xFE2B3A5C`), `_audio_ic_write` (`0xFE2B36F4`, pointer-based API warning noted), `DIALOG_MnCardFormatBegin` (`0x46404 + 4`); only 3 unused stubs remain (`additional_version`, `ptpPropSetUILock`, `lv_path_struct`) — **100% of active `stubs.S` entries used by the build are now verified against `ROM1.BIN`!**
- [x] Enabled `BOOTDISK` without `.FIR` and verified minimal LED-blink `smoke_test/autoexec.bin` on **physical Canon EOS 2000D `1.2.1` hardware** (5 card LED blinks + clean boot to stock firmware)!
- [x] **First full Magic Lantern boot verified on physical Canon EOS 2000D `1.2.1` hardware** (`CONFIG_QEMU=n`)!
- [x] Expanded feature set (`all_features.h` + `CONFIG_EVF_STATE_SYNC`) and fixed verified `consts.h` offsets (`MVR_FRAME_NUMBER=504`, `DIALOG_MnCardFormatExecute=0x49D68+4`, `IMGPLAY_ZOOM_LEVEL_ADDR=0x3B050+12`, `LVAE_ISO_MIN=+0x2C`, `LVAE_ISO_HIS=+0x2E`, `LVAE_MOV_M_CTRL=+0x74`); commented out stale `IMGPLAY_ZOOM_POS_X`/`Y`, `ISO_ADJUSTMENT_ACTIVE`, `VIDEO_PARAMETERS_SRC_3` so nothing writes to wrong RAM
- [x] Verified 2000D `1.2.1` property IDs against `ROM1.BIN` PTP-to-Property table (`0xFE8CF50C..0xFE8CF7E4`: `0x80000001..0x8000002E`, `0x80050018/19`, `0x02060001..0x0206001E`) and enabled **`CONFIG_PROP_REQUEST_CHANGE`** **before** `#include "all_features.h"` in `features.h` (with `#undef FEATURE_ARROW_SHORTCUTS`) — truly unlocked WB (Kelvin/WBShift), Expo overrides, Bracketing, Bulb Timer, Follow/Rack Focus, Focus Stacking, AF Patterns, Flash Tweaks, and Focus box settings!
- [x] Implemented **Clean HDMI white focus-box disable** (`Prefs → Focus box settings → Display → Hide (Clean HDMI)`): runtime I-cache `BX LR` patch on verified void functions `UpdateLvAfFrame` (`0xFE5BA21C`, idx `0x10`), `SetLvAfFrameColor` (`0xFE5BC524`, idx `0x29`), `SetLvAfFrameColorToWinSystem` (`0xFE5BA9F8`, idx `0x0F`), `UpdateLvGuideFrame` (`0xFE5BCCDC`, idx `0x26`), and `UpdateLvFaceAfArrow` (`0xFE5BD304`, idx `0x18`), plus allowing `clear_lv_afframe()` in clean `lv_disp_mode`. Reversible via `cache_unlock()`.
- [x] Implemented **full zero-UI Clean HDMI mode** (`Display → Clear overlays → No UI (HDMI)`, `clearscreen == 5`): uses verified `LCD_Palette` (`0x536A0`, `2×256×3` words @ `0xFE117F0C`) via `bmp_off()` to make the entire hardware bitmap overlay plane transparent in LiveView (even during/after AF and recording), re-applying every 100 ms in case Canon refreshes the palette; automatically calls `bmp_on()` whenever the ML menu opens or exiting LiveView.
- [ ] Test latest `build/magiclantern.zip` (`autoexec.bin` `442,304` bytes) on physical 2000D hardware (verify `No UI (HDMI)` hides all UI incl. AF box after autofocusing)
- [ ] Future: locate `VIDEO_PARAMETERS_SRC_3`, `ISO_ADJUSTMENT_ACTIVE`, `FOCUS_CONFIRMATION`, `IMGPLAY_ZOOM_POS_X`/`Y`; calibrate 24MP raw (`CONFIG_RAW_LIVEVIEW` / `CONFIG_EDMAC_RAW_SLURP` / `raw_video`) & AudioIC pointer wrapper
