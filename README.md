# OpenZelesta

Full restored source code of the **Zelesta** Minecraft 1.21.11 Fabric client (`zelesta-mod.jar`, 231 modules + HUD engine + neural aim system) and its **ZelestaLauncher** (`ZelestaLauncher.exe` build `1.0.0-36eab2c525c9` + JavaFX launcher + native libraries), cleanly de-vendored so the client runs as a normal pure-Java Fabric mod and the launcher runs locally without contacting any Zelesta backend.

All original vendor protection, authentication, HWID, attestation, telemetry, and encrypted-payload code is **kept in source** for reference and documentation, while its call sites and entry points are stubbed out.

> **Backup Mirror (Anti-DMCA / Anti-Takedown):** https://deobf.su/yxzero/openzelesta

> **Credits:** Most of the reverse engineering, unpacking, native lifting, bytecode-equivalence verification, C++ reconstruction, and renaming was done by **Claude Opus 5.6 (xhigh)**. Final key recovery (`health_key` / `attest_key`), full vendor de-coupling / stubbing, pure-Java client conversion, pretrained Neuro brain extraction, and repository cleanup were done by **Gemini 4 Neon (xhigh)**.

---

## Repository Layout

| Path | Description | Original Shipped Artifact |
| --- | --- | --- |
| `client/` | Fabric mod for Minecraft 1.21.11 (Java 21). Runs standalone in pure Java — no native DLL and no `payload.dat` required. | `zelesta-mod.jar` + encrypted `assets/zelesta/payload.dat` |
| `client/shaders/`, `client/tools/` | Plaintext GLSL shaders and `veil_shaders.py` to encrypt/decrypt `ShaderSourceList.java`. | Encrypted strings in `ShaderSourceList` |
| `client/native/` | Restored C++ source of the game's native DLL (kept for reference; not loaded by the client mod). | `zelesta-native.dll` (VMProtect) |
| `launcher/` | JavaFX 21 launcher and in-memory `Boot` loader, stubbed to run directly in local/offline mode. | `app/launcher.zenc` + `app/boot` |
| `launcher/native/` | Restored C++ source of the launcher's native guard/attestation DLL (kept for reference; not loaded). | `zelesta-launcher-native.dll` |
| `launcher/stub/` | Restored C++ source of the outer self-extracting EXE wrapper. | `ZelestaLauncher.exe` (VMProtect) |
| `launcher/tools/` | `make_launcher_exe.py` packing script (written clean to match `stub/src/pack.cpp`). | — |
| `native-shared/` | Shared C++ helpers used by both DLLs and the stub (`xorstr`, `sha256`, `jvm_check`, `process_guard`, `telemetry`, TweetNaCl). | Embedded in native binaries |

---

## What Changed for Standalone Use

- **Pure-Java client mod (`client/`)**:
  - All 77 native gameplay/rotation/movement math formulas from `client/native/src/engine/gameplay.cpp` (using the default tuning values from `entitlements.cpp`) are implemented directly in Java in `zelesta.engine.NativeMath` and dispatched from `PreLaunch.invokeNative0` / `invokeNativeF1..F6`.
  - `PreLaunch.onPreLaunch()` skips DLL loading, JVM debug-argument rejection, `LauncherLink` IPC, `payload.dat` decryption/class-defining, entitlements, and `purgeOwnJar()` (the original vendor startup flow is preserved in `PreLaunch.onPreLaunchVendor()`).
  - `PreLaunch.confirmNativeTrust(Class)` sets `nativeTrustAnchor` and `nativeModuleGate` to `true` via reflection, unlocking all 14 native-gated modules (`AttackAura`, `AutoTotem`, `BackTrack`, `CombatPlacer`, `CrystalAura`, `MaceAura`, `MaceElytraTarget`, `PearlFeint`, `ShieldDesync`, `TriggerBot`, `Disabler`, `ElytraBoost`, `Scaffold`, `Speed`) and `GcdUtil`. All 231 modules are available.
  - `StringVeil.foldSeed()` is implemented directly in Java.
  - `NeuroNative` defaults to pure-Java mode (`LOADED = false`), routing `NeuroPolicy` through its built-in pure-Java `NeuroGraph` interpreter.
  - The pretrained neural aim model (`extra.bin` from `payload.dat`, decrypted from AES-256-GCM to raw `NBRN` v6 format) is bundled at `client/src/client/resources/assets/zelesta/defaults/neuro/brain.bin`, and `NeuroStore` reads/writes plaintext `NBRN`/`NREC` directly (still falling back to decryption if an older encrypted file is present).
  - `LauncherLink` and `PlayerPresence` are completely stubbed out (no IPC socket/pipe, no ticket/health-proof checks, no `zelesta.win` presence calls).
