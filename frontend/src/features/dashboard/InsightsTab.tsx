import type { SupportedLocale } from "../../config/env.config";
import type { DashboardOverviewDto } from "../../models/interfaces/dashboard.dto";
import { durationLabel, formatDateTime } from "./dashboardFormat";
import type { DashboardStrings } from "./dashboard.strings";
import {
  CourseHealthGrid,
  HealthBadge,
  RecommendationsList,
  StudyBars,
} from "./DashboardWidgets";
import styles from "./DashboardPage.module.css";

interface Props {
  readonly overview: DashboardOverviewDto;
  readonly locale: SupportedLocale;
  readonly s: DashboardStrings;
}

export function InsightsTab({ overview, locale, s }: Props) {
  return (
    <div className={styles.tabStack}>
      <section className={styles.panel} aria-labelledby="insights-heading">
        <div className={styles.panelHead}>
          <h2 id="insights-heading">{s.insights.heading}</h2>
        </div>
        <p className={styles.bodyText}>{s.insights.subtitle}</p>
        <div className={styles.insightBanner}>
          {(["high", "medium", "low"] as const).map((priority) => (
            <span
              key={priority}
              className={styles.priorityBadge}
              data-priority={priority}
            >
              {s.recommendationPriorities[priority]}
            </span>
          ))}
        </div>
        <RecommendationsList
          recommendations={overview.recommendations}
          locale={locale}
          s={s}
        />
      </section>

      <div className={styles.twoColumn}>
        <section
          className={styles.panel}
          aria-labelledby="insights-courses-heading"
        >
          <div className={styles.panelHead}>
            <h2 id="insights-courses-heading">
              {s.insights.courseReasonsHeading}
            </h2>
          </div>
          <ul className={styles.reasonList}>
            {overview.courses.map((course) => (
              <li key={course.id} className={styles.reasonItem}>
                <div className={styles.recommendationHead}>
                  <strong>{course.name}</strong>
                  <HealthBadge health={course.health} s={s} />
                </div>
                <p className={styles.recommendationText}>
                  {s.healthReasons[course.health]}
                </p>
                <p className={styles.recommendationBasis}>
                  {s.overview.progress}: {course.progressPercent}% ·{" "}
                  {s.overview.lectures(
                    course.lecturesOpened,
                    course.lecturesTotal,
                  )}{" "}
                  ·{" "}
                  {s.overview.assignments(
                    course.assignmentsDone,
                    course.assignmentsTotal,
                  )}
                  {course.nextDeadlineAt
                    ? ` · ${s.overview.nextDeadline}: ${formatDateTime(
                        course.nextDeadlineAt,
                        locale,
                      )}`
                    : ""}
                </p>
              </li>
            ))}
          </ul>
        </section>

        <section
          className={styles.panel}
          aria-labelledby="insights-study-heading"
        >
          <div className={styles.panelHead}>
            <h2 id="insights-study-heading">
              {s.insights.studyPatternHeading}
            </h2>
            <span className={styles.mutedText}>
              {durationLabel(overview.study.weekMinutes, locale)} /{" "}
              {durationLabel(overview.study.weeklyGoalMinutes, locale)}
            </span>
          </div>
          <StudyBars daily={overview.study.daily} locale={locale} s={s} />
          <p className={styles.bodyText}>
            {s.overview.streak(overview.study.streakDays)} ·{" "}
            {s.insights.activeDays(overview.study.activeDaysThisWeek)}
          </p>
        </section>
      </div>

      <section
        className={styles.panel}
        aria-labelledby="insights-rules-heading"
      >
        <div className={styles.panelHead}>
          <h2 id="insights-rules-heading">{s.insights.examRulesHeading}</h2>
        </div>
        <ul className={styles.reasonList}>
          {(["on_track", "needs_attention", "at_risk"] as const).map(
            (health) => (
              <li key={health} className={styles.reasonItem}>
                <HealthBadge health={health} s={s} />
                <p className={styles.recommendationText}>
                  {s.healthReasons[health]}
                </p>
              </li>
            ),
          )}
        </ul>
      </section>

      <section className={styles.panel}>
        <div className={styles.panelHead}>
          <h2>{s.overview.courseHealthHeading}</h2>
        </div>
        <CourseHealthGrid courses={overview.courses} locale={locale} s={s} />
      </section>
    </div>
  );
}
