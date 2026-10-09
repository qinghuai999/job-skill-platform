import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import * as jobApi from '@/services/jobApi';
import { apiError, deferred, makeJob } from '@/test/fixtures';
import type { JobSummary, PopularRole, PopularSkill, TrendingRole } from '@/types/api';

import { Dashboard } from './Dashboard';

vi.mock('@/services/jobApi');

const POPULAR_ROLES: PopularRole[] = [
  { roleId: 1, roleName: 'Backend Developer', jobCount: 1420 },
  { roleId: 3, roleName: 'Data Engineer', jobCount: 1280 },
];
const TRENDING_ROLES: TrendingRole[] = [
  { roleId: 9, roleName: 'Prompt Engineer', currentCount: 12, previousCount: 0, growthRate: null, isNew: true },
  { roleId: 3, roleName: 'Data Engineer', currentCount: 236, previousCount: 200, growthRate: 0.18, isNew: false },
  { roleId: 4, roleName: 'Frontend Developer', currentCount: 90, previousCount: 100, growthRate: -0.1, isNew: false },
];
const POPULAR_SKILLS: PopularSkill[] = [{ skillId: 2, skillName: 'Python', category: 'PROGRAMMING_LANGUAGE', jobCount: 1830 }];
const RECENT_JOBS: JobSummary[] = [makeJob({ id: 77, title: 'Platform Engineer', companyName: 'Northwind' })];

function renderDashboard() {
  return render(
    <MemoryRouter>
      <Dashboard />
    </MemoryRouter>,
  );
}

const widget = (name: string) => within(screen.getByRole('region', { name }));

beforeEach(() => {
  vi.mocked(jobApi.getPopularRoles).mockResolvedValue(POPULAR_ROLES);
  vi.mocked(jobApi.getTrendingRoles).mockResolvedValue(TRENDING_ROLES);
  vi.mocked(jobApi.getPopularSkills).mockResolvedValue(POPULAR_SKILLS);
  vi.mocked(jobApi.getRecentJobs).mockResolvedValue(RECENT_JOBS);
});

