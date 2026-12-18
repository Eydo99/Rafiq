import { ENV_CONFIG } from "../../../config/env.config";
import { AuthSessionService } from "../../../services/AuthSessionService";
import { HttpClient } from "../../../services/HttpClient";
import type { ProjectDocTag, ProjectDocType } from "../types/project.types";

export interface ProjectDocSummary {
  readonly id: string;
  readonly title: string;
  readonly docType: ProjectDocType;
  readonly tag: ProjectDocTag;
  readonly originalFileName: string | null;
  readonly contentType: string | null;
  readonly fileSizeBytes: number | null;
  readonly uploadedBy: string | null;
  readonly uploadedByUsername: string | null;
  readonly externalUrl: string | null;
  readonly createdAt: string;
  readonly canDelete: boolean;
}

const http = new HttpClient();
const session = new AuthSessionService();
const apiBase = ENV_CONFIG.apiBaseUrl.replace(/\/+$/, "");

function docsPath(projectId: string): string {
  return `/projects/${encodeURIComponent(projectId)}/docs`;
}

async function requireSuccess(response: Response): Promise<void> {
  if (response.ok) return;
  const body = (await response.json().catch(() => null)) as {
    message?: string;
    detail?: string;
  } | null;
  throw new Error(
    body?.detail || body?.message || `Request failed (${response.status})`,
  );
}

export const projectDocsApi = {
  async attachLink(
    projectId: string,
    title: string,
    url: string,
    tag: ProjectDocTag,
  ): Promise<ProjectDocSummary> {
    const response = await fetch(`${apiBase}${docsPath(projectId)}/link`, {
      method: "POST",
      credentials: "include",
      headers: {
        Accept: "application/json",
        "Content-Type": "application/json",
        ...(await session.csrfHeaders()),
      },
      body: JSON.stringify({ title, url, tag }),
    });
    await requireSuccess(response);
    return (await response.json()) as ProjectDocSummary;
  },

  async delete(projectId: string, docId: string): Promise<void> {
    const response = await fetch(
      `${apiBase}${docsPath(projectId)}/${encodeURIComponent(docId)}`,
      {
        method: "DELETE",
        credentials: "include",
        headers: {
          Accept: "application/json",
          ...(await session.csrfHeaders()),
        },
      },
    );
    await requireSuccess(response);
  },

  list(projectId: string, tag?: ProjectDocTag): Promise<ProjectDocSummary[]> {
    const query = tag ? `?tag=${encodeURIComponent(tag)}` : "";
    return http.get<ProjectDocSummary[]>(`${docsPath(projectId)}${query}`);
  },

  async upload(
    projectId: string,
    file: File,
    title: string,
    tag: ProjectDocTag,
  ): Promise<ProjectDocSummary> {
    const form = new FormData();
    form.append("file", file);
    form.append("title", title);
    form.append("tag", tag);
    const response = await fetch(`${apiBase}${docsPath(projectId)}/upload`, {
      method: "POST",
      credentials: "include",
      headers: { Accept: "application/json", ...(await session.csrfHeaders()) },
      body: form,
    });
    await requireSuccess(response);
    return (await response.json()) as ProjectDocSummary;
  },

  async download(projectId: string, doc: ProjectDocSummary): Promise<void> {
    const response = await fetch(
      `${apiBase}${docsPath(projectId)}/${encodeURIComponent(doc.id)}/download`,
      { credentials: "include" },
    );
    await requireSuccess(response);
    const url = URL.createObjectURL(await response.blob());
    const link = document.createElement("a");
    link.href = url;
    link.download = doc.originalFileName || doc.title;
    document.body.appendChild(link);
    link.click();
    link.remove();
    window.setTimeout(() => URL.revokeObjectURL(url), 1000);
  },
};
