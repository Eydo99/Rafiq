import type { SupportedLocale } from "../../../../config/env.config";
import type {
  ClassmateHelpCategory,
  ClassmateHelpStatus,
  ResourceKind,
  ResourceResumeDto,
  ResourceSummaryDto,
} from "../../../../models/interfaces/resources.dto";

export interface OverviewCopy {
  readonly subtitle: string;
  readonly privacyNote: string;
  readonly fallbackHeading: string;
  readonly courseFilterLabel: string;
  readonly allCoursesOption: string;
  readonly scopeGroupLabel: string;
  readonly scopeClass: string;
  readonly scopeMine: string;
  readonly retry: string;

  readonly continueHeading: string;
  readonly continueLoading: string;
  readonly continueEmpty: string;
  readonly continueError: string;
  readonly resumeButton: string;
  readonly resumeAria: (title: string) => string;
  readonly progressAria: (title: string) => string;

  readonly dueHeading: string;
  readonly dueLoading: string;
  readonly dueEmpty: string;
  readonly dueError: string;
  readonly overdueBadge: string;

  readonly coursesHeading: string;
  readonly coursesLoading: string;
  readonly coursesEmpty: string;
  readonly coursesError: string;
  readonly lecturesLabel: string;
  readonly lecturesValue: (opened: number, total: number) => string;
  readonly sheetsLabsLabel: string;
  readonly toDoValue: (count: number) => string;
  readonly nextDueLabel: string;
  readonly noUpcomingDeadlines: string;

  readonly updatesHeading: string;
  readonly updatesLoading: string;
  readonly updatesEmpty: string;
  readonly updatesError: string;
  readonly badgeNew: string;
  readonly badgeUpdated: string;

  readonly helpHeading: string;
  readonly helpLoading: string;
  readonly helpEmpty: string;
  readonly helpMineEmpty: string;
  readonly helpError: string;
  readonly contributeButton: string;
  readonly cancelContribute: string;
  readonly linkedAssignmentLabel: string;
  readonly chooseAssignmentOption: string;
  readonly categoryLabel: string;
  readonly helpTitleLabel: string;
  readonly helpTitlePlaceholder: string;
  readonly helpBodyLabel: string;
  readonly helpBodyPlaceholder: string;
  readonly helpLinkLabel: string;
  readonly helpLinkPlaceholder: string;
  readonly noSolutionsConfirmLabel: string;
  readonly submitContribution: string;
  readonly submittingContribution: string;
  readonly contributionSubmittedNotice: string;
  readonly contributionFailedNotice: string;
  readonly helpedMeLabel: (count: number) => string;
  readonly openReferenceLink: string;
  readonly pendingQueueHeading: (count: number) => string;
  readonly approveButton: string;
  readonly rejectButton: string;

  readonly footerUpdatedAgo: (relative: string) => string;
  readonly footerReportFile: string;
  readonly footerCopyright: string;
  readonly footerHelp: string;
  readonly footerDialogClose: string;
  readonly footerDialogBodies: {
    readonly report: string;
    readonly copyright: string;
    readonly help: string;
  };
}

