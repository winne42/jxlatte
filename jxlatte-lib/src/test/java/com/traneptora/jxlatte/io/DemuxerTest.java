package com.traneptora.jxlatte.io;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.traneptora.jxlatte.MetadataBox;

class DemuxerTest
{

    private static final byte[] SIGNATURE = new byte[] {
        0x00, 0x00, 0x00, 0x0C, 'J', 'X', 'L', ' ', 0x0D, 0x0A, (byte)0x87, 0x0A
    };

    private static final byte[] FTYP = box("ftyp", bytes('j', 'x', 'l', ' ', 0, 0, 0, 0, 'j', 'x', 'l', ' '));

    private static final byte[] CODESTREAM = bytes(0xFF, 0x0A, 1, 2, 3, 4, 5, 6, 7, 8);

    private static byte[] bytes(int... values)
    {
        byte[] data = new byte[values.length];
        for (int i = 0; i < values.length; i++)
            data[i] = (byte)values[i];
        return data;
    }

    private static byte[] header(int size, String type)
    {
        byte[] t = type.getBytes(StandardCharsets.US_ASCII);
        return new byte[] {
            (byte)(size >>> 24), (byte)(size >>> 16), (byte)(size >>> 8), (byte)size, t[0], t[1], t[2], t[3]
        };
    }

    private static byte[] box(String type, byte[] contents)
    {
        return concat(header(8 + contents.length, type), contents);
    }

    private static byte[] unboundedBox(String type, byte[] contents)
    {
        return concat(header(0, type), contents);
    }

