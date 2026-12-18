import { useCallback, useEffect, useState } from "react";
import type { SupportedLocale } from "../../config/env.config";
import type {
  AssignmentItemDto,
  CourseEventDto,
  CourseHealthDto,
  LectureScheduleDto,
} from "../../models/interfaces/dashboard.dto";
import type { DashboardApiService } from "../../services/DashboardApiService";
import type { ClassesApiService } from "../../services/ClassesApiService";
import {
  dateKey,
  formatDateTime,
  formatLongDate,
  formatTime,
  fromLocalDateTimeInput,
  parseDateKey,
  toLocalDateTimeInput,
} from "./dashboardFormat";
import type { DashboardStrings } from "./dashboard.strings";
import { EnrollmentRequestsPanel } from "./EnrollmentRequestsPanel";
import { ClassMembersPanel } from "./ClassMembersPanel";
import styles from "./DashboardPage.module.css";

interface Props {
  readonly service: DashboardApiService;
  readonly classesService: ClassesApiService;
  readonly courses: ReadonlyArray<CourseHealthDto>;
  readonly locale: SupportedLocale;
  readonly s: DashboardStrings;
  readonly onRefresh: () => Promise<void> | void;
}

type LoadState = "loading" | "ready" | "error";

function dateInputValue(value: string | null | undefined): string {
  return value ? dateKey(parseDateKey(value)) : "";
}

function defaultStartInput(): string {
  return toLocalDateTimeInput(
    new Date(Date.now() + 60 * 60 * 1000).toISOString(),
  );
}

