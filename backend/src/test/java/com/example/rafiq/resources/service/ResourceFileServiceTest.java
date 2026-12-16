package com.example.rafiq.resources.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.rafiq.resources.persistence.ResourceFileStore;
import com.example.rafiq.resources.persistence.ResourceFileStore.CachedFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.server.ResponseStatusException;

class ResourceFileServiceTest {
  private static final String URL = "https://drive.google.com/file/d/1AbCdEfGhIjKlMnOp/view";

  @TempDir Path dir;

  private final ResourceFileStore store = mock(ResourceFileStore.class);
  private final PdfFetcher fetcher = mock(PdfFetcher.class);
  private final UUID resource = UUID.randomUUID();
  private final AtomicReference<CachedFile> saved = new AtomicReference<>();
  private final AtomicReference<String> link = new AtomicReference<>(URL);
  private ResourceFileService service;

  @BeforeEach
  void setUp() throws Exception {
    when(store.sourceUrlForStudent(any(), eq(resource)))
        .thenAnswer(i -> Optional.ofNullable(link.get()));
    when(store.findCache(resource)).thenAnswer(i -> Optional.ofNullable(saved.get()));
    doAnswer(
            i -> {
              saved.set(new CachedFile(i.getArgument(1), i.getArgument(2), i.getArgument(3)));
              return null;
            })
        .when(store)
        .saveCache(eq(resource), anyString(), anyString(), anyLong());
    when(fetcher.fetchTo(any(), any()))
        .thenAnswer(
            i -> {
              Files.writeString(i.<Path>getArgument(1), "%PDF-1.4 test");
              return 13L;
            });
    service = new ResourceFileService(store, fetcher, dir.toString());
  }

  @Test
  void downloadsOnceAndReusesTheFileForEveryStudent() throws Exception {
    var first = service.open(UUID.randomUUID(), resource);
    var second = service.open(UUID.randomUUID(), resource);

    assertThat(first.path()).isEqualTo(second.path());
    assertThat(Files.readString(first.path())).startsWith("%PDF-");
    verify(fetcher, times(1)).fetchTo(any(), any());
  }

  @Test
  void downloadsAgainWhenTheLinkChanges() throws Exception {
    service.open(UUID.randomUUID(), resource);
    link.set("https://drive.google.com/file/d/2ZyXwVuTsRqPoNmL/view");
    service.open(UUID.randomUUID(), resource);

    verify(fetcher, times(2)).fetchTo(any(), any());
  }

  @Test
  void downloadsAgainWhenTheFileIsGoneFromDisk() throws Exception {
    var first = service.open(UUID.randomUUID(), resource);
    Files.delete(first.path());
    service.open(UUID.randomUUID(), resource);

    verify(fetcher, times(2)).fetchTo(any(), any());
  }

  @Test
  void hidesResourcesTheStudentCannotAccess() {
    link.set(null);

    assertThatThrownBy(() -> service.open(UUID.randomUUID(), resource))
        .isInstanceOf(ResponseStatusException.class);
    verifyNoInteractions(fetcher);
  }

  @Test
  void refusesNonGoogleLinks() {
    link.set("https://example.com/week1.pdf");

    assertThatThrownBy(() -> service.open(UUID.randomUUID(), resource))
        .isInstanceOf(ResponseStatusException.class);
    verifyNoInteractions(fetcher);
  }
}
