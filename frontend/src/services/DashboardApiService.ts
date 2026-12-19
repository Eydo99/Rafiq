import type {
  AssignmentItemDto,
  CalendarEventDto,
  CourseEventDto,
  CourseOptionDto,
  CreateStudySessionDto,
  CreateTaskDto,
  DashboardOverviewDto,
  ItemsDto,
  LectureScheduleDto,
  SaveAssignmentDto,
  SaveCourseEventDto,
  SaveLectureScheduleDto,
  StudyGoalDto,
  StudySessionDto,
  TaskDto,
  UpdateStudySessionDto,
  UpdateTaskDto,
} from "../models/interfaces/dashboard.dto";
import { createApiCache, withCacheInvalidation } from "./ApiCache";
import { AuthSessionService } from "./AuthSessionService";
import { HttpClient, IHttpClient, IHttpWriter } from "./HttpClient";

export interface CalendarQuery {
  readonly from?: string;
  readonly to?: string;
  readonly types?: ReadonlyArray<string>;
  readonly courseId?: string;
}

export interface TaskQuery {
  readonly status?: string;
  readonly courseId?: string;
}

export interface StudySessionQuery {
  readonly from?: string;
  readonly to?: string;
  readonly courseId?: string;
}

export class DashboardApiService {
  private readonly cache = createApiCache();
  private readonly writer: IHttpWriter;

  constructor(
    private readonly http: IHttpClient = new HttpClient(),
    writer: IHttpWriter = new SessionDashboardWriter(),
  ) {
    this.writer = withCacheInvalidation(writer);
  }

  getOverview(): Promise<DashboardOverviewDto> {
    return this.cache.getOrLoad("/dashboard/overview", () =>
      this.http.get<DashboardOverviewDto>("/dashboard/overview"),
    );
  }

  getCourseOptions(): Promise<ItemsDto<CourseOptionDto>> {
    return this.cache.getOrLoad("/dashboard/courses", () =>
      this.http.get<ItemsDto<CourseOptionDto>>("/dashboard/courses"),
    );
  }

  getCalendar(query: CalendarQuery = {}): Promise<ItemsDto<CalendarEventDto>> {
    const params = new URLSearchParams();
    if (query.from) params.set("from", query.from);
    if (query.to) params.set("to", query.to);
    if (query.courseId) params.set("courseId", query.courseId);
    if (query.types && query.types.length > 0) {
      params.set("types", query.types.join(","));
    }
    const suffix = params.toString() ? `?${params.toString()}` : "";
    return this.cache.getOrLoad(`/dashboard/calendar${suffix}`, () =>
      this.http.get<ItemsDto<CalendarEventDto>>(
        `/dashboard/calendar${suffix}`,
      ),
    );
  }

  listTasks(query: TaskQuery = {}): Promise<ItemsDto<TaskDto>> {
    const params = new URLSearchParams();
    if (query.status) params.set("status", query.status);
    if (query.courseId) params.set("courseId", query.courseId);
    const suffix = params.toString() ? `?${params.toString()}` : "";
    return this.cache.getOrLoad(`/dashboard/tasks${suffix}`, () =>
      this.http.get<ItemsDto<TaskDto>>(`/dashboard/tasks${suffix}`),
    );
  }

  createTask(body: CreateTaskDto): Promise<TaskDto> {
    return this.writer.post<TaskDto>("/dashboard/tasks", body);
  }

  updateTask(taskId: string, body: UpdateTaskDto): Promise<TaskDto> {
    return this.writer.patch<TaskDto>(
      `/dashboard/tasks/${encodeURIComponent(taskId)}`,
      body,
    );
  }

  deleteTask(taskId: string): Promise<void> {
    return this.writer.delete<void>(
      `/dashboard/tasks/${encodeURIComponent(taskId)}`,
    );
  }

  listStudySessions(
    query: StudySessionQuery = {},
  ): Promise<ItemsDto<StudySessionDto>> {
    const params = new URLSearchParams();
    if (query.from) params.set("from", query.from);
    if (query.to) params.set("to", query.to);
    if (query.courseId) params.set("courseId", query.courseId);
    const suffix = params.toString() ? `?${params.toString()}` : "";
    return this.cache.getOrLoad(`/dashboard/study-sessions${suffix}`, () =>
      this.http.get<ItemsDto<StudySessionDto>>(
        `/dashboard/study-sessions${suffix}`,
      ),
    );
  }

