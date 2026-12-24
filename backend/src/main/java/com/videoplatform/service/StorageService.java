package com.videoplatform.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** All file access goes through here so nothing can leave the media folder. */
@Service
public class StorageService {

    private static final Logger log = LoggerFactory.getLogger(StorageService.class);

    private final Path root;

    StorageService(@Value("${app.storage.root}") String root) {
        this.root = Path.of(root).toAbsolutePath().normalize();
    }

    public Path resolve(String relativePath) {
        Path path = root.resolve(relativePath).normalize();
        if (!path.startsWith(root) || path.equals(root)) {
            throw new IllegalArgumentException("Path is outside the media folder");
        }
        return path;
    }

    /** Resolves a path for writing and creates its parent folder. */
    public Path prepare(String relativePath) throws IOException {
        Path path = resolve(relativePath);
        Files.createDirectories(path.getParent());
        return path;
    }

    public long usableSpace() throws IOException {
        Files.createDirectories(root);
        return Files.getFileStore(root).getUsableSpace();
    }

    /** Deletes a file or folder; problems are logged so they can be cleaned up later. */
    public void delete(String relativePath) {
        if (relativePath == null) {
            return;
        }
        Path target = resolve(relativePath);
        if (!Files.exists(target)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(target)) {
            for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(p);
            }
        } catch (IOException e) {
            log.warn("Could not delete media {}", relativePath, e);
        }
    }
}
