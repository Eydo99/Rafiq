import type {
  SheetLabDto,
  SheetLabFilters,
  SheetLabListResponseDto,
} from "../../../../models/interfaces/resources.dto";

export function getSheetsLabsPreview(
  filters?: SheetLabFilters,
): SheetLabListResponseDto {
  const inDays = (days: number) =>
    new Date(Date.now() + days * 86_400_000).toISOString();

  const items: SheetLabDto[] = [
    {
      id: "preview-sheet",
      kind: "sheet",
      title: "Dynamic programming and recurrence relations",
      courseName: "Design and Analysis of Algorithms",
      dueAt: inDays(1),
      resourceUrl: "https://example.com/",
      submissionUrl: "https://example.com/",
      submissionStatus: "unsubmitted",
      submittedAt: null,
    },
    {
      id: "preview-lab",
      kind: "lab",
      title: "Process scheduling and concurrency",
      courseName: "Operating Systems",
      dueAt: inDays(2),
      resourceUrl: "https://example.com/",
      submissionUrl: "https://example.com/",
      submissionLabel: "MS Teams",
      submissionStatus: "submitted",
      submittedAt: inDays(-1),
    },
    {
      id: "preview-sheet-2",
      kind: "sheet",
      title: "Graph traversal and shortest paths",
      courseName: "Design and Analysis of Algorithms",
      dueAt: inDays(4),
      resourceUrl: "https://example.com/",
      submissionUrl: null,
      submissionStatus: "submitted",
      submittedAt: inDays(0),
    },
    {
      id: "preview-lab-2",
      kind: "lab",
      title: "Virtual memory and page replacement",
      courseName: "Operating Systems",
      dueAt: null,
      resourceUrl: null,
      submissionUrl: null,
      submissionStatus: "unsubmitted",
      submittedAt: null,
    },
  ];

  if (!filters) return { items };

  const query = filters.query.toLowerCase();
  return {
    items: items.filter(
      (item) =>
        item.title.toLowerCase().includes(query) &&
        (!filters.kind || item.kind === filters.kind) &&
        (!filters.submissionStatus ||
          item.submissionStatus === filters.submissionStatus) &&
        !filters.courseId,
    ),
  };
}
