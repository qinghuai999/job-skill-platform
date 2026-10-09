import { SavedJobList, type SavedJobListText } from '@/features/jobs/SavedJobList';
import * as interactionApi from '@/services/interactionApi';
import type { HistoryEntry } from '@/types/api';
import { formatDateTime, formatRelativeTime, pluralize } from '@/utils/format';

const TEXT: SavedJobListText = {
  listLabel: 'Recently viewed jobs',
  loading: 'Loading your history…',
  heading: (count) => `${pluralize(count, 'job')} viewed`,
  emptyTitle: 'No browsing history yet',
  emptyMessage: 'Jobs you open are listed here so you can find them again.',
  errorTitle: 'Your history could not be loaded',
  unavailableMessage:
    'Your browsing history is safe, but the job details that go with it cannot be loaded right now. Please try again in a moment.',
  removeLabel: 'Remove',
  limitNote: 'Showing your 100 most recently viewed jobs.',
};

const describeView = (entry: HistoryEntry) => (
  <span title={formatDateTime(entry.lastViewedAt)}>Last viewed {formatRelativeTime(entry.lastViewedAt)}</span>
);

/** Jobs the user has opened, most recent first, each removable. */
export function HistoryList() {
  return (
    <SavedJobList
      load={interactionApi.getHistory}
      remove={interactionApi.removeHistoryEntry}
      describeEntry={describeView}
      text={TEXT}
    />
  );
}
