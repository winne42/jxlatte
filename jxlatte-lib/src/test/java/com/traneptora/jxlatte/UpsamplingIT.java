package com.traneptora.jxlatte;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.traneptora.jxlatte.color.ColorFlags;

/**
 * Compares an upsampled lossy image against libjxl.
 * <p>
 * {@code vardct-upsampling4-64x52.jxl} is a 64x52 XYB VarDCT image made with libjxl 0.11.2
 * ({@code cjxl -d 1 -e 5 --resampling=4 --gaborish=0 --epf=0} from a synthetic image with discs of saturated colors).
 * Its frame is coded at 16x13 and upsampled 4x. The saturated edges give negative XYB samples, where the upsampled
 * values must still be clamped to the range of their 5x5 window, and the frame height of 13 isn't a multiple of 8, so
 * the upsampling must mirror at the frame edge, not at the edge of the padded block grid.
 * {@code reference/vardct-upsampling4-64x52.pfm} is its decoded image from {@code djxl} 0.11.2 (sRGB, 32-bit float).
 */
class UpsamplingIT
{

    private static final int WIDTH = 64;
    private static final int HEIGHT = 52;

    @Test
    void upsampledImageMatchesLibjxl()
        throws IOException
    {
        float[][][] reference = readPfm("/reference/vardct-upsampling4-64x52.pfm");
        JXLImage image;
        try (InputStream in = UpsamplingIT.class.getResourceAsStream("/samples/vardct-upsampling4-64x52.jxl")) {
            assertNotNull(in);
            try (JXLDecoder decoder = new JXLDecoder(in)) {
                image = decoder.decode();
            }
        }
        assertEquals(WIDTH, image.getWidth());
        assertEquals(HEIGHT, image.getHeight());
        /* XYB is decoded to linear light; compare there, so that this test doesn't depend on the sRGB curve */
        assertEquals(ColorFlags.TF_LINEAR, image.getTransfer());
        for (int c = 0; c < 3; c++) {
            float[][] actual = image.getBuffer(false)[c].getFloatBuffer();
            for (int y = 0; y < HEIGHT; y++) {
                for (int x = 0; x < WIDTH; x++) {
                    double expected = srgbToLinear(reference[c][y][x]);
                    assertEquals(expected, actual[y][x], 1e-4, "sample (" + x + ", " + y + ") of channel " + c);
                }
            }
        }
    }

    /** sRGB to linear, extended to negative values by symmetry like libjxl */
    private static double srgbToLinear(double v)
    {
        double a = Math.abs(v);
        double linear = a <= 0.04045 ? a / 12.92 : Math.pow((a + 0.055) / 1.055, 2.4);
        return Math.copySign(linear, v);
    }

    /** Reads a 3-channel PFM, which stores rows bottom to top. Returns [channel][y][x]. */
    private static float[][][] readPfm(String resource)
        throws IOException
    {
        byte[] data;
        try (InputStream in = UpsamplingIT.class.getResourceAsStream(resource)) {
            assertNotNull(in, "missing classpath resource " + resource);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0)
                out.write(buf, 0, n);
            data = out.toByteArray();
        }
        int pos = 0;
        for (int lines = 0; lines < 3; pos++) {
            if (data[pos] == '\n')
                lines++;
        }
        String[] header = new String(data, 0, pos, StandardCharsets.US_ASCII).trim().split("\\s+");
        assertEquals("PF", header[0], "PFM type");
        assertEquals(WIDTH, Integer.parseInt(header[1]), "PFM width");
        assertEquals(HEIGHT, Integer.parseInt(header[2]), "PFM height");
        ByteOrder order = Double.parseDouble(header[3]) < 0 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN;
        ByteBuffer samples = ByteBuffer.wrap(data, pos, data.length - pos).order(order);
        assertTrue(samples.remaining() >= WIDTH * HEIGHT * 3 * 4, "PFM data size");
        float[][][] result = new float[3][HEIGHT][WIDTH];
        for (int y = HEIGHT - 1; y >= 0; y--) {
            for (int x = 0; x < WIDTH; x++) {
                for (int c = 0; c < 3; c++)
                    result[c][y][x] = samples.getFloat();
            }
        }
        return result;
    }
}
