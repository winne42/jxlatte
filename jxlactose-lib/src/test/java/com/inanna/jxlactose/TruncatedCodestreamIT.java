package com.inanna.jxlactose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.inanna.jxlactose.io.Loggers;

/** Decodes samples that are cut short, and checks how decoding fails */
class TruncatedCodestreamIT
{

    private static byte[] readSample(String sampleName)
        throws IOException
    {
        String resource = "/samples/" + sampleName;
        try (InputStream in = TruncatedCodestreamIT.class.getResourceAsStream(resource)) {
            assertNotNull(in, "missing classpath resource " + resource);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int count; (count = in.read(buffer)) > 0;) {
                out.write(buffer, 0, count);
            }
            return out.toByteArray();
        }
    }

    /**
     * A bare codestream with LF groups, so its frame has several TOC entries, cut one byte short: the last TOC entry
     * can't be read in full. Fails with an EOFException that names the TOC entry and keeps the EOFException of the
     * read itself as its cause.
     */
    @Test
    void truncatedTocEntryThrowsEofException()
        throws IOException
    {
        byte[] sample = readSample("vardct-lf-groups-2080x32.jxl");
        byte[] truncated = Arrays.copyOf(sample, sample.length - 1);
        try (JXLDecoder decoder = new JXLDecoder(new ByteArrayInputStream(truncated))) {
            EOFException ex = assertThrows(EOFException.class, () -> decoder.decode(Loggers.noop()));
            assertEquals("Unable to read full TOC entry: Expected 33 bytes, got 32", ex.getMessage());
            EOFException cause = assertInstanceOf(EOFException.class, ex.getCause());
            assertEquals("Expected 33 bytes, got 32", cause.getMessage());
        }
    }
}
