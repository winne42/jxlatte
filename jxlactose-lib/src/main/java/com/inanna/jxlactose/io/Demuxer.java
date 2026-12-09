package com.inanna.jxlactose.io;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.inanna.jxlactose.MetadataBox;
import com.inanna.jxlactose.util.functional.ExceptionalSupplier;

public class Demuxer
    implements ExceptionalSupplier<byte[]>, Closeable
{

    private static final byte[] CONTAINER_SIGNATURE = new byte[] {
        0x00, 0x00, 0x00, 0x0C, 'J', 'X', 'L', ' ', 0x0D, 0x0A, (byte)0x87, 0x0A
    };

    private static final int JXLC = (int)makeTag(new byte[] {'j', 'x', 'l', 'c'});
    private static final int JXLP = (int)makeTag(new byte[] {'j', 'x', 'l', 'p'});
    private static final int JXLL = (int)makeTag(new byte[] {'j', 'x', 'l', 'l'});
    private static final int BROB = (int)makeTag(new byte[] {'b', 'r', 'o', 'b'});
    private static final int EXIF = (int)makeTag(MetadataBox.TYPE_EXIF.getBytes(StandardCharsets.US_ASCII));
    private static final int XML = (int)makeTag(MetadataBox.TYPE_XMP.getBytes(StandardCharsets.US_ASCII));
    private static final int JUMB = (int)makeTag(MetadataBox.TYPE_JUMBF.getBytes(StandardCharsets.US_ASCII));

    public static long makeTag(byte[] tagArray, int offset, int length)
    {
        long tag = 0;
        for (int i = offset; i < offset + length; i++) {
            tag = (tag << 8) | (tagArray[i] & 0xFF);
        }
        return tag;
    }

    public static long makeTag(byte[] tagArray)
    {
        return makeTag(tagArray, 0, tagArray.length);
    }

    private PushbackInputStream in;
    private int level = 5;
    private boolean foundSignature = false;
    private long posInBox = 0;
    private long boxSize;
    // true if the current box has size 0 in its header, i.e. extends to EOF
    private boolean unbounded;
    private boolean container;
    private List<MetadataBox> metadataBoxes = new ArrayList<>();

    public Demuxer(InputStream in)
    {
        this.in = new PushbackInputStream(in);
    }

    public int getLevel()
    {
        return this.level;
    }

    public void reset()
    {
        this.level = 5;
        this.foundSignature = false;
        this.posInBox = 0;
        this.unbounded = false;
    }

    public void pushBack(byte[] buffer)
    {
        this.in.pushBack(buffer);
    }

    /**
     * Returns the metadata boxes (Exif, XMP, JUMBF, also Brotli compressed) read so far, in file order. Boxes after
     * the codestream are only read by {@link #readRemainingBoxes()}.
     */
    public List<MetadataBox> getMetadataBoxes()
    {
        return Collections.unmodifiableList(metadataBoxes);
    }

    /**
     * Reads the rest of a container file after the codestream is fully decoded, to find metadata boxes after the
     * codestream. Codestream bytes pushed back by the decoder are discarded. Does nothing for a bare codestream.
     */
    public void readRemainingBoxes()
        throws IOException
    {
        if (!foundSignature || !container)
            return;
        // the pushed back bytes were already counted as read from the current codestream box
        in.discardPushedBack();
        while (supplyExceptionally().length > 0)
            ;
    }

    private byte[] containerDemux()
        throws IOException
    {
        byte[] boxSizeArray = new byte[8];
        byte[] boxTag = new byte[4];
        while (true) {
            int c = IOHelper.readFully(this.in, boxSizeArray, 0, 4);
            if (c != 0) {
                if (c < 4) {
                    throw new InvalidBitstreamException("Truncated box size");
                }

                return new byte[0];
            }
            long rawSize = makeTag(boxSizeArray, 0, 4);
            int headerSize = 8;
            if (rawSize == 1) {
                if (IOHelper.readFully(this.in, boxSizeArray, 0, 8) != 0) {
                    throw new InvalidBitstreamException("Truncated extended size");
                }
                rawSize = makeTag(boxSizeArray, 0, 8);
                headerSize = 16;
            }
            // box size includes the header; 0 means the box extends to EOF
            this.unbounded = rawSize == 0;
            if (!this.unbounded && rawSize < headerSize) {
                throw new InvalidBitstreamException("Illegal box size");
            }
            this.boxSize = this.unbounded ? 0 : rawSize - headerSize;
            if (IOHelper.readFully(this.in, boxTag) != 0) {
                throw new InvalidBitstreamException("Truncated box tag");
            }
            int tag = (int)makeTag(boxTag);
            if (tag == JXLL) {
                if (this.unbounded || this.boxSize != 1L) {
                    throw new InvalidBitstreamException("jxll box must be size == 1");
                }
                int l = this.in.read();
                if (l != 5 && l != 10) {
                    throw new InvalidBitstreamException(String.format("Invalid level: %d", this.level));
                }
                this.level = l;
                continue;
            }
            if (tag == JXLP) {
                if (IOHelper.readFully(this.in, boxTag) != 0) {
                    throw new InvalidBitstreamException("Truncated sequence number");
                }
                if (!this.unbounded) {
                    if (this.boxSize < 4) {
                        throw new InvalidBitstreamException("Illegal jxlp box size");
                    }
                    this.boxSize -= 4;
                }
            }
            if (tag == JXLP || tag == JXLC) {
                this.posInBox = 0;
                return this.supplyExceptionally();
            }
            readOtherBox(tag);
            // a box that extends to EOF is the last box
            if (unbounded)
                return new byte[0];
        }
    }

    /**
     * Reads the contents of the current box, which is not a codestream box: keeps a metadata box, skips all others.
     */
    private void readOtherBox(int tag)
        throws IOException
    {
        long length = boxSize;
        boolean compressed = false;
        if (tag == BROB) {
            // Brotli compressed box: the type of the compressed box, followed by the Brotli stream
            if (!unbounded && length < 4) {
                skipBoxContents(length);
                return;
            }
            byte[] compressedTag = new byte[4];
            if (IOHelper.readFully(in, compressedTag) != 0)
                throw new InvalidBitstreamException("Truncated brob box");
            tag = (int)makeTag(compressedTag);
            length -= 4;
            compressed = true;
        }
        String type = metadataType(tag);
        if (type == null) {
            skipBoxContents(length);
            return;
        }
        byte[] data = readBoxContents(length);
        if (data != null)
            metadataBoxes.add(new MetadataBox(type, compressed, data));
    }

    private static String metadataType(int tag)
    {
        if (tag == EXIF)
            return MetadataBox.TYPE_EXIF;
        if (tag == XML)
            return MetadataBox.TYPE_XMP;
        if (tag == JUMB)
            return MetadataBox.TYPE_JUMBF;
        return null;
    }

    /**
     * Skips the rest of the current box: {@code length} bytes, or to EOF if the box is unbounded.
     */
    private void skipBoxContents(long length)
        throws IOException
    {
        if (unbounded) {
            byte[] discard = new byte[4096];
            while (in.read(discard) >= 0)
                ;
        } else if (IOHelper.skipFully(in, length) != 0) {
            throw new InvalidBitstreamException("Truncated extra box");
        }
    }

    /**
     * Reads the rest of the current box: {@code length} bytes, or to EOF if the box is unbounded. Returns
     * {@code null} (and skips the contents) if the box is larger than {@link MetadataBox#MAX_SIZE}.
     */
    private byte[] readBoxContents(long length)
        throws IOException
    {
        if (!unbounded && length > MetadataBox.MAX_SIZE) {
            skipBoxContents(length);
            return null;
        }
        // read in chunks instead of allocating the declared length up front, it may be corrupt
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        long remaining = length;
        while (unbounded || remaining > 0) {
            int len = unbounded ? buffer.length : (int)Math.min(buffer.length, remaining);
            int read = in.read(buffer, 0, len);
            if (read < 0) {
                if (unbounded)
                    break;
                throw new InvalidBitstreamException("Truncated extra box");
            }
            if (out.size() + read > MetadataBox.MAX_SIZE) {
                // only possible for an unbounded box
                skipBoxContents(0);
                return null;
            }
            out.write(buffer, 0, read);
            remaining -= read;
        }
        return out.toByteArray();
    }

    @Override
    public byte[] supplyExceptionally()
        throws IOException
    {
        if (!this.foundSignature) {
            byte[] signature = new byte[12];
            int remaining = IOHelper.readFully(this.in, signature);
            this.foundSignature = true;
            this.unbounded = false;
            if (!Arrays.equals(signature, CONTAINER_SIGNATURE)) {
                if (remaining != 0) {
                    // shorter than 12 bytes, kinda sus
                    byte[] buf = new byte[signature.length - remaining];
                    System.arraycopy(signature, 0, buf, 0, buf.length);
                    signature = buf;
                }
                this.boxSize = 0;
                this.posInBox = signature.length;
                this.container = false;
                return signature;
            } else {
                this.boxSize = 12;
                this.posInBox = 12;
                this.container = true;
            }
        }

        if (!this.container || this.unbounded || this.posInBox < this.boxSize) {
            int len = 4096;
            if (this.boxSize > 0 && this.boxSize - this.posInBox < len) {
                len = (int)(Math.min(Integer.MAX_VALUE, this.boxSize - this.posInBox));
            }
            byte[] buf = new byte[len];
            int remaining = IOHelper.readFully(this.in, buf);
            this.posInBox += len - remaining;
            if (remaining > 0) {
                if (remaining == len) {
                    return new byte[0];
                }
                byte[] b2 = new byte[len - remaining];
                System.arraycopy(buf, 0, b2, 0, b2.length);
                buf = b2;
            }
            return buf;
        }

        return this.containerDemux();
    }

    @Override
    public void close()
        throws IOException
    {
        this.in.close();
    }
}
