export type ProjectStatus = "ACTIVE" | "COMPLETED";

export type ProjectMemberRole = "OWNER" | "MEMBER";

export type ProjectMemberStatus = "PENDING" | "ACCEPTED";

export type ProjectTaskStatus = "TODO" | "DOING" | "REVIEW" | "DONE";

export type ProjectDocType = "PDF" | "DOCX" | "IMAGE" | "LINK" | "OTHER";

export type ProjectDocTag =
  "GUIDELINE" | "REPORT" | "SLIDES" | "DESIGN" | "OTHER";

export interface ProjectSummary {
  readonly id: string;
  readonly title: string;
  readonly description: string | null;
  readonly courseId: string | null;
  readonly status: ProjectStatus;
  readonly dueDate: string | null;
  readonly totalTasks: number;
  readonly doneTasks: number;
  readonly docCount: number;
  readonly collaborators: readonly ProjectCollaborator[];
}

export interface ProjectCollaborator {
  readonly userId: string;
  readonly username: string;
  readonly role: ProjectMemberRole;
}

export interface ProjectMember {
  readonly projectId: string;
  readonly userId: string;
  readonly role: ProjectMemberRole;
  readonly status: ProjectMemberStatus;
  readonly invitedBy: string | null;
  readonly invitedAt: string;
  readonly joinedAt: string | null;
}

export interface ProjectTask {
  readonly id: string;
  readonly projectId: string;
  readonly title: string;
  readonly description: string | null;
  readonly status: ProjectTaskStatus;
  readonly assigneeId: string | null;
  readonly assigneeUsername: string | null;
  readonly dueDate: string | null;
  readonly createdBy: string | null;
  readonly createdAt: string;
  readonly updatedAt: string;
}

export interface ProjectDoc {
  readonly id: string;
  readonly projectId: string;
  readonly title: string;
  readonly docType: ProjectDocType;
  readonly tag: ProjectDocTag;
  readonly filePath: string | null;
  readonly originalFileName: string | null;
  readonly contentType: string | null;
  readonly fileSizeBytes: number | null;
  readonly externalUrl: string | null;
  readonly uploadedBy: string;
  readonly createdAt: string;
}
