PREFIX  ?= arm-none-eabi-
AS       = $(PREFIX)as
LD       = $(PREFIX)ld
OBJCOPY  = $(PREFIX)objcopy
OBJDUMP  = $(PREFIX)objdump

AUTOEXEC_BASE = 0x00800000

.PHONY: all clean disasm

all: autoexec.bin

led_blink.o: led_blink.S
	$(AS) -march=armv5te -o $@ $<

led_blink.elf: led_blink.o
	$(LD) -Ttext=$(AUTOEXEC_BASE) -e _start -o $@ $<

autoexec.bin: led_blink.elf
	$(OBJCOPY) -O binary $< $@
	@ls -l $@

disasm: led_blink.elf
	$(OBJDUMP) -d $<

clean:
	rm -f led_blink.o led_blink.elf autoexec.bin
