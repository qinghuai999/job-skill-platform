import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { FavouritesList } from '@/features/favourites/FavouritesList';
import { HistoryList } from '@/features/history/HistoryList';
import * as interactionApi from '@/services/interactionApi';
import { apiError, makeJob } from '@/test/fixtures';
import type { FavouriteEntry, HistoryEntry } from '@/types/api';

vi.mock('@/services/interactionApi');

const FAVOURITES: FavouriteEntry[] = [
  { jobId: 12, createdAt: '2026-10-09T10:30:00Z', job: makeJob({ id: 12, title: 'Backend Developer' }) },
  { jobId: 45, createdAt: '2026-10-08T08:00:00Z', job: makeJob({ id: 45, title: 'Data Engineer' }) },
];
const HISTORY: HistoryEntry[] = [
  { jobId: 81, lastViewedAt: '2026-10-09T10:30:00Z', job: makeJob({ id: 81, title: 'DevOps Engineer' }) },
];

const inRouter = (ui: React.ReactElement) => render(<MemoryRouter>{ui}</MemoryRouter>);

beforeEach(() => {
  vi.mocked(interactionApi.getFavourites).mockResolvedValue(FAVOURITES);
  vi.mocked(interactionApi.getHistory).mockResolvedValue(HISTORY);
});

describe('FavouritesList', () => {
  it('lists favourites with job data and a link to each job', async () => {
    inRouter(<FavouritesList />);

    expect(await screen.findByRole('link', { name: 'Backend Developer' })).toHaveAttribute('href', '/jobs/12');
    expect(screen.getByRole('link', { name: 'Data Engineer' })).toHaveAttribute('href', '/jobs/45');
    expect(screen.getByRole('heading', { name: '2 saved jobs' })).toBeInTheDocument();
    expect(screen.getAllByText(/^Saved /)).toHaveLength(2);
  });

  it('removes an item on the server and then from the list, without reloading it', async () => {
    vi.mocked(interactionApi.removeFavourite).mockResolvedValue();
    const user = userEvent.setup();
    inRouter(<FavouritesList />);

    await user.click(await screen.findByRole('button', { name: 'Remove: Backend Developer' }));

    expect(await screen.findByRole('heading', { name: '1 saved job' })).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Backend Developer' })).not.toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Data Engineer' })).toBeInTheDocument();
    expect(interactionApi.removeFavourite).toHaveBeenCalledWith(12);
    expect(interactionApi.getFavourites).toHaveBeenCalledTimes(1);
  });

  it('keeps the item and explains when removing fails', async () => {
    vi.mocked(interactionApi.removeFavourite).mockRejectedValue(apiError(0, 'NETWORK_ERROR', 'Could not reach the server.'));
    const user = userEvent.setup();
    inRouter(<FavouritesList />);

    await user.click(await screen.findByRole('button', { name: 'Remove: Backend Developer' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('“Backend Developer” could not be removed. Could not reach the server.');
    expect(screen.getByRole('link', { name: 'Backend Developer' })).toBeInTheDocument();
  });

  it('gives JOB_SERVICE_UNAVAILABLE (503) its own friendly message, with retry', async () => {
    vi.mocked(interactionApi.getFavourites)
      .mockRejectedValueOnce(apiError(503, 'JOB_SERVICE_UNAVAILABLE', 'job-service did not respond'))
      .mockResolvedValueOnce(FAVOURITES);
    const user = userEvent.setup();
    inRouter(<FavouritesList />);

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Job details are temporarily unavailable');
    expect(alert).toHaveTextContent('Your favourites are safe');
    expect(alert).not.toHaveTextContent('job-service did not respond');

    await user.click(screen.getByRole('button', { name: 'Try again' }));
    expect(await screen.findByRole('link', { name: 'Backend Developer' })).toBeInTheDocument();
  });

  it('shows the ordinary error state for any other failure', async () => {
    vi.mocked(interactionApi.getFavourites).mockRejectedValue(apiError(500, 'INTERNAL_ERROR'));
    inRouter(<FavouritesList />);

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Your favourites could not be loaded');
    expect(alert).not.toHaveTextContent('Your favourites are safe');
  });

  it('shows an empty state that leads to the job search', async () => {
    vi.mocked(interactionApi.getFavourites).mockResolvedValue([]);
    inRouter(<FavouritesList />);

    expect(await screen.findByText('No favourites yet')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Browse jobs' })).toHaveAttribute('href', '/jobs');
  });
});

describe('HistoryList', () => {
  it('lists viewed jobs and removes one', async () => {
    vi.mocked(interactionApi.removeHistoryEntry).mockResolvedValue();
    const user = userEvent.setup();
    inRouter(<HistoryList />);

    expect(await screen.findByRole('link', { name: 'DevOps Engineer' })).toHaveAttribute('href', '/jobs/81');
    expect(screen.getByText(/^Last viewed /)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Remove: DevOps Engineer' }));

    expect(await screen.findByText('No browsing history yet')).toBeInTheDocument();
    expect(interactionApi.removeHistoryEntry).toHaveBeenCalledWith(81);
  });

  it('gives JOB_SERVICE_UNAVAILABLE (503) its own friendly message', async () => {
    vi.mocked(interactionApi.getHistory).mockRejectedValue(apiError(503, 'JOB_SERVICE_UNAVAILABLE'));
    inRouter(<HistoryList />);

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Job details are temporarily unavailable');
    expect(alert).toHaveTextContent('Your browsing history is safe');
  });
});