  createStudySession(body: CreateStudySessionDto): Promise<StudySessionDto> {
    return this.writer.post<StudySessionDto>("/dashboard/study-sessions", body);
  }

  updateStudySession(
    sessionId: string,
    body: UpdateStudySessionDto,
  ): Promise<StudySessionDto> {
    return this.writer.patch<StudySessionDto>(
      `/dashboard/study-sessions/${encodeURIComponent(sessionId)}`,
      body,
    );
  }

  deleteStudySession(sessionId: string): Promise<void> {
    return this.writer.delete<void>(
      `/dashboard/study-sessions/${encodeURIComponent(sessionId)}`,
    );
  }

  getStudyGoal(): Promise<StudyGoalDto> {
    return this.http.get<StudyGoalDto>("/dashboard/study-goal");
  }

  updateStudyGoal(weeklyMinutes: number): Promise<StudyGoalDto> {
    return this.writer.put<StudyGoalDto>("/dashboard/study-goal", {
      weeklyMinutes,
    });
  }

  listLectureSchedules(
    courseId: string,
  ): Promise<ItemsDto<LectureScheduleDto>> {
    return this.http.get<ItemsDto<LectureScheduleDto>>(
      `/classes/${encodeURIComponent(courseId)}/lecture-schedules`,
    );
  }

  createLectureSchedule(
    courseId: string,
    body: SaveLectureScheduleDto,
  ): Promise<LectureScheduleDto> {
    return this.writer.post<LectureScheduleDto>(
      `/classes/${encodeURIComponent(courseId)}/lecture-schedules`,
      body,
    );
  }

  updateLectureSchedule(
    courseId: string,
    scheduleId: string,
    body: SaveLectureScheduleDto,
  ): Promise<LectureScheduleDto> {
    return this.writer.patch<LectureScheduleDto>(
      `/classes/${encodeURIComponent(courseId)}/lecture-schedules/${encodeURIComponent(scheduleId)}`,
      body,
    );
  }

  deleteLectureSchedule(courseId: string, scheduleId: string): Promise<void> {
    return this.writer.delete<void>(
      `/classes/${encodeURIComponent(courseId)}/lecture-schedules/${encodeURIComponent(scheduleId)}`,
    );
  }

  listCourseEvents(courseId: string): Promise<ItemsDto<CourseEventDto>> {
    return this.http.get<ItemsDto<CourseEventDto>>(
      `/classes/${encodeURIComponent(courseId)}/events`,
    );
  }

  createCourseEvent(
    courseId: string,
    body: SaveCourseEventDto,
  ): Promise<CourseEventDto> {
    return this.writer.post<CourseEventDto>(
      `/classes/${encodeURIComponent(courseId)}/events`,
      body,
    );
  }

  updateCourseEvent(
    courseId: string,
    eventId: string,
    body: SaveCourseEventDto,
  ): Promise<CourseEventDto> {
    return this.writer.patch<CourseEventDto>(
      `/classes/${encodeURIComponent(courseId)}/events/${encodeURIComponent(eventId)}`,
      body,
    );
  }

  deleteCourseEvent(courseId: string, eventId: string): Promise<void> {
    return this.writer.delete<void>(
      `/classes/${encodeURIComponent(courseId)}/events/${encodeURIComponent(eventId)}`,
    );
  }

  listAssignments(courseId: string): Promise<ItemsDto<AssignmentItemDto>> {
    return this.http.get<ItemsDto<AssignmentItemDto>>(
      `/classes/${encodeURIComponent(courseId)}/assignments`,
    );
  }

  createAssignment(
    courseId: string,
    body: SaveAssignmentDto,
  ): Promise<AssignmentItemDto> {
    return this.writer.post<AssignmentItemDto>(
      `/classes/${encodeURIComponent(courseId)}/assignments`,
      body,
    );
  }

  updateAssignment(
    courseId: string,
    resourceId: string,
    body: SaveAssignmentDto,
  ): Promise<AssignmentItemDto> {
    return this.writer.patch<AssignmentItemDto>(
      `/classes/${encodeURIComponent(courseId)}/assignments/${encodeURIComponent(resourceId)}`,
      body,
    );
  }

  deleteAssignment(courseId: string, resourceId: string): Promise<void> {
    return this.writer.delete<void>(
      `/classes/${encodeURIComponent(courseId)}/assignments/${encodeURIComponent(resourceId)}`,
    );
  }
}

class SessionDashboardWriter extends HttpClient {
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
