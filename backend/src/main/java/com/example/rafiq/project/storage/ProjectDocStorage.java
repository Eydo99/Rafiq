package com.example.rafiq.project.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** Stores document contents on the backend's local disk. */
@Component
public class ProjectDocStorage {
  private static final Logger logger = LoggerFactory.getLogger(ProjectDocStorage.class);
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
    } catch (IOException ex) {
      logger.warn("Could not remove stored project document {}", relativePath, ex);
    }
  }

  public void deleteAfterCommit(String relativePath) {
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            deleteQuietly(relativePath);
          }
        });
  }
}
