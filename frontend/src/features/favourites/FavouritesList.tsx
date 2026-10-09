import { SavedJobList, type SavedJobListText } from '@/features/jobs/SavedJobList';
import * as interactionApi from '@/services/interactionApi';
import type { FavouriteEntry } from '@/types/api';
import { formatDateTime, pluralize } from '@/utils/format';

const TEXT: SavedJobListText = {
  listLabel: 'Favourite jobs',
  loading: 'Loading your favourites…',
  heading: (count) => pluralize(count, 'saved job'),
  emptyTitle: 'No favourites yet',
  emptyMessage: 'Open a job and choose “Save to favourites” to keep it here.',
  errorTitle: 'Your favourites could not be loaded',
  unavailableMessage:
    'Your favourites are safe, but the job details that go with them cannot be loaded right now. Please try again in a moment.',
  removeLabel: 'Remove',
  limitNote: 'Showing your 100 most recently saved jobs.',
};

const describeFavourite = (entry: FavouriteEntry) => `Saved ${formatDateTime(entry.createdAt)}`;

/** The user's favourite jobs, newest first, each removable. */
export function FavouritesList() {
  return (
    <SavedJobList
      load={interactionApi.getFavourites}
      remove={interactionApi.removeFavourite}
      describeEntry={describeFavourite}
      text={TEXT}
    />
  );
}
