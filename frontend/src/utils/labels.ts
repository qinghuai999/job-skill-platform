import type { EmploymentType } from '@/types/api';

/** Human-readable names for the enum values the API sends. */

export const EMPLOYMENT_TYPE_LABELS: Record<EmploymentType, string> = {
  FULL_TIME: 'Full time',
  PART_TIME: 'Part time',
  CONTRACT: 'Contract',
  CASUAL: 'Casual',
};

const CATEGORY_LABELS: Record<string, string> = {
  // Role categories
  SOFTWARE_DEVELOPMENT: 'Software development',
  DATA_AI: 'Data & AI',
  CLOUD_INFRASTRUCTURE: 'Cloud infrastructure',
  CYBER_SECURITY: 'Cyber security',
  BUSINESS_ANALYSIS: 'Business analysis',
  // Skill categories
  PROGRAMMING_LANGUAGE: 'Programming language',
  FRAMEWORK: 'Framework',
  DATABASE: 'Database',
  CLOUD: 'Cloud',
  DEVOPS: 'DevOps',
  DATA: 'Data',
  AI_ML: 'AI / ML',
};

/** `SOME_ENUM_NAME` as `Some enum name`: a readable fallback for values this build does not know. */
export function humanizeEnum(name: string): string {
  const words = name.trim().toLowerCase().split(/_+/).filter(Boolean).join(' ');
  return words.charAt(0).toUpperCase() + words.slice(1);
}

export function formatEmploymentType(type: string): string {
  return (EMPLOYMENT_TYPE_LABELS as Record<string, string | undefined>)[type] ?? humanizeEnum(type);
}

export function formatCategory(category: string): string {
  return CATEGORY_LABELS[category] ?? humanizeEnum(category);
}