- **Standalone launcher (`launcher/`)**:
  - `Boot.main` no longer loads `zelesta-launcher-native.dll` (`NativeGuard`).
  - `Main`, `AntiDebug`, `AntiVm`, `DeviceId`, `Api`, `App`, `LoginView`, `MainView`, `GameInstaller`, `GameProcess`, and `Mods` are stubbed so the launcher enters directly into a local `LIFETIME` profile, skips all `zelesta.win` API/auth/HWID/session/telemetry/log-sanitizing/attestation calls, fetches Java 21 directly from Adoptium (bypassing the signed `/launcher/version` JRE manifest), and launches Minecraft with a local `zelesta-mod.jar` (resolved from `-Dzelesta.mod`, `~/.zelesta/zelesta-mod.jar`, `~/.zelesta/modules/zelesta-mod.jar`, or `mods/`).
  - `launcher/stub` disables process DACL hardening, debugger/VM scanning, watch threads, TPM/DPAPI manifest sealing, and security-alert WinHTTP reporting while keeping the original implementations intact.
  - Both recovered Ed25519 private signing keys (`client/native/src/engine/health_key.cpp` and `launcher/native/src/attest_key.cpp`) are restored into the reference C++ sources in their original XOR-split format.

---

## Protections in Zelesta & How Every Layer Was Defeated

Both binaries were analyzed strictly inside an isolated offline VMware environment with static unpacking, emulation, and controlled instrumentation — never executed directly on the host.

### 1. Outer Launcher Stub (`ZelestaLauncher.exe`)

| Protection | Mechanism | How It Was Defeated |
| --- | --- | --- |
| **VMProtect 3.x** | Packed executable sections (`.eEh0`/`.eEh1`/`.eEh2`), mutated imports, and 3 virtualized helper routines (pack verification, integrity check, `.zenc` decryption). | Dumped at OEP (`0x14005CC68`) inside the offline VM, rebuilt PE headers, relocations, and 901 import call sites (`719` in `.text`, `182` in mutated regions). The remaining VMProtect bytecode routines were emulated to recover exact algorithms and restored cleanly in C++ (`launcher/stub/`). |
| **Overlay & Encrypted JAR (`launcher.zenc`)** | Appended `ZLSEPOCH` + 32-hex epoch ID + jpackage ZIP + `ZELPAK01` footer + `ZELSIG01` build signature; `app/launcher.zenc` encrypted with AES-256-GCM (12-byte nonce + ciphertext + 16-byte tag) using an XOR-split 32-byte key (`00914840...97ed3fb4`) and piped over `stdin` to `javaw.exe` (`zelesta.boot.Boot`) so the decrypted JAR never touches disk. | Extracted the XOR-split AES key from the unpacked/emulated stub (`stub/src/pack_key.h`), parsed the overlay trailer statically, and decrypted `launcher.zenc` offline to the exact `launcher.jar`. |
| **Installation Integrity Seal (`.integrity`)** | `ZLSI03` container combining a SHA-256 manifest of every file in the unpacked launcher dir, Windows DPAPI (`CryptProtectData` with directory-bound entropy), a TPM ECDSA-P256 signature (`ZelestaIntegritySealV2` via `NCrypt`), and an HMAC-SHA256 keyed with an XOR-split secret. | Recovered format, entropy derivation, and secret halves from the stub (`stub/src/integrity.cpp`); bypassed in `stub/src/main.cpp` for standalone builds. |
| **Process Hardening, Anti-Debug, Anti-VM, Telemetry** | Restrictive process DACL (SYSTEM full / user limited), `NtSetInformationThread(ThreadHideFromDebugger)`, parent & running-process blacklist (`x64dbg`, `ida64`, `wireshark`, `ghidra`, `recaf`, etc.), hardware-breakpoint DR0–DR3 check, kernel-debugger device probes, RDTSC/CPUID timing check, CPUID hypervisor / VMware / VBox / QEMU BIOS & device checks, and WinHTTP POST alerts to `/api/v1/launcher/security/alert`. | Disassembled and reconstructed completely (`stub/src/guard.cpp`, `stub/src/diagnostics.cpp`, `native-shared/shared/process_guard.cpp`, `telemetry.cpp`), bypassed during VM analysis, and stubbed out in source. |

