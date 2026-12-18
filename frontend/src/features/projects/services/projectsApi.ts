import { AuthSessionService } from "../../../services/AuthSessionService";
import { HttpClient } from "../../../services/HttpClient";
import type {
  ProjectMemberRole,
  ProjectStatus,
  ProjectSummary,
} from "../types/project.types";

export type ProjectSort = "recent" | "dueDate" | "title";
export type ProjectInvitationAction = "accept" | "decline";

export interface PendingProjectInvitation {
  readonly projectId: string;
  readonly projectTitle: string;
  readonly courseCode: string | null;
  readonly invitedByUsername: string | null;
  readonly role: ProjectMemberRole;
}

export interface ProjectFilters {
  search: string;
  courseId?: string;
  personalOnly?: boolean;
  status?: ProjectStatus;
  sort: ProjectSort;
}

export interface CreateProjectRequest {
  title: string;
  description: string | null;
  courseId: string | null;
  dueDate: string | null;
}

const http = new HttpClient();
const auth = new AuthSessionService();

export const projectsApi = {
  listInvitations(): Promise<readonly PendingProjectInvitation[]> {
    return http.get<readonly PendingProjectInvitation[]>(
      "/projects/invitations",
    );
  },

  async respondToInvitation(
    projectId: string,
    action: ProjectInvitationAction,
  ): Promise<void> {
    const path = `/projects/${encodeURIComponent(projectId)}/invitations/${action}`;
    const headers = await auth.csrfHeaders();
    if (action === "accept") {
      await http.post<void>(path, {}, headers);
    } else {
      await http.delete<void>(path, headers);
    }
  },

  list(filters: ProjectFilters): Promise<readonly ProjectSummary[]> {
    const query = new URLSearchParams({ sort: filters.sort });
    const search = filters.search.trim();
    if (search) query.set("search", search);
    if (filters.courseId) query.set("courseId", filters.courseId);
    if (filters.personalOnly) query.set("personalOnly", "true");
    if (filters.status) query.set("status", filters.status);
    return http.get<readonly ProjectSummary[]>(`/projects?${query}`);
  },

  async create(request: CreateProjectRequest): Promise<ProjectSummary> {
    return http.post<ProjectSummary>(
      "/projects",
      request,
      await auth.csrfHeaders(),
    );
  },
};
