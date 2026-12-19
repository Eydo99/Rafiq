package com.example.rafiq.project.service;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.project.dto.AttachProjectLinkRequest;
import com.example.rafiq.project.dto.ProjectDocResponse;
import com.example.rafiq.project.entity.ProjectDoc;
import com.example.rafiq.project.enums.ProjectDocTag;
import com.example.rafiq.project.enums.ProjectDocType;
import com.example.rafiq.project.enums.ProjectMemberRole;
import com.example.rafiq.project.event.ProjectEvents;
import com.example.rafiq.project.repository.ProjectDocRepository;
import com.example.rafiq.project.storage.ProjectDocStorage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProjectDocService {
  private final ProjectDocRepository documents;
  private final ProjectAccessService access;
  private final ProjectDocStorage storage;
  private final ApplicationUserRepository users;
  private final ProjectEvents events;
  private final long maxFileSize;

  public ProjectDocService(
      ProjectDocRepository documents,
      ProjectAccessService access,
      ProjectDocStorage storage,
      ApplicationUserRepository users,
      ProjectEvents events,
      @Value("${rafiq.project.docs.max-file-size-bytes:10485760}") long maxFileSize) {
    this.documents = documents;
    this.access = access;
    this.storage = storage;
    this.users = users;
    this.events = events;
    this.maxFileSize = maxFileSize;
  }

  @Transactional(readOnly = true)
  public List<ProjectDocResponse> list(UUID projectId, UUID userId, ProjectDocTag tag) {
    var member = access.requireMember(projectId, userId);
    List<ProjectDoc> docs =
        tag == null
            ? documents.findByProjectId(projectId)
            : documents.findByProjectIdAndTag(projectId, tag);
    List<UUID> uploaderIds =
        docs.stream().map(ProjectDoc::getUploadedBy).filter(id -> id != null).distinct().toList();
    Map<UUID, ApplicationUserEntity> uploaders =
        users.findAllById(uploaderIds).stream()
            .collect(Collectors.toMap(ApplicationUserEntity::getId, Function.identity()));
    return docs.stream()
        .map(
            doc ->
                response(
                    doc,
                    uploaders.get(doc.getUploadedBy()),
                    userId.equals(doc.getUploadedBy())
                        || member.getRole() == ProjectMemberRole.OWNER))
        .toList();
  }

  @Transactional
  public ProjectDocResponse upload(
      UUID projectId, UUID userId, String title, ProjectDocTag tag, MultipartFile file) {
    access.requireMember(projectId, userId);
    if (file == null || file.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File is empty");
    }
    if (file.getSize() > maxFileSize) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File exceeds the size limit");
    }
    String name = file.getOriginalFilename();
    if (name == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File name is required");
    }
    name = name.replace('\\', '/');
    name = name.substring(name.lastIndexOf('/') + 1);
    if (name.length() > 255) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File name is too long");
    }
    int dot = name.lastIndexOf('.');
    String extension = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    ProjectDocType type =
        switch (extension) {
          case "pdf" -> ProjectDocType.PDF;
          case "docx" -> ProjectDocType.DOCX;
          case "png", "jpg", "jpeg" -> ProjectDocType.IMAGE;
          default ->
              throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported file type");
        };
    if (!matchesFormat(file, extension)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "File contents do not match the file type");
    }
    String resolvedTitle = title == null || title.isBlank() ? name : title.trim();
    if (resolvedTitle.isBlank() || resolvedTitle.length() > 255) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid document title");
    }

    String path = storage.save(projectId, file, extension);
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCompletion(int status) {
            if (status != STATUS_COMMITTED) storage.deleteQuietly(path);
          }
        });
    ProjectDoc doc = new ProjectDoc();
    doc.setProjectId(projectId);
    doc.setTitle(resolvedTitle);
    doc.setDocType(type);
    doc.setTag(tag == null ? ProjectDocTag.OTHER : tag);
    doc.setFilePath(path);
    doc.setOriginalFileName(name);
    doc.setContentType(contentType(extension));
    doc.setFileSizeBytes(file.getSize());
    doc.setUploadedBy(userId);
    ProjectDoc saved = documents.save(doc);
    events.projectChanged(projectId);
    return response(saved, users.findById(userId).orElse(null), true);
  }

  @Transactional
  public ProjectDocResponse attachLink(UUID projectId, UUID userId, AttachProjectLinkRequest request) {
    access.requireMember(projectId, userId);
    if (request == null || request.title() == null || request.title().isBlank()
        || request.title().trim().length() > 255) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid document title");
    }
    String url = request.url() == null ? "" : request.url().trim();
    try {
      URI uri = new URI(url);
      String scheme = uri.getScheme();
      if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
          || uri.getHost() == null || uri.getPort() > 65535) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid HTTP or HTTPS URL is required");
      }
    } catch (URISyntaxException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid HTTP or HTTPS URL is required", ex);
    }

    ProjectDoc doc = new ProjectDoc();
    doc.setProjectId(projectId);
    doc.setTitle(request.title().trim());
    doc.setDocType(ProjectDocType.LINK);
    doc.setTag(request.tag() == null ? ProjectDocTag.OTHER : request.tag());
    doc.setExternalUrl(url);
    doc.setUploadedBy(userId);
    ProjectDoc saved = documents.save(doc);
    events.projectChanged(projectId);
    return response(saved, users.findById(userId).orElse(null), true);
  }

  @Transactional
  public void delete(UUID projectId, UUID docId, UUID userId) {
      access.requireMember(projectId, userId);
    ProjectDoc doc =
        documents
            .findByIdAndProjectId(docId, projectId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
    if (!userId.equals(doc.getUploadedBy())) {
      access.requireOwner(projectId, userId);
    }
    String path = doc.getFilePath();
    documents.delete(doc);
    events.projectChanged(projectId);
    if (path != null && !path.isBlank()) {
      storage.deleteAfterCommit(path);
    }
  }

  @Transactional(readOnly = true)
  public Download download(UUID projectId, UUID docId, UUID userId) {
    access.requireMember(projectId, userId);
    ProjectDoc doc =
        documents
            .findByIdAndProjectId(docId, projectId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
    if (doc.getFilePath() == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document has no file");
    }
    Path path = storage.resolve(doc.getFilePath());
    if (!Files.isRegularFile(path)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found on disk");
    }
    return new Download(path, doc.getOriginalFileName(), doc.getContentType());
  }

  public record Download(Path path, String fileName, String contentType) {}

  private boolean matchesFormat(MultipartFile file, String extension) {
    try (InputStream input = file.getInputStream()) {
      String header = HexFormat.of().formatHex(input.readNBytes(8));
      return switch (extension) {
        case "pdf" -> header.startsWith("255044462d");
        case "docx" -> header.startsWith("504b0304");
        case "png" -> header.startsWith("89504e470d0a1a0a");
        case "jpg", "jpeg" -> header.startsWith("ffd8ff");
        default -> false;
      };
    } catch (IOException ex) {
      throw new ResponseStatusException(
          HttpStatus.INTERNAL_SERVER_ERROR, "Could not read the file", ex);
    }
  }

  private String contentType(String extension) {
    return switch (extension) {
      case "pdf" -> "application/pdf";
      case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
      case "png" -> "image/png";
      case "jpg", "jpeg" -> "image/jpeg";
      default -> "application/octet-stream";
    };
  }

  private ProjectDocResponse response(
      ProjectDoc doc, ApplicationUserEntity uploader, boolean canDelete) {
    return new ProjectDocResponse(
        doc.getId(),
        doc.getTitle(),
        doc.getDocType(),
        doc.getTag(),
        doc.getOriginalFileName(),
        doc.getContentType(),
        doc.getFileSizeBytes(),
        doc.getUploadedBy(),
        uploader == null ? null : uploader.getUsername(),
        doc.getExternalUrl(),
        doc.getCreatedAt(),
        canDelete);
  }
}
