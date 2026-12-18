import type { SupportedLocale } from "../../config/env.config";
import type {
  CalendarEventType,
  CourseHealthState,
} from "../../models/interfaces/dashboard.dto";

export interface DashboardStrings {
  readonly pageTitle: string;
  readonly pageSubtitle: string;
  readonly eyebrow: string;
  readonly tabsLabel: string;
  readonly tabs: {
    readonly overview: string;
    readonly planner: string;
    readonly insights: string;
    readonly manage: string;
  };
  readonly loading: string;
  readonly loadError: string;
  readonly retry: string;
  readonly greeting: (name: string) => string;
  readonly saveError: string;
  readonly deleteError: string;
  readonly delete: string;
  readonly edit: string;
  readonly save: string;
  readonly cancel: string;
  readonly close: string;
  readonly view: string;
  readonly releasedBadge: string;
  readonly unreleasedBadge: string;
  readonly loadingEvents: string;
  readonly eventsError: string;
  readonly noEvents: string;
  readonly types: Record<CalendarEventType, string>;
  readonly eventStatuses: Record<string, string>;
  readonly health: Record<CourseHealthState, string>;
  readonly healthReasons: Record<CourseHealthState, string>;
  readonly priorities: Record<"low" | "normal" | "high", string>;
  readonly taskStatuses: Record<"todo" | "in_progress" | "done", string>;
  readonly sessionStatuses: Record<
    "planned" | "completed" | "cancelled",
    string
  >;
  readonly recommendationPriorities: Record<"low" | "medium" | "high", string>;
  readonly recommendationKinds: Record<string, string>;
  readonly recommendationText: {
    readonly overdue: (title: string, days: number) => string;
    readonly dueSoon: (title: string, days: number) => string;
    readonly examPrep: (title: string, days: number) => string;
    readonly workload: (count: number, date: string) => string;
    readonly lowLectureProgress: (course: string) => string;
    readonly noStudy: string;
    readonly planSession: string;
    readonly generic: string;
  };
  readonly overview: {
    readonly studyHeading: string;
    readonly today: string;
    readonly thisWeek: string;
    readonly goal: string;
    readonly weeklyGoalLabel: string;
    readonly saveGoal: string;
    readonly goalSaved: string;
    readonly goalError: string;
    readonly streak: (days: number) => string;
    readonly sessionsThisWeek: (count: number) => string;
    readonly courseHealthHeading: string;
    readonly progress: string;
    readonly lectures: (done: number, total: number) => string;
    readonly assignments: (done: number, total: number) => string;
    readonly nextDeadline: string;
    readonly noDeadline: string;
    readonly openClass: string;
    readonly manageClass: string;
    readonly briefingHeading: string;
    readonly todayLectures: string;
    readonly dueToday: string;
    readonly upcomingDeadlines: string;
    readonly plannedSessions: string;
    readonly upcomingHeading: string;
    readonly recentActivityHeading: string;
    readonly weeklySummaryHeading: string;
    readonly summaryStudy: string;
    readonly summaryPrevious: string;
    readonly summarySessions: string;
    readonly summaryTasks: string;
    readonly summaryAssignments: string;
    readonly summaryActivity: string;
    readonly noCourses: string;
    readonly noBriefing: string;
    readonly noUpcoming: string;
    readonly noActivity: string;
    readonly noRecommendations: string;
    readonly recommendationsHeading: string;
    readonly viewAllInsights: string;
    readonly fallbackName: string;
  };
  readonly planner: {
    readonly calendarHeading: string;
    readonly views: {
      readonly month: string;
      readonly week: string;
      readonly day: string;
    };
    readonly previous: string;
    readonly next: string;
    readonly today: string;
    readonly filtersLabel: string;
    readonly allCourses: string;
    readonly courseFilterLabel: string;
    readonly typeFilterLabel: string;
    readonly eventDetailsHeading: string;
    readonly selectEvent: string;
    readonly timeLabel: string;
    readonly courseLabel: string;
    readonly locationLabel: string;
    readonly statusLabel: string;
    readonly openLink: string;
    readonly moreEvents: (count: number) => string;
    readonly tasksHeading: string;
    readonly tasksEmpty: string;
    readonly newTask: string;
    readonly editTask: string;
    readonly taskTitle: string;
    readonly taskNotes: string;
    readonly taskCourse: string;
    readonly noCourse: string;
    readonly taskDue: string;
    readonly taskPriority: string;
    readonly taskEstimate: string;
    readonly taskStatusFilter: string;
    readonly allTasks: string;
    readonly openTasks: string;
    readonly doneTasks: string;
    readonly markInProgress: string;
    readonly markDone: string;
    readonly reopen: string;
    readonly taskSaved: string;
    readonly taskDeleted: string;
    readonly tasksLoadError: string;
    readonly sessionsHeading: string;
    readonly sessionsEmpty: string;
    readonly newSession: string;
    readonly editSession: string;
    readonly sessionTitle: string;
    readonly sessionCourse: string;
    readonly sessionTask: string;
    readonly noLinkedTask: string;
    readonly sessionStart: string;
    readonly sessionMinutes: string;
    readonly sessionComplete: string;
    readonly sessionCancel: string;
    readonly sessionReopen: string;
    readonly sessionSaved: string;
    readonly sessionDeleted: string;
    readonly sessionsLoadError: string;
    readonly timerHeading: string;
    readonly timerTitle: string;
    readonly timerStart: string;
    readonly timerPause: string;
    readonly timerReset: string;
    readonly timerLog: string;
    readonly timerDefaultTitle: string;
    readonly timerLogged: string;
    readonly timerLogError: string;
    readonly goalHeading: string;
    readonly goalInputLabel: string;
    readonly minutesShort: (minutes: number) => string;
  };
  readonly insights: {
    readonly heading: string;
    readonly subtitle: string;
    readonly basisLabel: string;
    readonly open: string;
    readonly examRulesHeading: string;
    readonly courseReasonsHeading: string;
    readonly studyPatternHeading: string;
    readonly activeDays: (count: number) => string;
  };
  readonly manage: {
    readonly heading: string;
    readonly subtitle: string;
    readonly courseLabel: string;
    readonly loadError: string;
    readonly schedulesHeading: string;
    readonly schedulesEmpty: string;
    readonly eventsHeading: string;
    readonly eventsEmpty: string;
    readonly assignmentsHeading: string;
    readonly assignmentsEmpty: string;
    readonly scheduleTitle: string;
    readonly scheduleLocation: string;
    readonly dayOfWeek: string;
    readonly days: ReadonlyArray<string>;
    readonly startTime: string;
    readonly endTime: string;
    readonly timezone: string;
    readonly validFrom: string;
    readonly validUntil: string;
    readonly eventKind: string;
    readonly eventKinds: {
      readonly exam: string;
      readonly other: string;
    };
    readonly eventTitle: string;
    readonly eventDescription: string;
    readonly eventLocation: string;
    readonly startsAt: string;
    readonly endsAt: string;
    readonly assignmentKind: string;
    readonly assignmentKinds: {
      readonly sheet: string;
      readonly lab: string;
    };
    readonly assignmentTitle: string;
    readonly resourceUrl: string;
    readonly dueAt: string;
    readonly released: string;
    readonly createSchedule: string;
    readonly updateSchedule: string;
    readonly createEvent: string;
    readonly updateEvent: string;
    readonly createAssignment: string;
    readonly updateAssignment: string;
    readonly saved: string;
    readonly requestsHeading: string;
    readonly requestsSubtitle: string;
    readonly requestsEmpty: string;
    readonly requestsLoadError: string;
    readonly requestedLabel: string;
    readonly requestNoteLabel: string;
    readonly rejectionReason: string;
    readonly rejectionReasonPlaceholder: string;
    readonly approve: string;
    readonly reject: string;
    readonly approving: string;
    readonly rejecting: string;
    readonly requestApproved: (username: string) => string;
    readonly requestRejected: (username: string) => string;
    readonly reviewError: string;
    readonly membersHeading: string;
    readonly membersSubtitle: string;
    readonly membersEmpty: string;
    readonly membersLoadError: string;
    readonly memberSearchLabel: string;
    readonly memberSearchPlaceholder: string;
    readonly searchStudents: string;
    readonly noStudentsFound: string;
    readonly addStudent: string;
    readonly removeStudent: string;
    readonly makeModerator: string;
    readonly makeStudent: string;
    readonly studentRole: string;
    readonly moderatorRole: string;
    readonly leaderRole: string;
    readonly memberAdded: (username: string) => string;
    readonly memberRemoved: (username: string) => string;
    readonly moderatorMade: (username: string) => string;
    readonly moderatorRemoved: (username: string) => string;
    readonly memberActionError: string;
  };
}

