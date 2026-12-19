import type { ClassCardDto } from "../../models/interfaces/classes.dto";
import { availableSemesters, filterAndSortClasses } from "./classesFilterSort";

function makeCourse(overrides: Partial<ClassCardDto>): ClassCardDto {
  return {
    id: "id-1",
    name: "Algorithms",
    code: "CSE301",
    academicLevel: 3,
    bylawsYear: 2023,
    semester: "Fall",
    academicYear: "2026/2027",
    status: "active",
    description: null,
    lecturerName: "Dr. Nadia",
    teachingAssistants: ["Eng. Omar"],
    groupNumber: 1,
    isPinned: false,
    resourceCount: 3,
    latestUpdate: null,
    nextDeadline: null,
    ...overrides,
  };
}

const sampleCourses: ReadonlyArray<ClassCardDto> = [
  makeCourse({
    id: "c1",
    name: "Operating Systems",
    code: "CSE312",
    status: "upcoming",
    semester: "Spring",
    lecturerName: "Dr. Karim",
    teachingAssistants: ["Eng. Huda"],
    isPinned: false,
    latestUpdate: {
      id: "u1",
      kind: "resource",
      title: "Syllabus",
      detail: null,
      isImportant: false,
      occurredAt: "2026-12-12T10:00:00Z",
    },
  }),
  makeCourse({
    id: "c2",
    name: "Algorithms",
    code: "CSE301",
    status: "active",
    semester: "Fall",
    lecturerName: "Dr. Nadia",
    teachingAssistants: ["Eng. Omar", "Eng. Salma"],
    isPinned: true,
    latestUpdate: {
      id: "u2",
      kind: "announcement",
      title: "Midterm Room",
      detail: "Hall B",
      isImportant: true,
      occurredAt: "2026-12-15T10:00:00Z",
    },
  }),
  makeCourse({
    id: "c3",
    name: "Databases",
    code: "CSE221",
    status: "completed",
    semester: "Fall",
    lecturerName: "Dr. Mona",
    teachingAssistants: [],
    isPinned: false,
  }),
];

describe("classesFilterSort", () => {
  it("extracts sorted unique semesters", () => {
    expect(availableSemesters(sampleCourses)).toEqual(["Fall", "Spring"]);
  });

  it("filters by query across name, code, lecturer, and TAs", () => {
    expect(
      filterAndSortClasses(sampleCourses, {
        query: "salma",
        status: "",
        semester: "",
        pinnedOnly: false,
        sort: "pinned",
      }).map((c) => c.id),
    ).toEqual(["c2"]);

    expect(
      filterAndSortClasses(sampleCourses, {
        query: "CSE312",
        status: "",
        semester: "",
        pinnedOnly: false,
        sort: "pinned",
      }).map((c) => c.id),
    ).toEqual(["c1"]);
  });

  it("filters by status, semester, and pinnedOnly", () => {
    expect(
      filterAndSortClasses(sampleCourses, {
        query: "",
        status: "completed",
        semester: "",
        pinnedOnly: false,
        sort: "pinned",
      }).map((c) => c.id),
    ).toEqual(["c3"]);

    expect(
      filterAndSortClasses(sampleCourses, {
        query: "",
        status: "",
        semester: "Fall",
        pinnedOnly: true,
        sort: "pinned",
      }).map((c) => c.id),
    ).toEqual(["c2"]);
  });

  it("sorts by pinned, name, code, and recent activity", () => {
    const byPinned = filterAndSortClasses(sampleCourses, {
      query: "",
      status: "",
      semester: "",
      pinnedOnly: false,
      sort: "pinned",
    }).map((c) => c.id);
    expect(byPinned).toEqual(["c2", "c1", "c3"]);

    const byCode = filterAndSortClasses(sampleCourses, {
      query: "",
      status: "",
      semester: "",
      pinnedOnly: false,
      sort: "code",
    }).map((c) => c.id);
    expect(byCode).toEqual(["c3", "c2", "c1"]);

    const byRecent = filterAndSortClasses(sampleCourses, {
      query: "",
      status: "",
      semester: "",
      pinnedOnly: false,
      sort: "recent",
    }).map((c) => c.id);
    expect(byRecent).toEqual(["c2", "c1", "c3"]);
  });
});
