# Post Review Improvements Design

## Intent

Continue improving the recovered Android project in the areas already identified: save management, controller setup, accessibility and layout, startup diagnostics, and attribution. The work is for local development from the existing Java/JNI project.

## Goals

- Let players rename save slots and import or export the existing opaque native state files without changing their format.
- Let players remap supported physical gamepad buttons, restore default mappings, and use a larger, higher-contrast touch-control layout.
- Make startup failures understandable and provide copyable diagnostic details.
- Record what the checked-in native libraries reveal about their identity and architecture, and state what evidence is still missing to match their source.
- Add `محمد جمال نعمه` as the maintainer of these Android changes, while retaining existing author credits and third-party notices.

## Non-goals

- Do not build, test, package, sign, or install the app. The user separately requested a source repository push to GitHub.
- Do not replace any native library or import upstream native source unless its revision and JNI compatibility can be established.
- Do not remove or rewrite existing copyright or license text.
- Do not add ROMs, game content, external dependencies, or additional supported platforms.

## Constraints

- Keep Java 8, Android API 21 minimum, and the current Android Gradle Plugin and SDK settings.
- Keep the existing JNI declarations and saved-state file format unchanged.
- Perform save import and replacement through app-private files and avoid modifying a slot while a native save/load operation is using it.
- Keep all existing behavior and default physical gamepad mappings when a user has not customized them.
- The user's supplied display spelling is `محمد جمال نعمه`.

## Approaches

1. Replace the Android app and native bridge wholesale. This is too risky because the JNI source and exact native revision are unavailable.
2. Add features around the current Activity, controller, and native boundary, and document native provenance without claiming a source match. This preserves existing behavior and is the selected approach.
3. Fetch the latest upstream emulator sources and swap them into the project. This is not safe without an exact revision, wrapper compatibility, and complete license/source review.

## Design

### Native provenance

Inspect the checked-in ELF libraries for ABI, exported identity strings, and available build metadata. Record SHA-256 hashes and observed identifiers in a small project document. The current `libretro.so` files identify as Genesis Plus GX, but the binary string scan has not identified an upstream revision. Do not present a guessed source checkout as the source for these binaries.

### Save management

Keep the three current slots and the native state format. Give each slot a persisted editable label. Add explicit import and export actions for the currently selected slot using Android's document picker. Import into a temporary app-private file, reject empty input and files larger than 64 MiB, then queue the replacement through the existing native worker so a save/load cannot race with file replacement. Export by taking a private snapshot in that same worker queue, then write it to the chosen document on a background thread. Do not automatically load imported data.

### Controller and accessibility

Keep the current default physical mappings, but allow supported gamepad key codes to be reassigned and reset. Persist mappings in the existing preferences. Extend the control-size range and expose a one-tap high-contrast setting. Keep all current touch layout editing behavior and improve the control overlay's accessibility description.

### Startup diagnostics and credits

Keep the current Arabic/English strings and landscape interface. On startup failure, show a short localized explanation plus a diagnostics action that copies the stored error and device ABI details. In the credits screen, add the user as maintainer of the Android modifications without replacing the existing Android author or third-party credits.

## Verification

No Gradle build, automated tests, packaging, signing, installation, publishing, or push will be run. Review the changed source and documentation manually and report this limitation.