const en: DashboardStrings = {
  pageTitle: "Dashboard",
  pageSubtitle: "Your classes, deadlines, and study plan in one place.",
  eyebrow: "Student workspace",
  tabsLabel: "Dashboard sections",
  tabs: {
    overview: "Overview",
    planner: "Planner",
    insights: "Insights",
    manage: "Class admin",
  },
  loading: "Loading your dashboard…",
  loadError: "Could not load your dashboard right now.",
  retry: "Try again",
  greeting: (name) => `Welcome back, ${name}.`,
  saveError: "Could not save your changes. Please try again.",
  deleteError: "Could not delete this item. Please try again.",
  delete: "Delete",
  edit: "Edit",
  save: "Save",
  cancel: "Cancel",
  close: "Close",
  view: "View",
  releasedBadge: "Released",
  unreleasedBadge: "Draft",
  loadingEvents: "Loading calendar…",
  eventsError: "Could not load calendar events.",
  noEvents: "Nothing scheduled for this period.",
  types: {
    lecture: "Lecture",
    assignment: "Assignment",
    exam: "Exam",
    other: "Event",
    task: "Task",
    study: "Study session",
  },
  eventStatuses: {
    scheduled: "Scheduled",
    unsubmitted: "Not submitted",
    submitted: "Submitted",
    overdue: "Overdue",
    todo: "To do",
    in_progress: "In progress",
    done: "Done",
    planned: "Planned",
    completed: "Completed",
    cancelled: "Cancelled",
  },
  health: {
    on_track: "On track",
    needs_attention: "Needs attention",
    at_risk: "At risk",
  },
  healthReasons: {
    on_track:
      "Progress is steady and there are no urgent deadlines. Keep following your current plan.",
    needs_attention:
      "Progress is below the target or a deadline is approaching within a week.",
    at_risk:
      "There is an overdue assignment or a deadline within three days while progress is low.",
  },
  priorities: { low: "Low", normal: "Normal", high: "High" },
  taskStatuses: { todo: "To do", in_progress: "In progress", done: "Done" },
  sessionStatuses: {
    planned: "Planned",
    completed: "Completed",
    cancelled: "Cancelled",
  },
  recommendationPriorities: { low: "Low", medium: "Medium", high: "High" },
  recommendationKinds: {
    overdue_assignment: "Overdue assignment",
    due_soon: "Deadline soon",
    exam_prep: "Exam preparation",
    workload_day: "Heavy deadline day",
    low_lecture_progress: "Low lecture progress",
    no_study: "No study logged",
    plan_session: "Plan a study session",
    generic: "Suggestion",
  },
  recommendationText: {
    overdue: (title, days) =>
      `“${title}” is overdue by ${days} ${days === 1 ? "day" : "days"}. Submit it or break it into a small next step.`,
    dueSoon: (title, days) =>
      days <= 0
        ? `“${title}” is due today. Reserve focused time for it.`
        : `“${title}” is due in ${days} ${days === 1 ? "day" : "days"}. Start early.`,
    examPrep: (title, days) =>
      days <= 0
        ? `“${title}” is today and course progress is under 60%. Review key lectures first.`
        : `“${title}” is in ${days} ${days === 1 ? "day" : "days"} while course progress is under 60%. Review key lectures first.`,
    workload: (count, date) =>
      `${count} deadlines fall on ${date}. Spread preparation across earlier days.`,
    lowLectureProgress: (course) =>
      `Lecture progress in ${course} is under 40%. Open the next lecture to catch up.`,
    noStudy:
      "No completed study sessions are logged this week. Plan a short session.",
    planSession:
      "You have a deadline soon but no study session planned in the next two days. Add one to your planner.",
    generic: "Check your planner for the next step.",
  },
  overview: {
    studyHeading: "Study overview",
    today: "Today",
    thisWeek: "This week",
    goal: "Goal",
    weeklyGoalLabel: "Weekly goal (minutes)",
    saveGoal: "Save goal",
    goalSaved: "Weekly goal updated.",
    goalError: "Could not update the weekly goal.",
    streak: (days) =>
      days === 0 ? "No active streak" : `${days}-day study streak`,
    sessionsThisWeek: (count) =>
      `${count} ${count === 1 ? "session" : "sessions"} this week`,
    courseHealthHeading: "Course health",
    progress: "Progress",
    lectures: (done, total) => `${done}/${total} lectures opened`,
    assignments: (done, total) => `${done}/${total} assignments done`,
    nextDeadline: "Next deadline",
    noDeadline: "No upcoming deadline",
    openClass: "Open class",
    manageClass: "Manage class",
    briefingHeading: "Today’s briefing",
    todayLectures: "Today’s lectures",
    dueToday: "Due today",
    upcomingDeadlines: "Upcoming deadlines",
    plannedSessions: "Planned study sessions",
    upcomingHeading: "Upcoming",
    recentActivityHeading: "Recent activity",
    weeklySummaryHeading: "This week at a glance",
    summaryStudy: "Study minutes",
    summaryPrevious: "Previous week",
    summarySessions: "Sessions",
    summaryTasks: "Tasks completed",
    summaryAssignments: "Assignments submitted",
    summaryActivity: "Activity items",
    noCourses: "Enroll in a class to see your course health and deadlines.",
    noBriefing: "Nothing due or scheduled today.",
    noUpcoming: "No upcoming events in the next week.",
    noActivity: "No recent activity yet.",
    noRecommendations: "No recommendations right now.",
    recommendationsHeading: "Recommendations",
    viewAllInsights: "View all insights",
    fallbackName: "student",
  },
  planner: {
    calendarHeading: "Academic calendar",
    views: { month: "Month", week: "Week", day: "Day" },
    previous: "Previous",
    next: "Next",
    today: "Today",
    filtersLabel: "Calendar filters",
    allCourses: "All classes",
    courseFilterLabel: "Filter by class",
    typeFilterLabel: "Filter by type",
    eventDetailsHeading: "Event details",
    selectEvent: "Select an event to see its details.",
    timeLabel: "Time",
    courseLabel: "Class",
    locationLabel: "Location",
    statusLabel: "Status",
    openLink: "Open",
    moreEvents: (count) => `+${count} more`,
    tasksHeading: "Personal tasks",
    tasksEmpty: "No personal tasks yet.",
    newTask: "New task",
    editTask: "Edit task",
    taskTitle: "Task title",
    taskNotes: "Notes",
    taskCourse: "Class",
    noCourse: "No class",
    taskDue: "Due date",
    taskPriority: "Priority",
    taskEstimate: "Estimated minutes",
    taskStatusFilter: "Task status filter",
    allTasks: "All",
    openTasks: "Open",
    doneTasks: "Done",
    markInProgress: "Start",
    markDone: "Complete",
    reopen: "Reopen",
    taskSaved: "Task saved.",
    taskDeleted: "Task deleted.",
    tasksLoadError: "Could not load personal tasks.",
    sessionsHeading: "Study sessions",
    sessionsEmpty: "No study sessions yet.",
    newSession: "New session",
    editSession: "Edit session",
    sessionTitle: "Session title",
    sessionCourse: "Class",
    sessionTask: "Linked task",
    noLinkedTask: "No linked task",
    sessionStart: "Start date",
    sessionMinutes: "Planned minutes",
    sessionComplete: "Complete",
    sessionCancel: "Cancel session",
    sessionReopen: "Reopen session",
    sessionSaved: "Session saved.",
    sessionDeleted: "Session deleted.",
    sessionsLoadError: "Could not load study sessions.",
    timerHeading: "Focus timer",
    timerTitle: "Timer label",
    timerStart: "Start timer",
    timerPause: "Pause timer",
    timerReset: "Reset timer",
    timerLog: "Finish and log",
    timerDefaultTitle: "Focused study",
    timerLogged: "Study session logged.",
    timerLogError: "Could not log the timer session.",
    goalHeading: "Weekly study goal",
    goalInputLabel: "Weekly goal (minutes)",
    minutesShort: (minutes) => `${minutes} min`,
  },
  insights: {
    heading: "Deterministic insights",
    subtitle:
      "These suggestions are generated from fixed, explainable rules over your deadlines, progress, and study minutes — not from an external AI service.",
    basisLabel: "Why this appears",
    open: "Open",
    examRulesHeading: "How health is calculated",
    courseReasonsHeading: "Course breakdown",
    studyPatternHeading: "Study pattern (last 7 days)",
    activeDays: (count) => `${count} active days`,
  },
  manage: {
    heading: "Class planning",
    subtitle:
      "Configure recurring lecture schedules, publish class events, and manage assignment deadlines.",
    courseLabel: "Class",
    loadError: "Could not load class planning data.",
    schedulesHeading: "Lecture schedules",
    schedulesEmpty: "No lecture schedules configured.",
    eventsHeading: "Class events",
    eventsEmpty: "No class events published.",
    assignmentsHeading: "Assignments",
    assignmentsEmpty: "No assignments created.",
    scheduleTitle: "Lecture title",
    scheduleLocation: "Location",
    dayOfWeek: "Day of week",
    days: [
      "Monday",
      "Tuesday",
      "Wednesday",
      "Thursday",
      "Friday",
      "Saturday",
      "Sunday",
    ],
    startTime: "Start time",
    endTime: "End time",
    timezone: "Time zone",
    validFrom: "Valid from",
    validUntil: "Valid until",
    eventKind: "Event kind",
    eventKinds: { exam: "Exam", other: "Other event" },
    eventTitle: "Event title",
    eventDescription: "Description",
    eventLocation: "Location",
    startsAt: "Starts at",
    endsAt: "Ends at",
    assignmentKind: "Assignment kind",
    assignmentKinds: { sheet: "Sheet", lab: "Lab" },
    assignmentTitle: "Assignment title",
    resourceUrl: "Resource link",
    dueAt: "Due at",
    released: "Released to students",
    createSchedule: "Add schedule",
    updateSchedule: "Update schedule",
    createEvent: "Publish event",
    updateEvent: "Update event",
    createAssignment: "Create assignment",
    updateAssignment: "Update assignment",
    saved: "Saved.",
    requestsHeading: "Enrollment requests",
    requestsSubtitle:
      "Approve or reject students who asked to join this class.",
    requestsEmpty: "No pending enrollment requests for this class.",
    requestsLoadError: "Could not load enrollment requests.",
    requestedLabel: "Requested",
    requestNoteLabel: "Student note",
    rejectionReason: "Rejection reason",
    rejectionReasonPlaceholder: "Optional reason for the student",
    approve: "Approve",
    reject: "Reject",
    approving: "Approving…",
    rejecting: "Rejecting…",
    requestApproved: (username) => `Approved @${username} to join the class.`,
    requestRejected: (username) => `Rejected @${username}’s request.`,
    reviewError: "Could not review the enrollment request.",
    membersHeading: "Class members",
    membersSubtitle:
      "View class members. Class leaders can manage membership and moderators.",
    membersEmpty: "No members are listed for this class.",
    membersLoadError: "Could not load class members.",
    memberSearchLabel: "Find a student by username",
    memberSearchPlaceholder: "Enter at least 2 characters",
    searchStudents: "Search",
    noStudentsFound: "No available students found.",
    addStudent: "Add to class",
    removeStudent: "Remove student",
    makeModerator: "Make moderator",
    makeStudent: "Remove moderator role",
    studentRole: "Student",
    moderatorRole: "Moderator",
    leaderRole: "Class leader",
    memberAdded: (username) => `@${username} was added to the class.`,
    memberRemoved: (username) => `@${username} was removed from the class.`,
    moderatorMade: (username) => `@${username} is now a class moderator.`,
    moderatorRemoved: (username) => `@${username} is now a student.`,
    memberActionError: "Could not update class membership.",
  },
};

