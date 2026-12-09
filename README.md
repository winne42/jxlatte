# jxlactose

[![Java CI](https://github.com/Inanna84/jxlatte-maven/actions/workflows/ci.yml/badge.svg)](https://github.com/Inanna84/jxlatte-maven/actions/workflows/ci.yml)

Work-in-progress pure java JPEG XL decoder

Maven multimodule layout:

- **`jxlactose-lib`** — decoder library (`JXLDecoder`, `JXLImage`, …)
- **`jxlactose-imageio`** — ImageIO plugin (`JXLImageReader` / SPI); see [jxlactose-imageio/README.md](jxlactose-imageio/README.md) for capabilities and limits
- **`jxlactose-cli`** — CLI (`JXLactose`) plus PNG/PFM/NPY writers and ICC resources

## Compiling

Build with Maven:

```sh
mvn clean install
```

The library artifact will be installed to the local repository, and then you can reference it in your project like this

Maven
```xml
<dependency>
  <groupId>com.inanna</groupId>
  <artifactId>jxlactose-lib</artifactId>
  <version>0.1.0-SNAPSHOT</version>
</dependency>
```
Gradle
```groovy
implementation 'com.inanna:jxlactose-lib:0.1.0-SNAPSHOT'
```
Gradle(Kotlin)
```kotlin
implementation("com.inanna:jxlactose-lib:0.1.0-SNAPSHOT")
```

For PNG/PFM/NPY writers (`PNGWriter`, `PFMWriter`, `NpyWriter`), depend on `jxlactose-cli` as well (or instead, if you only need the CLI JAR).

Decoder options (`JXLOptions` in `jxlactose-lib`) are separate from CLI I/O options (`CliOptions` in `jxlactose-cli`).

Decoder logging goes through the `Loggers` interface. Default `decode()` / `readHeader()` (and ImageIO) call `Loggers.preferSlf4j(...)`: if `slf4j-api` is on the classpath they use `Slf4jLoggers`; otherwise the library falls back to stderr (`PrintWriterLoggers`) and ImageIO falls back to `Loggers.noop()`. Both `PrintWriterLoggers` and `Slf4jLoggers` are gated by `JXLOptions.verbosity` / `LogLevel` (SLF4J also respects the binding's level). Override with an explicit `decode(Loggers)` / `readHeader(Loggers)` when needed.

## Running
JXLactose can be executed just like any normal jar file:

```sh
java -jar jxlactose-cli/target/jxlactose-cli-0.1.0-SNAPSHOT.jar samples/art.jxl output.png
java -jar jxlactose-cli/target/jxlactose-cli-0.1.0-SNAPSHOT.jar samples/art.jxl output.npy \
  --icc_out decoded.icc --metadata_out meta.json --norender_spotcolors
```

NPY side flags (`--icc_out`, `--metadata_out`, `--orig_icc_out`, `--preview_out`, `--norender_spotcolors`) match the djxl-style contract expected by `libjxl/conformance/scripts/conformance.py` (`--key value` form is supported).

The library can also be used from application code:

```java
InputStream input = someInputStream;
OutputStream output = someOutputStream;
JXLDecoder decoder = new JXLDecoder(input);
JXLImage image = decoder.decode();
PNGWriter writer = new PNGWriter(image);
writer.write(output);
```

## Features

Supported features:

- All static Modular images
  - All lossless images
  - All JXL Art
  - All Lossy Modular images
- All static VarDCT Images
  - All JPEG reconstructions
  - Other static VarDCT images
  - Varblock Visualization
- Output:
  - PNG
    - SDR
    - HDR
  - PFM
  - NPY (NumPy float64, multi-frame; usable with [libjxl/conformance](https://github.com/libjxl/conformance))
- Container metadata boxes: Exif, XMP and JUMBF (`JXLImage.getExif()`, `getXMP()`, `getJUMBF()`, `getMetadataBoxes()`)
  - Brotli-compressed `brob` boxes are decompressed only with a `BrotliDecoder` set in `JXLOptions.brotliDecoder`; JXLactose has no Brotli decoder of its own, so by default they are kept compressed

Features not yet supported at this time:

- Progressive decoding (passes are fully decoded; no incremental flush / preview)
- Region-of-interest decoding (TOC is present; groups are not decoded selectively)
- Animation (animation header is parsed; frames with non-zero duration are not emitted)
- Streaming / event-driven decode API (`decode()` is monolithic)
- Built-in Brotli decoder for compressed (`brob`) metadata boxes

## Contributing

Bug reports, feature ideas, and pull requests are welcome. Keep changes focused and prefer small PRs.

Guidelines that make applying PRs easier:

- Runtime / bytecode Java 8; build host JDK ≥ 21 recommended
- Format with `mvn formatter:format` before committing
- Run `mvn verify` before opening a PR
- Include or update tests when behavior changes

Full guidelines: [CONTRIBUTING.md](CONTRIBUTING.md). Guidance for AI coding agents: [AGENTS.md](AGENTS.md).

**Pure vibe coding is rejected.** Commits and pull requests produced by an agent without a human inspecting the changes beforehand will not be accepted. Review the diff yourself and stand behind what you submit.

## License


This code is licensed under the [MIT License](LICENSE).
