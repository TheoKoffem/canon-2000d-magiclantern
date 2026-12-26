/*
 * Minimal LED-blink smoke test for Canon EOS 2000D (K432) FW 1.2.1.
 *
 * Loaded by the Canon bootloader directly at 0x00800000 (AUTOEXEC.BIN).
 * Verified in dumps/ROM1.BIN:
 *   CARD_LED_ADDRESS = 0xC022D1E0  (bootloader 0xFFFF3164/0xFFFF3168)
 *   LEDON            = 0x0093D800  (bootloader 0xFFFF3370)
 *   LEDOFF           = 0x0083DC00  (bootloader 0xFFFF3380)
 *   MAIN_FW_ENTRY    = 0xFE0C0000  (stock DryOS entry)
 *
 * Performs:
 *   1. Short pause with LED OFF (separates from bootloader's SD-read flash)
 *   2. 5 clear ON/OFF blinks of the card access LED
 *   3. Short pause with LED OFF
 *   4. Jumps directly to stock firmware (0xFE0C0000) so the camera boots normally
 *
 * Pure ARMv5TE, position-independent, zero RAM writes, zero stack usage,
 * zero ROM/NVRAM modification.
 */

    .syntax unified
    .arm
    .section .text
    .global _start

    .equ CARD_LED_ADDRESS, 0xC022D1E0
    .equ LEDON,            0x0093D800
    .equ LEDOFF,           0x0083DC00
    .equ MAIN_FW_ENTRY,    0xFE0C0000
    .equ BLINK_COUNT,      5
    .equ DELAY_ITERS,      0x00C00000   /* ~0.2-0.8 s depending on cache state */

_start:
    ldr     r4, =CARD_LED_ADDRESS
    ldr     r5, =LEDON
    ldr     r6, =LEDOFF
    mov     r7, #BLINK_COUNT

    /* Start LED OFF and wait so our blink pattern is clearly separated */
    str     r6, [r4]
    ldr     r0, =DELAY_ITERS
delay_init:
    subs    r0, r0, #1
    bne     delay_init

blink_loop:
    /* LED ON */
    str     r5, [r4]
    ldr     r0, =DELAY_ITERS
delay_on:
    subs    r0, r0, #1
    bne     delay_on

    /* LED OFF */
    str     r6, [r4]
    ldr     r0, =DELAY_ITERS
delay_off:
    subs    r0, r0, #1
    bne     delay_off

    subs    r7, r7, #1
    bne     blink_loop

    /* Brief pause before handing off to stock Canon firmware */
    ldr     r0, =DELAY_ITERS
delay_exit:
    subs    r0, r0, #1
    bne     delay_exit

    /* Return to stock firmware entry (overwrites r0-r2 immediately) */
    ldr     r0, =MAIN_FW_ENTRY
    bx      r0

    .ltorg
