# Archive Studio

A native Android **binary archive manager & editor** built with **Kotlin** and **Jetpack Compose**, featuring a vibrant neon dark glassmorphism interface.

## Features
- **Glassmorphism Dark UI**: Deep purple (`#1A0033`) → hot pink (`#FF35C8`) → cyan (`#00D9FF`) animated gradient backdrop, frosted glass cards (15% white alpha, `20.dp` rounded corners, `1.dp` glowing border), neon glow buttons, Space Grotesk & JetBrains Mono fonts, and haptic feedback.
- **11 Functional Studio Modules**:
  1. **Read Archive** — Inspect and extract `.astd` (Archive Studio binary) and standard `.zip` archives with SAF picker, progress bar, pause/resume/cancel, and live log console.
  2. **Write Archive** — Pack workspace staging files into `.astd` or `.zip` with optional ZLIB compression and AES-256-CBC encryption.
  3. **Rebuild Archive** — Merge overlay edits from `workspace/edited` back into a rebuilt archive.
  4. **Protect Archive** — Protect user archives using AES-256-CBC (PBKDF2 + random IV), Byte-XOR stream transform, or reversible seeded block permutation.
  5. **Custom Archive** — Configure format version, ZLIB compression level (`0–9`), XOR, and block permutation layout.
  6. **Asset Customizer** — Apply profile presets and inspect generated `manifest.json` before rebuilding.
  7. **Advanced Customizer** — Tune byte alignment (`8B–64B`), checksum mode (`CRC32` / `SHA256`), and batch metadata rules.
  8. **Bytecode Editor** — Interactive hexadecimal & ASCII binary inspector/editor with live CRC32 and SHA-256 checksums.
  9. **Text Editor** — Monospace editor for JSON, XML, CFG, and text files with JSON validation/formatting.
  10. **Vault** — Local AES-256-CBC encrypted file vault (`.avlt`) with SHA-256 integrity preview.
  11. **Cleanup** — Real workspace folder storage breakdown with delete confirmation dialogs and demo bundle regeneration.

## Architecture
- `com.example.data.archive`
  - `BinaryReader.kt` — Little-endian `BinaryReader` & `BinaryWriter` (`u1`, `u2`, `u4`, `u8`, `i4`, `bytes`, length-prefixed UTF-8 `string`).
  - `ArchiveModels.kt` — `ArchiveInfo`, `ArchiveEntry`, `ProtectionMode`, `StudioTool`, `ArchiveOperationState`, and helpers.
  - `CipherModule.kt` — Standard JCA `AES/CBC/PKCS5Padding` + `PBKDF2WithHmacSHA256`, byte-XOR, reversible block permutation, CRC32, SHA-256.
  - `ArchiveFile.kt` — Reads `.astd` v1/v2 binary containers and standard `.zip` archives with path-traversal protection.
  - `RepackEngine.kt` — Writes, rebuilds, protects, and custom-packs `.astd` and `.zip` archives.
  - `WorkspaceRepository.kt` — Zero-permission SAF (`DocumentFile`) import/export and workspace management with a pre-seeded `demo_bundle.astd`.
- `com.example.ui.viewmodel.ArchiveStudioViewModel` — `StateFlow` state management with `Dispatchers.IO` coroutines and cooperative Pause/Resume/Cancel.
- `com.example.ui.components` — `NeonGradientBackground`, `GlassCard`, `NeonButton`, `GlassActionButton`, `StudioTopBar`, `StudioProgressCard`, `StudioLogConsole`.
- `com.example.ui.screens` — Splash, Home, reusable Operation screen, Customizer, Bytecode Editor, Text Editor, Vault, and Cleanup screens.

## Permissions
Uses Android **Storage Access Framework (SAF)** via `ActivityResultContracts.OpenDocument` and `OpenDocumentTree` with `androidx.documentfile:documentfile`, requiring no broad storage permissions.
