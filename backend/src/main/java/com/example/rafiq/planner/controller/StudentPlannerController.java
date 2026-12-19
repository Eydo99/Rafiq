package com.example.rafiq.planner.controller;

import com.example.rafiq.auth.service.account.AuthenticatedAccount;
import com.example.rafiq.planner.api.PlannerDtos.AcceptSuggestionsRequest;
import com.example.rafiq.planner.api.PlannerDtos.AttendanceOverrideDto;
import com.example.rafiq.planner.api.PlannerDtos.CollisionAckRequest;
import com.example.rafiq.planner.api.PlannerDtos.DeadlinesBoardDto;
import com.example.rafiq.planner.api.PlannerDtos.FreeSlotDto;
import com.example.rafiq.planner.api.PlannerDtos.Items;
import com.example.rafiq.planner.api.PlannerDtos.NoteBundleDto;
import com.example.rafiq.planner.api.PlannerDtos.PersonalEventDto;
import com.example.rafiq.planner.api.PlannerDtos.PersonalEventExceptionDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerCalendarResponseDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerNoteDto;
import com.example.rafiq.planner.api.PlannerDtos.PlannerSettingsDto;
import com.example.rafiq.planner.api.PlannerDtos.SaveAttendanceOverrideRequest;
import com.example.rafiq.planner.api.PlannerDtos.SavePersonalEventExceptionRequest;
import com.example.rafiq.planner.api.PlannerDtos.SavePersonalEventRequest;
import com.example.rafiq.planner.api.PlannerDtos.SavePlannerNoteRequest;
import com.example.rafiq.planner.api.PlannerDtos.SavePlannerSettingsRequest;
import com.example.rafiq.planner.api.PlannerDtos.SaveTimetableRequest;
import com.example.rafiq.planner.api.PlannerDtos.SuggestionsResponseDto;
import com.example.rafiq.planner.api.PlannerDtos.TermWeekLoadDto;
import com.example.rafiq.planner.api.PlannerDtos.TimetableDto;
import com.example.rafiq.planner.api.PlannerDtos.UseSkippedTimeRequest;
import com.example.rafiq.planner.service.StudentPlannerService;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
      @RequestParam(required = false) String timetables,
      @RequestParam(required = false) String types,
      @RequestParam(required = false) UUID courseId) {
    return privateResponse(
        service.calendar(
            requireAccount(account),
            parseDateTime(from, "from"),
            parseDateTime(to, "to"),
            timetables,
            types,
            courseId));
  }

  @GetMapping("/deadlines")
  public ResponseEntity<DeadlinesBoardDto> deadlines(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) UUID courseId) {
    return privateResponse(service.deadlines(requireAccount(account), courseId));
  }

  @GetMapping("/term-overview")
  public ResponseEntity<Items<TermWeekLoadDto>> termOverview(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) UUID courseId) {
    return privateResponse(service.termOverview(requireAccount(account), courseId));
  }

  // --- Timetables ---

  @GetMapping("/timetables")
  public ResponseEntity<Items<TimetableDto>> listTimetables(
      @AuthenticationPrincipal AuthenticatedAccount account) {
    return privateResponse(service.listTimetables(requireAccount(account)));
  }

  @PostMapping("/timetables")
  public ResponseEntity<TimetableDto> createTimetable(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestBody SaveTimetableRequest request) {
    return created(service.createTimetable(requireAccount(account), request));
  }

  @PatchMapping("/timetables/{timetableId}")
  public ResponseEntity<TimetableDto> updateTimetable(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID timetableId,
      @RequestBody SaveTimetableRequest request) {
    return privateResponse(service.updateTimetable(requireAccount(account), timetableId, request));
  }

  @DeleteMapping("/timetables/{timetableId}")
  public ResponseEntity<Void> deleteTimetable(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID timetableId) {
    service.deleteTimetable(requireAccount(account), timetableId);
    return noContent();
  }

  // --- Personal Events ---

  @GetMapping("/events")
  public ResponseEntity<Items<PersonalEventDto>> listPersonalEvents(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) UUID timetableId) {
    return privateResponse(service.listPersonalEvents(requireAccount(account), timetableId));
  }

  @PostMapping("/events")
  public ResponseEntity<PersonalEventDto> createPersonalEvent(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestBody SavePersonalEventRequest request) {
    return created(service.createPersonalEvent(requireAccount(account), request));
  }

  @PatchMapping("/events/{eventId}")
  public ResponseEntity<PersonalEventDto> updatePersonalEvent(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID eventId,
      @RequestBody SavePersonalEventRequest request) {
    return privateResponse(service.updatePersonalEvent(requireAccount(account), eventId, request));
  }

  @DeleteMapping("/events/{eventId}")
  public ResponseEntity<Void> deletePersonalEvent(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable UUID eventId) {
    service.deletePersonalEvent(requireAccount(account), eventId);
    return noContent();
  }

  @PostMapping("/events/{eventId}/exceptions")
  public ResponseEntity<PersonalEventExceptionDto> upsertPersonalEventException(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable UUID eventId,
      @RequestBody SavePersonalEventExceptionRequest request) {
    return created(
        service.upsertPersonalEventException(requireAccount(account), eventId, request));
  }

  // --- Strictly Private Skip / Hide Overrides & "Use This Time" ---

  @PostMapping("/occurrences/{occurrenceKey}/override")
  public ResponseEntity<AttendanceOverrideDto> setOverride(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable String occurrenceKey,
      @RequestBody(required = false) SaveAttendanceOverrideRequest request) {
    return privateResponse(
        service.setOccurrenceOverride(requireAccount(account), occurrenceKey, request));
  }

  @DeleteMapping("/occurrences/{occurrenceKey}/override")
  public ResponseEntity<Void> clearOverride(
      @AuthenticationPrincipal AuthenticatedAccount account, @PathVariable String occurrenceKey) {
    service.clearOccurrenceOverride(requireAccount(account), occurrenceKey);
    return noContent();
  }

  @PostMapping("/occurrences/{occurrenceKey}/use-time")
  public ResponseEntity<PersonalEventDto> useSkippedTime(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @PathVariable String occurrenceKey,
      @RequestBody(required = false) UseSkippedTimeRequest request) {
    return created(service.useSkippedTime(requireAccount(account), occurrenceKey, request));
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

  // --- Collisions, Free Time, Opt-In Suggestions, Settings & ICS ---

  @PostMapping("/collisions/ack")
  public ResponseEntity<Void> acknowledgeCollision(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestBody CollisionAckRequest request) {
    service.acknowledgeCollision(requireAccount(account), request);
    return noContent();
  }

  @DeleteMapping("/collisions/ack")
  public ResponseEntity<Void> unacknowledgeCollision(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestBody CollisionAckRequest request) {
    service.unacknowledgeCollision(requireAccount(account), request);
    return noContent();
  }

  @GetMapping("/free-time")
  public ResponseEntity<Items<FreeSlotDto>> freeTime(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to,
      @RequestParam(required = false) Integer minMinutes) {
    return privateResponse(
        service.freeTime(
            requireAccount(account),
            parseDateTime(from, "from"),
            parseDateTime(to, "to"),
            minMinutes));
  }

  @GetMapping("/suggestions")
  public ResponseEntity<SuggestionsResponseDto> suggestions(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to) {
    return privateResponse(
        service.suggestions(
            requireAccount(account),
            parseDateTime(from, "from"),
            parseDateTime(to, "to")));
  }

  @PostMapping("/suggestions/accept")
  public ResponseEntity<Items<PersonalEventDto>> acceptSuggestions(
      @AuthenticationPrincipal AuthenticatedAccount account,
      @RequestBody AcceptSuggestionsRequest request) {
    return created(service.acceptSuggestions(requireAccount(account), request));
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

  @GetMapping(value = "/ics/{token}", produces = "text/calendar;charset=UTF-8")
  public ResponseEntity<String> exportIcs(@PathVariable String token) {
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType("text/calendar;charset=UTF-8"))
        .cacheControl(CacheControl.noStore())
        .body(service.exportTimetableIcs(token));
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
