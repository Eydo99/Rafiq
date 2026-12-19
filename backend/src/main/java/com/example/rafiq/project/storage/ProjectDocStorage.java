package com.example.rafiq.project.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.exception.SdkException;

@Component
public class ProjectDocStorage {
  private static final Logger logger = LoggerFactory.getLogger(ProjectDocStorage.class);
  private static final String R2_PREFIX = "r2/";
  private final Path directory;
  private final Optional<R2ProjectDocStorage> r2;

  public ProjectDocStorage(String directory) {
    this(directory, Optional.empty());
  }

  @Autowired
  ProjectDocStorage(
      @Value("${rafiq.project.docs.directory:./data/project-docs}") String directory,
      Optional<R2ProjectDocStorage> r2) {
    this.directory = Path.of(directory).toAbsolutePath().normalize();
    this.r2 = r2;
  }

  public String save(UUID projectId, MultipartFile file, String extension) {
    String relativePath = projectId + "/" + UUID.randomUUID() + "." + extension;
    if (r2.isPresent()) {
      String key = R2_PREFIX + relativePath;
      try {
        r2.get().save(key, file);
        return key;
      } catch (SdkException | UncheckedIOException exception) {
        deleteQuietly(key);
        throw new ResponseStatusException(
            HttpStatus.BAD_GATEWAY, "Could not save the document to storage", exception);
      }
    }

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

  public Resource download(String path) {
    if (path.startsWith(R2_PREFIX)) {
      return requireR2().download(path);
    }
    Path file = resolve(path);
    if (!Files.isRegularFile(file)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found on disk");
    }
    return new FileSystemResource(file);
  }

  private Path resolve(String relativePath) {
    Path path = directory.resolve(relativePath).normalize();
    if (!path.startsWith(directory)) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Invalid document path");
    }
    return path;
  }

  public void deleteQuietly(String relativePath) {
    try {
      if (relativePath.startsWith(R2_PREFIX)) {
        if (r2.isEmpty()) {
          logger.warn("Could not remove project document {} without remote storage", relativePath);
          return;
        }
        r2.get().delete(relativePath);
        return;
      }
      Files.deleteIfExists(resolve(relativePath));
    } catch (IOException | SdkException ex) {
      logger.warn("Could not remove stored project document {}", relativePath, ex);
    }
  }

  public void deleteAfterCommit(String relativePath) {
    if (relativePath.startsWith(R2_PREFIX)) {
      requireR2();
    }
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            deleteQuietly(relativePath);
          }
        });
  }

  private R2ProjectDocStorage requireR2() {
    return r2.orElseThrow(
        () ->
            new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE, "Remote document storage is unavailable"));
  }
}
