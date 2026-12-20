package com.inanna.jxlactose.bundle;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;

import org.junit.jupiter.api.Test;

import com.inanna.jxlactose.io.InvalidBitstreamException;

class ImageHeaderICCTest
{

    /** ICC varint of Integer.MAX_VALUE */
    private static final int[] MAX_VARINT = {0xFF, 0xFF, 0xFF, 0xFF, 0x07};

    private static byte[] bytes(int[]... parts)
    {
        int length = 0;
        for (int[] part : parts) {
            length += part.length;
        }
        byte[] result = new byte[length];
        int pos = 0;
        for (int[] part : parts) {
            for (int b : part) {
                result[pos++] = (byte)b;
            }
        }
        return result;
    }

    @Test
    void decodesHeaderOnlyProfile()
        throws IOException
    {
        // output size 4, no commands, 4 data bytes: the first 4 header bytes are predicted as the output size
        byte[] encoded = bytes(new int[] {4, 0}, new int[] {0, 0, 0, 0});
        assertArrayEquals(new byte[] {0, 0, 0, 4}, ImageHeader.decodeICC(encoded));
    }

    @Test
    void rejectsOutputSizeTooLargeForTheEncodedData()
    {
        // output size Integer.MAX_VALUE, but no commands and no data: fails without allocating 2 GiB
        byte[] encoded = bytes(MAX_VARINT, new int[] {0});
        InvalidBitstreamException ex = assertThrows(InvalidBitstreamException.class,
            () -> ImageHeader.decodeICC(encoded));
        assertEquals("ICC output size 2147483647 too large for 0 command and 0 data bytes", ex.getMessage());
    }

    @Test
    void rejectsCommandSizeOutOfBounds()
    {
        // command size 16, but nothing follows
        byte[] encoded = bytes(new int[] {4, 16});
        assertThrows(InvalidBitstreamException.class, () -> ImageHeader.decodeICC(encoded));
    }

    @Test
    void rejectsCommandLengthLargerThanTheData()
    {
        // output size 200 (varint 0xC8 0x01) and 7 command bytes: no tag list (tag count 0), then command 2
        // with length Integer.MAX_VALUE; 128 data bytes for the header. Fails without allocating 2 GiB.
        byte[] encoded = bytes(new int[] {0xC8, 0x01, 7}, new int[] {0, 2}, MAX_VARINT, new int[128]);
        InvalidBitstreamException ex = assertThrows(InvalidBitstreamException.class,
            () -> ImageHeader.decodeICC(encoded));
        assertEquals("ICC command length 2147483647 larger than the 128 data bytes", ex.getMessage());
    }
}
