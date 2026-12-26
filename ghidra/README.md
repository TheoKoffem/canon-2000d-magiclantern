# Canon EOS 2000D (`1.2.1` / `K432`) Ghidra Project Setup

Ghidra **12.2 PUBLIC** requires **OpenJDK 25+** (`application.java.min=25`).

## 1. Install OpenJDK 25

```bash
sudo apt update && sudo apt install -y openjdk-25-jdk
```

## 2. Create the Project & Run `SetupCanon2000D.java`

Run from the repository root (`REPO_ROOT="$(pwd)"`, assuming Ghidra is installed at `/opt/ghidra` and your dumped `ROM1.BIN` is in `dumps/ROM1.BIN`):

This imports `dumps/ROM1.BIN` at `0xFE000000` (`ARM:LE:32:v5t`), maps the vector table, IRQ handler, DryOS RAM data/BSS, MMIO, DMA1 copies, and ROM-to-RAM copy regions, and labels all verified stubs from `platform/2000D.121/stubs.S`.

```bash
REPO_ROOT="$(pwd)"
JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 /opt/ghidra/support/analyzeHeadless \
  "$REPO_ROOT/ghidra" \
  Canon2000D_121 \
  -import "$REPO_ROOT/dumps/ROM1.BIN" \
  -loader BinaryLoader \
  -loader-baseAddr 0xFE000000 \
  -loader-blockName ROM1 \
  -processor ARM:LE:32:v5t \
  -cspec default \
  -noanalysis \
  -scriptPath "$REPO_ROOT/ghidra/scripts" \
  -postScript SetupCanon2000D.java \
  -overwrite
```

## 3. Open in Ghidra GUI

```bash
JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 /opt/ghidra/ghidraRun
```

Open `ghidra/Canon2000D_121.gpr` → double-click **`ROM1.BIN`**.
When prompted to analyze, click **Yes** (or `Analysis → Auto Analyze`) — the `ROM1`, `DRYOS_RAM_DATA`, `DMA1_*`, and verified Magic Lantern function labels are already in place.
