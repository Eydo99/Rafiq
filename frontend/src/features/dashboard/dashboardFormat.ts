import type { SupportedLocale } from "../../config/env.config";
import type {
  CalendarEventType,
  RecommendationDto,
} from "../../models/interfaces/dashboard.dto";
import type { DashboardStrings } from "./dashboard.strings";

const WEEK_START = 1; // Monday

function intlLocale(locale: SupportedLocale): string {
  return locale === "ar" ? "ar-EG-u-nu-latn" : "en-GB";
}

function asDate(value: string | Date | null | undefined): Date | null {
  if (!value) return null;
  const date = value instanceof Date ? value : new Date(value);
  return Number.isNaN(date.getTime()) ? null : date;
}

export function formatLongDate(
  value: string | Date | null | undefined,
  locale: SupportedLocale,
): string {
  const date = asDate(value);
  if (!date) return "—";
  return new Intl.DateTimeFormat(intlLocale(locale), {
    dateStyle: "medium",
  }).format(date);
}

export function formatDateTime(
  value: string | Date | null | undefined,
  locale: SupportedLocale,
  withTime = true,
): string {
  const date = asDate(value);
  if (!date) return "—";
  return new Intl.DateTimeFormat(intlLocale(locale), {
    dateStyle: "medium",
    ...(withTime ? { timeStyle: "short" } : {}),
  }).format(date);
}

export function formatTime(
  value: string | Date | null | undefined,
  locale: SupportedLocale,
): string {
  const date = asDate(value);
  if (!date) return "—";
  return new Intl.DateTimeFormat(intlLocale(locale), {
    timeStyle: "short",
  }).format(date);
}

export function formatMonthYear(value: Date, locale: SupportedLocale): string {
  return new Intl.DateTimeFormat(intlLocale(locale), {
    month: "long",
    year: "numeric",
  }).format(value);
}

export function formatWeekday(
  value: Date,
  locale: SupportedLocale,
  style: "short" | "long" = "short",
): string {
  return new Intl.DateTimeFormat(intlLocale(locale), {
    weekday: style,
  }).format(value);
}

export function formatDayNumber(value: Date): string {
  return String(value.getDate());
}

export function dateKey(value: Date): string {
  const year = value.getFullYear();
  const month = String(value.getMonth() + 1).padStart(2, "0");
  const day = String(value.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

export function parseDateKey(key: string): Date {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(key);
  if (!match) return startOfDay(new Date());
  const date = new Date(
    Number(match[1]),
    Number(match[2]) - 1,
    Number(match[3]),
  );
  return Number.isNaN(date.getTime()) ? startOfDay(new Date()) : date;
}

export function startOfDay(value: Date): Date {
  return new Date(value.getFullYear(), value.getMonth(), value.getDate());
}

export function addDays(value: Date, days: number): Date {
  const next = new Date(value.getTime());
  next.setDate(next.getDate() + days);
  return startOfDay(next);
}

export function addMonths(value: Date, months: number): Date {
  const next = new Date(value.getFullYear(), value.getMonth() + months, 1);
  return next;
}

export function startOfMonth(value: Date): Date {
  return new Date(value.getFullYear(), value.getMonth(), 1);
}

export function startOfWeek(value: Date): Date {
  const date = startOfDay(value);
  const day = date.getDay();
  const diff = (day - WEEK_START + 7) % 7;
  return addDays(date, -diff);
}

export function endOfDay(value: Date): Date {
  return new Date(
    value.getFullYear(),
    value.getMonth(),
    value.getDate(),
    23,
    59,
    59,
    999,
  );
}

export function monthGridDates(value: Date): ReadonlyArray<Date> {
  const first = startOfWeek(startOfMonth(value));
  return Array.from({ length: 42 }, (_, index) => addDays(first, index));
}

export function weekDates(value: Date): ReadonlyArray<Date> {
  const first = startOfWeek(value);
  return Array.from({ length: 7 }, (_, index) => addDays(first, index));
}

export function toLocalDateTimeInput(iso: string | null | undefined): string {
  const date = asDate(iso);
  if (!date) return "";
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  const hours = String(date.getHours()).padStart(2, "0");
  const minutes = String(date.getMinutes()).padStart(2, "0");
  return `${year}-${month}-${day}T${hours}:${minutes}`;
}

export function fromLocalDateTimeInput(value: string): string | null {
  if (!value) return null;
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return null;
  return date.toISOString();
}

export function toLocalDateInput(iso: string | null | undefined): string {
  const date = asDate(iso);
  return date ? dateKey(date) : "";
}

export function groupEventsByDay(
  events: ReadonlyArray<{ readonly startsAt: string }>,
): Map<string, ReadonlyArray<(typeof events)[number]>> {
  const grouped = new Map<string, Array<(typeof events)[number]>>();
  for (const event of events) {
    const date = asDate(event.startsAt);
    if (!date) continue;
    const key = dateKey(date);
    const list = grouped.get(key);
    if (list) list.push(event);
    else grouped.set(key, [event]);
  }
  return grouped;
}

export function durationLabel(
  minutes: number,
  locale: SupportedLocale,
): string {
  const safe = Math.max(0, Math.round(minutes));
  const hours = Math.floor(safe / 60);
  const mins = safe % 60;
  if (locale === "ar") {
    if (hours > 0 && mins > 0) return `${hours} س ${mins} د`;
    if (hours > 0) return `${hours} س`;
    return `${mins} د`;
  }
  if (hours > 0 && mins > 0) return `${hours}h ${mins}m`;
  if (hours > 0) return `${hours}h`;
  return `${mins}m`;
}

export function formatEventStatus(status: string, s: DashboardStrings): string {
  return s.eventStatuses[status] ?? status;
}

export function formatRecommendation(
  recommendation: RecommendationDto,
  s: DashboardStrings,
  locale: SupportedLocale,
): string {
  const title = recommendation.resourceTitle ?? recommendation.courseName ?? "";
  const days = recommendation.days ?? 0;
  switch (recommendation.kind) {
    case "overdue_assignment":
      return s.recommendationText.overdue(title, days);
    case "due_soon":
      return s.recommendationText.dueSoon(title, days);
    case "exam_prep":
      return s.recommendationText.examPrep(title, days);
    case "workload_day":
      return s.recommendationText.workload(
        recommendation.count ?? 3,
        formatLongDate(
          recommendation.date ? `${recommendation.date}T12:00:00` : null,
          locale,
        ),
      );
    case "low_lecture_progress":
      return s.recommendationText.lowLectureProgress(
        recommendation.courseName ?? "",
      );
    case "no_study":
      return s.recommendationText.noStudy;
    case "plan_session":
      return s.recommendationText.planSession;
    default:
      return s.recommendationText.generic;
  }
}

export function recommendationKindLabel(
  kind: string,
  s: DashboardStrings,
): string {
  return s.recommendationKinds[kind] ?? s.recommendationKinds.generic;
}

export function eventTypeLabel(
  type: CalendarEventType | string,
  s: DashboardStrings,
): string {
  return s.types[type as CalendarEventType] ?? type;
}

export function safeInternalHref(
  value: string | null | undefined,
): string | null {
  if (!value) return null;
  if (!value.startsWith("/") || value.startsWith("//")) return null;
  return value;
}
