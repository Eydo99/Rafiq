import { AuthSessionService } from "../../../services/AuthSessionService";
import { HttpClient } from "../../../services/HttpClient";
import type { ProjectStatus, ProjectSummary } from "../types/project.types";

export type ProjectSort = "recent" | "dueDate" | "title";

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
