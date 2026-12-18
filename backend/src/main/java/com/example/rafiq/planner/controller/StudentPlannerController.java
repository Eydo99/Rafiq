package com.example.rafiq.planner.controller;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.planner.api.PlannerDtos.DeadlinesBoardDto;
import com.example.rafiq.planner.api.PlannerDtos.Items;
import com.example.rafiq.planner.api.PlannerDtos.NoteBundleDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerCalendarResponseDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerNoteDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerSettingsDto;
import com.example.rafiq.planner.api.PlannerDtos.SavePlannerNoteRequest;
import com.example.rafiq.planner.api.PlannerDtos.SavePlannerSettingsRequest;
import com.example.rafiq.planner.service.StudentPlannerService;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/planner")
public class StudentPlannerController {
  private final StudentPlannerService service;

  public StudentPlannerController(StudentPlannerService service) {
    this.service = service;
  }

  @GetMapping("/calendar")
  public ResponseEntity<PlannerCalendarResponseDto> calendar(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to,
      @RequestParam(required = false) String types,
      @RequestParam(required = false) UUID courseId) {
    return privateResponse(
        service.calendar(
            requireAccount(account),
            parseDateTime(from, "from"),
            parseDateTime(to, "to"),
            types,
            courseId));
  }

  @GetMapping("/deadlines")
  public ResponseEntity<DeadlinesBoardDto> deadlines(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) UUID courseId) {
    return privateResponse(service.deadlines(requireAccount(account), courseId));
  }

  // --- Rich-Text & Checklist Notes ---

  @GetMapping("/notes/bundle")
  public ResponseEntity<NoteBundleDto> noteBundle(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam String targetType,
      @RequestParam UUID targetId,
      @RequestParam(required = false) String date,
      @RequestParam(required = false) UUID courseId) {
    return privateResponse(
        service.noteBundle(
            requireAccount(account),
            targetType,
            targetId,
            parseLocalDate(date, "date"),
            courseId));
  }

  @GetMapping("/notes")
  public ResponseEntity<Items<PlannerNoteDto>> searchNotes(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) UUID courseId,
      @RequestParam(required = false) String q) {
    return privateResponse(service.searchNotes(requireAccount(account), courseId, q));
  }

  @PostMapping("/notes")
  public ResponseEntity<PlannerNoteDto> createNote(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestBody SavePlannerNoteRequest request) {
    return created(service.createNote(requireAccount(account), request));
  }

  @PatchMapping("/notes/{noteId}")
  public ResponseEntity<PlannerNoteDto> updateNote(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID noteId,
      @RequestBody SavePlannerNoteRequest request) {
    return privateResponse(service.updateNote(requireAccount(account), noteId, request));
  }

  @DeleteMapping("/notes/{noteId}")
  public ResponseEntity<Void> deleteNote(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID noteId) {
    service.deleteNote(requireAccount(account), noteId);
    return noContent();
  }

  @GetMapping("/settings")
  public ResponseEntity<PlannerSettingsDto> settings(
      @AuthenticationPrincipal AuthenticatedAccount account) {
    return privateResponse(service.getSettings(requireAccount(account)));
  }

  @PutMapping("/settings")
  public ResponseEntity<PlannerSettingsDto> updateSettings(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestBody SavePlannerSettingsRequest request) {
    return privateResponse(service.updateSettings(requireAccount(account), request));
  }

  private static AuthenticatedAccount requireAccount(AuthenticatedAccount account) {
    if (account == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
    }
    return account;
  }

  private static OffsetDateTime parseDateTime(String raw, String field) {
    if (raw == null || raw.isBlank()) return null;
    try {
      return OffsetDateTime.parse(raw.strip());
    } catch (DateTimeParseException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid " + field + " timestamp");
    }
  }

  private static LocalDate parseLocalDate(String raw, String field) {
    if (raw == null || raw.isBlank()) return null;
    try {
      return LocalDate.parse(raw.strip());
    } catch (DateTimeParseException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid " + field + " date");
    }
  }

  private static <T> ResponseEntity<T> privateResponse(T body) {
    return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate()).body(body);
  }

  private static <T> ResponseEntity<T> created(T body) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .cacheControl(CacheControl.noStore().cachePrivate())
        .body(body);
  }

  private static ResponseEntity<Void> noContent() {
    return ResponseEntity.noContent()
        .cacheControl(CacheControl.noStore().cachePrivate())
        .build();
  }
}
