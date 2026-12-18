export interface ItemsDto<T> {
  readonly items: ReadonlyArray<T>;
}

export type PlannerViewMode =
  | "week"
  | "day"
  | "month"
  | "agenda"
  | "deadlines"
  | "term";

export type SessionKind =
  | "lecture"
  | "section"
  | "lab"
  | "tutorial"
  | "seminar";

export type WeekPatternKind = "all" | "odd" | "even" | "custom";

export interface ClassLeaderDto {
  readonly userId: string;
  readonly username: string;
  readonly role: "LEADER" | "CO_LEADER";
}

export interface ClassCourseSummaryDto {
  readonly id: string;
  readonly name: string;
  readonly code: string | null;
  readonly status: string;
}

export interface TermBlackoutDto {
  readonly id: string;
  readonly termId: string;
  readonly fromDate: string;
  readonly toDate: string;
  readonly kind: "holiday" | "exam_period" | "no_classes" | "alt_timing";
  readonly label: string;
  readonly shiftMinutes: number;
  readonly durationScalePct: number;
  readonly timeShiftJson: string | null;
}

export interface AcademicTermDto {
  readonly id: string;
  readonly classId: string;
  readonly name: string;
  readonly startsOn: string;
  readonly endsOn: string;
  readonly weekStartDay: number;
  readonly timezone: string;
  readonly active: boolean;
  readonly blackouts: ReadonlyArray<TermBlackoutDto>;
}

export interface AcademicClassDto {
  readonly id: string;
  readonly name: string;
  readonly faculty: string | null;
  readonly academicYear: string | null;
  readonly joinCode: string | null;
  readonly status: string;
  readonly canManage: boolean;
  readonly leaders: ReadonlyArray<ClassLeaderDto>;
  readonly courses: ReadonlyArray<ClassCourseSummaryDto>;
  readonly activeTerm: AcademicTermDto | null;
}

export interface SessionExceptionDto {
  readonly id: string;
  readonly seriesId: string;
  readonly originalDate: string;
  readonly action: "cancel" | "move" | "modify";
  readonly newDate: string | null;
  readonly newStartTime: string | null;
  readonly newEndTime: string | null;
  readonly newLocation: string | null;
  readonly newRoom: string | null;
  readonly newOnlineUrl: string | null;
  readonly newInstructor: string | null;
  readonly reason: string | null;
  readonly updatedAt: string;
}

export interface SessionSeriesDto {
  readonly id: string;
  readonly courseId: string;
  readonly courseName: string;
  readonly courseCode: string | null;
  readonly sessionType: SessionKind;
  readonly title: string;
  readonly instructor: string | null;
  readonly location: string | null;
  readonly room: string | null;
  readonly onlineUrl: string | null;
  readonly dayOfWeek: number;
  readonly startTime: string;
  readonly endTime: string;
  readonly timezone: string;
  readonly weekPattern: WeekPatternKind;
  readonly customWeeks: string | null;
  readonly color: string | null;
  readonly status: "draft" | "published";
  readonly version: number;
  readonly linkedResourceId: string | null;
  readonly validFrom: string;
  readonly validUntil: string | null;
  readonly updatedAt: string;
  readonly exceptions: ReadonlyArray<SessionExceptionDto>;
}

export interface SaveSessionSeriesDto {
  readonly sessionType?: SessionKind;
  readonly title?: string;
  readonly instructor?: string | null;
  readonly location?: string | null;
  readonly room?: string | null;
  readonly onlineUrl?: string | null;
  readonly dayOfWeek?: number;
  readonly startTime?: string;
  readonly endTime?: string;
  readonly timezone?: string;
  readonly weekPattern?: WeekPatternKind;
  readonly customWeeks?: string | null;
  readonly color?: string | null;
  readonly status?: "draft" | "published";
  readonly linkedResourceId?: string | null;
  readonly validFrom?: string;
  readonly validUntil?: string | null;
  readonly effectiveFrom?: string | null;
}

