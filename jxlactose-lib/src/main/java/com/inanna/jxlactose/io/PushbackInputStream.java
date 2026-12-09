package com.inanna.jxlactose.io;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.function.Supplier;

public class PushbackInputStream
    extends InputStream
{
    private byte[] buffer = null;
    private int bufferPos = 0;
    private Supplier<byte[]> supplier = null;
    private Queue<byte[]> fifo = new ArrayDeque<>();
    private InputStream in = null;

    public PushbackInputStream(Supplier<byte[]> supplier)
    {
        this.supplier = supplier;
    }

    public PushbackInputStream(InputStream in)
    {
        this.in = in;
    }

    public void pushBack(byte[] array)
    {
        this.fifo.add(array);
    }

    /**
     * Discards all pushed back bytes that were not read yet.
     */
    public void discardPushedBack()
    {
        this.buffer = null;
        this.bufferPos = 0;
        this.fifo.clear();
    }

    /* returns true upon EOF */
    private boolean refillBuffer()
        throws IOException
    {
        if (this.buffer == null || this.bufferPos >= this.buffer.length) {
            this.bufferPos = 0;
            this.buffer = this.fifo.poll();
        }
        if (this.buffer == null && this.in == null) {
            this.buffer = this.supplier.get();
        }
        return this.buffer != null && this.buffer.length == 0;
    }

    @Override
    public int available()
        throws IOException
    {
        return this.buffer != null ? this.buffer.length - this.bufferPos : this.in != null ? this.in.available() : 0;
    }

    public byte[] drain()
    {
        if (this.buffer == null || this.bufferPos >= this.buffer.length) {
            return null;
        }
        byte[] result = new byte[this.buffer.length - this.bufferPos];
        System.arraycopy(this.buffer, this.bufferPos, result, 0, result.length);
        this.buffer = this.fifo.poll();
        this.bufferPos = 0;
        return result;
    }

    @Override
    public int read()
        throws IOException
    {
        if (this.refillBuffer()) {
            return -1;
        }

        if (this.buffer == null) {
            return this.in.read();
        }

        return 0xFF & this.buffer[this.bufferPos++];
    }

    @Override
    public int read(byte[] b)
        throws IOException
    {
        return this.read(b, 0, b.length);
    }

    @Override
    public int read(byte[] b, int offset, int length)
        throws IOException
    {
        if (this.refillBuffer()) {
            return -1;
        }

        if (this.buffer == null) {
            return this.in.read(b, offset, length);
        }

        int count = this.available();
        if (count > length) {
            count = length;
        }
        System.arraycopy(this.buffer, this.bufferPos, b, offset, count);
        this.bufferPos += count;
        return count;
    }

    @Override
    public long skip(long n)
        throws IOException
    {
        if ((n <= 0) || this.refillBuffer()) {
            return 0;
        }
        if (this.buffer == null) {
            try {
                long count = Math.min(n, this.in.available());
                return this.in.skip(count);
            } catch (IOException ioe) {
                if (ioe.getMessage().equals("Illegal seek")) {
                    return 0;
                }
                throw ioe;
            }
        }

        int count = this.available();
        if (count > n) {
            count = (int)n;
        }
        this.bufferPos += count;
        return count;
    }

    @Override
    public void close()
        throws IOException
    {
        if (this.in != null) {
            this.in.close();
        }
    }
}
