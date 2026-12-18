import { useCallback, useEffect, useState } from "react";
import type { CourseHealthDto } from "../../models/interfaces/dashboard.dto";
import type {
  AcademicClassDto,
  ClassConflictDto,
  PlannerEventDto,
  SessionKind,
  SessionSeriesDto,
  WeekPatternKind,
} from "../../models/interfaces/planner.dto";
import type { PlannerApiService } from "../../services/PlannerApiService";
import type { PlannerStrings } from "./planner.strings";
import { localDateKey } from "./plannerLayout";
import styles from "./PlannerPage.module.css";

interface Props {
  readonly service: PlannerApiService;
  readonly managedCourses: ReadonlyArray<CourseHealthDto>;
  readonly s: PlannerStrings;
  readonly onScheduleMutated: () => void;
}

const ISO_DAYS: ReadonlyArray<{
  readonly iso: number;
  readonly en: string;
}> = [
  { iso: 6, en: "Sat" },
  { iso: 7, en: "Sun" },
  { iso: 1, en: "Mon" },
  { iso: 2, en: "Tue" },
  { iso: 3, en: "Wed" },
  { iso: 4, en: "Thu" },
  { iso: 5, en: "Fri" },
];

const GRID_HOURS = [8, 10, 12, 14, 16, 18];

