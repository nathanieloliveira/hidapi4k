# hidapi4k

---

hidapi4k is a JVM 25 FFM binding library for [libusb/hidapi](https://github.com/libusb/hidapi) written in Kotlin.

## Supported Platforms

| JVM Platform   | Status |
|----------------|:------:|
| Windows x86_64 |  🛠️   |
| Windows arm64  |  🛠️   |
| Linux x86_64   |   ✅    |
| Linux arm64    |   ⚠️   |
| macOS x86_64   |  🛠️   |
| macOS arm64    |  🛠️   |

- 🛠 Work-in-progress
- ✅ Tested and working
- ⚠️ Works in theory. Not tested

## Minimum Requirements

* JVM 25
* Kotlin 2.3.0
* libudev<sup>1</sup>

<sup>1</sup> Linux only. hidapi itself needs it, not this binding library.

## Usage

```kotlin
dependencies {
    implementation("io.github.nathanieloliveira.hidapi4k:hidapi-ffm:<version>")
}
```

`hidapi-ffm` pulls in `hidapi-natives`, which bundles hidapi for every supported platform. To ship a
single platform, exclude it and add one classifier jar instead
(`linux-x86_64`, `linux-aarch64`, `windows-x86_64`, `windows-aarch64`, `macos-x86_64`, `macos-aarch64`):

```kotlin
implementation("io.github.nathanieloliveira.hidapi4k:hidapi-ffm:<version>") {
    exclude(group = "io.github.nathanieloliveira.hidapi4k", module = "hidapi-natives")
}
runtimeOnly("io.github.nathanieloliveira.hidapi4k:hidapi-natives:<version>:linux-x86_64")
```

Set the `HIDAPI4K_LIBRARY_PATH` environment variable to load a hidapi library from a specific path instead.

## hidapi-ffm

This module exposes the raw API declared in `hidapi.h` with "some" syntax sugar, particularly 
when dealing with `wchar_t*` strings.

## Releasing

Push a tag `X.Y.Z`. The `Release` workflow builds the natives, publishes `hidapi-natives` and `hidapi-ffm`
version `X.Y.Z` to Maven Central, and creates a GitHub release.

## License

Apache License 2.0, see [LICENSE](LICENSE). The bundled hidapi binaries are distributed under
[hidapi's BSD license](hidapi/LICENSE-bsd.txt).