const EN_COPY: OverviewCopy = {
  subtitle: "Pick one thing. Start with five minutes.",
  privacyNote: "Your notes and solutions are private",
  fallbackHeading: "Resources",
  courseFilterLabel: "Filter by course",
  allCoursesOption: "All courses",
  scopeGroupLabel: "Resource scope",
  scopeClass: "Class",
  scopeMine: "Mine",
  retry: "Retry",

  continueHeading: "Continue where you left off",
  continueLoading: "Checking your progress…",
  continueEmpty: "No recent study activity to show.",
  continueError: "No recent study activity to show.",
  resumeButton: "Resume",
  resumeAria: (title) => `Resume ${title}`,
  progressAria: (title) => `Progress for ${title}`,

  dueHeading: "Due soon",
  dueLoading: "Checking upcoming deadlines…",
  dueEmpty: "You’re all caught up.",
  dueError: "No upcoming deadlines to show.",
  overdueBadge: "Overdue",

  coursesHeading: "Your courses",
  coursesLoading: "Loading your courses…",
  coursesEmpty: "No enrolled courses to show yet.",
  coursesError: "Could not load course summaries right now.",
  lecturesLabel: "Lectures:",
  lecturesValue: (opened, total) => `${opened} of ${total} opened`,
  sheetsLabsLabel: "Sheets & labs:",
  toDoValue: (count) => `${count} to do`,
  nextDueLabel: "Next due:",
  noUpcomingDeadlines: "No upcoming deadlines",

  updatesHeading: "New from your class",
  updatesLoading: "Checking for class updates…",
  updatesEmpty: "No class updates to show.",
  updatesError: "No class updates to show.",
  badgeNew: "New",
  badgeUpdated: "Updated",

  helpHeading: "From your classmates",
  helpLoading: "Loading classmate notes…",
  helpEmpty: "No approved classmate tips yet. Share the first helpful note!",
  helpMineEmpty: "You haven’t submitted or voted on classmate help yet.",
  helpError: "No classmate tips to show right now.",
  contributeButton: "+ Contribute",
  cancelContribute: "Cancel",
  linkedAssignmentLabel: "Linked sheet or lab",
  chooseAssignmentOption: "Select a sheet or lab",
  categoryLabel: "Type of help",
  helpTitleLabel: "Title",
  helpTitlePlaceholder: "e.g. Subnet masks, step by step",
  helpBodyLabel: "Your walkthrough or tip",
  helpBodyPlaceholder:
    "Explain the concept, common pitfall, or worked similar example…",
  helpLinkLabel: "Reference link (optional)",
  helpLinkPlaceholder: "https://...",
  noSolutionsConfirmLabel:
    "I confirm this material contains no solutions to graded work.",
  submitContribution: "Submit for approval",
  submittingContribution: "Submitting…",
  contributionSubmittedNotice:
    "Submitted! Your class leader or moderator will review it before it appears.",
  contributionFailedNotice:
    "Could not submit your note. Check the fields and try again.",
  helpedMeLabel: (count) => `Helped me ${count}`,
  openReferenceLink: "Open attached reference",
  pendingQueueHeading: (count) => `Pending approval (${count})`,
  approveButton: "Approve",
  rejectButton: "Reject",

  footerUpdatedAgo: (relative) => `Last updated from your class ${relative}`,
  footerReportFile: "Report a file",
  footerCopyright: "Copyright and takedown",
  footerHelp: "Help",
  footerDialogClose: "Close",
  footerDialogBodies: {
    report:
      "To report graded solutions, broken links, or inappropriate material, notify your class leader or course moderator in Class Chat so it can be reviewed immediately.",
    copyright:
      "Rafiq hosts only instructor-shared study materials and student-written explanations. Instructors or rightsholders can request immediate removal through the class leader or platform admin.",
    help: "Pick one item from Continue or Due soon to open it in Study Room or Sheets & Labs. Your progress, notes, and attempts stay private to your account.",
  },
};

