package com.traneptora.jxlatte;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.traneptora.jxlatte.util.ImageBuffer;

class JXLDecoderSamplesIT
{

    /** sampleName, expectedWidth, expectedHeight, expectedColorChannels */
    static Stream<Arguments> samples()
    {
        return Stream.of(
            Arguments.of("ants-lossless.jxl", 3264, 2448, 3),
            Arguments.of("ants.jxl", 3264, 2448, 3),
            Arguments.of("art.jxl", 128, 128, 3),
            Arguments.of("bbb.jxl", 1280, 720, 3),
            Arguments.of("bench.jxl", 606, 500, 3),
            Arguments.of("blendmodes_5.jxl", 1024, 1024, 3),
            Arguments.of("float16-lossless.jxl", 8, 2, 3),
            Arguments.of("float32-alpha-vardct-gray.jxl", 64, 48, 1),
            Arguments.of("float32-alpha-vardct.jxl", 64, 48, 3),
            Arguments.of("george-tiled.jxl", 3840, 2160, 3),
            Arguments.of("lenna.jxl", 512, 512, 3),
            Arguments.of("patches-lossless.jxl", 1600, 1096, 3),
            Arguments.of("patches-lossless-empty-box.jxl", 1600, 1096, 3),
            Arguments.of("patches-lossless-trailing-unbounded-box.jxl", 1600, 1096, 3),
            Arguments.of("quilt.jxl", 1024, 1024, 3),
            Arguments.of("vardct-lf-groups-2080x32.jxl", 2080, 32, 3),
            Arguments.of("sollevante-hdr.jxl", 3840, 2160, 3),
            Arguments.of("wb-rainbow.jxl", 2048, 1152, 3),
            Arguments.of("white.jxl", 320, 240, 3));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("samples")
    void decodesSample(String sampleName, int expectedWidth, int expectedHeight, int expectedColorChannels)
        throws IOException
    {
        String resource = "/samples/" + sampleName;
        try (InputStream in = JXLDecoderSamplesIT.class.getResourceAsStream(resource)) {
            assertNotNull(in, "missing classpath resource " + resource);
            try (JXLDecoder decoder = new JXLDecoder(in)) {
                JXLImage image = decoder.decode();
                assertNotNull(image);
                assertEquals(expectedWidth, image.getWidth(), "width");
                assertEquals(expectedHeight, image.getHeight(), "height");
                assertEquals(expectedColorChannels, image.getColorChannelCount(), "color channels");

                ImageBuffer[] buffers = image.getBuffer(false);
                assertNotNull(buffers);
                assertTrue(buffers.length >= expectedColorChannels, "buffer length vs color channels");
                for (ImageBuffer buffer : buffers) {
                    assertNotNull(buffer);
                    assertEquals(expectedWidth, buffer.width);
                    assertEquals(expectedHeight, buffer.height);
                }
            }
        }
    }

    /**
     * Samples derived from another sample by changing only the container boxes around the codestream, so they must
     * decode to exactly the same pixels. sampleName, baseSampleName
     */
    static Stream<Arguments> containerVariants()
    {
        return Stream.of(
            Arguments.of("patches-lossless-empty-box.jxl", "patches-lossless.jxl"),
            Arguments.of("patches-lossless-trailing-unbounded-box.jxl", "patches-lossless.jxl"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("containerVariants")
    void containerVariantMatchesBaseSample(String sampleName, String baseSampleName)
        throws IOException
    {
        ImageBuffer[] expected = decode(baseSampleName).getBuffer(false);
        ImageBuffer[] actual = decode(sampleName).getBuffer(false);
        assertEquals(expected.length, actual.length, "buffer count");
        for (int c = 0; c < expected.length; c++) {
            assertEquals(expected[c].getType(), actual[c].getType(), "buffer type of channel " + c);
            assertTrue(Arrays.deepEquals(expected[c].getBackingBuffer(), actual[c].getBackingBuffer()),
                "pixels of channel " + c);
        }
    }

    private static JXLImage decode(String sampleName)
        throws IOException
    {
        String resource = "/samples/" + sampleName;
        try (InputStream in = JXLDecoderSamplesIT.class.getResourceAsStream(resource)) {
            assertNotNull(in, "missing classpath resource " + resource);
            try (JXLDecoder decoder = new JXLDecoder(in)) {
                JXLImage image = decoder.decode();
                assertNotNull(image);
                assertTrue(decoder.atEnd(), "decoder should be at end of " + sampleName);
                return image;
            }
        }
    }
}
