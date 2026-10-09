export type PaginationItem = number | 'gap';

/**
 * Which page links to show for a zero-based `current` page: always the first and last page,
 * a window around the current one, and a gap marker wherever pages are skipped.
 */
export function getPaginationItems(current: number, totalPages: number, siblings = 1): PaginationItem[] {
  if (totalPages <= 0) {
    return [];
  }
  const last = totalPages - 1;
  const start = Math.max(1, current - siblings);
  const end = Math.min(last - 1, current + siblings);

  const items: PaginationItem[] = [0];
  if (start > 1) {
    // A gap that would hide a single page shows that page instead.
    items.push(start === 2 ? 1 : 'gap');
  }
  for (let page = start; page <= end; page += 1) {
    items.push(page);
  }
  if (end < last - 1) {
    items.push(end === last - 2 ? last - 1 : 'gap');
  }
  if (last > 0) {
    items.push(last);
  }
  return items;
}
