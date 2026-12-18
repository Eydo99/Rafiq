import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import type { SupportedLocale } from "../../config/env.config";
import type { DashboardOverviewDto } from "../../models/interfaces/dashboard.dto";
import type { DashboardApiService } from "../../services/DashboardApiService";
import { durationLabel, formatLongDate } from "./dashboardFormat";
import type { DashboardStrings } from "./dashboard.strings";
import {
  CourseHealthGrid,
  DashboardLink,
  EventList,
  RecommendationsList,
  StudyBars,
} from "./DashboardWidgets";
import styles from "./DashboardPage.module.css";

interface Props {
  readonly overview: DashboardOverviewDto;
  readonly service: DashboardApiService;
  readonly locale: SupportedLocale;
  readonly s: DashboardStrings;
  readonly onRefresh: () => Promise<void> | void;
}

export function OverviewTab({
  overview,
  service,
  locale,
  s,
  onRefresh,
}: Props) {
  const [goalInput, setGoalInput] = useState(
    String(overview.study.weeklyGoalMinutes),
  );
  const [goalBusy, setGoalBusy] = useState(false);
  const [goalMessage, setGoalMessage] = useState<string | null>(null);
  const [goalError, setGoalError] = useState<string | null>(null);

  useEffect(() => {
    setGoalInput(String(overview.study.weeklyGoalMinutes));
  }, [overview.study.weeklyGoalMinutes]);

  async function saveGoal(event: React.FormEvent) {
    event.preventDefault();
    const minutes = Number(goalInput);
    if (!Number.isInteger(minutes) || minutes < 0 || minutes > 10080) {
      setGoalError(s.overview.goalError);
      setGoalMessage(null);
      return;
    }
    setGoalBusy(true);
    setGoalError(null);
    setGoalMessage(null);
    try {
      await service.updateStudyGoal(minutes);
      setGoalMessage(s.overview.goalSaved);
      await onRefresh();
    } catch {
      setGoalError(s.overview.goalError);
    } finally {
      setGoalBusy(false);
    }
  }

  const goalPercent =
    overview.study.weeklyGoalMinutes > 0
      ? Math.min(
          100,
          Math.round(
            (overview.study.weekMinutes / overview.study.weeklyGoalMinutes) *
              100,
          ),
        )
      : 0;

  const summaryCards: ReadonlyArray<{
    readonly label: string;
    readonly value: string | number;
  }> = [
    {
      label: s.overview.summaryStudy,
      value: durationLabel(overview.weeklySummary.studyMinutes, locale),
    },
    {
      label: s.overview.summaryPrevious,
      value: durationLabel(overview.weeklySummary.previousStudyMinutes, locale),
    },
    {
      label: s.overview.summarySessions,
      value: overview.weeklySummary.sessions,
    },
    {
      label: s.overview.summaryTasks,
      value: overview.weeklySummary.tasksCompleted,
    },
    {
      label: s.overview.summaryAssignments,
      value: overview.weeklySummary.assignmentsSubmitted,
    },
    {
      label: s.overview.summaryActivity,
      value: overview.weeklySummary.activityCount,
    },
  ];

  return (
    <div className={styles.tabStack}>
      <section
        aria-labelledby="study-overview-heading"
        className={styles.panel}
      >
        <div className={styles.panelHead}>
          <h2 id="study-overview-heading">{s.overview.studyHeading}</h2>
          <span className={styles.mutedText}>
            {s.overview.sessionsThisWeek(overview.study.sessionsThisWeek)}
          </span>
        </div>
        <div className={styles.studySummaryRow}>
          <div className={styles.metricCard}>
            <span>{s.overview.today}</span>
            <strong>
              {durationLabel(overview.study.todayMinutes, locale)}
            </strong>
          </div>
          <div className={styles.metricCard}>
            <span>{s.overview.thisWeek}</span>
            <strong>{durationLabel(overview.study.weekMinutes, locale)}</strong>
          </div>
          <div className={styles.metricCard}>
            <span>{s.overview.goal}</span>
            <strong>
              {durationLabel(overview.study.weeklyGoalMinutes, locale)}
            </strong>
          </div>
          <div className={styles.metricCard}>
            <span>{s.overview.streak(overview.study.streakDays)}</span>
            <strong>
              {s.insights.activeDays(overview.study.activeDaysThisWeek)}
            </strong>
          </div>
        </div>
        <div className={styles.goalProgress}>
          <div
            className={styles.progressTrack}
            role="progressbar"
            aria-valuemin={0}
            aria-valuemax={100}
            aria-valuenow={goalPercent}
            aria-label={s.overview.weeklyGoalLabel}
          >
            <span
              className={styles.progressFill}
              data-health="on_track"
              style={{ inlineSize: `${goalPercent}%` }}
            />
          </div>
        </div>
        <StudyBars daily={overview.study.daily} locale={locale} s={s} />
        <form className={styles.inlineForm} onSubmit={saveGoal}>
          <label className={styles.field}>
            <span>{s.overview.weeklyGoalLabel}</span>
            <input
              type="number"
              min={0}
              max={10080}
              step={5}
              value={goalInput}
              onChange={(event) => setGoalInput(event.target.value)}
            />
          </label>
          <button
            className={styles.primaryBtn}
            type="submit"
            disabled={goalBusy}
          >
            {s.overview.saveGoal}
          </button>
          {goalMessage ? (
            <p className={styles.successText} role="status">
              {goalMessage}
            </p>
          ) : null}
          {goalError ? (
            <p className={styles.errorText} role="alert">
              {goalError}
            </p>
          ) : null}
        </form>
      </section>

      <section aria-labelledby="course-health-heading" className={styles.panel}>
        <div className={styles.panelHead}>
          <h2 id="course-health-heading">{s.overview.courseHealthHeading}</h2>
        </div>
        <CourseHealthGrid courses={overview.courses} locale={locale} s={s} />
      </section>

      <section aria-labelledby="briefing-heading" className={styles.panel}>
        <div className={styles.panelHead}>
          <h2 id="briefing-heading">{s.overview.briefingHeading}</h2>
        </div>
        <div className={styles.briefingGrid}>
          <div className={styles.briefingCard}>
            <h3>{s.overview.todayLectures}</h3>
            <EventList
              events={overview.briefing.todayLectures}
              locale={locale}
              s={s}
              empty={s.overview.noBriefing}
              showDate={false}
            />
          </div>
          <div className={styles.briefingCard}>
            <h3>{s.overview.dueToday}</h3>
            <EventList
              events={overview.briefing.dueToday}
              locale={locale}
              s={s}
              empty={s.overview.noBriefing}
              showDate={false}
            />
          </div>
          <div className={styles.briefingCard}>
            <h3>{s.overview.upcomingDeadlines}</h3>
            <EventList
              events={overview.briefing.upcomingDeadlines}
              locale={locale}
              s={s}
              empty={s.overview.noUpcoming}
            />
          </div>
          <div className={styles.briefingCard}>
            <h3>{s.overview.plannedSessions}</h3>
            <EventList
              events={overview.briefing.plannedSessions}
              locale={locale}
              s={s}
              empty={s.overview.noUpcoming}
            />
          </div>
        </div>
      </section>

      <div className={styles.twoColumn}>
        <section
          aria-labelledby="recommendations-heading"
          className={styles.panel}
        >
          <div className={styles.panelHead}>
            <h2 id="recommendations-heading">
              {s.overview.recommendationsHeading}
            </h2>
            <Link className={styles.inlineLink} to="/dashboard?tab=insights">
              {s.overview.viewAllInsights}
            </Link>
          </div>
          <RecommendationsList
            recommendations={overview.recommendations}
            locale={locale}
            s={s}
            limit={3}
          />
        </section>

        <section
          aria-labelledby="weekly-summary-heading"
          className={styles.panel}
        >
          <div className={styles.panelHead}>
            <h2 id="weekly-summary-heading">
              {s.overview.weeklySummaryHeading}
            </h2>
          </div>
          <dl className={styles.summaryGrid}>
            {summaryCards.map((card) => (
              <div key={card.label}>
                <dt>{card.label}</dt>
                <dd>{card.value}</dd>
              </div>
            ))}
          </dl>
        </section>
      </div>

      <div className={styles.twoColumn}>
        <section aria-labelledby="upcoming-heading" className={styles.panel}>
          <div className={styles.panelHead}>
            <h2 id="upcoming-heading">{s.overview.upcomingHeading}</h2>
          </div>
          <EventList
            events={overview.upcoming.slice(0, 8)}
            locale={locale}
            s={s}
            empty={s.overview.noUpcoming}
          />
        </section>

        <section
          aria-labelledby="recent-activity-heading"
          className={styles.panel}
        >
          <div className={styles.panelHead}>
            <h2 id="recent-activity-heading">
              {s.overview.recentActivityHeading}
            </h2>
          </div>
          {overview.recentActivity.length === 0 ? (
            <p className={styles.emptyText}>{s.overview.noActivity}</p>
          ) : (
            <ul className={styles.activityList}>
              {overview.recentActivity.map((item) => (
                <li key={item.id} className={styles.activityItem}>
                  <div>
                    <strong>{item.title}</strong>
                    <span className={styles.mutedText}>
                      {item.courseName ? `${item.courseName} · ` : ""}
                      {formatLongDate(item.occurredAt, locale)}
                    </span>
                  </div>
                  <DashboardLink href={item.href} className={styles.inlineLink}>
                    {s.overview.openClass}
                  </DashboardLink>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>
    </div>
  );
}
