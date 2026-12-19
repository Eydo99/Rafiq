import type { SupportedLocale } from "../../config/env.config";

export interface PlannerStrings {
  readonly eyebrow: string;
  readonly pageTitle: string;
  readonly subtitle: string;
  readonly backToDashboard: string;
  readonly leaderStudioBtn: string;
  readonly closeLeaderStudio: string;
  readonly printWeek: string;
  readonly today: string;
  readonly prev: string;
  readonly next: string;
  readonly loading: string;
  readonly loadError: string;
  readonly retry: string;
  readonly views: {
    readonly week: string;
    readonly day: string;
    readonly month: string;
    readonly agenda: string;
    readonly deadlines: string;
    readonly term: string;
  };
  readonly sidebar: {
    readonly timetables: string;
    readonly newTimetable: string;
    readonly copyIcs: string;
    readonly icsCopied: string;
    readonly savedViews: string;
    readonly fullWeek: string;
    readonly examMode: string;
    readonly filters: string;
    readonly allCourses: string;
    readonly allTypes: string;
    readonly freeTimeFinder: string;
    readonly suggestionsToggle: string;
    readonly weekStart: string;
    readonly saturday: string;
    readonly sunday: string;
    readonly monday: string;
    readonly notesSearchBtn: string;
  };
  readonly banners: {
    readonly clashesCount: (n: number) => string;
    readonly freeHoursCount: (hours: number) => string;
    readonly suggestionsCount: (n: number) => string;
    readonly acceptAll: string;
    readonly accept: string;
    readonly dismiss: string;
    readonly skipCollege: string;
    readonly moveToFree: string;
    readonly acceptOverlap: string;
    readonly movedSkipNotice: string;
  };
  readonly eventTypes: Record<string, string>;
  readonly popover: {
    readonly heading: string;
    readonly emptyHint: string;
    readonly skippedBadge: string;
    readonly cancelledBadge: string;
    readonly movedBadge: string;
    readonly draftBadge: string;
    readonly hardClash: string;
    readonly softClash: string;
    readonly infoClash: string;
    readonly openMaterial: string;
    readonly openClass: string;
    readonly skipThis: string;
    readonly skipFollowing: string;
    readonly skipSeries: string;
    readonly skipReasonPlaceholder: string;
    readonly undoSkip: string;
    readonly useThisTime: string;
    readonly useTimeTitlePlaceholder: string;
    readonly deleteEvent: string;
    readonly cancelThisDate: string;
  };
  readonly quickCreate: {
    readonly heading: string;
    readonly titleLabel: string;
    readonly timetableLabel: string;
    readonly startLabel: string;
    readonly endLabel: string;
    readonly locationLabel: string;
    readonly repeatLabel: string;
    readonly repeatNone: string;
    readonly repeatDaily: string;
    readonly repeatWeekly: string;
    readonly repeatBiweekly: string;
    readonly flexibilityLabel: string;
    readonly fixed: string;
    readonly flexible: string;
    readonly clashWarning: string;
    readonly save: string;
    readonly cancel: string;
  };
  readonly notes: {
    readonly sectionTitle: string;
    readonly classNotesTitle: string;
    readonly myNotesTitle: string;
    readonly lastTimeTitle: string;
    readonly scopeOccurrence: string;
    readonly scopeSeries: string;
    readonly visibilityPrivate: string;
    readonly visibilityClass: string;
    readonly noteTitlePlaceholder: string;
    readonly noteBodyPlaceholder: string;
    readonly addChecklistItem: string;
    readonly checklistPlaceholder: string;
    readonly addLink: string;
    readonly pin: string;
    readonly saveNote: string;
    readonly deleteNote: string;
    readonly searchPlaceholder: string;
    readonly noNotes: string;
  };
  readonly deadlines: {
    readonly overdue: string;
    readonly today: string;
    readonly thisWeek: string;
    readonly later: string;
    readonly empty: string;
  };
  readonly term: {
    readonly weekLabel: (n: number) => string;
    readonly crunchBadge: string;
    readonly sessions: (n: number) => string;
    readonly deadlines: (n: number) => string;
    readonly exams: (n: number) => string;
  };
  readonly leader: {
    readonly title: string;
    readonly subtitle: string;
    readonly classSection: string;
    readonly createClass: string;
    readonly className: string;
    readonly faculty: string;
    readonly attachCourse: string;
    readonly addCoLeader: string;
    readonly termSection: string;
    readonly termName: string;
    readonly startsOn: string;
    readonly endsOn: string;
    readonly saveTerm: string;
    readonly addBlackout: string;
    readonly blackoutLabel: string;
    readonly sessionSection: string;
    readonly addSlot: string;
    readonly publishDrafts: string;
    readonly bulkImport: string;
    readonly bulkPlaceholder: string;
    readonly runImport: string;
    readonly conflictsHeading: string;
    readonly noConflicts: string;
    readonly exceptionBtn: string;
  };
}

