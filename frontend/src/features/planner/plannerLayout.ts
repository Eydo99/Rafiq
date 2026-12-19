import type {
  FreeSlotDto,
  PlannerEventDto,
  StudySuggestionDto,
} from "../../models/interfaces/planner.dto";

export interface PositionedBlock<T> {
  readonly item: T;
  readonly topPct: number;
  readonly heightPct: number;
  readonly colIndex: number;
  readonly colCount: number;
}

export function startOfDayLocal(date: Date): Date {
  const copy = new Date(date);
  copy.setHours(0, 0, 0, 0);
  return copy;
}

export function endOfDayLocal(date: Date): Date {
  const copy = new Date(date);
  copy.setHours(23, 59, 59, 999);
  return copy;
}

export function addDaysLocal(date: Date, days: number): Date {
  const copy = new Date(date);
  copy.setDate(copy.getDate() + days);
  return copy;
}

export function addMonthsLocal(date: Date, months: number): Date {
  const copy = new Date(date);
  copy.setMonth(copy.getMonth() + months);
  return copy;
}

export function localDateKey(date: Date): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, "0");
  const d = String(date.getDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

export function parseLocalDateKey(raw: string): Date {
  const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(raw.trim());
  if (!m) return startOfDayLocal(new Date());
  return new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3]), 0, 0, 0, 0);
}

/**
 * ISO day-of-week: Mon=1 .. Sat=6 .. Sun=7.
 * JS Date.getDay(): Sun=0, Mon=1 .. Sat=6 -> ISO = js === 0 ? 7 : js
 */
export function isoDayOfWeek(date: Date): number {
  const js = date.getDay();
  return js === 0 ? 7 : js;
}

export function customWeekDates(anchor: Date, weekStartIso = 6): Date[] {
  const base = startOfDayLocal(anchor);
  const currentIso = isoDayOfWeek(base);
  const targetIso = weekStartIso >= 1 && weekStartIso <= 7 ? weekStartIso : 6;
  const offset = (currentIso - targetIso + 7) % 7;
  const start = addDaysLocal(base, -offset);
  return Array.from({ length: 7 }, (_, idx) => addDaysLocal(start, idx));
}

export function customMonthGridDates(anchor: Date, weekStartIso = 6): Date[] {
  const firstOfMonth = new Date(anchor.getFullYear(), anchor.getMonth(), 1);
  const gridStart = customWeekDates(firstOfMonth, weekStartIso)[0];
  return Array.from({ length: 42 }, (_, idx) => addDaysLocal(gridStart, idx));
}

function minutesSinceMidnight(isoString: string): number {
  const d = new Date(isoString);
  return d.getHours() * 60 + d.getMinutes();
}

/**
 * Positions timed events on the vertical hour grid [dayStartHour, dayEndHour]
 * and splits overlapping blocks side-by-side into columns (Google Calendar style).
 */
export function layoutDayTimedEvents(
  events: ReadonlyArray<PlannerEventDto>,
  dayStartHour: number,
  dayEndHour: number,
): ReadonlyArray<PositionedBlock<PlannerEventDto>> {
  const rangeStartMin = dayStartHour * 60;
  const rangeEndMin = dayEndHour * 60;
  const totalRangeMin = Math.max(60, rangeEndMin - rangeStartMin);

  interface Span {
    readonly ev: PlannerEventDto;
    readonly startMin: number;
    readonly endMin: number;
  }

  const spans: Span[] = events
    .filter((ev) => !ev.allDay && ev.startsAt)
    .map((ev) => {
      const st = minutesSinceMidnight(ev.startsAt);
      const rawEnd = ev.endsAt ? minutesSinceMidnight(ev.endsAt) : st + 45;
      const en = rawEnd <= st ? st + 45 : rawEnd;
      return {
        ev,
        startMin: Math.max(rangeStartMin, Math.min(rangeEndMin - 15, st)),
        endMin: Math.max(rangeStartMin + 20, Math.min(rangeEndMin, en)),
      };
    })
    .sort((a, b) => a.startMin - b.startMin || b.endMin - a.endMin);

  if (spans.length === 0) return [];

  // Group into connected overlap clusters
  const results: PositionedBlock<PlannerEventDto>[] = [];
  let cluster: Span[] = [];
  let clusterMaxEnd = -1;

  const flushCluster = (items: Span[]) => {
    if (items.length === 0) return;
    const colEnds: number[] = [];
    const assignedCols: number[] = [];

    for (const item of items) {
      let col = colEnds.findIndex((endMin) => endMin <= item.startMin);
      if (col === -1) {
        col = colEnds.length;
        colEnds.push(item.endMin);
      } else {
        colEnds[col] = item.endMin;
      }
      assignedCols.push(col);
    }

    const colCount = Math.max(1, colEnds.length);
    items.forEach((item, idx) => {
      const topPct = ((item.startMin - rangeStartMin) / totalRangeMin) * 100;
      const heightPct = Math.max(
        3.5,
        ((item.endMin - item.startMin) / totalRangeMin) * 100,
      );
      results.push({
        item: item.ev,
        topPct,
        heightPct,
        colIndex: assignedCols[idx],
        colCount,
      });
    });
  };

  for (const s of spans) {
    if (cluster.length > 0 && s.startMin >= clusterMaxEnd) {
      flushCluster(cluster);
      cluster = [];
      clusterMaxEnd = -1;
    }
    cluster.push(s);
    clusterMaxEnd = Math.max(clusterMaxEnd, s.endMin);
  }
  flushCluster(cluster);

  return results;
}

export function layoutAuxiliaryBlocks<
  T extends FreeSlotDto | StudySuggestionDto,
>(
  blocks: ReadonlyArray<T>,
  dayKey: string,
  dayStartHour: number,
  dayEndHour: number,
): ReadonlyArray<PositionedBlock<T>> {
  const rangeStartMin = dayStartHour * 60;
  const rangeEndMin = dayEndHour * 60;
  const totalRangeMin = Math.max(60, rangeEndMin - rangeStartMin);

  return blocks
    .filter((b) => localDateKey(new Date(b.startsAt)) === dayKey)
    .map((b) => {
      const st = Math.max(rangeStartMin, minutesSinceMidnight(b.startsAt));
      const en = Math.min(rangeEndMin, minutesSinceMidnight(b.endsAt));
      const topPct = ((st - rangeStartMin) / totalRangeMin) * 100;
      const heightPct = Math.max(3, ((en - st) / totalRangeMin) * 100);
      return {
        item: b,
        topPct,
        heightPct,
        colIndex: 0,
        colCount: 1,
      };
    })
    .filter((p) => p.heightPct > 0);
}
