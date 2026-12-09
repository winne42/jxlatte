package com.inanna.jxlactose;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.inanna.jxlactose.io.LogLevel;

/**
 * Container metadata boxes, read from the samples.
 */
class JXLMetadataIT
{

    private static byte[] readResource(String sampleName)
        throws IOException
    {
        String resource = "/samples/" + sampleName;
        try (InputStream in = JXLMetadataIT.class.getResourceAsStream(resource)) {
            assertNotNull(in, "missing classpath resource " + resource);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) >= 0)
                out.write(buffer, 0, read);
            return out.toByteArray();
        }
    }

    private static JXLImage decode(byte[] file)
        throws IOException
    {
        try (JXLDecoder decoder = new JXLDecoder(new ByteArrayInputStream(file))) {
            JXLImage image = decoder.decode();
            assertNotNull(image);
            assertTrue(decoder.atEnd(), "decoder should be at the end of the file");
            assertEquals(image.getMetadataBoxes(), decoder.getMetadataBoxes());
            return image;
        }
    }

    private static JXLImage decode(String sampleName)
        throws IOException
    {
        return decode(readResource(sampleName));
    }

    /** Reads only the metadata boxes of ants.jxl (large), without decoding the image */
    private static List<MetadataBox> parseAnts(BrotliDecoder brotliDecoder)
        throws IOException
    {
        JXLOptions options = new JXLOptions();
        options.parseOnly = true;
        options.verbosity = LogLevel.ERROR;
        options.brotliDecoder = brotliDecoder;
        try (JXLDecoder decoder = new JXLDecoder(new ByteArrayInputStream(readResource("ants.jxl")), options)) {
            assertNull(decoder.decode());
            return decoder.getMetadataBoxes();
        }
    }

    private static List<String> types(List<MetadataBox> boxes)
    {
        return boxes.stream().map(b -> b.getType() + (b.isCompressed() ? " (compressed)" : ""))
            .collect(Collectors.toList());
    }

    private static void assertTIFFHeader(String expectedByteOrder, byte[] tiff)
    {
        assertNotNull(tiff, "Exif");
        assertEquals(expectedByteOrder, new String(tiff, 0, 2, StandardCharsets.US_ASCII));
    }

    private static String text(byte[] data)
    {
        return new String(data, StandardCharsets.UTF_8);
    }

    @Test
    void bareCodestreamHasNoMetadata()
        throws IOException
    {
        JXLImage image = decode("art.jxl");
        assertTrue(image.getMetadataBoxes().isEmpty());
        assertNull(image.getExif());
        assertNull(image.getXMP());
        assertNull(image.getJUMBF());
    }

    @Test
    void exifAndXMPBeforeCodestream()
        throws IOException
    {
        // patches-lossless.jxl: Exif, xml, jxlc
        JXLImage image = decode("patches-lossless.jxl");
        assertEquals(Arrays.asList("Exif", "xml "), types(image.getMetadataBoxes()));
        byte[] exif = image.getExif();
        assertTIFFHeader("MM", exif);
        // the Exif box has offset 0: the TIFF structure follows the 4 byte offset
        byte[] raw = image.getMetadataBoxes().get(0).getData();
        assertArrayEquals(Arrays.copyOfRange(raw, 4, raw.length), exif);
        assertTrue(text(image.getXMP()).startsWith("<x:xmpmeta"));
        assertNull(image.getJUMBF());
    }

    @Test
    void exifAndXMPAfterCodestream()
        throws IOException
    {
        // lenna.jxl: jxlc, Exif (little endian TIFF), xml
        JXLImage image = decode("lenna.jxl");
        assertEquals(Arrays.asList("Exif", "xml "), types(image.getMetadataBoxes()));
        assertTIFFHeader("II", image.getExif());
        assertTrue(text(image.getXMP()).startsWith("<?xpacket begin="));
    }

    @Test
    void unboundedBoxAfterCodestream()
        throws IOException
    {
        // Exif, xml, jxlc, Exif with box size 0 (extends to the end of the file) and invalid contents
        JXLImage image = decode("patches-lossless-trailing-unbounded-box.jxl");
        assertEquals(Arrays.asList("Exif", "xml ", "Exif"), types(image.getMetadataBoxes()));
        // the first Exif box counts
        assertArrayEquals(decode("patches-lossless.jxl").getExif(), image.getExif());
        assertEquals(1024, image.getMetadataBoxes().get(2).getLength());
    }

    @Test
    void truncatedBoxAfterCodestreamIsIgnored()
        throws IOException
    {
        // lenna.jxl ends with the xml box after the codestream, cut into it
        byte[] file = readResource("lenna.jxl");
        JXLImage image = decode(Arrays.copyOf(file, file.length - 4));
        assertEquals(Arrays.asList("Exif"), types(image.getMetadataBoxes()));
        assertNull(image.getXMP());
    }

    @Test
    void brotliCompressedBoxWithoutDecoder()
        throws IOException
    {
        // ants.jxl: jxlp, jbrd, brob (Brotli compressed Exif), jxlp
        List<MetadataBox> boxes = parseAnts(null);
        assertEquals(Arrays.asList("Exif (compressed)"), types(boxes));
        assertEquals(8240, boxes.get(0).getLength());
        assertNull(boxes.get(0).getExifTIFF());
    }

    @Test
    void brotliCompressedBoxWithDecoder()
        throws IOException
    {
        // Stand-in for a real Brotli decoder, returns a minimal Exif box
        byte[] exif = new byte[] {0, 0, 0, 0, 'M', 'M', 0, 42, 0, 0, 0, 8, 0, 0, 0, 0};
        List<byte[]> compressed = new ArrayList<>();
        List<MetadataBox> boxes = parseAnts((data, maxLength) -> {
            assertEquals(MetadataBox.MAX_SIZE, maxLength);
            compressed.add(data);
            return exif;
        });
        assertEquals(Arrays.asList("Exif"), types(boxes));
        assertArrayEquals(exif, boxes.get(0).getData());
        // the decoder gets the Brotli stream, without the type of the compressed box
        assertEquals(1, compressed.size());
        assertArrayEquals(parseAnts(null).get(0).getData(), compressed.get(0));
    }

    @Test
    void failingBrotliDecoderKeepsBoxCompressed()
        throws IOException
    {
        List<MetadataBox> boxes = parseAnts((data, maxLength) -> {
            throw new IOException("corrupt");
        });
        assertEquals(Arrays.asList("Exif (compressed)"), types(boxes));
    }
}
