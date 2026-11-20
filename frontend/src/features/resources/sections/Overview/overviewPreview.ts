import type {
  ResourceOverviewResponseDto,
  ResourceSummaryDto,
  ResourceSearchFilters,
} from "../../../../models/interfaces/resources.dto";

const sheet = {
  id: "preview-sheet",
  kind: "sheet",
  title: "Dynamic programming and recurrence relations",
  courseName: "Design and Analysis of Algorithms",
} as const;

const lecture = {
  id: "preview-lecture",
  kind: "lecture",
  title: "Second-order differential equations and boundary value problems",
  courseName: "Engineering Mathematics II",
} as const;

const lab = {
  id: "preview-lab",
  kind: "lab",
  title: "Process scheduling and concurrency",
  courseName: "Operating Systems",
} as const;

const pastPaper: ResourceSummaryDto = {
  id: "preview-paper",
  kind: "past-paper",
  title: "Final exam, spring semester",
  courseName: "Engineering Mathematics II",
};

export function getOverviewPreview(): ResourceOverviewResponseDto {
  const inDays = (days: number) =>
    new Date(Date.now() + days * 86_400_000).toISOString();

  return {
    displayName: "Overview preview",
    continuing: [
      {
        resource: sheet,
        position: { kind: "problem", current: 8 },
        progressPercent: 38,
      },
      {
        resource: lecture,
        position: { kind: "page", current: 17, total: 28 },
        progressPercent: 61,
      },
    ],
    dueSoon: [
      { resource: sheet, dueAt: inDays(1) },
      { resource: lab, dueAt: inDays(2) },
      {
        resource: {
          ...sheet,
          id: "preview-sheet-2",
          title: "Graph traversal and shortest paths",
        },
        dueAt: inDays(4),
      },
      {
        resource: {
          ...lab,
          id: "preview-lab-2",
          title: "Virtual memory and page replacement",
        },
        dueAt: inDays(6),
      },
    ],
    classActivity: [
      sheet,
      lecture,
      pastPaper,
      lab,
      {
        ...lecture,
        id: "preview-lecture-2",
        title: "Eigenvalues, eigenvectors, and diagonalization",
      },
    ].map((resource, index) => ({
      id: `preview-event-${index}`,
      resource,
      change: index === 1 ? "updated" : "new",
      occurredAt: inDays(-index),
    })),
  };
}

export function searchOverviewPreview({
  query,
  kind,
  courseId,
}: ResourceSearchFilters) {
  const { continuing, dueSoon, classActivity } = getOverviewPreview();
  const resources = new Map(
    [...continuing, ...dueSoon, ...classActivity].map(({ resource }) => [
      resource.id,
      resource,
    ]),
  );
  const items = Array.from(resources.values()).filter(
    (resource) =>
      resource.title.toLowerCase().includes(query.toLowerCase()) &&
      (!kind || resource.kind === kind) &&
      !courseId,
  );
  items.sort((left, right) => left.title.localeCompare(right.title));
  return { items, hasMore: false };
}