export function LeaderAutomationDrawer({
  service,
  managedCourses,
  s,
  onScheduleMutated,
}: Props) {
  const [classes, setClasses] = useState<ReadonlyArray<AcademicClassDto>>([]);
  const [selectedClassId, setSelectedClassId] = useState("");
  const [selectedCourseId, setSelectedCourseId] = useState(
    managedCourses[0]?.id ?? "",
  );
  const [seriesList, setSeriesList] = useState<
    ReadonlyArray<SessionSeriesDto>
  >([]);
  const [conflicts, setConflicts] = useState<ReadonlyArray<ClassConflictDto>>(
    [],
  );
  const [previewEvents, setPreviewEvents] = useState<
    ReadonlyArray<PlannerEventDto> | null
  >(null);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  // 1. Academic Class & Co-Leader form
  const [newClassName, setNewClassName] = useState("");
  const [newClassFaculty, setNewClassFaculty] = useState("");
  const [coLeaderUsername, setCoLeaderUsername] = useState("");
  const [courseToAttach, setCourseToAttach] = useState(
    managedCourses[0]?.id ?? "",
  );

  // 2. Term & Blackout form
  const [termName, setTermName] = useState("Spring 2027");
  const [termStart, setTermStart] = useState(() => localDateKey(new Date()));
  const [termEnd, setTermEnd] = useState(() => {
    const d = new Date();
    d.setDate(d.getDate() + 105);
    return localDateKey(d);
  });
  const [blackoutKind, setBlackoutKind] = useState<
    "holiday" | "exam_period" | "no_classes" | "alt_timing"
  >("holiday");
  const [blackoutLabel, setBlackoutLabel] = useState("");
  const [blackoutFrom, setBlackoutFrom] = useState(() =>
    localDateKey(new Date()),
  );
  const [blackoutTo, setBlackoutTo] = useState(() => localDateKey(new Date()));
  const [shiftMinutes, setShiftMinutes] = useState("60");
  const [durationScale, setDurationScale] = useState("75");

  // 3. Session Series form
  const [editingSeriesId, setEditingSeriesId] = useState<string | null>(null);
  const [sessionType, setSessionType] = useState<SessionKind>("lecture");
  const [title, setTitle] = useState("");
  const [instructor, setInstructor] = useState("");
  const [room, setRoom] = useState("");
  const [onlineUrl, setOnlineUrl] = useState("");
  const [dayOfWeek, setDayOfWeek] = useState(6);
  const [startTime, setStartTime] = useState("09:00");
  const [endTime, setEndTime] = useState("10:30");
  const [weekPattern, setWeekPattern] = useState<WeekPatternKind>("all");
  const [customWeeks, setCustomWeeks] = useState("");
  const [seriesStatus, setSeriesStatus] = useState<"published" | "draft">(
    "published",
  );
  const [effectiveFrom, setEffectiveFrom] = useState("");

  // 4. Single-date exception state
  const [exceptionSeriesId, setExceptionSeriesId] = useState<string | null>(
    null,
  );
  const [exOriginalDate, setExOriginalDate] = useState(() =>
    localDateKey(new Date()),
  );
  const [exAction, setExAction] = useState<"cancel" | "move" | "modify">(
    "cancel",
  );
  const [exNewDate, setExNewDate] = useState("");
  const [exNewStart, setExNewStart] = useState("11:00");
  const [exNewEnd, setExNewEnd] = useState("12:30");
  const [exNewRoom, setExNewRoom] = useState("");
  const [exReason, setExReason] = useState("");

  // 5. Bulk CSV & Copy
  const [bulkText, setBulkText] = useState("");
  const [copySourceCourseId, setCopySourceCourseId] = useState("");

  const loadClasses = useCallback(async () => {
    try {
      const res = await service.listAcademicClasses();
      const items = res.items ?? [];
      setClasses(items);
      if (!selectedClassId && items.length > 0) {
        setSelectedClassId(items[0].id);
      }
    } catch {
      // ignore if user manages course directly without class row yet
    }
  }, [selectedClassId, service]);

  const loadCourseSessions = useCallback(async () => {
    if (!selectedCourseId) return;
    try {
      const [sessionsRes, conflictsRes] = await Promise.all([
        service.listCourseSessions(selectedCourseId),
        service.getCourseConflicts(selectedCourseId),
      ]);
      setSeriesList(sessionsRes.items ?? []);
      setConflicts(conflictsRes.items ?? []);
    } catch {
      setErrMsg("Could not load course sessions.");
    }
  }, [selectedCourseId, service]);

  useEffect(() => {
    void loadClasses();
  }, [loadClasses]);

  useEffect(() => {
    void loadCourseSessions();
  }, [loadCourseSessions]);

  const activeClass =
    classes.find((c) => c.id === selectedClassId) ?? classes[0] ?? null;

  async function handleCreateClass(e: React.FormEvent) {
    e.preventDefault();
    if (!newClassName.trim()) return;
    setErrMsg(null);
    try {
      const created = await service.createAcademicClass({
        name: newClassName.trim(),
        faculty: newClassFaculty.trim() || null,
      });
      setNewClassName("");
      setNewClassFaculty("");
      setSelectedClassId(created.id);
      await loadClasses();
      setStatusMsg(`Created academic class ${created.name}.`);
    } catch {
      setErrMsg("Failed to create academic class.");
    }
  }

  async function handleAttachCourse() {
    if (!activeClass || !courseToAttach) return;
    setErrMsg(null);
    try {
      await service.attachCourseToClass(activeClass.id, courseToAttach);
      await loadClasses();
      setStatusMsg("Course linked to academic class.");
    } catch {
      setErrMsg("Failed to attach course.");
    }
  }

  async function handleAddCoLeader() {
    if (!activeClass || !coLeaderUsername.trim()) return;
    setErrMsg(null);
    try {
      await service.assignClassLeader(activeClass.id, {
        usernameOrEmail: coLeaderUsername.trim(),
        role: "CO_LEADER",
      });
      setCoLeaderUsername("");
      await loadClasses();
      setStatusMsg("Co-leader appointed.");
    } catch {
      setErrMsg("User not found or cannot assign co-leader.");
    }
  }

  async function handleSaveTerm(e: React.FormEvent) {
    e.preventDefault();
    if (!activeClass || !termName.trim()) return;
    setErrMsg(null);
    try {
      await service.createTerm(activeClass.id, {
        name: termName.trim(),
        startsOn: termStart,
        endsOn: termEnd,
        weekStartDay: 6,
      });
      await loadClasses();
      onScheduleMutated();
      setStatusMsg("Active semester term saved.");
    } catch {
      setErrMsg("Failed to save term.");
    }
  }

  async function handleAddBlackout(e: React.FormEvent) {
    e.preventDefault();
    if (!activeClass?.activeTerm || !blackoutLabel.trim()) return;
    setErrMsg(null);
    try {
      await service.createBlackout(activeClass.id, activeClass.activeTerm.id, {
        fromDate: blackoutFrom,
        toDate: blackoutTo,
        kind: blackoutKind,
        label: blackoutLabel.trim(),
        shiftMinutes:
          blackoutKind === "alt_timing" ? Number(shiftMinutes) || 0 : 0,
        durationScalePct:
          blackoutKind === "alt_timing" ? Number(durationScale) || 100 : 100,
      });
      setBlackoutLabel("");
      await loadClasses();
      onScheduleMutated();
      setStatusMsg("Term calendar rule added.");
    } catch {
      setErrMsg("Failed to save holiday / alternate timing.");
    }
  }

  async function handleRemoveBlackout(blackoutId: string) {
    if (!activeClass?.activeTerm) return;
    await service.deleteBlackout(
      activeClass.id,
      activeClass.activeTerm.id,
      blackoutId,
    );
    await loadClasses();
    onScheduleMutated();
  }

  function prefillFromGridCell(iso: number, hour: number) {
    setDayOfWeek(iso);
    const st = `${String(hour).padStart(2, "0")}:00`;
    const en = `${String(Math.min(22, hour + 2)).padStart(2, "0")}:00`;
    setStartTime(st);
    setEndTime(en);
    if (!title.trim()) {
      const course = managedCourses.find((c) => c.id === selectedCourseId);
      setTitle(`${course?.name ?? "Course"} ${sessionType}`);
    }
  }

  function startEditSeries(item: SessionSeriesDto) {
    setEditingSeriesId(item.id);
    setSessionType(item.sessionType);
    setTitle(item.title);
    setInstructor(item.instructor ?? "");
    setRoom(item.room ?? item.location ?? "");
    setOnlineUrl(item.onlineUrl ?? "");
    setDayOfWeek(item.dayOfWeek);
    setStartTime(item.startTime.slice(0, 5));
    setEndTime(item.endTime.slice(0, 5));
    setWeekPattern(item.weekPattern);
    setCustomWeeks(item.customWeeks ?? "");
    setSeriesStatus(item.status);
  }

  function resetSeriesForm() {
    setEditingSeriesId(null);
    setTitle("");
    setInstructor("");
    setRoom("");
    setOnlineUrl("");
    setWeekPattern("all");
    setCustomWeeks("");
    setEffectiveFrom("");
  }

  async function handleSaveSeries(e: React.FormEvent) {
    e.preventDefault();
    if (!selectedCourseId || !title.trim()) return;
    setErrMsg(null);
    const payload = {
      sessionType,
      title: title.trim(),
      instructor: instructor.trim() || null,
      location: room.trim() || null,
      room: room.trim() || null,
      onlineUrl: onlineUrl.trim() || null,
      dayOfWeek,
      startTime,
      endTime,
      weekPattern,
      customWeeks: weekPattern === "custom" ? customWeeks.trim() || null : null,
      status: seriesStatus,
      effectiveFrom: effectiveFrom || null,
    };
    try {
      if (editingSeriesId) {
        await service.updateCourseSession(
          selectedCourseId,
          editingSeriesId,
          payload,
        );
      } else {
        await service.createCourseSession(selectedCourseId, payload);
      }
      resetSeriesForm();
      await loadCourseSessions();
      onScheduleMutated();
      setStatusMsg("Session series saved.");
    } catch {
      setErrMsg("Could not save session series. Check start/end times.");
    }
  }

  async function handleDeleteSeries(seriesId: string) {
    if (!selectedCourseId) return;
    await service.deleteCourseSession(selectedCourseId, seriesId);
    await loadCourseSessions();
    onScheduleMutated();
  }

  async function handleSaveException(e: React.FormEvent) {
    e.preventDefault();
    if (!selectedCourseId || !exceptionSeriesId || !exOriginalDate) return;
    setErrMsg(null);
    try {
      await service.upsertSessionException(
        selectedCourseId,
        exceptionSeriesId,
        {
          originalDate: exOriginalDate,
          action: exAction,
          newDate: exAction === "move" ? exNewDate || exOriginalDate : null,
          newStartTime: exAction === "move" ? exNewStart : null,
          newEndTime: exAction === "move" ? exNewEnd : null,
          newRoom: exAction !== "cancel" ? exNewRoom.trim() || null : null,
          newLocation: exAction !== "cancel" ? exNewRoom.trim() || null : null,
          reason: exReason.trim() || null,
        },
      );
      setExceptionSeriesId(null);
      setExReason("");
      await loadCourseSessions();
      onScheduleMutated();
      setStatusMsg("One-date exception applied.");
    } catch {
      setErrMsg("Could not save exception.");
    }
  }

  async function handleBulkImport() {
    if (!selectedCourseId || !bulkText.trim()) return;
    setErrMsg(null);
    try {
      const res = await service.importCourseSessions(
        selectedCourseId,
        bulkText,
      );
      setBulkText("");
      await loadCourseSessions();
      setStatusMsg(
        `Imported ${res.createdCount} draft slots.${
          res.warnings.length > 0 ? ` (${res.warnings.join("; ")})` : ""
        }`,
      );
    } catch {
      setErrMsg("Bulk import failed.");
    }
  }

  async function handlePublishDrafts() {
    if (!selectedCourseId) return;
    const res = await service.publishCourseSessions(selectedCourseId);
    await loadCourseSessions();
    onScheduleMutated();
    setStatusMsg(`Published ${res.publishedCount} draft slots to students.`);
  }

  async function handleCopyFromCourse() {
    if (
      !selectedCourseId ||
      !copySourceCourseId ||
      copySourceCourseId === selectedCourseId
    ) {
      return;
    }
    await service.copyCourseSessions(selectedCourseId, copySourceCourseId);
    await loadCourseSessions();
    setStatusMsg("Copied slots as drafts.");
  }

  async function handlePreviewClass() {
    if (!activeClass) return;
    const res = await service.previewClassSchedule(activeClass.id);
    setPreviewEvents(res.items ?? []);
  }

  async function handleCheckClassConflicts() {
    if (!activeClass) return;
    const res = await service.getClassConflicts(activeClass.id);
    setConflicts(res.items ?? []);
  }

  const draftCount = seriesList.filter((x) => x.status === "draft").length;

  return (
    <section className={styles.leaderStudio} aria-label={s.leader.title}>
      <div className={styles.leaderHeader}>
        <div>
          <h2>{s.leader.title}</h2>
          <p>{s.leader.subtitle}</p>
        </div>
      </div>

      {statusMsg ? (
        <p className={styles.okBanner} role="status">
          {statusMsg}
        </p>
      ) : null}
      {errMsg ? (
        <p className={styles.errBanner} role="alert">
          {errMsg}
        </p>
      ) : null}

      <div className={styles.leaderColumns}>
        {/* 1. Academic Class & Term Setup */}
        <div className={styles.leaderCard}>
          <h3>{s.leader.classSection}</h3>
          <form className={styles.inlineRow} onSubmit={handleCreateClass}>
            <input
              placeholder={s.leader.className}
              value={newClassName}
              onChange={(e) => setNewClassName(e.target.value)}
            />
            <input
              placeholder={s.leader.faculty}
              value={newClassFaculty}
              onChange={(e) => setNewClassFaculty(e.target.value)}
            />
            <button type="submit" className={styles.primaryBtn}>
              {s.leader.createClass}
            </button>
          </form>

          {classes.length > 0 ? (
            <div className={styles.stackSm}>
              <label className={styles.compactLabel}>
                <span>Active Academic Class</span>
                <select
                  value={selectedClassId}
                  onChange={(e) => setSelectedClassId(e.target.value)}
                >
                  {classes.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name} {c.faculty ? `· ${c.faculty}` : ""}
                    </option>
                  ))}
                </select>
              </label>

              <div className={styles.inlineRow}>
                <select
                  value={courseToAttach}
                  onChange={(e) => setCourseToAttach(e.target.value)}
                  aria-label={s.leader.attachCourse}
                >
                  {managedCourses.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
                </select>
                <button
                  type="button"
                  className={styles.secondaryBtn}
                  onClick={() => void handleAttachCourse()}
                >
                  {s.leader.attachCourse}
                </button>
              </div>

              <div className={styles.inlineRow}>
                <input
                  placeholder="Co-leader username or email"
                  value={coLeaderUsername}
                  onChange={(e) => setCoLeaderUsername(e.target.value)}
                />
                <button
                  type="button"
                  className={styles.secondaryBtn}
                  onClick={() => void handleAddCoLeader()}
                >
                  {s.leader.addCoLeader}
                </button>
              </div>

              {activeClass ? (
                <small className={styles.mutedSmall}>
                  Courses in {activeClass.name}:{" "}
                  {activeClass.courses.map((c) => c.name).join(", ") || "None"} ·
                  Leaders:{" "}
                  {activeClass.leaders
                    .map((l) => `${l.username} (${l.role})`)
                    .join(", ")}
                </small>
              ) : null}

              <hr className={styles.divider} />
              <h4>{s.leader.termSection}</h4>
              <form className={styles.inlineRow} onSubmit={handleSaveTerm}>
                <input
                  placeholder={s.leader.termName}
                  value={termName}
                  onChange={(e) => setTermName(e.target.value)}
                />
                <input
                  type="date"
                  aria-label={s.leader.startsOn}
                  value={termStart}
                  onChange={(e) => setTermStart(e.target.value)}
                />
                <input
                  type="date"
                  aria-label={s.leader.endsOn}
                  value={termEnd}
                  onChange={(e) => setTermEnd(e.target.value)}
                />
                <button type="submit" className={styles.primaryBtn}>
                  {s.leader.saveTerm}
                </button>
              </form>

              {activeClass?.activeTerm ? (
                <div className={styles.stackSm}>
                  <small className={styles.mutedSmall}>
                    Active term: <strong>{activeClass.activeTerm.name}</strong> (
                    {activeClass.activeTerm.startsOn} →{" "}
                    {activeClass.activeTerm.endsOn})
                  </small>
                  <form
                    className={styles.inlineRow}
                    onSubmit={handleAddBlackout}
                  >
                    <select
                      value={blackoutKind}
                      onChange={(e) =>
                        setBlackoutKind(
                          e.target.value as
                            | "holiday"
                            | "exam_period"
                            | "no_classes"
                            | "alt_timing",
                        )
                      }
                    >
                      <option value="holiday">Holiday</option>
                      <option value="exam_period">Exam period</option>
                      <option value="no_classes">No-classes week</option>
                      <option value="alt_timing">
                        Ramadan / Alternate timings
                      </option>
                    </select>
                    <input
                      placeholder={s.leader.blackoutLabel}
                      value={blackoutLabel}
                      onChange={(e) => setBlackoutLabel(e.target.value)}
                    />
                    <input
                      type="date"
                      value={blackoutFrom}
                      onChange={(e) => setBlackoutFrom(e.target.value)}
                    />
                    <input
                      type="date"
                      value={blackoutTo}
                      onChange={(e) => setBlackoutTo(e.target.value)}
                    />
                    {blackoutKind === "alt_timing" ? (
                      <>
                        <input
                          type="number"
                          title="Shift start minutes"
                          placeholder="+Min"
                          value={shiftMinutes}
                          onChange={(e) => setShiftMinutes(e.target.value)}
                          style={{ width: "4.5rem" }}
                        />
                        <input
                          type="number"
                          title="Duration scale %"
                          placeholder="%"
                          value={durationScale}
                          onChange={(e) => setDurationScale(e.target.value)}
                          style={{ width: "4.5rem" }}
                        />
                      </>
                    ) : null}
                    <button type="submit" className={styles.secondaryBtn}>
                      {s.leader.addBlackout}
                    </button>
                  </form>

                  {activeClass.activeTerm.blackouts.length > 0 ? (
                    <ul className={styles.compactList}>
                      {activeClass.activeTerm.blackouts.map((b) => (
                        <li key={b.id}>
                          <span>
                            <strong>[{b.kind}]</strong> {b.label} ({b.fromDate} →{" "}
                            {b.toDate})
                            {b.kind === "alt_timing"
                              ? ` · shift ${b.shiftMinutes}m, ${b.durationScalePct}% len`
                              : ""}
                          </span>
                          <button
                            type="button"
                            className={styles.tinyBtn}
                            onClick={() => void handleRemoveBlackout(b.id)}
                          >
                            ×
                          </button>
                        </li>
                      ))}
                    </ul>
                  ) : null}

                  <div className={styles.inlineRow}>
                    <button
                      type="button"
                      className={styles.secondaryBtn}
                      onClick={() => void handlePreviewClass()}
                    >
                      Preview class as student
                    </button>
                    <button
                      type="button"
                      className={styles.secondaryBtn}
                      onClick={() => void handleCheckClassConflicts()}
                    >
                      Check class-wide clashes
                    </button>
                  </div>
                </div>
              ) : null}
            </div>
          ) : null}
        </div>

        {/* 2. Visual Weekly Grid Editor & Course Sessions */}
        <div className={styles.leaderCard}>
          <div className={styles.cardTopSpread}>
            <h3>{s.leader.sessionSection}</h3>
            <select
              aria-label="Managed course"
              value={selectedCourseId}
              onChange={(e) => setSelectedCourseId(e.target.value)}
            >
              {managedCourses.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name} {c.code ? `(${c.code})` : ""}
                </option>
              ))}
            </select>
          </div>

          {/* Fast click-to-slot mini weekly grid */}
          <div className={styles.miniSlotGrid} aria-label="Quick grid editor">
            <div className={styles.miniGridHead}>
              <span>Hour</span>
              {ISO_DAYS.map((d) => (
                <span key={d.iso}>{d.en}</span>
              ))}
            </div>
            {GRID_HOURS.map((hr) => (
              <div key={hr} className={styles.miniGridRow}>
                <span className={styles.miniHour}>{hr}:00</span>
                {ISO_DAYS.map((d) => {
                  const slotMatch = seriesList.find(
                    (x) =>
                      x.dayOfWeek === d.iso &&
                      Number(x.startTime.slice(0, 2)) >= hr &&
                      Number(x.startTime.slice(0, 2)) < hr + 2,
                  );
                  return (
                    <button
                      key={`${d.iso}-${hr}`}
                      type="button"
                      className={styles.miniCell}
                      data-filled={Boolean(slotMatch)}
                      data-draft={slotMatch?.status === "draft"}
                      onClick={() =>
                        slotMatch
                          ? startEditSeries(slotMatch)
                          : prefillFromGridCell(d.iso, hr)
                      }
                    >
                      {slotMatch ? slotMatch.sessionType.slice(0, 3) : "+"}
                    </button>
                  );
                })}
              </div>
            ))}
          </div>

          <form className={styles.stackSm} onSubmit={handleSaveSeries}>
            <div className={styles.inlineRow}>
              <select
                aria-label="Session type"
                value={sessionType}
                onChange={(e) => setSessionType(e.target.value as SessionKind)}
              >
                <option value="lecture">Lecture</option>
                <option value="section">Section</option>
                <option value="lab">Lab</option>
                <option value="tutorial">Tutorial</option>
                <option value="seminar">Seminar</option>
              </select>
              <input
                aria-label="Session title"
                placeholder="Title (e.g. Database Section)"
                value={title}
                onChange={(e) => setTitle(e.target.value)}
              />
              <select
                aria-label="Day of week"
                value={dayOfWeek}
                onChange={(e) => setDayOfWeek(Number(e.target.value))}
              >
                {ISO_DAYS.map((d) => (
                  <option key={d.iso} value={d.iso}>
                    {d.en}
                  </option>
                ))}
              </select>
            </div>

            <div className={styles.inlineRow}>
              <input
                type="time"
                aria-label="Start time"
                value={startTime}
                onChange={(e) => setStartTime(e.target.value)}
              />
              <input
                type="time"
                aria-label="End time"
                value={endTime}
                onChange={(e) => setEndTime(e.target.value)}
              />
              <input
                placeholder="Room / Hall"
                value={room}
                onChange={(e) => setRoom(e.target.value)}
              />
              <input
                placeholder="Dr. / TA name"
                value={instructor}
                onChange={(e) => setInstructor(e.target.value)}
              />
            </div>

            <div className={styles.inlineRow}>
              <select
                aria-label="Week pattern"
                value={weekPattern}
                onChange={(e) =>
                  setWeekPattern(e.target.value as WeekPatternKind)
                }
              >
                <option value="all">Every week</option>
                <option value="odd">Odd weeks (1, 3, 5…)</option>
                <option value="even">Even weeks (2, 4, 6…)</option>
                <option value="custom">Custom weeks</option>
              </select>
              {weekPattern === "custom" ? (
                <input
                  placeholder="e.g. 1,3,5,8"
                  value={customWeeks}
                  onChange={(e) => setCustomWeeks(e.target.value)}
                />
              ) : null}
              <select
                aria-label="Publish status"
                value={seriesStatus}
                onChange={(e) =>
                  setSeriesStatus(e.target.value as "published" | "draft")
                }
              >
                <option value="published">Published</option>
                <option value="draft">Draft</option>
              </select>
              <input
                placeholder="Online URL (optional)"
                value={onlineUrl}
                onChange={(e) => setOnlineUrl(e.target.value)}
              />
            </div>

            {editingSeriesId ? (
              <label className={styles.compactLabel}>
                <span>
                  Effective from date (leave blank to update whole series; set a
                  date to keep past weeks unchanged)
                </span>
                <input
                  type="date"
                  value={effectiveFrom}
                  onChange={(e) => setEffectiveFrom(e.target.value)}
                />
              </label>
            ) : null}

            <div className={styles.inlineRow}>
              <button type="submit" className={styles.primaryBtn}>
                {s.leader.addSlot}
              </button>
              {editingSeriesId ? (
                <button
                  type="button"
                  className={styles.secondaryBtn}
                  onClick={resetSeriesForm}
                >
                  {s.quickCreate.cancel}
                </button>
              ) : null}
              {draftCount > 0 ? (
                <button
                  type="button"
                  className={styles.accentBtn}
                  onClick={() => void handlePublishDrafts()}
                >
                  {s.leader.publishDrafts} ({draftCount})
                </button>
              ) : null}
            </div>
          </form>

          {/* Existing series list + one-date exception trigger */}
          <ul className={styles.compactList}>
            {seriesList.map((item) => (
              <li key={item.id}>
                <div>
                  <span
                    className={styles.kindPill}
                    data-status={item.status}
                  >
                    {item.sessionType} · v{item.version}
                    {item.status === "draft" ? " · DRAFT" : ""}
                  </span>{" "}
                  <strong>{item.title}</strong> ·{" "}
                  {ISO_DAYS.find((d) => d.iso === item.dayOfWeek)?.en}{" "}
                  {item.startTime.slice(0, 5)}–{item.endTime.slice(0, 5)}
                  {item.room ? ` · ${item.room}` : ""}
                  {item.instructor ? ` · ${item.instructor}` : ""}
                  {item.weekPattern !== "all" ? ` (${item.weekPattern})` : ""}
                </div>
                <div className={styles.noteCardActions}>
                  <button
                    type="button"
                    className={styles.tinyBtn}
                    onClick={() => setExceptionSeriesId(item.id)}
                  >
                    {s.leader.exceptionBtn}
                  </button>
                  <button
                    type="button"
                    className={styles.tinyBtn}
                    onClick={() => startEditSeries(item)}
                  >
                    ✎
                  </button>
                  <button
                    type="button"
                    className={styles.tinyBtn}
                    onClick={() => void handleDeleteSeries(item.id)}
                  >
                    ×
                  </button>
                </div>
              </li>
            ))}
          </ul>

          {exceptionSeriesId ? (
            <form
              className={styles.exceptionBox}
              onSubmit={handleSaveException}
            >
              <h4>{s.leader.exceptionBtn}</h4>
              <div className={styles.inlineRow}>
                <input
                  type="date"
                  aria-label="Original date"
                  value={exOriginalDate}
                  onChange={(e) => setExOriginalDate(e.target.value)}
                />
                <select
                  value={exAction}
                  onChange={(e) =>
                    setExAction(
                      e.target.value as "cancel" | "move" | "modify",
                    )
                  }
                >
                  <option value="cancel">Cancel this date</option>
                  <option value="move">Move date / time</option>
                  <option value="modify">Change room for this date</option>
                </select>
                {exAction === "move" ? (
                  <>
                    <input
                      type="date"
                      value={exNewDate}
                      onChange={(e) => setExNewDate(e.target.value)}
                    />
                    <input
                      type="time"
                      value={exNewStart}
                      onChange={(e) => setExNewStart(e.target.value)}
                    />
                    <input
                      type="time"
                      value={exNewEnd}
                      onChange={(e) => setExNewEnd(e.target.value)}
                    />
                  </>
                ) : null}
                {exAction !== "cancel" ? (
                  <input
                    placeholder="New room"
                    value={exNewRoom}
                    onChange={(e) => setExNewRoom(e.target.value)}
                  />
                ) : null}
                <input
                  placeholder="Reason shown to students"
                  value={exReason}
                  onChange={(e) => setExReason(e.target.value)}
                />
                <button type="submit" className={styles.primaryBtn}>
                  Apply
                </button>
                <button
                  type="button"
                  className={styles.secondaryBtn}
                  onClick={() => setExceptionSeriesId(null)}
                >
                  ×
                </button>
              </div>
            </form>
          ) : null}

          <hr className={styles.divider} />
          <h4>{s.leader.bulkImport}</h4>
          <textarea
            className={styles.bulkArea}
            rows={3}
            placeholder={s.leader.bulkPlaceholder}
            value={bulkText}
            onChange={(e) => setBulkText(e.target.value)}
          />
          <div className={styles.inlineRow}>
            <button
              type="button"
              className={styles.secondaryBtn}
              onClick={() => void handleBulkImport()}
            >
              {s.leader.runImport}
            </button>
            {managedCourses.length > 1 ? (
              <>
                <select
                  value={copySourceCourseId}
                  onChange={(e) => setCopySourceCourseId(e.target.value)}
                >
                  <option value="">Copy schedule from…</option>
                  {managedCourses
                    .filter((c) => c.id !== selectedCourseId)
                    .map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.name}
                      </option>
                    ))}
                </select>
                <button
                  type="button"
                  className={styles.secondaryBtn}
                  onClick={() => void handleCopyFromCourse()}
                >
                  Copy as drafts
                </button>
              </>
            ) : null}
          </div>

          <hr className={styles.divider} />
          <h4>{s.leader.conflictsHeading}</h4>
          {conflicts.length === 0 ? (
            <small className={styles.mutedSmall}>{s.leader.noConflicts}</small>
          ) : (
            <ul className={styles.conflictList}>
              {conflicts.map((c, idx) => (
                <li key={`${c.seriesAId}-${c.seriesBId}-${idx}`}>
                  ⚠ <strong>{c.detail}</strong> — {c.seriesATitle} (
                  {c.courseAName}) vs {c.seriesBTitle} ({c.courseBName}) ·{" "}
                  {c.startTime}–{c.endTime}
                </li>
              ))}
            </ul>
          )}

          {previewEvents ? (
            <div className={styles.previewBox}>
              <strong>
                Student Preview ({previewEvents.length} occurrences in next 2
                weeks, including drafts):
              </strong>
              <ul className={styles.compactList}>
                {previewEvents.slice(0, 10).map((ev) => (
                  <li key={ev.id}>
                    <span>
                      [{ev.status}] <strong>{ev.title}</strong> ({ev.courseName}
                      ) · {new Date(ev.startsAt).toLocaleString()}
                    </span>
                  </li>
                ))}
              </ul>
            </div>
          ) : null}
        </div>
      </div>
    </section>
  );
}