const AR_COPY: OverviewCopy = {
  subtitle: "اختار حاجة واحدة، وابدأ بخمس دقايق.",
  privacyNote: "ملاحظاتك وحلولك خاصة بيك لوحدك",
  fallbackHeading: "المصادر والمذاكرة",
  courseFilterLabel: "تصفية حسب المادة",
  allCoursesOption: "كل المواد",
  scopeGroupLabel: "نطاق العرض",
  scopeClass: "الدفعة",
  scopeMine: "حاجتي",
  retry: "إعادة المحاولة",

  continueHeading: "كمّل من مطرح ما وقفت",
  continueLoading: "بنراجع تقدمك في المذاكرة…",
  continueEmpty: "مفيش نشاط مذاكرة قريب يتعرض دلوقتي.",
  continueError: "مش قادرين نعرض نشاط المذاكرة دلوقتي.",
  resumeButton: "كمّل",
  resumeAria: (title) => `كمّل ${title}`,
  progressAria: (title) => `نسبة التقدم في ${title}`,

  dueHeading: "مواعيد تسليم قريبة",
  dueLoading: "بنراجع مواعيد التسليم الجاية…",
  dueEmpty: "أنت مخلّص كل اللي عليك.",
  dueError: "مفيش مواعيد تسليم نقدر نعرضها دلوقتي.",
  overdueBadge: "متأخر",

  coursesHeading: "موادك الدراسية",
  coursesLoading: "بنحمّل موادك…",
  coursesEmpty: "لسه مفيش مواد مسجلة عندك.",
  coursesError: "تعذر تحميل ملخص المواد دلوقتي.",
  lecturesLabel: "المحاضرات:",
  lecturesValue: (opened, total) => `فتحت ${opened} من ${total}`,
  sheetsLabsLabel: "الشيتات والمعامل:",
  toDoValue: (count) => `${count} مطلوب`,
  nextDueLabel: "أقرب تسليم:",
  noUpcomingDeadlines: "مفيش مواعيد تسليم جاية",

  updatesHeading: "جديد من دفعتك",
  updatesLoading: "بنراجع تحديثات الدفعة…",
  updatesEmpty: "مفيش تحديثات جديدة من دفعتك.",
  updatesError: "مش قادرين نعرض تحديثات الدفعة دلوقتي.",
  badgeNew: "جديد",
  badgeUpdated: "محدّث",

  helpHeading: "مساهمات زمايلك",
  helpLoading: "بنحمّل شروحات زمايلك…",
  helpEmpty: "لسه مفيش شروحات معتمدة. شارك أول نصيحة مفيدة لزمايلك!",
  helpMineEmpty: "لسه ما شاركتش أو صوّتّ على شروحات زمايلك.",
  helpError: "مش قادرين نعرض مساهمات زمايلك دلوقتي.",
  contributeButton: "+ شارك شرح",
  cancelContribute: "إلغاء",
  linkedAssignmentLabel: "الشيت أو المعمل المرتبط",
  chooseAssignmentOption: "اختار شيت أو معمل",
  categoryLabel: "نوع المساعدة",
  helpTitleLabel: "العنوان",
  helpTitlePlaceholder: "مثال: خطوات تقسيم الشبكات ببساطة",
  helpBodyLabel: "الشرح أو المثال المشابه",
  helpBodyPlaceholder: "اشرح الفكرة أو غلطة شائعة أو مثال مشابه خطوة بخطوة…",
  helpLinkLabel: "رابط مساعد (اختياري)",
  helpLinkPlaceholder: "https://...",
  noSolutionsConfirmLabel:
    "أؤكد أن هذه المساهمة لا تحتوي على حلول مباشرة لواجبات عليها درجات.",
  submitContribution: "إرسال للمراجعة",
  submittingContribution: "جاري الإرسال…",
  contributionSubmittedNotice:
    "تم الإرسال! هيراجعها ليدر الدفعة أو المشرف قبل نشرها.",
  contributionFailedNotice: "تعذر إرسال المساهمة، راجع البيانات وجرب تاني.",
  helpedMeLabel: (count) => `فادني ${count}`,
  openReferenceLink: "افتح الرابط المرفق",
  pendingQueueHeading: (count) => `بانتظار المراجعة (${count})`,
  approveButton: "اعتماد",
  rejectButton: "رفض",

  footerUpdatedAgo: (relative) => `آخر تحديث من دفعتك ${relative}`,
  footerReportFile: "إبلاغ عن ملف",
  footerCopyright: "حقوق النشر والحذف",
  footerHelp: "مساعدة",
  footerDialogClose: "إغلاق",
  footerDialogBodies: {
    report:
      "للإبلاغ عن حلول واجبات مقيمة أو روابط معطلة أو محتوى مخالف، تواصل مع ليدر الدفعة أو المشرف لمراجعته فوراً.",
    copyright:
      "رفيق يعرض فقط مواد المذاكرة المتاحة للدفعة وشروحات الطلاب. يمكن لأعضاء هيئة التدريس طلب حذف أي ملف فوراً عبر ليدر الدفعة أو إدارة المنصة.",
    help: "اختار عنصر من «كمّل من مطرح ما وقفت» أو «مواعيد تسليم قريبة» لفتحه. تقدمك وملاحظاتك خاصة بحسابك فقط.",
  },
};

export function getOverviewCopy(locale: SupportedLocale): OverviewCopy {
  return locale === "ar" ? AR_COPY : EN_COPY;
}

export function formatGreeting(
  displayName: string | null | undefined,
  locale: SupportedLocale,
  now: Date = new Date(),
): string {
  if (!displayName) {
    return getOverviewCopy(locale).fallbackHeading;
  }
  const hour = now.getHours();
  if (locale === "ar") {
    const salutation = hour < 12 ? "صباح الخير" : "مساء الخير";
    return `${salutation} يا ${displayName}.`;
  }
  const period =
    hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
  return `${period}, ${displayName}.`;
}

export function formatCategoryLabel(
  category: ClassmateHelpCategory,
  locale: SupportedLocale,
): string {
  if (locale === "ar") {
    switch (category) {
      case "explanation":
        return "شرح مبسط";
      case "similar-example":
        return "مثال مشابه";
      case "common-mistakes":
        return "أخطاء شائعة";
    }
  }
  switch (category) {
    case "explanation":
      return "Explanation";
    case "similar-example":
      return "Similar example";
    case "common-mistakes":
      return "Common mistakes";
  }
}

