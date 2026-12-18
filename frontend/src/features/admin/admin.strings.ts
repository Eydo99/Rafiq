import type { SupportedLocale } from "../../config/env.config";

export type AdminClassStatus = "active" | "upcoming" | "completed" | "archived";

export interface AdminStrings {
  readonly pageTitle: string;
  readonly pageSubtitle: string;
  readonly eyebrow: string;
  readonly tabsLabel: string;
  readonly tabs: {
    readonly overview: string;
    readonly users: string;
    readonly classes: string;
    readonly requests: string;
    readonly resources: string;
    readonly moderation: string;
    readonly audit: string;
  };
  readonly loading: string;
  readonly loadError: string;
  readonly retry: string;
  readonly actionError: string;
  readonly apply: string;
  readonly cancel: string;
  readonly edit: string;
  readonly all: string;
  readonly forbidden: {
    readonly eyebrow: string;
    readonly title: string;
    readonly subtitle: string;
    readonly backToStudent: string;
  };
  readonly overview: {
    readonly metricsHeading: string;
    readonly metricsHint: string;
    readonly totalUsers: string;
    readonly adminCount: string;
    readonly mfaEnabledUsers: string;
    readonly totalCourses: string;
    readonly activeCourses: string;
    readonly pendingEnrollmentRequests: string;
    readonly totalResources: string;
    readonly unreleasedResources: string;
    readonly cachedPdfCount: string;
    readonly cachedPdfBytes: string;
    readonly openChatReports: string;
    readonly activeChatMutes: string;
    readonly lockedChatRooms: string;
    readonly studyMinutesLast7Days: string;
    readonly minutes: (count: number) => string;
    readonly recentAuditHeading: string;
    readonly recentAuditHint: string;
  };
  readonly users: {
    readonly heading: string;
    readonly subtitle: string;
    readonly searchLabel: string;
    readonly searchPlaceholder: string;
    readonly roleFilterLabel: string;
    readonly roleFilterPlaceholder: string;
    readonly adminFilter: string;
    readonly searchPrompt: string;
    readonly studentRole: string;
    readonly adminRole: string;
    readonly listEmpty: string;
    readonly mfaActive: string;
    readonly mfaPending: string;
    readonly mfaOff: string;
    readonly passwordAuth: string;
    readonly googleAuth: string;
    readonly enrolledClasses: (count: number) => string;
    readonly joinedLabel: string;
    readonly makeAdmin: string;
    readonly removeAdmin: string;
    readonly removeStudent: string;
    readonly addStudent: string;
    readonly rolesRequired: string;
    readonly rolesUpdated: (username: string) => string;
    readonly resetMfa: string;
    readonly mfaReset: (username: string) => string;
    readonly noUsername: string;
  };
  readonly classes: {
    readonly heading: string;
    readonly subtitle: string;
    readonly searchLabel: string;
    readonly searchPlaceholder: string;
    readonly statusFilterLabel: string;
    readonly allStatuses: string;
    readonly semesterFilterLabel: string;
    readonly allSemesters: string;
    readonly statuses: Record<AdminClassStatus, string>;
    readonly listEmpty: string;
    readonly newClass: string;
    readonly createHeading: string;
    readonly editHeading: string;
    readonly name: string;
    readonly code: string;
    readonly description: string;
    readonly lecturerName: string;
    readonly teachingAssistants: string;
    readonly semester: string;
    readonly academicYear: string;
    readonly academicLevel: string;
    readonly bylawsYear: string;
    readonly status: string;
    readonly createSubmit: string;
    readonly updateSubmit: string;
    readonly nameRequired: string;
    readonly classCreated: (name: string) => string;
    readonly classUpdated: (name: string) => string;
    readonly members: (count: number) => string;
    readonly pendingRequests: (count: number) => string;
    readonly resources: (count: number) => string;
    readonly schedules: (count: number) => string;
    readonly events: (count: number) => string;
    readonly leadersHeading: string;
    readonly noLeaders: string;
    readonly assignRole: string;
    readonly assignRoleHeading: (name: string) => string;
    readonly userSearchLabel: string;
    readonly userSearchPlaceholder: string;
    readonly userSearchSubmit: string;
    readonly userSearchPrompt: string;
    readonly userSearchEmpty: string;
    readonly userSearchError: string;
    readonly userResultsLabel: string;
    readonly selectedUserLabel: string;
    readonly classRoleLabel: string;
    readonly roleOptions: Record<"STUDENT" | "LEADER" | "MODERATOR", string>;
    readonly reasonLabel: string;
    readonly assignSubmit: string;
    readonly roleAssigned: (username: string, course: string) => string;
  };
  readonly requests: {
    readonly heading: string;
    readonly subtitle: string;
    readonly filterLabel: string;
    readonly statuses: {
      readonly pending: string;
      readonly approved: string;
      readonly rejected: string;
    };
    readonly listEmpty: string;
    readonly requestedLabel: string;
    readonly reviewedLabel: string;
    readonly noteLabel: string;
    readonly rejectionReasonLabel: string;
    readonly rejectionReasonPlaceholder: string;
    readonly approve: string;
    readonly reject: string;
    readonly approvedToast: (username: string) => string;
    readonly rejectedToast: (username: string) => string;
  };
  readonly resources: {
    readonly heading: string;
    readonly subtitle: string;
    readonly searchLabel: string;
    readonly searchPlaceholder: string;
    readonly courseFilterLabel: string;
    readonly allCourses: string;
    readonly cachedOnly: string;
    readonly listEmpty: string;
    readonly published: string;
    readonly unpublished: string;
    readonly cachedBadge: string;
    readonly notCachedBadge: string;
    readonly createdLabel: string;
    readonly cachedAtLabel: string;
    readonly openLink: string;
    readonly publish: string;
    readonly unpublish: string;
    readonly releasePublished: (title: string) => string;
    readonly releaseUnpublished: (title: string) => string;
    readonly purgeCache: string;
    readonly cachePurged: (title: string) => string;
  };
  readonly moderation: {
    readonly heading: string;
    readonly subtitle: string;
    readonly reportsHeading: string;
    readonly reportsEmpty: string;
    readonly lockedRoomsHeading: string;
    readonly lockedRoomsEmpty: string;
    readonly mutesHeading: string;
    readonly mutesEmpty: string;
    readonly authorLabel: string;
    readonly reporterLabel: string;
    readonly reasonLabel: string;
    readonly noteLabel: string;
    readonly createdLabel: string;
    readonly deleteMessage: string;
    readonly actionReport: string;
    readonly dismissReport: string;
    readonly reportActioned: string;
    readonly reportDismissed: string;
    readonly unlockRoom: string;
    readonly roomUnlocked: string;
    readonly liftMute: string;
    readonly muteLifted: string;
    readonly mutedByLabel: string;
    readonly expiresLabel: string;
    readonly noExpiry: string;
  };
  readonly audit: {
    readonly heading: string;
    readonly subtitle: string;
    readonly actionFilterLabel: string;
    readonly actionFilterPlaceholder: string;
    readonly limitLabel: string;
    readonly listEmpty: string;
    readonly targetLabel: string;
    readonly reasonLabel: string;
    readonly actorLabel: string;
  };
}

