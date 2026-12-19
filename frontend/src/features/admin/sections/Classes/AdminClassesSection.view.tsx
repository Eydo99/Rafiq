import { useCallback, useEffect, useState } from "react";
import type { SupportedLocale } from "../../../../config/env.config";
import type {
  AdminClassDto,
  AdminCreateClassDto,
  AdminUpdateClassDto,
  AdminUserDto,
} from "../../../../models/interfaces/admin.dto";
import type { AdminApiService } from "../../../../services/AdminApiService";
import { adminErrorMessage, formatAdminDateTime } from "../../adminFormat";
import type { AdminClassStatus, AdminStrings } from "../../admin.strings";
import {
  AdminBadge,
  AdminErrorState,
  AdminFeedback,
  AdminLoading,
  type BadgeTone,
} from "../../AdminShared";
import styles from "../../AdminPage.module.css";

interface Props {
  readonly service: AdminApiService;
  readonly locale: SupportedLocale;
  readonly s: AdminStrings;
}

type ClassRole = "STUDENT" | "LEADER" | "MODERATOR";

interface ClassFormState {
  readonly name: string;
  readonly code: string;
  readonly description: string;
  readonly lecturerName: string;
  readonly teachingAssistants: string;
  readonly semester: string;
  readonly academicYear: string;
  readonly academicLevel: string;
  readonly bylawsYear: string;
  readonly status: AdminClassStatus;
}

const STATUS_OPTIONS: ReadonlyArray<AdminClassStatus> = [
  "active",
  "upcoming",
  "completed",
  "archived",
];

const ROLE_OPTIONS: ReadonlyArray<ClassRole> = [
  "LEADER",
  "MODERATOR",
  "STUDENT",
];

const STATUS_TONES: Record<AdminClassStatus, BadgeTone> = {
  active: "success",
  upcoming: "warning",
  completed: "info",
  archived: "neutral",
};

function emptyForm(): ClassFormState {
  return {
    name: "",
    code: "",
    description: "",
    lecturerName: "",
    teachingAssistants: "",
    semester: "",
    academicYear: "",
    academicLevel: "",
    bylawsYear: "",
    status: "active",
  };
}

function formFromClass(item: AdminClassDto): ClassFormState {
  return {
    name: item.name,
    code: item.code ?? "",
    description: item.description ?? "",
    lecturerName: item.lecturerName ?? "",
    teachingAssistants: item.teachingAssistants ?? "",
    semester: item.semester ?? "",
    academicYear: item.academicYear ?? "",
    academicLevel:
      item.academicLevel === null ? "" : String(item.academicLevel),
    bylawsYear: item.bylawsYear === null ? "" : String(item.bylawsYear),
    status: item.status,
  };
}

function parseOptionalInteger(value: string): number | undefined {
  const trimmed = value.trim();
  if (!trimmed) return undefined;
  const parsed = Number(trimmed);
  return Number.isFinite(parsed) ? parsed : undefined;
}

function mergeSemesters(
  current: ReadonlyArray<string>,
  items: ReadonlyArray<AdminClassDto>,
): ReadonlyArray<string> {
  const seen = new Set(current);
  let changed = false;
  for (const item of items) {
    const label = item.semester?.trim();
    if (label && !seen.has(label)) {
      seen.add(label);
      changed = true;
    }
  }
  if (!changed) return current;
  return Array.from(seen).sort((left, right) => left.localeCompare(right));
}

