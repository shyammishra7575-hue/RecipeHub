package com.recipehub.image;

import com.recipehub.common.ApiException;
import com.recipehub.config.AppProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.Set;

/**
 * Validates uploads: non-empty, within the configured size, an allowed declared MIME type,
 * a matching file signature, and no executable/script extension in the original name.
 */
@Component
public class ImageValidator {
    private static final Set<String> BLOCKED_EXTENSIONS = Set.of("exe", "sh", "bat", "cmd", "js", "jar", "php",
            "html", "htm", "svg", "msi", "ps1", "py", "dll", "com", "scr", "vbs");

    private final long maxBytes;

    public ImageValidator(AppProperties props) {
        this.maxBytes = props.uploads().maxBytes();
    }

    public ImageType validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Choose an image file to upload");
        }
        if (file.getSize() > maxBytes) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE,
                    "Image is too large. Maximum size is " + (maxBytes / (1024 * 1024)) + " MB");
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        for (String part : original.split("\\.")) {
            if (BLOCKED_EXTENSIONS.contains(part)) {
                throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "This file type is not allowed");
            }
        }
        String declared = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        byte[] header = new byte[16];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.readNBytes(header, 0, header.length);
        } catch (IOException e) {
            throw ApiException.badRequest("Could not read the uploaded file");
        }
        byte[] h = read == header.length ? header : java.util.Arrays.copyOf(header, read);
        ImageType detected = ImageType.detect(h).orElseThrow(() -> new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "Only JPEG, PNG and WebP images are allowed"));
        if (!declared.equals(detected.mimeType()) && !(detected == ImageType.JPEG && declared.equals("image/jpg"))) {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "The file content does not match its declared type");
        }
        return detected;
    }
}
