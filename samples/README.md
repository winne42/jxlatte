# Third-party sample files

## ImageIO bit-depth / grayscale fixtures

Synthetic 64×48 images used for ImageIO coverage of 8/16-bit and gray (with/without alpha):

| File | Notes |
|---|---|
| `gray8.jxl` | 8-bit grayscale |
| `gray16.jxl` | 16-bit grayscale |
| `graya8.jxl` | 8-bit gray + alpha |
| `rgb16.jxl` | 16-bit RGB |

## JPEG XL conformance suite

The following sample files come from the JPEG XL conformance test suite (https://github.com/libjxl/conformance), copyright the JPEG XL Project Authors, and are distributed under the BSD 3-Clause license below. According to the conformance suite, the source images of these test cases are licensed CC0.

| File | Conformance test case |
|---|---|
| `animation-icos4d.jxl` | `testcases/animation_icos4d/input.jxl` (unmodified) |
| `bench.jxl` | `testcases/bench_oriented_brg/input.jxl` (unmodified) |
| `blendmodes_5.jxl` | `testcases/blendmodes_5/input.jxl` (unmodified) |
| `cmyk-layers.jxl` | `testcases/cmyk_layers/input.jxl` (unmodified) |
| `grayscale-jpeg.jxl` | `testcases/grayscale_jpeg/input.jxl` (unmodified) |
| `mul-no-extra-channels.jxl` | `testcases/mul_no_extra_channels/input.jxl` (unmodified) |
| `patches-lossless.jxl` | `testcases/patches_lossless/input.jxl` (unmodified) |
| `patches-lossless-empty-box.jxl` | `testcases/patches_lossless/input.jxl`, modified: an empty (header-only) XMP box inserted before the `jxlc` box |
| `patches-lossless-trailing-unbounded-box.jxl` | `testcases/patches_lossless/input.jxl`, modified: an `Exif` box with size 0 (extends to end of file) appended after the `jxlc` box |

## License

```
Copyright (c) the JPEG XL Project Authors.
All rights reserved.

Redistribution and use in source and binary forms, with or without
modification, are permitted provided that the following conditions are met:

1. Redistributions of source code must retain the above copyright notice, this
   list of conditions and the following disclaimer.

2. Redistributions in binary form must reproduce the above copyright notice,
   this list of conditions and the following disclaimer in the documentation
   and/or other materials provided with the distribution.

3. Neither the name of the copyright holder nor the names of its
   contributors may be used to endorse or promote products derived from
   this software without specific prior written permission.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
```
