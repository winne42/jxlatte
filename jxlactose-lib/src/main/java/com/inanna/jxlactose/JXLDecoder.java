package com.inanna.jxlactose;

import java.io.BufferedInputStream;
import java.io.Closeable;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.inanna.jxlactose.bundle.ImageHeader;
import com.inanna.jxlactose.io.Demuxer;
import com.inanna.jxlactose.io.Loggers;
import com.inanna.jxlactose.io.PushbackInputStream;

public class JXLDecoder
    implements Closeable
{
    private Demuxer demuxer;
    private JXLCodestreamDecoder decoder;
    private boolean headerRead = false;
    private JXLOptions options;
    private List<MetadataBox> metadataBoxes = Collections.emptyList();

    public JXLDecoder(String filename)
        throws FileNotFoundException
    {
        this(filename, new JXLOptions());
    }

    public JXLDecoder(InputStream in)
    {
        this(in, new JXLOptions());
    }

    public JXLDecoder(String filename, JXLOptions options)
        throws FileNotFoundException
    {
        this(new BufferedInputStream(new FileInputStream(filename)), options);
    }

    public JXLDecoder(InputStream in, JXLOptions options)
    {
        this.options = options;
        this.demuxer = new Demuxer(in);
        this.decoder = new JXLCodestreamDecoder(new PushbackInputStream(this.demuxer), options, this.demuxer);
    }

    /**
     * Reads the image header (size, bit depth, channels, color encoding, ICC profile etc.), without decoding the image.
     * A subsequent call to {@link #decode()} continues from the header, and decodes the corresponding image.
     *
     * @return the image header
     */
    public ImageHeader readHeader()
        throws IOException
    {
        this.beginHeaderRead();
        return this.decoder.readHeader();
    }

    /**
     * @param err destination for log lines
     * @return the image header
     */
    public ImageHeader readHeader(PrintWriter err)
        throws IOException
    {
        this.beginHeaderRead();
        return this.decoder.readHeader(err);
    }

    /**
     * @param loggers logger for decoder diagnostics
     * @return the image header
     */
    public ImageHeader readHeader(Loggers loggers)
        throws IOException
    {
        this.beginHeaderRead();
        return this.decoder.readHeader(loggers);
    }

    public JXLImage decode()
        throws IOException
    {
        this.beginDecode();
        return this.readMetadataBoxes(this.decoder.decode(), null);
    }

    /**
     * @param err destination for log lines
     * @return the decoded image, or {@code null} at end / parse-only
     */
    public JXLImage decode(PrintWriter err)
        throws IOException
    {
        this.beginDecode();
        return this.readMetadataBoxes(this.decoder.decode(err), Loggers.toPrintWriter(this.options, err));
    }

    /**
     * @param loggers logger for decoder diagnostics
     * @return the decoded image, or {@code null} at end / parse-only
     */
    public JXLImage decode(Loggers loggers)
        throws IOException
    {
        this.beginDecode();
        return this.readMetadataBoxes(this.decoder.decode(loggers), loggers);
    }

    /**
     * Returns the metadata boxes (Exif, XMP, JUMBF) of the container, in file order, after {@link #decode()}. Also
     * available if {@link JXLOptions#parseOnly} is set. Empty for a bare codestream.
     *
     * @return the metadata boxes, unmodifiable
     */
    public List<MetadataBox> getMetadataBoxes()
    {
        return this.metadataBoxes;
    }

    public boolean atEnd()
        throws IOException
    {
        return this.decoder.atEnd();
    }

    @Override
    public void close()
        throws IOException
    {
        this.demuxer.close();
    }

    /**
     * Reads the container boxes after the codestream and attaches the metadata boxes to {@code image}.
     *
     * @param image the decoded image, or {@code null}
     * @param loggers logger for ignored boxes, or {@code null} for the default logger
     * @return {@code image}
     */
    private JXLImage readMetadataBoxes(JXLImage image, Loggers loggers)
    {
        try {
            this.demuxer.readRemainingBoxes();
        } catch (IOException ex) {
            // the image is decoded, don't fail because of corrupt or truncated boxes after the codestream
            if (loggers == null) {
                loggers = Loggers.preferSlf4j(this.options, Loggers.toPrintWriter(this.options,
                    new PrintWriter(new OutputStreamWriter(System.err, StandardCharsets.UTF_8), true)));
            }
            loggers.info("Ignoring container boxes after the codestream: %s", ex.getMessage());
        }
        // the demuxer only adds boxes, decompress again only if there are new ones
        List<MetadataBox> found = this.demuxer.getMetadataBoxes();
        if (found.size() != this.metadataBoxes.size()) {
            this.metadataBoxes = this.decompressBoxes(found);
        }
        if (image != null) {
            image.setMetadataBoxes(this.metadataBoxes);
        }
        return image;
    }

    private List<MetadataBox> decompressBoxes(List<MetadataBox> boxes)
    {
        List<MetadataBox> result = new ArrayList<>(boxes.size());
        for (MetadataBox box : boxes) {
            if (box.isCompressed() && this.options.brotliDecoder != null) {
                try {
                    byte[] data = this.options.brotliDecoder.decompress(box.getData(), MetadataBox.MAX_SIZE);
                    box = new MetadataBox(box.getType(), false, data);
                } catch (IOException | RuntimeException ex) {
                    // keep the box compressed
                }
            }
            result.add(box);
        }
        return Collections.unmodifiableList(result);
    }

    private void beginHeaderRead()
        throws IOException
    {
        if (!this.headerRead) {
            this.demuxer.reset();
            this.headerRead = true;
        }
    }

    private void beginDecode()
        throws IOException
    {
        // don't reset the demuxer if the header was already read, as decoding continues after the header
        if (!this.headerRead) {
            this.demuxer.reset();
        }
        this.headerRead = false;
    }
}