### 2. Launcher Java & Native Guard (`launcher.jar` + `zelesta-launcher-native.dll`)

| Protection | Mechanism | How It Was Defeated |
| --- | --- | --- |
| **Java Obfuscation (112 classes)** | Arabic/Unicode identifier renaming, control-flow flattening, opaque constants, and `StringVeil` string encryption whose LCG seed is scrambled through native `NativeGuard.foldSeed(int)` (which XORs in `0x51A7BEEF` if tampering is flagged). | Reversed `foldSeed(x)` (`h = (x ^ 0xA17C3F59) * 0x85EBCA6B; h ^= h >>> 13; h *= 0xC2B2AE35; h ^= h >>> 16`), wrote a custom bytecode deobfuscator to decrypt all 3,194 launcher strings and undo control-flow flattening, decompiled with Vineflower/CFR, renamed all symbols, and proved **1,315 / 1,315** methods equivalent against the shipped bytecode. |
| **`zelesta-launcher-native.dll` (`NativeGuard`)** | Compile-time `XorStr` string encryption, JVMTI/command-line forbidden-flag checks, `jvm.dll` Authenticode & `.text` integrity check, 4 KiB-paged `.text` hash watchdog over itself and `jvm.dll`, `JVM_DefineClass*` prolog hook detection, hardware breakpoints, Java attach-pipe detection (`\\.\pipe\javatool<pid>`), and WinHTTP security alerts. | Analyzed statically (plain x64 code + `XorStr`) and reconstructed completely in `launcher/native/`. Bypassed in `Boot.java` and stubbed inside `launcher/native/src/guard.cpp`. |
| **HWID, TPM Device Key, Installer Stamp & Pinned TLS** | MachineGuid + WMI motherboard/CPU/disk serials + persisted CNG/TPM ECDSA-P256 key (`ZelestaDeviceKeyV1`) signing `/launcher/challenge` nonces; Ed25519-signed `build-metadata.json` (`ZLS-INSTALLER-V2`) with local blocklist; TLS pinned to custom roots (`pinned-roots.pem`); Ed25519-signed JRE manifest (`ZLS-JRE-V1`). | Fully reconstructed in `DeviceId`, `InstallerStamp`, `Api`, `GameInstaller`, and `launcher/native/src/device_key.cpp`; all entry points stubbed out for offline/local operation. |
| **Parent-Child Attestation (`ZLS-ATTEST-V2`)** | Named pipe `\\.\pipe\ZlsAttest_<pid>_<hex>` with restricted DACL; verifies client PID via `GetNamedPipeClientProcessId`, HMAC-SHA256 over `"REQ\|" \| parentPid \| childPid \| sessionHash`, and responds with HMAC + an **Ed25519 signature** (`"ZLS-ATTEST-V2\0" \| "ACK\|" \| ... \| challenge`) using a hidden 64-byte secret key in the launcher DLL. | Disassembled the `.a1s0` key-reconstruction routine in `zelesta-launcher-native.dll`, extracted the two XOR-split 64-byte halves, and mathematically verified that the derived Ed25519 public key matches the embedded public key in `client/native/src/security/parent_attest.cpp`. Restored into `launcher/native/src/attest_key.cpp` and stubbed out at runtime. |
| **Encrypted Cloud Delivery & IPC (`GameLink`)** | Launcher downloads AES-256-GCM encrypted `zelesta-mod.jar` (`ZPKG3`, key unwrapped via HKDF-SHA256 envelope) and `zelesta-native.dll` (Ed25519 signed `ZLS-NATIVE-DLL-V1`), runs the game inside a kill-on-close Windows Job Object, scrubs JVM env vars (`JvmGuard`), sanitizes logs (`LogSanitizer`), and communicates over an encrypted named pipe / loopback TCP link (`GameLink`) passing session secrets, payload keys, rolling tickets, entitlements, and health proofs. | Captured the delivered package and session payload key inside the offline VM during analysis, restored the full protocol in `GameLink` / `ModulePackage` / `NativeDelivery`, and bypassed the entire pipeline in `MainView` + `GameProcess` to launch a local mod JAR directly. |

