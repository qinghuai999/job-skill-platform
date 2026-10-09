import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Route, Routes } from 'react-router';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import * as authApi from '@/services/authApi';
import * as interactionApi from '@/services/interactionApi';
import * as jobApi from '@/services/jobApi';
import { ADMIN, USER, apiError, makeJobDetail, pending, signIn } from '@/test/fixtures';
import { renderWithProviders } from '@/test/render';

import { JobDetailPage } from './JobDetailPage';

vi.mock('@/services/authApi');
vi.mock('@/services/jobApi');
vi.mock('@/services/interactionApi');

function renderJob(route = '/jobs/12') {
  const user = userEvent.setup();
  renderWithProviders(
    <Routes>
      <Route path="/jobs/:id" element={<JobDetailPage />} />
    </Routes>,
    route,
  );
  return user;
}

beforeEach(() => {
  vi.mocked(authApi.getCurrentUser).mockReturnValue(pending());
  vi.mocked(jobApi.getJob).mockResolvedValue(makeJobDetail());
  vi.mocked(interactionApi.getFavouriteIds).mockResolvedValue([]);
  vi.mocked(interactionApi.recordView).mockResolvedValue({ jobId: 12, lastViewedAt: '2026-10-09T10:30:00Z' });
  signIn(USER);
});

