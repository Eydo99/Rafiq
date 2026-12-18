import { Link } from "react-router-dom";
import type { SupportedLocale } from "../../config/env.config";
import type {
  CalendarEventDto,
  CourseHealthDto,
  DailyStudyDto,
  RecommendationDto,
} from "../../models/interfaces/dashboard.dto";
import {
  durationLabel,
  eventTypeLabel,
  formatDateTime,
  formatDayNumber,
  formatLongDate,
  formatRecommendation,
  formatTime,
  formatWeekday,
  parseDateKey,
  recommendationKindLabel,
  safeInternalHref,
} from "./dashboardFormat";
import type { DashboardStrings } from "./dashboard.strings";
import styles from "./DashboardPage.module.css";

export function DashboardLink({
  href,
  className,
  children,
}: {
  readonly href: string | null | undefined;
  readonly className?: string;
  readonly children: React.ReactNode;
}) {
  const internal = safeInternalHref(href);
  if (!internal) {
    return (
      <span className={className} aria-disabled="true">
        {children}
      </span>
    );
  }
  return (
    <Link className={className} to={internal}>
      {children}
    </Link>
  );
}

export function TypeBadge({
  type,
  s,
}: {
  readonly type: string;
  readonly s: DashboardStrings;
}) {
  return (
    <span className={styles.typeBadge} data-type={type}>
      {eventTypeLabel(type, s)}
    </span>
  );
}

export function HealthBadge({
  health,
  s,
}: {
  readonly health: CourseHealthDto["health"];
  readonly s: DashboardStrings;
}) {
  return (
    <span className={styles.healthBadge} data-health={health}>
      {s.health[health]}
    </span>
  );
}

export function StudyBars({
  daily,
  locale,
  s,
}: {
  readonly daily: ReadonlyArray<DailyStudyDto>;
  readonly locale: SupportedLocale;
  readonly s: DashboardStrings;
}) {
  const max = Math.max(1, ...daily.map((day) => day.minutes));
  return (
    <div
      className={styles.studyBars}
      role="img"
      aria-label={s.overview.studyHeading}
    >
      {daily.map((day) => {
        const date = parseDateKey(day.date);
        const height = Math.max(4, Math.round((day.minutes / max) * 100));
        return (
          <div className={styles.studyBarColumn} key={day.date}>
            <span className={styles.studyBarValue}>
              {day.minutes > 0 ? durationLabel(day.minutes, locale) : "—"}
            </span>
            <div className={styles.studyBarTrack}>
              <span
                className={styles.studyBarFill}
                style={{ blockSize: `${height}%` }}
                title={`${formatLongDate(date, locale)}: ${durationLabel(day.minutes, locale)}`}
              />
            </div>
            <span className={styles.studyBarLabel}>
              {formatWeekday(date, locale)}
            </span>
            <span className={styles.studyBarDate}>{formatDayNumber(date)}</span>
          </div>
        );
      })}
    </div>
  );
}

export function EventRow({
  event,
  locale,
  s,
  showDate = true,
}: {
  readonly event: CalendarEventDto;
  readonly locale: SupportedLocale;
  readonly s: DashboardStrings;
  readonly showDate?: boolean;
}) {
  const when = showDate
    ? formatDateTime(event.startsAt, locale)
    : event.endsAt
      ? `${formatTime(event.startsAt, locale)} – ${formatTime(event.endsAt, locale)}`
      : formatTime(event.startsAt, locale);
  return (
    <li className={styles.eventRow} data-type={event.type}>
      <div className={styles.eventRowMain}>
        <div className={styles.eventRowTop}>
          <TypeBadge type={event.type} s={s} />
          <span className={styles.eventMeta}>
            {event.courseCode ?? event.courseName ?? ""}
          </span>
        </div>
        <strong className={styles.eventTitleText}>{event.title}</strong>
        <div className={styles.eventMetaRow}>
          <span>{when}</span>
          {event.location ? <span>{event.location}</span> : null}
          <span>{s.eventStatuses[event.status] ?? event.status}</span>
        </div>
      </div>
      {event.href ? (
        <DashboardLink href={event.href} className={styles.inlineLink}>
          {s.overview.openClass}
        </DashboardLink>
      ) : null}
    </li>
  );
}

export function EventList({
  events,
  locale,
  s,
  empty,
  showDate = true,
}: {
  readonly events: ReadonlyArray<CalendarEventDto>;
  readonly locale: SupportedLocale;
  readonly s: DashboardStrings;
  readonly empty: string;
  readonly showDate?: boolean;
}) {
  if (events.length === 0) {
    return <p className={styles.emptyText}>{empty}</p>;
  }
  return (
    <ul className={styles.eventList}>
      {events.map((event) => (
        <EventRow
          key={event.id}
          event={event}
          locale={locale}
          s={s}
          showDate={showDate}
        />
      ))}
    </ul>
  );
}

