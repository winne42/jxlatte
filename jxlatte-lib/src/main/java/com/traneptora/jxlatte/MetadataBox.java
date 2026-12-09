package com.traneptora.jxlatte;

import java.util.Arrays;

/**
 * A metadata box from the JPEG XL container (ISO/IEC 18181-2): Exif, XMP or JUMBF.
 * <p>
 * Metadata boxes can also be stored Brotli compressed, in a {@code brob} box. Then {@link #getType()} is the type of
 * the compressed box (for example {@code "Exif"}), and the box is decompressed with the
 * {@link JXLOptions#brotliDecoder} if one is set. If there is no Brotli decoder, or decompression fails,
 * {@link #isCompressed()} returns {@code true} and {@link #getData()} returns the Brotli compressed data.
 * </p>
 */
public final class MetadataBox
{
    /** Box type of Exif metadata: a 4 byte offset to the TIFF header, followed by the TIFF structure */
    public static final String TYPE_EXIF = "Exif";

    /** Box type of XMP metadata (XML, UTF-8): {@code "xml "}, with a trailing space, as box types have 4 bytes */
    public static final String TYPE_XMP = "xml ";

    /** Box type of JUMBF metadata (ISO/IEC 19566-5): the contents of a JUMBF superbox */
    public static final String TYPE_JUMBF = "jumb";

    /**
     * Maximum size of a metadata box, in bytes, compressed or decompressed. Larger boxes are skipped, to avoid huge
     * allocations from corrupt files.
     */
    public static final int MAX_SIZE = 64 << 20;

    private final String type;
    private final boolean compressed;
    private final byte[] data;

    /**
     * @param type the box type, 4 characters, for example {@link #TYPE_EXIF}
     * @param compressed whether {@code data} is Brotli compressed (the contents of a {@code brob} box, after the box
     * type)
     * @param data the box contents, without the box header
     */
    public MetadataBox(String type, boolean compressed, byte[] data)
    {
        if (type.length() != 4)
            throw new IllegalArgumentException("Box type must have 4 characters: " + type);
        this.type = type;
        this.compressed = compressed;
        this.data = data.clone();
    }

    /**
     * Returns the box type, for example {@link #TYPE_EXIF}. For a Brotli compressed box, this is the type of the
     * compressed box, never {@code "brob"}.
     */
    public String getType()
    {
        return type;
    }

    /**
     * Returns {@code true} if the box was Brotli compressed and could not be decompressed, so {@link #getData()}
     * returns the Brotli compressed data. See {@link JXLOptions#brotliDecoder}.
     */
    public boolean isCompressed()
    {
        return compressed;
    }

    /**
     * Returns a copy of the box contents, without the box header (and without the box type of a {@code brob} box).
     */
    public byte[] getData()
    {
        return data.clone();
    }

    /**
     * Returns the length of the box contents, see {@link #getData()}.
     */
    public int getLength()
    {
        return data.length;
    }

    /**
     * Returns the TIFF structure of an Exif box, without the 4 byte offset in front of it, or {@code null} if the box
     * is not a valid (uncompressed) Exif box.
     */
    byte[] getExifTIFF()
    {
        if (compressed || !TYPE_EXIF.equals(type))
            return null;
        return extractExifTIFF(data);
    }

    /**
     * Extracts the TIFF structure from the contents of an Exif box: a 4 byte big endian offset, followed by the TIFF
     * header at that offset. Returns {@code null} if the offset is invalid or there is no TIFF header (checked like
     * libjxl does).
     */
    static byte[] extractExifTIFF(byte[] content)
    {
        // 4 byte offset, followed by at least 12 bytes of TIFF data (header and IFD entry count)
        if (content.length < 16)
            return null;
        long offset = ((content[0] & 0xFFL) << 24) | ((content[1] & 0xFF) << 16) | ((content[2] & 0xFF) << 8)
            | (content[3] & 0xFF);
        if (offset > content.length - 16)
            return null;
        int start = 4 + (int)offset;
        boolean bigEndian = content[start] == 'M' && content[start + 1] == 'M' && content[start + 2] == 0
            && content[start + 3] == 0x2A;
        boolean littleEndian = content[start] == 'I' && content[start + 1] == 'I' && content[start + 2] == 0x2A
            && content[start + 3] == 0;
        if (!bigEndian && !littleEndian)
            return null;
        return Arrays.copyOfRange(content, start, content.length);
    }

    @Override
    public String toString()
    {
        return String.format("MetadataBox [type=%s, length=%d%s]", type, data.length,
            compressed ? ", Brotli compressed" : "");
    }
}
