// Sets up the Canon EOS 2000D (1.2.1 / K432) ROM1.BIN inside Ghidra:
// - Maps vectors, IRQ handler, DryOS RAM data, BSS, MMIO, and DMA1/romcpy.sh regions
// - Labels verified Magic Lantern stubs & constants from platform/2000D.121
// - Creates entry points and disassembles core boot functions
// @category MagicLantern

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import ghidra.app.script.GhidraScript;
import ghidra.program.model.address.Address;
import ghidra.program.model.address.AddressSpace;
import ghidra.program.model.listing.Function;
import ghidra.program.model.mem.Memory;
import ghidra.program.model.mem.MemoryBlock;
import ghidra.program.model.symbol.SourceType;
import ghidra.program.model.symbol.SymbolTable;

public class SetupCanon2000D extends GhidraScript {

    private static final String PROJECT_ROOT = "/home/theo/Documents/Gitea/canon-2000d-magiclantern";
    private static final String ROM1_PATH = PROJECT_ROOT + "/dumps/ROM1.BIN";
    private static final String ROMCPY_PATH = PROJECT_ROOT + "/roms/2000D/romcpy.sh";
    private static final String STUBS_PATH = PROJECT_ROOT + "/magiclantern_simplified/platform/2000D.121/stubs.S";
    private static final long ROM1_BASE = 0xFE000000L;

    private byte[] romBytes;

