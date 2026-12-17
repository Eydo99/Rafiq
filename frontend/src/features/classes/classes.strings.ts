import type { SupportedLocale } from "../../config/env.config";
import type { CourseStatus } from "../../models/interfaces/classes.dto";
import type { ResourceKind } from "../../models/interfaces/resources.dto";

export interface ClassesStrings {
  readonly pageTitle: string;
  readonly pageSubtitle: string;
  readonly searchPlaceholder: string;
  readonly searchLabel: string;
  readonly statusFilterLabel: string;
  readonly semesterFilterLabel: string;
  readonly sortLabel: string;
  readonly pinnedOnly: string;
  readonly allStatuses: string;
  readonly allSemesters: string;
  readonly statuses: Record<CourseStatus, string>;
  readonly sortOptions: {
    readonly pinned: string;
    readonly nameAsc: string;
    readonly nameDesc: string;
    readonly code: string;
    readonly recent: string;
  };
  readonly clearFilters: string;
  readonly pinCourse: string;
  readonly unpinCourse: string;
  readonly pinnedBadge: string;
  readonly pinError: string;
  readonly lecturerLabel: string;
  readonly tasLabel: string;
  readonly notAssigned: string;
  readonly recentUpdateLabel: string;
  readonly importantNotice: string;
  readonly upcomingDeadlineLabel: string;
  readonly openClass: string;
  readonly resourceCount: (count: number) => string;
  readonly loadingClasses: string;
  readonly loadError: string;
  readonly retry: string;
  readonly emptyEnrolled: string;
  readonly emptyFiltered: string;
  readonly backToClasses: string;
  readonly loadingClass: string;
  readonly classNotFound: string;
  readonly tabs: {
    readonly overview: string;
    readonly resources: string;
    readonly about: string;
  };
  readonly overview: {
    readonly descriptionHeading: string;
    readonly noDescription: string;
    readonly staffHeading: string;
    readonly adminsLabel: string;
    readonly noAdmins: string;
    readonly announcementsHeading: string;
    readonly noAnnouncements: string;
    readonly activityHeading: string;
    readonly noActivity: string;
    readonly eventsHeading: string;
    readonly noEvents: string;
    readonly activityNew: string;
    readonly activityUpdated: string;
    readonly submitted: string;
    readonly unsubmitted: string;
    readonly openResource: string;
    readonly postedBy: (name: string) => string;
  };
  readonly resources: {
    readonly menuLabel: string;
    readonly lectures: string;
    readonly sheets: string;
    readonly assignments: string;
    readonly exams: string;
    readonly references: string;
    readonly submissionStatus: string;
    readonly anyStatus: string;
    readonly submitted: string;
    readonly unsubmitted: string;
    readonly clear: string;
    readonly loading: string;
    readonly loadError: string;
    readonly empty: {
      readonly lectures: string;
      readonly sheets: string;
      readonly assignments: string;
      readonly exams: string;
      readonly references: string;
    };
    readonly kinds: Record<ResourceKind, string>;
  };
  readonly about: {
    readonly descriptionHeading: string;
    readonly academicHeading: string;
    readonly staffHeading: string;
    readonly codeLabel: string;
    readonly semesterLabel: string;
    readonly academicYearLabel: string;
    readonly levelLabel: string;
    readonly bylawsYearLabel: string;
    readonly groupLabel: string;
    readonly statusLabel: string;
    readonly resourcesLabel: string;
    readonly notSpecified: string;
    readonly levelValue: (level: number) => string;
    readonly groupValue: (group: number) => string;
  };
}

