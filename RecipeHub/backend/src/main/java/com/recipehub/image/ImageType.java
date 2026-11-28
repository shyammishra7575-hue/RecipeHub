package com.recipehub.image;

import java.util.Arrays;
import java.util.Optional;

/** The only image formats accepted for upload. SVG is deliberately excluded (it can carry scripts). */
public enum ImageType {
    JPEG("image/jpeg", "jpg"),
    PNG("image/png", "png"),
    WEBP("image/webp", "webp");

    private final String mimeType;
    private final String extension;

    ImageType(String mimeType, String extension) {
        this.mimeType = mimeType;
        this.extension = extension;
    }

    public String mimeType() { return mimeType; }

    public String extension() { return extension; }

    public static Optional<ImageType> fromExtension(String ext) {
        return Arrays.stream(values()).filter(t -> t.extension.equalsIgnoreCase(ext)).findFirst();
    }

    /** Detects the real format from the file signature ("magic bytes"), ignoring the client's claim. */
    public static Optional<ImageType> detect(byte[] h) {
        if (h.length >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF) {
            return Optional.of(JPEG);
        }
        if (h.length >= 8 && (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G'
                && h[4] == 0x0D && h[5] == 0x0A && h[6] == 0x1A && h[7] == 0x0A) {
            return Optional.of(PNG);
        }
        if (h.length >= 12 && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P') {
            return Optional.of(WEBP);
        }
        return Optional.empty();
    }
}
