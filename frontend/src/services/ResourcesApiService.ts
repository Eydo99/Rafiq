import type {
  ClassmateHelpDto,
  EnrolledCoursesResponseDto,
  HelpVoteResponseDto,
  ModerateClassmateHelpDto,
  OverviewFilters,
  ResourceOverviewResponseDto,
  ResourceResumeDto,
  ResourceSearchFilters,
  ResourceSearchResponseDto,
  ResourceSummaryDto,
  SavedFolderDto,
  SavedLibraryDto,
  SavedResourceDto,
  SheetLabFilters,
  SheetLabListResponseDto,
  SubmitClassmateHelpDto,
  UpdateResourceProgressDto,
} from "../models/interfaces/resources.dto";
import { AuthSessionService } from "./AuthSessionService";
import { HttpClient, IHttpClient, IHttpWriter } from "./HttpClient";

export class ResourcesApiService {
  constructor(
    private readonly http: IHttpClient = new HttpClient(),
    private readonly writer: IHttpWriter = new SessionResourceWriter(),
  ) {}

  getSavedLibrary(): Promise<SavedLibraryDto> {
    return this.http.get<SavedLibraryDto>("/resources/saved");
  }

  createSavedFolder(name: string): Promise<SavedFolderDto> {
    return this.writer.post<SavedFolderDto>("/resources/saved/folders", {
      name,
    });
  }

  moveSavedResource(
    id: string,
    folderId: string | null,
  ): Promise<SavedResourceDto> {
    return this.writer.patch<SavedResourceDto>(
      `/resources/saved/${encodeURIComponent(id)}`,
      { folderId },
    );
  }

  getLectures(courseId?: string): Promise<readonly ResourceSummaryDto[]> {
    const query = courseId
      ? `?courseId=${encodeURIComponent(courseId)}`
      : "";
    return this.http
      .get<ResourceListDto>(`/resources/lectures${query}`)
      .then((res) => res.items);
  }

  getMaterials(courseId?: string): Promise<readonly ResourceSummaryDto[]> {
    const query = courseId
      ? `?courseId=${encodeURIComponent(courseId)}`
      : "";
    return this.http
      .get<ResourceListDto>(`/resources/materials${query}`)
      .then((res) => res.items);
  }

  getStudyRoom(
    filters?: ResourceSearchFilters,
  ): Promise<readonly ResourceSummaryDto[]> {
    const params = searchParams(filters);
    params.delete("kind");
    const lectures =
      !filters?.kind || filters.kind === "lecture"
        ? this.http.get<ResourceListDto>(
            `/resources/lectures${params.toString() ? `?${params}` : ""}`,
          )
        : Promise.resolve({ items: [] });
    const materials =
      !filters?.kind ||
      ["reference", "exam", "past-paper"].includes(filters.kind)
        ? this.getMaterials(filters?.courseId)
        : Promise.resolve([] as readonly ResourceSummaryDto[]);
    return Promise.all([lectures, materials]).then(
      ([lectureList, materialItems]) => {
        const q = filters?.query.toLocaleLowerCase();
        return [
          ...lectureList.items,
          ...materialItems.filter(
            (item) =>
              (!filters?.kind || item.kind === filters.kind) &&
              (!q || item.title.toLocaleLowerCase().includes(q)),
          ),
        ];
      },
    );
  }

  getOverview(filters?: OverviewFilters): Promise<ResourceOverviewResponseDto> {
    const params = new URLSearchParams();
    if (filters?.courseId) {
      params.set("courseId", filters.courseId);
    }
    if (filters?.scope && filters.scope !== "class") {
      params.set("scope", filters.scope);
    }
    const query = params.toString();
    return this.http.get<ResourceOverviewResponseDto>(
      query ? `/resources/overview?${query}` : "/resources/overview",
    );
  }

  updateProgress(
    resourceId: string,
    body: UpdateResourceProgressDto,
  ): Promise<ResourceResumeDto | undefined> {
    return this.writer.put<ResourceResumeDto | undefined>(
      `/resources/${encodeURIComponent(resourceId)}/progress`,
      body,
    );
  }

  submitClassmateHelp(body: SubmitClassmateHelpDto): Promise<ClassmateHelpDto> {
    return this.writer.post<ClassmateHelpDto>(
      "/resources/classmate-help",
      body,
    );
  }

  moderateClassmateHelp(
    helpId: string,
    body: ModerateClassmateHelpDto,
  ): Promise<ClassmateHelpDto> {
    return this.writer.patch<ClassmateHelpDto>(
      `/resources/classmate-help/${encodeURIComponent(helpId)}/moderation`,
      body,
    );
  }

  voteClassmateHelp(helpId: string): Promise<HelpVoteResponseDto> {
    return this.writer.post<HelpVoteResponseDto>(
      `/resources/classmate-help/${encodeURIComponent(helpId)}/helped`,
      {},
    );
  }

  unvoteClassmateHelp(helpId: string): Promise<HelpVoteResponseDto> {
    return this.writer.delete<HelpVoteResponseDto>(
      `/resources/classmate-help/${encodeURIComponent(helpId)}/helped`,
    );
  }

  getEnrolledCourses(): Promise<EnrolledCoursesResponseDto> {
    return this.http.get<EnrolledCoursesResponseDto>(
      "/resources/enrolled-courses",
    );
  }

  getSheetsAndLabs(
    filters?: SheetLabFilters,
  ): Promise<SheetLabListResponseDto> {
    const params = searchParams(filters);
    if (filters?.submissionStatus) {
      params.set("submissionStatus", filters.submissionStatus);
    }
    const query = params.toString();
    return this.http.get<SheetLabListResponseDto>(
      query ? `/resources/sheets-labs?${query}` : "/resources/sheets-labs",
    );
  }

  search(filters: ResourceSearchFilters): Promise<ResourceSearchResponseDto> {
    return this.http.get<ResourceSearchResponseDto>(
      `/resources/search?${searchParams(filters)}`,
    );
  }
}

interface ResourceListDto {
  readonly items: ReadonlyArray<ResourceSummaryDto>;
}

class SessionResourceWriter extends HttpClient {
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

function searchParams(filters?: ResourceSearchFilters): URLSearchParams {
  const params = new URLSearchParams();
  if (filters?.query.trim()) params.set("q", filters.query.trim());
  if (filters?.kind) params.set("kind", filters.kind);
  if (filters?.courseId) params.set("courseId", filters.courseId);
  return params;
}