const en: ClassesStrings = {
  pageTitle: "Classes",
  pageSubtitle:
    "Your enrolled university courses, updates, and study workspaces.",
  searchPlaceholder: "Search by course name, code, lecturer, or TA…",
  searchLabel: "Search classes",
  statusFilterLabel: "Status",
  semesterFilterLabel: "Semester",
  sortLabel: "Sort by",
  pinnedOnly: "Pinned only",
  allStatuses: "All statuses",
  allSemesters: "All semesters",
  statuses: {
    active: "Active",
    upcoming: "Upcoming",
    completed: "Completed",
    archived: "Archived",
  },
  sortOptions: {
    pinned: "Pinned first",
    nameAsc: "Name (A–Z)",
    nameDesc: "Name (Z–A)",
    code: "Course code",
    recent: "Recent activity",
  },
  clearFilters: "Clear filters",
  pinCourse: "Pin course",
  unpinCourse: "Unpin course",
  pinnedBadge: "Pinned",
  pinError: "Could not update pinned state. Please try again.",
  lecturerLabel: "Lecturer",
  tasLabel: "Teaching assistants",
  notAssigned: "Not assigned yet",
  recentUpdateLabel: "Recent update",
  importantNotice: "Important",
  upcomingDeadlineLabel: "Next deadline",
  openClass: "Open workspace",
  resourceCount: (n) => `${n} ${n === 1 ? "resource" : "resources"}`,
  loadingClasses: "Loading your classes…",
  loadError: "Unable to load your classes right now.",
  retry: "Try again",
  emptyEnrolled: "You are not enrolled in any courses yet.",
  emptyFiltered: "No enrolled courses match your current search or filters.",
  backToClasses: "Back to Classes",
  loadingClass: "Loading class workspace…",
  classNotFound: "This class could not be found or you are not enrolled in it.",
  tabs: {
    overview: "Overview",
    resources: "Resources",
    about: "About",
  },
  overview: {
    descriptionHeading: "Course overview",
    noDescription: "No course description has been added yet.",
    staffHeading: "Teaching team & class admins",
    adminsLabel: "Assigned class admins",
    noAdmins: "No class admins assigned yet.",
    announcementsHeading: "Announcements & notices",
    noAnnouncements: "No announcements posted yet.",
    activityHeading: "Recent class activity",
    noActivity: "No recent resource activity in this course.",
    eventsHeading: "Upcoming academic events",
    noEvents: "No upcoming deadlines or events for this course.",
    activityNew: "New",
    activityUpdated: "Updated",
    submitted: "Submitted",
    unsubmitted: "Unsubmitted",
    openResource: "Open",
    postedBy: (name) => `Posted by ${name}`,
  },
  resources: {
    menuLabel: "Resource categories",
    lectures: "Lectures",
    sheets: "Sheets",
    assignments: "Assignments",
    exams: "Exams",
    references: "References",
    submissionStatus: "Submission status",
    anyStatus: "Any status",
    submitted: "Submitted",
    unsubmitted: "Unsubmitted",
    clear: "Clear filter",
    loading: "Loading resources…",
    loadError: "No resources to show right now.",
    empty: {
      lectures: "No lectures in this class yet.",
      sheets: "No sheets in this class yet.",
      assignments: "No assignments in this class yet.",
      exams: "No exams or past papers in this class yet.",
      references: "No references in this class yet.",
    },
    kinds: {
      sheet: "Sheet",
      lab: "Lab",
      lecture: "Lecture",
      reference: "Reference",
      exam: "Exam",
      "past-paper": "Past paper",
    },
  },
  about: {
    descriptionHeading: "Course description",
    academicHeading: "Academic information",
    staffHeading: "Instructional staff",
    codeLabel: "Course code",
    semesterLabel: "Semester",
    academicYearLabel: "Academic year",
    levelLabel: "Academic level",
    bylawsYearLabel: "Bylaws year",
    groupLabel: "Your group",
    statusLabel: "Course status",
    resourcesLabel: "Available resources",
    notSpecified: "Not specified",
    levelValue: (level) => `Level ${level}`,
    groupValue: (group) => `Group ${group}`,
  },
};

