import { useCallback, useEffect, useState } from "react";
import type { ClassMemberDto } from "../../models/interfaces/classes.dto";
import type { ClassesApiService } from "../../services/ClassesApiService";
import type { DashboardStrings } from "./dashboard.strings";
import styles from "./DashboardPage.module.css";

interface Props {
  readonly service: ClassesApiService;
  readonly courseId: string;
  readonly s: DashboardStrings;
}

export function ClassMembersPanel({ service, courseId, s }: Props) {
  const [members, setMembers] = useState<ReadonlyArray<ClassMemberDto>>([]);
  const [candidates, setCandidates] = useState<ReadonlyArray<ClassMemberDto>>(
    [],
  );
  const [query, setQuery] = useState("");
  const [canManage, setCanManage] = useState(false);
  const [canManagePeople, setCanManagePeople] = useState(false);
  const [status, setStatus] = useState<"loading" | "ready" | "error">(
    "loading",
  );
  const [busyId, setBusyId] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadMembers = useCallback(async () => {
    if (!courseId) {
      setMembers([]);
      setCanManage(false);
      setCanManagePeople(false);
      setStatus("ready");
      return;
    }
    setStatus("loading");
    setError(null);
    try {
      const response = await service.listClassMembers(courseId);
      setMembers(response.items);
      setCanManage(response.canManage);
      setCanManagePeople(response.canManagePeople);
      setStatus("ready");
    } catch {
      setStatus("error");
    }
  }, [courseId, service]);

  useEffect(() => {
    setCandidates([]);
    setQuery("");
    setFeedback(null);
    void loadMembers();
  }, [loadMembers]);

  async function search(event: React.FormEvent) {
    event.preventDefault();
    if (query.trim().length < 2) {
      setCandidates([]);
      return;
    }
    setError(null);
    try {
      const response = await service.searchAvailableStudents(
        courseId,
        query.trim(),
      );
      setCandidates(response.items);
    } catch {
      setError(s.manage.memberActionError);
    }
  }

  async function updateMember(
    member: ClassMemberDto,
    action: "add" | "remove" | "moderator" | "student",
  ) {
    if (busyId) return;
    setBusyId(member.userId);
    setFeedback(null);
    setError(null);
    try {
      const response =
        action === "add"
          ? await service.addClassMember(courseId, member.userId)
          : action === "remove"
            ? await service.removeClassStudent(courseId, member.userId)
            : action === "moderator"
              ? await service.makeClassModerator(courseId, member.userId)
              : await service.makeClassStudent(courseId, member.userId);
      setMembers(response.items);
      setCandidates((current) =>
        action === "add"
          ? current.filter((item) => item.userId !== member.userId)
          : current,
      );
      setFeedback(
        action === "add"
          ? s.manage.memberAdded(member.username)
          : action === "remove"
            ? s.manage.memberRemoved(member.username)
            : action === "moderator"
              ? s.manage.moderatorMade(member.username)
              : s.manage.moderatorRemoved(member.username),
      );
    } catch {
      setError(s.manage.memberActionError);
    } finally {
      setBusyId(null);
    }
  }

  if (status === "ready" && !canManage) return null;

  return (
    <section className={styles.panel} aria-labelledby="manage-members-heading">
      <div className={styles.panelHead}>
        <div>
          <h2 id="manage-members-heading">{s.manage.membersHeading}</h2>
          <p className={styles.bodyText}>{s.manage.membersSubtitle}</p>
        </div>
      </div>
      {feedback ? (
        <p className={styles.successText} role="status">
          {feedback}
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
        <p className={styles.errorText} role="alert">
          {s.manage.membersLoadError}
        </p>
      ) : (
        <>
          {canManagePeople ? (
            <>
              <form className={styles.entityForm} onSubmit={search}>
                <label className={styles.field}>
                  <span>{s.manage.memberSearchLabel}</span>
                  <input
                    value={query}
                    placeholder={s.manage.memberSearchPlaceholder}
                    onChange={(event) => setQuery(event.target.value)}
                  />
                </label>
                <div className={styles.formActions}>
                  <button type="submit" className={styles.secondaryBtn}>
                    {s.manage.searchStudents}
                  </button>
                </div>
              </form>
              {candidates.length > 0 ? (
                <ul className={styles.entityList}>
                  {candidates.map((member) => (
                    <li key={member.userId} className={styles.entityItem}>
                      <strong>@{member.username}</strong>
                      <button
                        type="button"
                        className={styles.primaryBtn}
                        disabled={busyId !== null}
                        onClick={() => void updateMember(member, "add")}
                      >
                        {s.manage.addStudent}
                      </button>
                    </li>
                  ))}
                </ul>
              ) : query.trim().length >= 2 ? (
                <p className={styles.emptyText}>{s.manage.noStudentsFound}</p>
              ) : null}
            </>
          ) : null}
          {members.length === 0 ? (
            <p className={styles.emptyText}>{s.manage.membersEmpty}</p>
          ) : (
            <ul className={styles.entityList}>
              {members.map((member) => (
                <li key={member.userId} className={styles.entityItem}>
                  <div className={styles.entityInfo}>
                    <strong>@{member.username}</strong>
                    <span className={styles.mutedText}>
                      {member.classRole === "LEADER"
                        ? s.manage.leaderRole
                        : member.classRole === "MODERATOR"
                          ? s.manage.moderatorRole
                          : s.manage.studentRole}
                    </span>
                  </div>
                  {member.classRole === "STUDENT" ? (
                    <div className={styles.itemActions}>
                      {canManagePeople ? (
                        <button
                          type="button"
                          className={styles.secondaryBtn}
                          disabled={busyId !== null}
                          onClick={() => void updateMember(member, "moderator")}
                        >
                          {s.manage.makeModerator}
                        </button>
                      ) : null}
                      {canManagePeople ? (
                        <button
                          type="button"
                          className={styles.dangerBtn}
                          disabled={busyId !== null}
                          onClick={() => void updateMember(member, "remove")}
                        >
                          {s.manage.removeStudent}
                        </button>
                      ) : null}
                    </div>
                  ) : null}
                  {member.classRole === "MODERATOR" && canManagePeople ? (
                    <button
                      type="button"
                      className={styles.secondaryBtn}
                      disabled={busyId !== null}
                      onClick={() => void updateMember(member, "student")}
                    >
                      {s.manage.makeStudent}
                    </button>
                  ) : null}
                </li>
              ))}
            </ul>
          )}
        </>
      )}
    </section>
  );
}
