package com.example.rafiq.resources.controller;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.resources.service.ResourceFileService;
import java.time.Duration;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/resources")
public class ResourceFileController {
  private final ResourceFileService files;

  public ResourceFileController(ResourceFileService files) {
    this.files = files;
  }

  /** Streams the resource's PDF (range requests supported) to an enrolled student. */
  @GetMapping("/{resourceId}/file")
  public ResponseEntity<Resource> file(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID resourceId) {
    if (account == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    var file = files.open(account.getUserId(), resourceId);
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.inline().filename("document.pdf").build().toString())
        .header("X-Content-Type-Options", "nosniff")
        .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePrivate())
        .body(new FileSystemResource(file.path()));
  }
}
