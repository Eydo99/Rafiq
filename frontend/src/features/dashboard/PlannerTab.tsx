import { useCallback, useEffect, useMemo, useState } from "react";
import { useLocation } from "react-router-dom";
import type { SupportedLocale } from "../../config/env.config";
import type {
  CalendarEventDto,
  CalendarEventType,
  DashboardOverviewDto,
  StudySessionDto,
  TaskDto,
} from "../../models/interfaces/dashboard.dto";
import type { DashboardApiService } from "../../services/DashboardApiService";
import {
  addDays,
  addMonths,
  dateKey,
  durationLabel,
  endOfDay,
  formatDateTime,
  formatEventStatus,
  formatLongDate,
  formatMonthYear,
  formatTime,
  formatWeekday,
  fromLocalDateTimeInput,
  groupEventsByDay,
  monthGridDates,
  parseDateKey,
  startOfDay,
  toLocalDateTimeInput,
  weekDates,
} from "./dashboardFormat";
import type { DashboardStrings } from "./dashboard.strings";
import { DashboardLink, TypeBadge } from "./DashboardWidgets";
import styles from "./DashboardPage.module.css";

type PlannerView = "month" | "week" | "day";
type LoadState = "loading" | "ready" | "error";

const ALL_TYPES: ReadonlyArray<CalendarEventType> = [
  "lecture",
  "assignment",
  "exam",
  "task",
  "study",
  "other",
];

const TYPE_FILTERS: ReadonlyArray<CalendarEventType> = [
  "lecture",
  "assignment",
  "exam",
  "task",
  "study",
  "other",
];

interface Props {
  readonly service: DashboardApiService;
  readonly overview: DashboardOverviewDto;
  readonly locale: SupportedLocale;
  readonly s: DashboardStrings;
  readonly onRefresh: () => Promise<void> | void;
}

function parseView(raw: string | null): PlannerView {
  return raw === "week" || raw === "day" || raw === "month" ? raw : "month";
}

function formatTimer(seconds: number): string {
  const hours = Math.floor(seconds / 3600);
  const minutes = Math.floor((seconds % 3600) / 60);
  const secs = seconds % 60;
  const pad = (value: number) => String(value).padStart(2, "0");
  return hours > 0
    ? `${pad(hours)}:${pad(minutes)}:${pad(secs)}`
    : `${pad(minutes)}:${pad(secs)}`;
}