### 3. Game Client Mod & Native Library (`zelesta-mod.jar` + `zelesta-native.dll`)

| Protection | Mechanism | How It Was Defeated |
| --- | --- | --- |
| **Encrypted `assets/zelesta/payload.dat` (`ZCPK` v4)** | Only 253 bootstrap/mixin classes are visible in the shipped JAR; the remaining **1,376 classes**, class-hash manifest, and neural aim weights (`extra.bin`) live inside AES-256-GCM encrypted `ZCPK` v4 blocks (HKDF-SHA256 index key, per-entry AAD) decrypted and passed to `JNIEnv::DefineClass` by `zelesta-native.dll`. | Decrypted `payload.dat` offline with the session payload key (`unpack_payload.py`), restored all 1,376 classes directly into the normal Java source tree, and removed the `payload.dat` requirement. |
| **Native Obfuscator (`native0` + 515 JNI-compiled Java methods)** | 515 Java methods were transpiled to native x64 code inside `zelesta-native.dll` (protected by VMProtect) and bound via `native0.Loader`. | Unpacked `zelesta-native.dll` in the offline VM, repaired imports, lifted all 515 native methods back into readable Java, and verified equivalence by running the original machine code in an emulator against the restored Java methods across **371,766 test runs** with 0 differences. |
| **Java Obfuscation & Shader Veiling** | Same `StringVeil` + `foldSeed` string encryption, control-flow flattening, opaque predicates, and XOR+Base64-encrypted GLSL shaders in `ShaderSourceList`. | Decrypted all strings, restored control flow and Lombok annotations, recovered plaintext shaders into `client/shaders/` (`client/tools/veil_shaders.py`), and proved **17,497 of 17,502** client methods bytecode-equivalent (the remaining 5 are trivial compiler/record-placement differences verified at runtime). |
| **VMProtect + Direct Syscalls + Anti-Tamper Watchdog (`zelesta-native.dll`)** | Direct syscalls inferred from `ntdll.dll`'s export table (`NtQueryInformationProcess` / `NtQueryInformationThread`) bypassing user-mode hooks; checks for debug port/object/flags, patched `ntdll.dll`/`jvm.dll` prologs, `JNIEnv::DefineClass` table hijacking, JVMTI class-dump/redefine capabilities, foreign/injected threads, 1 MiB incremental `.text` SHA-256 baselines, and delayed random 25–70s crash termination (`termination.cpp`). | Unpacked and fully reconstructed in `client/native/src/security/`. Eliminated at runtime by moving all real functionality (gameplay math + neural inference) into pure Java so `zelesta-native.dll` is never loaded. |
| **Silent Tamper Poisoning, Module Gates & Server Entitlements** | 14 core modules + `GcdUtil` check `nativeModuleGate` / `nativeTrustAnchor` set by `PreLaunch.confirmNativeTrust(Class)`. Without a valid Ed25519-signed ticket (`ZLS-GAME-TICKET-V2`) and entitlement blob (`ZLS-ENTITLE-V2`), `confirmNativeTrust` throws `E404`. If tampering is flagged (`isTampered()`), `gameplay.cpp` silently injects a 45° sine aim wobble (`tamperWobble`) and scales tuning constants by `0.001x`, while `revokeModuleGates()` flips module gates off. | Reconstructed all 77 math formulas in `gameplay.cpp` (verified against the original machine code across **45,896 random inputs**, 0 differences) and ported them cleanly to pure Java in `NativeMath.java` using the built-in default tuning constants. `PreLaunch.confirmNativeTrust` unlocks every gated class directly. |
| **Ed25519 Health Proof (`ZLS-HEALTH-V3`)** | Periodic 80-byte `ZHP` v3 health proofs signed inside the VMProtected `zelesta-native.dll` using an embedded 64-byte Ed25519 secret key and reported back to the launcher/server to prove intact `.text` baselines and live entitlements. | Emulated the VMProtected key-material routine inside the offline VM to recover the exact 64-byte Ed25519 secret key and verified its signature output against the original DLL's emulated output. Restored in `client/native/src/engine/health_key.cpp` and stubbed out at runtime. |
| **Bootstrap Self-Purge & Class Hash Verification** | `PreLaunch` verified SHA-256 hashes of every visible `.class` against `class-hashes.txt` in both Java and C++ (`verifyClassHash`), and registered a shutdown hook (`purgeBootstrapJar`) that renamed, pattern-overwrote, and deleted `zelesta-mod.jar` on exit. | Disabled in `PreLaunch.java` and `bootstrap_purge.cpp` / `class_integrity.cpp` (originals preserved). |
| **Encrypted Pretrained Neuro Model (`extra.bin`)** | The neural aim model shipped in `payload.dat` was encrypted with AES-256-GCM using `SHA-256("JajkoBonzoWARE")` (causing a vendor bug where the DLL couldn't load its own embedded brain because it expected raw `NBRN` bytes). | Decrypted `extra.bin` into clean plaintext `NBRN` v6 (`76,466` parameters, `Shape[54, 48, 64, 4, 12]`), bundled it at `assets/zelesta/defaults/neuro/brain.bin`, and updated `NeuroStore` to load/save plaintext directly. |

---

## Building

### Client Fabric Mod (Minecraft 1.21.11, Java 21, Gradle 9.4+)

```powershell
cd client
gradle build
```

Output: `client/build/libs/zelesta-mod-1.0.jar`. Drop it into a Fabric 1.21.11 `mods/` folder alongside `fabric-api` and `sodium` — no native DLL or launcher required.

### Launcher (JavaFX 21)

```powershell
cd launcher
gradle build imageApp
```

Output: `launcher/build/libs/launcher.jar` and `launcher/build/image/ZelestaLauncher/app/`.

### Optional Native / Stub C++ Targets (Windows x64, MSVC + CMake + JDK 21)

```powershell
# Launcher self-extracting stub (optional; requires packing with launcher/tools/make_launcher_exe.py)
cmake -S launcher/stub -B launcher/stub/build -A x64
cmake --build launcher/stub/build --config Release

# Reference native DLLs (not required at runtime in standalone mode)
cmake -S client/native -B client/native/build -A x64
cmake --build client/native/build --config Release

cmake -S launcher/native -B launcher/native/build -A x64
cmake --build launcher/native/build --config Release
```

To pack a standalone `ZelestaLauncher.exe` (without needing the launcher native DLL):

```powershell
python launcher/tools/make_launcher_exe.py `
  --stub launcher/stub/build/Release/ZelestaLauncher.exe `
  --app launcher/build/image/ZelestaLauncher/app `
  --runtime <path-to-jdk21-jlink-runtime> `
  --jar launcher/build/libs/launcher.jar `
  --out ZelestaLauncher.exe
```

---

## Known Original Vendor Quirks Preserved

- `Phase` adds `5.9E-315` to a height (the lower 32 bits of `0.01`).
- `InventoryPresetManager` tests for "no free slot" with `< 0`, though the search returns `0`.
- Shaders in `client/shaders/` can be edited in plaintext and re-encoded into `ShaderSourceList.java` via `python client/tools/veil_shaders.py`.
