# Source Improvements Design

## Intent

Make the recovered Android project reliable to edit and usable from a clean Git checkout, while keeping the existing JNI core and gameplay behavior intact. The user asked to implement the reviewed improvements and previously specified that no APK or Gradle build should be produced.

## Goals

- Replace JADX-damaged startup, ROM-copy, audio, and shutdown paths with readable Java.
- Support a locally bundled ROM when present and let the user select a legally obtained ROM when it is absent.
- Make required visual resources available in Git without adding the extracted game artwork or ROM.
- Split the screen renderer and touch controller from the Activity while preserving JNI method names and signatures.
- Add a searchable moves guide from the existing `moves` asset, plus useful control, volume, and save-slot settings.
- Preserve all existing license and attribution text.

## Non-goals

- Build, install, sign, publish, or push the app.
- Modify or replace the native emulation core.
- Add `game.bin`, extracted game art, or any other protected game asset to Git.
- Remove or rewrite third-party license notices.
- Raise `minSdkVersion` or add external libraries.

## Constraints

- Java 8 source compatibility and Android API 21 minimum.
- Preserve native declarations and their names in `Arena` because the `.so` files are the only JNI implementation available.
- Keep a local `app/src/main/assets/game.bin` usable, but make a clean checkout explain how to select a user-provided ROM.
- Do not run Gradle, tests, or produce an APK in this task.

## Approaches

1. Keep everything in `Arena.java` and repair it in place. Lowest structural risk, but leaves the recovered Activity difficult to maintain.
2. Rewrite the app around a new framework or replace the native core. Not suitable: the JNI source is missing and the user wants to continue from the existing project.
3. Keep the existing Activity and JNI boundary, clean the damaged lifecycle/audio/ROM code, and extract the renderer and touch controls into small Java classes. Recommended because it improves readability without changing the emulation ABI.

## Design

The Activity owns menus, preferences, ROM selection, and lifecycle. A dedicated renderer owns the framebuffer view. A dedicated touch controller owns button drawing, hit testing, touch tracking, and layout persistence through a narrow listener interface. Audio playback uses a bounded queue with explicit buffer ownership and deterministic shutdown. ROM preparation copies to a temporary file and renames only after validating the expected 10 MiB size; if the asset is absent, the user can select a local ROM through Android's document picker.

The moves guide reads the existing plaintext asset and presents fighter sections with filtering. Settings add touch-button scale and opacity, a persisted audio-volume control, visible save-slot timestamps, and physical gamepad key mapping. The app icon and menu art use new original vector resources with names distinct from the ignored extracted images.

## Verification

Review the full diff, search for remaining synthetic-lambda references and suspicious decompiler catch scaffolding, inspect resource references and Git tracking, and run `git diff --check`. No build or automated test is run, by the user's instruction.
