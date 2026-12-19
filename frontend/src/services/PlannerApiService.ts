import type {
  AcademicClassDto,
  AcademicTermDto,
  ClassConflictDto,
  ClassLeaderDto,
  DeadlinesBoardDto,
  FreeSlotDto,
  ItemsDto,
  NoteBundleDto,
  PersonalEventDto,
  PersonalEventExceptionDto,
  PlannerCalendarResponseDto,
  PlannerEventDto,
  PlannerNoteDto,
  PlannerSettingsDto,
  SavePersonalEventDto,
  SaveSessionSeriesDto,
  SessionExceptionDto,
  SessionSeriesDto,
  SuggestionsResponseDto,
  TermBlackoutDto,
  TermWeekLoadDto,
  TimetableDto,
} from "../models/interfaces/planner.dto";
import { createApiCache, withCacheInvalidation } from "./ApiCache";
import { AuthSessionService } from "./AuthSessionService";
import { HttpClient, IHttpClient, IHttpWriter } from "./HttpClient";

export interface PlannerCalendarQuery {
  readonly from?: string;
  readonly to?: string;
  readonly timetables?: ReadonlyArray<string>;
  readonly types?: ReadonlyArray<string>;
  readonly courseId?: string;
}

export class PlannerApiService {
  private readonly cache = createApiCache();
  private readonly writer: IHttpWriter;

  constructor(
    private readonly http: IHttpClient = new HttpClient(),
    writer: IHttpWriter = new SessionPlannerWriter(),
  ) {
    this.writer = withCacheInvalidation(writer);
  }

  getCalendar(
    query: PlannerCalendarQuery = {},
  ): Promise<PlannerCalendarResponseDto> {
    const params = new URLSearchParams();
    if (query.from) params.set("from", query.from);
    if (query.to) params.set("to", query.to);
    if (query.courseId) params.set("courseId", query.courseId);
    if (query.timetables && query.timetables.length > 0) {
      params.set("timetables", query.timetables.join(","));
    }
    if (query.types && query.types.length > 0) {
      params.set("types", query.types.join(","));
    }
    const suffix = params.toString() ? `?${params.toString()}` : "";
    return this.cache.getOrLoad(`/planner/calendar${suffix}`, () =>
      this.http.get<PlannerCalendarResponseDto>(
        `/planner/calendar${suffix}`,
      ),
    );
  }

  getDeadlines(courseId?: string): Promise<DeadlinesBoardDto> {
    const suffix = courseId ? `?courseId=${encodeURIComponent(courseId)}` : "";
    return this.cache.getOrLoad(`/planner/deadlines${suffix}`, () =>
      this.http.get<DeadlinesBoardDto>(`/planner/deadlines${suffix}`),
    );
  }

  getTermOverview(courseId?: string): Promise<ItemsDto<TermWeekLoadDto>> {
    const suffix = courseId ? `?courseId=${encodeURIComponent(courseId)}` : "";
    return this.http.get<ItemsDto<TermWeekLoadDto>>(
      `/planner/term-overview${suffix}`,
    );
  }

  listTimetables(): Promise<ItemsDto<TimetableDto>> {
    return this.cache.getOrLoad("/planner/timetables", () =>
      this.http.get<ItemsDto<TimetableDto>>("/planner/timetables"),
    );
  }

  createTimetable(body: {
    readonly name: string;
    readonly color?: string;
    readonly kind?: string;
    readonly allowOverlap?: boolean;
    readonly collisionPriority?: number;
    readonly defaultReminderMin?: number | null;
  }): Promise<TimetableDto> {
    return this.writer.post<TimetableDto>("/planner/timetables", body);
  }

  updateTimetable(
    timetableId: string,
    body: Partial<TimetableDto>,
  ): Promise<TimetableDto> {
    return this.writer.patch<TimetableDto>(
      `/planner/timetables/${encodeURIComponent(timetableId)}`,
      body,
    );
  }

  deleteTimetable(timetableId: string): Promise<void> {
    return this.writer.delete<void>(
      `/planner/timetables/${encodeURIComponent(timetableId)}`,
    );
  }

  listPersonalEvents(
    timetableId?: string,
  ): Promise<ItemsDto<PersonalEventDto>> {
    const suffix = timetableId
      ? `?timetableId=${encodeURIComponent(timetableId)}`
      : "";
    return this.http.get<ItemsDto<PersonalEventDto>>(
      `/planner/events${suffix}`,
    );
  }

