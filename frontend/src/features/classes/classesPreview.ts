import type {
  ClassCardDto,
  ClassDetailDto,
  CourseCatalogItemDto,
} from "../../models/interfaces/classes.dto";

export const previewClasses: ReadonlyArray<ClassCardDto> = [
  {
    id: "course-algo",
    name: "Algorithms & Data Structures",
    code: "CSE301",
    academicLevel: 3,
    bylawsYear: 2023,
    semester: "Fall",
    academicYear: "2026/2027",
    status: "active",
    description:
      "Design and analysis of graph algorithms, dynamic programming, greedy methods, and amortized complexity.",
    lecturerName: "Dr. Nadia Hassan",
    teachingAssistants: ["Eng. Omar Adel", "Eng. Salma Tarek"],
    groupNumber: 2,
    isPinned: true,
    resourceCount: 8,
    latestUpdate: {
      id: "ann-1",
      kind: "announcement",
      title: "Midterm hall assignments published",
      detail: "Hall B & Hall C seats are posted before Thursday's exam.",
      isImportant: true,
      occurredAt: "2026-12-15T10:30:00Z",
    },
    nextDeadline: {
      id: "res-sheet-1",
      kind: "sheet",
      title: "Sheet 4 — Shortest Paths",
      dueAt: "2026-12-20T21:59:00Z",
      resourceUrl: null,
      submissionUrl: null,
      submissionStatus: "unsubmitted",
    },
  },
  {
    id: "course-os",
    name: "Operating Systems",
    code: "CSE312",
    academicLevel: 3,
    bylawsYear: 2023,
    semester: "Spring",
    academicYear: "2026/2027",
    status: "upcoming",
    description:
      "Processes, threads, CPU scheduling, synchronization primitives, virtual memory, and file systems.",
    lecturerName: "Dr. Karim Mansour",
    teachingAssistants: ["Eng. Huda Nabil"],
    groupNumber: 1,
    isPinned: false,
    resourceCount: 3,
    latestUpdate: {
      id: "res-upd-2",
      kind: "resource",
      title: "Course Syllabus & Lab Guide",
      detail: "lecture:new",
      isImportant: false,
      occurredAt: "2026-12-10T14:00:00Z",
    },
    nextDeadline: null,
  },
  {
    id: "course-db",
    name: "Database Systems",
    code: "CSE221",
    academicLevel: 2,
    bylawsYear: 2023,
    semester: "Spring",
    academicYear: "2025/2026",
    status: "completed",
    description:
      "Relational algebra, SQL, normalization, indexing, query optimization, and transactions.",
    lecturerName: "Dr. Mona El-Sayed",
    teachingAssistants: ["Eng. Youssef Sami", "Eng. Rana Sherif"],
    groupNumber: 4,
    isPinned: false,
    resourceCount: 12,
    latestUpdate: null,
    nextDeadline: null,
  },
];

export function getPreviewClassDetail(courseId: string): ClassDetailDto | null {
  const course = previewClasses.find((item) => item.id === courseId);
  if (!course) return null;
  return {
    course,
    createdAt: "2026-09-01T08:00:00Z",
    admins: [
      {
        userId: "admin-1",
        username: "ahmed_leader",
        roleLabel: "Class Leader",
      },
      { userId: "admin-2", username: "mariam_ta", roleLabel: "Course Admin" },
    ],
    announcements:
      course.latestUpdate?.kind === "announcement"
        ? [
            {
              id: "ann-1",
              title: course.latestUpdate.title,
              body: course.latestUpdate.detail ?? "",
              isImportant: course.latestUpdate.isImportant,
              authorName: "ahmed_leader",
              createdAt: course.latestUpdate.occurredAt,
            },
          ]
        : [],
    recentActivity: [
      {
        id: "act-1",
        resourceId: "res-1",
        kind: "lecture",
        title: "Lecture 7 — Dynamic Programming",
        change: "new",
        resourceUrl: null,
        occurredAt: "2026-12-14T16:00:00Z",
      },
    ],
    upcomingEvents: course.nextDeadline ? [course.nextDeadline] : [],
  };
}

export const previewCatalog: ReadonlyArray<CourseCatalogItemDto> = [
  ...previewClasses.map((course) => ({
    id: course.id,
    name: course.name,
    code: course.code,
    academicLevel: course.academicLevel,
    bylawsYear: course.bylawsYear,
    semester: course.semester,
    academicYear: course.academicYear,
    status: course.status,
    description: course.description,
    lecturerName: course.lecturerName,
    teachingAssistants: course.teachingAssistants,
    resourceCount: course.resourceCount,
    enrollmentStatus: "enrolled" as const,
    requestId: null,
    requestedAt: null,
    rejectionReason: null,
  })),
  {
    id: "course-compilers",
    name: "Introduction to Compilers",
    code: "CSE421",
    academicLevel: 4,
    bylawsYear: 2023,
    semester: "Fall",
    academicYear: "2026/2027",
    status: "active",
    description: "Lexical analysis, parsing, semantic analysis, and codegen.",
    lecturerName: "Dr. Tarek Fathy",
    teachingAssistants: ["Eng. Nourhan"],
    resourceCount: 6,
    enrollmentStatus: "none",
    requestId: null,
    requestedAt: null,
    rejectionReason: null,
  },
];
