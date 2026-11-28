package com.recipehub.image;

import com.recipehub.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

@Component
public class LocalImageStorage implements ImageStorage {
    private static final Logger log = LoggerFactory.getLogger(LocalImageStorage.class);
    /** Only names we generated ourselves are ever accepted: UUID + known extension. */
    public static final Pattern SAFE_NAME = Pattern.compile("^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}\\.(jpg|png|webp)$");

    private final Path root;

    public LocalImageStorage(AppProperties props) {
        this.root = Path.of(props.uploads().dir()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create upload directory " + root + " (check APP_UPLOAD_DIR)", e);
        }
        log.info("Storing uploaded images in {}", root);
    }

    @Override
    public String store(InputStream data, ImageType type) {
        String name = UUID.randomUUID() + "." + type.extension();
        Path target = resolve(name).orElseThrow();
        Path tmp = root.resolve(name + ".part");
        try {
            Files.copy(data, tmp, StandardCopyOption.REPLACE_EXISTING);
            Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            try { Files.deleteIfExists(tmp); } catch (IOException ignored) { }
            throw new UncheckedIOException("Failed to store image", e);
        }
        return name;
    }

    @Override
    public Optional<Resource> load(String filename) {
        return resolve(filename).filter(Files::isRegularFile).map(PathResource::new);
    }

    @Override
    public void delete(String filename) {
        resolve(filename).ifPresent(p -> {
            try { Files.deleteIfExists(p); } catch (IOException e) { log.warn("Could not delete {}", filename); }
        });
    }

    /** Rejects anything that is not a generated name, then double-checks the path stays inside root. */
    Optional<Path> resolve(String filename) {
        if (filename == null || !SAFE_NAME.matcher(filename).matches()) return Optional.empty();
        Path p = root.resolve(filename).normalize();
        return p.startsWith(root) ? Optional.of(p) : Optional.empty();
    }
}