const EN: PlannerStrings = {
  eyebrow: "RAFIQ ACADEMIC PLANNER",
  pageTitle: "Smart Timetable & Study Layers",
  subtitle:
    "Your college lectures, sections, labs, personal calendars, rich lecture notes, and clash resolver in one grid.",
  backToDashboard: "← Dashboard",
  leaderStudioBtn: "Leader Timetable Studio",
  closeLeaderStudio: "Back to Student Grid",
  printWeek: "Print / PDF",
  today: "Today",
  prev: "Previous",
  next: "Next",
  loading: "Loading your layered planner…",
  loadError: "Could not load your planner right now.",
  retry: "Try again",
  views: {
    week: "Week",
    day: "Day",
    month: "Month",
    agenda: "Agenda",
    deadlines: "Deadlines",
    term: "Term",
  },
  sidebar: {
    timetables: "My Timetables",
    newTimetable: "+ New timetable",
    copyIcs: "ICS link",
    icsCopied: "ICS URL copied!",
    savedViews: "Saved Views",
    fullWeek: "Full week",
    examMode: "Exam mode (College + Study)",
    filters: "Filters",
    allCourses: "All courses",
    allTypes: "All types",
    freeTimeFinder: "Highlight 1.5h+ free gaps",
    suggestionsToggle: "Suggested study blocks (opt-in)",
    weekStart: "Week starts",
    saturday: "Saturday",
    sunday: "Sunday",
    monday: "Monday",
    notesSearchBtn: "Search all planner notes",
  },
  banners: {
    clashesCount: (n) => `${n} clash${n === 1 ? "" : "es"} in this view`,
    freeHoursCount: (h) => `${h}h open daytime gaps`,
    suggestionsCount: (n) =>
      `${n} suggested study block${n === 1 ? "" : "s"} (nothing added unless you accept)`,
    acceptAll: "Accept all",
    accept: "Accept",
    dismiss: "Dismiss",
    skipCollege: "Skip college slot (private)",
    moveToFree: "Move to next free slot",
    acceptOverlap: "Accept overlap",
    movedSkipNotice:
      "A session you skipped was moved by your class leader. Keep skipping it or undo below.",
  },
  eventTypes: {
    lecture: "Lecture",
    section: "Section",
    lab: "Lab",
    tutorial: "Tutorial",
    seminar: "Seminar",
    exam: "Exam",
    makeup: "Make-up",
    assignment: "Deadline",
    task: "Task",
    study: "Study",
    personal: "Personal",
    other: "Event",
  },
  popover: {
    heading: "Session & Notes Inspector",
    emptyHint:
      "Click any lecture, section, deadline, or empty hour slot on the grid to inspect, skip, or write notes.",
    skippedBadge: "Skipped (Private — freed time)",
    cancelledBadge: "Cancelled by leader",
    movedBadge: "Rescheduled",
    draftBadge: "Draft",
    hardClash: "Hard clash",
    softClash: "Soft overlap",
    infoClash: "Tight transition",
    openMaterial: "Open material",
    openClass: "Open course workspace",
    skipThis: "Skip this date only",
    skipFollowing: "Skip this & following",
    skipSeries: "Skip whole series",
    skipReasonPlaceholder:
      "Optional private reason (e.g. work shift, self-study)",
    undoSkip: "Undo skip",
    useThisTime: "Use this freed time →",
    useTimeTitlePlaceholder:
      "What will you do in this slot? (e.g. Work shift / Sheet review)",
    deleteEvent: "Delete personal event",
    cancelThisDate: "Skip this repeating date",
  },
  quickCreate: {
    heading: "Quick-create personal event",
    titleLabel: "Event title",
    timetableLabel: "Timetable",
    startLabel: "Starts",
    endLabel: "Ends",
    locationLabel: "Location",
    repeatLabel: "Repeat",
    repeatNone: "Does not repeat",
    repeatDaily: "Every day",
    repeatWeekly: "Every week on this day",
    repeatBiweekly: "Every 2 weeks",
    flexibilityLabel: "Flexibility",
    fixed: "Fixed (work shift / non-negotiable)",
    flexible: "Flexible (study block)",
    clashWarning:
      "Warning: This slot overlaps an existing non-skipped event on your calendar.",
    save: "Add to timetable",
    cancel: "Cancel",
  },
  notes: {
    sectionTitle: "Lecture & Event Notes",
    classNotesTitle: "Class notes from leader",
    myNotesTitle: "My private notes",
    lastTimeTitle: "Last time in this series",
    scopeOccurrence: "This date only",
    scopeSeries: "Whole series",
    visibilityPrivate: "Private (only me)",
    visibilityClass: "Public class note (leader)",
    noteTitlePlaceholder: "Note headline (e.g. Stopped at slide 24)",
    noteBodyPlaceholder: "Write formatted notes, key formulas, or TA tips…",
    addChecklistItem: "+ Checklist item",
    checklistPlaceholder: "e.g. Bring calculator / Ask about Q3",
    addLink: "+ Link",
    pin: "Pin note",
    saveNote: "Save note",
    deleteNote: "Delete",
    searchPlaceholder: "Search across your lecture notes & checklists…",
    noNotes: "No notes yet for this item.",
  },
  deadlines: {
    overdue: "Overdue",
    today: "Due Today",
    thisWeek: "This Week",
    later: "Later",
    empty: "Clear!",
  },
  term: {
    weekLabel: (n) => `Week ${n}`,
    crunchBadge: "Crunch week",
    sessions: (n) => `${n} sessions`,
    deadlines: (n) => `${n} deadlines`,
    exams: (n) => `${n} exams`,
  },
  leader: {
    title: "Class Leader Timetable Automation",
    subtitle:
      "Set up your academic class (e.g. CSED 28), term dates, holidays & Ramadan timings, lectures/sections/labs, one-date exceptions, CSV import, and publish.",
    classSection: "1. Academic Class & Co-Leaders",
    createClass: "Create class",
    className: "Class name (e.g. CSED 28)",
    faculty: "Faculty / department",
    attachCourse: "Attach course to class",
    addCoLeader: "Appoint co-leader",
    termSection: "2. Semester Term, Holidays & Alternate Timings",
    termName: "Term name (e.g. Spring 2027)",
    startsOn: "Starts on",
    endsOn: "Ends on",
    saveTerm: "Save active term",
    addBlackout: "Add holiday / Ramadan timing",
    blackoutLabel: "Label (e.g. Midterm break / Ramadan)",
    sessionSection: "3. Course Lectures, Sections & Labs",
    addSlot: "Save session series",
    publishDrafts: "Publish all drafts",
    bulkImport: "Bulk CSV / Excel Paste Import (saved as Drafts)",
    bulkPlaceholder:
      "section, Database Section, Saturday, 10:00, 11:30, Lab 3, Eng. Sara, all\nlab, Physics Lab, Monday, 12:00, 14:00, Lab 1, Eng. Omar, odd",
    runImport: "Import as drafts",
    conflictsHeading: "Class Timetable Conflict Check",
    noConflicts: "No room, instructor, or slot clashes detected.",
    exceptionBtn: "One-date cancel / move / room",
  },
};