export function AdminClassesSection({ service, locale, s }: Props) {
  const [classes, setClasses] = useState<ReadonlyArray<AdminClassDto>>([]);
  const [status, setStatus] = useState<"loading" | "ready" | "error">(
    "loading",
  );
  const [search, setSearch] = useState("");
  const [statusFilter, setStatusFilter] = useState("");
  const [semesterFilter, setSemesterFilter] = useState("");
  const [semesters, setSemesters] = useState<ReadonlyArray<string>>([]);

  const [formOpen, setFormOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [form, setForm] = useState<ClassFormState>(emptyForm);
  const [roleCourseId, setRoleCourseId] = useState<string | null>(null);
  const [roleUserSearch, setRoleUserSearch] = useState("");
  const [roleUserResults, setRoleUserResults] = useState<
    ReadonlyArray<AdminUserDto>
  >([]);
  const [roleUserStatus, setRoleUserStatus] = useState<
    "idle" | "loading" | "ready" | "error"
  >("idle");
  const [selectedUser, setSelectedUser] = useState<AdminUserDto | null>(null);
  const [roleValue, setRoleValue] = useState<ClassRole>("LEADER");
  const [roleReason, setRoleReason] = useState("");

  const [busy, setBusy] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const loadClasses = useCallback(
    async (q: string, classStatus: string, classSemester: string) => {
      setStatus("loading");
      setActionError(null);
      try {
        const response = await service.listClasses({
          q: q || undefined,
          status: classStatus || undefined,
          semester: classSemester || undefined,
        });
        setClasses(response.items);
        setSemesters((current) => mergeSemesters(current, response.items));
        setStatus("ready");
      } catch {
        setStatus("error");
      }
    },
    [service],
  );

  useEffect(() => {
    void loadClasses("", "", "");
  }, [loadClasses]);

  function handleSearch(event: React.FormEvent) {
    event.preventDefault();
    setFeedback(null);
    void loadClasses(search.trim(), statusFilter, semesterFilter);
  }

  function openCreate() {
    setEditingId(null);
    setForm(emptyForm());
    setFormOpen(true);
    setRoleCourseId(null);
    setActionError(null);
    setFeedback(null);
  }

  function openEdit(item: AdminClassDto) {
    setEditingId(item.id);
    setForm(formFromClass(item));
    setFormOpen(true);
    setRoleCourseId(null);
    setActionError(null);
    setFeedback(null);
  }

  function closeForm() {
    setFormOpen(false);
    setEditingId(null);
  }

  async function saveClass(event: React.FormEvent) {
    event.preventDefault();
    if (!form.name.trim()) {
      setActionError(s.classes.nameRequired);
      setFeedback(null);
      return;
    }
    const common: AdminUpdateClassDto = {
      name: form.name.trim(),
      code: form.code.trim(),
      description: form.description.trim(),
      lecturerName: form.lecturerName.trim(),
      teachingAssistants: form.teachingAssistants.trim(),
      semester: form.semester.trim(),
      academicYear: form.academicYear.trim(),
      academicLevel: parseOptionalInteger(form.academicLevel),
      bylawsYear: parseOptionalInteger(form.bylawsYear),
      status: form.status,
    };
    setBusy(true);
    setActionError(null);
    setFeedback(null);
    try {
      if (editingId) {
        const updated = await service.updateClass(editingId, common);
        setClasses((current) =>
          current.map((item) => (item.id === updated.id ? updated : item)),
        );
        setSemesters((current) => mergeSemesters(current, [updated]));
        setFeedback(s.classes.classUpdated(updated.name));
      } else {
        const created = await service.createClass(
          common as AdminCreateClassDto,
        );
        setClasses((current) => [created, ...current]);
        setSemesters((current) => mergeSemesters(current, [created]));
        setFeedback(s.classes.classCreated(created.name));
      }
      closeForm();
    } catch (error) {
      setActionError(adminErrorMessage(error, s.actionError));
    } finally {
      setBusy(false);
    }
  }

  function resetRolePanel() {
    setRoleUserSearch("");
    setRoleUserResults([]);
    setRoleUserStatus("idle");
    setSelectedUser(null);
    setRoleValue("LEADER");
    setRoleReason("");
  }

  async function runUserSearch(rawQuery: string) {
    const query = rawQuery.trim();
    if (!query) {
      setRoleUserResults([]);
      setRoleUserStatus("idle");
      setSelectedUser(null);
      return;
    }
    setRoleUserStatus("loading");
    setSelectedUser(null);
    setActionError(null);
    try {
      const response = await service.listUsers({ q: query });
      setRoleUserResults(response.items);
      setRoleUserStatus("ready");
    } catch {
      setRoleUserStatus("error");
    }
  }

  function handleUserSearch(event: React.FormEvent) {
    event.preventDefault();
    void runUserSearch(roleUserSearch);
  }

  async function assignRole(courseItem: AdminClassDto) {
    if (!selectedUser) return;
    setBusy(true);
    setActionError(null);
    setFeedback(null);
    try {
      const updated = await service.assignClassRole(courseItem.id, {
        userId: selectedUser.id,
        classRole: roleValue,
        reason: roleReason.trim() || undefined,
      });
      setClasses((current) =>
        current.map((item) => (item.id === updated.id ? updated : item)),
      );
      setFeedback(
        s.classes.roleAssigned(selectedUser.username, courseItem.name),
      );
      setRoleCourseId(null);
      resetRolePanel();
    } catch (error) {
      setActionError(adminErrorMessage(error, s.actionError));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className={styles.tabStack}>
      <section className={styles.panel} aria-labelledby="admin-classes-heading">
        <div className={styles.panelHead}>
          <div>
            <h2 id="admin-classes-heading">{s.classes.heading}</h2>
            <p className={styles.panelDescription}>{s.classes.subtitle}</p>
          </div>
          <button
            type="button"
            className={styles.primaryBtn}
            onClick={openCreate}
          >
            {s.classes.newClass}
          </button>
        </div>

        <form className={styles.toolbar} onSubmit={handleSearch}>
          <label className={styles.field}>
            {s.classes.searchLabel}
            <input
              type="search"
              value={search}
              placeholder={s.classes.searchPlaceholder}
              onChange={(event) => setSearch(event.target.value)}
            />
          </label>
          <label className={styles.field}>
            {s.classes.statusFilterLabel}
            <select
              className="themed-select"
              value={statusFilter}
              onChange={(event) => setStatusFilter(event.target.value)}
            >
              <option value="">{s.classes.allStatuses}</option>
              {STATUS_OPTIONS.map((option) => (
                <option key={option} value={option}>
                  {s.classes.statuses[option]}
                </option>
              ))}
            </select>
          </label>
          <label className={styles.field}>
            {s.classes.semesterFilterLabel}
            <select
              className="themed-select"
              value={semesterFilter}
              onChange={(event) => setSemesterFilter(event.target.value)}
              disabled={semesters.length === 0}
            >
              <option value="">{s.classes.allSemesters}</option>
              {semesters.map((semester) => (
                <option key={semester} value={semester}>
                  {semester}
                </option>
              ))}
            </select>
          </label>
          <div className={styles.fieldActions}>
            <button type="submit" className={styles.primaryBtn}>
              {s.apply}
            </button>
          </div>
        </form>

        {formOpen ? (
          <form
            className={styles.subtleCard}
            onSubmit={saveClass}
            aria-label={
              editingId ? s.classes.editHeading : s.classes.createHeading
            }
          >
            <h3>
              {editingId ? s.classes.editHeading : s.classes.createHeading}
            </h3>
            <div className={styles.formGrid}>
              <label className={styles.field}>
                {s.classes.name}
                <input
                  required
                  value={form.name}
                  onChange={(event) =>
                    setForm({ ...form, name: event.target.value })
                  }
                />
              </label>
              <label className={styles.field}>
                {s.classes.code}
                <input
                  value={form.code}
                  onChange={(event) =>
                    setForm({ ...form, code: event.target.value })
                  }
                />
              </label>
              <label className={styles.field}>
                {s.classes.lecturerName}
                <input
                  value={form.lecturerName}
                  onChange={(event) =>
                    setForm({ ...form, lecturerName: event.target.value })
                  }
                />
              </label>
              <label className={styles.field}>
                {s.classes.teachingAssistants}
                <input
                  value={form.teachingAssistants}
                  onChange={(event) =>
                    setForm({
                      ...form,
                      teachingAssistants: event.target.value,
                    })
                  }
                />
              </label>
              <label className={styles.field}>
                {s.classes.semester}
                <input
                  value={form.semester}
                  onChange={(event) =>
                    setForm({ ...form, semester: event.target.value })
                  }
                />
              </label>
              <label className={styles.field}>
                {s.classes.academicYear}
                <input
                  value={form.academicYear}
                  onChange={(event) =>
                    setForm({ ...form, academicYear: event.target.value })
                  }
                />
              </label>
              <label className={styles.field}>
                {s.classes.academicLevel}
                <input
                  type="number"
                  min={1}
                  max={10}
                  value={form.academicLevel}
                  onChange={(event) =>
                    setForm({ ...form, academicLevel: event.target.value })
                  }
                />
              </label>
              <label className={styles.field}>
                {s.classes.bylawsYear}
                <input
                  type="number"
                  min={1900}
                  max={2100}
                  value={form.bylawsYear}
                  onChange={(event) =>
                    setForm({ ...form, bylawsYear: event.target.value })
                  }
                />
              </label>
              <label className={styles.field}>
                {s.classes.status}
                <select
                  className="themed-select"
                  value={form.status}
                  onChange={(event) =>
                    setForm({
                      ...form,
                      status: event.target.value as AdminClassStatus,
                    })
                  }
                >
                  {STATUS_OPTIONS.map((option) => (
                    <option key={option} value={option}>
                      {s.classes.statuses[option]}
                    </option>
                  ))}
                </select>
              </label>
              <label className={`${styles.field} ${styles.wideField}`}>
                {s.classes.description}
                <textarea
                  rows={3}
                  value={form.description}
                  onChange={(event) =>
                    setForm({ ...form, description: event.target.value })
                  }
                />
              </label>
            </div>
            <div className={styles.formActions}>
              <button
                type="submit"
                className={styles.primaryBtn}
                disabled={busy}
              >
                {editingId ? s.classes.updateSubmit : s.classes.createSubmit}
              </button>
              <button
                type="button"
                className={styles.secondaryBtn}
                onClick={closeForm}
                disabled={busy}
              >
                {s.cancel}
              </button>
            </div>
          </form>
        ) : null}

        {feedback ? (
          <AdminFeedback tone="success">{feedback}</AdminFeedback>
        ) : null}
        {actionError ? (
          <AdminFeedback tone="error">{actionError}</AdminFeedback>
        ) : null}

        {status === "loading" ? (
          <AdminLoading label={s.loading} />
        ) : status === "error" ? (
          <AdminErrorState
            message={s.loadError}
            retryLabel={s.retry}
            onRetry={() =>
              void loadClasses(search.trim(), statusFilter, semesterFilter)
            }
          />
        ) : classes.length === 0 ? (
          <p className={styles.emptyText}>{s.classes.listEmpty}</p>
        ) : (
          <ul className={styles.itemList}>
            {classes.map((item) => (
              <li className={styles.itemCard} key={item.id}>
                <div className={styles.itemHead}>
                  <div>
                    <strong className={styles.itemTitle}>{item.name}</strong>
                    <span className={styles.itemMeta}>
                      {item.code ? `${item.code} · ` : ""}
                      {[item.lecturerName, item.semester, item.academicYear]
                        .filter(Boolean)
                        .join(" · ")}
                    </span>
                  </div>
                  <div className={styles.itemTags}>
                    <AdminBadge tone={STATUS_TONES[item.status]}>
                      {s.classes.statuses[item.status]}
                    </AdminBadge>
                  </div>
                </div>

                {item.description ? (
                  <p className={styles.bodyText}>{item.description}</p>
                ) : null}

                <ul className={styles.statRow}>
                  <li className={styles.statPill}>
                    {s.classes.members(item.memberCount)}
                  </li>
                  <li className={styles.statPill}>
                    {s.classes.pendingRequests(item.pendingRequestsCount)}
                  </li>
                  <li className={styles.statPill}>
                    {s.classes.resources(item.resourceCount)}
                  </li>
                  <li className={styles.statPill}>
                    {s.classes.schedules(item.scheduleCount)}
                  </li>
                  <li className={styles.statPill}>
                    {s.classes.events(item.eventCount)}
                  </li>
                </ul>

                <div className={styles.itemMetaRow}>
                  <strong>{s.classes.leadersHeading}:</strong>
                  {item.leaders.length === 0 ? (
                    <span>{s.classes.noLeaders}</span>
                  ) : (
                    item.leaders.map((leader) => (
                      <AdminBadge key={leader.userId} tone="info">
                        {leader.username} · {s.classes.roleOptions[leader.role]}
                      </AdminBadge>
                    ))
                  )}
                </div>

                <div className={styles.itemMetaRow}>
                  <span>
                    {s.users.joinedLabel}:{" "}
                    {formatAdminDateTime(item.createdAt, locale)}
                  </span>
                </div>

                <div className={styles.itemActions}>
                  <button
                    type="button"
                    className={styles.secondaryBtn}
                    onClick={() => openEdit(item)}
                  >
                    {s.edit}
                  </button>
                  <button
                    type="button"
                    className={styles.secondaryBtn}
                    onClick={() => {
                      setRoleCourseId(
                        roleCourseId === item.id ? null : item.id,
                      );
                      resetRolePanel();
                      setActionError(null);
                    }}
                  >
                    {s.classes.assignRole}
                  </button>
                </div>

                {roleCourseId === item.id ? (
                  <div className={styles.subtleCard}>
                    <h3>{s.classes.assignRoleHeading(item.name)}</h3>
                    <form
                      className={styles.toolbar}
                      onSubmit={handleUserSearch}
                    >
                      <label className={styles.field}>
                        {s.classes.userSearchLabel}
                        <input
                          type="search"
                          value={roleUserSearch}
                          placeholder={s.classes.userSearchPlaceholder}
                          onChange={(event) =>
                            setRoleUserSearch(event.target.value)
                          }
                        />
                      </label>
                      <div className={styles.fieldActions}>
                        <button
                          type="submit"
                          className={styles.secondaryBtn}
                          disabled={roleUserStatus === "loading"}
                        >
                          {s.classes.userSearchSubmit}
                        </button>
                      </div>
                    </form>

                    {roleUserStatus === "idle" ? (
                      <p className={styles.emptyText}>
                        {s.classes.userSearchPrompt}
                      </p>
                    ) : roleUserStatus === "loading" ? (
                      <AdminLoading label={s.loading} />
                    ) : roleUserStatus === "error" ? (
                      <AdminErrorState
                        message={s.classes.userSearchError}
                        retryLabel={s.retry}
                        onRetry={() => void runUserSearch(roleUserSearch)}
                      />
                    ) : roleUserResults.length === 0 ? (
                      <p className={styles.emptyText}>
                        {s.classes.userSearchEmpty}
                      </p>
                    ) : (
                      <ul
                        className={styles.userResultList}
                        aria-label={s.classes.userResultsLabel}
                      >
                        {roleUserResults.map((user) => {
                          const isSelected = selectedUser?.id === user.id;
                          return (
                            <li key={user.id}>
                              <button
                                type="button"
                                className={`${styles.secondaryBtn} ${styles.userResultBtn}${
                                  isSelected
                                    ? ` ${styles.userResultSelected}`
                                    : ""
                                }`}
                                aria-pressed={isSelected}
                                onClick={() => setSelectedUser(user)}
                              >
                                @{user.username} · {user.email}
                              </button>
                            </li>
                          );
                        })}
                      </ul>
                    )}

                    {selectedUser ? (
                      <div className={styles.itemMetaRow}>
                        <strong>{s.classes.selectedUserLabel}:</strong>
                        <AdminBadge tone="info">
                          @{selectedUser.username} · {selectedUser.email}
                        </AdminBadge>
                      </div>
                    ) : null}

                    <div className={styles.formGrid}>
                      <label className={styles.field}>
                        {s.classes.classRoleLabel}
                        <select
                          className="themed-select"
                          value={roleValue}
                          onChange={(event) =>
                            setRoleValue(event.target.value as ClassRole)
                          }
                        >
                          {ROLE_OPTIONS.map((option) => (
                            <option key={option} value={option}>
                              {s.classes.roleOptions[option]}
                            </option>
                          ))}
                        </select>
                      </label>
                      <label className={`${styles.field} ${styles.wideField}`}>
                        {s.classes.reasonLabel}
                        <input
                          value={roleReason}
                          onChange={(event) =>
                            setRoleReason(event.target.value)
                          }
                        />
                      </label>
                    </div>
                    <div className={styles.formActions}>
                      <button
                        type="button"
                        className={styles.primaryBtn}
                        disabled={busy || !selectedUser}
                        onClick={() => void assignRole(item)}
                      >
                        {s.classes.assignSubmit}
                      </button>
                      <button
                        type="button"
                        className={styles.secondaryBtn}
                        disabled={busy}
                        onClick={() => setRoleCourseId(null)}
                      >
                        {s.cancel}
                      </button>
                    </div>
                  </div>
                ) : null}
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  );
}
