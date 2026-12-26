# Firmware Dumps Directory

Place your Canon EOS 2000D (`K432`, FW `1.2.1`) binary dumps and official firmware files here:

- `ROM1.BIN` — 32 MiB internal ROM dump from your camera (`0xFE000000`, contains bootloader + DryOS + assets)
- `ROM0.BIN` — 32 MiB dump (unmapped/repeating `0x00010000` on 2000D)
- `RESCUE.LOG` — Dump log produced by the Magic Lantern Portable ROM Dumper
- `CCF26121.FIR` — Official Canon EOS 2000D `1.2.1` firmware update file (keep untouched as recovery baseline)

### Dumping from a Physical 2000D (`1.2.1`)
DIGIC 4+ EOS DSLRs do not support Canon Basic SD scripts (`extend.m`). Dump `ROM0.BIN`/`ROM1.BIN` using a **Magic Lantern Portable ROM Dumper `.FIR`** via Canon's **Menu → Firmware Ver. → Update** screen (see the [Magic Lantern Forum](https://www.magiclantern.fm/forum/index.php?topic=16534.0)).

**Note:** All `.BIN`, `.FIR`, `.LOG`, and `.zip` files in this directory are ignored by `.gitignore` and must never be committed to Git.
