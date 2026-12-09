package com.traneptora.jxlatte;

import java.io.IOException;

/**
 * Decompresses Brotli compressed metadata boxes ({@code brob} boxes, see {@link MetadataBox}).
 * <p>
 * JXLatte has no Brotli decoder of its own. Set {@link JXLOptions#brotliDecoder} to an implementation, for example
 * one based on {@code org.brotli:dec}:
 * </p>
 *
 * <pre>
 * options.brotliDecoder = (compressed, maxLength) -&gt; {
 *     try (InputStream in = new BrotliInputStream(new ByteArrayInputStream(compressed))) {
 *         // read at most maxLength bytes, fail if there are more
 *     }
 * };
 * </pre>
 */
@FunctionalInterface
public interface BrotliDecoder
{
    /**
     * Decompresses a complete Brotli stream.
     *
     * @param compressed the Brotli compressed data
     * @param maxLength the maximum length of the decompressed data
     * @return the decompressed data
     * @throws IOException if the data is not a valid Brotli stream, or decompresses to more than {@code maxLength}
     * bytes
     */
    byte[] decompress(byte[] compressed, int maxLength)
        throws IOException;
}
