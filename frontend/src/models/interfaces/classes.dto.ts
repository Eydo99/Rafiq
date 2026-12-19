export type CourseStatus = "active" | "upcoming" | "completed" | "archived";

export interface ClassUpdateDto {
  readonly id: string;
  readonly kind: "announcement" | "resource";
  readonly title: string;
  readonly detail: string | null;
  readonly isImportant: boolean;
  readonly occurredAt: string;
}

export interface UpcomingEventDto {
  readonly id: string;
  readonly kind: string;
  readonly title: string;
  readonly dueAt: string;
  readonly resourceUrl: string | null;
  readonly submissionUrl: string | null;
  readonly submissionStatus: "submitted" | "unsubmitted";
}

export interface ClassCardDto {
  readonly id: string;
  readonly name: string;
  readonly code: string | null;
  readonly academicLevel: number | null;
  readonly bylawsYear: number | null;
  readonly semester: string | null;
  readonly academicYear: string | null;
  readonly status: CourseStatus;
  readonly description: string | null;
  readonly lecturerName: string | null;
  readonly teachingAssistants: ReadonlyArray<string>;
  readonly groupNumber: number | null;
  readonly isPinned: boolean;
  readonly resourceCount: number;
  readonly latestUpdate: ClassUpdateDto | null;
  readonly nextDeadline: UpcomingEventDto | null;
}

export interface ClassesListResponseDto {
  readonly items: ReadonlyArray<ClassCardDto>;
}

export interface ClassAdminDto {
  readonly userId: string;
  readonly username: string;
  readonly roleLabel: string;
}

export interface ClassAnnouncementDto {
  readonly id: string;
  readonly title: string;
  readonly body: string;
  readonly isImportant: boolean;
  readonly authorName: string | null;
  readonly createdAt: string;
}

export interface ClassActivityDto {
  readonly id: string;
  readonly resourceId: string;
  readonly kind: string;
  readonly title: string;
  readonly change: "new" | "updated";
  readonly resourceUrl: string | null;
  readonly occurredAt: string;
}

export interface ClassDetailDto {
  readonly course: ClassCardDto;
  readonly createdAt: string;
  readonly admins: ReadonlyArray<ClassAdminDto>;
  readonly announcements: ReadonlyArray<ClassAnnouncementDto>;
  readonly recentActivity: ReadonlyArray<ClassActivityDto>;
  readonly upcomingEvents: ReadonlyArray<UpcomingEventDto>;
}

export interface PinClassResponseDto {
  readonly courseId: string;
  readonly isPinned: boolean;
}

export type CourseEnrollmentStatus =
  "enrolled" | "pending" | "rejected" | "none";

export interface CourseCatalogItemDto {
  readonly id: string;
  readonly name: string;
  readonly code: string | null;
  readonly academicLevel: number | null;
  readonly bylawsYear: number | null;
  readonly semester: string | null;
  readonly academicYear: string | null;
  readonly status: CourseStatus;
  readonly description: string | null;
  readonly lecturerName: string | null;
  readonly teachingAssistants: ReadonlyArray<string>;
  readonly resourceCount: number;
  readonly enrollmentStatus: CourseEnrollmentStatus;
  readonly requestId: string | null;
  readonly requestedAt: string | null;
  readonly rejectionReason: string | null;
}

export interface CourseCatalogResponseDto {
  readonly items: ReadonlyArray<CourseCatalogItemDto>;
}

export interface EnrollmentRequestDto {
  readonly id: string;
  readonly courseId: string;
  readonly courseName: string;
  readonly courseCode: string | null;
  readonly status: "pending" | "approved" | "rejected";
  readonly note: string | null;
  readonly rejectionReason: string | null;
  readonly createdAt: string;
}

export interface PendingEnrollmentRequestDto {
  readonly id: string;
  readonly courseId: string;
  readonly courseName: string;
  readonly courseCode: string | null;
  readonly userId: string;
  readonly username: string;
  readonly status: "pending" | "approved" | "rejected";
  readonly note: string | null;
  readonly createdAt: string;
}

export interface PendingEnrollmentRequestsResponseDto {
  readonly canManage: boolean;
  readonly items: ReadonlyArray<PendingEnrollmentRequestDto>;
}

export interface ClassMemberDto {
  readonly userId: string;
  readonly username: string;
  readonly classRole: "STUDENT" | "LEADER" | "MODERATOR";
}

export interface ClassMembersResponseDto {
  readonly canManage: boolean;
  readonly canManagePeople: boolean;
  readonly items: ReadonlyArray<ClassMemberDto>;
}
