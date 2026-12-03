# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

hidapi4k is a JVM 25 FFM (Foreign Function & Memory) binding library for [libusb/hidapi](https://github.com/libusb/hidapi), written in Kotlin. It uses Java's `java.lang.foreign` API to call native hidapi functions at runtime, without JNI.

## Build Commands

```bash
# Build all modules
./gradlew build

# Build native library (requires Zig 0.15.2 and libudev-dev on Linux)
cd zig && zig build -Doptimize=ReleaseFast

# Download pre-built native libraries and assemble JARs
# (from the GitHub release in -Phidapi4k.nativesRelease, default natives-0.15.11;
#  or -Phidapi4k.nativesDir=<dir> with <dir>/natives-<os>-<arch>/<lib>, as CI does)
./gradlew :hidapi-natives:assemble

# Publish to the local Maven repository (signing is skipped when no key is configured)
./gradlew publishToMavenLocal -Pversion=0.0.0-test

# Run the sample CLI app
./gradlew :sample-cli:jvmRun

# Run tests for hidapi-ffm
./gradlew :hidapi-ffm:jvmTest
```

## Architecture

### Modules

- **hidapi-ffm** — Core binding module. Contains the FFM API surface:
  - `HidApi.kt` — Singleton exposing all `hid_*` functions via `java.lang.foreign.Linker` downcall handles (lazy-initialized). Each function finds its symbol in the loaded native library and creates a `MethodHandle`.
  - `Loader.kt` — Loads the native hidapi shared library. Checks `HIDAPI4K_LIBRARY_PATH` system property first, otherwise unpacks a bundled native from classpath resources to `~/.hidapi4k/`.
  - `Structs.kt` — FFM `MemoryLayout` definitions for C structs (`hid_device_info`, `hid_api_version`). Uses `VarHandle` for field access. `HidDevice` is an inline value class wrapping a `MemorySegment` pointer.

- **hidapi-natives** — Downloads pre-built native binaries from GitHub Releases and packages them as classifier JARs (e.g., `linux-x86_64`, `windows-aarch64`). Resources are placed at `hidapi4k/{os}/{arch}/` inside the JAR.

- **hidapi** — Git submodule containing the upstream libusb/hidapi C source.

- **zig** — Zig build for the hidapi C source (not used by CI, which builds with CMake).

- **sample-cli** — CLI sample using Clikt that demonstrates device enumeration (`ls` command).

- **composeApp** — Compose Multiplatform desktop GUI app (scaffolding, not yet integrated with hidapi).

### Key Technical Details

- Requires **JVM 25** (Adoptium toolchain) — uses preview FFM APIs.
- Kotlin **2.3.0** with Kotlin Multiplatform plugin (JVM target only currently).
- Platform detection uses JNA's `com.sun.jna.Platform` for OS/arch checks.
- `wchar_t*` strings use UTF-32 on Linux/macOS and UTF-16LE on Windows.
- Native libraries are resolved at `hidapi4k/{os}/{arch}/{libname}` in classpath resources.

### Publishing and CI

- Both `hidapi-ffm` and `hidapi-natives` publish to Maven Central with `com.vanniktech.maven.publish`. The shared POM and signing config live in the root `build.gradle.kts`. `hidapi-ffm` depends on `hidapi-natives` (the all-platform jar) at runtime. `hidapi-natives` also publishes one classifier jar per platform (e.g. `linux-x86_64`).
- `.github/workflows/release.yml` runs on tag push `X.Y.Z`. It builds hidapi with CMake (Windows arm64, Linux x64/arm64, and macOS arm64 + x86_64 in a single job, since macOS runners are scarce), runs `publishAndReleaseToMavenCentral -Pversion=X.Y.Z`, and creates a GitHub release. Windows x64 uses the official libusb/hidapi `hidapi-win.zip`. Secrets: `MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD`, `SIGNING_KEY`, `SIGNING_KEY_ID`, `SIGNING_KEY_PASSWORD`.
- `.github/workflows/ci.yml` builds and tests on pushes to main and on PRs.
- `Loader.kt` extracts the bundled library to `~/.hidapi4k/<sha256 of the library>/`, hashing it at runtime.
- `composeApp` currently does not compile and is excluded from CI.
