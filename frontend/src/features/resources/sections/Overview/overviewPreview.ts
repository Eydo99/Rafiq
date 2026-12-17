import type {
  OverviewFilters,
  ResourceOverviewResponseDto,
  ResourceSearchFilters,
  ResourceSummaryDto,
} from "../../../../models/interfaces/resources.dto";

const networksCourseId = "preview-course-networks";
const mathCourseId = "preview-course-math";
const progCourseId = "preview-course-prog";

const sheet4 = {
  id: "preview-sheet-4",
  kind: "sheet",
  title: "Sheet 4 · IP addressing & subnetting",
  courseName: "Computer Networks",
} as const;

const lecture8 = {
  id: "preview-lecture-8",
  kind: "lecture",
  title: "Lecture 8 · Second-order differential equations",
  courseName: "Mathematics II",
} as const;

const sheet2Overdue = {
  id: "preview-sheet-2",
  kind: "sheet",
  title: "Sheet 2 · First-order differential equations",
  courseName: "Mathematics II",
} as const;

const sheet3Math = {
  id: "preview-sheet-3",
  kind: "sheet",
  title: "Sheet 3 · Differential equations",
  courseName: "Mathematics II",
} as const;

const lab2Prog = {
  id: "preview-lab-2",
  kind: "lab",
  title: "Lab 2 · Trees and traversal",
  courseName: "Programming II",
} as const;

const lecture3Net: ResourceSummaryDto = {
  id: "preview-lecture-3",
  kind: "lecture",
  title: "Lecture 3 · How routers forward packets",
  courseName: "Computer Networks",
};

const courseIdByName: Record<string, string> = {
  "Computer Networks": networksCourseId,
  "Mathematics II": mathCourseId,
  "Programming II": progCourseId,
};