export interface ClassConflictDto {
  readonly kind:
    | "course_overlap"
    | "room_double_booked"
    | "instructor_double_booked";
  readonly dayOfWeek: number;
  readonly startTime: string;
  readonly endTime: string;
  readonly seriesAId: string;
  readonly seriesATitle: string;
  readonly courseAName: string;
  readonly seriesBId: string;
  readonly seriesBTitle: string;
  readonly courseBName: string;
  readonly detail: string;
}

export interface TimetableDto {
  readonly id: string;
  readonly name: string;
  readonly color: string;
  readonly icon: string;
  readonly kind: "college" | "study" | "work" | "personal" | "custom";
  readonly system: boolean;
  readonly visible: boolean;
  readonly collisionPriority: number;
  readonly allowOverlap: boolean;
  readonly defaultReminderMin: number | null;
  readonly icsPath: string;
  readonly sortOrder: number;
}

export interface PersonalEventExceptionDto {
  readonly id: string;
  readonly eventId: string;
  readonly originalDate: string;
  readonly action: "cancel" | "move";
  readonly newStartsAt: string | null;
  readonly newEndsAt: string | null;
}

export interface PersonalEventDto {
  readonly id: string;
  readonly timetableId: string;
  readonly timetableName: string;
  readonly title: string;
  readonly notes: string | null;
  readonly location: string | null;
  readonly startsAt: string;
  readonly endsAt: string;
  readonly timezone: string;
  readonly allDay: boolean;
  readonly rrule: string | null;
  readonly rruleUntil: string | null;
  readonly flexibility: "fixed" | "flexible";
  readonly courseId: string | null;
  readonly taskId: string | null;
  readonly color: string | null;
  readonly reminderMin: number | null;
  readonly exceptions: ReadonlyArray<PersonalEventExceptionDto>;
}

export interface SavePersonalEventDto {
  readonly timetableId?: string | null;
  readonly title?: string;
  readonly notes?: string | null;
  readonly location?: string | null;
  readonly startsAt?: string;
  readonly endsAt?: string;
  readonly timezone?: string;
  readonly allDay?: boolean;
  readonly rrule?: string | null;
  readonly rruleUntil?: string | null;
  readonly flexibility?: "fixed" | "flexible";
  readonly courseId?: string | null;
  readonly taskId?: string | null;
  readonly color?: string | null;
  readonly reminderMin?: number | null;
}

export interface ChecklistItemDto {
  readonly id: string;
  readonly text: string;
  readonly done: boolean;
}

export interface NoteContentStructure {
  readonly checklist?: ReadonlyArray<ChecklistItemDto>;
  readonly links?: ReadonlyArray<{ readonly label: string; readonly url: string }>;
}

export interface PlannerNoteDto {
  readonly id: string;
  readonly authorId: string;
  readonly authorName: string;
  readonly courseId: string | null;
  readonly visibility: "private" | "class";
  readonly targetType:
    | "series"
    | "occurrence"
    | "course_event"
    | "assignment"
    | "personal_event";
  readonly targetId: string;
  readonly occurrenceDate: string | null;
  readonly title: string | null;
  readonly contentHtml: string;
  readonly contentJson: string;
  readonly plainText: string;
  readonly color: string;
  readonly pinned: boolean;
  readonly canEdit: boolean;
  readonly updatedAt: string;
}

export interface NoteBundleDto {
  readonly classNotes: ReadonlyArray<PlannerNoteDto>;
  readonly myNotes: ReadonlyArray<PlannerNoteDto>;
  readonly lastTimeNote: PlannerNoteDto | null;
}

