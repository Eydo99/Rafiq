import type {
  ClassDetailDto,
  ClassMembersResponseDto,
  ClassesListResponseDto,
  CourseCatalogResponseDto,
  EnrollmentRequestDto,
  PendingEnrollmentRequestDto,
  PendingEnrollmentRequestsResponseDto,
  PinClassResponseDto,
} from "../models/interfaces/classes.dto";
import { createApiCache, withCacheInvalidation } from "./ApiCache";
import { AuthSessionService } from "./AuthSessionService";
import { HttpClient, IHttpClient, IHttpWriter } from "./HttpClient";

export class ClassesApiService {
  private readonly cache = createApiCache();
  private readonly writer: IHttpWriter;

  constructor(
    private readonly http: IHttpClient = new HttpClient(),
    writer: IHttpWriter = new SessionClassWriter(),
  ) {
    this.writer = withCacheInvalidation(writer);
  }

  listClasses(): Promise<ClassesListResponseDto> {
    return this.cache.getOrLoad("/classes", () =>
      this.http.get<ClassesListResponseDto>("/classes"),
    );
  }

  listCatalog(): Promise<CourseCatalogResponseDto> {
    return this.cache.getOrLoad("/classes/catalog", () =>
      this.http.get<CourseCatalogResponseDto>("/classes/catalog"),
    );
  }

  requestEnrollment(
    courseId: string,
    note?: string,
  ): Promise<EnrollmentRequestDto> {
    return this.writer.post<EnrollmentRequestDto>(
      `/classes/${encodeURIComponent(courseId)}/enrollment-requests`,
      note?.trim() ? { note: note.trim() } : {},
    );
  }

  cancelEnrollmentRequest(requestId: string): Promise<void> {
    return this.writer.delete<void>(
      `/classes/enrollment-requests/${encodeURIComponent(requestId)}`,
    );
  }

  listPendingEnrollmentRequests(
    courseId?: string,
  ): Promise<PendingEnrollmentRequestsResponseDto> {
    const query = courseId ? `?courseId=${encodeURIComponent(courseId)}` : "";
    return this.cache.getOrLoad(
      `/classes/enrollment-requests/pending${query}`,
      () =>
        this.http.get<PendingEnrollmentRequestsResponseDto>(
          `/classes/enrollment-requests/pending${query}`,
        ),
    );
  }

  reviewEnrollmentRequest(
    requestId: string,
    decision: "approved" | "rejected",
    rejectionReason?: string,
  ): Promise<PendingEnrollmentRequestDto> {
    return this.writer.patch<PendingEnrollmentRequestDto>(
      `/classes/enrollment-requests/${encodeURIComponent(requestId)}`,
      {
        decision,
        ...(rejectionReason?.trim()
          ? { rejectionReason: rejectionReason.trim() }
          : {}),
      },
    );
  }

  getClassDetail(courseId: string): Promise<ClassDetailDto> {
    const path = `/classes/${encodeURIComponent(courseId)}`;
    return this.cache.getOrLoad(path, () =>
      this.http.get<ClassDetailDto>(path),
    );
  }

  setPinned(courseId: string, pinned: boolean): Promise<PinClassResponseDto> {
    return this.writer.patch<PinClassResponseDto>(
      `/classes/${encodeURIComponent(courseId)}/pin`,
      { pinned },
    );
  }

  listClassMembers(courseId: string): Promise<ClassMembersResponseDto> {
    return this.http.get<ClassMembersResponseDto>(
      `/classes/${encodeURIComponent(courseId)}/members`,
    );
  }

  searchAvailableStudents(
    courseId: string,
    query: string,
  ): Promise<ClassMembersResponseDto> {
    return this.http.get<ClassMembersResponseDto>(
      `/classes/${encodeURIComponent(courseId)}/members/search?q=${encodeURIComponent(query)}`,
    );
  }

  addClassMember(
    courseId: string,
    userId: string,
  ): Promise<ClassMembersResponseDto> {
    return this.writer.post<ClassMembersResponseDto>(
      `/classes/${encodeURIComponent(courseId)}/members`,
      { userId },
    );
  }

  removeClassStudent(
    courseId: string,
    userId: string,
  ): Promise<ClassMembersResponseDto> {
    return this.writer.delete<ClassMembersResponseDto>(
      `/classes/${encodeURIComponent(courseId)}/members/${encodeURIComponent(userId)}`,
    );
  }

  makeClassModerator(
    courseId: string,
    userId: string,
  ): Promise<ClassMembersResponseDto> {
    return this.writer.patch<ClassMembersResponseDto>(
      `/classes/${encodeURIComponent(courseId)}/members/${encodeURIComponent(userId)}/role`,
      { classRole: "MODERATOR" },
    );
  }

  makeClassStudent(
    courseId: string,
    userId: string,
  ): Promise<ClassMembersResponseDto> {
    return this.writer.patch<ClassMembersResponseDto>(
      `/classes/${encodeURIComponent(courseId)}/members/${encodeURIComponent(userId)}/role`,
      { classRole: "STUDENT" },
    );
  }
}

class SessionClassWriter extends HttpClient {
  private readonly auth = new AuthSessionService();

  override async post<T>(path: string, body: object): Promise<T> {
    return super.post<T>(path, body, await this.auth.csrfHeaders());
  }

  override async patch<T>(path: string, body: object): Promise<T> {
    return super.patch<T>(path, body, await this.auth.csrfHeaders());
  }

  override async delete<T>(path: string): Promise<T> {
    return super.delete<T>(path, await this.auth.csrfHeaders());
  }
}