export function ManageTab({
  service,
  classesService,
  courses,
  locale,
  s,
  onRefresh,
}: Props) {
  const [courseId, setCourseId] = useState(courses[0]?.id ?? "");
  const [schedules, setSchedules] = useState<ReadonlyArray<LectureScheduleDto>>(
    [],
  );
  const [courseEvents, setCourseEvents] = useState<
    ReadonlyArray<CourseEventDto>
  >([]);
  const [assignments, setAssignments] = useState<
    ReadonlyArray<AssignmentItemDto>
  >([]);
  const [status, setStatus] = useState<LoadState>("loading");
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const [scheduleEditId, setScheduleEditId] = useState<string | null>(null);
  const [scheduleTitle, setScheduleTitle] = useState("");
  const [scheduleLocation, setScheduleLocation] = useState("");
  const [scheduleDay, setScheduleDay] = useState("1");
  const [scheduleStart, setScheduleStart] = useState("09:00");
  const [scheduleEnd, setScheduleEnd] = useState("10:00");
  const [scheduleTimezone, setScheduleTimezone] = useState("Africa/Cairo");
  const [scheduleFrom, setScheduleFrom] = useState(() => dateKey(new Date()));
  const [scheduleUntil, setScheduleUntil] = useState("");

  const [eventEditId, setEventEditId] = useState<string | null>(null);
  const [eventKind, setEventKind] = useState<"exam" | "other">("exam");
  const [eventTitle, setEventTitle] = useState("");
  const [eventDescription, setEventDescription] = useState("");
  const [eventLocation, setEventLocation] = useState("");
  const [eventStarts, setEventStarts] = useState(defaultStartInput);
  const [eventEnds, setEventEnds] = useState("");

  const [assignmentEditId, setAssignmentEditId] = useState<string | null>(null);
  const [assignmentKind, setAssignmentKind] = useState<"sheet" | "lab">(
    "sheet",
  );
  const [assignmentTitle, setAssignmentTitle] = useState("");
  const [assignmentUrl, setAssignmentUrl] = useState("");
  const [assignmentDue, setAssignmentDue] = useState("");
  const [assignmentReleased, setAssignmentReleased] = useState(true);

  const loadData = useCallback(async () => {
    if (!courseId) {
      setSchedules([]);
      setCourseEvents([]);
      setAssignments([]);
      setStatus("ready");
      return;
    }
    setStatus("loading");
    setError(null);
    try {
      const [scheduleRes, eventRes, assignmentRes] = await Promise.all([
        service.listLectureSchedules(courseId),
        service.listCourseEvents(courseId),
        service.listAssignments(courseId),
      ]);
      setSchedules(scheduleRes.items ?? []);
      setCourseEvents(eventRes.items ?? []);
      setAssignments(assignmentRes.items ?? []);
      setStatus("ready");
    } catch {
      setStatus("error");
    }
  }, [courseId, service]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  function resetScheduleForm() {
    setScheduleEditId(null);
    setScheduleTitle("");
    setScheduleLocation("");
    setScheduleDay("1");
    setScheduleStart("09:00");
    setScheduleEnd("10:00");
    setScheduleTimezone("Africa/Cairo");
    setScheduleFrom(dateKey(new Date()));
    setScheduleUntil("");
  }

  function editSchedule(item: LectureScheduleDto) {
    setScheduleEditId(item.id);
    setScheduleTitle(item.title);
    setScheduleLocation(item.location ?? "");
    setScheduleDay(String(item.dayOfWeek));
    setScheduleStart(item.startTime.slice(0, 5));
    setScheduleEnd(item.endTime.slice(0, 5));
    setScheduleTimezone(item.timezone);
    setScheduleFrom(dateInputValue(item.validFrom));
    setScheduleUntil(dateInputValue(item.validUntil));
    setError(null);
    setMessage(null);
  }

  async function submitSchedule(event: React.FormEvent) {
    event.preventDefault();
    if (!scheduleTitle.trim() || !scheduleStart || !scheduleEnd) {
      setError(s.saveError);
      return;
    }
    const body = {
      title: scheduleTitle.trim(),
      location: scheduleLocation.trim() || null,
      dayOfWeek: Number(scheduleDay),
      startTime: scheduleStart,
      endTime: scheduleEnd,
      timezone: scheduleTimezone.trim() || "Africa/Cairo",
      validFrom: scheduleFrom || undefined,
      validUntil: scheduleUntil || null,
    };
    setError(null);
    setMessage(null);
    try {
      if (scheduleEditId) {
        await service.updateLectureSchedule(courseId, scheduleEditId, body);
      } else {
        await service.createLectureSchedule(courseId, body);
      }
      setMessage(s.manage.saved);
      resetScheduleForm();
      await loadData();
      await onRefresh();
    } catch {
      setError(s.saveError);
    }
  }

  async function removeSchedule(scheduleId: string) {
    setError(null);
    setMessage(null);
    try {
      await service.deleteLectureSchedule(courseId, scheduleId);
      if (scheduleEditId === scheduleId) resetScheduleForm();
      await loadData();
      await onRefresh();
    } catch {
      setError(s.deleteError);
    }
  }

  function resetEventForm() {
    setEventEditId(null);
    setEventKind("exam");
    setEventTitle("");
    setEventDescription("");
    setEventLocation("");
    setEventStarts(defaultStartInput());
    setEventEnds("");
  }

  function editEvent(item: CourseEventDto) {
    setEventEditId(item.id);
    setEventKind(item.kind);
    setEventTitle(item.title);
    setEventDescription(item.description ?? "");
    setEventLocation(item.location ?? "");
    setEventStarts(toLocalDateTimeInput(item.startsAt));
    setEventEnds(toLocalDateTimeInput(item.endsAt));
    setError(null);
    setMessage(null);
  }

  async function submitEvent(event: React.FormEvent) {
    event.preventDefault();
    const startsAt = fromLocalDateTimeInput(eventStarts);
    if (!eventTitle.trim() || !startsAt) {
      setError(s.saveError);
      return;
    }
    const body = {
      kind: eventKind,
      title: eventTitle.trim(),
      description: eventDescription.trim() || null,
      location: eventLocation.trim() || null,
      startsAt,
      endsAt: eventEnds ? fromLocalDateTimeInput(eventEnds) : null,
    };
    setError(null);
    setMessage(null);
    try {
      if (eventEditId) {
        await service.updateCourseEvent(courseId, eventEditId, body);
      } else {
        await service.createCourseEvent(courseId, body);
      }
      setMessage(s.manage.saved);
      resetEventForm();
      await loadData();
      await onRefresh();
    } catch {
      setError(s.saveError);
    }
  }

  async function removeEvent(eventId: string) {
    setError(null);
    setMessage(null);
    try {
      await service.deleteCourseEvent(courseId, eventId);
      if (eventEditId === eventId) resetEventForm();
      await loadData();
      await onRefresh();
    } catch {
      setError(s.deleteError);
    }
  }

  function resetAssignmentForm() {
    setAssignmentEditId(null);
    setAssignmentKind("sheet");
    setAssignmentTitle("");
    setAssignmentUrl("");
    setAssignmentDue("");
    setAssignmentReleased(true);
  }

  function editAssignment(item: AssignmentItemDto) {
    setAssignmentEditId(item.id);
    setAssignmentKind(item.kind);
    setAssignmentTitle(item.title);
    setAssignmentUrl(item.resourceUrl ?? "");
    setAssignmentDue(toLocalDateTimeInput(item.dueAt));
    setAssignmentReleased(item.released);
    setError(null);
    setMessage(null);
  }

  async function submitAssignment(event: React.FormEvent) {
    event.preventDefault();
    if (!assignmentTitle.trim()) {
      setError(s.saveError);
      return;
    }
    const body = {
      kind: assignmentKind,
      title: assignmentTitle.trim(),
      resourceUrl: assignmentUrl.trim() || null,
      dueAt: assignmentDue ? fromLocalDateTimeInput(assignmentDue) : null,
      released: assignmentReleased,
    };
    setError(null);
    setMessage(null);
    try {
      if (assignmentEditId) {
        await service.updateAssignment(courseId, assignmentEditId, body);
      } else {
        await service.createAssignment(courseId, body);
      }
      setMessage(s.manage.saved);
      resetAssignmentForm();
      await loadData();
      await onRefresh();
    } catch {
      setError(s.saveError);
    }
  }

  async function removeAssignment(resourceId: string) {
    setError(null);
    setMessage(null);
    try {
      await service.deleteAssignment(courseId, resourceId);
      if (assignmentEditId === resourceId) resetAssignmentForm();
      await loadData();
      await onRefresh();
    } catch {
      setError(s.deleteError);
    }
  }

  return (
    <div className={styles.tabStack}>
      <section className={styles.panel} aria-labelledby="manage-heading">
        <div className={styles.panelHead}>
          <div>
            <h2 id="manage-heading">{s.manage.heading}</h2>
            <p className={styles.bodyText}>{s.manage.subtitle}</p>
          </div>
          <label className={styles.compactField}>
            <span>{s.manage.courseLabel}</span>
            <select
              className="themed-select"
              value={courseId}
              onChange={(event) => setCourseId(event.target.value)}
            >
              {courses.map((course) => (
                <option key={course.id} value={course.id}>
                  {course.name}
                </option>
              ))}
            </select>
          </label>
        </div>
        {message ? (
          <p className={styles.successText} role="status">
            {message}
          </p>
        ) : null}
        {error ? (
          <p className={styles.errorText} role="alert">
            {error}
          </p>
        ) : null}
        {status === "loading" ? (
          <p role="status" className={styles.stateText}>
            {s.loading}
          </p>
        ) : status === "error" ? (
          <div className={styles.inlineError} role="alert">
            <span>{s.manage.loadError}</span>
            <button
              type="button"
              className={styles.secondaryBtn}
              onClick={() => void loadData()}
            >
              {s.retry}
            </button>
          </div>
        ) : null}
      </section>

      <EnrollmentRequestsPanel
        service={classesService}
        courseId={courseId}
        locale={locale}
        s={s}
      />

      <ClassMembersPanel
        service={classesService}
        courseId={courseId}
        s={s}
      />

      <section
        className={styles.panel}
        aria-labelledby="manage-schedules-heading"
      >
        <div className={styles.panelHead}>
          <h2 id="manage-schedules-heading">{s.manage.schedulesHeading}</h2>
        </div>
        <form className={styles.entityForm} onSubmit={submitSchedule}>
          <h3>
            {scheduleEditId ? s.manage.updateSchedule : s.manage.createSchedule}
          </h3>
          <div className={styles.formGrid}>
            <label className={styles.field}>
              <span>{s.manage.scheduleTitle}</span>
              <input
                value={scheduleTitle}
                onChange={(event) => setScheduleTitle(event.target.value)}
              />
            </label>
            <label className={styles.field}>
              <span>{s.manage.scheduleLocation}</span>
              <input
                value={scheduleLocation}
                onChange={(event) => setScheduleLocation(event.target.value)}
              />
            </label>
            <label className={styles.field}>
              <span>{s.manage.dayOfWeek}</span>
              <select
                className="themed-select"
                value={scheduleDay}
                onChange={(event) => setScheduleDay(event.target.value)}
              >
                {s.manage.days.map((day, index) => (
                  <option key={day} value={String(index + 1)}>
                    {day}
                  </option>
                ))}
              </select>
            </label>
            <label className={styles.field}>
              <span>{s.manage.startTime}</span>
              <input
                type="time"
                value={scheduleStart}
                onChange={(event) => setScheduleStart(event.target.value)}
              />
            </label>
            <label className={styles.field}>
              <span>{s.manage.endTime}</span>
              <input
                type="time"
                value={scheduleEnd}
                onChange={(event) => setScheduleEnd(event.target.value)}
              />
            </label>
            <label className={styles.field}>
              <span>{s.manage.timezone}</span>
              <input
                value={scheduleTimezone}
                onChange={(event) => setScheduleTimezone(event.target.value)}
              />
            </label>
            <label className={styles.field}>
              <span>{s.manage.validFrom}</span>
              <input
                type="date"
                value={scheduleFrom}
                onChange={(event) => setScheduleFrom(event.target.value)}
              />
            </label>
            <label className={styles.field}>
              <span>{s.manage.validUntil}</span>
              <input
                type="date"
                value={scheduleUntil}
                onChange={(event) => setScheduleUntil(event.target.value)}
              />
            </label>
          </div>
          <div className={styles.formActions}>
            <button type="submit" className={styles.primaryBtn}>
              {scheduleEditId
                ? s.manage.updateSchedule
                : s.manage.createSchedule}
            </button>
            {scheduleEditId ? (
              <button
                type="button"
                className={styles.secondaryBtn}
                onClick={resetScheduleForm}
              >
                {s.cancel}
              </button>
            ) : null}
          </div>
        </form>
        {schedules.length === 0 ? (
          <p className={styles.emptyText}>{s.manage.schedulesEmpty}</p>
        ) : (
          <ul className={styles.entityList}>
            {schedules.map((item) => (
              <li key={item.id} className={styles.entityItem}>
                <div className={styles.entityInfo}>
                  <strong>{item.title}</strong>
                  <span className={styles.mutedText}>
                    {s.manage.days[item.dayOfWeek - 1] ?? item.dayOfWeek} ·{" "}
                    {item.startTime.slice(0, 5)}–{item.endTime.slice(0, 5)} ·{" "}
                    {item.timezone}
                  </span>
                  <span className={styles.mutedText}>
                    {formatLongDate(parseDateKey(item.validFrom), locale)}
                    {item.validUntil
                      ? ` – ${formatLongDate(
                          parseDateKey(item.validUntil),
                          locale,
                        )}`
                      : ""}
                    {item.location ? ` · ${item.location}` : ""}
                  </span>
                </div>
                <div className={styles.itemActions}>
                  <button
                    type="button"
                    className={styles.secondaryBtn}
                    onClick={() => editSchedule(item)}
                  >
                    {s.edit}
                  </button>
                  <button
                    type="button"
                    className={styles.dangerBtn}
                    onClick={() => void removeSchedule(item.id)}
                  >
                    {s.delete}
                  </button>
                </div>
              </li>
            ))}
          </ul>
        )}
      </section>

      <section className={styles.panel} aria-labelledby="manage-events-heading">
        <div className={styles.panelHead}>
          <h2 id="manage-events-heading">{s.manage.eventsHeading}</h2>
        </div>
        <form className={styles.entityForm} onSubmit={submitEvent}>
          <h3>{eventEditId ? s.manage.updateEvent : s.manage.createEvent}</h3>
          <div className={styles.formGrid}>
            <label className={styles.field}>
              <span>{s.manage.eventKind}</span>
              <select
                className="themed-select"
                value={eventKind}
                onChange={(event) =>
                  setEventKind(event.target.value as "exam" | "other")
                }
              >
                <option value="exam">{s.manage.eventKinds.exam}</option>
                <option value="other">{s.manage.eventKinds.other}</option>
              </select>
            </label>
            <label className={styles.field}>
              <span>{s.manage.eventTitle}</span>
              <input
                value={eventTitle}
                onChange={(event) => setEventTitle(event.target.value)}
              />
            </label>
            <label className={styles.field}>
              <span>{s.manage.eventLocation}</span>
              <input
                value={eventLocation}
                onChange={(event) => setEventLocation(event.target.value)}
              />
            </label>
            <label className={styles.field}>
              <span>{s.manage.startsAt}</span>
              <input
                type="datetime-local"
                value={eventStarts}
                onChange={(event) => setEventStarts(event.target.value)}
              />
            </label>
            <label className={styles.field}>
              <span>{s.manage.endsAt}</span>
              <input
                type="datetime-local"
                value={eventEnds}
                onChange={(event) => setEventEnds(event.target.value)}
              />
            </label>
            <label className={`${styles.field} ${styles.wideField}`}>
              <span>{s.manage.eventDescription}</span>
              <textarea
                rows={2}
                value={eventDescription}
                onChange={(event) => setEventDescription(event.target.value)}
              />
            </label>
          </div>
          <div className={styles.formActions}>
            <button type="submit" className={styles.primaryBtn}>
              {eventEditId ? s.manage.updateEvent : s.manage.createEvent}
            </button>
            {eventEditId ? (
              <button
                type="button"
                className={styles.secondaryBtn}
                onClick={resetEventForm}
              >
                {s.cancel}
              </button>
            ) : null}
          </div>
        </form>
        {courseEvents.length === 0 ? (
          <p className={styles.emptyText}>{s.manage.eventsEmpty}</p>
        ) : (
          <ul className={styles.entityList}>
            {courseEvents.map((item) => (
              <li key={item.id} className={styles.entityItem}>
                <div className={styles.entityInfo}>
                  <div className={styles.entityTags}>
                    <span className={styles.typeBadge} data-type={item.kind}>
                      {s.manage.eventKinds[item.kind]}
                    </span>
                  </div>
                  <strong>{item.title}</strong>
                  <span className={styles.mutedText}>
                    {formatDateTime(item.startsAt, locale)}
                    {item.endsAt ? ` – ${formatTime(item.endsAt, locale)}` : ""}
                    {item.location ? ` · ${item.location}` : ""}
                  </span>
                  {item.description ? (
                    <p className={styles.itemNotes}>{item.description}</p>
                  ) : null}
                </div>
                <div className={styles.itemActions}>
                  <button
                    type="button"
                    className={styles.secondaryBtn}
                    onClick={() => editEvent(item)}
                  >
                    {s.edit}
                  </button>
                  <button
                    type="button"
                    className={styles.dangerBtn}
                    onClick={() => void removeEvent(item.id)}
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
        aria-labelledby="manage-assignments-heading"
      >
        <div className={styles.panelHead}>
          <h2 id="manage-assignments-heading">{s.manage.assignmentsHeading}</h2>
        </div>
        <form className={styles.entityForm} onSubmit={submitAssignment}>
          <h3>
            {assignmentEditId
              ? s.manage.updateAssignment
              : s.manage.createAssignment}
          </h3>
          <div className={styles.formGrid}>
            <label className={styles.field}>
              <span>{s.manage.assignmentKind}</span>
              <select
                className="themed-select"
                value={assignmentKind}
                onChange={(event) =>
                  setAssignmentKind(event.target.value as "sheet" | "lab")
                }
              >
                <option value="sheet">{s.manage.assignmentKinds.sheet}</option>
                <option value="lab">{s.manage.assignmentKinds.lab}</option>
              </select>
            </label>
            <label className={styles.field}>
              <span>{s.manage.assignmentTitle}</span>
              <input
                value={assignmentTitle}
                onChange={(event) => setAssignmentTitle(event.target.value)}
              />
            </label>
            <label className={styles.field}>
              <span>{s.manage.resourceUrl}</span>
              <input
                value={assignmentUrl}
                onChange={(event) => setAssignmentUrl(event.target.value)}
              />
            </label>
            <label className={styles.field}>
              <span>{s.manage.dueAt}</span>
              <input
                type="datetime-local"
                value={assignmentDue}
                onChange={(event) => setAssignmentDue(event.target.value)}
              />
            </label>
            <label className={styles.checkboxField}>
              <input
                type="checkbox"
                checked={assignmentReleased}
                onChange={(event) =>
                  setAssignmentReleased(event.target.checked)
                }
              />
              <span>{s.manage.released}</span>
            </label>
          </div>
          <div className={styles.formActions}>
            <button type="submit" className={styles.primaryBtn}>
              {assignmentEditId
                ? s.manage.updateAssignment
                : s.manage.createAssignment}
            </button>
            {assignmentEditId ? (
              <button
                type="button"
                className={styles.secondaryBtn}
                onClick={resetAssignmentForm}
              >
                {s.cancel}
              </button>
            ) : null}
          </div>
        </form>
        {assignments.length === 0 ? (
          <p className={styles.emptyText}>{s.manage.assignmentsEmpty}</p>
        ) : (
          <ul className={styles.entityList}>
            {assignments.map((item) => (
              <li key={item.id} className={styles.entityItem}>
                <div className={styles.entityInfo}>
                  <div className={styles.entityTags}>
                    <span
                      className={styles.typeBadge}
                      data-type={item.kind === "lab" ? "study" : "assignment"}
                    >
                      {s.manage.assignmentKinds[item.kind]}
                    </span>
                    <span
                      className={styles.statusBadge}
                      data-status={item.released ? "completed" : "cancelled"}
                    >
                      {item.released
                        ? s.manage.releasedBadge
                        : s.manage.unreleasedBadge}
                    </span>
                  </div>
                  <strong>{item.title}</strong>
                  <span className={styles.mutedText}>
                    {item.dueAt
                      ? formatDateTime(item.dueAt, locale)
                      : s.overview.noDeadline}
                  </span>
                </div>
                <div className={styles.itemActions}>
                  <button
                    type="button"
                    className={styles.secondaryBtn}
                    onClick={() => editAssignment(item)}
                  >
                    {s.edit}
                  </button>
                  <button
                    type="button"
                    className={styles.dangerBtn}
                    onClick={() => void removeAssignment(item.id)}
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
  );
}