  createPersonalEvent(body: SavePersonalEventDto): Promise<PersonalEventDto> {
    return this.writer.post<PersonalEventDto>("/planner/events", body);
  }

  updatePersonalEvent(
    eventId: string,
    body: SavePersonalEventDto,
  ): Promise<PersonalEventDto> {
    return this.writer.patch<PersonalEventDto>(
      `/planner/events/${encodeURIComponent(eventId)}`,
      body,
    );
  }

  deletePersonalEvent(eventId: string): Promise<void> {
    return this.writer.delete<void>(
      `/planner/events/${encodeURIComponent(eventId)}`,
    );
  }

  addPersonalEventException(
    eventId: string,
    body: {
      readonly originalDate: string;
      readonly action: "cancel" | "move";
      readonly newStartsAt?: string | null;
      readonly newEndsAt?: string | null;
    },
  ): Promise<PersonalEventExceptionDto> {
    return this.writer.post<PersonalEventExceptionDto>(
      `/planner/events/${encodeURIComponent(eventId)}/exceptions`,
      body,
    );
  }

  setOccurrenceOverride(
    occurrenceKey: string,
    body: {
      readonly scope: "occurrence" | "following" | "series";
      readonly action?: "skip" | "hide";
      readonly reason?: string | null;
    },
  ): Promise<unknown> {
    return this.writer.post<unknown>(
      `/planner/occurrences/${encodeURIComponent(occurrenceKey)}/override`,
      body,
    );
  }

  clearOccurrenceOverride(occurrenceKey: string): Promise<void> {
    return this.writer.delete<void>(
      `/planner/occurrences/${encodeURIComponent(occurrenceKey)}/override`,
    );
  }

  useSkippedTime(
    occurrenceKey: string,
    body: {
      readonly timetableId?: string | null;
      readonly title: string;
      readonly location?: string | null;
      readonly flexibility?: "fixed" | "flexible";
      readonly notes?: string | null;
    },
  ): Promise<PersonalEventDto> {
    return this.writer.post<PersonalEventDto>(
      `/planner/occurrences/${encodeURIComponent(occurrenceKey)}/use-time`,
      body,
    );
  }

  getNoteBundle(params: {
    readonly targetType: string;
    readonly targetId: string;
    readonly date?: string | null;
    readonly courseId?: string | null;
  }): Promise<NoteBundleDto> {
    const q = new URLSearchParams({
      targetType: params.targetType,
      targetId: params.targetId,
    });
    if (params.date) q.set("date", params.date);
    if (params.courseId) q.set("courseId", params.courseId);
    return this.cache.getOrLoad(`/planner/notes/bundle?${q.toString()}`, () =>
      this.http.get<NoteBundleDto>(
        `/planner/notes/bundle?${q.toString()}`,
      ),
    );
  }

  searchNotes(params: {
    readonly courseId?: string;
    readonly q?: string;
  }): Promise<ItemsDto<PlannerNoteDto>> {
    const query = new URLSearchParams();
    if (params.courseId) query.set("courseId", params.courseId);
    if (params.q) query.set("q", params.q);
    const suffix = query.toString() ? `?${query.toString()}` : "";
    return this.http.get<ItemsDto<PlannerNoteDto>>(`/planner/notes${suffix}`);
  }

  createNote(body: {
    readonly courseId?: string | null;
    readonly visibility: "private" | "class";
    readonly targetType: string;
    readonly targetId: string;
    readonly occurrenceDate?: string | null;
    readonly title?: string | null;
    readonly contentHtml: string;
    readonly contentJson: string;
    readonly plainText: string;
    readonly color?: string;
    readonly pinned?: boolean;
  }): Promise<PlannerNoteDto> {
    return this.writer.post<PlannerNoteDto>("/planner/notes", body);
  }

  updateNote(
    noteId: string,
    body: {
      readonly title?: string | null;
      readonly contentHtml?: string;
      readonly contentJson?: string;
      readonly plainText?: string;
      readonly color?: string;
      readonly pinned?: boolean;
    },
  ): Promise<PlannerNoteDto> {
    return this.writer.patch<PlannerNoteDto>(
      `/planner/notes/${encodeURIComponent(noteId)}`,
      body,
    );
  }

  deleteNote(noteId: string): Promise<void> {
    return this.writer.delete<void>(
      `/planner/notes/${encodeURIComponent(noteId)}`,
    );
  }