    @Override
    protected void run() throws Exception {
        File romFile = new File(ROM1_PATH);
        if (!romFile.exists()) {
            printerr("ROM1.BIN not found: " + ROM1_PATH);
            return;
        }
        romBytes = new byte[(int) romFile.length()];
        try (FileInputStream fis = new FileInputStream(romFile)) {
            int off = 0;
            while (off < romBytes.length) {
                int r = fis.read(romBytes, off, romBytes.length - off);
                if (r <= 0) break;
                off += r;
            }
        }

        Memory mem = currentProgram.getMemory();
        SymbolTable sym = currentProgram.getSymbolTable();
        AddressSpace space = currentProgram.getAddressFactory().getDefaultAddressSpace();

        // Mark main ROM1 block read+execute
        MemoryBlock romBlock = mem.getBlock(space.getAddress(ROM1_BASE));
        if (romBlock != null) {
            romBlock.setName("ROM1");
            romBlock.setRead(true);
            romBlock.setWrite(false);
            romBlock.setExecute(true);
            romBlock.setComment("Canon EOS 2000D 1.2.1 (K432) 32 MiB ROM1");
        }

        // Core ROM-to-RAM copies (verified from firmware_entry 0xFE0C0000 & 0xFE0C05D0)
        addRomCopyBlock(mem, space, "VECTORS",        0x00000000L, 0x000C0648L, 0x00000038L, true, true, true, "Copied at 0xFE0C05D0");
        addRomCopyBlock(mem, space, "IRQ_HANDLER",    0x000004B0L, 0x000C0680L, 0x000001D8L, true, true, true, "Copied at 0xFE0C05EC");
        addRomCopyBlock(mem, space, "DRYOS_RAM_DATA", 0x00001900L, 0x00A1D47CL, 0x0004C818L, true, true, true, "Copied at 0xFE0C0090 (0xFEA1D47C -> 0x1900)");

        // Uninitialized DryOS BSS (0xFE0C00E4..0xFE0C00E8)
        addUninitBlock(mem, space, "DRYOS_BSS", 0x0004E118L, 0x000844A8L - 0x0004E118L, true, true, false, false, "DryOS BSS zeroed at 0xFE0C00AC");

        // MMIO peripheral region
        addUninitBlock(mem, space, "MMIO", 0xC0000000L, 0x01000000L, true, true, false, true, "DIGIC 4+ MMIO registers");

        // DMA1 cached-equivalent copies captured from qemu-eos boot_test2.log
        addRomCopyBlock(mem, space, "DMA1_1", 0x002D4000L, 0x00E60000L, 0x002074A8L, true, true, true, "DMA1 copy from 0xF8E60000 -> 0x402D4000");
        addRomCopyBlock(mem, space, "DMA1_2", 0x00584200L, 0x00D80000L, 0x00076104L, true, true, true, "DMA1 copy from 0xF8D80000 -> 0x40584200");
        addRomCopyBlock(mem, space, "DMA1_3", 0x00624300L, 0x00C3A000L, 0x00000F6CL, true, true, true, "DMA1 copy from 0xF8C3A000 -> 0x40624300");
        addRomCopyBlock(mem, space, "DMA1_4", 0x00625500L, 0x00D20000L, 0x0001E228L, true, true, true, "DMA1 copy from 0xF8D20000 -> 0x40625500");
        addRomCopyBlock(mem, space, "DMA1_5", 0x00645700L, 0x00C80000L, 0x0001AEE8L, true, true, true, "DMA1 copy from 0xF8C80000 -> 0x40645700");

        // Parse additional romcpy.sh blocks (skipping duplicates/overlaps with existing blocks)
        File romcpyFile = new File(ROMCPY_PATH);
        if (romcpyFile.exists()) {
            Pattern ddPat = Pattern.compile("of=2000D\\.0x([0-9a-fA-F]+)\\.bin\\s+bs=1\\s+skip=\\$\\(\\(0x([0-9a-fA-F]+)\\)\\)\\s+count=\\$\\(\\(0x([0-9a-fA-F]+)\\)\\)");
            int idx = 0;
            try (BufferedReader br = new BufferedReader(new FileReader(romcpyFile))) {
                String line;
                while ((line = br.readLine()) != null) {
                    Matcher m = ddPat.matcher(line);
                    if (!m.find()) continue;
                    long dst = Long.parseLong(m.group(1), 16);
                    long skip = Long.parseLong(m.group(2), 16);
                    long len = Long.parseLong(m.group(3), 16);
                    if (dst >= 0x40000000L && dst < 0x50000000L) {
                        dst -= 0x40000000L; // map uncached mirror into cached RAM
                    }
                    if (mem.getBlock(space.getAddress(dst)) == null && len > 0 && skip + len <= romBytes.length) {
                        addRomCopyBlock(mem, space, String.format("ROMCPY_%02d_%X", idx++, dst),
                                dst, skip, len, true, true, true, "From romcpy.sh");
                    }
                }
            }
        }

        // Core verified symbols & entry points
        labelAddr(sym, space, 0xFE0C0000L, "firmware_entry", true);
        labelAddr(sym, space, 0xFE0C05D0L, "firmware_init_vectors", true);
        labelAddr(sym, space, 0xFE0C3A38L, "cstart", true);
        labelAddr(sym, space, 0xFE0C1B74L, "HIJACK_CACHE_HACK_BSS_END_ADDR", false);
        labelAddr(sym, space, 0xFE0C3B34L, "HIJACK_CACHE_HACK_INITTASK_ADDR", false);
        labelAddr(sym, space, 0xFE872864L, "GMT_FUNCTABLE", false);
        labelAddr(sym, space, 0xFE2BEA80L, "CreateStateObject", true);
        labelAddr(sym, space, 0xFF23EACCL, "BFNT_CHAR_CODES", false);
        labelAddr(sym, space, 0xFF241A08L, "BFNT_BITMAP_OFFSET", false);
        labelAddr(sym, space, 0xFF244944L, "BFNT_BITMAP_DATA", false);
        labelAddr(sym, space, 0xC022D1E0L, "CARD_LED_ADDRESS", false);
        labelAddr(sym, space, 0x000318BCL, "DISPLAY_STATEOBJ", false);
        labelAddr(sym, space, 0x000364C4L, "CURRENT_GUI_MODE", false);
        labelAddr(sym, space, 0x0003592CL, "task_dispatch_hook", false);
        labelAddr(sym, space, 0x00031170L, "current_task", false);
        labelAddr(sym, space, 0x00031BF8L, "dm_names", false);
        labelAddr(sym, space, 0x0003136CL, "gui_main_struct", false);
        labelAddr(sym, space, 0x000536A0L, "LCD_Palette", false);
        labelAddr(sym, space, 0x00054EA0L, "bmp_vram_info", false);
        labelAddr(sym, space, 0x00003CBCL, "DebugAssert", true);

        // Import verified/updated stubs from platform/2000D.121/stubs.S
        Set<String> dataNames = new HashSet<>();
        dataNames.add("dm_names");
        dataNames.add("gui_main_struct");
        dataNames.add("gui_task_list");
        dataNames.add("gui_timer_struct");
        dataNames.add("LCD_Palette");
        dataNames.add("bmp_vram_info");
        dataNames.add("current_task");
        dataNames.add("task_dispatch_hook");
        dataNames.add("task_max");
        dataNames.add("current_interrupt");
        dataNames.add("pre_isr_hook");
        dataNames.add("post_isr_hook");
        dataNames.add("sounddev");
        dataNames.add("audio_thresholds");
        dataNames.add("camera_engine");
        dataNames.add("mvr_config");
        dataNames.add("cf_device");
        dataNames.add("sd_device");
        dataNames.add("lv_path_struct");
        dataNames.add("additional_version");

        File stubsFile = new File(STUBS_PATH);
        int labeled = 0;
        if (stubsFile.exists()) {
            Pattern stubPat = Pattern.compile("^\\s*NSTUB\\(\\s*0x([0-9a-fA-F]+)\\s*,\\s*([A-Za-z0-9_]+)\\s*\\)(.*)$");
            String curSection = "";
            try (BufferedReader br = new BufferedReader(new FileReader(stubsFile))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (line.trim().startsWith("/**")) {
                        curSection = line.trim();
                    }
                    Matcher m = stubPat.matcher(line);
                    if (!m.find()) continue;
                    long addrVal = Long.parseLong(m.group(1), 16);
                    String name = m.group(2);
                    String comment = m.group(3);
                    String ctx = (comment + " " + curSection).toLowerCase();
                    boolean trusted = ctx.contains("verified") || ctx.contains("matched")
                            || name.equals("msleep") || name.equals("task_create")
                            || name.equals("task_trampoline") || name.equals("current_task")
                            || name.equals("bzero32") || name.equals("create_init_task");
                    String labelName = trusted ? name : ("TODO_1300D_" + name);
                    if (trusted && !dataNames.contains(name)) {
                        labelAddr(sym, space, addrVal, labelName, true);
                    } else {
                        labelAddr(sym, space, addrVal, labelName, false);
                    }
                    labeled++;
                }
            }
        }

