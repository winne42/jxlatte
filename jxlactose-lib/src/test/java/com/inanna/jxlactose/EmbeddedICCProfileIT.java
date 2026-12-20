package com.inanna.jxlactose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.inanna.jxlactose.bundle.ImageHeader;
import com.inanna.jxlactose.io.Loggers;

/**
 * Decodes the embedded ICC profiles of samples and compares them byte for byte, by their SHA-256, with the original
 * profile of the conformance test case the sample comes from.
 */
class EmbeddedICCProfileIT
{

    /** sampleName, expectedLength, SHA-256 of original.icc from the test case's test.json */
    static Stream<Arguments> samples()
    {
        return Stream.of(
            // testcases/bench_oriented_brg
            Arguments.of("bench.jxl", 2712, "6603ae12a4ac1ac742cacd887e9b35552a12c354ff25a00cae069ad4b932e6cc"),
            // testcases/patches_lossless
            Arguments.of("patches-lossless.jxl", 2924,
                "3a10bcd8e4c39d12053ebf66d18075c7ded4fd6cf78d26d9c47bdc0cde215115"),
            // testcases/grayscale_jpeg: a grayscale profile
            Arguments.of("grayscale-jpeg.jxl", 912,
                "78001f4bf342ecf417b8dac5e3c7cf8da3ee25701951bc2a7e0868bc6dc81cac"),
            // testcases/cmyk_layers: a large CMYK profile
            Arguments.of("cmyk-layers.jxl", 557168,
                "4855b8fabb96bdc6495d45d089bb8c8efb1ae18389e0dc9e75a5f701a9c0b662"));
    }

    private static String sha256(byte[] data)
        throws NoSuchAlgorithmException
    {
        StringBuilder hex = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(data)) {
            hex.append(String.format("%02x", b & 0xFF));
        }
        return hex.toString();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("samples")
    void decodedProfileMatchesConformanceOriginal(String sampleName, int expectedLength, String expectedSha256)
        throws IOException, NoSuchAlgorithmException
    {
        String resource = "/samples/" + sampleName;
        try (InputStream in = EmbeddedICCProfileIT.class.getResourceAsStream(resource)) {
            assertNotNull(in, "missing classpath resource " + resource);
            try (JXLDecoder decoder = new JXLDecoder(in)) {
                ImageHeader header = decoder.readHeader(Loggers.noop());
                assertTrue(header.getColorEncoding().useIccProfile, "embedded ICC profile");
                byte[] icc = header.getDecodedICC();
                assertNotNull(icc);
                assertEquals(expectedLength, icc.length, "profile length");
                assertEquals(expectedSha256, sha256(icc), "profile SHA-256");
            }
        }
    }
}
