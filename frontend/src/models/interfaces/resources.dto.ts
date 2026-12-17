export type ResourceKind =
  "sheet" | "lab" | "lecture" | "reference" | "exam" | "past-paper";

export type OverviewScope = "class" | "mine";

export interface OverviewFilters {
  readonly courseId?: string;
  readonly scope?: OverviewScope;
}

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
    | {
        readonly kind: "problem";
        readonly current: number;
        readonly total?: number | null;
      };
  readonly progressPercent: number | null;
}

export interface ResourceDeadlineDto {
  readonly resource: ResourceSummaryDto & { readonly kind: "sheet" | "lab" };
  readonly dueAt: string;
  readonly overdue?: boolean;
}

export interface NextDueDto {
  readonly resourceId: string;
  readonly title: string;
  readonly dueAt: string;
}

export interface CourseOverviewDto {
  readonly id: string;
  readonly code: string | null;
  readonly name: string;
  readonly lecturesOpened: number;
  readonly lecturesTotal: number;
  readonly sheetsLabsToDo: number;
  readonly nextDue: NextDueDto | null;
}

export interface ResourceActivityDto {
  readonly id: string;
  readonly resource: ResourceSummaryDto;
  readonly change: "new" | "updated";
  readonly occurredAt: string;
}

export type ClassmateHelpCategory =
  "explanation" | "similar-example" | "common-mistakes";

export type ClassmateHelpStatus = "pending" | "approved" | "rejected";

export interface ClassmateHelpDto {
  readonly id: string;
  readonly resourceId: string;
  readonly resourceKind: "sheet" | "lab";
  readonly resourceTitle: string;
  readonly courseId: string;
  readonly courseName: string;
  readonly authorName: string;
  readonly authoredByViewer: boolean;
  readonly title: string;
  readonly category: ClassmateHelpCategory;
  readonly body: string;
  readonly resourceUrl: string | null;
  readonly status: ClassmateHelpStatus;
  readonly helpfulCount: number;
  readonly viewerHelped: boolean;
  readonly dueAt: string | null;
  readonly createdAt: string;
}

export interface SubmitClassmateHelpDto {
  readonly resourceId: string;
  readonly title: string;
  readonly category: ClassmateHelpCategory;
  readonly body: string;
  readonly resourceUrl?: string | null;
  readonly noGradedSolutionsConfirmed: boolean;
}

export interface ModerateClassmateHelpDto {
  readonly status: "approved" | "rejected";
  readonly reason?: string | null;
}

export interface HelpVoteResponseDto {
  readonly helpId: string;
  readonly helpfulCount: number;
  readonly viewerHelped: boolean;
}

export interface UpdateResourceProgressDto {
  readonly currentPage?: number;
  readonly totalPages?: number;
  readonly currentProblem?: number;
  readonly totalProblems?: number;
  readonly finished?: boolean;
}

export interface ResourceOverviewResponseDto {
  readonly displayName: string | null;
  readonly scope?: OverviewScope;
  readonly courseId?: string | null;
  readonly canModerateHelp?: boolean;
  readonly lastClassUpdateAt?: string | null;
  readonly continuing: ReadonlyArray<ResourceResumeDto>;
  readonly dueSoon: ReadonlyArray<ResourceDeadlineDto>;
  readonly courses?: ReadonlyArray<CourseOverviewDto>;
  readonly classUpdates?: ReadonlyArray<ResourceActivityDto>;
  readonly classActivity: ReadonlyArray<ResourceActivityDto>;
  readonly classmateHelp?: ReadonlyArray<ClassmateHelpDto>;
  readonly pendingClassmateHelp?: ReadonlyArray<ClassmateHelpDto>;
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
