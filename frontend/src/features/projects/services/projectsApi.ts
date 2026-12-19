import { AuthSessionService } from "../../../services/AuthSessionService";
import { HttpClient } from "../../../services/HttpClient";
import type {
  ProjectMemberRole,
  ProjectMemberStatus,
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

export interface WorkspaceMember {
  readonly userId: string;
  readonly username: string;
  readonly role: ProjectMemberRole;
  readonly status: ProjectMemberStatus;
}

export interface ProjectDetail extends CreateProjectRequest {
  readonly id: string;
  readonly courseCode: string | null;
  readonly status: ProjectStatus;
  readonly viewerRole: ProjectMemberRole;
  readonly members: readonly WorkspaceMember[];
}

export type UpdateProjectRequest = Partial<
  CreateProjectRequest & { status: ProjectStatus }
>;

const projectPath = (id: string) => `/projects/${encodeURIComponent(id)}`;
const http = new HttpClient();
const auth = new AuthSessionService();

export const projectsApi = {
  detail(projectId: string): Promise<ProjectDetail> {
    return http.get<ProjectDetail>(projectPath(projectId));
  },

  async update(
    projectId: string,
    request: UpdateProjectRequest,
  ): Promise<ProjectDetail> {
    return http.patch<ProjectDetail>(
      projectPath(projectId),
      request,
      await auth.csrfHeaders(),
    );
  },

  async delete(projectId: string): Promise<void> {
    return http.delete<void>(projectPath(projectId), await auth.csrfHeaders());
  },

  async invite(
    projectId: string,
    username: string,
    role: ProjectMemberRole,
  ): Promise<WorkspaceMember> {
    return http.post<WorkspaceMember>(
      `${projectPath(projectId)}/members`,
      { username, role },
      await auth.csrfHeaders(),
    );
  },

  async removeMember(projectId: string, userId: string): Promise<void> {
    return http.delete<void>(
      `${projectPath(projectId)}/members/${encodeURIComponent(userId)}`,
      await auth.csrfHeaders(),
    );
  },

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
