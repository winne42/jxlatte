package com.inanna.jxlactose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.inanna.jxlactose.util.ImageBuffer;

class JXLDecoderSamplesIT
{

    /** sampleName, expectedWidth, expectedHeight, expectedColorChannels */
    static Stream<Arguments> samples()
    {
        return Stream.of(
            Arguments.of("animation-icos4d.jxl", 128, 128, 3),
            Arguments.of("ants-lossless.jxl", 3264, 2448, 3),
            Arguments.of("ants.jxl", 3264, 2448, 3),
            Arguments.of("art.jxl", 128, 128, 3),
            Arguments.of("bbb.jxl", 1280, 720, 3),
            Arguments.of("bench.jxl", 606, 500, 3),
            Arguments.of("blendmodes_5.jxl", 1024, 1024, 3),
            Arguments.of("cmyk-layers.jxl", 512, 512, 3),
            Arguments.of("float16-lossless.jxl", 8, 2, 3),
            Arguments.of("float32-alpha-vardct-gray.jxl", 64, 48, 1),
            Arguments.of("float32-alpha-vardct.jxl", 64, 48, 3),
            Arguments.of("george-tiled.jxl", 3840, 2160, 3),
            Arguments.of("gray16.jxl", 64, 48, 1),
            Arguments.of("gray8.jxl", 64, 48, 1),
            Arguments.of("graya8.jxl", 64, 48, 1),
            Arguments.of("grayscale-jpeg.jxl", 200, 200, 1),
            Arguments.of("lenna.jxl", 512, 512, 3),
            Arguments.of("linear16-lossless.jxl", 8, 8, 3),
            Arguments.of("rgb16.jxl", 64, 48, 3),
            Arguments.of("mul-no-extra-channels.jxl", 8, 8, 3),
            Arguments.of("patches-lossless.jxl", 1600, 1096, 3),
            Arguments.of("patches-lossless-empty-box.jxl", 1600, 1096, 3),
            Arguments.of("patches-lossless-trailing-unbounded-box.jxl", 1600, 1096, 3),
            Arguments.of("quilt.jxl", 1024, 1024, 3),
            Arguments.of("vardct-afv-64x48.jxl", 64, 48, 3),
            Arguments.of("vardct-lf-groups-2080x32.jxl", 2080, 32, 3),
            Arguments.of("sollevante-hdr.jxl", 3840, 2160, 3),
            Arguments.of("vardct-filters-61x43.jxl", 61, 43, 3),
            Arguments.of("vardct-upsampling4-64x52.jxl", 64, 52, 3),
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

    /**
     * Mul blending in an image without extra channels: the second frame's BlendingInfo signals a clamp bit even
     * though there is no extra channel. Every sample must match the libjxl reference value from the conformance suite
     * ({@code testcases/mul_no_extra_channels/reference_image.npy}).
     */
    @Test
    void mulBlendWithoutExtraChannelsMatchesReference()
        throws IOException
    {
        final float expected = 0.25196466f;
        JXLImage image = decode("mul-no-extra-channels.jxl");
        ImageBuffer[] buffers = image.getBuffer(true);
        assertEquals(3, buffers.length, "buffer count");
        for (int c = 0; c < buffers.length; c++) {
            buffers[c].castToFloat(image.getTaggedBitDepth(c));
            float[][] samples = buffers[c].getFloatBuffer();
            for (int y = 0; y < samples.length; y++) {
                for (int x = 0; x < samples[y].length; x++) {
                    assertEquals(expected, samples[y][x], 1e-6f,
                        "sample (" + x + ", " + y + ") of channel " + c);
                }
            }
        }
    }

    /**
     * Frames 1 to 5 of animation-icos4d.jxl are cropped and blend (mode Replace) onto reference slot 1, which no
     * frame saves to. Outside the crop the frame is therefore all zeros, as in the libjxl reference of conformance
     * test case animation_icos4d, not the previous frame. Crops {x, y, width, height} as reported by jxlinfo.
     */
    @Test
    void croppedAnimationFrameBlendsOntoEmptyReference()
        throws IOException
    {
        int[][] crops = {null, {12, 17, 105, 103}, {12, 16, 105, 105}, {12, 15, 106, 106}, {11, 14, 107, 108},
            {10, 13, 108, 110}};
        try (InputStream in = JXLDecoderSamplesIT.class.getResourceAsStream("/samples/animation-icos4d.jxl")) {
            assertNotNull(in);
            try (JXLDecoder decoder = new JXLDecoder(in)) {
                for (int f = 0; f < crops.length; f++) {
                    JXLImage frame = decoder.decode();
                    assertNotNull(frame, "frame " + f);
                    if (crops[f] == null)
                        continue;
                    int[] crop = crops[f];
                    ImageBuffer[] buffers = frame.getBuffer(true);
                    assertEquals(4, buffers.length, "buffer count");
                    boolean anyInside = false;
                    for (int c = 0; c < buffers.length; c++) {
                        buffers[c].castToFloat(frame.getTaggedBitDepth(c));
                        float[][] samples = buffers[c].getFloatBuffer();
                        for (int y = 0; y < frame.getHeight(); y++) {
                            for (int x = 0; x < frame.getWidth(); x++) {
                                boolean inside = x >= crop[0] && x < crop[0] + crop[2]
                                    && y >= crop[1] && y < crop[1] + crop[3];
                                if (inside)
                                    anyInside |= samples[y][x] != 0f;
                                else
                                    assertEquals(0f, samples[y][x],
                                        "frame " + f + ", sample (" + x + ", " + y + ") of channel " + c);
                            }
                        }
                    }
                    assertTrue(anyInside, "frame " + f + " has content inside its crop");
                }
            }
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
