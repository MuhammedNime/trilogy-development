# Post Review Improvements Implementation Plan

> **For agentic workers:** Implement the tasks in order. Keep all existing uncommitted changes. The user later authorized uploading this project to GitHub; commit/push only after the working tree has been reviewed and a destination is available. Do not build or run tests under the user's standing instruction.

**Goal:** Add safer save management, gamepad remapping, clearer startup diagnostics, accessibility improvements, and a native-library provenance record to the recovered Android project.

**Architecture:** Extend the existing Java Activity and controller around the current JNI boundary. Use Android document pickers and private temporary files for save exchange; leave native binaries untouched unless an exact source match is proven.

**Tech Stack:** Java 8, Android framework APIs, existing JNI libraries, Android Storage Access Framework.

**Spec:** `docs/superpowers/specs/2027-01-01-post-review-improvements-design.md`

## Global Constraints

- Preserve the existing `Arena` JNI declarations and native saved-state format.
- Preserve existing attribution and all license files.
- Keep API 21 minimum, Java 8, no new dependencies, and all current default mappings.
- Do not build, test, package, sign, or install.
- The user authorized committing and pushing to GitHub, but this checkout currently has no remote and GitHub CLI is not authenticated.
- Do not add ROMs, extracted art, or other game assets.

## Review Focus

- Save imports must not replace a slot while the native worker is reading it; all slot replacement is queued through the worker.
- Cancelled, empty, or unreadable document imports leave the selected slot unchanged and produce a clear message.
- A gamepad key-up removes the exact device/key mapping captured on key-down, including after remapping.
- A failed native startup provides enough copyable details to identify an ABI/library issue without exposing ROM contents.
- Native provenance documentation must distinguish observed binary strings from a confirmed upstream source revision.

## File Map

- `app/src/main/java/iq/alawi/trilogy/Arena.java`: SAF requests/results, save naming and transfer, remapping UI and dispatch, startup diagnostics, credits.
- `app/src/main/java/iq/alawi/trilogy/ControllerPad.java`: control size/contrast and accessible description.
- `README.md`: concise limits and link to native library provenance.
- `docs/native-library-provenance.md`: observed identifiers, per-ABI hashes, and missing evidence.

### Task 1: Record native library provenance

**Files:** `README.md`, create `docs/native-library-provenance.md`.

- [x] Record each tracked native library's path and SHA-256 hash.
- [x] Record the observed `Genesis Plus GX` and `libretro` identity strings in `libretro.so`, its GNU build IDs, and that no source revision was identified from available metadata or indexed public search.
- [x] State that no matching C/C++ source or JNI wrapper source is present and list the exact evidence needed to establish a source match (original build project or revision/build metadata).
- [x] Add a README link without changing any license or commercial-use wording.

### Task 2: Add named save slots and safe import/export

**Files:** `Arena.java`.

- [x] Add persisted names for all three slots and a rename action for the selected slot; preserve the current empty/timestamp display.
- [x] Add `ACTION_OPEN_DOCUMENT` and `ACTION_CREATE_DOCUMENT` flows for the selected slot's opaque state file.
- [x] Copy imported data to a unique temporary app-private file, reject empty/unreadable input and files over 64 MiB, and enqueue final replacement through the native worker.
- [x] Export only an existing state file; snapshot it in native-worker queue order, write it via streams on a background thread, and report failure without changing the slot.
- [x] Do not automatically load imported data; keep the existing Restore action as the explicit load path.
- [x] Keep all result handling separate from the ROM picker request and do not alter JNI state calls.

### Task 3: Add physical gamepad remapping and control accessibility options

**Files:** `Arena.java`, `ControllerPad.java`.

- [x] Add a capture flow that assigns supported gamepad key codes to the existing directional, face-button, and Start actions, persists them, and clears matching held-key state safely.
- [x] Keep current mappings as defaults and add a reset-to-default action.
- [x] Reject duplicate gamepad key assignments so one physical key cannot trigger multiple actions.
- [x] Increase the supported on-screen control scale maximum and add a one-tap high-contrast preset that sets full opacity.
- [x] Update the control view's complete accessibility description when the app language changes and retain current touch layout editing.

### Task 4: Add startup diagnostics and maintainer credit

**Files:** `Arena.java` and localized resources if required.

- [x] Keep a technical startup diagnostic separate from the short localized user-facing explanation.
- [x] Add a diagnostics action that copies the error detail and supported ABI/device version information to the clipboard.
- [x] Add `محمد جمال نعمه` as the maintainer of Android modifications in the home/credits UI, preserving the original Android developer credit and emulator/third-party credits.
- [x] Review all new Arabic/English labels and the existing license display.

## Completion Notes

- Do not run build or tests; this is an explicit user constraint. Perform source-level manual review only and state the remaining verification gap.
- GitHub upload is blocked until a repository destination is provided and the user authenticates GitHub CLI in this environment.
