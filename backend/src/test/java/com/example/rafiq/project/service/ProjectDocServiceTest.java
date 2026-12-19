package com.example.rafiq.project.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.project.dto.AttachProjectLinkRequest;
import com.example.rafiq.project.entity.ProjectDoc;
import com.example.rafiq.project.entity.ProjectMember;
import com.example.rafiq.project.enums.ProjectDocTag;
import com.example.rafiq.project.enums.ProjectDocType;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.event.ProjectEvents;
import com.example.rafiq.project.repository.ProjectDocRepository;
import com.example.rafiq.project.storage.ProjectDocStorage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ProjectDocServiceTest {
  private final UUID projectId = UUID.randomUUID();
  private final UUID docId = UUID.randomUUID();
  private final UUID uploader = UUID.randomUUID();
  private final UUID other = UUID.randomUUID();
  @TempDir Path directory;
  @Mock ProjectDocRepository documents;
  @Mock ProjectAccessService access;
  @Mock ApplicationUserRepository users;
  @Mock ProjectEvents events;
  private ProjectDocStorage storage;
  private ProjectDocService service;

  @BeforeEach
  void setUp() {
    storage = new ProjectDocStorage(directory.toString());
    service = new ProjectDocService(documents, access, storage, users, events, 16);
  }

  @AfterEach
  void cleanUp() {
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.clearSynchronization();
    }
  }

  @Test
  void uploadRejectsEmptyOversizedUnsupportedAndMismatchedFiles() {
    assertBadUpload(null);
    assertBadUpload(new MockMultipartFile("file", "a.pdf", null, new byte[0]));
    assertBadUpload(new MockMultipartFile("file", "a.pdf", null, new byte[17]));
    assertBadUpload(new MockMultipartFile("file", "a.txt", null, new byte[] {1}));
    assertBadUpload(new MockMultipartFile("file", "a.pdf", null, new byte[] {1, 2, 3}));
  }

  private void assertBadUpload(MockMultipartFile file) {
    assertThatThrownBy(() -> service.upload(projectId, uploader, null, null, file))
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    verifyNoInteractions(documents);
  }

  @Test
  void attachLinkSavesLinkForAcceptedMember() {
    when(documents.save(any(ProjectDoc.class))).thenAnswer(call -> call.getArgument(0));
    var result =
        service.attachLink(
            projectId,
            uploader,
            new AttachProjectLinkRequest(
                "  Design  ", " https://example.com/design ", ProjectDocTag.DESIGN));
    assertThat(result.title()).isEqualTo("Design");
    assertThat(result.docType()).isEqualTo(ProjectDocType.LINK);
    assertThat(result.externalUrl()).isEqualTo("https://example.com/design");
    assertThat(result.tag()).isEqualTo(ProjectDocTag.DESIGN);
    assertThat(result.uploadedBy()).isEqualTo(uploader);
    assertThat(result.canDelete()).isTrue();
    verify(access).requireMember(projectId, uploader);
  }

  @ParameterizedTest
  @ValueSource(strings = {"http://example.com", "https://example.com/docs?view=1#notes"})
  void attachLinkAcceptsHttpAndHttpsUrls(String url) {
    when(documents.save(any(ProjectDoc.class))).thenAnswer(call -> call.getArgument(0));
    var result =
        service.attachLink(
            projectId, uploader, new AttachProjectLinkRequest("Reference", url, null));
    assertThat(result.externalUrl()).isEqualTo(url);
    assertThat(result.docType()).isEqualTo(ProjectDocType.LINK);
    assertThat(result.tag()).isEqualTo(ProjectDocTag.OTHER);
  }

  @ParameterizedTest
  @ValueSource(strings = {"ftp://example.com", "mailto:hello@example.com", "file:///document.pdf"})
  void attachLinkRejectsUnsupportedUrlSchemes(String url) {
    assertThatThrownBy(
            () ->
                service.attachLink(
                    projectId, uploader, new AttachProjectLinkRequest("Reference", url, null)))
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    verifyNoInteractions(documents);
  }

  @Test
  void attachLinkRejectsInvalidUrlsAndTitles() {
    for (String url :
        new String[] {
          null, "", "example.com", "ftp://example.com", "https:///path", "https://bad host"
        }) {
      assertThatThrownBy(
              () ->
                  service.attachLink(
                      projectId, uploader, new AttachProjectLinkRequest("Title", url, null)))
          .isInstanceOfSatisfying(
              ResponseStatusException.class,
              ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    }
    assertThatThrownBy(
            () ->
                service.attachLink(
                    projectId,
                    uploader,
                    new AttachProjectLinkRequest(" ", "https://example.com", null)))
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    verifyNoInteractions(documents);
  }

  @Test
  void attachLinkRejectsNonMembers() {
    doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN))
        .when(access)
        .requireMember(projectId, other);
    assertThatThrownBy(
            () ->
                service.attachLink(
                    projectId,
                    other,
                    new AttachProjectLinkRequest("Title", "http://example.com", null)))
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
    verifyNoInteractions(documents);
  }

  @Test
  void downloadReturnsStoredFileAndRejectsMissingFiles() throws Exception {
    ProjectDoc doc = document();
    when(documents.findByIdAndProjectId(docId, projectId)).thenReturn(Optional.of(doc));
    assertThatThrownBy(() -> service.download(projectId, docId, other))
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    Files.write(directory.resolve("file.pdf"), new byte[] {1});
    assertThat(service.download(projectId, docId, other).resource().getFile().toPath())
        .isEqualTo(directory.resolve("file.pdf"));
  }

  @Test
  void uploaderCanDeleteAndFileIsRemovedAfterCommit() throws Exception {
    ProjectDoc doc = document();
    when(documents.findByIdAndProjectId(docId, projectId)).thenReturn(Optional.of(doc));
    Path file = Files.write(directory.resolve("file.pdf"), new byte[] {1});
    TransactionSynchronizationManager.initSynchronization();
    service.delete(projectId, docId, uploader);
    verify(documents).delete(doc);
    assertThat(file).exists();
    TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCommit());
    assertThat(file).doesNotExist();
  }

  @Test
  void ownerCanDeleteAnotherMembersDocument() {
    ProjectDoc doc = document();
    doc.setFilePath(null);
    when(documents.findByIdAndProjectId(docId, projectId)).thenReturn(Optional.of(doc));
    when(access.requireOwner(projectId, other)).thenReturn(member(ProjectMemberRole.OWNER));
    service.delete(projectId, docId, other);
    verify(documents).delete(doc);
  }

  @Test
  void regularMemberCannotDeleteAnotherMembersDocument() {
    when(documents.findByIdAndProjectId(docId, projectId)).thenReturn(Optional.of(document()));
    doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN))
        .when(access)
        .requireOwner(projectId, other);
    assertThatThrownBy(() -> service.delete(projectId, docId, other))
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
    verify(documents, never()).delete(any());
  }

  private ProjectDoc document() {
    ProjectDoc doc = new ProjectDoc();
    doc.setId(docId);
    doc.setProjectId(projectId);
    doc.setUploadedBy(uploader);
    doc.setFilePath("file.pdf");
    doc.setOriginalFileName("file.pdf");
    return doc;
  }

  private ProjectMember member(ProjectMemberRole role) {
    ProjectMember member = new ProjectMember();
    member.setRole(role);
    return member;
  }
}
