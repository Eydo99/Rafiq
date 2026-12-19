import type {
  ResourceKind,
  SavedLibraryDto,
} from "../../../../models/interfaces/resources.dto";

const samples: ReadonlyArray<
  readonly [ResourceKind, string, string, string | null]
> = [
  [
    "sheet",
    "Dynamic programming and recurrence relations",
    "Algorithms",
    "exam-prep",
  ],
  ["lab", "Process scheduling and concurrency", "Operating Systems", null],
  [
    "lecture",
    "Second-order differential equations",
    "Mathematics",
    "exam-prep",
  ],
  ["reference", "Discrete mathematics reading guide", "Mathematics", "reading"],
  ["exam", "Practice midterm", "Algorithms", null],
  ["past-paper", "Final exam, spring semester", "Mathematics", "exam-prep"],
];

export const previewLibrary: SavedLibraryDto = {
  folders: [
    { id: "exam-prep", name: "Exam prep" },
    { id: "reading", name: "Reading list" },
  ],
  items: samples.map(([kind, title, courseName, folderId]) => ({
    id: `sample-bookmark-${kind}`,
    resource: { id: `sample-resource-${kind}`, kind, title, courseName },
    folderId,
    courseId: null,
    openUrl: null,
  })),
};