  acknowledgeCollision(keyA: string, keyB: string): Promise<void> {
    return this.writer.post<void>("/planner/collisions/ack", { keyA, keyB });
  }

  getFreeTime(params: {
    readonly from?: string;
    readonly to?: string;
    readonly minMinutes?: number;
  }): Promise<ItemsDto<FreeSlotDto>> {
    const q = new URLSearchParams();
    if (params.from) q.set("from", params.from);
    if (params.to) q.set("to", params.to);
    if (params.minMinutes) q.set("minMinutes", String(params.minMinutes));
    const suffix = q.toString() ? `?${q.toString()}` : "";
    return this.http.get<ItemsDto<FreeSlotDto>>(`/planner/free-time${suffix}`);
  }

  getSuggestions(
    params: {
      readonly from?: string;
      readonly to?: string;
    } = {},
  ): Promise<SuggestionsResponseDto> {
    const q = new URLSearchParams();
    if (params.from) q.set("from", params.from);
    if (params.to) q.set("to", params.to);
    const suffix = q.toString() ? `?${q.toString()}` : "";
    return this.http.get<SuggestionsResponseDto>(
      `/planner/suggestions${suffix}`,
    );
  }

  acceptSuggestions(
    items: ReadonlyArray<{
      readonly title: string;
      readonly timetableId?: string | null;
      readonly courseId?: string | null;
      readonly taskId?: string | null;
      readonly startsAt: string;
      readonly endsAt: string;
    }>,
  ): Promise<ItemsDto<PersonalEventDto>> {
    return this.writer.post<ItemsDto<PersonalEventDto>>(
      "/planner/suggestions/accept",
      { items },
    );
  }

  updateSettings(
    body: Partial<PlannerSettingsDto>,
  ): Promise<PlannerSettingsDto> {
    return this.writer.put<PlannerSettingsDto>("/planner/settings", body);
  }

  // --- Leader Automation APIs ---

  listAcademicClasses(): Promise<ItemsDto<AcademicClassDto>> {
    return this.cache.getOrLoad("/academic-classes", () =>
      this.http.get<ItemsDto<AcademicClassDto>>("/academic-classes"),
    );
  }

  createAcademicClass(body: {
    readonly name: string;
    readonly faculty?: string | null;
    readonly academicYear?: string | null;
    readonly joinCode?: string | null;
  }): Promise<AcademicClassDto> {
    return this.writer.post<AcademicClassDto>("/academic-classes", body);
  }

  assignClassLeader(
    classId: string,
    body: { readonly usernameOrEmail: string; readonly role: string },
  ): Promise<ItemsDto<ClassLeaderDto>> {
    return this.writer.post<ItemsDto<ClassLeaderDto>>(
      `/academic-classes/${encodeURIComponent(classId)}/leaders`,
      body,
    );
  }

  attachCourseToClass(
    classId: string,
    courseId: string,
  ): Promise<AcademicClassDto> {
    return this.writer.post<AcademicClassDto>(
      `/academic-classes/${encodeURIComponent(classId)}/courses`,
      { courseId },
    );
  }

  listTerms(classId: string): Promise<ItemsDto<AcademicTermDto>> {
    return this.http.get<ItemsDto<AcademicTermDto>>(
      `/academic-classes/${encodeURIComponent(classId)}/terms`,
    );
  }

  createTerm(
    classId: string,
    body: {
      readonly name: string;
      readonly startsOn: string;
      readonly endsOn: string;
      readonly weekStartDay?: number;
      readonly timezone?: string;
    },
  ): Promise<AcademicTermDto> {
    return this.writer.post<AcademicTermDto>(
      `/academic-classes/${encodeURIComponent(classId)}/terms`,
      body,
    );
  }

  createBlackout(
    classId: string,
    termId: string,
    body: {
      readonly fromDate: string;
      readonly toDate: string;
      readonly kind: string;
      readonly label: string;
      readonly shiftMinutes?: number;
      readonly durationScalePct?: number;
    },
  ): Promise<TermBlackoutDto> {
    return this.writer.post<TermBlackoutDto>(
      `/academic-classes/${encodeURIComponent(classId)}/terms/${encodeURIComponent(termId)}/blackouts`,
      body,
    );
  }

  deleteBlackout(
    classId: string,
    termId: string,
    blackoutId: string,
  ): Promise<void> {
    return this.writer.delete<void>(
      `/academic-classes/${encodeURIComponent(classId)}/terms/${encodeURIComponent(termId)}/blackouts/${encodeURIComponent(blackoutId)}`,
    );
  }

