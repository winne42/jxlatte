package com.traneptora.jxlatte;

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

import com.traneptora.jxlatte.io.Demuxer;
import com.traneptora.jxlatte.io.Loggers;
import com.traneptora.jxlatte.io.PushbackInputStream;

public class JXLDecoder
    implements Closeable
{
    private Demuxer demuxer;
    private JXLCodestreamDecoder decoder;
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
        demuxer = new Demuxer(in);
        decoder = new JXLCodestreamDecoder(new PushbackInputStream(demuxer), options, demuxer);
    }

    public JXLImage decode()
        throws IOException
    {
        demuxer.reset();
        JXLImage image = decoder.decode();
        try {
            demuxer.readRemainingBoxes();
        } catch (IOException ex) {
            // the image is decoded, don't fail because of corrupt or truncated boxes after the codestream
            Loggers loggers = new Loggers(options,
                new PrintWriter(new OutputStreamWriter(System.err, StandardCharsets.UTF_8), true));
            loggers.log(Loggers.LOG_INFO, "Ignoring container boxes after the codestream: %s", ex.getMessage());
        }
        // the demuxer only adds boxes, decompress again only if there are new ones
        List<MetadataBox> found = demuxer.getMetadataBoxes();
        if (found.size() != metadataBoxes.size())
            metadataBoxes = decompressBoxes(found);
        if (image != null)
            image.setMetadataBoxes(metadataBoxes);
        return image;
    }

    /**
     * Returns the metadata boxes (Exif, XMP, JUMBF) of the container, in file order, after {@link #decode()}. Also
     * available if {@link JXLOptions#parseOnly} is set. Empty for a bare codestream.
     */
    public List<MetadataBox> getMetadataBoxes()
    {
        return metadataBoxes;
    }

    private List<MetadataBox> decompressBoxes(List<MetadataBox> boxes)
    {
        List<MetadataBox> result = new ArrayList<>(boxes.size());
        for (MetadataBox box : boxes) {
            if (box.isCompressed() && options.brotliDecoder != null) {
                try {
                    byte[] data = options.brotliDecoder.decompress(box.getData(), MetadataBox.MAX_SIZE);
                    box = new MetadataBox(box.getType(), false, data);
                } catch (IOException | RuntimeException ex) {
                    // keep the box compressed
                }
            }
            result.add(box);
        }
        return Collections.unmodifiableList(result);
    }

    public boolean atEnd()
        throws IOException
    {
        return decoder.atEnd();
    }

    @Override
    public void close()
        throws IOException
    {
        demuxer.close();
    }
}