const AR: PlannerStrings = {
  eyebrow: "مخطط رفيق الأكاديمي",
  pageTitle: "الجدول الذكي وطبقات المذاكرة",
  subtitle:
    "محاضراتك وسكاشنك ومعاملك وجداولك الشخصية وملاحظاتك الغنية وحل التعارضات في شبكة واحدة.",
  backToDashboard: "لوحة التحكم →",
  leaderStudioBtn: "استوديو جدول قائد الدفعة",
  closeLeaderStudio: "العودة لجدول الطالب",
  printWeek: "طباعة / PDF",
  today: "اليوم",
  prev: "السابق",
  next: "التالي",
  loading: "جارٍ تحميل المخطط متعدد الطبقات…",
  loadError: "تعذر تحميل المخطط الآن.",
  retry: "إعادة المحاولة",
  views: {
    week: "أسبوع",
    day: "يوم",
    month: "شهر",
    agenda: "أجندة",
    deadlines: "التسليمات",
    term: "الفصل",
  },
  sidebar: {
    timetables: "جداولي",
    newTimetable: "+ جدول جديد",
    copyIcs: "رابط ICS",
    icsCopied: "تم نسخ رابط ICS!",
    savedViews: "أوضاع العرض",
    fullWeek: "الأسبوع الكامل",
    examMode: "وضع الامتحانات (الكلية + المذاكرة)",
    filters: "التصفية",
    allCourses: "كل المقررات",
    allTypes: "كل الأنواع",
    freeTimeFinder: "إبراز أوقات الفراغ (+1.5 ساعة)",
    suggestionsToggle: "اقتراحات المذاكرة الذكية (اختياري)",
    weekStart: "بداية الأسبوع",
    saturday: "السبت",
    sunday: "الأحد",
    monday: "الإثنين",
    notesSearchBtn: "البحث في كل ملاحظات المحاضرات",
  },
  banners: {
    clashesCount: (n) => `${n} تعارض في هذا العرض`,
    freeHoursCount: (h) => `${h} ساعة فراغ متاحة`,
    suggestionsCount: (n) =>
      `${n} جلسات مذاكرة مقترحة (لن يُضاف شيء إلا بموافقتك)`,
    acceptAll: "قبول الكل",
    accept: "قبول",
    dismiss: "تجاهل",
    skipCollege: "تخطي الحصة (خاص بي)",
    moveToFree: "نقل لأقرب وقت فراغ",
    acceptOverlap: "قبول التداخل",
    movedSkipNotice:
      "قام قائد الدفعة بتغيير موعد حصة كنت قد تخطيتها. يمكنك الإبقاء على التخطي أو التراجع.",
  },
  eventTypes: {
    lecture: "محاضرة",
    section: "سكشن",
    lab: "معمل",
    tutorial: "تمارين",
    seminar: "سيمنار",
    exam: "امتحان",
    makeup: "تعويضية",
    assignment: "تسليم",
    task: "مهمة",
    study: "مذاكرة",
    personal: "شخصي",
    other: "حدث",
  },
  popover: {
    heading: "تفاصيل الحدث والملاحظات",
    emptyHint:
      "اضغط على أي محاضرة أو سكشن أو موعد تسليم أو خانة فارغة لعرض التفاصيل أو التخطي أو كتابة ملاحظات.",
    skippedBadge: "تم التخطي (خاص — وقت متاح)",
    cancelledBadge: "ملغاة من القائد",
    movedBadge: "تم نقل الموعد",
    draftBadge: "مسودة",
    hardClash: "تعارض مؤكد",
    softClash: "تداخل مرن",
    infoClash: "انتقال ضيق",
    openMaterial: "فتح المادة العلمية",
    openClass: "فتح صفحة المقرر",
    skipThis: "تخطي هذا التاريخ فقط",
    skipFollowing: "تخطي هذا وما بعده",
    skipSeries: "تخطي السلسلة كاملة",
    skipReasonPlaceholder: "سبب خاص اختياري (مثل: وردية عمل، مذاكرة ذاتية)",
    undoSkip: "التراجع عن التخطي",
    useThisTime: "استغلال هذا الوقت ←",
    useTimeTitlePlaceholder: "ماذا ستفعل في هذا الوقت؟ (مثل: عمل / حل شيت)",
    deleteEvent: "حذف الحدث الشخصي",
    cancelThisDate: "إلغاء هذا التكرار فقط",
  },
  quickCreate: {
    heading: "إضافة سريعة لحدث شخصي",
    titleLabel: "عنوان الحدث",
    timetableLabel: "الجدول",
    startLabel: "يبدأ",
    endLabel: "ينتهي",
    locationLabel: "المكان",
    repeatLabel: "التكرار",
    repeatNone: "لا يتكرر",
    repeatDaily: "يومياً",
    repeatWeekly: "أسبوعياً في هذا اليوم",
    repeatBiweekly: "كل أسبوعين",
    flexibilityLabel: "المرونة",
    fixed: "ثابت (عمل / التزام)",
    flexible: "مرن (مذاكرة)",
    clashWarning: "تنبيه: هذا الموعد يتداخل مع حدث آخر في جدولك.",
    save: "إضافة للجدول",
    cancel: "إلغاء",
  },
  notes: {
    sectionTitle: "ملاحظات المحاضرة والحدث",
    classNotesTitle: "ملاحظات الدفعة من القائد",
    myNotesTitle: "ملاحظاتي الخاصة",
    lastTimeTitle: "المرة السابقة في هذه السلسلة",
    scopeOccurrence: "هذا اليوم فقط",
    scopeSeries: "السلسلة كاملة",
    visibilityPrivate: "خاص (لي فقط)",
    visibilityClass: "ملاحظة عامة للدفعة (للقائد)",
    noteTitlePlaceholder: "عنوان الملاحظة (مثلاً: توقفنا عند شريحة 24)",
    noteBodyPlaceholder: "اكتب ملاحظات منسقة أو نقاطاً مهمة…",
    addChecklistItem: "+ عنصر قائمة مهام",
    checklistPlaceholder: "مثلاً: إحضار الآلة الحاسبة / السؤال عن س3",
    addLink: "+ رابط",
    pin: "تثبيت",
    saveNote: "حفظ الملاحظة",
    deleteNote: "حذف",
    searchPlaceholder: "ابحث في ملاحظاتك وقوائمك…",
    noNotes: "لا توجد ملاحظات بعد.",
  },
  deadlines: {
    overdue: "متأخرة",
    today: "اليوم",
    thisWeek: "هذا الأسبوع",
    later: "لاحقاً",
    empty: "لا يوجد!",
  },
  term: {
    weekLabel: (n) => `الأسبوع ${n}`,
    crunchBadge: "أسبوع ضغط",
    sessions: (n) => `${n} حصص`,
    deadlines: (n) => `${n} تسليمات`,
    exams: (n) => `${n} امتحانات`,
  },
  leader: {
    title: "أتمتة جدول الدفعة لقائد الدفعة",
    subtitle:
      "إعداد الدفعة (مثل CSED 28)، مواعيد الفصل والإجازات ومواعيد رمضان، المحاضرات والسكاشن والمعامل، استثناءات اليوم الواحد، والاستيراد والنشر.",
    classSection: "1. الدفعة الأكاديمية والمساعدون",
    createClass: "إنشاء دفعة",
    className: "اسم الدفعة (مثل CSED 28)",
    faculty: "الكلية / القسم",
    attachCourse: "ربط مقرر بالدفعة",
    addCoLeader: "تعيين مساعد قائد",
    termSection: "2. الفصل الدراسي والإجازات ومواعيد رمضان",
    termName: "اسم الفصل (مثل ربيع 2027)",
    startsOn: "يبدأ في",
    endsOn: "ينتهي في",
    saveTerm: "حفظ الفصل النشط",
    addBlackout: "إضافة إجازة / توقيت بديل",
    blackoutLabel: "الوصف (مثل إجازة الميدتيرم / رمضان)",
    sessionSection: "3. المحاضرات والسكاشن والمعامل",
    addSlot: "حفظ الحصة المتكررة",
    publishDrafts: "نشر كل المسودات",
    bulkImport: "استيراد سريع من CSV أو جدول Excel (كمسودات)",
    bulkPlaceholder:
      "section, سكشن قواعد بيانات, السبت, 10:00, 11:30, معمل 3, م. سارة, all",
    runImport: "استيراد كمسودات",
    conflictsHeading: "فحص تعارضات جدول الدفعة",
    noConflicts: "لا توجد تعارضات في القاعات أو المحاضرين أو المواعيد.",
    exceptionBtn: "إلغاء / نقل / تغيير قاعة ليوم واحد",
  },
};

export function getPlannerStrings(locale: SupportedLocale): PlannerStrings {
  return locale === "ar" ? AR : EN;
}