const ar: DashboardStrings = {
  pageTitle: "لوحة التحكم",
  pageSubtitle: "صفوفك ومواعيدك النهائية وخطتك الدراسية في مكان واحد.",
  eyebrow: "مساحة الطالب",
  tabsLabel: "أقسام لوحة التحكم",
  tabs: {
    overview: "نظرة عامة",
    planner: "المخطط",
    insights: "التحليلات",
    manage: "إدارة الصف",
  },
  loading: "جارٍ تحميل لوحة التحكم…",
  loadError: "تعذّر تحميل لوحة التحكم الآن.",
  retry: "إعادة المحاولة",
  greeting: (name) => `مرحبًا بعودتك، ${name}.`,
  saveError: "تعذّر حفظ التغييرات. حاول مرة أخرى.",
  deleteError: "تعذّر حذف هذا العنصر. حاول مرة أخرى.",
  delete: "حذف",
  edit: "تعديل",
  save: "حفظ",
  cancel: "إلغاء",
  close: "إغلاق",
  view: "عرض",
  releasedBadge: "منشور",
  unreleasedBadge: "مسودة",
  loadingEvents: "جارٍ تحميل التقويم…",
  eventsError: "تعذّر تحميل أحداث التقويم.",
  noEvents: "لا توجد أحداث مجدولة في هذه الفترة.",
  types: {
    lecture: "محاضرة",
    assignment: "تكليف",
    exam: "اختبار",
    other: "حدث",
    task: "مهمة",
    study: "جلسة مذاكرة",
  },
  eventStatuses: {
    scheduled: "مجدول",
    unsubmitted: "غير مُسلّم",
    submitted: "تم التسليم",
    overdue: "متأخر",
    todo: "للتنفيذ",
    in_progress: "قيد التنفيذ",
    done: "مكتمل",
    planned: "مخطط",
    completed: "مكتمل",
    cancelled: "ملغي",
  },
  health: {
    on_track: "على المسار",
    needs_attention: "يحتاج انتباهًا",
    at_risk: "في خطر",
  },
  healthReasons: {
    on_track: "التقدم منتظم ولا توجد مواعيد عاجلة. استمر على خطتك الحالية.",
    needs_attention:
      "التقدم أقل من المستهدف أو أن موعدًا نهائيًا يقترب خلال أسبوع.",
    at_risk: "يوجد تكليف متأخر أو موعد نهائي خلال ثلاثة أيام مع تقدم منخفض.",
  },
  priorities: { low: "منخفضة", normal: "عادية", high: "عالية" },
  taskStatuses: { todo: "للتنفيذ", in_progress: "قيد التنفيذ", done: "مكتمل" },
  sessionStatuses: {
    planned: "مخطط",
    completed: "مكتمل",
    cancelled: "ملغي",
  },
  recommendationPriorities: { low: "منخفضة", medium: "متوسطة", high: "عالية" },
  recommendationKinds: {
    overdue_assignment: "تكليف متأخر",
    due_soon: "موعد قريب",
    exam_prep: "الاستعداد للاختبار",
    workload_day: "يوم مزدحم بالمواعيد",
    low_lecture_progress: "تقدم منخفض في المحاضرات",
    no_study: "لا توجد مذاكرة مسجلة",
    plan_session: "خطط لجلسة مذاكرة",
    generic: "اقتراح",
  },
  recommendationText: {
    overdue: (title, days) =>
      `«${title}» متأخر بمقدار ${days} ${days === 1 ? "يوم" : "أيام"}. سلّمه أو قسّمه إلى خطوة صغيرة.`,
    dueSoon: (title, days) =>
      days <= 0
        ? `«${title}» مستحق اليوم. خصص وقتًا مركّزًا له.`
        : `«${title}» مستحق خلال ${days} ${days === 1 ? "يوم" : "أيام"}. ابدأ مبكرًا.`,
    examPrep: (title, days) =>
      days <= 0
        ? `«${title}» اليوم وتقدمك في المادة أقل من 60%. راجع المحاضرات الأساسية أولًا.`
        : `«${title}» بعد ${days} ${days === 1 ? "يوم" : "أيام"} وتقدمك في المادة أقل من 60%. راجع المحاضرات الأساسية أولًا.`,
    workload: (count, date) =>
      `${count} مواعيد نهائية في ${date}. وزّع الاستعداد على أيام أبكر.`,
    lowLectureProgress: (course) =>
      `تقدم المحاضرات في ${course} أقل من 40%. افتح المحاضرة التالية للحاق بالركب.`,
    noStudy: "لا توجد جلسات مذاكرة مكتملة هذا الأسبوع. خطط لجلسة قصيرة.",
    planSession:
      "لديك موعد نهائي قريب ولا توجد جلسة مذاكرة مخططة خلال اليومين القادمين. أضف واحدة إلى المخطط.",
    generic: "راجع المخطط لمعرفة الخطوة التالية.",
  },
  overview: {
    studyHeading: "نظرة على المذاكرة",
    today: "اليوم",
    thisWeek: "هذا الأسبوع",
    goal: "الهدف",
    weeklyGoalLabel: "الهدف الأسبوعي (دقائق)",
    saveGoal: "حفظ الهدف",
    goalSaved: "تم تحديث الهدف الأسبوعي.",
    goalError: "تعذّر تحديث الهدف الأسبوعي.",
    streak: (days) =>
      days === 0 ? "لا يوجد تتابع نشط" : `تتابع مذاكرة ${days} يوم`,
    sessionsThisWeek: (count) => `${count} جلسة هذا الأسبوع`,
    courseHealthHeading: "حالة المواد",
    progress: "التقدم",
    lectures: (done, total) => `فُتحت ${done}/${total} محاضرة`,
    assignments: (done, total) => `أُنجز ${done}/${total} تكليف`,
    nextDeadline: "الموعد التالي",
    noDeadline: "لا يوجد موعد قريب",
    openClass: "فتح الصف",
    manageClass: "إدارة الصف",
    briefingHeading: "موجز اليوم",
    todayLectures: "محاضرات اليوم",
    dueToday: "المستحق اليوم",
    upcomingDeadlines: "مواعيد قادمة",
    plannedSessions: "جلسات مذاكرة مخططة",
    upcomingHeading: "القادم",
    recentActivityHeading: "النشاط الأخير",
    weeklySummaryHeading: "ملخص الأسبوع",
    summaryStudy: "دقائق المذاكرة",
    summaryPrevious: "الأسبوع السابق",
    summarySessions: "الجلسات",
    summaryTasks: "المهام المكتملة",
    summaryAssignments: "التكليفات المُسلّمة",
    summaryActivity: "عناصر النشاط",
    noCourses: "اشترك في صف لعرض حالة المواد والمواعيد النهائية.",
    noBriefing: "لا شيء مستحق أو مجدول اليوم.",
    noUpcoming: "لا توجد أحداث قادمة خلال الأسبوع.",
    noActivity: "لا يوجد نشاط حديث بعد.",
    noRecommendations: "لا توجد اقتراحات الآن.",
    recommendationsHeading: "الاقتراحات",
    viewAllInsights: "عرض كل التحليلات",
    fallbackName: "طالب",
  },
  planner: {
    calendarHeading: "التقويم الأكاديمي",
    views: { month: "شهر", week: "أسبوع", day: "يوم" },
    previous: "السابق",
    next: "التالي",
    today: "اليوم",
    filtersLabel: "عوامل تصفية التقويم",
    allCourses: "كل الصفوف",
    courseFilterLabel: "تصفية حسب الصف",
    typeFilterLabel: "تصفية حسب النوع",
    eventDetailsHeading: "تفاصيل الحدث",
    selectEvent: "اختر حدثًا لعرض تفاصيله.",
    timeLabel: "الوقت",
    courseLabel: "الصف",
    locationLabel: "المكان",
    statusLabel: "الحالة",
    openLink: "فتح",
    moreEvents: (count) => `+${count} أخرى`,
    tasksHeading: "المهام الشخصية",
    tasksEmpty: "لا توجد مهام شخصية بعد.",
    newTask: "مهمة جديدة",
    editTask: "تعديل المهمة",
    taskTitle: "عنوان المهمة",
    taskNotes: "ملاحظات",
    taskCourse: "الصف",
    noCourse: "بدون صف",
    taskDue: "تاريخ الاستحقاق",
    taskPriority: "الأولوية",
    taskEstimate: "الدقائق المقدرة",
    taskStatusFilter: "تصفية حالة المهام",
    allTasks: "الكل",
    openTasks: "مفتوحة",
    doneTasks: "مكتملة",
    markInProgress: "ابدأ",
    markDone: "إكمال",
    reopen: "إعادة فتح",
    taskSaved: "تم حفظ المهمة.",
    taskDeleted: "تم حذف المهمة.",
    tasksLoadError: "تعذّر تحميل المهام الشخصية.",
    sessionsHeading: "جلسات المذاكرة",
    sessionsEmpty: "لا توجد جلسات مذاكرة بعد.",
    newSession: "جلسة جديدة",
    editSession: "تعديل الجلسة",
    sessionTitle: "عنوان الجلسة",
    sessionCourse: "الصف",
    sessionTask: "المهمة المرتبطة",
    noLinkedTask: "بدون مهمة",
    sessionStart: "تاريخ البدء",
    sessionMinutes: "الدقائق المخططة",
    sessionComplete: "إكمال",
    sessionCancel: "إلغاء الجلسة",
    sessionReopen: "إعادة فتح الجلسة",
    sessionSaved: "تم حفظ الجلسة.",
    sessionDeleted: "تم حذف الجلسة.",
    sessionsLoadError: "تعذّر تحميل جلسات المذاكرة.",
    timerHeading: "مؤقت التركيز",
    timerTitle: "اسم المؤقت",
    timerStart: "بدء المؤقت",
    timerPause: "إيقاف مؤقت",
    timerReset: "إعادة تعيين",
    timerLog: "إنهاء وتسجيل",
    timerDefaultTitle: "مذاكرة مركّزة",
    timerLogged: "تم تسجيل جلسة المذاكرة.",
    timerLogError: "تعذّر تسجيل جلسة المؤقت.",
    goalHeading: "الهدف الأسبوعي للمذاكرة",
    goalInputLabel: "الهدف الأسبوعي (دقائق)",
    minutesShort: (minutes) => `${minutes} دقيقة`,
  },
  insights: {
    heading: "تحليلات حتمية",
    subtitle:
      "تُولَّد هذه الاقتراحات من قواعد ثابتة وقابلة للتفسير بناءً على مواعيدك وتقدمك ودقائق مذاكرتك، دون استخدام خدمة ذكاء اصطناعي خارجية.",
    basisLabel: "سبب الظهور",
    open: "فتح",
    examRulesHeading: "كيف تُحسب الحالة",
    courseReasonsHeading: "تفصيل المواد",
    studyPatternHeading: "نمط المذاكرة (آخر 7 أيام)",
    activeDays: (count) => `${count} أيام نشطة`,
  },
  manage: {
    heading: "تخطيط الصف",
    subtitle:
      "اضبط جداول المحاضرات المتكررة وانشر أحداث الصف وأدر مواعيد التكليفات.",
    courseLabel: "الصف",
    loadError: "تعذّر تحميل بيانات تخطيط الصف.",
    schedulesHeading: "جداول المحاضرات",
    schedulesEmpty: "لم تُضبط جداول محاضرات.",
    eventsHeading: "أحداث الصف",
    eventsEmpty: "لم تُنشر أحداث للصف.",
    assignmentsHeading: "التكليفات",
    assignmentsEmpty: "لم تُنشأ تكليفات.",
    scheduleTitle: "عنوان المحاضرة",
    scheduleLocation: "المكان",
    dayOfWeek: "يوم الأسبوع",
    days: [
      "الاثنين",
      "الثلاثاء",
      "الأربعاء",
      "الخميس",
      "الجمعة",
      "السبت",
      "الأحد",
    ],
    startTime: "وقت البدء",
    endTime: "وقت الانتهاء",
    timezone: "المنطقة الزمنية",
    validFrom: "صالح من",
    validUntil: "صالح حتى",
    eventKind: "نوع الحدث",
    eventKinds: { exam: "اختبار", other: "حدث آخر" },
    eventTitle: "عنوان الحدث",
    eventDescription: "الوصف",
    eventLocation: "المكان",
    startsAt: "يبدأ في",
    endsAt: "ينتهي في",
    assignmentKind: "نوع التكليف",
    assignmentKinds: { sheet: "شيت", lab: "لاب" },
    assignmentTitle: "عنوان التكليف",
    resourceUrl: "رابط المصدر",
    dueAt: "مستحق في",
    released: "منشور للطلاب",
    createSchedule: "إضافة جدول",
    updateSchedule: "تحديث الجدول",
    createEvent: "نشر الحدث",
    updateEvent: "تحديث الحدث",
    createAssignment: "إنشاء تكليف",
    updateAssignment: "تحديث التكليف",
    saved: "تم الحفظ.",
    requestsHeading: "طلبات الالتحاق",
    requestsSubtitle:
      "وافق على الطلاب الذين طلبوا الانضمام إلى هذا الصف أو ارفض طلباتهم.",
    requestsEmpty: "لا توجد طلبات التحاق معلقة لهذا الصف.",
    requestsLoadError: "تعذّر تحميل طلبات الالتحاق.",
    requestedLabel: "تاريخ الطلب",
    requestNoteLabel: "ملاحظة الطالب",
    rejectionReason: "سبب الرفض",
    rejectionReasonPlaceholder: "سبب اختياري للطالب",
    approve: "قبول",
    reject: "رفض",
    approving: "جارٍ القبول…",
    rejecting: "جارٍ الرفض…",
    requestApproved: (username) => `تم قبول @${username} للانضمام إلى الصف.`,
    requestRejected: (username) => `تم رفض طلب @${username}.`,
    reviewError: "تعذّر مراجعة طلب الالتحاق.",
    membersHeading: "أعضاء الصف",
    membersSubtitle:
      "اعرض أعضاء الصف. يمكن لقائد الصف إدارة العضوية والمشرفين.",
    membersEmpty: "لا يوجد أعضاء مسجلون في هذا الصف.",
    membersLoadError: "تعذّر تحميل أعضاء الصف.",
    memberSearchLabel: "ابحث عن طالب باسم المستخدم",
    memberSearchPlaceholder: "أدخل حرفين على الأقل",
    searchStudents: "بحث",
    noStudentsFound: "لم يتم العثور على طلاب متاحين.",
    addStudent: "إضافة إلى الصف",
    removeStudent: "إزالة الطالب",
    makeModerator: "تعيين مشرف",
    makeStudent: "إزالة دور المشرف",
    studentRole: "طالب",
    moderatorRole: "مشرف",
    leaderRole: "قائد الصف",
    memberAdded: (username) => `تمت إضافة @${username} إلى الصف.`,
    memberRemoved: (username) => `تمت إزالة @${username} من الصف.`,
    moderatorMade: (username) => `أصبح @${username} مشرفًا للصف.`,
    moderatorRemoved: (username) => `أصبح @${username} طالبًا.`,
    memberActionError: "تعذّر تحديث عضوية الصف.",
  },
};

export function getDashboardStrings(locale: SupportedLocale): DashboardStrings {
  return locale === "ar" ? ar : en;
}

export function formatDayName(index: number, locale: SupportedLocale): string {
  const date = new Date(2026, 0, 5 + index); // 2026-01-05 is a Monday
  return new Intl.DateTimeFormat(
    locale === "ar" ? "ar-EG-u-nu-latn" : "en-GB",
    { weekday: "long" },
  ).format(date);
}
