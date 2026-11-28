package com.recipehub.image;

import com.recipehub.common.ApiException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;

@RestController
@RequestMapping("/api/v1/images")
@Tag(name = "Images")
public class ImageController {
    private final ImageStorage storage;
    private final ImageValidator validator;

    public ImageController(ImageStorage storage, ImageValidator validator) {
        this.storage = storage;
        this.validator = validator;
    }

    public record UploadResponse(String url, String filename, String contentType, long size) {}

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload a recipe or avatar image (JPEG, PNG or WebP; signed-in users only)")
    public ResponseEntity<UploadResponse> upload(@RequestParam("file") MultipartFile file) {
        ImageType type = validator.validate(file);
        try {
            String name = storage.store(file.getInputStream(), type);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(new UploadResponse("/api/v1/images/" + name, name, type.mimeType(), file.getSize()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @GetMapping("/{filename}")
    @Operation(summary = "Serve an uploaded image")
    public ResponseEntity<Resource> get(@PathVariable String filename) {
        Resource res = storage.load(filename).orElseThrow(() -> ApiException.notFound("Image"));
        String ext = filename.substring(filename.lastIndexOf('.') + 1);
        MediaType type = MediaType.parseMediaType(ImageType.fromExtension(ext).orElseThrow().mimeType());
        return ResponseEntity.ok()
                .contentType(type)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic().immutable())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; sandbox")
                .body(res);
    }
}
