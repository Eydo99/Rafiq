package com.example.rafiq.project.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** Stores document contents on the backend's local disk. */
@Component
public class ProjectDocStorage {
  private final Path directory;

  public ProjectDocStorage(
      @Value("${rafiq.project.docs.directory:./data/project-docs}") String directory) {
    this.directory = Path.of(directory).toAbsolutePath().normalize();
  }

  public String save(UUID projectId, MultipartFile file, String extension) {
    String relativePath = projectId + "/" + UUID.randomUUID() + "." + extension;
    Path target = resolve(relativePath);
    try {
      Files.createDirectories(target.getParent());
      try (InputStream input = file.getInputStream()) {
        Files.copy(input, target);
      }
      return relativePath;
    } catch (IOException ex) {
      deleteQuietly(relativePath);
      throw new ResponseStatusException(
          HttpStatus.INTERNAL_SERVER_ERROR, "Could not save the document", ex);
    }
  }

  public Path resolve(String relativePath) {
    Path path = directory.resolve(relativePath).normalize();
    if (!path.startsWith(directory)) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Invalid document path");
    }
    return path;
  }

  public void deleteQuietly(String relativePath) {
    try {
      Files.deleteIfExists(resolve(relativePath));
    } catch (IOException ignored) {
      // Best effort cleanup if saving the database record fails
    }
  }
}
