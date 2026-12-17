import { FormEvent, useEffect, useState } from "react";
import type { SupportedLocale } from "../../../../config/env.config";
import { sanitizeHref } from "../../../../config/security.util";
import type {
  ClassmateHelpCategory,
  ClassmateHelpDto,
  OverviewScope,
  SheetLabDto,
} from "../../../../models/interfaces/resources.dto";
import { AppLink } from "../../../../routing/AppLink";
import { ResourcesApiService } from "../../../../services/ResourcesApiService";
import type { SectionStatus } from "./ContinueCard.view";
import {
  formatCategoryLabel,
  formatHelpStatusLabel,
  getOverviewCopy,
  shortResourcePrefix,
} from "./overviewI18n";
import styles from "./ResourceOverview.module.css";

interface Props {
  readonly status: SectionStatus;
  readonly items: ReadonlyArray<ClassmateHelpDto>;
  readonly pendingItems: ReadonlyArray<ClassmateHelpDto>;
  readonly canModerate: boolean;
  readonly scope: OverviewScope;
  readonly selectedCourseId: string;
  readonly locale: SupportedLocale;
  readonly service: ResourcesApiService;
  readonly onRefresh: () => void;
  readonly onRetry: () => void;
}

export function ClassmateHelp({
  status,
  items,
  pendingItems,
  canModerate,
  scope,
  selectedCourseId,
  locale,
  service,
  onRefresh,
  onRetry,
}: Props) {
  const copy = getOverviewCopy(locale);
  const [contributing, setContributing] = useState(false);
  const [assignments, setAssignments] = useState<ReadonlyArray<SheetLabDto>>(
    [],
  );
  const [loadingAssignments, setLoadingAssignments] = useState(false);
  const [resourceId, setResourceId] = useState("");
  const [category, setCategory] =
    useState<ClassmateHelpCategory>("explanation");
  const [title, setTitle] = useState("");
  const [body, setBody] = useState("");
  const [resourceUrl, setResourceUrl] = useState("");
  const [confirmed, setConfirmed] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState<{
    readonly kind: "ok" | "error";
    readonly text: string;
  } | null>(null);

  const [expandedId, setExpandedId] = useState<string | null>(null);
  const [voteOverrides, setVoteOverrides] = useState<
    Record<
      string,
      { readonly helpfulCount: number; readonly viewerHelped: boolean }
    >
  >({});
  const [votingId, setVotingId] = useState<string | null>(null);
  const [moderatingId, setModeratingId] = useState<string | null>(null);

  useEffect(() => {
    setVoteOverrides({});
  }, [items]);

  useEffect(() => {
    if (!contributing) return;
    let active = true;
    setLoadingAssignments(true);
    void service
      .getSheetsAndLabs(
        selectedCourseId
          ? { query: "", kind: "", courseId: selectedCourseId }
          : undefined,
      )
      .then((res) => {
        if (!active) return;
        setAssignments(res.items);
        if (res.items.length > 0 && !resourceId) {
          setResourceId(res.items[0].id);
        }
      })
      .catch(() => {
        if (active) setAssignments([]);
      })
      .finally(() => {
        if (active) setLoadingAssignments(false);
      });
    return () => {
      active = false;
    };
  }, [contributing, selectedCourseId, service, resourceId]);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (
      submitting ||
      !confirmed ||
      !resourceId ||
      !title.trim() ||
      !body.trim()
    ) {
      return;
    }
    setSubmitting(true);
    setFeedback(null);
    try {
      await service.submitClassmateHelp({
        resourceId,
        title: title.trim(),
        category,
        body: body.trim(),
        resourceUrl: resourceUrl.trim() || null,
        noGradedSolutionsConfirmed: confirmed,
      });
      setTitle("");
      setBody("");
      setResourceUrl("");
      setConfirmed(false);
      setContributing(false);
      setFeedback({ kind: "ok", text: copy.contributionSubmittedNotice });
      onRefresh();
    } catch {
      setFeedback({ kind: "error", text: copy.contributionFailedNotice });
    } finally {
      setSubmitting(false);
    }
  }

  async function handleToggleVote(item: ClassmateHelpDto) {
    if (votingId || item.status !== "approved") return;
    const current = voteOverrides[item.id] ?? {
      helpfulCount: item.helpfulCount,
      viewerHelped: item.viewerHelped,
    };
    setVotingId(item.id);
    try {
      const updated = current.viewerHelped
        ? await service.unvoteClassmateHelp(item.id)
        : await service.voteClassmateHelp(item.id);
      setVoteOverrides((prev) => ({
        ...prev,
        [item.id]: {
          helpfulCount: updated.helpfulCount,
          viewerHelped: updated.viewerHelped,
        },
      }));
    } catch {
      // Keep existing count unchanged if offline or unauthorized.
    } finally {
      setVotingId(null);
    }
  }

  async function handleModerate(
    helpId: string,
    decision: "approved" | "rejected",
  ) {
    if (moderatingId) return;
    setModeratingId(helpId);
    try {
      await service.moderateClassmateHelp(helpId, { status: decision });
      onRefresh();
    } catch {
      // Keep item visible so moderator can retry.
    } finally {
      setModeratingId(null);
    }
  }

  return (
    <section
      className={`${styles.card} ${styles.helpCard}`}
      aria-labelledby="resource-classmate-help"
    >
      <div className={styles.cardHeader}>
        <span className={styles.sectionIcon} aria-hidden="true">
          <svg
            width="18"
            height="18"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="2"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <circle cx="12" cy="8" r="4" />
            <path d="M5 20a7 7 0 0 1 14 0" />
          </svg>
        </span>
        <h2 id="resource-classmate-help">{copy.helpHeading}</h2>
      </div>

      <div className={styles.contributeBar}>
        <button
          type="button"
          className={styles.contributeToggle}
          aria-expanded={contributing}
          onClick={() => {
            setContributing((open) => !open);
            setFeedback(null);
          }}
        >
          {contributing ? copy.cancelContribute : copy.contributeButton}
        </button>
      </div>

      {feedback && (
        <p
          className={styles.feedbackNotice}
          data-kind={feedback.kind}
          role="status"
        >
          {feedback.text}
        </p>
      )}

      {contributing && (
        <form className={styles.contributeForm} onSubmit={handleSubmit}>
          <label className={styles.formField}>
            <span>{copy.linkedAssignmentLabel}</span>
            <select
              className="themed-select"
              required
              value={resourceId}
              disabled={loadingAssignments}
              onChange={(event) => setResourceId(event.target.value)}
            >
              <option value="">{copy.chooseAssignmentOption}</option>
              {assignments.map((assignment) => (
                <option key={assignment.id} value={assignment.id}>
                  {assignment.title} · {assignment.courseName}
                </option>
              ))}
            </select>
          </label>

          <label className={styles.formField}>
            <span>{copy.categoryLabel}</span>
            <select
              className="themed-select"
              value={category}
              onChange={(event) =>
                setCategory(event.target.value as ClassmateHelpCategory)
              }
            >
              <option value="explanation">
                {formatCategoryLabel("explanation", locale)}
              </option>
              <option value="similar-example">
                {formatCategoryLabel("similar-example", locale)}
              </option>
              <option value="common-mistakes">
                {formatCategoryLabel("common-mistakes", locale)}
              </option>
            </select>
          </label>

          <label className={styles.formField}>
            <span>{copy.helpTitleLabel}</span>
            <input
              type="text"
              required
              maxLength={160}
              value={title}
              placeholder={copy.helpTitlePlaceholder}
              onChange={(event) => setTitle(event.target.value)}
            />
          </label>

          <label className={styles.formField}>
            <span>{copy.helpBodyLabel}</span>
            <textarea
              required
              rows={3}
              maxLength={4000}
              value={body}
              placeholder={copy.helpBodyPlaceholder}
              onChange={(event) => setBody(event.target.value)}
            />
          </label>

          <label className={styles.formField}>
            <span>{copy.helpLinkLabel}</span>
            <input
              type="url"
              maxLength={2000}
              value={resourceUrl}
              placeholder={copy.helpLinkPlaceholder}
              onChange={(event) => setResourceUrl(event.target.value)}
            />
          </label>

          <label className={styles.checkboxField}>
            <input
              type="checkbox"
              required
              checked={confirmed}
              onChange={(event) => setConfirmed(event.target.checked)}
            />
            <span>{copy.noSolutionsConfirmLabel}</span>
          </label>

          <button
            type="submit"
            className={styles.submitHelpBtn}
            disabled={
              submitting ||
              !confirmed ||
              !resourceId ||
              !title.trim() ||
              !body.trim()
            }
          >
            {submitting ? copy.submittingContribution : copy.submitContribution}
          </button>
        </form>
      )}

      {canModerate && pendingItems.length > 0 && (
        <div className={styles.moderationBox}>
          <h3>{copy.pendingQueueHeading(pendingItems.length)}</h3>
          <ul className={styles.pendingList}>
            {pendingItems.map((pending) => (
              <li key={pending.id} className={styles.pendingRow}>
                <div className={styles.pendingText}>
                  <strong>{pending.title}</strong>
                  <small>
                    {pending.resourceTitle} · {pending.courseName} ·{" "}
                    {pending.authorName}
                  </small>
                  <p>{pending.body}</p>
                </div>
                <div className={styles.pendingActions}>
                  <button
                    type="button"
                    className={styles.approveBtn}
                    disabled={moderatingId === pending.id}
                    onClick={() => void handleModerate(pending.id, "approved")}
                  >
                    {copy.approveButton}
                  </button>
                  <button
                    type="button"
                    className={styles.rejectBtn}
                    disabled={moderatingId === pending.id}
                    onClick={() => void handleModerate(pending.id, "rejected")}
                  >
                    {copy.rejectButton}
                  </button>
                </div>
              </li>
            ))}
          </ul>
        </div>
      )}

      {status === "loading" ? (
        <div className={styles.stateBox} role="status">
          <div className={styles.skeletonBar} aria-hidden="true" />
          <p className={styles.empty}>{copy.helpLoading}</p>
        </div>
      ) : status === "error" ? (
        <div className={styles.errorState}>
          <p className={styles.empty}>{copy.helpError}</p>
          <button type="button" className={styles.retryBtn} onClick={onRetry}>
            {copy.retry}
          </button>
        </div>
      ) : items.length > 0 ? (
        <ul className={styles.list}>
          {items.map((item) => {
            const vote = voteOverrides[item.id] ?? {
              helpfulCount: item.helpfulCount,
              viewerHelped: item.viewerHelped,
            };
            const isExpanded = expandedId === item.id;
            const safeUrl = item.resourceUrl && sanitizeHref(item.resourceUrl);
            const assignmentPrefix = shortResourcePrefix({
              id: item.resourceId,
              kind: item.resourceKind,
              title: item.resourceTitle,
              courseName: item.courseName,
            });

            return (
              <li key={item.id} className={styles.helpRow}>
                <button
                  type="button"
                  className={styles.helpTitleBtn}
                  aria-expanded={isExpanded}
                  onClick={() =>
                    setExpandedId((prev) => (prev === item.id ? null : item.id))
                  }
                >
                  <strong>{item.title}</strong>
                  <span className={styles.chevron} aria-hidden="true">
                    ›
                  </span>
                </button>

                <small className={styles.helpMeta}>
                  {assignmentPrefix} · {item.courseName} · {item.authorName}
                  {item.status !== "approved" && (
                    <span
                      className={styles.helpStatusTag}
                      data-status={item.status}
                    >
                      {formatHelpStatusLabel(item.status, locale)}
                    </span>
                  )}
                </small>

                {isExpanded && (
                  <div className={styles.helpExpandedBody}>
                    <p>{item.body}</p>
                    {safeUrl && safeUrl !== "#" && (
                      <AppLink
                        href={safeUrl}
                        className={styles.helpExternalLink}
                      >
                        {copy.openReferenceLink} ↗
                      </AppLink>
                    )}
                  </div>
                )}

                <div className={styles.helpFooter}>
                  <span className={styles.categoryPill}>
                    {formatCategoryLabel(item.category, locale)}
                  </span>

                  {item.status === "approved" && (
                    <button
                      type="button"
                      className={styles.helpedBtn}
                      aria-pressed={vote.viewerHelped}
                      disabled={votingId === item.id}
                      onClick={() => void handleToggleVote(item)}
                    >
                      <span aria-hidden="true">✦</span>{" "}
                      {copy.helpedMeLabel(vote.helpfulCount)}
                    </button>
                  )}
                </div>
              </li>
            );
          })}
        </ul>
      ) : (
        <p className={styles.empty}>
          {scope === "mine" ? copy.helpMineEmpty : copy.helpEmpty}
        </p>
      )}
    </section>
  );
}
