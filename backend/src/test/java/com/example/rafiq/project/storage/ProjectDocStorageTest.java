package com.example.rafiq.project.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

class ProjectDocStorageTest {

  @TempDir Path directory;

  @Test
  void usesR2ForNewUploadsWhileReadingExistingDiskFiles() throws Exception {
    var remote = mock(R2ProjectDocStorage.class);
    var storage = new ProjectDocStorage(directory.toString(), Optional.of(remote));
    var projectId = UUID.randomUUID();
    var file = new MockMultipartFile("file", "document.pdf", "application/pdf", new byte[] {1});

    String key = storage.save(projectId, file, "pdf");

    assertThat(key).startsWith("r2/" + projectId + "/").endsWith(".pdf");
    verify(remote).save(key, file);

    var resource = new ByteArrayResource(new byte[] {1});
    when(remote.download(key)).thenReturn(resource);
    assertThat(storage.download(key)).isSameAs(resource);
    storage.deleteQuietly(key);
    verify(remote).delete(key);

    var legacy = Files.write(directory.resolve("legacy.pdf"), new byte[] {2});
    assertThat(storage.download("legacy.pdf").getFile().toPath()).isEqualTo(legacy);
  }

  @Test
  void preventsDeletingRemoteMetadataWhenStorageIsNotConfigured() {
    var storage = new ProjectDocStorage(directory.toString());

    assertThatThrownBy(() -> storage.deleteAfterCommit("r2/project/document.pdf"))
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
  }
}
