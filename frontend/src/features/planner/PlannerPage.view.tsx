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

  // New Timetable form
  const [addingTimetable, setAddingTimetable] = useState(false);
  const [newTtName, setNewTtName] = useState("");
  const [newTtColor, setNewTtColor] = useState("#0284c7");
  const [newTtAllowOverlap, setNewTtAllowOverlap] = useState(false);

  // Inspector selection / Quick create
  const [selectedEventKey, setSelectedEventKey] = useState<string | null>(null);
  const [skipReason, setSkipReason] = useState("");
  const [useTimeOpen, setUseTimeOpen] = useState(false);
  const [useTimeTitle, setUseTimeTitle] = useState("");
  const [useTimeTimetableId, setUseTimeTimetableId] = useState("");

  const [quickCreateOpen, setQuickCreateOpen] = useState(false);
  const [qcTitle, setQcTitle] = useState("");
  const [qcTimetableId, setQcTimetableId] = useState("");
  const [qcStart, setQcStart] = useState("");
  const [qcEnd, setQcEnd] = useState("");
  const [qcLocation, setQcLocation] = useState("");
  const [qcRepeat, setQcRepeat] = useState<
    "none" | "daily" | "weekly" | "biweekly"
  >("none");
  const [qcFlexibility, setQcFlexibility] = useState<"fixed" | "flexible">(
    "fixed",
  );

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

  // Active timetable IDs according to saved profile
  const activeTimetableParam = useMemo(() => {
    if (timetables.length === 0) return undefined;
    if (savedProfile === "exam_mode") {
      return timetables
        .filter((t) => t.kind === "college" || t.kind === "study")
        .map((t) => t.id);
    }
    return undefined;
  }, [savedProfile, timetables]);

  // Load main layered calendar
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

  // Pre-save overlap check when quick-creating a personal event
  const quickCreateHasOverlap = useMemo(() => {
    if (!quickCreateOpen || !qcStart || !qcEnd) return false;
    const st = new Date(qcStart).getTime();
    const en = new Date(qcEnd).getTime();
    if (Number.isNaN(st) || Number.isNaN(en) || en <= st) return false;
    return events.some((ev) => {
      if (ev.allDay || ev.skipped || ev.status === "cancelled" || !ev.endsAt) {
        return false;
      }
      const evSt = new Date(ev.startsAt).getTime();
      const evEn = new Date(ev.endsAt).getTime();
      return st < evEn && evSt < en;
    });
  }, [events, qcEnd, qcStart, quickCreateOpen]);

  function openQuickCreateAt(day: Date, hour: number) {
    const start = new Date(day);
    start.setHours(hour, 0, 0, 0);
    const end = new Date(day);
    end.setHours(Math.min(23, hour + 1), 0, 0, 0);
    setSelectedEventKey(null);
    setQcTitle("");
    setQcLocation("");
    setQcStart(toDatetimeLocalValue(start));
    setQcEnd(toDatetimeLocalValue(end));
    const defaultTt =
      personalTimetables.find((t) => t.kind === "study") ??
      personalTimetables[0];
    setQcTimetableId(defaultTt?.id ?? "");
    setQcFlexibility(defaultTt?.kind === "study" ? "flexible" : "fixed");
    setQcRepeat("none");
    setQuickCreateOpen(true);
  }

  async function submitQuickCreate(e: React.FormEvent) {
    e.preventDefault();
    if (!qcTitle.trim() || !qcStart || !qcEnd) return;
    const startDate = new Date(qcStart);
    const endDate = new Date(qcEnd);
    const dowCode = ICS_DAY_CODES[isoDayOfWeek(startDate)] ?? "SA";
    const rrule =
      qcRepeat === "daily"
        ? "FREQ=DAILY;INTERVAL=1"
        : qcRepeat === "weekly"
          ? `FREQ=WEEKLY;INTERVAL=1;BYDAY=${dowCode}`
          : qcRepeat === "biweekly"
            ? `FREQ=WEEKLY;INTERVAL=2;BYDAY=${dowCode}`
            : null;

    await plannerService.createPersonalEvent({
      timetableId: qcTimetableId || null,
      title: qcTitle.trim(),
      location: qcLocation.trim() || null,
      startsAt: startDate.toISOString(),
      endsAt: endDate.toISOString(),
      rrule,
      flexibility: qcFlexibility,
    });
    setQuickCreateOpen(false);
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
      .filter((s) => s.minutes >= 90)
      .reduce((acc, cur) => acc + cur.minutes, 0);
    return Math.round(mins / 60);
  }, [freeSlots]);

  const eventsByDay = useMemo(() => {
    const map = new Map<string, PlannerEventDto[]>();
    for (const ev of events) {
      const k = localDateKey(new Date(ev.startsAt));
      const arr = map.get(k);
      if (arr) arr.push(ev);
      else map.set(k, [ev]);
    }
    return map;
  }, [events]);

  const hoursList = useMemo(() => {
    const out: number[] = [];
    for (let h = settings.dayStartHour; h < settings.dayEndHour; h++) {
      out.push(h);
    }
    return out;
  }, [settings.dayEndHour, settings.dayStartHour]);

  const todayKey = localDateKey(new Date());
  const nowMinutes = new Date().getHours() * 60 + new Date().getMinutes();
  const nowPct =
    ((nowMinutes - settings.dayStartHour * 60) /
      Math.max(60, (settings.dayEndHour - settings.dayStartHour) * 60)) *
    100;

  const periodLabel =
    view === "month"
      ? new Intl.DateTimeFormat(locale === "ar" ? "ar-EG" : "en-US", {
          month: "long",
          year: "numeric",
        }).format(selectedDate)
      : view === "day"
        ? formatFullDate(selectedDate, locale)
        : `${formatFullDate(weekDays[0], locale)} – ${formatFullDate(
            weekDays[6],
            locale,
          )}`;

  function renderTimeGrid(columns: ReadonlyArray<Date>) {
    return (
      <div
        className={styles.timeGridWrap}
        style={{ ["--cols" as string]: String(columns.length) }}
      >
        <div className={styles.timeGridHeader}>
          <span />
          {columns.map((day) => {
            const key = localDateKey(day);
            return (
              <button
                key={key}
                type="button"
                className={styles.dayColHeader}
                data-today={key === todayKey}
                onClick={() => {
                  setSelectedDate(day);
                  setView("day");
                }}
              >
                <span>{formatDayShort(day, locale)}</span>
                <strong>{day.getDate()}</strong>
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
            const dayEvents = eventsByDay.get(key) ?? [];
            const positioned = layoutDayTimedEvents(
              dayEvents,
              settings.dayStartHour,
              settings.dayEndHour,
            );
            const gapBlocks = showFreeGaps
              ? layoutAuxiliaryBlocks(
                  freeSlots.filter((g) => g.minutes >= 90),
                  key,
                  settings.dayStartHour,
                  settings.dayEndHour,
                )
              : [];
            const ghostBlocks = showSuggestions
              ? layoutAuxiliaryBlocks(
                  visibleSuggestions,
                  key,
                  settings.dayStartHour,
                  settings.dayEndHour,
                )
              : [];

            return (
              <div key={key} className={styles.dayTrack}>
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
                {new Intl.DateTimeFormat(locale === "ar" ? "ar-EG" : "en-US", {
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
                    onClick={() => setSelectedDate(day)}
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

            <div className={styles.viewTabs} role="group" aria-label="Views">
              {(
                ["week", "day", "month", "agenda", "deadlines", "term"] as const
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
                const heat =
                  list.length >= 5
                    ? "heavy"
                    : list.length >= 3
                      ? "busy"
                      : "calm";
                return (
                  <div key={key} className={styles.monthCell} data-heat={heat}>
                    <button
                      type="button"
                      className={styles.tinyBtn}
                      onClick={() => {
                        setSelectedDate(day);
                        setView("day");
                      }}
                    >
                      {day.getDate()}
                    </button>
                    {list.slice(0, 4).map((ev) => (
                      <button
                        key={ev.occurrenceKey}
                        type="button"
                        className={styles.monthChip}
                        style={{ background: ev.color || "#0f766e" }}
                        onClick={() => setSelectedEventKey(ev.occurrenceKey)}
                      >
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

        {/* RIGHT INSPECTOR / QUICK CREATE / RICH NOTES */}
        <aside className={styles.inspector} aria-label={s.popover.heading}>
          <div className={styles.inspectorHead}>
            <h3>
              {quickCreateOpen ? s.quickCreate.heading : s.popover.heading}
            </h3>
            {(selectedEvent || quickCreateOpen) && (
              <button
                type="button"
                className={styles.tinyBtn}
                onClick={() => {
                  setSelectedEventKey(null);
                  setQuickCreateOpen(false);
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
              {quickCreateHasOverlap ? (
                <div className={styles.errBanner} role="alert">
                  ⚠ {s.quickCreate.clashWarning}
                </div>
              ) : null}
              <label className={styles.compactLabel}>
                <span>{s.quickCreate.titleLabel}</span>
                <input
                  required
                  value={qcTitle}
                  onChange={(e) => setQcTitle(e.target.value)}
                />
              </label>
              <label className={styles.compactLabel}>
                <span>{s.quickCreate.timetableLabel}</span>
                <select
                  value={qcTimetableId}
                  onChange={(e) => setQcTimetableId(e.target.value)}
                >
                  {personalTimetables.map((tt) => (
                    <option key={tt.id} value={tt.id}>
                      {tt.name}
                    </option>
                  ))}
                </select>
              </label>
              <label className={styles.compactLabel}>
                <span>{s.quickCreate.startLabel}</span>
                <input
                  type="datetime-local"
                  value={qcStart}
                  onChange={(e) => setQcStart(e.target.value)}
                />
              </label>
              <label className={styles.compactLabel}>
                <span>{s.quickCreate.endLabel}</span>
                <input
                  type="datetime-local"
                  value={qcEnd}
                  onChange={(e) => setQcEnd(e.target.value)}
                />
              </label>
              <label className={styles.compactLabel}>
                <span>{s.quickCreate.locationLabel}</span>
                <input
                  value={qcLocation}
                  onChange={(e) => setQcLocation(e.target.value)}
                />
              </label>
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
              <div className={styles.inlineRow}>
                <button type="submit" className={styles.primaryBtn}>
                  {s.quickCreate.save}
                </button>
                <button
                  type="button"
                  className={styles.secondaryBtn}
                  onClick={() => setQuickCreateOpen(false)}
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

              {/* Personal Event Delete / Single-date exception */}
              {selectedEvent.personalEventId ? (
                <div
                  className={styles.inlineRow}
                  style={{ marginTop: "0.65rem" }}
                >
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
            <p className={styles.mutedSmall}>{s.popover.emptyHint}</p>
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
