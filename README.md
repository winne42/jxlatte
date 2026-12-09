# jxlatte
Work-in-progress pure java JPEG XL decoder

Maven multimodule layout:

- **`jxlatte-lib`** — decoder library (`JXLDecoder`, `JXLImage`, …)
- **`jxlatte-cli`** — CLI (`JXLatte`) plus PNG/PFM writers and ICC resources

## Compiling

Build with Maven:

```sh
mvn clean install
```

The library artifact will be installed to the local repository, and then you can reference it in your project like this

Maven
```xml
<dependency>
  <groupId>com.traneptora</groupId>
  <artifactId>jxlatte-lib</artifactId>
  <version>0.1.0-SNAPSHOT</version>
</dependency>
```
Gradle
```groovy
implementation 'com.traneptora:jxlatte-lib:0.1.0-SNAPSHOT'
```
Gradle(Kotlin)
```kotlin
implementation("com.traneptora:jxlatte-lib:0.1.0-SNAPSHOT")
```

For PNG/PFM writers (`PNGWriter`, `PFMWriter`), depend on `jxlatte-cli` as well (or instead, if you only need the CLI JAR).

## Running
JXLatte can be executed just like any normal jar file:

```sh
java -jar jxlatte-cli/target/jxlatte-cli-0.1.0-SNAPSHOT.jar samples/art.jxl output.png
```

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
- Container metadata boxes: Exif, XMP and JUMBF (`JXLImage.getExif()`, `getXMP()`, `getJUMBF()`, `getMetadataBoxes()`)
  - Brotli-compressed `brob` boxes are decompressed only with a `BrotliDecoder` set in `JXLOptions.brotliDecoder`; JXLatte has no Brotli decoder of its own, so by default they are kept compressed

Features not yet supported at this time:

- Progressive decoding (passes are fully decoded; no incremental flush / preview)
- Region-of-interest decoding (TOC is present; groups are not decoded selectively)
- Animation (animation header is parsed; frames with non-zero duration are not emitted)
- Streaming / event-driven decode API (`decode()` is monolithic)
- Built-in Brotli decoder for compressed (`brob`) metadata boxes