        sym.addExternalEntryPoint(space.getAddress(0xFE0C0000L));
        sym.addExternalEntryPoint(space.getAddress(0xFE0C3A38L));
        sym.addExternalEntryPoint(space.getAddress(0xFE12A098L));
        disassemble(space.getAddress(0xFE0C0000L));
        disassemble(space.getAddress(0xFE0C05D0L));
        disassemble(space.getAddress(0xFE0C3A38L));

        println("SetupCanon2000D complete: labeled " + labeled + " stubs (unverified marked TODO_1300D_*).");
    }

    private void addRomCopyBlock(Memory mem, AddressSpace space, String name,
                                 long dstAddr, long romOffset, long length,
                                 boolean r, boolean w, boolean x, String comment) throws Exception {
        if (romOffset < 0 || romOffset + length > romBytes.length) return;
        Address start = space.getAddress(dstAddr);
        Address end = space.getAddress(dstAddr + length - 1);
        if (mem.intersects(start, end)) {
            println("Skipping overlapping block " + name + " @ 0x" + Long.toHexString(dstAddr));
            return;
        }
        byte[] slice = new byte[(int) length];
        System.arraycopy(romBytes, (int) romOffset, slice, 0, (int) length);
        MemoryBlock b = mem.createInitializedBlock(name, start, new java.io.ByteArrayInputStream(slice), length, monitor, false);
        b.setRead(r);
        b.setWrite(w);
        b.setExecute(x);
        b.setComment(comment);
        println("Created block " + name + " @ 0x" + Long.toHexString(dstAddr) + " (0x" + Long.toHexString(length) + " bytes)");
    }

    private void addUninitBlock(Memory mem, AddressSpace space, String name,
                                long dstAddr, long length,
                                boolean r, boolean w, boolean x, boolean isVolatile, String comment) throws Exception {
        Address start = space.getAddress(dstAddr);
        if (mem.getBlock(start) != null) return;
        MemoryBlock b = mem.createUninitializedBlock(name, start, length, false);
        b.setRead(r);
        b.setWrite(w);
        b.setExecute(x);
        b.setVolatile(isVolatile);
        b.setComment(comment);
        println("Created uninit block " + name + " @ 0x" + Long.toHexString(dstAddr) + " (0x" + Long.toHexString(length) + " bytes)");
    }

    private void labelAddr(SymbolTable sym, AddressSpace space, long addrVal, String name, boolean isFunc) throws Exception {
        Address a = space.getAddress(addrVal);
        if (!currentProgram.getMemory().contains(a)) return;
        sym.createLabel(a, name, SourceType.USER_DEFINED);
        if (isFunc) {
            disassemble(a);
            Function f = getFunctionAt(a);
            if (f == null) {
                createFunction(a, name);
            }
        }
    }
}
