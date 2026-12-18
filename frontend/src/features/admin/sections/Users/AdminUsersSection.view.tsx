import { useCallback, useState } from "react";
import type { SupportedLocale } from "../../../../config/env.config";
import type { AdminUserDto } from "../../../../models/interfaces/admin.dto";
import type { AdminApiService } from "../../../../services/AdminApiService";
import { adminErrorMessage, formatAdminDateTime } from "../../adminFormat";
import type { AdminStrings } from "../../admin.strings";
import {
  AdminBadge,
  AdminErrorState,
  AdminFeedback,
  AdminLoading,
} from "../../AdminShared";
import styles from "../../AdminPage.module.css";

interface Props {
  readonly service: AdminApiService;
  readonly locale: SupportedLocale;
  readonly s: AdminStrings;
}

export function AdminUsersSection({ service, locale, s }: Props) {
  const [users, setUsers] = useState<ReadonlyArray<AdminUserDto>>([]);
  const [status, setStatus] = useState<"idle" | "loading" | "ready" | "error">(
    "idle",
  );
  const [search, setSearch] = useState("");
  const [roleFilter, setRoleFilter] = useState<"" | "ADMIN">("");
  const [busyId, setBusyId] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const loadUsers = useCallback(
    async (q: string, role: "" | "ADMIN") => {
      const query = q.trim();
      if (!query && !role) {
        setUsers([]);
        setActionError(null);
        setStatus("idle");
        return;
      }
      setStatus("loading");
      setActionError(null);
      try {
        const response = await service.listUsers({
          q: query || undefined,
          role: role || undefined,
        });
        setUsers(response.items);
        setStatus("ready");
      } catch {
        setStatus("error");
      }
    },
    [service],
  );

  function handleSearch(event: React.FormEvent) {
    event.preventDefault();
    setFeedback(null);
    void loadUsers(search, roleFilter);
  }

  async function updateRoles(user: AdminUserDto, role: "ADMIN" | "STUDENT") {
    const hasRole = user.roleCodes.includes(role);
    const nextRoles = hasRole
      ? user.roleCodes.filter((code) => code !== role)
      : [...user.roleCodes, role];
    if (nextRoles.length === 0) {
      setActionError(s.users.rolesRequired);
      setFeedback(null);
      return;
    }
    setBusyId(user.id);
    setActionError(null);
    setFeedback(null);
    try {
      const updated = await service.updateUserRoles(user.id, nextRoles);
      setUsers((current) =>
        current.map((item) => (item.id === user.id ? updated : item)),
      );
      setFeedback(s.users.rolesUpdated(updated.username || user.username));
    } catch (error) {
      setActionError(adminErrorMessage(error, s.actionError));
    } finally {
      setBusyId(null);
    }
  }

  async function resetMfa(user: AdminUserDto) {
    setBusyId(user.id);
    setActionError(null);
    setFeedback(null);
    try {
      const updated = await service.resetUserMfa(user.id);
      setUsers((current) =>
        current.map((item) => (item.id === user.id ? updated : item)),
      );
      setFeedback(s.users.mfaReset(updated.username || user.username));
    } catch (error) {
      setActionError(adminErrorMessage(error, s.actionError));
    } finally {
      setBusyId(null);
    }
  }

  const mfaLabel = (statusValue: AdminUserDto["mfaStatus"]) =>
    statusValue === "ACTIVE"
      ? s.users.mfaActive
      : statusValue === "PENDING"
        ? s.users.mfaPending
        : s.users.mfaOff;

  return (
    <div className={styles.tabStack}>
      <section className={styles.panel} aria-labelledby="admin-users-heading">
        <div className={styles.panelHead}>
          <div>
            <h2 id="admin-users-heading">{s.users.heading}</h2>
            <p className={styles.panelDescription}>{s.users.subtitle}</p>
          </div>
        </div>

        <form className={styles.toolbar} onSubmit={handleSearch}>
          <label className={styles.field}>
            {s.users.searchLabel}
            <input
              type="search"
              value={search}
              placeholder={s.users.searchPlaceholder}
              onChange={(event) => setSearch(event.target.value)}
            />
          </label>
          <label className={styles.field}>
            {s.users.roleFilterLabel}
            <select
              className="themed-select"
              value={roleFilter}
              onChange={(event) =>
                setRoleFilter(event.target.value as "" | "ADMIN")
              }
            >
              <option value="">{s.users.roleFilterPlaceholder}</option>
              <option value="ADMIN">{s.users.adminFilter}</option>
            </select>
          </label>
          <div className={styles.fieldActions}>
            <button type="submit" className={styles.primaryBtn}>
              {s.apply}
            </button>
          </div>
        </form>

        {feedback ? (
          <AdminFeedback tone="success">{feedback}</AdminFeedback>
        ) : null}
        {actionError ? (
          <AdminFeedback tone="error">{actionError}</AdminFeedback>
        ) : null}

        {status === "idle" ? (
          <p className={styles.emptyText}>{s.users.searchPrompt}</p>
        ) : status === "loading" ? (
          <AdminLoading label={s.loading} />
        ) : status === "error" ? (
          <AdminErrorState
            message={s.loadError}
            retryLabel={s.retry}
            onRetry={() => void loadUsers(search, roleFilter)}
          />
        ) : users.length === 0 ? (
          <p className={styles.emptyText}>{s.users.listEmpty}</p>
        ) : (
          <ul className={styles.itemList}>
            {users.map((user) => {
              const isAdmin = user.roleCodes.includes("ADMIN");
              const isStudent = user.roleCodes.includes("STUDENT");
              const busy = busyId === user.id;
              return (
                <li className={styles.itemCard} key={user.id}>
                  <div className={styles.itemHead}>
                    <div>
                      <strong className={styles.itemTitle}>
                        @{user.username || s.users.noUsername}
                      </strong>
                      <span className={styles.itemMeta}>{user.email}</span>
                    </div>
                    <div className={styles.itemTags}>
                      {user.roleCodes.map((code) => (
                        <AdminBadge
                          key={code}
                          tone={code === "ADMIN" ? "warning" : "info"}
                        >
                          {code === "ADMIN"
                            ? s.users.adminRole
                            : code === "STUDENT"
                              ? s.users.studentRole
                              : code}
                        </AdminBadge>
                      ))}
                      <AdminBadge
                        tone={
                          user.mfaStatus === "ACTIVE"
                            ? "success"
                            : user.mfaStatus === "PENDING"
                              ? "warning"
                              : "neutral"
                        }
                      >
                        {mfaLabel(user.mfaStatus)}
                      </AdminBadge>
                    </div>
                  </div>

                  <div className={styles.itemMetaRow}>
                    <span>
                      {s.users.joinedLabel}:{" "}
                      {formatAdminDateTime(user.createdAt, locale)}
                    </span>
                    <span>
                      {s.users.enrolledClasses(user.enrolledCoursesCount)}
                    </span>
                    {user.hasPassword ? (
                      <AdminBadge tone="neutral">
                        {s.users.passwordAuth}
                      </AdminBadge>
                    ) : null}
                    {user.hasGoogle ? (
                      <AdminBadge tone="neutral">
                        {s.users.googleAuth}
                      </AdminBadge>
                    ) : null}
                  </div>

                  <div className={styles.itemActions}>
                    <button
                      type="button"
                      className={
                        isAdmin ? styles.secondaryBtn : styles.primaryBtn
                      }
                      disabled={busy}
                      onClick={() => void updateRoles(user, "ADMIN")}
                    >
                      {isAdmin ? s.users.removeAdmin : s.users.makeAdmin}
                    </button>
                    <button
                      type="button"
                      className={styles.secondaryBtn}
                      disabled={busy}
                      onClick={() => void updateRoles(user, "STUDENT")}
                    >
                      {isStudent ? s.users.removeStudent : s.users.addStudent}
                    </button>
                    {user.mfaStatus !== "NONE" ? (
                      <button
                        type="button"
                        className={styles.dangerBtn}
                        disabled={busy}
                        onClick={() => void resetMfa(user)}
                      >
                        {s.users.resetMfa}
                      </button>
                    ) : null}
                  </div>
                </li>
              );
            })}
          </ul>
        )}
      </section>
    </div>
  );
}
