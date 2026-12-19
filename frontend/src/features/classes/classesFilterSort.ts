import type {
  ClassCardDto,
  CourseStatus,
} from "../../models/interfaces/classes.dto";

export type ClassSortKey =
  "pinned" | "name-asc" | "name-desc" | "code" | "recent";

export interface ClassFilterOptions {
  readonly query: string;
  readonly status: CourseStatus | "";
  readonly semester: string;
  readonly pinnedOnly: boolean;
  readonly sort: ClassSortKey;
}

const STATUS_RANK: Record<CourseStatus, number> = {
  active: 0,
  upcoming: 1,
  completed: 2,
  archived: 3,
};

export function availableSemesters(
  items: ReadonlyArray<ClassCardDto>,
): ReadonlyArray<string> {
  const seen = new Set<string>();
  for (const item of items) {
    const label = item.semester?.trim();
    if (label) seen.add(label);
  }
  return Array.from(seen).sort((a, b) => a.localeCompare(b));
}

export function filterAndSortClasses(
  items: ReadonlyArray<ClassCardDto>,
  options: ClassFilterOptions,
): ReadonlyArray<ClassCardDto> {
  const needle = options.query.trim().toLocaleLowerCase();

  const filtered = items.filter((course) => {
    if (options.pinnedOnly && !course.isPinned) return false;
    if (options.status && course.status !== options.status) return false;
    if (
      options.semester &&
      (course.semester?.trim() ?? "") !== options.semester
    ) {
      return false;
    }
    if (!needle) return true;
    const haystack = [
      course.name,
      course.code ?? "",
      course.lecturerName ?? "",
      ...course.teachingAssistants,
    ];
    return haystack.some((value) => value.toLocaleLowerCase().includes(needle));
  });

  return [...filtered].sort((left, right) =>
    compareCourses(left, right, options.sort),
  );
}

function compareCourses(
  left: ClassCardDto,
  right: ClassCardDto,
  sort: ClassSortKey,
): number {
  switch (sort) {
    case "name-asc":
      return left.name.localeCompare(right.name);
    case "name-desc":
      return right.name.localeCompare(left.name);
    case "code": {
      const leftCode = left.code?.trim() || left.name;
      const rightCode = right.code?.trim() || right.name;
      const codeCmp = leftCode.localeCompare(rightCode);
      return codeCmp !== 0 ? codeCmp : left.name.localeCompare(right.name);
    }
    case "recent": {
      const leftTime = left.latestUpdate
        ? Date.parse(left.latestUpdate.occurredAt)
        : 0;
      const rightTime = right.latestUpdate
        ? Date.parse(right.latestUpdate.occurredAt)
        : 0;
      if (leftTime !== rightTime) return rightTime - leftTime;
      if (left.isPinned !== right.isPinned) return left.isPinned ? -1 : 1;
      return left.name.localeCompare(right.name);
    }
    case "pinned":
    default: {
      if (left.isPinned !== right.isPinned) return left.isPinned ? -1 : 1;
      const rankDiff =
        (STATUS_RANK[left.status] ?? 9) - (STATUS_RANK[right.status] ?? 9);
      if (rankDiff !== 0) return rankDiff;
      return left.name.localeCompare(right.name);
    }
  }
}
