export type ResourceKind =
  "sheet" | "lab" | "lecture" | "reference" | "exam" | "past-paper";

export interface ResourceSummaryDto {
  readonly id: string;
  readonly kind: ResourceKind;
  readonly title: string;
  readonly courseName: string;
  readonly resourceUrl?: string | null;
}

export interface ResourceResumeDto {
  readonly resource: ResourceSummaryDto;
  readonly position:
    | {
        readonly kind: "page";
        readonly current: number;
        readonly total: number | null;
      }
    | { readonly kind: "problem"; readonly current: number };
  readonly progressPercent: number | null;
}

export interface ResourceDeadlineDto {
  readonly resource: ResourceSummaryDto & { readonly kind: "sheet" | "lab" };
  readonly dueAt: string;
}

export interface ResourceActivityDto {
  readonly id: string;
  readonly resource: ResourceSummaryDto;
  readonly change: "new" | "updated";
  readonly occurredAt: string;
}

export interface ResourceOverviewResponseDto {
  readonly displayName: string | null;
  readonly continuing: ReadonlyArray<ResourceResumeDto>;
  readonly dueSoon: ReadonlyArray<ResourceDeadlineDto>;
  readonly classActivity: ReadonlyArray<ResourceActivityDto>;
}

export interface ResourceSearchResponseDto {
  readonly items: ReadonlyArray<ResourceSummaryDto>;
  readonly hasMore: boolean;
}

export interface ResourceSearchFilters {
  readonly query: string;
  readonly kind: ResourceKind | "";
  readonly courseId: string;
}

export interface EnrolledCourseDto {
  readonly id: string;
  readonly name: string;
}

export interface EnrolledCoursesResponseDto {
  readonly items: ReadonlyArray<EnrolledCourseDto>;
}

export type SubmissionStatus = "submitted" | "unsubmitted";

export interface SheetLabDto extends ResourceSummaryDto {
  readonly kind: "sheet" | "lab";
  readonly dueAt: string | null;
  readonly resourceUrl: string | null;
  readonly submissionUrl: string | null;
  readonly submissionLabel?: string | null;
  readonly submissionStatus: SubmissionStatus;
  readonly submittedAt: string | null;
}

export interface SheetLabListResponseDto {
  readonly items: ReadonlyArray<SheetLabDto>;
}

export interface SheetLabFilters extends ResourceSearchFilters {
  readonly submissionStatus?: SubmissionStatus;
}

export interface SavedFolderDto {
  readonly id: string;
  readonly name: string;
}

export interface SavedResourceDto {
  readonly id: string;
  readonly resource: ResourceSummaryDto;
  readonly courseId: string | null;
  readonly folderId: string | null;
  readonly openUrl: string | null;
}

export interface SavedLibraryDto {
  readonly folders: ReadonlyArray<SavedFolderDto>;
  readonly items: ReadonlyArray<SavedResourceDto>;
}
