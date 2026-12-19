import { AuthSessionService } from "../../../services/AuthSessionService";
import { HttpClient } from "../../../services/HttpClient";
import type { ProjectTask, ProjectTaskStatus } from "../types/project.types";

export type { ProjectTask, ProjectTaskStatus };

export interface ProjectAssignee {
  readonly userId: string;
  readonly username: string;
}

export interface CreateProjectTaskPayload {
  readonly title: string;
  readonly description?: string;
  readonly status?: ProjectTaskStatus;
  readonly assigneeId?: string | null;
  readonly dueDate?: string | null;
}

export interface UpdateProjectTaskPayload {
  readonly title?: string;
  readonly description?: string | null;
  readonly status?: ProjectTaskStatus;
  readonly assigneeId?: string | null;
  readonly clearAssignee?: boolean;
  readonly dueDate?: string | null;
  readonly clearDueDate?: boolean;
}

const http = new HttpClient();
const auth = new AuthSessionService();

export function getTasks(projectId: string): Promise<ProjectTask[]> {
  return http.get<ProjectTask[]>(
    `/projects/${encodeURIComponent(projectId)}/tasks`,
  );
}

export function getAssignees(projectId: string): Promise<ProjectAssignee[]> {
  return http.get<ProjectAssignee[]>(
    `/projects/${encodeURIComponent(projectId)}/tasks/assignees`,
  );
}

export async function createTask(
  projectId: string,
  payload: CreateProjectTaskPayload,
): Promise<ProjectTask> {
  return http.post<ProjectTask>(
    `/projects/${encodeURIComponent(projectId)}/tasks`,
    payload,
    await auth.csrfHeaders(),
  );
}

export async function updateTask(
  projectId: string,
  taskId: string,
  payload: UpdateProjectTaskPayload,
): Promise<ProjectTask> {
  return http.patch<ProjectTask>(
    `/projects/${encodeURIComponent(projectId)}/tasks/${encodeURIComponent(taskId)}`,
    payload,
    await auth.csrfHeaders(),
  );
}

export async function deleteTask(
  projectId: string,
  taskId: string,
): Promise<void> {
  await http.delete<void>(
    `/projects/${encodeURIComponent(projectId)}/tasks/${encodeURIComponent(taskId)}`,
    await auth.csrfHeaders(),
  );
}