export function PlannerTab({ service, overview, locale, s, onRefresh }: Props) {
  const location = useLocation();
  const initialParams = useMemo(
    () => new URLSearchParams(location.search),
    // Read once when the planner mounts; later URL changes only switch tabs.
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [],
  );

  const [view, setView] = useState<PlannerView>(() =>
    parseView(initialParams.get("view")),
  );
  const [selectedDate, setSelectedDate] = useState<Date>(() => {
    const rawDate = initialParams.get("date");
    return rawDate ? parseDateKey(rawDate) : startOfDay(new Date());
  });
  const [activeTypes, setActiveTypes] =
    useState<ReadonlyArray<CalendarEventType>>(ALL_TYPES);
  const [courseFilter, setCourseFilter] = useState("");
  const [events, setEvents] = useState<ReadonlyArray<CalendarEventDto>>([]);
  const [calendarStatus, setCalendarStatus] = useState<LoadState>("loading");
  const [selectedEvent, setSelectedEvent] = useState<CalendarEventDto | null>(
    null,
  );
  const [calendarRefreshKey, setCalendarRefreshKey] = useState(0);

  const [tasks, setTasks] = useState<ReadonlyArray<TaskDto>>([]);
  const [tasksStatus, setTasksStatus] = useState<LoadState>("loading");
  const [taskFilter, setTaskFilter] = useState<"all" | "open" | "done">("open");
  const [taskEditingId, setTaskEditingId] = useState<string | null>(null);
  const [taskTitle, setTaskTitle] = useState("");
  const [taskNotes, setTaskNotes] = useState("");
  const [taskCourseId, setTaskCourseId] = useState("");
  const [taskDue, setTaskDue] = useState("");
  const [taskPriority, setTaskPriority] = useState<"low" | "normal" | "high">(
    "normal",
  );
  const [taskEstimate, setTaskEstimate] = useState("");
  const [taskBusy, setTaskBusy] = useState(false);
  const [taskMessage, setTaskMessage] = useState<string | null>(null);
  const [taskError, setTaskError] = useState<string | null>(null);

  const [sessions, setSessions] = useState<ReadonlyArray<StudySessionDto>>([]);
  const [sessionsStatus, setSessionsStatus] = useState<LoadState>("loading");
  const [sessionEditingId, setSessionEditingId] = useState<string | null>(null);
  const [sessionTitle, setSessionTitle] = useState("");
  const [sessionCourseId, setSessionCourseId] = useState("");
  const [sessionTaskId, setSessionTaskId] = useState("");
  const [sessionStart, setSessionStart] = useState(() =>
    toLocalDateTimeInput(new Date().toISOString()),
  );
  const [sessionMinutes, setSessionMinutes] = useState("30");
  const [sessionBusy, setSessionBusy] = useState(false);
  const [sessionMessage, setSessionMessage] = useState<string | null>(null);
  const [sessionError, setSessionError] = useState<string | null>(null);

  const [timerTitle, setTimerTitle] = useState(s.planner.timerDefaultTitle);
  const [timerCourseId, setTimerCourseId] = useState("");
  const [timerSeconds, setTimerSeconds] = useState(0);
  const [timerRunning, setTimerRunning] = useState(false);
  const [timerStartedAt, setTimerStartedAt] = useState<Date | null>(null);
  const [timerBusy, setTimerBusy] = useState(false);
  const [timerMessage, setTimerMessage] = useState<string | null>(null);
  const [timerError, setTimerError] = useState<string | null>(null);

  const todayKey = dateKey(new Date());

  useEffect(() => {
    if (!timerRunning) return;
    const id = window.setInterval(() => {
      setTimerSeconds((value) => value + 1);
    }, 1000);
    return () => window.clearInterval(id);
  }, [timerRunning]);

  useEffect(() => {
    if (activeTypes.length === 0) {
      setEvents([]);
      setCalendarStatus("ready");
      return;
    }
    let cancelled = false;
    const date = startOfDay(selectedDate);
    let rangeStart: Date;
    let rangeEnd: Date;
    if (view === "month") {
      const dates = monthGridDates(date);
      rangeStart = dates[0];
      rangeEnd = endOfDay(dates[dates.length - 1]);
    } else if (view === "week") {
      const dates = weekDates(date);
      rangeStart = dates[0];
      rangeEnd = endOfDay(dates[6]);
    } else {
      rangeStart = date;
      rangeEnd = endOfDay(date);
    }
    setCalendarStatus("loading");
    service
      .getCalendar({
        from: rangeStart.toISOString(),
        to: rangeEnd.toISOString(),
        types: activeTypes,
        courseId: courseFilter || undefined,
      })
      .then((response) => {
        if (cancelled) return;
        setEvents(Array.isArray(response.items) ? response.items : []);
        setCalendarStatus("ready");
      })
      .catch(() => {
        if (cancelled) return;
        setCalendarStatus("error");
      });
    return () => {
      cancelled = true;
    };
  }, [
    activeTypes,
    calendarRefreshKey,
    courseFilter,
    selectedDate,
    service,
    view,
  ]);

  const loadTasks = useCallback(async () => {
    setTasksStatus("loading");
    try {
      const response = await service.listTasks();
      setTasks(Array.isArray(response.items) ? response.items : []);
      setTasksStatus("ready");
    } catch {
      setTasksStatus("error");
    }
  }, [service]);

  const loadSessions = useCallback(async () => {
    setSessionsStatus("loading");
    try {
      const response = await service.listStudySessions();
      setSessions(Array.isArray(response.items) ? response.items : []);
      setSessionsStatus("ready");
    } catch {
      setSessionsStatus("error");
    }
  }, [service]);

  useEffect(() => {
    void loadTasks();
    void loadSessions();
  }, [loadSessions, loadTasks]);

  const grouped = useMemo(() => groupEventsByDay(events), [events]);
  const monthDates = useMemo(
    () => monthGridDates(selectedDate),
    [selectedDate],
  );
  const currentWeek = useMemo(() => weekDates(selectedDate), [selectedDate]);

  function shiftPeriod(direction: -1 | 1) {
    if (view === "month") {
      setSelectedDate(addMonths(selectedDate, direction));
    } else if (view === "week") {
      setSelectedDate(addDays(selectedDate, direction * 7));
    } else {
      setSelectedDate(addDays(selectedDate, direction));
    }
  }

  function toggleType(type: CalendarEventType) {
    setActiveTypes((current) =>
      current.includes(type)
        ? current.filter((item) => item !== type)
        : [...current, type],
    );
  }

  const periodLabel =
    view === "month"
      ? formatMonthYear(selectedDate, locale)
      : view === "week"
        ? `${formatLongDate(currentWeek[0], locale)} – ${formatLongDate(
            currentWeek[6],
            locale,
          )}`
        : formatLongDate(selectedDate, locale);

  function resetTaskForm() {
    setTaskEditingId(null);
    setTaskTitle("");
    setTaskNotes("");
    setTaskCourseId("");
    setTaskDue("");
    setTaskPriority("normal");
    setTaskEstimate("");
  }

  function editTask(task: TaskDto) {
    setTaskEditingId(task.id);
    setTaskTitle(task.title);
    setTaskNotes(task.notes ?? "");
    setTaskCourseId(task.courseId ?? "");
    setTaskDue(toLocalDateTimeInput(task.dueAt));
    setTaskPriority(task.priority);
    setTaskEstimate(
      task.estimatedMinutes === null ? "" : String(task.estimatedMinutes),
    );
    setTaskError(null);
    setTaskMessage(null);
  }

  async function submitTask(event: React.FormEvent) {
    event.preventDefault();
    if (!taskTitle.trim()) {
      setTaskError(s.saveError);
      return;
    }
    const parsedEstimate = taskEstimate.trim() ? Number(taskEstimate) : null;
    if (
      parsedEstimate !== null &&
      (!Number.isInteger(parsedEstimate) ||
        parsedEstimate < 1 ||
        parsedEstimate > 1440)
    ) {
      setTaskError(s.saveError);
      return;
    }
    const dueAt = taskDue ? fromLocalDateTimeInput(taskDue) : null;
    const body = {
      title: taskTitle.trim(),
      notes: taskNotes.trim() || null,
      courseId: taskCourseId || null,
      dueAt,
      priority: taskPriority,
      estimatedMinutes: parsedEstimate,
    };
    setTaskBusy(true);
    setTaskError(null);
    setTaskMessage(null);
    try {
      if (taskEditingId) {
        await service.updateTask(taskEditingId, body);
      } else {
        await service.createTask(body);
      }
      setTaskMessage(s.planner.taskSaved);
      resetTaskForm();
      await loadTasks();
      setCalendarRefreshKey((value) => value + 1);
      await onRefresh();
    } catch {
      setTaskError(s.saveError);
    } finally {
      setTaskBusy(false);
    }
  }

  async function updateTaskStatus(task: TaskDto, status: TaskDto["status"]) {
    setTaskError(null);
    setTaskMessage(null);
    try {
      await service.updateTask(task.id, { status });
      await loadTasks();
      setCalendarRefreshKey((value) => value + 1);
      await onRefresh();
    } catch {
      setTaskError(s.saveError);
    }
  }

  async function removeTask(taskId: string) {
    setTaskError(null);
    setTaskMessage(null);
    try {
      await service.deleteTask(taskId);
      if (taskEditingId === taskId) resetTaskForm();
      setTaskMessage(s.planner.taskDeleted);
      await loadTasks();
      setCalendarRefreshKey((value) => value + 1);
      await onRefresh();
    } catch {
      setTaskError(s.deleteError);
    }
  }

  function resetSessionForm() {
    setSessionEditingId(null);
    setSessionTitle("");
    setSessionCourseId("");
    setSessionTaskId("");
    setSessionStart(toLocalDateTimeInput(new Date().toISOString()));
    setSessionMinutes("30");
  }

  function editSession(session: StudySessionDto) {
    setSessionEditingId(session.id);
    setSessionTitle(session.title);
    setSessionCourseId(session.courseId ?? "");
    setSessionTaskId(session.taskId ?? "");
    setSessionStart(toLocalDateTimeInput(session.startsAt));
    setSessionMinutes(String(session.plannedMinutes));
    setSessionError(null);
    setSessionMessage(null);
  }

  async function submitSession(event: React.FormEvent) {
    event.preventDefault();
    const minutes = Number(sessionMinutes);
    const startsAt = fromLocalDateTimeInput(sessionStart);
    if (
      !sessionTitle.trim() ||
      !startsAt ||
      !Number.isInteger(minutes) ||
      minutes < 1 ||
      minutes > 1440
    ) {
      setSessionError(s.saveError);
      return;
    }
    const body = {
      title: sessionTitle.trim(),
      courseId: sessionCourseId || null,
      taskId: sessionTaskId || null,
      startsAt,
      plannedMinutes: minutes,
    };
    setSessionBusy(true);
    setSessionError(null);
    setSessionMessage(null);
    try {
      if (sessionEditingId) {
        await service.updateStudySession(sessionEditingId, body);
      } else {
        await service.createStudySession(body);
      }
      setSessionMessage(s.planner.sessionSaved);
      resetSessionForm();
      await loadSessions();
      setCalendarRefreshKey((value) => value + 1);
      await onRefresh();
    } catch {
      setSessionError(s.saveError);
    } finally {
      setSessionBusy(false);
    }
  }

  async function updateSessionStatus(
    session: StudySessionDto,
    status: StudySessionDto["status"],
  ) {
    setSessionError(null);
    setSessionMessage(null);
    try {
      await service.updateStudySession(session.id, {
        status,
        ...(status === "completed"
          ? { actualMinutes: session.plannedMinutes }
          : {}),
      });
      await loadSessions();
      setCalendarRefreshKey((value) => value + 1);
      await onRefresh();
    } catch {
      setSessionError(s.saveError);
    }
  }

  async function removeSession(sessionId: string) {
    setSessionError(null);
    setSessionMessage(null);
    try {
      await service.deleteStudySession(sessionId);
      if (sessionEditingId === sessionId) resetSessionForm();
      setSessionMessage(s.planner.sessionDeleted);
      await loadSessions();
      setCalendarRefreshKey((value) => value + 1);
      await onRefresh();
    } catch {
      setSessionError(s.deleteError);
    }
  }

  function startTimer() {
    if (!timerStartedAt) {
      setTimerStartedAt(new Date());
      setTimerSeconds(0);
    }
    setTimerRunning(true);
    setTimerMessage(null);
    setTimerError(null);
  }

  function resetTimer() {
    setTimerRunning(false);
    setTimerStartedAt(null);
    setTimerSeconds(0);
  }

  async function logTimer() {
    if (!timerStartedAt || timerSeconds < 1) return;
    const elapsedMinutes = Math.max(1, Math.round(timerSeconds / 60));
    setTimerBusy(true);
    setTimerError(null);
    setTimerMessage(null);
    try {
      const created = await service.createStudySession({
        title: timerTitle.trim() || s.planner.timerDefaultTitle,
        courseId: timerCourseId || null,
        startsAt: timerStartedAt.toISOString(),
        endsAt: new Date().toISOString(),
        plannedMinutes: elapsedMinutes,
      });
      await service.updateStudySession(created.id, {
        status: "completed",
        actualMinutes: elapsedMinutes,
      });
      resetTimer();
      setTimerMessage(s.planner.timerLogged);
      await loadSessions();
      setCalendarRefreshKey((value) => value + 1);
      await onRefresh();
    } catch {
      setTimerError(s.planner.timerLogError);
    } finally {
      setTimerBusy(false);
    }
  }

  const visibleTasks = tasks.filter((task) => {
    if (taskFilter === "all") return true;
    if (taskFilter === "done") return task.status === "done";
    return task.status !== "done";
  });

  function renderEventButton(event: CalendarEventDto, compact = false) {
    return (
      <button
        key={event.id}
        type="button"
        className={compact ? styles.eventChip : styles.eventCardButton}
        data-type={event.type}
        onClick={() => setSelectedEvent(event)}
      >
        <span>{event.title}</span>
        <small>{formatTime(event.startsAt, locale)}</small>
      </button>
    );
  }

  return (
    <div className={styles.tabStack}>
      <section
        className={styles.panel}
        aria-labelledby="planner-calendar-heading"
      >
        <div className={styles.panelHead}>
          <h2 id="planner-calendar-heading">{s.planner.calendarHeading}</h2>
          <div className={styles.segmented} role="group" aria-label={s.view}>
            {(["month", "week", "day"] as const).map((mode) => (
              <button
                key={mode}
                type="button"
                className={styles.segmentBtn}
                aria-pressed={view === mode}
                onClick={() => setView(mode)}
              >
                {s.planner.views[mode]}
              </button>
            ))}
          </div>
        </div>

        <div className={styles.calendarToolbar}>
          <div className={styles.navGroup}>
            <button
              type="button"
              className={styles.secondaryBtn}
              onClick={() => shiftPeriod(-1)}
              aria-label={s.planner.previous}
            >
              ‹
            </button>
            <button
              type="button"
              className={styles.secondaryBtn}
              onClick={() => setSelectedDate(startOfDay(new Date()))}
            >
              {s.planner.today}
            </button>
            <button
              type="button"
              className={styles.secondaryBtn}
              onClick={() => shiftPeriod(1)}
              aria-label={s.planner.next}
            >
              ›
            </button>
          </div>
          <strong className={styles.periodLabel}>{periodLabel}</strong>
          <label className={styles.compactField}>
            <span>{s.planner.courseFilterLabel}</span>
            <select
              className="themed-select"
              value={courseFilter}
              onChange={(event) => setCourseFilter(event.target.value)}
            >
              <option value="">{s.planner.allCourses}</option>
              {overview.courses.map((course) => (
                <option key={course.id} value={course.id}>
                  {course.name}
                </option>
              ))}
            </select>
          </label>
        </div>

        <div
          className={styles.typeFilters}
          role="group"
          aria-label={s.planner.typeFilterLabel}
        >
          {TYPE_FILTERS.map((type) => (
            <button
              key={type}
              type="button"
              className={styles.typeFilterBtn}
              data-type={type}
              aria-pressed={activeTypes.includes(type)}
              onClick={() => toggleType(type)}
            >
              {s.types[type]}
            </button>
          ))}
        </div>

        <div className={styles.calendarLayout}>
          <div className={styles.calendarMain}>
            {calendarStatus === "loading" ? (
              <p className={styles.stateText} role="status">
                {s.planner.calendarHeading} — {s.loadingEvents}
              </p>
            ) : calendarStatus === "error" ? (
              <div className={styles.inlineError} role="alert">
                <span>{s.eventsError}</span>
                <button
                  type="button"
                  className={styles.secondaryBtn}
                  onClick={() => setCalendarRefreshKey((value) => value + 1)}
                >
                  {s.retry}
                </button>
              </div>
            ) : view === "month" ? (
              <div className={styles.monthCalendar}>
                <div className={styles.weekdayRow} role="row">
                  {weekDates(selectedDate).map((day) => (
                    <span key={day.toISOString()} role="columnheader">
                      {formatWeekday(day, locale)}
                    </span>
                  ))}
                </div>
                <div className={styles.monthGrid} role="grid">
                  {monthDates.map((day) => {
                    const key = dateKey(day);
                    const dayEvents = grouped.get(key) ?? [];
                    const outside = day.getMonth() !== selectedDate.getMonth();
                    return (
                      <div
                        key={key}
                        role="gridcell"
                        className={styles.dayCell}
                        data-outside={outside}
                        data-today={key === todayKey}
                      >
                        <button
                          type="button"
                          className={styles.dayNumber}
                          onClick={() => {
                            setSelectedDate(day);
                            setView("day");
                          }}
                          aria-label={formatLongDate(day, locale)}
                        >
                          {day.getDate()}
                        </button>
                        <div className={styles.dayEvents}>
                          {dayEvents
                            .slice(0, 3)
                            .map((event) => renderEventButton(event, true))}
                          {dayEvents.length > 3 ? (
                            <button
                              type="button"
                              className={styles.moreEvents}
                              onClick={() => {
                                setSelectedDate(day);
                                setView("day");
                              }}
                            >
                              {s.planner.moreEvents(dayEvents.length - 3)}
                            </button>
                          ) : null}
                        </div>
                      </div>
                    );
                  })}
                </div>
              </div>
            ) : view === "week" ? (
              <div className={styles.weekGrid}>
                {currentWeek.map((day) => {
                  const key = dateKey(day);
                  const dayEvents = grouped.get(key) ?? [];
                  return (
                    <div
                      key={key}
                      className={styles.weekColumn}
                      data-today={key === todayKey}
                    >
                      <button
                        type="button"
                        className={styles.weekDayHead}
                        onClick={() => {
                          setSelectedDate(day);
                          setView("day");
                        }}
                      >
                        <span>{formatWeekday(day, locale)}</span>
                        <strong>{day.getDate()}</strong>
                      </button>
                      <div className={styles.weekDayEvents}>
                        {dayEvents.length === 0 ? (
                          <span className={styles.emptyTiny}>—</span>
                        ) : (
                          dayEvents.map((event) =>
                            renderEventButton(event, true),
                          )
                        )}
                      </div>
                    </div>
                  );
                })}
              </div>
            ) : (
              <div className={styles.dayView}>
                <h3>{formatLongDate(selectedDate, locale)}</h3>
                {(grouped.get(dateKey(selectedDate)) ?? []).length === 0 ? (
                  <p className={styles.emptyText}>{s.noEvents}</p>
                ) : (
                  <div className={styles.dayEventList}>
                    {(grouped.get(dateKey(selectedDate)) ?? []).map((event) =>
                      renderEventButton(event),
                    )}
                  </div>
                )}
              </div>
            )}
          </div>

          <aside
            className={styles.detailCard}
            aria-labelledby="event-details-heading"
          >
            <h3 id="event-details-heading">{s.planner.eventDetailsHeading}</h3>
            {selectedEvent ? (
              <div className={styles.detailBody}>
                <div className={styles.detailTop}>
                  <TypeBadge type={selectedEvent.type} s={s} />
                  <button
                    type="button"
                    className={styles.closeBtn}
                    onClick={() => setSelectedEvent(null)}
                    aria-label={s.close}
                  >
                    ×
                  </button>
                </div>
                <strong className={styles.detailTitle}>
                  {selectedEvent.title}
                </strong>
                <dl className={styles.detailList}>
                  <div>
                    <dt>{s.planner.timeLabel}</dt>
                    <dd>
                      {formatDateTime(selectedEvent.startsAt, locale)}
                      {selectedEvent.endsAt
                        ? ` – ${formatTime(selectedEvent.endsAt, locale)}`
                        : ""}
                    </dd>
                  </div>
                  {selectedEvent.courseName ? (
                    <div>
                      <dt>{s.planner.courseLabel}</dt>
                      <dd>
                        {selectedEvent.courseName}
                        {selectedEvent.courseCode
                          ? ` (${selectedEvent.courseCode})`
                          : ""}
                      </dd>
                    </div>
                  ) : null}
                  {selectedEvent.location ? (
                    <div>
                      <dt>{s.planner.locationLabel}</dt>
                      <dd>{selectedEvent.location}</dd>
                    </div>
                  ) : null}
                  <div>
                    <dt>{s.planner.statusLabel}</dt>
                    <dd>{formatEventStatus(selectedEvent.status, s)}</dd>
                  </div>
                </dl>
                {selectedEvent.href ? (
                  <DashboardLink
                    href={selectedEvent.href}
                    className={styles.primaryBtn}
                  >
                    {s.planner.openLink}
                  </DashboardLink>
                ) : null}
              </div>
            ) : (
              <p className={styles.emptyText}>{s.planner.selectEvent}</p>
            )}
          </aside>
        </div>
      </section>

      <div className={styles.twoColumn}>
        <section
          className={styles.panel}
          aria-labelledby="planner-tasks-heading"
        >
          <div className={styles.panelHead}>
            <h2 id="planner-tasks-heading">{s.planner.tasksHeading}</h2>
            <label className={styles.compactField}>
              <span>{s.planner.taskStatusFilter}</span>
              <select
                className="themed-select"
                value={taskFilter}
                onChange={(event) =>
                  setTaskFilter(event.target.value as "all" | "open" | "done")
                }
              >
                <option value="open">{s.planner.openTasks}</option>
                <option value="done">{s.planner.doneTasks}</option>
                <option value="all">{s.planner.allTasks}</option>
              </select>
            </label>
          </div>

          <form className={styles.entityForm} onSubmit={submitTask}>
            <h3>{taskEditingId ? s.planner.editTask : s.planner.newTask}</h3>
            <div className={styles.formGrid}>
              <label className={styles.field}>
                <span>{s.planner.taskTitle}</span>
                <input
                  value={taskTitle}
                  onChange={(event) => setTaskTitle(event.target.value)}
                  aria-label={s.planner.taskTitle}
                />
              </label>
              <label className={styles.field}>
                <span>{s.planner.taskCourse}</span>
                <select
                  className="themed-select"
                  value={taskCourseId}
                  onChange={(event) => setTaskCourseId(event.target.value)}
                >
                  <option value="">{s.planner.noCourse}</option>
                  {overview.courses.map((course) => (
                    <option key={course.id} value={course.id}>
                      {course.name}
                    </option>
                  ))}
                </select>
              </label>
              <label className={styles.field}>
                <span>{s.planner.taskDue}</span>
                <input
                  type="datetime-local"
                  value={taskDue}
                  onChange={(event) => setTaskDue(event.target.value)}
                />
              </label>
              <label className={styles.field}>
                <span>{s.planner.taskPriority}</span>
                <select
                  className="themed-select"
                  value={taskPriority}
                  onChange={(event) =>
                    setTaskPriority(
                      event.target.value as "low" | "normal" | "high",
                    )
                  }
                >
                  <option value="low">{s.priorities.low}</option>
                  <option value="normal">{s.priorities.normal}</option>
                  <option value="high">{s.priorities.high}</option>
                </select>
              </label>
              <label className={styles.field}>
                <span>{s.planner.taskEstimate}</span>
                <input
                  type="number"
                  min={1}
                  max={1440}
                  value={taskEstimate}
                  onChange={(event) => setTaskEstimate(event.target.value)}
                />
              </label>
              <label className={`${styles.field} ${styles.wideField}`}>
                <span>{s.planner.taskNotes}</span>
                <textarea
                  rows={2}
                  value={taskNotes}
                  onChange={(event) => setTaskNotes(event.target.value)}
                />
              </label>
            </div>
            <div className={styles.formActions}>
              <button
                type="submit"
                className={styles.primaryBtn}
                disabled={taskBusy}
              >
                {taskEditingId ? s.edit : s.planner.newTask}
              </button>
              {taskEditingId ? (
                <button
                  type="button"
                  className={styles.secondaryBtn}
                  onClick={resetTaskForm}
                >
                  {s.cancel}
                </button>
              ) : null}
            </div>
            {taskMessage ? (
              <p className={styles.successText} role="status">
                {taskMessage}
              </p>
            ) : null}
            {taskError ? (
              <p className={styles.errorText} role="alert">
                {taskError}
              </p>
            ) : null}
          </form>

          {tasksStatus === "loading" ? (
            <p role="status" className={styles.stateText}>
              {s.planner.tasksHeading}…
            </p>
          ) : tasksStatus === "error" ? (
            <div className={styles.inlineError} role="alert">
              <span>{s.planner.tasksLoadError}</span>
              <button
                type="button"
                className={styles.secondaryBtn}
                onClick={() => void loadTasks()}
              >
                {s.retry}
              </button>
            </div>
          ) : visibleTasks.length === 0 ? (
            <p className={styles.emptyText}>{s.planner.tasksEmpty}</p>
          ) : (
            <ul className={styles.entityList}>
              {visibleTasks.map((task) => (
                <li key={task.id} className={styles.entityItem}>
                  <div className={styles.entityInfo}>
                    <div className={styles.entityTags}>
                      <span
                        className={styles.statusBadge}
                        data-status={task.status}
                      >
                        {s.taskStatuses[task.status]}
                      </span>
                      <span
                        className={styles.priorityBadge}
                        data-priority={task.priority}
                      >
                        {s.priorities[task.priority]}
                      </span>
                      {task.courseName ? (
                        <span className={styles.eventMeta}>
                          {task.courseName}
                        </span>
                      ) : null}
                    </div>
                    <strong>{task.title}</strong>
                    {task.notes ? (
                      <p className={styles.itemNotes}>{task.notes}</p>
                    ) : null}
                    <span className={styles.mutedText}>
                      {task.dueAt
                        ? formatDateTime(task.dueAt, locale)
                        : s.overview.noDeadline}
                      {task.estimatedMinutes
                        ? ` · ${durationLabel(task.estimatedMinutes, locale)}`
                        : ""}
                    </span>
                  </div>
                  <div className={styles.itemActions}>
                    {task.status === "todo" ? (
                      <button
                        type="button"
                        className={styles.secondaryBtn}
                        onClick={() =>
                          void updateTaskStatus(task, "in_progress")
                        }
                      >
                        {s.planner.markInProgress}
                      </button>
                    ) : null}
                    {task.status !== "done" ? (
                      <button
                        type="button"
                        className={styles.primaryBtn}
                        onClick={() => void updateTaskStatus(task, "done")}
                      >
                        {s.planner.markDone}
                      </button>
                    ) : (
                      <button
                        type="button"
                        className={styles.secondaryBtn}
                        onClick={() => void updateTaskStatus(task, "todo")}
                      >
                        {s.planner.reopen}
                      </button>
                    )}
                    <button
                      type="button"
                      className={styles.secondaryBtn}
                      onClick={() => editTask(task)}
                    >
                      {s.edit}
                    </button>
                    <button
                      type="button"
                      className={styles.dangerBtn}
                      onClick={() => void removeTask(task.id)}
                    >
                      {s.delete}
                    </button>
                  </div>
                </li>
              ))}
            </ul>
          )}
        </section>

        <section
          className={styles.panel}
          aria-labelledby="planner-sessions-heading"
        >
          <div className={styles.panelHead}>
            <h2 id="planner-sessions-heading">{s.planner.sessionsHeading}</h2>
            <span className={styles.mutedText}>
              {durationLabel(overview.study.weekMinutes, locale)} /{" "}
              {durationLabel(overview.study.weeklyGoalMinutes, locale)}
            </span>
          </div>

          <div className={styles.timerCard}>
            <h3>{s.planner.timerHeading}</h3>
            <div className={styles.timerControls}>
              <label className={styles.field}>
                <span>{s.planner.timerTitle}</span>
                <input
                  value={timerTitle}
                  onChange={(event) => setTimerTitle(event.target.value)}
                />
              </label>
              <label className={styles.field}>
                <span>{s.planner.sessionCourse}</span>
                <select
                  className="themed-select"
                  value={timerCourseId}
                  onChange={(event) => setTimerCourseId(event.target.value)}
                >
                  <option value="">{s.planner.noCourse}</option>
                  {overview.courses.map((course) => (
                    <option key={course.id} value={course.id}>
                      {course.name}
                    </option>
                  ))}
                </select>
              </label>
            </div>
            <div className={styles.timerDisplay} aria-live="polite">
              <strong>{formatTimer(timerSeconds)}</strong>
              <div className={styles.itemActions}>
                {!timerRunning ? (
                  <button
                    type="button"
                    className={styles.primaryBtn}
                    onClick={startTimer}
                  >
                    {s.planner.timerStart}
                  </button>
                ) : (
                  <button
                    type="button"
                    className={styles.secondaryBtn}
                    onClick={() => setTimerRunning(false)}
                  >
                    {s.planner.timerPause}
                  </button>
                )}
                <button
                  type="button"
                  className={styles.secondaryBtn}
                  onClick={resetTimer}
                >
                  {s.planner.timerReset}
                </button>
                <button
                  type="button"
                  className={styles.primaryBtn}
                  disabled={timerBusy || !timerStartedAt || timerSeconds < 1}
                  onClick={() => void logTimer()}
                >
                  {s.planner.timerLog}
                </button>
              </div>
            </div>
            {timerMessage ? (
              <p className={styles.successText} role="status">
                {timerMessage}
              </p>
            ) : null}
            {timerError ? (
              <p className={styles.errorText} role="alert">
                {timerError}
              </p>
            ) : null}
          </div>

          <form className={styles.entityForm} onSubmit={submitSession}>
            <h3>
              {sessionEditingId ? s.planner.editSession : s.planner.newSession}
            </h3>
            <div className={styles.formGrid}>
              <label className={styles.field}>
                <span>{s.planner.sessionTitle}</span>
                <input
                  value={sessionTitle}
                  onChange={(event) => setSessionTitle(event.target.value)}
                />
              </label>
              <label className={styles.field}>
                <span>{s.planner.sessionCourse}</span>
                <select
                  className="themed-select"
                  value={sessionCourseId}
                  onChange={(event) => setSessionCourseId(event.target.value)}
                >
                  <option value="">{s.planner.noCourse}</option>
                  {overview.courses.map((course) => (
                    <option key={course.id} value={course.id}>
                      {course.name}
                    </option>
                  ))}
                </select>
              </label>
              <label className={styles.field}>
                <span>{s.planner.sessionTask}</span>
                <select
                  className="themed-select"
                  value={sessionTaskId}
                  onChange={(event) => setSessionTaskId(event.target.value)}
                >
                  <option value="">{s.planner.noLinkedTask}</option>
                  {tasks.map((task) => (
                    <option key={task.id} value={task.id}>
                      {task.title}
                    </option>
                  ))}
                </select>
              </label>
              <label className={styles.field}>
                <span>{s.planner.sessionStart}</span>
                <input
                  type="datetime-local"
                  value={sessionStart}
                  onChange={(event) => setSessionStart(event.target.value)}
                />
              </label>
              <label className={styles.field}>
                <span>{s.planner.sessionMinutes}</span>
                <input
                  type="number"
                  min={1}
                  max={1440}
                  value={sessionMinutes}
                  onChange={(event) => setSessionMinutes(event.target.value)}
                />
              </label>
            </div>
            <div className={styles.formActions}>
              <button
                type="submit"
                className={styles.primaryBtn}
                disabled={sessionBusy}
              >
                {sessionEditingId ? s.edit : s.planner.newSession}
              </button>
              {sessionEditingId ? (
                <button
                  type="button"
                  className={styles.secondaryBtn}
                  onClick={resetSessionForm}
                >
                  {s.cancel}
                </button>
              ) : null}
            </div>
            {sessionMessage ? (
              <p className={styles.successText} role="status">
                {sessionMessage}
              </p>
            ) : null}
            {sessionError ? (
              <p className={styles.errorText} role="alert">
                {sessionError}
              </p>
            ) : null}
          </form>

          {sessionsStatus === "loading" ? (
            <p role="status" className={styles.stateText}>
              {s.planner.sessionsHeading}…
            </p>
          ) : sessionsStatus === "error" ? (
            <div className={styles.inlineError} role="alert">
              <span>{s.planner.sessionsLoadError}</span>
              <button
                type="button"
                className={styles.secondaryBtn}
                onClick={() => void loadSessions()}
              >
                {s.retry}
              </button>
            </div>
          ) : sessions.length === 0 ? (
            <p className={styles.emptyText}>{s.planner.sessionsEmpty}</p>
          ) : (
            <ul className={styles.entityList}>
              {sessions.map((session) => (
                <li key={session.id} className={styles.entityItem}>
                  <div className={styles.entityInfo}>
                    <div className={styles.entityTags}>
                      <span
                        className={styles.statusBadge}
                        data-status={session.status}
                      >
                        {s.sessionStatuses[session.status]}
                      </span>
                      {session.courseName ? (
                        <span className={styles.eventMeta}>
                          {session.courseName}
                        </span>
                      ) : null}
                    </div>
                    <strong>{session.title}</strong>
                    <span className={styles.mutedText}>
                      {formatDateTime(session.startsAt, locale)} ·{" "}
                      {durationLabel(
                        session.actualMinutes ?? session.plannedMinutes,
                        locale,
                      )}
                    </span>
                  </div>
                  <div className={styles.itemActions}>
                    {session.status === "planned" ? (
                      <>
                        <button
                          type="button"
                          className={styles.primaryBtn}
                          onClick={() =>
                            void updateSessionStatus(session, "completed")
                          }
                        >
                          {s.planner.sessionComplete}
                        </button>
                        <button
                          type="button"
                          className={styles.secondaryBtn}
                          onClick={() =>
                            void updateSessionStatus(session, "cancelled")
                          }
                        >
                          {s.planner.sessionCancel}
                        </button>
                      </>
                    ) : (
                      <button
                        type="button"
                        className={styles.secondaryBtn}
                        onClick={() =>
                          void updateSessionStatus(session, "planned")
                        }
                      >
                        {s.planner.sessionReopen}
                      </button>
                    )}
                    <button
                      type="button"
                      className={styles.secondaryBtn}
                      onClick={() => editSession(session)}
                    >
                      {s.edit}
                    </button>
                    <button
                      type="button"
                      className={styles.dangerBtn}
                      onClick={() => void removeSession(session.id)}
                    >
                      {s.delete}
                    </button>
                  </div>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>
    </div>
  );
}