    private static byte[] concat(byte[]... parts)
    {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts)
            out.write(part, 0, part.length);
        return out.toByteArray();
    }

    private static byte[] demux(byte[] file)
        throws IOException
    {
        try (Demuxer demuxer = new Demuxer(new ByteArrayInputStream(file))) {
            return demux(demuxer);
        }
    }

    private static byte[] demux(Demuxer demuxer)
        throws IOException
    {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < 1000; i++) {
            byte[] chunk = demuxer.supplyExceptionally();
            if (chunk.length == 0)
                return out.toByteArray();
            out.write(chunk, 0, chunk.length);
        }
        fail("Demuxer did not reach end of stream");
        return null;
    }

    private static void assertBox(String type, boolean compressed, byte[] data, MetadataBox box)
    {
        assertEquals(type, box.getType());
        assertEquals(compressed, box.isCompressed());
        assertArrayEquals(data, box.getData());
    }

    @Test
    void bareCodestreamPassesThrough()
        throws IOException
    {
        assertArrayEquals(CODESTREAM, demux(CODESTREAM));
    }

    @Test
    void boundedCodestreamBox()
        throws IOException
    {
        assertArrayEquals(CODESTREAM, demux(concat(SIGNATURE, FTYP, box("jxlc", CODESTREAM))));
    }

    @Test
    void unboundedCodestreamBox()
        throws IOException
    {
        assertArrayEquals(CODESTREAM, demux(concat(SIGNATURE, FTYP, unboundedBox("jxlc", CODESTREAM))));
    }

    @Test
    void unboundedTrailingMetadataBoxIsSkipped()
        throws IOException
    {
        byte[] file = concat(SIGNATURE, FTYP, box("jxlc", CODESTREAM),
            unboundedBox("Exif", bytes(0, 0, 0, 0, 'M', 'M', 0, 42, 0, 0, 0, 8)));
        assertArrayEquals(CODESTREAM, demux(file));
    }

    @Test
    void emptyMetadataBoxIsSkipped()
        throws IOException
    {
        byte[] file = concat(SIGNATURE, FTYP, box("xml ", new byte[0]), box("jxlc", CODESTREAM));
        assertArrayEquals(CODESTREAM, demux(file));
    }

    @Test
    void emptyCodestreamBoxIsSkipped()
        throws IOException
    {
        byte[] file = concat(SIGNATURE, FTYP, box("jxlc", new byte[0]), box("Exif", bytes(1, 2, 3)));
        assertArrayEquals(new byte[0], demux(file));
    }

    @Test
    void partialCodestreamBoxesWithUnboundedLast()
        throws IOException
    {
        byte[] first = new byte[] {CODESTREAM[0], CODESTREAM[1], CODESTREAM[2], CODESTREAM[3]};
        byte[] rest = new byte[CODESTREAM.length - first.length];
        System.arraycopy(CODESTREAM, first.length, rest, 0, rest.length);
        byte[] file = concat(SIGNATURE, FTYP, box("jxlp", concat(bytes(0, 0, 0, 0), first)),
            box("Exif", bytes(1, 2, 3)), unboundedBox("jxlp", concat(bytes(0x80, 0, 0, 1), rest)));
        assertArrayEquals(CODESTREAM, demux(file));
    }

    @Test
    void boxSizeSmallerThanHeaderIsRejected()
    {
        byte[] file = concat(SIGNATURE, FTYP, header(4, "Exif"), CODESTREAM);
        assertThrows(InvalidBitstreamException.class, () -> demux(file));
    }

    @Test
    void metadataBoxesAreCollected()
        throws IOException
    {
        byte[] exif = bytes(0, 0, 0, 0, 'M', 'M', 0, 42);
        byte[] jumbf = bytes(1, 2, 3);
        byte[] xmp = "<x:xmpmeta/>".getBytes(StandardCharsets.UTF_8);
        byte[] first = new byte[] {CODESTREAM[0], CODESTREAM[1], CODESTREAM[2], CODESTREAM[3]};
        byte[] rest = new byte[CODESTREAM.length - first.length];
        System.arraycopy(CODESTREAM, first.length, rest, 0, rest.length);
        byte[] file = concat(SIGNATURE, FTYP, box("Exif", exif), box("jxlp", concat(bytes(0, 0, 0, 0), first)),
            box("jumb", jumbf), box("jxlp", concat(bytes(0x80, 0, 0, 1), rest)), box("free", bytes(9, 9)),
            box("xml ", xmp));
        try (Demuxer demuxer = new Demuxer(new ByteArrayInputStream(file))) {
            assertArrayEquals(CODESTREAM, demux(demuxer));
            List<MetadataBox> boxes = demuxer.getMetadataBoxes();
            assertEquals(3, boxes.size());
            assertBox("Exif", false, exif, boxes.get(0));
            assertBox("jumb", false, jumbf, boxes.get(1));
            assertBox("xml ", false, xmp, boxes.get(2));
        }
    }

    @Test
    void brotliCompressedBoxesAreKeptCompressed()
        throws IOException
    {
        byte[] brotli = bytes(0x1B, 2, 3, 4, 5);
        byte[] file = concat(SIGNATURE, FTYP, box("brob", concat("Exif".getBytes(StandardCharsets.US_ASCII), brotli)),
            box("jxlc", CODESTREAM), box("brob", concat("jbrd".getBytes(StandardCharsets.US_ASCII), brotli)),
            box("brob", bytes(1, 2)), unboundedBox("brob", concat("xml ".getBytes(StandardCharsets.US_ASCII), brotli)));
        try (Demuxer demuxer = new Demuxer(new ByteArrayInputStream(file))) {
            assertArrayEquals(CODESTREAM, demux(demuxer));
            List<MetadataBox> boxes = demuxer.getMetadataBoxes();
            assertEquals(2, boxes.size());
            assertBox("Exif", true, brotli, boxes.get(0));
            assertBox("xml ", true, brotli, boxes.get(1));
        }
    }

    @Test
    void unboundedTrailingMetadataBoxIsCollected()
        throws IOException
    {
        byte[] exif = bytes(0, 0, 0, 0, 'I', 'I', 42, 0, 8, 0, 0, 0);
        byte[] file = concat(SIGNATURE, FTYP, box("jxlc", CODESTREAM), unboundedBox("Exif", exif));
        try (Demuxer demuxer = new Demuxer(new ByteArrayInputStream(file))) {
            assertArrayEquals(CODESTREAM, demux(demuxer));
            assertEquals(1, demuxer.getMetadataBoxes().size());
            assertBox("Exif", false, exif, demuxer.getMetadataBoxes().get(0));
        }
    }

    @Test
    void readRemainingBoxesAfterCodestream()
        throws IOException
    {
        byte[] xmp = "<x:xmpmeta/>".getBytes(StandardCharsets.UTF_8);
        byte[] file = concat(SIGNATURE, FTYP, box("jxlc", CODESTREAM), box("xml ", xmp));
        try (Demuxer demuxer = new Demuxer(new ByteArrayInputStream(file))) {
            // like the codestream decoder: read part of the codestream, push back what it didn't use
            byte[] chunk = demuxer.supplyExceptionally();
            assertArrayEquals(CODESTREAM, chunk);
            demuxer.pushBack(new byte[] {chunk[8], chunk[9]});
            assertTrue(demuxer.getMetadataBoxes().isEmpty());
            demuxer.readRemainingBoxes();
            assertEquals(1, demuxer.getMetadataBoxes().size());
            assertBox("xml ", false, xmp, demuxer.getMetadataBoxes().get(0));
            assertEquals(0, demuxer.supplyExceptionally().length);
        }
    }

    @Test
    void readRemainingBoxesOfBareCodestream()
        throws IOException
    {
        try (Demuxer demuxer = new Demuxer(new ByteArrayInputStream(CODESTREAM))) {
            byte[] chunk = demuxer.supplyExceptionally();
            assertFalse(chunk.length == 0);
            demuxer.readRemainingBoxes();
            assertTrue(demuxer.getMetadataBoxes().isEmpty());
        }
    }

    @Test
    void truncatedMetadataBoxIsRejected()
    {
        byte[] file = concat(SIGNATURE, FTYP, box("jxlc", CODESTREAM), header(100, "Exif"), bytes(1, 2, 3));
        assertThrows(InvalidBitstreamException.class, () -> demux(file));
    }
}