const en: AdminStrings = {
  pageTitle: "Admin console",
  pageSubtitle:
    "Manage users, classes, resources, and moderation across Rafiq.",
  eyebrow: "Platform administration",
  tabsLabel: "Admin console sections",
  tabs: {
    overview: "Overview",
    users: "Users & security",
    classes: "Classes",
    requests: "Enrollment requests",
    resources: "Resources & cache",
    moderation: "Moderation",
    audit: "Audit log",
  },
  loading: "Loading admin data…",
  loadError: "Could not load this section right now.",
  retry: "Try again",
  actionError: "Could not complete this action. Please try again.",
  apply: "Apply",
  cancel: "Cancel",
  edit: "Edit",
  all: "All",
  forbidden: {
    eyebrow: "Restricted area",
    title: "Admins only",
    subtitle: "You don’t have access to the platform admin console.",
    backToStudent: "Back to student dashboard",
  },
  overview: {
    metricsHeading: "Platform overview",
    metricsHint: "Live totals across accounts, classes, resources, and chat.",
    totalUsers: "Total users",
    adminCount: "Admin accounts",
    mfaEnabledUsers: "MFA enabled",
    totalCourses: "Total classes",
    activeCourses: "Active classes",
    pendingEnrollmentRequests: "Pending enrollment requests",
    totalResources: "Total resources",
    unreleasedResources: "Unpublished resources",
    cachedPdfCount: "Cached PDFs",
    cachedPdfBytes: "PDF cache size",
    openChatReports: "Open chat reports",
    activeChatMutes: "Active chat mutes",
    lockedChatRooms: "Locked chat rooms",
    studyMinutesLast7Days: "Study minutes (last 7 days)",
    minutes: (count) => `${count} min`,
    recentAuditHeading: "Recent admin activity",
    recentAuditHint: "Latest 10 privileged actions.",
  },
  users: {
    heading: "Users & security",
    subtitle:
      "Search accounts, adjust platform roles, and clear locked-out authenticators.",
    searchLabel: "Search users",
    searchPlaceholder: "Username or email",
    roleFilterLabel: "Role filter",
    roleFilterPlaceholder: "Select a filter",
    adminFilter: "All admins",
    searchPrompt:
      "Search by username or email, or choose “All admins” to load accounts.",
    studentRole: "Student",
    adminRole: "Admin",
    listEmpty: "No users match these filters.",
    mfaActive: "MFA active",
    mfaPending: "MFA pending",
    mfaOff: "MFA off",
    passwordAuth: "Password",
    googleAuth: "Google",
    enrolledClasses: (count) =>
      `${count} ${count === 1 ? "class" : "classes"} joined`,
    joinedLabel: "Joined",
    makeAdmin: "Make admin",
    removeAdmin: "Remove admin",
    removeStudent: "Remove student",
    addStudent: "Add student",
    rolesRequired: "A user needs at least one role.",
    rolesUpdated: (username) => `Updated roles for @${username}.`,
    resetMfa: "Reset MFA",
    mfaReset: (username) => `Cleared MFA for @${username}.`,
    noUsername: "unknown",
  },
  classes: {
    heading: "Classes",
    subtitle:
      "Create and update classes, then assign class leaders or moderators.",
    searchLabel: "Search classes",
    searchPlaceholder: "Class name or code",
    statusFilterLabel: "Class status",
    allStatuses: "All statuses",
    semesterFilterLabel: "Semester",
    allSemesters: "All semesters",
    statuses: {
      active: "Active",
      upcoming: "Upcoming",
      completed: "Completed",
      archived: "Archived",
    },
    listEmpty: "No classes match these filters.",
    newClass: "New class",
    createHeading: "Create a class",
    editHeading: "Edit class",
    name: "Class name",
    code: "Class code",
    description: "Description",
    lecturerName: "Lecturer",
    teachingAssistants: "Teaching assistants",
    semester: "Semester",
    academicYear: "Academic year",
    academicLevel: "Academic level",
    bylawsYear: "Bylaws year",
    status: "Status",
    createSubmit: "Create class",
    updateSubmit: "Save changes",
    nameRequired: "Class name is required.",
    classCreated: (name) => `Created class “${name}”.`,
    classUpdated: (name) => `Updated class “${name}”.`,
    members: (count) => `${count} members`,
    pendingRequests: (count) => `${count} pending`,
    resources: (count) => `${count} resources`,
    schedules: (count) => `${count} schedules`,
    events: (count) => `${count} events`,
    leadersHeading: "Assigned class roles",
    noLeaders: "No class leader assigned yet.",
    assignRole: "Assign class role",
    assignRoleHeading: (name) => `Assign a class role in ${name}`,
    userSearchLabel: "Search users",
    userSearchPlaceholder: "Username or email",
    userSearchSubmit: "Search",
    userSearchPrompt:
      "Search by username or email, then pick the user from the results.",
    userSearchEmpty: "No users match this search.",
    userSearchError: "Could not search users right now.",
    userResultsLabel: "Matching users",
    selectedUserLabel: "Selected user",
    classRoleLabel: "Class role",
    roleOptions: {
      STUDENT: "Student",
      LEADER: "Class leader",
      MODERATOR: "Moderator",
    },
    reasonLabel: "Reason (optional)",
    assignSubmit: "Save class role",
    roleAssigned: (username, course) => `Assigned @${username} in ${course}.`,
  },
  requests: {
    heading: "Enrollment requests",
    subtitle: "Approve or reject students waiting to join a class.",
    filterLabel: "Request status",
    statuses: {
      pending: "Pending",
      approved: "Approved",
      rejected: "Rejected",
    },
    listEmpty: "No enrollment requests in this view.",
    requestedLabel: "Requested",
    reviewedLabel: "Reviewed",
    noteLabel: "Student note",
    rejectionReasonLabel: "Rejection reason",
    rejectionReasonPlaceholder: "Optional reason for the student",
    approve: "Approve",
    reject: "Reject",
    approvedToast: (username) => `Approved @${username} to join the class.`,
    rejectedToast: (username) => `Rejected @${username}’s request.`,
  },
  resources: {
    heading: "Resources & PDF cache",
    subtitle:
      "Publish or unpublish class resources and remove cached PDF copies.",
    searchLabel: "Search resources",
    searchPlaceholder: "Title, class, or code",
    courseFilterLabel: "Class filter",
    allCourses: "All classes",
    cachedOnly: "Cached PDFs only",
    listEmpty: "No resources match these filters.",
    published: "Published",
    unpublished: "Unpublished",
    cachedBadge: "PDF cached",
    notCachedBadge: "Not cached",
    createdLabel: "Created",
    cachedAtLabel: "Cached",
    openLink: "Open resource",
    publish: "Publish",
    unpublish: "Unpublish",
    releasePublished: (title) => `Published “${title}”.`,
    releaseUnpublished: (title) => `Unpublished “${title}”.`,
    purgeCache: "Purge PDF cache",
    cachePurged: (title) => `Purged cached PDF for “${title}”.`,
  },
  moderation: {
    heading: "Moderation",
    subtitle:
      "Review reported chat messages, unlock rooms, and lift active mutes.",
    reportsHeading: "Open chat reports",
    reportsEmpty: "No open chat reports. You’re all caught up.",
    lockedRoomsHeading: "Locked chat rooms",
    lockedRoomsEmpty: "No locked chat rooms right now.",
    mutesHeading: "Active chat mutes",
    mutesEmpty: "No active chat mutes right now.",
    authorLabel: "Message author",
    reporterLabel: "Reported by",
    reasonLabel: "Reason",
    noteLabel: "Note",
    createdLabel: "Reported",
    deleteMessage: "Also delete the reported message",
    actionReport: "Action report",
    dismissReport: "Dismiss",
    reportActioned: "Report marked as actioned.",
    reportDismissed: "Report dismissed.",
    unlockRoom: "Unlock room",
    roomUnlocked: "Chat room unlocked.",
    liftMute: "Lift mute",
    muteLifted: "Chat mute lifted.",
    mutedByLabel: "Muted by",
    expiresLabel: "Expires",
    noExpiry: "No expiry",
  },
  audit: {
    heading: "Audit log",
    subtitle:
      "Every privileged admin write is recorded here with its actor and reason.",
    actionFilterLabel: "Action filter",
    actionFilterPlaceholder: "e.g. UPDATE_USER_ROLES",
    limitLabel: "Entries",
    listEmpty: "No audit entries match this filter.",
    targetLabel: "Target",
    reasonLabel: "Reason",
    actorLabel: "Actor",
  },
};