  listCourseSessions(courseId: string): Promise<ItemsDto<SessionSeriesDto>> {
    return this.http.get<ItemsDto<SessionSeriesDto>>(
      `/courses/${encodeURIComponent(courseId)}/sessions`,
    );
  }

  createCourseSession(
    courseId: string,
    body: SaveSessionSeriesDto,
  ): Promise<SessionSeriesDto> {
    return this.writer.post<SessionSeriesDto>(
      `/courses/${encodeURIComponent(courseId)}/sessions`,
      body,
    );
  }

  updateCourseSession(
    courseId: string,
    seriesId: string,
    body: SaveSessionSeriesDto,
  ): Promise<SessionSeriesDto> {
    return this.writer.patch<SessionSeriesDto>(
      `/courses/${encodeURIComponent(courseId)}/sessions/${encodeURIComponent(seriesId)}`,
      body,
    );
  }

  deleteCourseSession(courseId: string, seriesId: string): Promise<void> {
    return this.writer.delete<void>(
      `/courses/${encodeURIComponent(courseId)}/sessions/${encodeURIComponent(seriesId)}`,
    );
  }

  upsertSessionException(
    courseId: string,
    seriesId: string,
    body: {
      readonly originalDate: string;
      readonly action: "cancel" | "move" | "modify";
      readonly newDate?: string | null;
      readonly newStartTime?: string | null;
      readonly newEndTime?: string | null;
      readonly newLocation?: string | null;
      readonly newRoom?: string | null;
      readonly reason?: string | null;
    },
  ): Promise<SessionExceptionDto> {
    return this.writer.post<SessionExceptionDto>(
      `/courses/${encodeURIComponent(courseId)}/sessions/${encodeURIComponent(seriesId)}/exceptions`,
      body,
    );
  }

  importCourseSessions(
    courseId: string,
    text: string,
    validFrom?: string,
  ): Promise<{
    readonly createdCount: number;
    readonly drafts: ReadonlyArray<SessionSeriesDto>;
    readonly warnings: ReadonlyArray<string>;
  }> {
    return this.writer.post(
      `/courses/${encodeURIComponent(courseId)}/sessions/import`,
      { courseId, text, validFrom },
    );
  }

  publishCourseSessions(
    courseId: string,
  ): Promise<{ readonly publishedCount: number }> {
    return this.writer.post(
      `/courses/${encodeURIComponent(courseId)}/sessions/publish`,
      {},
    );
  }

  copyCourseSessions(
    targetCourseId: string,
    sourceCourseId: string,
  ): Promise<ItemsDto<SessionSeriesDto>> {
    return this.writer.post(
      `/courses/${encodeURIComponent(targetCourseId)}/sessions/copy`,
      { sourceCourseId, targetCourseId },
    );
  }

  getCourseConflicts(courseId: string): Promise<ItemsDto<ClassConflictDto>> {
    return this.http.get<ItemsDto<ClassConflictDto>>(
      `/courses/${encodeURIComponent(courseId)}/sessions/conflicts`,
    );
  }

  getClassConflicts(classId: string): Promise<ItemsDto<ClassConflictDto>> {
    return this.http.get<ItemsDto<ClassConflictDto>>(
      `/academic-classes/${encodeURIComponent(classId)}/schedule/conflicts`,
    );
  }

  previewClassSchedule(
    classId: string,
    from?: string,
    to?: string,
  ): Promise<ItemsDto<PlannerEventDto>> {
    const q = new URLSearchParams();
    if (from) q.set("from", from);
    if (to) q.set("to", to);
    const suffix = q.toString() ? `?${q.toString()}` : "";
    return this.http.get<ItemsDto<PlannerEventDto>>(
      `/academic-classes/${encodeURIComponent(classId)}/schedule/preview${suffix}`,
    );
  }
}

class SessionPlannerWriter extends HttpClient {
  private readonly auth = new AuthSessionService();

  override async post<T>(path: string, body: object): Promise<T> {
    return super.post<T>(path, body, await this.auth.csrfHeaders());
  }

  override async put<T>(path: string, body: object): Promise<T> {
    return super.put<T>(path, body, await this.auth.csrfHeaders());
  }

  override async patch<T>(path: string, body: object): Promise<T> {
    return super.patch<T>(path, body, await this.auth.csrfHeaders());
  }

  override async delete<T>(path: string): Promise<T> {
    return super.delete<T>(path, await this.auth.csrfHeaders());
  }
}