export function getOverviewPreview(
  filters?: OverviewFilters,
): ResourceOverviewResponseDto {
  const inDays = (days: number) =>
    new Date(Date.now() + days * 86_400_000).toISOString();
  const tenMinAgo = new Date(Date.now() - 10 * 60_000).toISOString();
  const selectedCourse = filters?.courseId || "";
  const matchesCourse = (courseName: string) =>
    !selectedCourse || courseIdByName[courseName] === selectedCourse;

  const updates = [
    {
      id: "preview-event-0",
      resource: sheet4,
      change: "new" as const,
      occurredAt: tenMinAgo,
    },
    {
      id: "preview-event-1",
      resource: lecture3Net,
      change: "new" as const,
      occurredAt: inDays(-1),
    },
    {
      id: "preview-event-2",
      resource: sheet3Math,
      change: "updated" as const,
      occurredAt: inDays(-2),
    },
    {
      id: "preview-event-3",
      resource: lab2Prog,
      change: "new" as const,
      occurredAt: inDays(-3),
    },
  ].filter((item) => matchesCourse(item.resource.courseName));

  return {
    displayName: "Youssef",
    scope: filters?.scope ?? "class",
    courseId: selectedCourse || null,
    canModerateHelp: false,
    lastClassUpdateAt: tenMinAgo,
    continuing: [
      {
        resource: sheet4,
        position: { kind: "problem" as const, current: 3, total: 10 },
        progressPercent: 32,
      },
      {
        resource: lecture8,
        position: { kind: "page" as const, current: 17, total: 28 },
        progressPercent: 61,
      },
    ].filter((item) => matchesCourse(item.resource.courseName)),
    dueSoon: [
      { resource: sheet2Overdue, dueAt: inDays(-2), overdue: true },
      { resource: sheet4, dueAt: inDays(3), overdue: false },
      { resource: sheet3Math, dueAt: inDays(5), overdue: false },
      { resource: lab2Prog, dueAt: inDays(7), overdue: false },
    ].filter((item) => matchesCourse(item.resource.courseName)),
    courses: [
      {
        id: networksCourseId,
        code: "CSE 331",
        name: "Computer Networks",
        lecturesOpened: 2,
        lecturesTotal: 3,
        sheetsLabsToDo: 4,
        nextDue: {
          resourceId: sheet4.id,
          title: "Sheet 4",
          dueAt: inDays(3),
        },
      },
      {
        id: mathCourseId,
        code: "MATH 204",
        name: "Mathematics II",
        lecturesOpened: 2,
        lecturesTotal: 2,
        sheetsLabsToDo: 2,
        nextDue: {
          resourceId: sheet3Math.id,
          title: "Sheet 3",
          dueAt: inDays(5),
        },
      },
      {
        id: progCourseId,
        code: "CSE 212",
        name: "Programming II",
        lecturesOpened: 1,
        lecturesTotal: 2,
        sheetsLabsToDo: 2,
        nextDue: {
          resourceId: lab2Prog.id,
          title: "Lab 2",
          dueAt: inDays(7),
        },
      },
    ].filter((c) => !selectedCourse || c.id === selectedCourse),
    classUpdates: updates,
    classActivity: updates,
    classmateHelp: [
      {
        id: "preview-help-1",
        resourceId: sheet4.id,
        resourceKind: "sheet" as const,
        resourceTitle: "Sheet 4",
        courseId: networksCourseId,
        courseName: "Computer Networks",
        authorName: "Mariam Adel",
        authoredByViewer: false,
        title: "Subnet masks, step by step",
        category: "explanation" as const,
        body: "Convert the prefix length /n into binary ones, find the block size 2^(32-n), and align network boundaries before listing usable host addresses.",
        resourceUrl: null,
        status: "approved" as const,
        helpfulCount: 12,
        viewerHelped: false,
        dueAt: inDays(3),
        createdAt: inDays(-1),
      },
      {
        id: "preview-help-2",
        resourceId: sheet3Math.id,
        resourceKind: "sheet" as const,
        resourceTitle: "Sheet 3",
        courseId: mathCourseId,
        courseName: "Mathematics II",
        authorName: "Omar Hassan",
        authoredByViewer: false,
        title: "A worked example for resonance",
        category: "similar-example" as const,
        body: "When the driving frequency matches the natural frequency of an undamped oscillator, multiply the particular trial function by t.",
        resourceUrl: null,
        status: "approved" as const,
        helpfulCount: 8,
        viewerHelped: true,
        dueAt: inDays(5),
        createdAt: inDays(-2),
      },
      {
        id: "preview-help-3",
        resourceId: lab2Prog.id,
        resourceKind: "lab" as const,
        resourceTitle: "Lab 2",
        courseId: progCourseId,
        courseName: "Programming II",
        authorName: "Nour Samir",
        authoredByViewer: false,
        title: "Three tree traversal mix-ups",
        category: "common-mistakes" as const,
        body: "Double-check base cases on null children before pushing to your result vector in post-order vs in-order traversal.",
        resourceUrl: null,
        status: "approved" as const,
        helpfulCount: 6,
        viewerHelped: false,
        dueAt: inDays(7),
        createdAt: inDays(-2),
      },
    ].filter((item) => matchesCourse(item.courseName)),
    pendingClassmateHelp: [],
  };
}

export function searchOverviewPreview({
  query,
  kind,
  courseId,
}: ResourceSearchFilters) {
  const { continuing, dueSoon, classActivity } = getOverviewPreview({
    courseId,
  });
  const resources = new Map(
    [...continuing, ...dueSoon, ...classActivity].map(({ resource }) => [
      resource.id,
      resource,
    ]),
  );
  const items = Array.from(resources.values()).filter(
    (resource) =>
      resource.title.toLowerCase().includes(query.toLowerCase()) &&
      (!kind || resource.kind === kind),
  );
  items.sort((left, right) => left.title.localeCompare(right.title));
  return { items, hasMore: false };
}