const ar: AdminStrings = {
  pageTitle: "لوحة الإدارة",
  pageSubtitle: "أدر المستخدمين والصفوف والمصادر والإشراف في منصة رفيق.",
  eyebrow: "إدارة المنصة",
  tabsLabel: "أقسام لوحة الإدارة",
  tabs: {
    overview: "نظرة عامة",
    users: "المستخدمون والأمان",
    classes: "الصفوف",
    requests: "طلبات الالتحاق",
    resources: "المصادر والتخزين المؤقت",
    moderation: "الإشراف",
    audit: "سجل التدقيق",
  },
  loading: "جارٍ تحميل بيانات الإدارة…",
  loadError: "تعذّر تحميل هذا القسم الآن.",
  retry: "إعادة المحاولة",
  actionError: "تعذّر إتمام هذا الإجراء. حاول مرة أخرى.",
  apply: "تطبيق",
  cancel: "إلغاء",
  edit: "تعديل",
  all: "الكل",
  forbidden: {
    eyebrow: "منطقة مقيّدة",
    title: "للمسؤولين فقط",
    subtitle: "ليس لديك صلاحية الدخول إلى لوحة إدارة المنصة.",
    backToStudent: "العودة إلى لوحة الطالب",
  },
  overview: {
    metricsHeading: "نظرة عامة على المنصة",
    metricsHint: "إجماليات مباشرة للحسابات والصفوف والمصادر والدردشة.",
    totalUsers: "إجمالي المستخدمين",
    adminCount: "حسابات الإدارة",
    mfaEnabledUsers: "المصادقة الثنائية المفعّلة",
    totalCourses: "إجمالي الصفوف",
    activeCourses: "الصفوف النشطة",
    pendingEnrollmentRequests: "طلبات الالتحاق المعلّقة",
    totalResources: "إجمالي المصادر",
    unreleasedResources: "مصادر غير منشورة",
    cachedPdfCount: "ملفات PDF المخزّنة مؤقتًا",
    cachedPdfBytes: "حجم ذاكرة PDF المؤقتة",
    openChatReports: "بلاغات الدردشة المفتوحة",
    activeChatMutes: "حالات الكتم النشطة",
    lockedChatRooms: "غرف الدردشة المقفلة",
    studyMinutesLast7Days: "دقائق المذاكرة (آخر 7 أيام)",
    minutes: (count) => `${count} دقيقة`,
    recentAuditHeading: "أحدث إجراءات الإدارة",
    recentAuditHint: "آخر 10 إجراءات مقيّدة.",
  },
  users: {
    heading: "المستخدمون والأمان",
    subtitle:
      "ابحث في الحسابات وعدّل أدوار المنصة وامسح إعدادات المصادقة للحسابات المحظورة.",
    searchLabel: "البحث في المستخدمين",
    searchPlaceholder: "اسم المستخدم أو البريد الإلكتروني",
    roleFilterLabel: "تصفية حسب الدور",
    roleFilterPlaceholder: "اختر عامل تصفية",
    adminFilter: "كل المسؤولين",
    searchPrompt:
      "ابحث باسم المستخدم أو البريد الإلكتروني، أو اختر «كل المسؤولين» لعرض الحسابات.",
    studentRole: "طالب",
    adminRole: "مسؤول",
    listEmpty: "لا يوجد مستخدمون يطابقون عوامل التصفية.",
    mfaActive: "المصادقة الثنائية مفعّلة",
    mfaPending: "المصادقة الثنائية معلّقة",
    mfaOff: "المصادقة الثنائية متوقفة",
    passwordAuth: "كلمة مرور",
    googleAuth: "جوجل",
    enrolledClasses: (count) => `${count} صف منضم`,
    joinedLabel: "تاريخ الانضمام",
    makeAdmin: "تعيين كمسؤول",
    removeAdmin: "إزالة دور المسؤول",
    removeStudent: "إزالة دور الطالب",
    addStudent: "إضافة دور الطالب",
    rolesRequired: "يحتاج المستخدم إلى دور واحد على الأقل.",
    rolesUpdated: (username) => `تم تحديث أدوار @${username}.`,
    resetMfa: "إعادة تعيين المصادقة الثنائية",
    mfaReset: (username) => `تم مسح المصادقة الثنائية لـ @${username}.`,
    noUsername: "غير معروف",
  },
  classes: {
    heading: "الصفوف",
    subtitle: "أنشئ الصفوف وحدّثها ثم عيّن رؤساء الصفوف أو المشرفين.",
    searchLabel: "البحث في الصفوف",
    searchPlaceholder: "اسم الصف أو الكود",
    statusFilterLabel: "حالة الصف",
    allStatuses: "كل الحالات",
    semesterFilterLabel: "الفصل الدراسي",
    allSemesters: "كل الفصول",
    statuses: {
      active: "نشط",
      upcoming: "قادم",
      completed: "مكتمل",
      archived: "مؤرشف",
    },
    listEmpty: "لا توجد صفوف تطابق عوامل التصفية.",
    newClass: "صف جديد",
    createHeading: "إنشاء صف",
    editHeading: "تعديل الصف",
    name: "اسم الصف",
    code: "كود الصف",
    description: "الوصف",
    lecturerName: "المحاضر",
    teachingAssistants: "معيدو المادة",
    semester: "الفصل الدراسي",
    academicYear: "العام الدراسي",
    academicLevel: "الفرقة الدراسية",
    bylawsYear: "سنة اللائحة",
    status: "الحالة",
    createSubmit: "إنشاء الصف",
    updateSubmit: "حفظ التغييرات",
    nameRequired: "اسم الصف مطلوب.",
    classCreated: (name) => `تم إنشاء الصف «${name}».`,
    classUpdated: (name) => `تم تحديث الصف «${name}».`,
    members: (count) => `${count} عضو`,
    pendingRequests: (count) => `${count} طلب معلّق`,
    resources: (count) => `${count} مصدر`,
    schedules: (count) => `${count} جدول`,
    events: (count) => `${count} حدث`,
    leadersHeading: "أدوار الصف المعيّنة",
    noLeaders: "لم يُعيَّن رئيس صف بعد.",
    assignRole: "تعيين دور في الصف",
    assignRoleHeading: (name) => `تعيين دور في ${name}`,
    userSearchLabel: "البحث عن المستخدمين",
    userSearchPlaceholder: "اسم المستخدم أو البريد الإلكتروني",
    userSearchSubmit: "بحث",
    userSearchPrompt:
      "ابحث باسم المستخدم أو البريد الإلكتروني ثم اختر المستخدم من النتائج.",
    userSearchEmpty: "لا يوجد مستخدمون يطابقون هذا البحث.",
    userSearchError: "تعذّر البحث عن المستخدمين الآن.",
    userResultsLabel: "المستخدمون المطابقون",
    selectedUserLabel: "المستخدم المختار",
    classRoleLabel: "دور الصف",
    roleOptions: {
      STUDENT: "طالب",
      LEADER: "رئيس الصف",
      MODERATOR: "مشرف",
    },
    reasonLabel: "السبب (اختياري)",
    assignSubmit: "حفظ دور الصف",
    roleAssigned: (username, course) => `تم تعيين @${username} في ${course}.`,
  },
  requests: {
    heading: "طلبات الالتحاق",
    subtitle: "وافق على طلبات الطلاب المنتظرين للانضمام إلى الصف أو ارفضها.",
    filterLabel: "حالة الطلب",
    statuses: {
      pending: "معلّق",
      approved: "مقبول",
      rejected: "مرفوض",
    },
    listEmpty: "لا توجد طلبات التحاق في هذا العرض.",
    requestedLabel: "تاريخ الطلب",
    reviewedLabel: "تاريخ المراجعة",
    noteLabel: "ملاحظة الطالب",
    rejectionReasonLabel: "سبب الرفض",
    rejectionReasonPlaceholder: "سبب اختياري للطالب",
    approve: "قبول",
    reject: "رفض",
    approvedToast: (username) => `تم قبول @${username} للانضمام إلى الصف.`,
    rejectedToast: (username) => `تم رفض طلب @${username}.`,
  },
  resources: {
    heading: "المصادر وذاكرة PDF المؤقتة",
    subtitle: "انشر مصادر الصفوف أو أخفها وامسح نسخ PDF المخزّنة مؤقتًا.",
    searchLabel: "البحث في المصادر",
    searchPlaceholder: "العنوان أو الصف أو الكود",
    courseFilterLabel: "تصفية حسب الصف",
    allCourses: "كل الصفوف",
    cachedOnly: "ملفات PDF المخزّنة فقط",
    listEmpty: "لا توجد مصادر تطابق عوامل التصفية.",
    published: "منشور",
    unpublished: "غير منشور",
    cachedBadge: "PDF مخزّن مؤقتًا",
    notCachedBadge: "غير مخزّن مؤقتًا",
    createdLabel: "تاريخ الإنشاء",
    cachedAtLabel: "تاريخ التخزين",
    openLink: "فتح المصدر",
    publish: "نشر",
    unpublish: "إلغاء النشر",
    releasePublished: (title) => `تم نشر «${title}».`,
    releaseUnpublished: (title) => `تم إلغاء نشر «${title}».`,
    purgeCache: "مسح ذاكرة PDF المؤقتة",
    cachePurged: (title) => `تم مسح نسخة PDF المخزّنة لـ «${title}».`,
  },
  moderation: {
    heading: "الإشراف",
    subtitle:
      "راجع بلاغات رسائل الدردشة وافتح الغرف المقفلة وألغِ حالات الكتم النشطة.",
    reportsHeading: "بلاغات الدردشة المفتوحة",
    reportsEmpty: "لا توجد بلاغات دردشة مفتوحة. كل شيء تحت السيطرة.",
    lockedRoomsHeading: "غرف الدردشة المقفلة",
    lockedRoomsEmpty: "لا توجد غرف دردشة مقفلة الآن.",
    mutesHeading: "حالات الكتم النشطة في الدردشة",
    mutesEmpty: "لا توجد حالات كتم نشطة الآن.",
    authorLabel: "كاتب الرسالة",
    reporterLabel: "صاحب البلاغ",
    reasonLabel: "السبب",
    noteLabel: "ملاحظة",
    createdLabel: "تاريخ البلاغ",
    deleteMessage: "حذف الرسالة المُبلّغ عنها أيضًا",
    actionReport: "اتخاذ إجراء",
    dismissReport: "تجاهل البلاغ",
    reportActioned: "تم تسجيل البلاغ كإجراء مُتخذ.",
    reportDismissed: "تم تجاهل البلاغ.",
    unlockRoom: "فتح الغرفة",
    roomUnlocked: "تم فتح غرفة الدردشة.",
    liftMute: "إلغاء الكتم",
    muteLifted: "تم إلغاء كتم الدردشة.",
    mutedByLabel: "كتمه",
    expiresLabel: "ينتهي في",
    noExpiry: "بدون انتهاء",
  },
  audit: {
    heading: "سجل التدقيق",
    subtitle: "يُسجَّل هنا كل إجراء إداري مقيّد مع منفّذه والسبب وراءه.",
    actionFilterLabel: "تصفية حسب الإجراء",
    actionFilterPlaceholder: "مثال: UPDATE_USER_ROLES",
    limitLabel: "عدد السجلات",
    listEmpty: "لا توجد سجلات تدقيق تطابق هذه التصفية.",
    targetLabel: "الهدف",
    reasonLabel: "السبب",
    actorLabel: "المنفّذ",
  },
};

export function getAdminStrings(locale: SupportedLocale): AdminStrings {
  return locale === "ar" ? ar : en;
}