export interface PlannerEventDto {
  readonly id: string;
  readonly occurrenceKey: string;
  readonly layer: "college" | "personal" | "deadline" | "study";
  readonly type: string;
  readonly sessionType: string | null;
  readonly title: string;
  readonly courseId: string | null;
  readonly courseName: string | null;
  readonly courseCode: string | null;
  readonly classId: string | null;
  readonly className: string | null;
  readonly timetableId: string | null;
  readonly timetableName: string | null;
  readonly color: string;
  readonly instructor: string | null;
  readonly location: string | null;
  readonly room: string | null;
  readonly onlineUrl: string | null;
  readonly startsAt: string;
  readonly endsAt: string | null;
  readonly originalDate: string | null;
  readonly allDay: boolean;
  readonly status: string;
  readonly href: string | null;
  readonly resourceId: string | null;
  readonly taskId: string | null;
  readonly seriesId: string | null;
  readonly eventId: string | null;
  readonly personalEventId: string | null;
  readonly skipped: boolean;
  readonly skipScope: "occurrence" | "following" | "series" | null;
  readonly skipReason: string | null;
  readonly overrideId: string | null;
  readonly movedAfterSkip: boolean;
  readonly exceptionAction: "cancel" | "move" | "modify" | null;
  readonly exceptionReason: string | null;
  readonly hasClassNote: boolean;
  readonly hasMyNote: boolean;
  readonly noteCount: number;
  readonly collisionGroupId: string | null;
  readonly collisionSeverity: "hard" | "soft" | "info" | null;
  readonly editable: boolean;
  readonly flexibility: "fixed" | "flexible";
  readonly allowOverlap: boolean;
  readonly collisionPriority: number;
}

export interface CollisionDto {
  readonly id: string;
  readonly groupId: string;
  readonly severity: "hard" | "soft" | "info";
  readonly reason: string;
  readonly keyA: string;
  readonly titleA: string;
  readonly startsAtA: string;
  readonly endsAtA: string;
  readonly layerA: string;
  readonly keyB: string;
  readonly titleB: string;
  readonly startsAtB: string;
  readonly endsAtB: string;
  readonly layerB: string;
  readonly suggestedFreeStart: string | null;
  readonly suggestedFreeEnd: string | null;
}

export interface FreeSlotDto {
  readonly startsAt: string;
  readonly endsAt: string;
  readonly minutes: number;
}

export interface StudySuggestionDto {
  readonly id: string;
  readonly kind: "deadline_prep" | "exam_prep" | "goal_fill" | "replan";
  readonly title: string;
  readonly reason: string;
  readonly courseId: string | null;
  readonly courseName: string | null;
  readonly resourceId: string | null;
  readonly taskId: string | null;
  readonly startsAt: string;
  readonly endsAt: string;
  readonly minutes: number;
  readonly priority: "high" | "medium" | "low";
}

export interface SuggestionsResponseDto {
  readonly items: ReadonlyArray<StudySuggestionDto>;
  readonly freeMinutesThisWeek: number;
  readonly requiredMinutesThisWeek: number;
  readonly overloaded: boolean;
  readonly overloadSummary: string | null;
}

export interface DeadlinesBoardDto {
  readonly overdue: ReadonlyArray<PlannerEventDto>;
  readonly today: ReadonlyArray<PlannerEventDto>;
  readonly thisWeek: ReadonlyArray<PlannerEventDto>;
  readonly later: ReadonlyArray<PlannerEventDto>;
}

export interface TermWeekLoadDto {
  readonly weekNumber: number;
  readonly startsOn: string;
  readonly endsOn: string;
  readonly sessionsCount: number;
  readonly deadlinesCount: number;
  readonly examsCount: number;
  readonly holidayLabels: ReadonlyArray<string>;
  readonly crunchWeek: boolean;
  readonly loadLevel: "normal" | "medium" | "high";
}

export interface PlannerSettingsDto {
  readonly weekStartDay: number;
  readonly dayStartHour: number;
  readonly dayEndHour: number;
  readonly travelBufferMin: number;
  readonly defaultView: PlannerViewMode;
  readonly activeProfile: string;
  readonly profilesJson: string;
}

export interface PlannerCalendarResponseDto {
  readonly events: ReadonlyArray<PlannerEventDto>;
  readonly collisions: ReadonlyArray<CollisionDto>;
  readonly freeSlots: ReadonlyArray<FreeSlotDto>;
  readonly timetables: ReadonlyArray<TimetableDto>;
  readonly settings: PlannerSettingsDto;
}
