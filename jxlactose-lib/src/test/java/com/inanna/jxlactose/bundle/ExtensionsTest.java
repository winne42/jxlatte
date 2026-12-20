package com.inanna.jxlactose.bundle;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.EOFException;
import java.io.IOException;

import org.junit.jupiter.api.Test;

import com.inanna.jxlactose.io.BitWriter;
import com.inanna.jxlactose.io.Bitreader;

class ExtensionsTest
{

    private static final byte[] PAYLOAD_0 = {1, 2, 3};
    private static final byte[] PAYLOAD_5 = {(byte)0xAB, (byte)0xCD};

    /** Extensions 0 and 5: all lengths first, then the payloads, unaligned */
    private static BitWriter extensions(long length5)
    {
        return new BitWriter().u64((1L << 0) | (1L << 5)).u64(PAYLOAD_0.length).u64(length5).bytes(PAYLOAD_0);
    }

    @Test
    void readsNoExtensions()
        throws IOException
    {
        Bitreader reader = new BitWriter().u64(0).bits(0b101, 3).reader(0);
        Extensions extensions = Extensions.readExtensions(reader);
        assertEquals(0, extensions.extensionsKey);
        assertEquals(new Extensions(), extensions);
        // nothing else was read
        assertEquals(0b101, reader.readBits(3));
    }

    @Test
    void readsPayloads()
        throws IOException
    {
        Bitreader reader = extensions(PAYLOAD_5.length).bytes(PAYLOAD_5).bits(0b101, 3).reader(0);
        Extensions extensions = Extensions.readExtensions(reader);
        assertEquals(0b100001, extensions.extensionsKey);
        assertArrayEquals(PAYLOAD_0, extensions.getExtension(0));
        assertArrayEquals(PAYLOAD_5, extensions.getExtension(5));
        for (int i = 0; i < 64; i++) {
            if (i != 0 && i != 5) {
                assertNull(extensions.getExtension(i), "extension " + i);
            }
        }
        // the reader is right after the last payload
        assertEquals(0b101, reader.readBits(3));
    }

    @Test
    void readsEmptyPayload()
        throws IOException
    {
        Extensions extensions = Extensions.readExtensions(extensions(0).reader(0));
        assertArrayEquals(PAYLOAD_0, extensions.getExtension(0));
        assertArrayEquals(new byte[0], extensions.getExtension(5));
    }

    @Test
    void truncatedPayloadThrowsEofException()
    {
        // the first payload is complete, the second one claims Integer.MAX_VALUE bytes but has only 2:
        // fails with EOFException, without allocating 2 GiB
        Bitreader reader = extensions(Integer.MAX_VALUE).bytes(PAYLOAD_5).reader(0);
        EOFException ex = assertThrows(EOFException.class, () -> Extensions.readExtensions(reader));
        assertEquals("Expected " + Integer.MAX_VALUE + " bytes, got 2", ex.getMessage());
    }

    @Test
    void rejectsLengthAboveIntegerMaxValue()
    {
        Bitreader reader = extensions(Integer.MAX_VALUE + 1L).reader(0);
        assertThrows(UnsupportedOperationException.class, () -> Extensions.readExtensions(reader));
    }
}