describe('JobDetailPage: the job', () => {
  it('shows the full detail with its skills', async () => {
    renderJob();

    expect(await screen.findByRole('heading', { level: 1, name: 'Backend Developer' })).toBeInTheDocument();
    expect(screen.getByText('ABC Technology')).toBeInTheDocument();
    expect(screen.getByText('Sydney')).toBeInTheDocument();
    expect(screen.getByText('$110,000 – $140,000')).toBeInTheDocument();
    expect(screen.getByText('Full time')).toBeInTheDocument();
    expect(screen.getByText('1 Oct 2026')).toBeInTheDocument();
    expect(screen.getByText('Build and run our services.')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Spring Boot' })).toHaveAttribute('href', '/jobs?skill=Spring+Boot');
    expect(jobApi.getJob).toHaveBeenCalledWith(12, expect.any(AbortSignal));
  });

  it('handles a job with no description, salary or skills', async () => {
    vi.mocked(jobApi.getJob).mockResolvedValue(makeJobDetail({ description: null, salaryMin: null, salaryMax: null, skills: [] }));
    renderJob();

    expect(await screen.findByText('No description was provided for this job.')).toBeInTheDocument();
    expect(screen.getByText('Not disclosed')).toBeInTheDocument();
    expect(screen.getByText('No skills are listed for this job.')).toBeInTheDocument();
  });

  it('shows "not found" for an unknown job and does not record a view', async () => {
    vi.mocked(jobApi.getJob).mockRejectedValue(apiError(404, 'JOB_NOT_FOUND', 'Job posting 999 does not exist'));
    renderJob('/jobs/999');

    expect(await screen.findByText('Job not found')).toBeInTheDocument();
    expect(interactionApi.recordView).not.toHaveBeenCalled();
  });

  it('shows "not found" for a malformed id without calling the API', () => {
    renderJob('/jobs/abc');

    expect(screen.getByText('Job not found')).toBeInTheDocument();
    expect(jobApi.getJob).not.toHaveBeenCalled();
  });

  it('shows an error with retry when the job cannot be loaded', async () => {
    vi.mocked(jobApi.getJob).mockRejectedValueOnce(apiError(500, 'INTERNAL_ERROR')).mockResolvedValueOnce(makeJobDetail());
    const user = renderJob();

    expect(await screen.findByRole('alert')).toHaveTextContent('This job could not be loaded');
    await user.click(screen.getByRole('button', { name: 'Try again' }));
    expect(await screen.findByRole('heading', { level: 1, name: 'Backend Developer' })).toBeInTheDocument();
  });
});

describe('JobDetailPage: recording the view', () => {
  it('records the view once the job has loaded', async () => {
    renderJob();

    await screen.findByRole('heading', { level: 1, name: 'Backend Developer' });
    await waitFor(() => {
      expect(interactionApi.recordView).toHaveBeenCalledWith(12);
    });
    expect(interactionApi.recordView).toHaveBeenCalledTimes(1);
  });

  it('does not wait for the view to be recorded before showing the job', async () => {
    vi.mocked(interactionApi.recordView).mockReturnValue(pending());
    renderJob();

    expect(await screen.findByRole('heading', { level: 1, name: 'Backend Developer' })).toBeInTheDocument();
  });

  it('shows the job normally when recording the view fails', async () => {
    vi.mocked(interactionApi.recordView).mockRejectedValue(apiError(503, 'SERVICE_UNAVAILABLE'));
    renderJob();

    expect(await screen.findByRole('heading', { level: 1, name: 'Backend Developer' })).toBeInTheDocument();
    await waitFor(() => {
      expect(interactionApi.recordView).toHaveBeenCalled();
    });
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expect(screen.getByText('Build and run our services.')).toBeInTheDocument();
  });
});

describe('JobDetailPage: favourite toggle', () => {
  it('reads its state from the favourite ids', async () => {
    vi.mocked(interactionApi.getFavouriteIds).mockResolvedValue([3, 12]);
    renderJob();

    expect(await screen.findByRole('button', { name: 'Saved to favourites', pressed: true })).toBeEnabled();
  });

  it('saves a job, then removes it again', async () => {
    vi.mocked(interactionApi.addFavourite).mockResolvedValue({ jobId: 12, createdAt: '2026-10-09T10:30:00Z' });
    vi.mocked(interactionApi.removeFavourite).mockResolvedValue();
    const user = renderJob();

    await user.click(await screen.findByRole('button', { name: 'Save to favourites', pressed: false }));
    expect(await screen.findByRole('button', { name: 'Saved to favourites', pressed: true })).toBeInTheDocument();
    expect(interactionApi.addFavourite).toHaveBeenCalledWith(12);

    await user.click(screen.getByRole('button', { name: 'Saved to favourites' }));
    expect(await screen.findByRole('button', { name: 'Save to favourites', pressed: false })).toBeInTheDocument();
    expect(interactionApi.removeFavourite).toHaveBeenCalledWith(12);
  });

  it('treats "already a favourite" (409) as saved', async () => {
    vi.mocked(interactionApi.addFavourite).mockRejectedValue(apiError(409, 'FAVOURITE_ALREADY_EXISTS'));
    const user = renderJob();

    await user.click(await screen.findByRole('button', { name: 'Save to favourites' }));

    expect(await screen.findByRole('button', { name: 'Saved to favourites', pressed: true })).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('reports a failed save and leaves the state unchanged', async () => {
    vi.mocked(interactionApi.addFavourite).mockRejectedValue(apiError(503, 'JOB_SERVICE_UNAVAILABLE'));
    const user = renderJob();

    await user.click(await screen.findByRole('button', { name: 'Save to favourites' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(/temporarily unavailable/i);
    expect(screen.getByRole('button', { name: 'Save to favourites', pressed: false })).toBeEnabled();
  });

  it('still shows the job when favourites cannot be loaded, and offers a retry', async () => {
    vi.mocked(interactionApi.getFavouriteIds).mockRejectedValueOnce(apiError(0, 'NETWORK_ERROR')).mockResolvedValueOnce([12]);
    const user = renderJob();

    expect(await screen.findByRole('heading', { level: 1, name: 'Backend Developer' })).toBeInTheDocument();
    expect(await screen.findByText('Favourites are unavailable right now.')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Save to favourites' })).toBeDisabled();

    await user.click(screen.getByRole('button', { name: 'Retry' }));
    expect(await screen.findByRole('button', { name: 'Saved to favourites', pressed: true })).toBeEnabled();
  });
});

describe('JobDetailPage: admin controls', () => {
  it('shows Edit to an ADMIN only', async () => {
    renderJob();
    await screen.findByRole('heading', { level: 1, name: 'Backend Developer' });
    expect(screen.queryByRole('link', { name: 'Edit' })).not.toBeInTheDocument();
  });

  it('links an ADMIN to the edit form', async () => {
    signIn(ADMIN);
    renderJob();

    expect(await screen.findByRole('link', { name: 'Edit' })).toHaveAttribute('href', '/jobs/12/edit');
  });
});