const ar: ClassesStrings = {
  pageTitle: "الصفوف الدراسية",
  pageSubtitle: "المقررات المسجلة وتحديثاتها ومساحة المذاكرة الخاصة بكل مقرر.",
  searchPlaceholder: "ابحث باسم المقرر أو الكود أو المحاضر أو المعيد…",
  searchLabel: "ابحث في الصفوف",
  statusFilterLabel: "الحالة",
  semesterFilterLabel: "الفصل الدراسي",
  sortLabel: "ترتيب حسب",
  pinnedOnly: "المثبتة فقط",
  allStatuses: "كل الحالات",
  allSemesters: "كل الفصول",
  statuses: {
    active: "نشط",
    upcoming: "قادم",
    completed: "مكتمل",
    archived: "مؤرشف",
  },
  sortOptions: {
    pinned: "المثبتة أولاً",
    nameAsc: "الاسم (أ–ي)",
    nameDesc: "الاسم (ي–أ)",
    code: "كود المقرر",
    recent: "أحدث نشاط",
  },
  clearFilters: "مسح الفلاتر",
  pinCourse: "تثبيت المقرر",
  unpinCourse: "إلغاء تثبيت المقرر",
  pinnedBadge: "مثبت",
  pinError: "تعذّر تحديث حالة التثبيت. حاول مرة أخرى.",
  lecturerLabel: "أستاذ المادة",
  tasLabel: "الهيئة المعاونة",
  notAssigned: "غير محدد بعد",
  recentUpdateLabel: "آخر تحديث",
  importantNotice: "مهم",
  upcomingDeadlineLabel: "الموعد القادم",
  openClass: "فتح المساحة",
  resourceCount: (n) => `${n} ${n === 1 ? "ملف" : "ملفات"}`,
  loadingClasses: "جارٍ تحميل صفوفك الدراسية…",
  loadError: "تعذّر تحميل الصفوف الدراسية الآن.",
  retry: "إعادة المحاولة",
  emptyEnrolled: "لست مسجلاً في أي مقررات بعد.",
  emptyFiltered: "لا توجد مقررات تطابق البحث أو الفلاتر الحالية.",
  backToClasses: "العودة إلى الصفوف",
  loadingClass: "جارٍ تحميل مساحة المقرر…",
  classNotFound: "تعذّر العثور على هذا المقرر أو لست مسجلاً فيه.",
  tabs: {
    overview: "نظرة عامة",
    resources: "المصادر",
    about: "عن المقرر",
  },
  overview: {
    descriptionHeading: "نبذة عن المقرر",
    noDescription: "لم تتم إضافة وصف للمقرر بعد.",
    staffHeading: "هيئة التدريس ومسؤولو الصف",
    adminsLabel: "مسؤولو الصف المعينون",
    noAdmins: "لا يوجد مسؤولو صف معينون بعد.",
    announcementsHeading: "الإعلانات والتنبيهات المهمة",
    noAnnouncements: "لا توجد إعلانات منشورة بعد.",
    activityHeading: "أحدث نشاط في المقرر",
    noActivity: "لا يوجد نشاط حديث للمصادر في هذا المقرر.",
    eventsHeading: "الأحداث والمواعيد الأكاديمية القادمة",
    noEvents: "لا توجد مواعيد تسليم قادمة لهذا المقرر.",
    activityNew: "جديد",
    activityUpdated: "محدّث",
    submitted: "تم التسليم",
    unsubmitted: "لم يُسلّم",
    openResource: "فتح",
    postedBy: (name) => `نشر بواسطة ${name}`,
  },
  resources: {
    menuLabel: "تصنيفات المصادر",
    lectures: "المحاضرات",
    sheets: "الشيتات",
    assignments: "التكليفات",
    exams: "الامتحانات",
    references: "المراجع",
    submissionStatus: "حالة التسليم",
    anyStatus: "كل الحالات",
    submitted: "تم التسليم",
    unsubmitted: "لم يُسلّم",
    clear: "مسح الفلتر",
    loading: "جارٍ تحميل المصادر…",
    loadError: "لا توجد مصادر للعرض الآن.",
    empty: {
      lectures: "لا توجد محاضرات في هذا المقرر بعد.",
      sheets: "لا توجد شيتات في هذا المقرر بعد.",
      assignments: "لا توجد تكليفات في هذا المقرر بعد.",
      exams: "لا توجد امتحانات أو امتحانات سابقة في هذا المقرر بعد.",
      references: "لا توجد مراجع في هذا المقرر بعد.",
    },
    kinds: {
      sheet: "شيت",
      lab: "معمل",
      lecture: "محاضرة",
      reference: "مرجع",
      exam: "امتحان",
      "past-paper": "امتحان سابق",
    },
  },
  about: {
    descriptionHeading: "وصف المقرر",
    academicHeading: "المعلومات الأكاديمية",
    staffHeading: "هيئة التدريس",
    codeLabel: "كود المقرر",
    semesterLabel: "الفصل الدراسي",
    academicYearLabel: "العام الأكاديمي",
    levelLabel: "المستوى الدراسي",
    bylawsYearLabel: "لائحة عام",
    groupLabel: "مجموعتك",
    statusLabel: "حالة المقرر",
    resourcesLabel: "المصادر المتاحة",
    notSpecified: "غير محدد",
    levelValue: (level) => `المستوى ${level}`,
    groupValue: (group) => `مجموعة ${group}`,
  },
};

export function getClassesStrings(locale: SupportedLocale): ClassesStrings {
  return locale === "ar" ? ar : en;
}

export function formatClassDate(
  iso: string,
  locale: SupportedLocale,
  withTime = false,
): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return "—";
  const intl = locale === "ar" ? "ar-EG-u-nu-latn" : "en-GB";
  return new Intl.DateTimeFormat(intl, {
    dateStyle: "medium",
    ...(withTime ? { timeStyle: "short" } : {}),
  }).format(date);
}
