import { formatCategory } from './labels';

export interface CategoryGroup<T> {
  category: string;
  label: string;
  items: T[];
}

/** Display order for the categories defined in the spec; anything unknown sorts after them. */
const CATEGORY_ORDER = [
  // Roles
  'SOFTWARE_DEVELOPMENT',
  'DATA_AI',
  'CLOUD_INFRASTRUCTURE',
  'CYBER_SECURITY',
  'BUSINESS_ANALYSIS',
  // Skills
  'PROGRAMMING_LANGUAGE',
  'FRAMEWORK',
  'DATABASE',
  'CLOUD',
  'DEVOPS',
  'DATA',
  'AI_ML',
];

function rank(category: string): number {
  const index = CATEGORY_ORDER.indexOf(category);
  return index === -1 ? CATEGORY_ORDER.length : index;
}

/** Groups roles or skills under their category, keeping each group's items in the given order. */
export function groupByCategory<T extends { category: string }>(items: readonly T[]): CategoryGroup<T>[] {
  const groups = new Map<string, T[]>();
  for (const item of items) {
    const group = groups.get(item.category);
    if (group) {
      group.push(item);
    } else {
      groups.set(item.category, [item]);
    }
  }
  return [...groups.entries()]
    .map(([category, groupItems]) => ({ category, label: formatCategory(category), items: groupItems }))
    .sort((a, b) => rank(a.category) - rank(b.category) || a.label.localeCompare(b.label));
}
