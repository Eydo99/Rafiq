package com.example.rafiq.resources.service;

import com.example.rafiq.resources.persistence.ResourceFileStore;
import com.example.rafiq.resources.persistence.ResourceFileStore.CachedFile;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Serves a resource's PDF. The file is downloaded from Google once per resource (shared by every
 * student) and then reused until the resource's link changes or the file disappears from disk.
 */
@Service
public class ResourceFileService {
  public record StoredFile(Path path, long size) {}

  private final ResourceFileStore store;
  private final PdfFetcher fetcher;
  private final Path directory;
  private final ConcurrentHashMap<UUID, Object> locks = new ConcurrentHashMap<>();

  public ResourceFileService(
      ResourceFileStore store,
      PdfFetcher fetcher,
      @Value("${rafiq.resources.file-cache.directory:./data/resource-files}") String directory) {
    this.store = store;
    this.fetcher = fetcher;
    this.directory = Path.of(directory).toAbsolutePath().normalize();
  }

  // Deliberately not @Transactional: do not hold a DB connection during the download.
  public StoredFile open(UUID student, UUID resourceId) {
    String source =
        store
            .sourceUrlForStudent(student, resourceId)
            .filter(url -> !url.isBlank())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    URI download =
        GoogleDriveUrls.toDownloadUri(source)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY, "Not a supported Google link"));

    Optional<StoredFile> hit = cached(resourceId, source);
    if (hit.isPresent()) return hit.get();

    synchronized (locks.computeIfAbsent(resourceId, id -> new Object())) {
      hit = cached(resourceId, source); // another request may have just finished
      if (hit.isPresent()) return hit.get();
      return download(resourceId, source, download);
    }
  }

  /** Removes a cached PDF from disk and database so it is fetched fresh on next open. */
  public boolean evictCache(UUID resourceId) {
    synchronized (locks.computeIfAbsent(resourceId, id -> new Object())) {
      Optional<CachedFile> entry = store.findCache(resourceId);
      entry.ifPresent(
          cachedFile -> {
            try {
              Files.deleteIfExists(resolve(cachedFile));
            } catch (IOException ignored) {
              // Best effort disk cleanup; DB entry is still removed below.
            }
          });
      boolean deleted = store.deleteCache(resourceId);
      return deleted || entry.isPresent();
    }
  }

  private Optional<StoredFile> cached(UUID resourceId, String source) {
    return store
        .findCache(resourceId)
        .filter(c -> c.sourceUrl().equals(source))
        .map(c -> new StoredFile(resolve(c), c.sizeBytes()))
        .filter(f -> Files.isRegularFile(f.path()));
  }

  private StoredFile download(UUID resourceId, String source, URI downloadUri) {
    Path temp = null;
    try {
      Files.createDirectories(directory);
      temp = Files.createTempFile(directory, resourceId + "-", ".part");
      long size = fetcher.fetchTo(downloadUri, temp);
      String name = resourceId + ".pdf";
      Path target = directory.resolve(name);
      Files.move(
          temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      store.saveCache(resourceId, source, name, size);
      return new StoredFile(target, size);
    } catch (PdfFetcher.PdfFetchException e) {
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, e.getMessage());
    } catch (IOException e) {
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not fetch the file");
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
    } finally {
      if (temp != null) {
        try {
          Files.deleteIfExists(temp);
        } catch (IOException ignored) {
          // best effort
        }
      }
    }
  }

  private Path resolve(CachedFile file) {
    Path path = directory.resolve(file.storedName()).normalize();
    if (!path.startsWith(directory)) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR);
    }
    return path;
  }
}
