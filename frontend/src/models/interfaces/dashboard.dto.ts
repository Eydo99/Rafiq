export interface ItemsDto<T> {
  readonly items: ReadonlyArray<T>;
}

export type CalendarEventType =
  "lecture" | "assignment" | "exam" | "other" | "task" | "study";

export type CourseHealthState = "on_track" | "needs_attention" | "at_risk";

export interface CourseHealthDto {
  readonly id: string;
  readonly name: string;
  readonly code: string | null;
  readonly status: string;
  readonly lecturesTotal: number;
  readonly lecturesOpened: number;
  readonly assignmentsTotal: number;
  readonly assignmentsDone: number;
  readonly progressPercent: number;
  readonly health: CourseHealthState;
  readonly canManage: boolean;
  readonly nextDeadlineAt: string | null;
  readonly nextDeadlineTitle: string | null;
}

export interface CourseOptionDto {
  readonly id: string;
  readonly name: string;
  readonly code: string | null;
  readonly status: string;
  readonly canManage: boolean;
}

export interface ActivityItemDto {
  readonly id: string;
  readonly type: string;
  readonly title: string;
  readonly courseId: string | null;
  readonly courseName: string | null;
  readonly href: string;
  readonly occurredAt: string | null;
}

export interface DailyStudyDto {
  readonly date: string;
  readonly minutes: number;
}

export interface StudyMetricsDto {
  readonly todayMinutes: number;
  readonly weekMinutes: number;
  readonly weeklyGoalMinutes: number;
  readonly streakDays: number;
  readonly activeDaysThisWeek: number;
  readonly sessionsThisWeek: number;
  readonly daily: ReadonlyArray<DailyStudyDto>;
}

export interface WeeklySummaryDto {
  readonly studyMinutes: number;
  readonly previousStudyMinutes: number;
  readonly sessions: number;
  readonly tasksCompleted: number;
  readonly assignmentsSubmitted: number;
  readonly activityCount: number;
}

export interface CalendarEventDto {
  readonly id: string;
  readonly type: CalendarEventType;
  readonly title: string;
  readonly courseId: string | null;
  readonly courseName: string | null;
  readonly courseCode: string | null;
  readonly startsAt: string;
  readonly endsAt: string | null;
  readonly allDay: boolean;
  readonly location: string | null;
  readonly status: string;
  readonly href: string | null;
  readonly resourceId: string | null;
  readonly taskId: string | null;
  readonly scheduleId: string | null;
  readonly eventId: string | null;
}

export interface BriefingDto {
  readonly todayLectures: ReadonlyArray<CalendarEventDto>;
  readonly dueToday: ReadonlyArray<CalendarEventDto>;
  readonly upcomingDeadlines: ReadonlyArray<CalendarEventDto>;
  readonly plannedSessions: ReadonlyArray<CalendarEventDto>;
}

export interface RecommendationDto {
  readonly id: string;
  readonly kind: string;
  readonly priority: "low" | "medium" | "high";
  readonly courseId: string | null;
  readonly courseName: string | null;
  readonly resourceId: string | null;
  readonly resourceTitle: string | null;
  readonly dueAt: string | null;
  readonly date: string | null;
  readonly days: number | null;
  readonly count: number | null;
  readonly href: string;
}

export interface DashboardOverviewDto {
  readonly displayName: string;
  readonly courses: ReadonlyArray<CourseHealthDto>;
  readonly recentActivity: ReadonlyArray<ActivityItemDto>;
  readonly study: StudyMetricsDto;
  readonly upcoming: ReadonlyArray<CalendarEventDto>;
  readonly weeklySummary: WeeklySummaryDto;
  readonly briefing: BriefingDto;
  readonly recommendations: ReadonlyArray<RecommendationDto>;
}

export interface TaskDto {
  readonly id: string;
  readonly courseId: string | null;
  readonly courseName: string | null;
  readonly title: string;
  readonly notes: string | null;
  readonly dueAt: string | null;
  readonly priority: "low" | "normal" | "high";
  readonly status: "todo" | "in_progress" | "done";
  readonly estimatedMinutes: number | null;
  readonly createdAt: string;
  readonly updatedAt: string;
}

export interface CreateTaskDto {
  readonly courseId?: string | null;
  readonly title: string;
  readonly notes?: string | null;
  readonly dueAt?: string | null;
  readonly priority?: "low" | "normal" | "high";
  readonly estimatedMinutes?: number | null;
}

export interface UpdateTaskDto {
  readonly courseId?: string | null;
  readonly title?: string;
  readonly notes?: string | null;
  readonly dueAt?: string | null;
  readonly priority?: "low" | "normal" | "high";
  readonly status?: "todo" | "in_progress" | "done";
  readonly estimatedMinutes?: number | null;
}

export interface StudySessionDto {
  readonly id: string;
  readonly courseId: string | null;
  readonly courseName: string | null;
  readonly taskId: string | null;
  readonly title: string;
  readonly startsAt: string;
  readonly endsAt: string | null;
  readonly plannedMinutes: number;
  readonly actualMinutes: number | null;
  readonly status: "planned" | "completed" | "cancelled";
  readonly createdAt: string;
  readonly updatedAt: string;
}

export interface CreateStudySessionDto {
  readonly courseId?: string | null;
  readonly taskId?: string | null;
  readonly title: string;
  readonly startsAt: string;
  readonly endsAt?: string | null;
  readonly plannedMinutes?: number | null;
}

export interface UpdateStudySessionDto {
  readonly courseId?: string | null;
  readonly taskId?: string | null;
  readonly title?: string;
  readonly startsAt?: string;
  readonly endsAt?: string | null;
  readonly plannedMinutes?: number | null;
  readonly actualMinutes?: number | null;
  readonly status?: "planned" | "completed" | "cancelled";
}

export interface StudyGoalDto {
  readonly weeklyMinutes: number;
}

export interface LectureScheduleDto {
  readonly id: string;
  readonly courseId: string;
  readonly title: string;
  readonly location: string | null;
  readonly dayOfWeek: number;
  readonly startTime: string;
  readonly endTime: string;
  readonly timezone: string;
  readonly validFrom: string;
  readonly validUntil: string | null;
  readonly updatedAt: string;
}

export interface SaveLectureScheduleDto {
  readonly title?: string;
  readonly location?: string | null;
  readonly dayOfWeek?: number;
  readonly startTime?: string;
  readonly endTime?: string;
  readonly timezone?: string;
  readonly validFrom?: string;
  readonly validUntil?: string | null;
}

export interface CourseEventDto {
  readonly id: string;
  readonly courseId: string;
  readonly kind: "exam" | "other";
  readonly title: string;
  readonly description: string | null;
  readonly location: string | null;
  readonly startsAt: string;
  readonly endsAt: string | null;
}

export interface SaveCourseEventDto {
  readonly kind?: "exam" | "other";
  readonly title?: string;
  readonly description?: string | null;
  readonly location?: string | null;
  readonly startsAt?: string;
  readonly endsAt?: string | null;
}

export interface AssignmentItemDto {
  readonly id: string;
  readonly courseId: string;
  readonly kind: "sheet" | "lab";
  readonly title: string;
  readonly resourceUrl: string | null;
  readonly dueAt: string | null;
  readonly released: boolean;
}

export interface SaveAssignmentDto {
  readonly kind?: "sheet" | "lab";
  readonly title?: string;
  readonly resourceUrl?: string | null;
  readonly dueAt?: string | null;
  readonly released?: boolean;
}
