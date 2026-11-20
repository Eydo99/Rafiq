import type {
  EnrolledCoursesResponseDto,
  ResourceOverviewResponseDto,
  ResourceSearchResponseDto,
  ResourceSearchFilters,
} from "../models/interfaces/resources.dto";
import { HttpClient, IHttpClient } from "./HttpClient";

export class ResourcesApiService {
  constructor(private readonly http: IHttpClient = new HttpClient()) {}

  getOverview(): Promise<ResourceOverviewResponseDto> {
    return this.http.get<ResourceOverviewResponseDto>("/resources/overview");
  }

  getEnrolledCourses(): Promise<EnrolledCoursesResponseDto> {
    return this.http.get<EnrolledCoursesResponseDto>(
      "/resources/enrolled-courses",
    );
  }

  search({
    query,
    kind,
    courseId,
  }: ResourceSearchFilters): Promise<ResourceSearchResponseDto> {
    const params = new URLSearchParams();
    if (query.trim()) params.set("q", query.trim());
    if (kind) params.set("kind", kind);
    if (courseId) params.set("courseId", courseId);
    return this.http.get<ResourceSearchResponseDto>(
      `/resources/search?${params}`,
    );
  }
}
