import type { Favourite, FavouriteEntry, HistoryEntry, HistoryRecord } from '@/types/api';

import { http } from './httpClient';

/** interaction-service endpoints. The user is always taken from the token, never sent by us. */

// ---------- Favourites ----------

export function getFavourites(signal?: AbortSignal): Promise<FavouriteEntry[]> {
  return http.get<FavouriteEntry[]>('/interactions/favourites', { signal });
}

/** Ids only; cheap because it never calls job-service. Drives the favourite toggle. */
export function getFavouriteIds(signal?: AbortSignal): Promise<number[]> {
  return http.get<number[]>('/interactions/favourites/ids', { signal });
}

export function addFavourite(jobId: number): Promise<Favourite> {
  return http.post<Favourite>(`/interactions/favourites/${jobId}`);
}

export function removeFavourite(jobId: number): Promise<void> {
  return http.delete(`/interactions/favourites/${jobId}`);
}

// ---------- Browsing history ----------

export function getHistory(signal?: AbortSignal): Promise<HistoryEntry[]> {
  return http.get<HistoryEntry[]>('/interactions/history', { signal });
}

export function recordView(jobId: number): Promise<HistoryRecord> {
  return http.post<HistoryRecord>(`/interactions/history/${jobId}`);
}

export function removeHistoryEntry(jobId: number): Promise<void> {
  return http.delete(`/interactions/history/${jobId}`);
}
