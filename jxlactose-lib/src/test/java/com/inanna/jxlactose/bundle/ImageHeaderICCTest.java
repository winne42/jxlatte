package com.inanna.jxlactose.bundle;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.inanna.jxlactose.io.BitWriter;
import com.inanna.jxlactose.io.Bitreader;
import com.inanna.jxlactose.io.InvalidBitstreamException;
import com.inanna.jxlactose.io.Loggers;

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

    /**
     * An entropy stream for the 41 ICC contexts that decodes {@code symbol} for every symbol without reading any bits:
     * no LZ77, one cluster, a prefix code of one symbol from an alphabet of 129. Padded, because the entropy decoder
     * reads ahead.
     */
    private static Bitreader constantSymbolStream(BitWriter writer, int symbol)
    {
        writer.bits(0, 1); // no LZ77
        writer.bits(1, 1).bits(0, 2); // simple clustering, 0 bits per context: one cluster
        writer.bits(1, 1); // prefix codes
        writer.bits(15, 4); // hybrid integer config: split exponent 15, token = value
        writer.bits(1, 1).bits(7, 4).bits(0, 7); // alphabet size 1 + (1 << 7) + 0
        writer.bits(1, 2).bits(0, 2).bits(symbol, 8); // simple prefix code of one symbol
        return writer.reader(16);
    }

    @Test
    void readsConstantSymbolStream()
        throws IOException
    {
        // the encoded ICC is not decodable as a profile, but reading the stream itself works
        byte[] encoded = ImageHeader.readEncodedICC(Loggers.noop(),
            constantSymbolStream(new BitWriter().u64(20), 127));
        byte[] expected = new byte[20];
        Arrays.fill(expected, (byte)127);
        assertArrayEquals(expected, encoded);
    }

    @Test
    void rejectsTooLargeEncodedSize()
    {
        // libjxl's limit is 2^28 encoded bytes
        Bitreader reader = constantSymbolStream(new BitWriter().u64((1L << 28) + 1), 0);
        InvalidBitstreamException ex = assertThrows(InvalidBitstreamException.class,
            () -> ImageHeader.readEncodedICC(Loggers.noop(), reader));
        assertEquals("Too large encoded ICC profile: 268435457", ex.getMessage());
    }

    @Test
    void rejectsOutputSizeMuchSmallerThanEncodedSize()
    {
        // every byte is 127: output size 127, much smaller than the 100000 encoded bytes. Fails after 20 symbols.
        Bitreader reader = constantSymbolStream(new BitWriter().u64(100000), 127);
        InvalidBitstreamException ex = assertThrows(InvalidBitstreamException.class,
            () -> ImageHeader.readEncodedICC(Loggers.noop(), reader));
        assertEquals("Malformed ICC profile: output size 127 for 100000 encoded bytes", ex.getMessage());
    }

    @Test
    void rejectsSymbolsWithoutBits()
    {
        // output size 127 passes the preamble check for 65600 encoded bytes, but the symbols take no bits:
        // fails after 65536 symbols instead of decoding up to 2^28 symbols from a few bytes
        Bitreader reader = constantSymbolStream(new BitWriter().u64(65600), 127);
        InvalidBitstreamException ex = assertThrows(InvalidBitstreamException.class,
            () -> ImageHeader.readEncodedICC(Loggers.noop(), reader));
        assertEquals("Corrupted ICC stream: 65536 symbols from 7 bytes", ex.getMessage());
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
