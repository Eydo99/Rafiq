import { useCallback, useEffect, useMemo, useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { useAppConfig } from "../../controllers/AppConfigContext";
import type { CourseOptionDto } from "../../models/interfaces/dashboard.dto";
import type {
  CollisionDto,
  DeadlinesBoardDto,
  FreeSlotDto,
  PlannerEventDto,
  PlannerNoteDto,
  PlannerSettingsDto,
  PlannerViewMode,
  StudySuggestionDto,
  SuggestionsResponseDto,
  TermWeekLoadDto,
  TimetableDto,
} from "../../models/interfaces/planner.dto";
import { invalidateAllApiCaches } from "../../services/ApiCache";
import { DashboardApiService } from "../../services/DashboardApiService";
import { PlannerApiService } from "../../services/PlannerApiService";
import { LeaderAutomationDrawer } from "./LeaderAutomationDrawer";
import { getPlannerStrings } from "./planner.strings";
import {
  addDaysLocal,
  addMonthsLocal,
  customMonthGridDates,
  customWeekDates,
  endOfDayLocal,
  isoDayOfWeek,
  layoutAuxiliaryBlocks,
  layoutDayTimedEvents,
  localDateKey,
  parseLocalDateKey,
  startOfDayLocal,
} from "./plannerLayout";
import styles from "./PlannerPage.module.css";
import { RichNoteEditor } from "./RichNoteEditor";

const defaultPlannerService = new PlannerApiService();
const defaultDashboardService = new DashboardApiService();

type ScheduleGroupId = "all" | "college" | "deadlines" | "study" | "personal";
type GridDensity = "compact" | "comfy" | "spacious";

const DENSITY_HEIGHT_PX: Record<GridDensity, number> = {
  compact: 46,
  comfy: 58,
  spacious: 78,
};

const CARD_SWATCHES = [
  "#0f766e",
  "#1d4ed8",
  "#7c3aed",
  "#db2777",
  "#b45309",
  "#059669",
  "#0284c7",
  "#475569",
] as const;

const DURATION_PRESETS_MIN = [30, 45, 60, 90, 120, 180, 240] as const;

const ICS_DAY_CODES: Record<number, string> = {
  1: "MO",
  2: "TU",
  3: "WE",
  4: "TH",
  5: "FR",
  6: "SA",
  7: "SU",
};

function parseViewParam(raw: string | null): PlannerViewMode {
  if (
    raw === "week" ||
    raw === "day" ||
    raw === "month" ||
    raw === "agenda" ||
    raw === "deadlines" ||
    raw === "term"
  ) {
    return raw;
  }
  return "week";
}

function toDatetimeLocalValue(d: Date): string {
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(
    d.getHours(),
  )}:${pad(d.getMinutes())}`;
}

function formatShortTime(iso: string, locale: string): string {
  return new Intl.DateTimeFormat(locale === "ar" ? "ar-EG" : "en-US", {
    hour: "2-digit",
    minute: "2-digit",
  }).format(new Date(iso));
}

function formatDayShort(d: Date, locale: string): string {
  return new Intl.DateTimeFormat(locale === "ar" ? "ar-EG" : "en-US", {
    weekday: "short",
  }).format(d);
}

function formatFullDate(d: Date, locale: string): string {
  return new Intl.DateTimeFormat(locale === "ar" ? "ar-EG" : "en-US", {
    weekday: "short",
    month: "short",
    day: "numeric",
  }).format(d);
}

function formatDurationChip(mins: number): string {
  if (mins < 60) return `${mins}m`;
  const hrs = mins / 60;
  return Number.isInteger(hrs) ? `${hrs}h` : `${hrs}h`;
}

function classifyScheduleGroup(
  ev: PlannerEventDto,
  timetableKindById: ReadonlyMap<string, TimetableDto["kind"]>,
): Exclude<ScheduleGroupId, "all"> {
  const ttKind = ev.timetableId ? timetableKindById.get(ev.timetableId) : null;
  if (
    ev.layer === "deadline" ||
    ev.type === "assignment" ||
    ev.type === "exam" ||
    ev.type === "deadline" ||
    ev.type === "task"
  ) {
    return "deadlines";
  }
  if (ev.layer === "study" || ev.type === "study" || ttKind === "study") {
    return "study";
  }
  if (ev.layer === "college" || ttKind === "college") {
    return "college";
  }
  return "personal";
}

function matchesScheduleGroup(
  ev: PlannerEventDto,
  group: ScheduleGroupId,
  timetableKindById: ReadonlyMap<string, TimetableDto["kind"]>,
): boolean {
  if (group === "all") return true;
  return classifyScheduleGroup(ev, timetableKindById) === group;
}

function resolveNoteTarget(ev: PlannerEventDto): {
  readonly targetType:
    "series" | "occurrence" | "course_event" | "assignment" | "personal_event";
  readonly targetId: string;
  readonly occurrenceDate: string | null;
} | null {
  if (ev.seriesId) {
    return {
      targetType: ev.originalDate ? "occurrence" : "series",
      targetId: ev.seriesId,
      occurrenceDate: ev.originalDate,
    };
  }
  if (ev.eventId) {
    return {
      targetType: "course_event",
      targetId: ev.eventId,
      occurrenceDate: null,
    };
  }
  if (ev.resourceId) {
    return {
      targetType: "assignment",
      targetId: ev.resourceId,
      occurrenceDate: null,
    };
  }
  if (ev.personalEventId) {
    return {
      targetType: "personal_event",
      targetId: ev.personalEventId,
      occurrenceDate: ev.originalDate,
    };
  }
  return null;
}

interface Props {
  readonly plannerService?: PlannerApiService;
  readonly dashboardService?: DashboardApiService;
  readonly isAdmin?: boolean;
}

export function PlannerPage({
  plannerService = defaultPlannerService,
  dashboardService = defaultDashboardService,
  isAdmin = false,
}: Props) {
  const { locale, direction } = useAppConfig();
  const isAr = locale === "ar";
  const s = getPlannerStrings(locale);
  const location = useLocation();
  const initialSearch = useMemo(
    () => new URLSearchParams(location.search),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [],
  );

  const [view, setView] = useState<PlannerViewMode>(() =>
    parseViewParam(initialSearch.get("view")),
  );
  const [selectedDate, setSelectedDate] = useState<Date>(() => {
    const raw = initialSearch.get("date");
    return raw ? parseLocalDateKey(raw) : startOfDayLocal(new Date());
  });
  const [leaderOpen, setLeaderOpen] = useState(
    () => initialSearch.get("mode") === "manage",
  );

  // Schedule Group Deck, Animated Day Expansion & Scrollable Grid Density
  const [scheduleGroup, setScheduleGroup] = useState<ScheduleGroupId>("all");
  const [expandedDayKey, setExpandedDayKey] = useState<string | null>(null);
  const [density, setDensity] = useState<GridDensity>("comfy");
  const [extendedHours, setExtendedHours] = useState(false);

  const [courses, setCourses] = useState<ReadonlyArray<CourseOptionDto>>([]);
  const [events, setEvents] = useState<ReadonlyArray<PlannerEventDto>>([]);
  const [collisions, setCollisions] = useState<ReadonlyArray<CollisionDto>>([]);
  const [freeSlots, setFreeSlots] = useState<ReadonlyArray<FreeSlotDto>>([]);
  const [timetables, setTimetables] = useState<ReadonlyArray<TimetableDto>>([]);
  const [settings, setSettings] = useState<PlannerSettingsDto>({
    weekStartDay: 6,
    dayStartHour: 8,
    dayEndHour: 22,
    travelBufferMin: 15,
    defaultView: "week",
    activeProfile: "full_week",
    profilesJson: "[]",
  });

  const [deadlinesBoard, setDeadlinesBoard] =
    useState<DeadlinesBoardDto | null>(null);
  const [termWeeks, setTermWeeks] = useState<ReadonlyArray<TermWeekLoadDto>>(
    [],
  );
  const [suggestions, setSuggestions] = useState<SuggestionsResponseDto | null>(
    null,
  );
  const [dismissedSuggestionIds, setDismissedSuggestionIds] = useState<
    ReadonlyArray<string>
  >([]);

  const [status, setStatus] = useState<"loading" | "ready" | "error">(
    "loading",
  );
  const [refreshTick, setRefreshTick] = useState(0);

  // Filters & Overlays
  const [courseFilter, setCourseFilter] = useState("");
  const [typeFilter, setTypeFilter] = useState("");
  const [savedProfile, setSavedProfile] = useState<"full_week" | "exam_mode">(
    "full_week",
  );
  const [showFreeGaps, setShowFreeGaps] = useState(false);
  const [showSuggestions, setShowSuggestions] = useState(false);
  const [clashDrawerOpen, setClashDrawerOpen] = useState(false);
  const [icsFeedback, setIcsFeedback] = useState<string | null>(null);

  // New Timetable form (Sidebar)
  const [addingTimetable, setAddingTimetable] = useState(false);
  const [newTtName, setNewTtName] = useState("");
  const [newTtColor, setNewTtColor] = useState("#0284c7");
  const [newTtAllowOverlap, setNewTtAllowOverlap] = useState(false);

  // Inspector selection
  const [selectedEventKey, setSelectedEventKey] = useState<string | null>(null);
  const [skipReason, setSkipReason] = useState("");
  const [useTimeOpen, setUseTimeOpen] = useState(false);
  const [useTimeTitle, setUseTimeTitle] = useState("");
  const [useTimeTimetableId, setUseTimeTimetableId] = useState("");

  // Customizable Unrestricted Card Studio (Create & Edit Study / Personal blocks)
  const [quickCreateOpen, setQuickCreateOpen] = useState(false);
  const [editingPersonalId, setEditingPersonalId] = useState<string | null>(
    null,
  );
  const [qcCategory, setQcCategory] = useState<"study" | "personal">("study");
  const [qcTitle, setQcTitle] = useState("");
  const [qcTimetableId, setQcTimetableId] = useState("");
  const [qcAllDay, setQcAllDay] = useState(false);
  const [qcStart, setQcStart] = useState("");
  const [qcEnd, setQcEnd] = useState("");
  const [qcColor, setQcColor] = useState("#1d4ed8");
  const [qcCourseId, setQcCourseId] = useState("");
  const [qcLocation, setQcLocation] = useState("");
  const [qcNotes, setQcNotes] = useState("");
  const [qcRepeat, setQcRepeat] = useState<
    "none" | "daily" | "weekly" | "biweekly"
  >("none");
  const [qcRepeatUntil, setQcRepeatUntil] = useState("");
  const [qcFlexibility, setQcFlexibility] = useState<"fixed" | "flexible">(
    "flexible",
  );
  const [qcReminderMin, setQcReminderMin] = useState<string>("15");
  const [inlineNewScheduleOpen, setInlineNewScheduleOpen] = useState(false);
  const [inlineNewScheduleName, setInlineNewScheduleName] = useState("");

  // Notes search modal
  const [notesSearchOpen, setNotesSearchOpen] = useState(false);
  const [notesQuery, setNotesQuery] = useState("");
  const [searchedNotes, setSearchedNotes] = useState<
    ReadonlyArray<PlannerNoteDto>
  >([]);

  const bumpRefresh = useCallback(() => {
    invalidateAllApiCaches();
    setRefreshTick((v) => v + 1);
  }, []);

  // Load overview courses once
  useEffect(() => {
    dashboardService
      .getCourseOptions()
      .then((res) => setCourses(res.items ?? []))
      .catch(() => setCourses([]));
  }, [dashboardService, refreshTick]);

  const weekDays = useMemo(
    () => customWeekDates(selectedDate, settings.weekStartDay),
    [selectedDate, settings.weekStartDay],
  );
  const monthDays = useMemo(
    () => customMonthGridDates(selectedDate, settings.weekStartDay),
    [selectedDate, settings.weekStartDay],
  );

  const activeTimetableParam = useMemo(() => {
    if (timetables.length === 0) return undefined;
    if (savedProfile === "exam_mode") {
      return timetables
        .filter((t) => t.kind === "college" || t.kind === "study")
        .map((t) => t.id);
    }
    return undefined;
  }, [savedProfile, timetables]);

  // Load main layered calendar (keeps full cross-schedule collisions alive)
  useEffect(() => {
    let cancelled = false;
    let rangeStart: Date;
    let rangeEnd: Date;
    if (view === "month") {
      rangeStart = monthDays[0];
      rangeEnd = endOfDayLocal(monthDays[monthDays.length - 1]);
    } else if (view === "day") {
      rangeStart = startOfDayLocal(selectedDate);
      rangeEnd = endOfDayLocal(selectedDate);
    } else if (view === "agenda") {
      rangeStart = startOfDayLocal(selectedDate);
      rangeEnd = endOfDayLocal(addDaysLocal(selectedDate, 21));
    } else {
      rangeStart = weekDays[0];
      rangeEnd = endOfDayLocal(weekDays[6]);
    }

    setStatus((prev) => (prev === "ready" ? "ready" : "loading"));
    plannerService
      .getCalendar({
        from: rangeStart.toISOString(),
        to: rangeEnd.toISOString(),
        courseId: courseFilter || undefined,
        types: typeFilter ? [typeFilter] : undefined,
        timetables: activeTimetableParam,
      })
      .then((res) => {
        if (cancelled) return;
        setEvents(res.events ?? []);
        setCollisions(res.collisions ?? []);
        setFreeSlots(res.freeSlots ?? []);
        setTimetables(res.timetables ?? []);
        if (res.settings) setSettings(res.settings);
        setStatus("ready");
      })
      .catch(() => {
        if (cancelled) return;
        setStatus("error");
      });

    return () => {
      cancelled = true;
    };
  }, [
    activeTimetableParam,
    courseFilter,
    monthDays,
    plannerService,
    refreshTick,
    selectedDate,
    typeFilter,
    view,
    weekDays,
  ]);

  // Load Deadlines Board / Term Overview / Smart Suggestions on demand
  useEffect(() => {
    if (view === "deadlines") {
      plannerService
        .getDeadlines(courseFilter || undefined)
        .then(setDeadlinesBoard)
        .catch(() => setDeadlinesBoard(null));
    } else if (view === "term") {
      plannerService
        .getTermOverview(courseFilter || undefined)
        .then((res) => setTermWeeks(res.items ?? []))
        .catch(() => setTermWeeks([]));
    }
  }, [courseFilter, plannerService, refreshTick, view]);

  useEffect(() => {
    if (!showSuggestions) return;
    plannerService
      .getSuggestions({
        from: weekDays[0].toISOString(),
        to: endOfDayLocal(weekDays[6]).toISOString(),
      })
      .then(setSuggestions)
      .catch(() => setSuggestions(null));
  }, [plannerService, refreshTick, showSuggestions, weekDays]);

  // Keyboard navigation shortcuts (T, W, D, M, A, Left/Right)
  useEffect(() => {
    function onKeyDown(e: KeyboardEvent) {
      const target = e.target as HTMLElement | null;
      if (
        target &&
        (target.tagName === "INPUT" ||
          target.tagName === "TEXTAREA" ||
          target.tagName === "SELECT" ||
          target.isContentEditable)
      ) {
        return;
      }
      if (e.metaKey || e.ctrlKey || e.altKey) return;
      const key = e.key.toLowerCase();
      if (key === "t") setSelectedDate(startOfDayLocal(new Date()));
      else if (key === "w") setView("week");
      else if (key === "d") setView("day");
      else if (key === "m") setView("month");
      else if (key === "a") setView("agenda");
      else if (e.key === "ArrowLeft") shiftPeriod(-1);
      else if (e.key === "ArrowRight") shiftPeriod(1);
    }
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [selectedDate, view]);

  function shiftPeriod(dir: -1 | 1) {
    if (view === "month") {
      setSelectedDate((d) => addMonthsLocal(d, dir));
    } else if (view === "day") {
      setSelectedDate((d) => addDaysLocal(d, dir));
    } else {
      setSelectedDate((d) => addDaysLocal(d, dir * 7));
    }
  }

  const timetableKindById = useMemo(() => {
    const map = new Map<string, TimetableDto["kind"]>();
    for (const tt of timetables) {
      map.set(tt.id, tt.kind);
    }
    return map;
  }, [timetables]);

  const scheduleGroupsMeta = useMemo(() => {
    const counts: Record<ScheduleGroupId, number> = {
      all: events.length,
      college: 0,
      deadlines: 0,
      study: 0,
      personal: 0,
    };
    const clashes: Record<ScheduleGroupId, number> = {
      all: collisions.length,
      college: 0,
      deadlines: 0,
      study: 0,
      personal: 0,
    };
    for (const ev of events) {
      const g = classifyScheduleGroup(ev, timetableKindById);
      counts[g] += 1;
      if (ev.collisionSeverity && !ev.skipped) {
        clashes[g] += 1;
      }
    }
    return [
      {
        id: "all" as const,
        label: isAr ? "كل الجداول" : "All Schedules",
        accent: "#0f766e",
        count: counts.all,
        clashCount: clashes.all,
      },
      {
        id: "college" as const,
        label: isAr
          ? "الكلية (محاضرات · سكاشن · معامل)"
          : "College (Lectures · Labs)",
        accent: "#0d9488",
        count: counts.college,
        clashCount: clashes.college,
      },
      {
        id: "deadlines" as const,
        label: isAr ? "التسليمات والامتحانات" : "Deadlines & Exams",
        accent: "#dc2626",
        count: counts.deadlines,
        clashCount: clashes.deadlines,
      },
      {
        id: "study" as const,
        label: isAr ? "جلسات المذاكرة" : "Study Sessions",
        accent: "#1d4ed8",
        count: counts.study,
        clashCount: clashes.study,
      },
      {
        id: "personal" as const,
        label: isAr ? "شخصي وخروجات" : "Personal & Going Out",
        accent: "#7c3aed",
        count: counts.personal,
        clashCount: clashes.personal,
      },
    ];
  }, [collisions.length, events, isAr, timetableKindById]);

  const visibleEvents = useMemo(
    () =>
      events.filter((ev) =>
        matchesScheduleGroup(ev, scheduleGroup, timetableKindById),
      ),
    [events, scheduleGroup, timetableKindById],
  );

  const selectedEvent = useMemo(
    () =>
      events.find((e) => e.occurrenceKey === selectedEventKey) ??
      (deadlinesBoard
        ? [
            ...deadlinesBoard.overdue,
            ...deadlinesBoard.today,
            ...deadlinesBoard.thisWeek,
            ...deadlinesBoard.later,
          ].find((e) => e.occurrenceKey === selectedEventKey)
        : null) ??
      null,
    [deadlinesBoard, events, selectedEventKey],
  );

  const managedCourses = useMemo(
    () => courses.filter((c) => c.canManage),
    [courses],
  );
  const canOpenLeaderStudio = isAdmin || managedCourses.length > 0;
  const personalTimetables = useMemo(
    () => timetables.filter((t) => !t.system),
    [timetables],
  );

  // Live pre-save collision list across ALL schedules (even if filtered!)
  const quickCreateClashingEvents = useMemo(() => {
    if (!quickCreateOpen || qcAllDay || !qcStart || !qcEnd) return [];
    const st = new Date(qcStart).getTime();
    const en = new Date(qcEnd).getTime();
    if (Number.isNaN(st) || Number.isNaN(en) || en <= st) return [];
    return events.filter((ev) => {
      if (
        ev.allDay ||
        ev.skipped ||
        ev.status === "cancelled" ||
        !ev.endsAt ||
        (editingPersonalId && ev.personalEventId === editingPersonalId)
      ) {
        return false;
      }
      const evSt = new Date(ev.startsAt).getTime();
      const evEn = new Date(ev.endsAt).getTime();
      return st < evEn && evSt < en;
    });
  }, [editingPersonalId, events, qcAllDay, qcEnd, qcStart, quickCreateOpen]);

  const currentDurationMin = useMemo(() => {
    if (!qcStart || !qcEnd) return 60;
    const diff = Math.round(
      (new Date(qcEnd).getTime() - new Date(qcStart).getTime()) / 60000,
    );
    return diff > 0 ? diff : 60;
  }, [qcEnd, qcStart]);

  function pickDefaultTimetable(category: "study" | "personal") {
    if (category === "study") {
      return (
        personalTimetables.find((t) => t.kind === "study") ??
        personalTimetables[0]
      );
    }
    return (
      personalTimetables.find(
        (t) =>
          t.kind === "personal" || t.kind === "custom" || t.kind === "work",
      ) ?? personalTimetables[0]
    );
  }

  function openQuickCreateAt(
    day: Date,
    hour: number,
    preferredCategory?: "study" | "personal",
  ) {
    const inferredCategory: "study" | "personal" =
      preferredCategory ??
      (scheduleGroup === "personal" ? "personal" : "study");
    const start = new Date(day);
    start.setHours(hour, 0, 0, 0);
    const end = new Date(day);
    end.setHours(Math.min(23, hour + 1), hour === 23 ? 59 : 0, 0, 0);

    const targetTt = pickDefaultTimetable(inferredCategory);

    setSelectedEventKey(null);
    setEditingPersonalId(null);
    setQcCategory(inferredCategory);
    setQcTitle("");
    setQcLocation("");
    setQcNotes("");
    setQcAllDay(false);
    setQcStart(toDatetimeLocalValue(start));
    setQcEnd(toDatetimeLocalValue(end));
    setQcTimetableId(targetTt?.id ?? "");
    setQcColor(
      targetTt?.color || (inferredCategory === "study" ? "#1d4ed8" : "#7c3aed"),
    );
    setQcCourseId(courseFilter || "");
    setQcFlexibility(inferredCategory === "study" ? "flexible" : "fixed");
    setQcRepeat("none");
    setQcRepeatUntil("");
    setQcReminderMin(
      targetTt?.defaultReminderMin != null
        ? String(targetTt.defaultReminderMin)
        : "15",
    );
    setInlineNewScheduleOpen(false);
    setQuickCreateOpen(true);
  }

  function openEditPersonalCard(ev: PlannerEventDto) {
    if (!ev.personalEventId) return;
    const start = new Date(ev.startsAt);
    const end = ev.endsAt
      ? new Date(ev.endsAt)
      : new Date(start.getTime() + 3600000);
    const kind = ev.timetableId ? timetableKindById.get(ev.timetableId) : null;
    const cat: "study" | "personal" =
      ev.type === "study" || kind === "study" ? "study" : "personal";

    setEditingPersonalId(ev.personalEventId);
    setQcCategory(cat);
    setQcTitle(ev.title);
    setQcTimetableId(ev.timetableId ?? personalTimetables[0]?.id ?? "");
    setQcAllDay(ev.allDay);
    setQcStart(toDatetimeLocalValue(start));
    setQcEnd(toDatetimeLocalValue(end));
    setQcColor(ev.color || "#1d4ed8");
    setQcCourseId(ev.courseId ?? "");
    setQcLocation(ev.location ?? "");
    setQcNotes("");
    setQcRepeat("none");
    setQcRepeatUntil("");
    setQcFlexibility(ev.flexibility || "flexible");
    setQcReminderMin("15");
    setInlineNewScheduleOpen(false);
    setQuickCreateOpen(true);
  }

  function handleSwitchCardCategory(nextCat: "study" | "personal") {
    setQcCategory(nextCat);
    const targetTt = pickDefaultTimetable(nextCat);
    if (targetTt) {
      setQcTimetableId(targetTt.id);
      setQcColor(targetTt.color);
    } else {
      setQcColor(nextCat === "study" ? "#1d4ed8" : "#7c3aed");
    }
    setQcFlexibility(nextCat === "study" ? "flexible" : "fixed");
  }

  function applyDurationPreset(minutes: number) {
    const base = qcStart ? new Date(qcStart) : new Date();
    if (Number.isNaN(base.getTime())) return;
    const nextEnd = new Date(base.getTime() + minutes * 60000);
    setQcAllDay(false);
    setQcEnd(toDatetimeLocalValue(nextEnd));
  }

  function snapCardToNextFreeSlot() {
    const neededMin = Math.max(30, currentDurationMin);
    const desiredStartMs = qcStart ? new Date(qcStart).getTime() : Date.now();
    const candidate =
      freeSlots.find(
        (slot) =>
          slot.minutes >= neededMin &&
          new Date(slot.endsAt).getTime() > desiredStartMs,
      ) ?? freeSlots.find((slot) => slot.minutes >= 30);
    if (!candidate) return;
    const st = new Date(
      Math.max(new Date(candidate.startsAt).getTime(), desiredStartMs),
    );
    const slotEndMs = new Date(candidate.endsAt).getTime();
    const actualStart =
      st.getTime() + neededMin * 60000 <= slotEndMs
        ? st
        : new Date(candidate.startsAt);
    const actualEnd = new Date(
      Math.min(slotEndMs, actualStart.getTime() + neededMin * 60000),
    );
    setQcStart(toDatetimeLocalValue(actualStart));
    setQcEnd(toDatetimeLocalValue(actualEnd));
  }

  async function handleCreateInlineSchedule() {
    if (!inlineNewScheduleName.trim()) return;
    const created = await plannerService.createTimetable({
      name: inlineNewScheduleName.trim(),
      color: qcColor,
      kind: qcCategory === "study" ? "study" : "personal",
      allowOverlap: false,
    });
    setInlineNewScheduleName("");
    setInlineNewScheduleOpen(false);
    setQcTimetableId(created.id);
    bumpRefresh();
  }

  async function submitQuickCreate(e: React.FormEvent) {
    e.preventDefault();
    if (!qcTitle.trim() || !qcStart) return;
    const startDate = new Date(qcStart);
    const rawEnd = qcEnd
      ? new Date(qcEnd)
      : new Date(startDate.getTime() + 3600000);
    const endDate =
      qcAllDay || rawEnd.getTime() <= startDate.getTime()
        ? endOfDayLocal(startDate)
        : rawEnd;
    const actualStart = qcAllDay ? startOfDayLocal(startDate) : startDate;

    const dowCode = ICS_DAY_CODES[isoDayOfWeek(actualStart)] ?? "SA";
    const rrule =
      qcRepeat === "daily"
        ? "FREQ=DAILY;INTERVAL=1"
        : qcRepeat === "weekly"
          ? `FREQ=WEEKLY;INTERVAL=1;BYDAY=${dowCode}`
          : qcRepeat === "biweekly"
            ? `FREQ=WEEKLY;INTERVAL=2;BYDAY=${dowCode}`
            : null;

    const payload = {
      timetableId: qcTimetableId || null,
      title: qcTitle.trim(),
      notes: qcNotes.trim() || null,
      location: qcLocation.trim() || null,
      startsAt: actualStart.toISOString(),
      endsAt: endDate.toISOString(),
      allDay: qcAllDay,
      rrule,
      rruleUntil: rrule && qcRepeatUntil ? qcRepeatUntil : null,
      flexibility: qcFlexibility,
      courseId: qcCourseId || null,
      color: qcColor || null,
      reminderMin: qcReminderMin === "" ? null : Number(qcReminderMin),
    };

    if (editingPersonalId) {
      await plannerService.updatePersonalEvent(editingPersonalId, payload);
    } else {
      await plannerService.createPersonalEvent(payload);
    }
    setQuickCreateOpen(false);
    setEditingPersonalId(null);
    bumpRefresh();
  }

  async function handleToggleTimetable(tt: TimetableDto) {
    await plannerService.updateTimetable(tt.id, { visible: !tt.visible });
    bumpRefresh();
  }

  async function handleCreateTimetable(e: React.FormEvent) {
    e.preventDefault();
    if (!newTtName.trim()) return;
    await plannerService.createTimetable({
      name: newTtName.trim(),
      color: newTtColor,
      kind: "custom",
      allowOverlap: newTtAllowOverlap,
    });
    setNewTtName("");
    setAddingTimetable(false);
    bumpRefresh();
  }

  async function handleCopyIcs(icsPath: string) {
    const fullUrl = `${window.location.origin}${icsPath}`;
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(fullUrl);
    }
    setIcsFeedback(s.sidebar.icsCopied);
    window.setTimeout(() => setIcsFeedback(null), 2500);
  }

  async function handleChangeWeekStart(day: number) {
    const updated = await plannerService.updateSettings({ weekStartDay: day });
    setSettings(updated);
    bumpRefresh();
  }

  async function handleSkip(
    ev: PlannerEventDto,
    scope: "occurrence" | "following" | "series",
  ) {
    await plannerService.setOccurrenceOverride(ev.occurrenceKey, {
      scope,
      action: "skip",
      reason: skipReason.trim() || null,
    });
    setSkipReason("");
    bumpRefresh();
  }

  async function handleUndoSkip(ev: PlannerEventDto) {
    await plannerService.clearOccurrenceOverride(ev.occurrenceKey);
    bumpRefresh();
  }

  async function handleUseSkippedTime(e: React.FormEvent) {
    e.preventDefault();
    if (!selectedEvent || !useTimeTitle.trim()) return;
    await plannerService.useSkippedTime(selectedEvent.occurrenceKey, {
      timetableId: useTimeTimetableId || personalTimetables[0]?.id || null,
      title: useTimeTitle.trim(),
    });
    setUseTimeOpen(false);
    setUseTimeTitle("");
    bumpRefresh();
  }

  async function handleDeletePersonal(ev: PlannerEventDto) {
    if (!ev.personalEventId) return;
    await plannerService.deletePersonalEvent(ev.personalEventId);
    setSelectedEventKey(null);
    bumpRefresh();
  }

  async function handleSkipPersonalDate(ev: PlannerEventDto) {
    if (!ev.personalEventId || !ev.originalDate) return;
    await plannerService.addPersonalEventException(ev.personalEventId, {
      originalDate: ev.originalDate,
      action: "cancel",
    });
    setSelectedEventKey(null);
    bumpRefresh();
  }

  async function handleResolveCollisionMove(col: CollisionDto) {
    if (!col.suggestedFreeStart || !col.suggestedFreeEnd) return;
    const movableKey = col.keyB.startsWith("personal:") ? col.keyB : col.keyA;
    if (!movableKey.startsWith("personal:")) return;
    const parts = movableKey.split(":");
    const personalId = parts[1];
    const origDate = parts[2];
    await plannerService.addPersonalEventException(personalId, {
      originalDate: origDate,
      action: "move",
      newStartsAt: col.suggestedFreeStart,
      newEndsAt: col.suggestedFreeEnd,
    });
    bumpRefresh();
  }

  async function handleResolveCollisionSkip(col: CollisionDto) {
    const collegeKey = col.keyA.startsWith("session:") ? col.keyA : col.keyB;
    if (!collegeKey.startsWith("session:")) return;
    await plannerService.setOccurrenceOverride(collegeKey, {
      scope: "occurrence",
      action: "skip",
      reason: "Resolved schedule clash",
    });
    bumpRefresh();
  }

  async function handleAcceptOverlap(col: CollisionDto) {
    await plannerService.acknowledgeCollision(col.keyA, col.keyB);
    bumpRefresh();
  }

  async function handleAcceptSuggestion(item: StudySuggestionDto) {
    await plannerService.acceptSuggestions([
      {
        title: item.title,
        courseId: item.courseId,
        taskId: item.taskId,
        startsAt: item.startsAt,
        endsAt: item.endsAt,
      },
    ]);
    bumpRefresh();
  }

  async function handleAcceptAllSuggestions(
    list: ReadonlyArray<StudySuggestionDto>,
  ) {
    if (list.length === 0) return;
    await plannerService.acceptSuggestions(
      list.map((item) => ({
        title: item.title,
        courseId: item.courseId,
        taskId: item.taskId,
        startsAt: item.startsAt,
        endsAt: item.endsAt,
      })),
    );
    bumpRefresh();
  }

  async function runNotesSearch(e: React.FormEvent) {
    e.preventDefault();
    const res = await plannerService.searchNotes({
      courseId: courseFilter || undefined,
      q: notesQuery,
    });
    setSearchedNotes(res.items ?? []);
  }

  const visibleSuggestions = useMemo(
    () =>
      showSuggestions && suggestions
        ? suggestions.items.filter(
            (x) => !dismissedSuggestionIds.includes(x.id),
          )
        : [],
    [dismissedSuggestionIds, showSuggestions, suggestions],
  );

  const totalFreeHours = useMemo(() => {
    const mins = freeSlots
      .filter((sItem) => sItem.minutes >= 90)
      .reduce((acc, cur) => acc + cur.minutes, 0);
    return Math.round(mins / 60);
  }, [freeSlots]);

  const eventsByDay = useMemo(() => {
    const map = new Map<string, PlannerEventDto[]>();
    for (const ev of visibleEvents) {
      const k = localDateKey(new Date(ev.startsAt));
      const arr = map.get(k);
      if (arr) arr.push(ev);
      else map.set(k, [ev]);
    }
    return map;
  }, [visibleEvents]);

  const allEventsByDay = useMemo(() => {
    const map = new Map<string, PlannerEventDto[]>();
    for (const ev of events) {
      const k = localDateKey(new Date(ev.startsAt));
      const arr = map.get(k);
      if (arr) arr.push(ev);
      else map.set(k, [ev]);
    }
    return map;
  }, [events]);

  const effectiveStartHour = extendedHours
    ? Math.min(6, settings.dayStartHour)
    : settings.dayStartHour;
  const effectiveEndHour = extendedHours
    ? Math.max(24, settings.dayEndHour)
    : settings.dayEndHour;

  const hoursList = useMemo(() => {
    const out: number[] = [];
    for (let h = effectiveStartHour; h < effectiveEndHour; h++) {
      out.push(h);
    }
    return out;
  }, [effectiveEndHour, effectiveStartHour]);

  const todayKey = localDateKey(new Date());
  const nowMinutes = new Date().getHours() * 60 + new Date().getMinutes();
  const nowPct =
    ((nowMinutes - effectiveStartHour * 60) /
      Math.max(60, (effectiveEndHour - effectiveStartHour) * 60)) *
    100;

  const periodLabel =
    view === "month"
      ? new Intl.DateTimeFormat(isAr ? "ar-EG" : "en-US", {
          month: "long",
          year: "numeric",
        }).format(selectedDate)
      : view === "day"
        ? formatFullDate(selectedDate, locale)
        : `${formatFullDate(weekDays[0], locale)} – ${formatFullDate(
            weekDays[6],
            locale,
          )}`;

  function toggleDayExpand(day: Date) {
    const key = localDateKey(day);
    setSelectedDate(day);
    setExpandedDayKey((prev) => (prev === key ? null : key));
  }

  const expandedDayDate = expandedDayKey
    ? parseLocalDateKey(expandedDayKey)
    : null;
  const expandedDayEvents = useMemo(() => {
    if (!expandedDayKey) return [];
    return [...(eventsByDay.get(expandedDayKey) ?? [])].sort(
      (a, b) => new Date(a.startsAt).getTime() - new Date(b.startsAt).getTime(),
    );
  }, [eventsByDay, expandedDayKey]);

  const expandedDayClashes = useMemo(
    () =>
      expandedDayKey
        ? (allEventsByDay.get(expandedDayKey) ?? []).filter(
            (e) => e.collisionSeverity && !e.skipped,
          ).length
        : 0,
    [allEventsByDay, expandedDayKey],
  );

  const quickTitlePresets =
    qcCategory === "study"
      ? isAr
        ? ["مذاكرة عميقة", "حل شيت", "مراجعة امتحان", "تلخيص محاضرة"]
        : ["Deep Study", "Sheet Practice", "Exam Revision", "Lecture Recap"]
      : isAr
        ? ["خروجة مع الأصحاب", "جيم / رياضة", "مشوار شخصي", "قهوة واستراحة"]
        : ["Going Out", "Gym / Workout", "Personal Errand", "Coffee & Break"];

  function renderExpandedDayPreview() {
    if (!expandedDayDate || !expandedDayKey) return null;
    if (view !== "week" && view !== "month") return null;
    return (
      <section
        className={styles.dayPreviewPanel}
        aria-label={
          isAr
            ? `معاينة يوم ${formatFullDate(expandedDayDate, locale)}`
            : `Day preview for ${formatFullDate(expandedDayDate, locale)}`
        }
      >
        <div className={styles.dayPreviewHead}>
          <div className={styles.dayPreviewTitleWrap}>
            <h4>✨ {formatFullDate(expandedDayDate, locale)}</h4>
            <span className={styles.freePill}>
              {expandedDayEvents.length} {isAr ? "عنصر مجدول" : "scheduled"}
            </span>
            {expandedDayClashes > 0 ? (
              <button
                type="button"
                className={styles.clashPill}
                onClick={() => setClashDrawerOpen(true)}
              >
                ⚠ {expandedDayClashes}{" "}
                {isAr ? "تعارض في هذا اليوم" : "clashing"}
              </button>
            ) : null}
          </div>
          <div className={styles.inlineRow}>
            <button
              type="button"
              className={styles.accentBtn}
              onClick={() => openQuickCreateAt(expandedDayDate, 16, "study")}
            >
              + {isAr ? "جلسة مذاكرة" : "Study Session"}
            </button>
            <button
              type="button"
              className={styles.primaryBtn}
              onClick={() => openQuickCreateAt(expandedDayDate, 19, "personal")}
            >
              + {isAr ? "شخصي / خروجة" : "Personal / Going Out"}
            </button>
            <button
              type="button"
              className={styles.secondaryBtn}
              onClick={() => {
                setSelectedDate(expandedDayDate);
                setView("day");
              }}
            >
              {isAr ? "فتح اليوم كاملاً" : "Full Day View"}
            </button>
            <button
              type="button"
              className={styles.tinyBtn}
              aria-label={isAr ? "إغلاق معاينة اليوم" : "Close day preview"}
              onClick={() => setExpandedDayKey(null)}
            >
              ×
            </button>
          </div>
        </div>

        {expandedDayEvents.length === 0 ? (
          <p className={styles.mutedSmall} style={{ margin: 0 }}>
            {isAr
              ? "لا توجد مواعيد في هذا الفلتر لهذا اليوم — اضغط إضافة جلسة مذاكرة أو مشوار شخصي."
              : "No items in this schedule group for this day — add a study block or personal plan."}
          </p>
        ) : (
          <div className={styles.dayPreviewRail}>
            {expandedDayEvents.map((ev) => {
              const groupTag = classifyScheduleGroup(ev, timetableKindById);
              return (
                <button
                  key={ev.occurrenceKey}
                  type="button"
                  className={styles.dayPreviewCard}
                  style={{ ["--card-color" as string]: ev.color || "#0f766e" }}
                  onClick={() => {
                    setQuickCreateOpen(false);
                    setSelectedEventKey(ev.occurrenceKey);
                  }}
                >
                  <div className={styles.dayStreamTop}>
                    <span className={styles.pill}>{groupTag}</span>
                    {ev.collisionSeverity ? (
                      <span className={styles.groupClashTag}>
                        ⚠ {ev.collisionSeverity}
                      </span>
                    ) : null}
                  </div>
                  <strong>
                    {ev.skipped ? "[Skipped] " : ""}
                    {ev.title}
                  </strong>
                  <span className={styles.mutedSmall}>
                    {ev.allDay
                      ? isAr
                        ? "طوال اليوم"
                        : "All day"
                      : `${formatShortTime(ev.startsAt, locale)}${
                          ev.endsAt
                            ? ` – ${formatShortTime(ev.endsAt, locale)}`
                            : ""
                        }`}
                    {ev.location ? ` · ${ev.location}` : ""}
                  </span>
                </button>
              );
            })}
          </div>
        )}
      </section>
    );
  }

  function renderTimeGrid(columns: ReadonlyArray<Date>) {
    const isSingleDay = columns.length === 1;
    return (
      <div
        className={styles.timeGridWrap}
        style={{
          ["--cols" as string]: String(columns.length),
          ["--hour-h" as string]: `${DENSITY_HEIGHT_PX[density]}px`,
        }}
      >
        <div className={styles.timeGridHeader}>
          <span className={styles.cornerAxisCell} />
          {columns.map((day) => {
            const key = localDateKey(day);
            const count = (eventsByDay.get(key) ?? []).length;
            const dayHasClash = (allEventsByDay.get(key) ?? []).some(
              (ev) => ev.collisionSeverity && !ev.skipped,
            );
            const isExpanded = !isSingleDay && expandedDayKey === key;
            return (
              <button
                key={key}
                type="button"
                className={styles.dayColHeader}
                data-today={key === todayKey}
                data-expanded={isExpanded}
                aria-expanded={isSingleDay ? undefined : isExpanded}
                onClick={() => {
                  if (isSingleDay) {
                    setSelectedDate(day);
                  } else {
                    toggleDayExpand(day);
                  }
                }}
              >
                <span>{formatDayShort(day, locale)}</span>
                <strong>{day.getDate()}</strong>
                <small className={styles.dayHeaderMeta}>
                  {dayHasClash ? "⚠ " : ""}
                  {count} {isAr ? "مواعيد" : "items"}
                </small>
              </button>
            );
          })}
        </div>

        <div className={styles.timeGridBody}>
          <div className={styles.hourAxis}>
            {hoursList.map((hr) => (
              <div key={hr} className={styles.hourLabel}>
                {String(hr).padStart(2, "0")}:00
              </div>
            ))}
          </div>

          {columns.map((day) => {
            const key = localDateKey(day);
            const isExpanded = !isSingleDay && expandedDayKey === key;
            const dayEvents = eventsByDay.get(key) ?? [];
            const positioned = layoutDayTimedEvents(
              dayEvents,
              effectiveStartHour,
              effectiveEndHour,
            );
            const gapBlocks = showFreeGaps
              ? layoutAuxiliaryBlocks(
                  freeSlots.filter((g) => g.minutes >= 90),
                  key,
                  effectiveStartHour,
                  effectiveEndHour,
                )
              : [];
            const ghostBlocks = showSuggestions
              ? layoutAuxiliaryBlocks(
                  visibleSuggestions,
                  key,
                  effectiveStartHour,
                  effectiveEndHour,
                )
              : [];

            return (
              <div
                key={key}
                className={styles.dayTrack}
                data-expanded={isExpanded}
              >
                {hoursList.map((hr) => (
                  <div
                    key={hr}
                    className={styles.hourSlotCell}
                    title={`${s.quickCreate.heading} (${hr}:00)`}
                    onClick={() => openQuickCreateAt(day, hr)}
                  />
                ))}

                {key === todayKey && nowPct >= 0 && nowPct <= 100 ? (
                  <div
                    className={styles.nowLine}
                    style={{ top: `${nowPct}%` }}
                  />
                ) : null}

                {gapBlocks.map((g) => (
                  <div
                    key={`gap-${g.item.startsAt}`}
                    className={styles.freeGapBlock}
                    style={{
                      top: `${g.topPct}%`,
                      height: `${g.heightPct}%`,
                    }}
                  >
                    ✦ {Math.round((g.item.minutes / 60) * 10) / 10}h free
                  </div>
                ))}

                {ghostBlocks.map((g) => (
                  <div
                    key={g.item.id}
                    className={styles.ghostSuggestionBlock}
                    style={{
                      top: `${g.topPct}%`,
                      height: `${g.heightPct}%`,
                    }}
                  >
                    <div>
                      <strong>✨ {g.item.title}</strong>
                      <div className={styles.eventBlockMeta}>
                        {formatShortTime(g.item.startsAt, locale)} ·{" "}
                        {g.item.minutes}m
                      </div>
                    </div>
                    <div className={styles.ghostActions}>
                      <button
                        type="button"
                        className={styles.tinyBtn}
                        onClick={() => void handleAcceptSuggestion(g.item)}
                      >
                        {s.banners.accept}
                      </button>
                      <button
                        type="button"
                        className={styles.tinyBtn}
                        onClick={() =>
                          setDismissedSuggestionIds((prev) => [
                            ...prev,
                            g.item.id,
                          ])
                        }
                      >
                        {s.banners.dismiss}
                      </button>
                    </div>
                  </div>
                ))}

                {positioned.map((pos) => {
                  const ev = pos.item;
                  const widthPct = 100 / pos.colCount;
                  const leftPct = pos.colIndex * widthPct;
                  return (
                    <button
                      key={ev.occurrenceKey}
                      type="button"
                      className={styles.gridEventBlock}
                      data-skipped={ev.skipped}
                      data-cancelled={ev.status === "cancelled"}
                      data-clash={ev.collisionSeverity ?? undefined}
                      style={{
                        top: `${pos.topPct}%`,
                        height: `${pos.heightPct}%`,
                        insetInlineStart: `calc(${leftPct}% + 2px)`,
                        width: `calc(${widthPct}% - 4px)`,
                        backgroundColor: ev.color || "#0f766e",
                      }}
                      onClick={(clickEv) => {
                        clickEv.stopPropagation();
                        setQuickCreateOpen(false);
                        setUseTimeOpen(false);
                        setSelectedEventKey(ev.occurrenceKey);
                      }}
                    >
                      <span className={styles.eventBlockTitle}>
                        {ev.collisionSeverity === "hard" ? "⚠ " : ""}
                        {ev.hasClassNote || ev.hasMyNote ? "📝 " : ""}
                        {ev.skipped ? `[Skipped] ` : ""}
                        {ev.title}
                      </span>
                      <span className={styles.eventBlockMeta}>
                        {formatShortTime(ev.startsAt, locale)}
                        {ev.location ? ` · ${ev.location}` : ""}
                        {ev.courseName
                          ? ` · ${ev.courseName}${
                              ev.className ? ` (${ev.className})` : ""
                            }`
                          : ""}
                      </span>
                    </button>
                  );
                })}
              </div>
            );
          })}
        </div>
      </div>
    );
  }

  const noteTarget = selectedEvent ? resolveNoteTarget(selectedEvent) : null;
  const selectedCourseCanManage = Boolean(
    selectedEvent?.courseId &&
    (isAdmin ||
      courses.some((c) => c.id === selectedEvent.courseId && c.canManage)),
  );

  return (
    <main
      className={styles.page}
      dir={direction}
      aria-labelledby="planner-page-title"
    >
      <header className={styles.topBar}>
        <div>
          <p className={styles.eyebrow}>{s.eyebrow}</p>
          <h1 id="planner-page-title">{s.pageTitle}</h1>
          <p className={styles.subtitle}>{s.subtitle}</p>
        </div>
        <div className={styles.topActions}>
          <button
            type="button"
            className={styles.accentBtn}
            onClick={() => openQuickCreateAt(selectedDate, 16)}
          >
            + {isAr ? "إضافة مذاكرة / مشوار" : "Add Study / Personal"}
          </button>
          <Link to="/dashboard" className={styles.secondaryBtn}>
            {s.backToDashboard}
          </Link>
          <button
            type="button"
            className={styles.secondaryBtn}
            onClick={() => window.print()}
          >
            🖨 {s.printWeek}
          </button>
          {canOpenLeaderStudio ? (
            <button
              type="button"
              className={styles.primaryBtn}
              onClick={() => setLeaderOpen((v) => !v)}
            >
              {leaderOpen ? s.closeLeaderStudio : `⚙ ${s.leaderStudioBtn}`}
            </button>
          ) : null}
        </div>
      </header>

      {leaderOpen && canOpenLeaderStudio ? (
        <LeaderAutomationDrawer
          service={plannerService}
          managedCourses={managedCourses}
          s={s}
          onScheduleMutated={bumpRefresh}
        />
      ) : null}

      {/* Horizontally Scrollable Schedule Group Deck */}
      <nav
        className={styles.scheduleDeck}
        aria-label={isAr ? "مجموعات الجداول" : "Schedule groups"}
      >
        {scheduleGroupsMeta.map((grp) => (
          <button
            key={grp.id}
            type="button"
            className={styles.scheduleGroupPill}
            data-active={scheduleGroup === grp.id}
            aria-pressed={scheduleGroup === grp.id}
            style={{ ["--group-accent" as string]: grp.accent }}
            onClick={() => setScheduleGroup(grp.id)}
          >
            <span className={styles.groupDot} />
            <span>{grp.label}</span>
            <span className={styles.groupCount}>{grp.count}</span>
            {grp.clashCount > 0 ? (
              <span
                className={styles.groupClashTag}
                title={isAr ? "تعارضات نشطة" : "Active clashes"}
              >
                ⚠ {grp.clashCount}
              </span>
            ) : null}
          </button>
        ))}
      </nav>

      {/* Live Clashes, Free Time & Opt-In Suggestions Bar */}
      <div className={styles.statusBar}>
        <div className={styles.statusPills}>
          {collisions.length > 0 ? (
            <button
              type="button"
              className={styles.clashPill}
              onClick={() => setClashDrawerOpen((v) => !v)}
            >
              ⚠ {s.banners.clashesCount(collisions.length)}
            </button>
          ) : null}
          <span className={styles.freePill}>
            ✦ {s.banners.freeHoursCount(totalFreeHours)}
          </span>
          {showSuggestions && visibleSuggestions.length > 0 ? (
            <span className={styles.suggestPill}>
              ✨ {s.banners.suggestionsCount(visibleSuggestions.length)}
              <button
                type="button"
                className={styles.tinyBtn}
                onClick={() =>
                  void handleAcceptAllSuggestions(visibleSuggestions)
                }
              >
                {s.banners.acceptAll}
              </button>
            </span>
          ) : null}
          {icsFeedback ? (
            <span className={styles.freePill}>{icsFeedback}</span>
          ) : null}
        </div>
        <button
          type="button"
          className={styles.secondaryBtn}
          onClick={() => setNotesSearchOpen(true)}
        >
          🔎 {s.sidebar.notesSearchBtn}
        </button>
      </div>

      {showSuggestions &&
      suggestions?.overloaded &&
      suggestions.overloadSummary ? (
        <div className={styles.overloadBanner} role="status">
          💡 {suggestions.overloadSummary}
        </div>
      ) : null}

      {clashDrawerOpen && collisions.length > 0 ? (
        <section className={styles.clashDrawer} aria-label="Schedule clashes">
          {collisions.map((col) => (
            <div key={col.id} className={styles.clashRow}>
              <div>
                <strong>
                  [{col.severity.toUpperCase()}] {col.titleA} ↔ {col.titleB}
                </strong>
                <div className={styles.mutedSmall}>
                  {col.reason} · {formatShortTime(col.startsAtA, locale)}–
                  {formatShortTime(col.endsAtA, locale)}
                </div>
              </div>
              <div className={styles.clashActions}>
                {(col.keyA.startsWith("session:") ||
                  col.keyB.startsWith("session:")) && (
                  <button
                    type="button"
                    className={styles.secondaryBtn}
                    onClick={() => void handleResolveCollisionSkip(col)}
                  >
                    {s.banners.skipCollege}
                  </button>
                )}
                {col.suggestedFreeStart &&
                  (col.keyA.startsWith("personal:") ||
                    col.keyB.startsWith("personal:")) && (
                    <button
                      type="button"
                      className={styles.secondaryBtn}
                      onClick={() => void handleResolveCollisionMove(col)}
                    >
                      {s.banners.moveToFree} (
                      {formatShortTime(col.suggestedFreeStart, locale)})
                    </button>
                  )}
                <button
                  type="button"
                  className={styles.tinyBtn}
                  onClick={() => void handleAcceptOverlap(col)}
                >
                  {s.banners.acceptOverlap}
                </button>
              </div>
            </div>
          ))}
        </section>
      ) : null}

      <div className={styles.shell}>
        {/* LEFT SIDEBAR */}
        <aside className={styles.sidebar} aria-label="Planner controls">
          <div className={styles.sideBlock}>
            <div className={styles.miniMonthHead}>
              <button
                type="button"
                className={styles.tinyBtn}
                onClick={() => setSelectedDate((d) => addMonthsLocal(d, -1))}
              >
                ‹
              </button>
              <span>
                {new Intl.DateTimeFormat(isAr ? "ar-EG" : "en-US", {
                  month: "short",
                  year: "numeric",
                }).format(selectedDate)}
              </span>
              <button
                type="button"
                className={styles.tinyBtn}
                onClick={() => setSelectedDate((d) => addMonthsLocal(d, 1))}
              >
                ›
              </button>
            </div>
            <div className={styles.miniMonthGrid}>
              {monthDays.map((day) => {
                const k = localDateKey(day);
                return (
                  <button
                    key={k}
                    type="button"
                    className={styles.miniDayBtn}
                    data-outside={day.getMonth() !== selectedDate.getMonth()}
                    data-today={k === todayKey}
                    data-selected={k === localDateKey(selectedDate)}
                    onClick={() => {
                      setSelectedDate(day);
                      setExpandedDayKey(k);
                    }}
                  >
                    {day.getDate()}
                  </button>
                );
              })}
            </div>
          </div>

          <div className={styles.sideBlock}>
            <h3 className={styles.sideHeading}>{s.sidebar.timetables}</h3>
            <ul className={styles.timetableList}>
              {timetables.map((tt) => (
                <li key={tt.id} className={styles.timetableRow}>
                  <label className={styles.timetableCheck}>
                    <input
                      type="checkbox"
                      checked={tt.visible}
                      onChange={() => void handleToggleTimetable(tt)}
                    />
                    <span
                      className={styles.swatch}
                      style={{ background: tt.color }}
                    />
                    <span>{tt.name}</span>
                  </label>
                  <div className={styles.noteCardActions}>
                    <button
                      type="button"
                      className={styles.tinyBtn}
                      title={s.sidebar.copyIcs}
                      onClick={() => void handleCopyIcs(tt.icsPath)}
                    >
                      ICS
                    </button>
                    {!tt.system ? (
                      <button
                        type="button"
                        className={styles.tinyBtn}
                        aria-label={`Delete ${tt.name}`}
                        onClick={() =>
                          void plannerService
                            .deleteTimetable(tt.id)
                            .then(bumpRefresh)
                        }
                      >
                        ×
                      </button>
                    ) : null}
                  </div>
                </li>
              ))}
            </ul>
            {addingTimetable ? (
              <form className={styles.stackSm} onSubmit={handleCreateTimetable}>
                <input
                  placeholder="Timetable name (e.g. Gym)"
                  value={newTtName}
                  onChange={(e) => setNewTtName(e.target.value)}
                />
                <div className={styles.inlineRow}>
                  <input
                    type="color"
                    value={newTtColor}
                    onChange={(e) => setNewTtColor(e.target.value)}
                  />
                  <label className={styles.pinToggle}>
                    <input
                      type="checkbox"
                      checked={newTtAllowOverlap}
                      onChange={(e) => setNewTtAllowOverlap(e.target.checked)}
                    />
                    <span>Can overlap</span>
                  </label>
                </div>
                <div className={styles.inlineRow}>
                  <button type="submit" className={styles.primaryBtn}>
                    Save
                  </button>
                  <button
                    type="button"
                    className={styles.secondaryBtn}
                    onClick={() => setAddingTimetable(false)}
                  >
                    ×
                  </button>
                </div>
              </form>
            ) : (
              <button
                type="button"
                className={styles.secondaryBtn}
                style={{ marginTop: "0.45rem", width: "100%" }}
                onClick={() => setAddingTimetable(true)}
              >
                {s.sidebar.newTimetable}
              </button>
            )}
          </div>

          <div className={styles.sideBlock}>
            <h3 className={styles.sideHeading}>{s.sidebar.savedViews}</h3>
            <div className={styles.profileRadios}>
              <label>
                <input
                  type="radio"
                  name="planner-profile"
                  checked={savedProfile === "full_week"}
                  onChange={() => setSavedProfile("full_week")}
                />
                <span>{s.sidebar.fullWeek}</span>
              </label>
              <label>
                <input
                  type="radio"
                  name="planner-profile"
                  checked={savedProfile === "exam_mode"}
                  onChange={() => setSavedProfile("exam_mode")}
                />
                <span>{s.sidebar.examMode}</span>
              </label>
            </div>
          </div>

          <div className={styles.sideBlock}>
            <h3 className={styles.sideHeading}>{s.sidebar.filters}</h3>
            <div className={styles.stackSm}>
              <select
                aria-label={s.sidebar.allCourses}
                value={courseFilter}
                onChange={(e) => setCourseFilter(e.target.value)}
              >
                <option value="">{s.sidebar.allCourses}</option>
                {courses.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>

              <select
                aria-label={s.sidebar.allTypes}
                value={typeFilter}
                onChange={(e) => setTypeFilter(e.target.value)}
              >
                <option value="">{s.sidebar.allTypes}</option>
                {Object.entries(s.eventTypes).map(([key, label]) => (
                  <option key={key} value={key}>
                    {label}
                  </option>
                ))}
              </select>

              <label className={styles.compactLabel}>
                <span>{s.sidebar.weekStart}</span>
                <select
                  value={settings.weekStartDay}
                  onChange={(e) =>
                    void handleChangeWeekStart(Number(e.target.value))
                  }
                >
                  <option value={6}>{s.sidebar.saturday}</option>
                  <option value={7}>{s.sidebar.sunday}</option>
                  <option value={1}>{s.sidebar.monday}</option>
                </select>
              </label>

              <label className={styles.toggleCheck}>
                <input
                  type="checkbox"
                  checked={showFreeGaps}
                  onChange={(e) => setShowFreeGaps(e.target.checked)}
                />
                <span>{s.sidebar.freeTimeFinder}</span>
              </label>

              <label className={styles.toggleCheck}>
                <input
                  type="checkbox"
                  checked={showSuggestions}
                  onChange={(e) => setShowSuggestions(e.target.checked)}
                />
                <span>{s.sidebar.suggestionsToggle}</span>
              </label>
            </div>
          </div>
        </aside>

        {/* CENTER CALENDAR STAGE */}
        <section className={styles.mainStage} aria-label="Calendar stage">
          <div className={styles.stageToolbar}>
            <div className={styles.navBtns}>
              <button
                type="button"
                className={styles.secondaryBtn}
                aria-label={s.prev}
                onClick={() => shiftPeriod(-1)}
              >
                ‹
              </button>
              <button
                type="button"
                className={styles.secondaryBtn}
                onClick={() => setSelectedDate(startOfDayLocal(new Date()))}
              >
                {s.today}
              </button>
              <button
                type="button"
                className={styles.secondaryBtn}
                aria-label={s.next}
                onClick={() => shiftPeriod(1)}
              >
                ›
              </button>
              <span className={styles.periodTitle}>{periodLabel}</span>
            </div>

            <div className={styles.stageControlsRight}>
              {(view === "week" || view === "day") && (
                <>
                  <div
                    className={styles.densityPills}
                    role="group"
                    aria-label={isAr ? "كثافة الشبكة" : "Schedule zoom"}
                  >
                    {(["compact", "comfy", "spacious"] as const).map((dKey) => (
                      <button
                        key={dKey}
                        type="button"
                        className={styles.densityBtn}
                        data-active={density === dKey}
                        onClick={() => setDensity(dKey)}
                      >
                        {dKey === "compact"
                          ? isAr
                            ? "مضغوط"
                            : "Compact"
                          : dKey === "comfy"
                            ? isAr
                              ? "مريح"
                              : "Comfy"
                            : isAr
                              ? "واسع"
                              : "Spacious"}
                      </button>
                    ))}
                  </div>
                  <button
                    type="button"
                    className={styles.tinyBtn}
                    onClick={() => setExtendedHours((v) => !v)}
                  >
                    {extendedHours
                      ? isAr
                        ? "ساعات الدراسة"
                        : "Core hrs"
                      : isAr
                        ? "اليوم كامل 24س"
                        : "06:00–24:00"}
                  </button>
                </>
              )}

              <div className={styles.viewTabs} role="group" aria-label="Views">
                {(
                  [
                    "week",
                    "day",
                    "month",
                    "agenda",
                    "deadlines",
                    "term",
                  ] as const
                ).map((mode) => (
                  <button
                    key={mode}
                    type="button"
                    className={styles.viewTabBtn}
                    aria-pressed={view === mode}
                    onClick={() => setView(mode)}
                  >
                    {s.views[mode]}
                  </button>
                ))}
              </div>
            </div>
          </div>

          {/* Horizontal Scrollable Week Day-Stream Strip */}
          {view === "week" ? (
            <div
              className={styles.dayStreamRail}
              aria-label={isAr ? "شريط أيام الأسبوع" : "Week day stream"}
            >
              {weekDays.map((day) => {
                const key = localDateKey(day);
                const dayItems = eventsByDay.get(key) ?? [];
                const isExpanded = expandedDayKey === key;
                return (
                  <button
                    key={key}
                    type="button"
                    className={styles.dayStreamCard}
                    data-expanded={isExpanded}
                    onClick={() => toggleDayExpand(day)}
                  >
                    <div className={styles.dayStreamTop}>
                      <strong>
                        {formatDayShort(day, locale)} {day.getDate()}
                      </strong>
                      <span className={styles.mutedSmall}>
                        {dayItems.length}
                      </span>
                    </div>
                    <div className={styles.dayStreamDots}>
                      {dayItems.slice(0, 7).map((ev) => (
                        <span
                          key={ev.occurrenceKey}
                          className={styles.dayStreamDot}
                          style={{ background: ev.color || "#0f766e" }}
                          title={ev.title}
                        />
                      ))}
                    </div>
                  </button>
                );
              })}
            </div>
          ) : null}

          {/* Smooth Animated Expanded Day Preview */}
          {renderExpandedDayPreview()}

          {status === "loading" && events.length === 0 ? (
            <p role="status">{s.loading}</p>
          ) : status === "error" ? (
            <div role="alert">
              <p>{s.loadError}</p>
              <button
                type="button"
                className={styles.primaryBtn}
                onClick={bumpRefresh}
              >
                {s.retry}
              </button>
            </div>
          ) : view === "week" ? (
            renderTimeGrid(weekDays)
          ) : view === "day" ? (
            renderTimeGrid([selectedDate])
          ) : view === "month" ? (
            <div className={styles.monthGrid}>
              {monthDays.map((day) => {
                const key = localDateKey(day);
                const list = eventsByDay.get(key) ?? [];
                const isExpanded = expandedDayKey === key;
                const heat =
                  list.length >= 5
                    ? "heavy"
                    : list.length >= 3
                      ? "busy"
                      : "calm";
                return (
                  <div
                    key={key}
                    className={styles.monthCell}
                    data-heat={heat}
                    data-expanded={isExpanded}
                    onClick={() => toggleDayExpand(day)}
                  >
                    <div className={styles.dayStreamTop}>
                      <button
                        type="button"
                        className={styles.tinyBtn}
                        onClick={(evClick) => {
                          evClick.stopPropagation();
                          toggleDayExpand(day);
                        }}
                      >
                        {day.getDate()}
                      </button>
                      {list.length > 0 ? (
                        <small className={styles.mutedSmall}>
                          {list.length}
                        </small>
                      ) : null}
                    </div>
                    {list.slice(0, 4).map((ev) => (
                      <button
                        key={ev.occurrenceKey}
                        type="button"
                        className={styles.monthChip}
                        style={{ background: ev.color || "#0f766e" }}
                        onClick={(evClick) => {
                          evClick.stopPropagation();
                          setSelectedEventKey(ev.occurrenceKey);
                        }}
                      >
                        {ev.collisionSeverity === "hard" ? "⚠ " : ""}
                        {ev.hasClassNote || ev.hasMyNote ? "📝 " : ""}
                        {ev.title}
                      </button>
                    ))}
                  </div>
                );
              })}
            </div>
          ) : view === "agenda" ? (
            <div className={styles.agendaList}>
              {Array.from(eventsByDay.entries()).length === 0 ? (
                <p className={styles.mutedSmall}>{s.popover.emptyHint}</p>
              ) : (
                Array.from(eventsByDay.entries()).map(([dayKey, dayList]) => (
                  <div key={dayKey} className={styles.agendaDayCard}>
                    <h4>{formatFullDate(parseLocalDateKey(dayKey), locale)}</h4>
                    <ul className={styles.compactList}>
                      {dayList.map((ev) => (
                        <li key={ev.occurrenceKey}>
                          <span>
                            <strong>
                              {formatShortTime(ev.startsAt, locale)}
                            </strong>{" "}
                            · {ev.title}
                            {ev.courseName ? ` (${ev.courseName})` : ""}
                            {ev.skipped ? " [Skipped]" : ""}
                          </span>
                          <button
                            type="button"
                            className={styles.tinyBtn}
                            onClick={() =>
                              setSelectedEventKey(ev.occurrenceKey)
                            }
                          >
                            Inspect
                          </button>
                        </li>
                      ))}
                    </ul>
                  </div>
                ))
              )}
            </div>
          ) : view === "deadlines" ? (
            <div className={styles.deadlinesBoard}>
              {(
                [
                  ["overdue", s.deadlines.overdue, deadlinesBoard?.overdue],
                  ["today", s.deadlines.today, deadlinesBoard?.today],
                  ["thisWeek", s.deadlines.thisWeek, deadlinesBoard?.thisWeek],
                  ["later", s.deadlines.later, deadlinesBoard?.later],
                ] as const
              ).map(([colKey, colTitle, items]) => (
                <div key={colKey} className={styles.deadlineCol}>
                  <h4>
                    {colTitle} ({items?.length ?? 0})
                  </h4>
                  {!items || items.length === 0 ? (
                    <small className={styles.mutedSmall}>
                      {s.deadlines.empty}
                    </small>
                  ) : (
                    items.map((ev) => (
                      <button
                        key={ev.occurrenceKey}
                        type="button"
                        className={styles.deadlineCard}
                        onClick={() => setSelectedEventKey(ev.occurrenceKey)}
                      >
                        <strong>{ev.title}</strong>
                        <div className={styles.mutedSmall}>
                          {ev.courseName ?? ev.type} ·{" "}
                          {new Date(ev.startsAt).toLocaleDateString()}
                        </div>
                      </button>
                    ))
                  )}
                </div>
              ))}
            </div>
          ) : (
            <div className={styles.termStrip}>
              {termWeeks.map((wk) => (
                <div
                  key={wk.weekNumber}
                  className={styles.termWeekCard}
                  data-crunch={wk.crunchWeek}
                >
                  <div className={styles.cardTopSpread}>
                    <strong>{s.term.weekLabel(wk.weekNumber)}</strong>
                    {wk.crunchWeek ? (
                      <span className={styles.clashPill}>
                        🔥 {s.term.crunchBadge}
                      </span>
                    ) : null}
                  </div>
                  <div className={styles.mutedSmall}>
                    {wk.startsOn} → {wk.endsOn}
                  </div>
                  <div className={styles.mutedSmall}>
                    {s.term.sessions(wk.sessionsCount)} ·{" "}
                    {s.term.deadlines(wk.deadlinesCount)} ·{" "}
                    {s.term.exams(wk.examsCount)}
                  </div>
                  {wk.holidayLabels.length > 0 ? (
                    <div className={styles.freePill}>
                      🏖 {wk.holidayLabels.join(", ")}
                    </div>
                  ) : null}
                </div>
              ))}
            </div>
          )}
        </section>

        {/* RIGHT INSPECTOR / CUSTOMIZABLE STUDY & PERSONAL STUDIO / RICH NOTES */}
        <aside className={styles.inspector} aria-label={s.popover.heading}>
          <div className={styles.inspectorHead}>
            <h3>
              {quickCreateOpen
                ? editingPersonalId
                  ? isAr
                    ? "تعديل وتخصيص البطاقة"
                    : "Customize Block"
                  : s.quickCreate.heading
                : s.popover.heading}
            </h3>
            {(selectedEvent || quickCreateOpen) && (
              <button
                type="button"
                className={styles.tinyBtn}
                onClick={() => {
                  setSelectedEventKey(null);
                  setQuickCreateOpen(false);
                  setEditingPersonalId(null);
                }}
              >
                ×
              </button>
            )}
          </div>

          {quickCreateOpen ? (
            <form
              className={styles.quickCreateBox}
              onSubmit={submitQuickCreate}
            >
              {/* Mode switcher: Study Session vs Personal / Going Out */}
              <div className={styles.presetChipsRow}>
                <button
                  type="button"
                  className={styles.presetChip}
                  data-active={qcCategory === "study"}
                  onClick={() => handleSwitchCardCategory("study")}
                >
                  📚 {isAr ? "جلسة مذاكرة" : "Study Session"}
                </button>
                <button
                  type="button"
                  className={styles.presetChip}
                  data-active={qcCategory === "personal"}
                  onClick={() => handleSwitchCardCategory("personal")}
                >
                  🌟 {isAr ? "شخصي / خروجة" : "Personal / Going Out"}
                </button>
              </div>

              {quickCreateClashingEvents.length > 0 ? (
                <div className={styles.errBanner} role="alert">
                  <div>
                    ⚠ {s.quickCreate.clashWarning} (
                    {quickCreateClashingEvents.map((e) => e.title).join(", ")})
                  </div>
                  {freeSlots.length > 0 ? (
                    <button
                      type="button"
                      className={styles.tinyBtn}
                      style={{ marginTop: "0.35rem" }}
                      onClick={snapCardToNextFreeSlot}
                    >
                      ✨{" "}
                      {isAr ? "انقل لأقرب وقت متاح" : "Snap to next free slot"}
                    </button>
                  ) : null}
                </div>
              ) : null}

              {/* Quick 1-tap templates + unrestricted title */}
              <div className={styles.presetChipsRow}>
                {quickTitlePresets.map((preset) => (
                  <button
                    key={preset}
                    type="button"
                    className={styles.presetChip}
                    data-active={qcTitle === preset}
                    onClick={() => setQcTitle(preset)}
                  >
                    {preset}
                  </button>
                ))}
              </div>

              <label className={styles.compactLabel}>
                <span>{s.quickCreate.titleLabel}</span>
                <input
                  required
                  placeholder={
                    qcCategory === "study"
                      ? isAr
                        ? "مثال: مراجعة شبكات شيت 4..."
                        : "e.g. Networks Sheet 4 deep practice..."
                      : isAr
                        ? "مثال: خروجة عشاء / جيم / مشوار..."
                        : "e.g. Going out with friends / Gym / Errands..."
                  }
                  value={qcTitle}
                  onChange={(e) => setQcTitle(e.target.value)}
                />
              </label>

              {/* Target Schedule + inline new custom schedule */}
              <div className={styles.compactLabel}>
                <div className={styles.dayStreamTop}>
                  <span>{s.quickCreate.timetableLabel}</span>
                  <button
                    type="button"
                    className={styles.tinyBtn}
                    onClick={() => setInlineNewScheduleOpen((v) => !v)}
                  >
                    + {isAr ? "جدول مخصص" : "Custom schedule"}
                  </button>
                </div>
                <select
                  aria-label={s.quickCreate.timetableLabel}
                  value={qcTimetableId}
                  onChange={(e) => {
                    const nextId = e.target.value;
                    setQcTimetableId(nextId);
                    const found = personalTimetables.find(
                      (t) => t.id === nextId,
                    );
                    if (found?.color) setQcColor(found.color);
                  }}
                >
                  {personalTimetables.map((tt) => (
                    <option key={tt.id} value={tt.id}>
                      {tt.name}
                    </option>
                  ))}
                </select>
              </div>

              {inlineNewScheduleOpen ? (
                <div className={styles.inlineRow}>
                  <input
                    style={{ flex: 1 }}
                    placeholder={
                      isAr
                        ? "اسم الجدول (خروجات، جيم...)"
                        : "Schedule name (Going Out, Gym...)"
                    }
                    value={inlineNewScheduleName}
                    onChange={(e) => setInlineNewScheduleName(e.target.value)}
                  />
                  <button
                    type="button"
                    className={styles.secondaryBtn}
                    onClick={() => void handleCreateInlineSchedule()}
                  >
                    {isAr ? "إضافة" : "Create"}
                  </button>
                </div>
              ) : null}

              {/* Color Swatches + Unrestricted Color Picker */}
              <div className={styles.compactLabel}>
                <span>{isAr ? "لون البطاقة" : "Card color"}</span>
                <div className={styles.paletteRow}>
                  {CARD_SWATCHES.map((hex) => (
                    <button
                      key={hex}
                      type="button"
                      className={styles.paletteSwatch}
                      aria-label={`Color ${hex}`}
                      data-active={qcColor.toLowerCase() === hex.toLowerCase()}
                      style={{ backgroundColor: hex }}
                      onClick={() => setQcColor(hex)}
                    />
                  ))}
                  <input
                    type="color"
                    aria-label={isAr ? "لون مخصص" : "Custom color"}
                    value={qcColor}
                    onChange={(e) => setQcColor(e.target.value)}
                  />
                </div>
              </div>

              {/* Unrestricted Timing: All-day toggle, Start/End, and Duration chips */}
              <label className={styles.toggleCheck}>
                <input
                  type="checkbox"
                  checked={qcAllDay}
                  onChange={(e) => setQcAllDay(e.target.checked)}
                />
                <span>
                  {isAr ? "طوال اليوم (بدون تقييد بساعات)" : "All-day block"}
                </span>
              </label>

              <div className={styles.twoColFields}>
                <label className={styles.compactLabel}>
                  <span>{s.quickCreate.startLabel}</span>
                  <input
                    type="datetime-local"
                    value={qcStart}
                    onChange={(e) => setQcStart(e.target.value)}
                  />
                </label>
                {!qcAllDay ? (
                  <label className={styles.compactLabel}>
                    <span>{s.quickCreate.endLabel}</span>
                    <input
                      type="datetime-local"
                      value={qcEnd}
                      onChange={(e) => setQcEnd(e.target.value)}
                    />
                  </label>
                ) : null}
              </div>

              {!qcAllDay ? (
                <div className={styles.presetChipsRow}>
                  {DURATION_PRESETS_MIN.map((mins) => (
                    <button
                      key={mins}
                      type="button"
                      className={styles.presetChip}
                      data-active={currentDurationMin === mins}
                      onClick={() => applyDurationPreset(mins)}
                    >
                      {formatDurationChip(mins)}
                    </button>
                  ))}
                </div>
              ) : null}

              {/* Optional Course Link & Location */}
              <div className={styles.twoColFields}>
                <label className={styles.compactLabel}>
                  <span>
                    {isAr ? "ربط بمادة (اختياري)" : "Course (optional)"}
                  </span>
                  <select
                    value={qcCourseId}
                    onChange={(e) => setQcCourseId(e.target.value)}
                  >
                    <option value="">{isAr ? "بدون مادة" : "None"}</option>
                    {courses.map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.name}
                      </option>
                    ))}
                  </select>
                </label>

                <label className={styles.compactLabel}>
                  <span>{s.quickCreate.locationLabel}</span>
                  <input
                    placeholder={
                      isAr ? "البيت، كافيه، مكتبة..." : "Home, Cafe, Library..."
                    }
                    value={qcLocation}
                    onChange={(e) => setQcLocation(e.target.value)}
                  />
                </label>
              </div>

              {/* Notes / Goals */}
              <label className={styles.compactLabel}>
                <span>
                  {isAr ? "تفاصيل أو أهداف الجلسة" : "Notes & checklist goals"}
                </span>
                <textarea
                  rows={2}
                  placeholder={
                    isAr
                      ? "اكتب أي تفاصيل أو خطوات تريد إنجازها بحرية..."
                      : "Add custom goals, links, or personal details..."
                  }
                  value={qcNotes}
                  onChange={(e) => setQcNotes(e.target.value)}
                />
              </label>

              {/* Recurrence, Flexibility & Reminder */}
              <div className={styles.twoColFields}>
                <label className={styles.compactLabel}>
                  <span>{s.quickCreate.repeatLabel}</span>
                  <select
                    value={qcRepeat}
                    onChange={(e) =>
                      setQcRepeat(
                        e.target.value as
                          "none" | "daily" | "weekly" | "biweekly",
                      )
                    }
                  >
                    <option value="none">{s.quickCreate.repeatNone}</option>
                    <option value="daily">{s.quickCreate.repeatDaily}</option>
                    <option value="weekly">{s.quickCreate.repeatWeekly}</option>
                    <option value="biweekly">
                      {s.quickCreate.repeatBiweekly}
                    </option>
                  </select>
                </label>

                <label className={styles.compactLabel}>
                  <span>{s.quickCreate.flexibilityLabel}</span>
                  <select
                    value={qcFlexibility}
                    onChange={(e) =>
                      setQcFlexibility(e.target.value as "fixed" | "flexible")
                    }
                  >
                    <option value="fixed">{s.quickCreate.fixed}</option>
                    <option value="flexible">{s.quickCreate.flexible}</option>
                  </select>
                </label>
              </div>

              <div className={styles.twoColFields}>
                {qcRepeat !== "none" ? (
                  <label className={styles.compactLabel}>
                    <span>{isAr ? "تكرار حتى تاريخ" : "Repeat until"}</span>
                    <input
                      type="date"
                      value={qcRepeatUntil}
                      onChange={(e) => setQcRepeatUntil(e.target.value)}
                    />
                  </label>
                ) : null}

                <label className={styles.compactLabel}>
                  <span>{isAr ? "تذكير قبل الموعد" : "Reminder"}</span>
                  <select
                    value={qcReminderMin}
                    onChange={(e) => setQcReminderMin(e.target.value)}
                  >
                    <option value="">
                      {isAr ? "بدون تذكير" : "No reminder"}
                    </option>
                    <option value="10">10 min</option>
                    <option value="15">15 min</option>
                    <option value="30">30 min</option>
                    <option value="60">1 hour</option>
                  </select>
                </label>
              </div>

              <div className={styles.inlineRow}>
                <button type="submit" className={styles.primaryBtn}>
                  {s.quickCreate.save}
                </button>
                <button
                  type="button"
                  className={styles.secondaryBtn}
                  onClick={() => {
                    setQuickCreateOpen(false);
                    setEditingPersonalId(null);
                  }}
                >
                  {s.quickCreate.cancel}
                </button>
              </div>
            </form>
          ) : selectedEvent ? (
            <div>
              <div className={styles.badgeRow}>
                <span className={styles.pill}>
                  {s.eventTypes[selectedEvent.type] ?? selectedEvent.type}
                </span>
                {selectedEvent.timetableName ? (
                  <span className={styles.pill}>
                    {selectedEvent.timetableName}
                  </span>
                ) : null}
                {selectedEvent.skipped ? (
                  <span className={styles.pill}>{s.popover.skippedBadge}</span>
                ) : null}
                {selectedEvent.status === "cancelled" ? (
                  <span className={styles.clashPill}>
                    {s.popover.cancelledBadge}
                  </span>
                ) : null}
                {selectedEvent.exceptionAction === "move" ? (
                  <span className={styles.pill}>{s.popover.movedBadge}</span>
                ) : null}
                {selectedEvent.collisionSeverity ? (
                  <span className={styles.clashPill}>
                    ⚠{" "}
                    {selectedEvent.collisionSeverity === "hard"
                      ? s.popover.hardClash
                      : selectedEvent.collisionSeverity === "soft"
                        ? s.popover.softClash
                        : s.popover.infoClash}
                  </span>
                ) : null}
              </div>

              {selectedEvent.movedAfterSkip ? (
                <div className={styles.overloadBanner} role="status">
                  {s.banners.movedSkipNotice}
                </div>
              ) : null}

              <h4 style={{ margin: "0.2rem 0 0.4rem" }}>
                {selectedEvent.title}
              </h4>
              <div className={styles.stackSm}>
                <span className={styles.mutedSmall}>
                  🕒 {new Date(selectedEvent.startsAt).toLocaleString()}
                  {selectedEvent.endsAt
                    ? ` – ${formatShortTime(selectedEvent.endsAt, locale)}`
                    : ""}
                </span>
                {selectedEvent.courseName ? (
                  <span className={styles.mutedSmall}>
                    🎓 {selectedEvent.courseName}
                    {selectedEvent.courseCode
                      ? ` (${selectedEvent.courseCode})`
                      : ""}
                    {selectedEvent.className
                      ? ` · ${selectedEvent.className}`
                      : ""}
                  </span>
                ) : null}
                {selectedEvent.location ? (
                  <span className={styles.mutedSmall}>
                    📍 {selectedEvent.location}
                  </span>
                ) : null}
                {selectedEvent.instructor ? (
                  <span className={styles.mutedSmall}>
                    👤 {selectedEvent.instructor}
                  </span>
                ) : null}
                {selectedEvent.exceptionReason ? (
                  <span className={styles.mutedSmall}>
                    ℹ {selectedEvent.exceptionReason}
                  </span>
                ) : null}
                {selectedEvent.skipReason ? (
                  <span className={styles.mutedSmall}>
                    🔒 {selectedEvent.skipReason}
                  </span>
                ) : null}
              </div>

              <div className={styles.inlineRow} style={{ marginTop: "0.6rem" }}>
                {selectedEvent.href ? (
                  <Link to={selectedEvent.href} className={styles.secondaryBtn}>
                    {selectedEvent.resourceId
                      ? s.popover.openMaterial
                      : s.popover.openClass}
                  </Link>
                ) : null}
                {selectedEvent.onlineUrl ? (
                  <a
                    href={selectedEvent.onlineUrl}
                    target="_blank"
                    rel="noreferrer"
                    className={styles.secondaryBtn}
                  >
                    Join online
                  </a>
                ) : null}
              </div>

              {/* Strictly private Skip / Undo / Use This Time */}
              {selectedEvent.seriesId &&
              selectedEvent.status !== "cancelled" ? (
                <div className={styles.skipBox}>
                  {!selectedEvent.skipped ? (
                    <>
                      <input
                        placeholder={s.popover.skipReasonPlaceholder}
                        value={skipReason}
                        onChange={(e) => setSkipReason(e.target.value)}
                      />
                      <div className={styles.inlineRow}>
                        <button
                          type="button"
                          className={styles.secondaryBtn}
                          onClick={() =>
                            void handleSkip(selectedEvent, "occurrence")
                          }
                        >
                          {s.popover.skipThis}
                        </button>
                        <button
                          type="button"
                          className={styles.secondaryBtn}
                          onClick={() =>
                            void handleSkip(selectedEvent, "following")
                          }
                        >
                          {s.popover.skipFollowing}
                        </button>
                        <button
                          type="button"
                          className={styles.tinyBtn}
                          onClick={() =>
                            void handleSkip(selectedEvent, "series")
                          }
                        >
                          {s.popover.skipSeries}
                        </button>
                      </div>
                    </>
                  ) : (
                    <>
                      <div className={styles.inlineRow}>
                        <button
                          type="button"
                          className={styles.secondaryBtn}
                          onClick={() => void handleUndoSkip(selectedEvent)}
                        >
                          ↩ {s.popover.undoSkip}
                        </button>
                        <button
                          type="button"
                          className={styles.primaryBtn}
                          onClick={() => setUseTimeOpen((v) => !v)}
                        >
                          {s.popover.useThisTime}
                        </button>
                      </div>
                      {useTimeOpen ? (
                        <form
                          className={styles.stackSm}
                          onSubmit={handleUseSkippedTime}
                        >
                          <input
                            required
                            placeholder={s.popover.useTimeTitlePlaceholder}
                            value={useTimeTitle}
                            onChange={(e) => setUseTimeTitle(e.target.value)}
                          />
                          <select
                            value={
                              useTimeTimetableId ||
                              personalTimetables[0]?.id ||
                              ""
                            }
                            onChange={(e) =>
                              setUseTimeTimetableId(e.target.value)
                            }
                          >
                            {personalTimetables.map((tt) => (
                              <option key={tt.id} value={tt.id}>
                                {tt.name}
                              </option>
                            ))}
                          </select>
                          <button type="submit" className={styles.primaryBtn}>
                            {s.quickCreate.save}
                          </button>
                        </form>
                      ) : null}
                    </>
                  )}
                </div>
              ) : null}

              {/* Personal & Study Event Customize / Single-date exception / Delete */}
              {selectedEvent.personalEventId ? (
                <div
                  className={styles.inlineRow}
                  style={{ marginTop: "0.65rem" }}
                >
                  <button
                    type="button"
                    className={styles.accentBtn}
                    onClick={() => openEditPersonalCard(selectedEvent)}
                  >
                    ✎ {isAr ? "تعديل وتخصيص" : "Edit / Customize"}
                  </button>
                  <button
                    type="button"
                    className={styles.secondaryBtn}
                    onClick={() => void handleSkipPersonalDate(selectedEvent)}
                  >
                    {s.popover.cancelThisDate}
                  </button>
                  <button
                    type="button"
                    className={styles.dangerBtn}
                    onClick={() => void handleDeletePersonal(selectedEvent)}
                  >
                    {s.popover.deleteEvent}
                  </button>
                </div>
              ) : null}

              {noteTarget ? (
                <RichNoteEditor
                  service={plannerService}
                  targetType={noteTarget.targetType}
                  targetId={noteTarget.targetId}
                  occurrenceDate={noteTarget.occurrenceDate}
                  courseId={selectedEvent.courseId}
                  canManageCourse={selectedCourseCanManage}
                  s={s}
                  onChanged={bumpRefresh}
                />
              ) : null}
            </div>
          ) : (
            <div className={styles.stackSm}>
              <p className={styles.mutedSmall}>{s.popover.emptyHint}</p>
              <button
                type="button"
                className={styles.secondaryBtn}
                onClick={() => openQuickCreateAt(selectedDate, 16, "study")}
              >
                + {isAr ? "تخصيص جلسة مذاكرة جديدة" : "New custom study block"}
              </button>
              <button
                type="button"
                className={styles.secondaryBtn}
                onClick={() => openQuickCreateAt(selectedDate, 19, "personal")}
              >
                +{" "}
                {isAr
                  ? "تخصيص مشوار أو خروجة"
                  : "New personal / going out plan"}
              </button>
            </div>
          )}
        </aside>
      </div>

      {/* Course & Global Lecture Notes Search Modal */}
      {notesSearchOpen ? (
        <div
          className={styles.modalBackdrop}
          onClick={() => setNotesSearchOpen(false)}
        >
          <div
            className={styles.modalCard}
            role="dialog"
            aria-label={s.sidebar.notesSearchBtn}
            onClick={(e) => e.stopPropagation()}
          >
            <div className={styles.cardTopSpread}>
              <h3>{s.sidebar.notesSearchBtn}</h3>
              <button
                type="button"
                className={styles.tinyBtn}
                onClick={() => setNotesSearchOpen(false)}
              >
                ×
              </button>
            </div>
            <form className={styles.inlineRow} onSubmit={runNotesSearch}>
              <input
                style={{ flex: 1 }}
                placeholder={s.notes.searchPlaceholder}
                value={notesQuery}
                onChange={(e) => setNotesQuery(e.target.value)}
              />
              <button type="submit" className={styles.primaryBtn}>
                Search
              </button>
            </form>
            <div className={styles.stackSm} style={{ marginTop: "0.8rem" }}>
              {searchedNotes.length === 0 ? (
                <small className={styles.mutedSmall}>{s.notes.noNotes}</small>
              ) : (
                searchedNotes.map((n) => (
                  <div key={n.id} className={styles.noteCard}>
                    <strong>{n.title || n.authorName}</strong>{" "}
                    <small className={styles.noteMeta}>
                      [{n.visibility}]{" "}
                      {n.occurrenceDate ? `· ${n.occurrenceDate}` : ""}
                    </small>
                    <p style={{ margin: "0.25rem 0 0" }}>{n.plainText}</p>
                  </div>
                ))
              )}
            </div>
          </div>
        </div>
      ) : null}
    </main>
  );
}
