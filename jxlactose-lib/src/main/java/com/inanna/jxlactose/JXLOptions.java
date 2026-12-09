package com.inanna.jxlactose;

import com.inanna.jxlactose.io.LogLevel;

/**
 * Decoder-side options for {@link JXLDecoder} / {@link JXLCodestreamDecoder}.
 * CLI output settings live in {@code com.inanna.jxlactose.CliOptions}.
 */
public class JXLOptions
{

    /** Leave peak detection to the transform heuristics. */
    public static final int PEAK_DETECT_AUTO = -1;
    /** Always run peak detection during color transforms. */
    public static final int PEAK_DETECT_ON = 1;
    /** Never run peak detection during color transforms. */
    public static final int PEAK_DETECT_OFF = 2;

    /** Verbosity threshold for {@link com.inanna.jxlactose.io.PrintWriterLoggers}. */
    public LogLevel verbosity = LogLevel.BASE;
    public boolean renderVarblocks = false;
    public boolean parseOnly = false;
    /** When true, spot-color extras are left as separate channels (not rendered into color). */
    public boolean norenderSpotColors = false;
    /**
     * Decompresses Brotli compressed ({@code brob}) metadata boxes. If {@code null} (the default), these boxes are
     * kept compressed, see {@link MetadataBox#isCompressed()}.
     */
    public BrotliDecoder brotliDecoder = null;

    /** Optional label used in decoder info logs (e.g. input path or {@code <stdin>}). */
    public String input = null;

    public JXLOptions()
    {

    }

    public JXLOptions(JXLOptions options)
    {
        this.verbosity = options.verbosity;
        this.renderVarblocks = options.renderVarblocks;
        this.parseOnly = options.parseOnly;
        this.norenderSpotColors = options.norenderSpotColors;
        this.brotliDecoder = options.brotliDecoder;
        this.input = options.input;
    }
}
