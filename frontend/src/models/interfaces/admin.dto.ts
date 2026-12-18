export interface AdminItemsDto<T> {
  readonly items: ReadonlyArray<T>;
}

export interface AdminOverviewMetricsDto {
  readonly totalUsers: number;
  readonly adminCount: number;
  readonly mfaEnabledUsers: number;
  readonly totalCourses: number;
  readonly activeCourses: number;
  readonly pendingEnrollmentRequests: number;
  readonly totalResources: number;
  readonly unreleasedResources: number;
  readonly cachedPdfCount: number;
  readonly cachedPdfBytes: number;
  readonly openChatReports: number;
  readonly activeChatMutes: number;
  readonly lockedChatRooms: number;
  readonly studyMinutesLast7Days: number;
}

export interface AdminAuditLogDto {
  readonly id: string;
  readonly actorId: string | null;
  readonly actorUsername: string;
  readonly action: string;
  readonly targetType: string;
  readonly targetId: string | null;
  readonly summary: string;
  readonly reason: string | null;
  readonly createdAt: string;
}

export interface AdminOverviewDto {
  readonly metrics: AdminOverviewMetricsDto;
  readonly recentAuditLogs: ReadonlyArray<AdminAuditLogDto>;
}

export interface AdminUserDto {
  readonly id: string;
  readonly username: string;
  readonly email: string;
  readonly roleCodes: ReadonlyArray<string>;
  readonly hasPassword: boolean;
  readonly hasGoogle: boolean;
  readonly mfaStatus: "ACTIVE" | "PENDING" | "NONE";
  readonly enrolledCoursesCount: number;
  readonly createdAt: string;
}

export interface AdminClassLeaderDto {
  readonly userId: string;
  readonly username: string;
  readonly role: "LEADER" | "MODERATOR";
}

export interface AdminClassDto {
  readonly id: string;
  readonly name: string;
  readonly code: string | null;
  readonly description: string | null;
  readonly lecturerName: string | null;
  readonly teachingAssistants: string | null;
  readonly semester: string | null;
  readonly academicYear: string | null;
  readonly academicLevel: number | null;
  readonly bylawsYear: number | null;
  readonly status: "active" | "upcoming" | "completed" | "archived";
  readonly memberCount: number;
  readonly pendingRequestsCount: number;
  readonly resourceCount: number;
  readonly scheduleCount: number;
  readonly eventCount: number;
  readonly leaders: ReadonlyArray<AdminClassLeaderDto>;
  readonly createdAt: string;
}

export interface AdminCreateClassDto {
  readonly name: string;
  readonly code?: string;
  readonly description?: string;
  readonly lecturerName?: string;
  readonly teachingAssistants?: string;
  readonly semester?: string;
  readonly academicYear?: string;
  readonly academicLevel?: number;
  readonly bylawsYear?: number;
  readonly status?: "active" | "upcoming" | "completed" | "archived";
}

export interface AdminUpdateClassDto {
  readonly name?: string;
  readonly code?: string;
  readonly description?: string;
  readonly lecturerName?: string;
  readonly teachingAssistants?: string;
  readonly semester?: string;
  readonly academicYear?: string;
  readonly academicLevel?: number;
  readonly bylawsYear?: number;
  readonly status?: "active" | "upcoming" | "completed" | "archived";
}

export interface AdminEnrollmentRequestDto {
  readonly id: string;
  readonly courseId: string;
  readonly courseName: string;
  readonly courseCode: string | null;
  readonly userId: string;
  readonly username: string;
  readonly email: string;
  readonly status: "pending" | "approved" | "rejected";
  readonly note: string | null;
  readonly rejectionReason: string | null;
  readonly createdAt: string;
  readonly reviewedAt: string | null;
}

export interface AdminResourceDto {
  readonly id: string;
  readonly courseId: string;
  readonly courseName: string;
  readonly courseCode: string | null;
  readonly kind: string;
  readonly title: string;
  readonly resourceUrl: string | null;
  readonly released: boolean;
  readonly cached: boolean;
  readonly cachedBytes: number | null;
  readonly cachedAt: string | null;
  readonly createdAt: string;
}

export interface OpenChatReportDto {
  readonly id: string;
  readonly messageId: string;
  readonly roomId: string;
  readonly classId: string;
  readonly courseName: string;
  readonly roomType: string;
  readonly messageBody: string;
  readonly messageStatus: string;
  readonly messageAuthorId: string;
  readonly messageAuthorUsername: string;
  readonly reporterId: string;
  readonly reporterUsername: string;
  readonly reason: string;
  readonly note: string | null;
  readonly status: string;
  readonly createdAt: string;
}

export interface LockedChatRoomDto {
  readonly id: string;
  readonly classId: string;
  readonly courseName: string;
  readonly roomType: string;
  readonly createdAt: string;
}

export interface ActiveChatMuteDto {
  readonly id: string;
  readonly classId: string;
  readonly courseName: string;
  readonly userId: string;
  readonly username: string;
  readonly mutedByUsername: string;
  readonly reason: string | null;
  readonly expiresAt: string | null;
  readonly createdAt: string;
}

export interface AdminModerationDto {
  readonly openReports: ReadonlyArray<OpenChatReportDto>;
  readonly lockedRooms: ReadonlyArray<LockedChatRoomDto>;
  readonly activeMutes: ReadonlyArray<ActiveChatMuteDto>;
}
