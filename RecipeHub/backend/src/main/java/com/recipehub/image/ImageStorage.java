package com.recipehub.image;

import org.springframework.core.io.Resource;

import java.io.InputStream;
import java.util.Optional;

/**
 * Storage abstraction for uploaded images. {@link LocalImageStorage} writes to a directory (a Docker
 * volume in Compose). A cloud implementation (S3, GCS, Azure Blob) can implement this interface and be
 * selected with a Spring profile without changing callers.
 */
public interface ImageStorage {
    /** Stores the bytes under a server-generated name and returns that name. */
    String store(InputStream data, ImageType type);

    Optional<Resource> load(String filename);

    void delete(String filename);
}