export function formatHelpStatusLabel(
  status: ClassmateHelpStatus,
  locale: SupportedLocale,
): string {
  if (locale === "ar") {
    return status === "approved"
      ? "معتمد"
      : status === "rejected"
        ? "مرفوض"
        : "قيد المراجعة";
  }
  return status === "approved"
    ? "Approved"
    : status === "rejected"
      ? "Rejected"
      : "Pending";
}

export function formatKindLabel(
  kind: ResourceKind,
  locale: SupportedLocale,
): string {
  if (locale === "ar") {
    switch (kind) {
      case "sheet":
        return "شيت";
      case "lab":
        return "معمل";
      case "lecture":
        return "محاضرة";
      case "reference":
        return "مرجع";
      case "exam":
        return "امتحان";
      case "past-paper":
        return "امتحان سابق";
    }
  }
  switch (kind) {
    case "sheet":
      return "Sheet";
    case "lab":
      return "Lab";
    case "lecture":
      return "Lecture";
    case "reference":
      return "Reference";
    case "exam":
      return "Exam";
    case "past-paper":
      return "Past paper";
  }
}

export function splitResumeHeading(
  item: ResourceResumeDto,
  locale: SupportedLocale,
): {
  readonly badgeNumber: string;
  readonly eyebrow: string;
  readonly mainTitle: string;
} {
  const { resource, position } = item;
  const match = /^(Sheet|Lab|Lecture)\s*0*(\d+)\s*[:·\-–—]\s*(.+)$/i.exec(
    resource.title.trim(),
  );
  if (match) {
    const rawNum = Number(match[2]);
    const padded = String(rawNum).padStart(2, "0");
    const kindWord = formatKindLabel(resource.kind, locale);
    return {
      badgeNumber: padded,
      eyebrow: `${kindWord} ${rawNum} · ${resource.courseName}`,
      mainTitle: match[3].trim(),
    };
  }

  const numberMatch = /(\d+)/.exec(resource.title);
  const badgeNumber = numberMatch
    ? String(Number(numberMatch[1])).padStart(2, "0")
    : String(position.current).padStart(2, "0");

  const positionText =
    position.kind === "page"
      ? locale === "ar"
        ? `صفحة ${position.current}${position.total ? ` من ${position.total}` : ""}`
        : `Page ${position.current}${position.total ? ` of ${position.total}` : ""}`
      : locale === "ar"
        ? `مسألة ${position.current}${position.total ? ` من ${position.total}` : ""}`
        : `Problem ${position.current}${position.total ? ` of ${position.total}` : ""}`;

  return {
    badgeNumber,
    eyebrow: `${resource.courseName} · ${positionText}`,
    mainTitle: resource.title,
  };
}

export function shortResourcePrefix(resource: ResourceSummaryDto): string {
  const match = /^((?:Sheet|Lab|Lecture)\s*0*\d+)/i.exec(resource.title.trim());
  if (match) {
    return match[1].replace(/\s+0*(\d+)/, " $1");
  }
  return resource.title;
}

export function formatDueDateShort(
  iso: string,
  locale: SupportedLocale,
): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return "—";
  return new Intl.DateTimeFormat(locale === "ar" ? "ar-EG" : "en-US", {
    weekday: "short",
    month: "short",
    day: "numeric",
  }).format(date);
}

export function formatWeekdayLong(
  iso: string,
  locale: SupportedLocale,
): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return "";
  return new Intl.DateTimeFormat(locale === "ar" ? "ar-EG" : "en-US", {
    weekday: "long",
  }).format(date);
}

export function formatRelativeMinutes(
  iso: string | null | undefined,
  locale: SupportedLocale,
  now: Date = new Date(),
): string | null {
  if (!iso) return null;
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return null;
  const diffSeconds = Math.max(
    0,
    Math.round((now.getTime() - date.getTime()) / 1000),
  );
  const rtf = new Intl.RelativeTimeFormat(locale === "ar" ? "ar-EG" : "en", {
    numeric: "always",
    style: "short",
  });
  if (diffSeconds < 60) {
    return locale === "ar" ? "دلوقتي" : "just now";
  }
  const diffMinutes = Math.round(diffSeconds / 60);
  if (diffMinutes < 60) {
    return rtf.format(-diffMinutes, "minute");
  }
  const diffHours = Math.round(diffMinutes / 60);
  if (diffHours < 24) {
    return rtf.format(-diffHours, "hour");
  }
  const diffDays = Math.round(diffHours / 24);
  return rtf.format(-diffDays, "day");
}
