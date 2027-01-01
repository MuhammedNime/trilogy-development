# Recovered Android Source Improvements Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Make the recovered Android project maintainable and usable from a clean Git checkout without building or publishing it.

**Architecture:** Keep the existing `Arena` JNI declarations and Activity behavior as the compatibility boundary. Clean startup and lifecycle code, then extract rendering and touch input, and add features by extending the existing Java UI and preferences.

**Tech Stack:** Java 8, Android framework APIs (minimum API 21), Android Storage Access Framework, existing native `.so` files.

**Spec:** `docs/superpowers/specs/2027-01-01-source-improvements-design.md`

## Global Constraints

- Do not run Gradle, tests, APK packaging, signing, installation, publishing, or Git push.
- Do not add the local `game.bin` or extracted artwork to Git.
- Preserve `LICENSE.txt` and all JNI method names/signatures.
- Keep Java 8 and `minSdkVersion 21`; add no dependencies.
- Keep behavior available when a local `game.bin` asset is present.

## Review Focus

- Missing, truncated, or invalid ROM: show a useful error and never initialize the native core from a partial file. (Task 1: static path and cleanup review.)
- Activity is paused or destroyed while the native or audio loop is active: clear input and stop owned threads/resources. (Task 1 and Task 2: lifecycle and ownership review.)
- A Git checkout without ignored extracted media: all manifest and Java resource references resolve to tracked original resources. (Task 5: resource and Git index review.)
- Multi-touch, `ACTION_CANCEL`, and gamepad key-up events: no stuck input bits. (Task 2 and Task 4: touch/key path review.)
- Arabic text, empty search, missing moves asset, and empty save slots: UI stays usable with a clear empty state. (Task 3 and Task 4: source-path review.)

## File Map

- `Arena.java`: Activity, preferences, menus, JNI declarations, lifecycle, ROM setup, and feature wiring.
- `GameScreen.java`: framebuffer `View` and aspect-ratio rendering.
- `ControllerPad.java`: custom on-screen controls, touch tracking, drawing, and layout settings.
- `AudioOutput.java`: bounded PCM queue, `AudioTrack`, volume, and shutdown.
- `app/src/main/res/drawable/app_icon.xml`, `menu_art.xml`: tracked original vector resources.
- `app/src/main/res/values/public.xml`, `AndroidManifest.xml`: resource and app icon references.
- `README.md`: source recovery boundary, ROM setup, licenses, and no-build status.
- `app/build.gradle`: remove stale test-runner declaration and stop globally suppressing Lint failures; keep current SDK versions unchanged.

### Task 1: Repair startup, ROM setup, lifecycle, and JNI error reporting

**Files:** `Arena.java`

- [x] Rewrite ROM preparation with try-with-resources, temporary-file copy, 10 MiB validation, and atomic same-directory rename.
- [x] Keep bundled asset startup when `game.bin` exists; when it is absent, show an import action and launch `ACTION_OPEN_DOCUMENT`.
- [x] Copy selected documents to private storage on a worker thread, validate before replacing the usable ROM, and surface failures in the UI.
- [x] Rewrite the emulation loop with one cleanup path; stop the audio worker and close the native core exactly once.
- [x] Handle native library load failures as a visible startup error while preserving the native declarations and names.
- [x] Ensure pause clears input, destroy signals and interrupts the worker, and a worker that fails does not leave the loading menu stuck.
- [x] Review all normal and failure paths in the modified methods; no build or tests.

### Task 2: Extract renderer, controller, and audio output

**Files:** Create `GameScreen.java`, `ControllerPad.java`, `AudioOutput.java`; modify `Arena.java`.

- [x] Move framebuffer rendering into `GameScreen` with a callback for the existing JNI `frame(int[])` call.
- [x] Move touch control drawing and hit testing into `ControllerPad`; define a listener for mask updates, quick save/load, menu, fatality selection, and layout save.
- [x] Preserve multi-pointer behavior and clear all mask bits on `ACTION_CANCEL` and key release.
- [x] Move PCM block queues and `AudioTrack` ownership into `AudioOutput`; return each block exactly once and release the track in `finally`.
- [x] Wire existing Arabic labels and state to the new components without changing JNI behavior.
- [x] Review constructor and callback references; no build or tests.

### Task 3: Add a searchable fighter moves guide

**Files:** `Arena.java`; optionally create `MoveGuide.java` if a focused parser improves the Activity.

- [x] Parse fighter headings and their move lines from the existing `moves` asset without modifying the asset.
- [x] Add an Arabic/English menu entry and a text filter that narrows the fighter list.
- [x] Show the selected fighter's move section and a clear message for missing/empty data.
- [x] Keep filtering and navigation on the UI thread with no external library.
- [x] Review Arabic labels and empty states; no build or tests.

### Task 4: Improve controls, audio, saves, and physical gamepad input

**Files:** `Arena.java`, `ControllerPad.java`, `AudioOutput.java`.

- [x] Add persisted button scale and opacity settings and apply them to every drawn control.
- [x] Add persisted volume control and apply it to the active `AudioTrack`.
- [x] Show each save slot's last-modified time when present and keep empty slots clearly labeled.
- [x] Map Android gamepad D-pad and face/start buttons to the existing input bit mask; release bits on key-up and clear on pause.
- [x] Review bounds, defaults, and preference keys; no build or tests.

### Task 5: Make the project checkout complete and document its limits

**Files:** Create vector drawables; modify `AndroidManifest.xml`, `Arena.java`, `public.xml`, `app/build.gradle`, `README.md`.

- [x] Add original vector app icon and menu art using resource names distinct from ignored extracted images.
- [x] Update manifest and source references and resource declarations to the new tracked drawables.
- [x] Remove the unused instrumentation-runner declaration and the global `abortOnError false` setting; do not change SDK versions or add dependencies.
- [x] Update README with ROM import instructions, native source limitation, retained license obligations, ignored local files, and explicit no-build status.
- [x] Confirm `game.bin`, extracted `cover.jpg`, and extracted `icon.png` remain untracked and that `LICENSE.txt` is unchanged.
- [x] Run `git diff --check` and perform a final source/reference audit only; do not run Gradle or tests.

## Completion Notes

- A code review caught a late native-init callback race, missing physical Z mapping, and unclear empty-slot labels; all three were corrected.
- Static verification: `git diff --check` is clean, all 7 Android XML files parse, Java source brace counts balance, and resource references use the new vector assets.
- Gradle, tests, APK packaging, signing, installation, and pushing were not run.
