package com.traneptora.jxlatte;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class MetadataBoxTest
{

    private static final byte[] TIFF = bytes('M', 'M', 0, 42, 0, 0, 0, 8, 0, 0, 0, 0);

    private static byte[] bytes(int... values)
    {
        byte[] data = new byte[values.length];
        for (int i = 0; i < values.length; i++)
            data[i] = (byte)values[i];
        return data;
    }

    private static byte[] exifBox(int offset, byte[] tiff)
    {
        byte[] content = new byte[4 + offset + tiff.length];
        content[3] = (byte)offset;
        System.arraycopy(tiff, 0, content, 4 + offset, tiff.length);
        return content;
    }

    @Test
    void extractExifTIFFSkipsOffset()
    {
        assertArrayEquals(TIFF, MetadataBox.extractExifTIFF(exifBox(0, TIFF)));
        assertArrayEquals(TIFF, MetadataBox.extractExifTIFF(exifBox(6, TIFF)));
        byte[] littleEndian = bytes('I', 'I', 42, 0, 8, 0, 0, 0, 0, 0, 0, 0);
        assertArrayEquals(littleEndian, MetadataBox.extractExifTIFF(exifBox(0, littleEndian)));
    }

    @Test
    void extractExifTIFFRejectsInvalidData()
    {
        // too short
        assertNull(MetadataBox.extractExifTIFF(exifBox(0, Arrays.copyOf(TIFF, 11))));
        // offset beyond the data
        byte[] content = exifBox(0, TIFF);
        content[3] = 1;
        assertNull(MetadataBox.extractExifTIFF(content));
        content[0] = (byte)0xFF;
        assertNull(MetadataBox.extractExifTIFF(content));
        // no TIFF header
        byte[] noTiff = TIFF.clone();
        noTiff[2] = 0x2B;
        assertNull(MetadataBox.extractExifTIFF(exifBox(0, noTiff)));
    }

    @Test
    void exifTIFFOnlyForUncompressedExif()
    {
        byte[] content = exifBox(0, TIFF);
        assertArrayEquals(TIFF, new MetadataBox(MetadataBox.TYPE_EXIF, false, content).getExifTIFF());
        assertNull(new MetadataBox(MetadataBox.TYPE_EXIF, true, content).getExifTIFF());
        assertNull(new MetadataBox(MetadataBox.TYPE_XMP, false, content).getExifTIFF());
    }

    @Test
    void dataIsCopied()
    {
        byte[] data = bytes(1, 2, 3);
        MetadataBox box = new MetadataBox(MetadataBox.TYPE_JUMBF, false, data);
        data[0] = 9;
        box.getData()[1] = 9;
        assertArrayEquals(bytes(1, 2, 3), box.getData());
    }

    @Test
    void typeMustHaveFourCharacters()
    {
        assertThrows(IllegalArgumentException.class, () -> new MetadataBox("xml", false, new byte[0]));
    }
}
