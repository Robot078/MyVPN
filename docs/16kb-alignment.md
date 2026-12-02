# 16 KB ELF alignment audit — 2026-12-01

Device used for verification: Pixel 9 (Android 16). The app runs, but a debug-build compatibility
dialog reports unaligned native libraries.

## Findings (arm64-v8a)

| Library | LOAD p_align | GNU_RELRO start | GNU_RELRO p_align | Result |
|---|---|---|---|---|
| `libmihomo.so` (mihomo v1.19.34, Android arm64 release) | 0x4000 | 0x2ecfec0 | 0x1 | fail |
| `libgojni.so` (`com.ooimi.library:tun2socks:1.0.4`) | 0x10000 | 0x4d83a8 | 0x1 | fail |
| `libandroidx.graphics.path.so` (graphics-path 1.0.1 / 1.1.0) | 0x4000 | not 16 KB aligned | 0x1 | fail |
| `libdatastore_shared_counter.so` (DataStore 1.1.7) | — | — | — | reported unaligned by system |

Android requires both `PT_LOAD` and `PT_GNU_RELRO` to be 16 KB compatible. Here the RELRO segment
*start address* is not 16 KB aligned; changing only `p_align` is not sufficient (tested: the system
check still failed and the patch was reverted).

## Prebuilt versions

- mihomo latest release checked: v1.19.34 — its Android arm64 asset is not fully aligned.
- tun2socks Maven artifact latest: `com.ooimi.library:tun2socks:1.0.4` — not aligned.
- AndroidX graphics-path latest checked: 1.1.0 — not aligned.
- No ready-made, fully 16 KB aligned versions were found for these artifacts.

## Path to a proper fix

1. Rebuild mihomo for Android with a toolchain that emits 16 KB RELRO layout
   (recent Go + Android NDK; linker flags `-Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384`
   where an external linker is used). Verify with `llvm-readelf -lW`: LOAD and GNU_RELRO starts must
   be 16 KB aligned.
2. Rebuild the tun2socks AAR with gomobile/NDK using the same 16 KB settings, or switch to a
   tun2socks library whose release binaries are already aligned.
3. Use 16 KB aligned AndroidX graphics-path / DataStore releases (or build them with 16 KB flags).
4. Recheck the APK with `zipalign -c -P 16 -v 4 app.apk` (for uncompressed .so) and install on a
   16 KB device/emulator.

Until then, debug builds show the system compatibility dialog on Pixel 9, but the app still works in
4 KB compatibility mode. Do not publish to 16 KB-only environments without the rebuild above.
