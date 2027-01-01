# Native library provenance

This record describes the native binaries present in this checkout. It does not claim that an upstream source checkout is an exact match.

## Observed identity

- The `libretro.so` binaries contain the printable identity strings `libretro.so` and `Genesis Plus GX`.
- The available printable strings do not identify an upstream source revision or release version.
- The `libretro.so` binaries have GNU build IDs, but the IDs alone do not identify a source commit. The `libarena.so` binaries have no GNU build-ID note.
- The `libarena.so` binaries contain the `Arena` and `libretro` strings, consistent with an Android/JNI bridge, but no native source for that bridge is present here.
- The checkout contains no C/C++ source, build scripts, debug symbols, or build metadata that ties either binary to a specific upstream commit.

## SHA-256 by ABI

| ABI | Library | SHA-256 |
| --- | --- | --- |
| `arm64-v8a` | `libarena.so` | `BC33C65B97CD7AC8EC95E464F9CAD3803F2E29CFE6F25A66BD444DA71A31A839` |
| `arm64-v8a` | `libretro.so` | `50ECEAFE6E8DBAAC5F1D94110793173639CA31499E49062E3BABF95AE92D858C` |
| `armeabi-v7a` | `libarena.so` | `3AFA397ACA6DBA66F22A62CC8C040E32B50FE13C4C33FFC40D462A65748BFB0D` |
| `armeabi-v7a` | `libretro.so` | `3C8B329789B2FABAFCFCB9538B0DB05583A714E83BE6872B6334DBB07CBCD810` |
| `x86_64` | `libarena.so` | `AD76067932EE2F00A56D88FD86C36BB73DBC887DA3A5690F10C72ADAD9EE9CBB` |
| `x86_64` | `libretro.so` | `E0AB05CA3175034FBD2B10CE8EB994DF6A3C12718D54ACB41E81741B7DE45A60` |

## GNU build IDs

| ABI | Library | Build ID |
| --- | --- | --- |
| `arm64-v8a` | `libretro.so` | `21911f94601c2a7ce2f45287691a19d91680f7f6` |
| `armeabi-v7a` | `libretro.so` | `49e4e55ca32361b3681984cc74968341b9517cb3` |
| `x86_64` | `libretro.so` | `f9a3ee36112b24ee0323523dc48c287054ed51fd` |

## What is needed for an exact source match

At least one reliable link is needed between these binaries and source: the original build project or release bundle, the exact upstream commit and build configuration, or matching debug/build metadata. Until that evidence is available, changing or replacing the native libraries with a current upstream checkout could break the Java JNI contract and would not establish that the new source corresponds to the existing binaries.