export function RecommendationsList({
  recommendations,
  locale,
  s,
  limit,
}: {
  readonly recommendations: ReadonlyArray<RecommendationDto>;
  readonly locale: SupportedLocale;
  readonly s: DashboardStrings;
  readonly limit?: number;
}) {
  const visible = limit ? recommendations.slice(0, limit) : recommendations;
  if (visible.length === 0) {
    return <p className={styles.emptyText}>{s.overview.noRecommendations}</p>;
  }
  return (
    <ul className={styles.recommendationList}>
      {visible.map((recommendation) => (
        <li
          className={styles.recommendationItem}
          key={recommendation.id}
          data-priority={recommendation.priority}
        >
          <div className={styles.recommendationHead}>
            <div className={styles.recommendationBadges}>
              <span
                className={styles.priorityBadge}
                data-priority={recommendation.priority}
              >
                {s.recommendationPriorities[recommendation.priority]}
              </span>
              <span className={styles.recommendationKind}>
                {recommendationKindLabel(recommendation.kind, s)}
              </span>
            </div>
            <DashboardLink
              href={recommendation.href}
              className={styles.inlineLink}
            >
              {s.overview.openClass}
            </DashboardLink>
          </div>
          <p className={styles.recommendationText}>
            {formatRecommendation(recommendation, s, locale)}
          </p>
          <p className={styles.recommendationBasis}>
            <strong>{s.insights.basisLabel}:</strong>{" "}
            {recommendation.courseName ? `${recommendation.courseName} · ` : ""}
            {recommendation.dueAt
              ? formatDateTime(recommendation.dueAt, locale)
              : recommendation.date
                ? formatLongDate(recommendation.date, locale)
                : (s.recommendationKinds[recommendation.kind] ?? "")}
          </p>
        </li>
      ))}
    </ul>
  );
}

export function CourseHealthGrid({
  courses,
  locale,
  s,
}: {
  readonly courses: ReadonlyArray<CourseHealthDto>;
  readonly locale: SupportedLocale;
  readonly s: DashboardStrings;
}) {
  if (courses.length === 0) {
    return <p className={styles.emptyText}>{s.overview.noCourses}</p>;
  }
  return (
    <div className={styles.courseGrid}>
      {courses.map((course) => (
        <article className={styles.courseCard} key={course.id}>
          <div className={styles.courseCardHead}>
            <div>
              <h3>{course.name}</h3>
              {course.code ? (
                <span className={styles.courseCode}>{course.code}</span>
              ) : null}
            </div>
            <HealthBadge health={course.health} s={s} />
          </div>
          <div className={styles.progressWrap}>
            <div className={styles.progressLabelRow}>
              <span>{s.overview.progress}</span>
              <strong>{course.progressPercent}%</strong>
            </div>
            <div
              className={styles.progressTrack}
              role="progressbar"
              aria-valuemin={0}
              aria-valuemax={100}
              aria-valuenow={course.progressPercent}
              aria-label={`${s.overview.progress}: ${course.name}`}
            >
              <span
                className={styles.progressFill}
                data-health={course.health}
                style={{ inlineSize: `${course.progressPercent}%` }}
              />
            </div>
          </div>
          <dl className={styles.courseStats}>
            <div>
              <dt>{s.types.lecture}</dt>
              <dd>
                {s.overview.lectures(
                  course.lecturesOpened,
                  course.lecturesTotal,
                )}
              </dd>
            </div>
            <div>
              <dt>{s.types.assignment}</dt>
              <dd>
                {s.overview.assignments(
                  course.assignmentsDone,
                  course.assignmentsTotal,
                )}
              </dd>
            </div>
            <div>
              <dt>{s.overview.nextDeadline}</dt>
              <dd>
                {course.nextDeadlineAt
                  ? `${course.nextDeadlineTitle ?? ""} · ${formatDateTime(
                      course.nextDeadlineAt,
                      locale,
                    )}`
                  : s.overview.noDeadline}
              </dd>
            </div>
          </dl>
          <div className={styles.courseActions}>
            <Link
              className={styles.secondaryBtn}
              to={`/classes/${encodeURIComponent(course.id)}`}
            >
              {s.overview.openClass}
            </Link>
            {course.canManage ? (
              <Link className={styles.primaryBtn} to={`/dashboard?tab=manage`}>
                {s.overview.manageClass}
              </Link>
            ) : null}
          </div>
        </article>
      ))}
    </div>
  );
}
