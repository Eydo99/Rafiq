import type {
  AdminAuditLogDto,
  AdminClassDto,
  AdminCreateClassDto,
  AdminEnrollmentRequestDto,
  AdminItemsDto,
  AdminModerationDto,
  AdminOverviewDto,
  AdminResourceDto,
  AdminUpdateClassDto,
  AdminUserDto,
} from "../models/interfaces/admin.dto";
import { AuthSessionService } from "./AuthSessionService";
import { HttpClient, IHttpClient, IHttpWriter } from "./HttpClient";

export class AdminApiService {
  constructor(
    private readonly http: IHttpClient = new HttpClient(),
    private readonly writer: IHttpWriter = new SessionAdminWriter(),
  ) {}

  getOverview(): Promise<AdminOverviewDto> {
    return this.http.get<AdminOverviewDto>("/admin/overview");
  }

  listUsers(
    query: { q?: string; role?: string; limit?: number } = {},
  ): Promise<AdminItemsDto<AdminUserDto>> {
    const params = new URLSearchParams();
    if (query.q) params.set("q", query.q);
    if (query.role) params.set("role", query.role);
    if (query.limit) params.set("limit", String(query.limit));
    const suffix = params.toString() ? `?${params.toString()}` : "";
    return this.http.get<AdminItemsDto<AdminUserDto>>(`/admin/users${suffix}`);
  }

  updateUserRoles(
    userId: string,
    roleCodes: ReadonlyArray<string>,
    reason?: string,
  ): Promise<AdminUserDto> {
    return this.writer.put<AdminUserDto>(
      `/admin/users/${encodeURIComponent(userId)}/roles`,
      { roleCodes, reason },
    );
  }

  resetUserMfa(userId: string, reason?: string): Promise<AdminUserDto> {
    const suffix = reason ? `?reason=${encodeURIComponent(reason)}` : "";
    return this.writer.delete<AdminUserDto>(
      `/admin/users/${encodeURIComponent(userId)}/mfa${suffix}`,
    );
  }

  listClasses(
    query: { q?: string; status?: string; semester?: string } = {},
  ): Promise<AdminItemsDto<AdminClassDto>> {
    const params = new URLSearchParams();
    if (query.q) params.set("q", query.q);
    if (query.status) params.set("status", query.status);
    if (query.semester) params.set("semester", query.semester);
    const suffix = params.toString() ? `?${params.toString()}` : "";
    return this.http.get<AdminItemsDto<AdminClassDto>>(
      `/admin/classes${suffix}`,
    );
  }

  createClass(body: AdminCreateClassDto): Promise<AdminClassDto> {
    return this.writer.post<AdminClassDto>("/admin/classes", body);
  }

  updateClass(
    courseId: string,
    body: AdminUpdateClassDto,
  ): Promise<AdminClassDto> {
    return this.writer.patch<AdminClassDto>(
      `/admin/classes/${encodeURIComponent(courseId)}`,
      body,
    );
  }

  assignClassRole(
    courseId: string,
    body: {
      userId: string;
      classRole: "LEADER" | "MODERATOR" | "STUDENT";
      reason?: string;
    },
  ): Promise<AdminClassDto> {
    return this.writer.put<AdminClassDto>(
      `/admin/classes/${encodeURIComponent(courseId)}/leader`,
      body,
    );
  }

  listEnrollmentRequests(
    status = "pending",
  ): Promise<AdminItemsDto<AdminEnrollmentRequestDto>> {
    const suffix = status ? `?status=${encodeURIComponent(status)}` : "";
    return this.http.get<AdminItemsDto<AdminEnrollmentRequestDto>>(
      `/admin/enrollment-requests${suffix}`,
    );
  }

  reviewEnrollmentRequest(
    requestId: string,
    decision: "approved" | "rejected",
    rejectionReason?: string,
  ): Promise<AdminEnrollmentRequestDto> {
    return this.writer.patch<AdminEnrollmentRequestDto>(
      `/admin/enrollment-requests/${encodeURIComponent(requestId)}`,
      { decision, rejectionReason },
    );
  }

  listResources(
    query: { q?: string; courseId?: string; cachedOnly?: boolean } = {},
  ): Promise<AdminItemsDto<AdminResourceDto>> {
    const params = new URLSearchParams();
    if (query.q) params.set("q", query.q);
    if (query.courseId) params.set("courseId", query.courseId);
    if (query.cachedOnly) params.set("cachedOnly", "true");
    const suffix = params.toString() ? `?${params.toString()}` : "";
    return this.http.get<AdminItemsDto<AdminResourceDto>>(
      `/admin/resources${suffix}`,
    );
  }

  setResourceRelease(
    resourceId: string,
    released: boolean,
    reason?: string,
  ): Promise<AdminResourceDto> {
    return this.writer.patch<AdminResourceDto>(
      `/admin/resources/${encodeURIComponent(resourceId)}/release`,
      { released, reason },
    );
  }

  evictResourceCache(resourceId: string, reason?: string): Promise<void> {
    const suffix = reason ? `?reason=${encodeURIComponent(reason)}` : "";
    return this.writer.delete<void>(
      `/admin/resources/${encodeURIComponent(resourceId)}/cache${suffix}`,
    );
  }

  getModeration(): Promise<AdminModerationDto> {
    return this.http.get<AdminModerationDto>("/admin/moderation");
  }

  resolveReport(
    reportId: string,
    body: {
      status: "ACTIONED" | "DISMISSED";
      deleteMessage?: boolean;
      reason?: string;
    },
  ): Promise<void> {
    return this.writer.patch<void>(
      `/admin/moderation/reports/${encodeURIComponent(reportId)}`,
      body,
    );
  }

  setRoomLocked(
    roomId: string,
    locked: boolean,
    reason?: string,
  ): Promise<void> {
    return this.writer.patch<void>(
      `/admin/moderation/rooms/${encodeURIComponent(roomId)}/lock`,
      { locked, reason },
    );
  }

  liftMute(muteId: string): Promise<void> {
    return this.writer.delete<void>(
      `/admin/moderation/mutes/${encodeURIComponent(muteId)}`,
    );
  }

  listAuditLogs(
    query: { action?: string; limit?: number } = {},
  ): Promise<AdminItemsDto<AdminAuditLogDto>> {
    const params = new URLSearchParams();
    if (query.action) params.set("action", query.action);
    if (query.limit) params.set("limit", String(query.limit));
    const suffix = params.toString() ? `?${params.toString()}` : "";
    return this.http.get<AdminItemsDto<AdminAuditLogDto>>(
      `/admin/audit-logs${suffix}`,
    );
  }
}

class SessionAdminWriter extends HttpClient {
  private readonly auth = new AuthSessionService();

  override async post<T>(path: string, body: object): Promise<T> {
    return super.post<T>(path, body, await this.auth.csrfHeaders());
  }

  override async put<T>(path: string, body: object): Promise<T> {
    return super.put<T>(path, body, await this.auth.csrfHeaders());
  }

  override async patch<T>(path: string, body: object): Promise<T> {
    return super.patch<T>(path, body, await this.auth.csrfHeaders());
  }

  override async delete<T>(path: string): Promise<T> {
    return super.delete<T>(path, await this.auth.csrfHeaders());
  }
}
