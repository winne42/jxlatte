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
 * Compares a lossy image with two LF groups against libjxl, at the border between the groups.
 * <p>
 * {@code vardct-lf-groups-2080x32.jxl} is a 2080x32 XYB VarDCT image made with libjxl 0.11.2
 * ({@code cjxl -d 3 -e 5 --gaborish=0 --epf=0} from a synthetic image with smooth waves). It is wider than one LF
 * group (2048 pixels), so its LF image consists of two LF groups side by side. Adaptive LF smoothing works on the LF
 * image of the whole frame and must read across the border at x = 2048.
 * {@code reference/vardct-lf-groups-2080x32-crop.pfm}
 * holds columns 1984 to 2079 of its decoded image from {@code djxl} 0.11.2 (sRGB, 32-bit float).
 */
class LFSmoothingIT
{

    private static final int WIDTH = 2080;
    private static final int HEIGHT = 32;
    private static final int CROP_X = 1984;
    private static final int CROP_WIDTH = WIDTH - CROP_X;

    @Test
    void lfGroupBorderMatchesLibjxl()
        throws IOException
    {
        float[][][] reference = readPfm("/reference/vardct-lf-groups-2080x32-crop.pfm");
        JXLImage image;
        try (InputStream in = LFSmoothingIT.class.getResourceAsStream("/samples/vardct-lf-groups-2080x32.jxl")) {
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
                for (int x = 0; x < CROP_WIDTH; x++) {
                    double expected = srgbToLinear(reference[c][y][x]);
                    assertEquals(expected, actual[y][CROP_X + x], 1e-4,
                        "sample (" + (CROP_X + x) + ", " + y + ") of channel " + c);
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
        try (InputStream in = LFSmoothingIT.class.getResourceAsStream(resource)) {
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
        assertEquals(CROP_WIDTH, Integer.parseInt(header[1]), "PFM width");
        assertEquals(HEIGHT, Integer.parseInt(header[2]), "PFM height");
        ByteOrder order = Double.parseDouble(header[3]) < 0 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN;
        ByteBuffer samples = ByteBuffer.wrap(data, pos, data.length - pos).order(order);
        assertTrue(samples.remaining() >= CROP_WIDTH * HEIGHT * 3 * 4, "PFM data size");
        float[][][] result = new float[3][HEIGHT][CROP_WIDTH];
        for (int y = HEIGHT - 1; y >= 0; y--) {
            for (int x = 0; x < CROP_WIDTH; x++) {
                for (int c = 0; c < 3; c++)
                    result[c][y][x] = samples.getFloat();
            }
        }
        return result;
    }
}