describe('Dashboard', () => {
  it('shows all four widgets with their data', async () => {
    renderDashboard();

    expect(await widget('Popular roles').findByText('Backend Developer')).toBeInTheDocument();
    expect(widget('Popular roles').getByText('1,420 jobs')).toBeInTheDocument();
    expect(await widget('Trending roles').findByText('Data Engineer')).toBeInTheDocument();
    expect(await widget('Popular skills').findByRole('link', { name: 'Python' })).toHaveAttribute('href', '/jobs?skill=Python');
    expect(await widget('Recent job postings').findByRole('link', { name: 'Platform Engineer' })).toHaveAttribute('href', '/jobs/77');
  });

  it('shows growth as a signed percentage and marks new roles', async () => {
    renderDashboard();
    const trending = widget('Trending roles');

    expect(await trending.findByText('+18%')).toBeInTheDocument();
    expect(trending.getByText('-10%')).toBeInTheDocument();

    const newRole = within(trending.getByText('Prompt Engineer').closest('li') as HTMLElement);
    expect(newRole.getByText('New')).toBeInTheDocument();
    expect(newRole.queryByText(/%/)).not.toBeInTheDocument();
  });

  it('fires the four requests in parallel, each widget loading on its own', () => {
    const requests = {
      popularRoles: deferred<PopularRole[]>(),
      trendingRoles: deferred<TrendingRole[]>(),
      popularSkills: deferred<PopularSkill[]>(),
      recentJobs: deferred<JobSummary[]>(),
    };
    vi.mocked(jobApi.getPopularRoles).mockReturnValue(requests.popularRoles.promise);
    vi.mocked(jobApi.getTrendingRoles).mockReturnValue(requests.trendingRoles.promise);
    vi.mocked(jobApi.getPopularSkills).mockReturnValue(requests.popularSkills.promise);
    vi.mocked(jobApi.getRecentJobs).mockReturnValue(requests.recentJobs.promise);

    renderDashboard();

    // Nothing has been answered yet, and every endpoint has already been called once.
    expect(jobApi.getPopularRoles).toHaveBeenCalledTimes(1);
    expect(jobApi.getTrendingRoles).toHaveBeenCalledTimes(1);
    expect(jobApi.getPopularSkills).toHaveBeenCalledTimes(1);
    expect(jobApi.getRecentJobs).toHaveBeenCalledTimes(1);
    expect(screen.getAllByRole('status')).toHaveLength(4);
  });

  it('keeps the other widgets rendered while one is still loading', async () => {
    vi.mocked(jobApi.getPopularSkills).mockReturnValue(deferred<PopularSkill[]>().promise);

    renderDashboard();

    expect(await widget('Popular roles').findByText('Backend Developer')).toBeInTheDocument();
    expect(await widget('Recent job postings').findByText('Platform Engineer')).toBeInTheDocument();
    expect(widget('Popular skills').getByRole('status')).toHaveTextContent('Loading popular skills…');
  });

  it('contains a failing endpoint to its own widget: the other three still render', async () => {
    vi.mocked(jobApi.getTrendingRoles).mockRejectedValue(apiError(500, 'INTERNAL_ERROR'));

    renderDashboard();

    const trending = widget('Trending roles');
    expect(await trending.findByRole('alert')).toHaveTextContent('Trending roles could not be loaded');
    expect(trending.getByRole('button', { name: 'Try again' })).toBeInTheDocument();

    expect(await widget('Popular roles').findByText('Backend Developer')).toBeInTheDocument();
    expect(await widget('Popular skills').findByText('Python')).toBeInTheDocument();
    expect(await widget('Recent job postings').findByText('Platform Engineer')).toBeInTheDocument();
    expect(screen.getAllByRole('alert')).toHaveLength(1);
  });

  it('retries only the widget that failed', async () => {
    vi.mocked(jobApi.getTrendingRoles).mockRejectedValueOnce(apiError(0, 'NETWORK_ERROR')).mockResolvedValueOnce(TRENDING_ROLES);
    const user = userEvent.setup();
    renderDashboard();
    const trending = widget('Trending roles');

    await user.click(await trending.findByRole('button', { name: 'Try again' }));

    expect(await trending.findByText('+18%')).toBeInTheDocument();
    expect(trending.queryByRole('alert')).not.toBeInTheDocument();
    expect(jobApi.getTrendingRoles).toHaveBeenCalledTimes(2);
    expect(jobApi.getPopularRoles).toHaveBeenCalledTimes(1);
    expect(jobApi.getPopularSkills).toHaveBeenCalledTimes(1);
    expect(jobApi.getRecentJobs).toHaveBeenCalledTimes(1);
  });

  it('survives every endpoint failing: four separate error states, no blank screen', async () => {
    const failure = apiError(503, 'SERVICE_UNAVAILABLE', 'The service is temporarily unavailable.');
    vi.mocked(jobApi.getPopularRoles).mockRejectedValue(failure);
    vi.mocked(jobApi.getTrendingRoles).mockRejectedValue(failure);
    vi.mocked(jobApi.getPopularSkills).mockRejectedValue(failure);
    vi.mocked(jobApi.getRecentJobs).mockRejectedValue(failure);

    renderDashboard();

    expect(await screen.findAllByRole('alert')).toHaveLength(4);
    expect(screen.getAllByRole('button', { name: 'Try again' })).toHaveLength(4);
  });

  it('shows an empty state for a widget with no data', async () => {
    vi.mocked(jobApi.getRecentJobs).mockResolvedValue([]);

    renderDashboard();

    expect(await widget('Recent job postings').findByText('Nothing to show yet')).toBeInTheDocument();
    expect(await widget('Popular roles').findByText('Backend Developer')).toBeInTheDocument();
  });

  it('asks for the ten most recent jobs', async () => {
    renderDashboard();

    await widget('Recent job postings').findByText('Platform Engineer');
    expect(jobApi.getRecentJobs).toHaveBeenCalledWith(10, expect.any(AbortSignal));
  });
});
