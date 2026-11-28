package com.recipehub.image;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ImageTypeTest {
    @Test
    void detectsFormatsFromMagicBytes() {
        assertThat(ImageType.detect(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0})).contains(ImageType.JPEG);
        assertThat(ImageType.detect(new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A})).contains(ImageType.PNG);
        assertThat(ImageType.detect(new byte[]{'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'})).contains(ImageType.WEBP);
        assertThat(ImageType.detect("GIF89a".getBytes())).isEmpty();
        assertThat(ImageType.detect("<svg>".getBytes())).isEmpty();
        assertThat(ImageType.detect(new byte[0])).isEmpty();
    }
}
