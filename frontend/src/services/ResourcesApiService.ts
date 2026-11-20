import type {
  EnrolledCoursesResponseDto,
  ResourceOverviewResponseDto,
  ResourceSearchResponseDto,
  ResourceSearchFilters,
  SavedFolderDto,
  SavedLibraryDto,
  SavedResourceDto,
  SheetLabFilters,
  SheetLabListResponseDto,
} from "../models/interfaces/resources.dto";
import { HttpClient, IHttpClient, IHttpWriter } from "./HttpClient";

export class ResourcesApiService {
  constructor(
    private readonly http: IHttpClient = new HttpClient(),
    private readonly writer: IHttpWriter = new HttpClient(),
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

  getOverview(): Promise<ResourceOverviewResponseDto> {
    return this.http.get<ResourceOverviewResponseDto>("/resources/overview");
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

function searchParams(filters?: ResourceSearchFilters): URLSearchParams {
  const params = new URLSearchParams();
  if (filters?.query.trim()) params.set("q", filters.query.trim());
  if (filters?.kind) params.set("kind", filters.kind);
  if (filters?.courseId) params.set("courseId", filters.courseId);
  return params;
}
