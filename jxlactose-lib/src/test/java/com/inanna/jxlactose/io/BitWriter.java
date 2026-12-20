package com.inanna.jxlactose.io;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

/** Writes bits least significant first, like the JPEG XL bitstream, to build bitstreams for {@link Bitreader} */
public final class BitWriter
{
    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private int current;
    private int count;

    public BitWriter bits(long value, int n)
    {
        for (int i = 0; i < n; i++) {
            this.current |= (int)((value >>> i) & 1) << this.count;
            if (++this.count == 8) {
                this.out.write(this.current);
                this.current = this.count = 0;
            }
        }
        return this;
    }

    /** Writes each byte with 8 bits, at the current (not necessarily aligned) bit position */
    public BitWriter bytes(byte[] data)
    {
        for (byte b : data) {
            this.bits(b & 0xFF, 8);
        }
        return this;
    }

    /** The inverse of {@link Bitreader#readU64} */
    public BitWriter u64(long value)
    {
        if (value == 0) {
            return this.bits(0, 2);
        }
        if (value <= 16) {
            return this.bits(1, 2).bits(value - 1, 4);
        }
        if (value <= 272) {
            return this.bits(2, 2).bits(value - 17, 8);
        }
        this.bits(3, 2).bits(value, 12);
        long rest = value >>> 12;
        for (int shift = 12; rest != 0; shift += 8) {
            this.bits(1, 1);
            if (shift == 60) {
                return this.bits(rest, 4);
            }
            this.bits(rest, 8);
            rest >>>= 8;
        }
        return this.bits(0, 1);
    }

    /**
     * @param padding zero bytes appended after the bits written (and zero padded to a byte), for readers that read
     * ahead, like entropy decoders
     */
    public Bitreader reader(int padding)
    {
        if (this.count > 0) {
            this.bits(0, 8 - this.count);
        }
        this.out.write(new byte[padding], 0, padding);
        return new Bitreader(new ByteArrayInputStream(this.out.toByteArray()));
    }
}
