/**
 * The time zone in which the platform reads the calendar and the clock.
 *
 * The backend decides "today" in this zone (it bounds the 30-day analytics periods), so the
 * frontend uses the same zone for the default posting date and for every displayed time, rather
 * than the viewer's own zone. Must match the backend's APP_TIME_ZONE.
 */
export const BUSINESS_TIME_ZONE = import.meta.env.VITE_TIME_ZONE || 'Australia/Brisbane';

/** The current calendar date in the business time zone, as `YYYY-MM-DD`. */
export function businessToday(now: Date = new Date()): string {
  const parts = new Intl.DateTimeFormat('en-AU', {
    timeZone: BUSINESS_TIME_ZONE,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).formatToParts(now);
  const part = (type: Intl.DateTimeFormatPartTypes) => parts.find((p) => p.type === type)?.value ?? '';
  return `${part('year')}-${part('month')}-${part('day')}`;
}
