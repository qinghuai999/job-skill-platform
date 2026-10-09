import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import * as authApi from '@/services/authApi';
import * as jobApi from '@/services/jobApi';
import { ADMIN, SKILLS, USER, apiError, makeJob, pending, signIn } from '@/test/fixtures';
import { renderWithProviders } from '@/test/render';
import type { JobSummary, Page } from '@/types/api';

import { JobsPage } from './JobsPage';

vi.mock('@/services/authApi');
vi.mock('@/services/jobApi');

function pageOf(content: JobSummary[], overrides: Partial<Page<JobSummary>> = {}): Page<JobSummary> {
  return { content, page: 0, size: 20, totalElements: content.length, totalPages: content.length > 0 ? 1 : 0, ...overrides };
}

const JOBS = [makeJob({ id: 12, title: 'Backend Developer' }), makeJob({ id: 45, title: 'Data Engineer', salaryMin: null, salaryMax: null })];

const lastSearch = () => vi.mocked(jobApi.searchJobs).mock.lastCall?.[0];
const currentLocation = () => screen.getByTestId('location').textContent;

beforeEach(() => {
  vi.mocked(authApi.getCurrentUser).mockReturnValue(pending());
  vi.mocked(jobApi.searchJobs).mockResolvedValue(pageOf(JOBS));
  vi.mocked(jobApi.getSkills).mockResolvedValue(SKILLS);
});

describe('JobsPage: results', () => {
  it('lists jobs with a link to each detail page', async () => {
    signIn(USER);
    renderWithProviders(<JobsPage />, '/jobs');

    expect(await screen.findByRole('link', { name: 'Backend Developer' })).toHaveAttribute('href', '/jobs/12');
    expect(screen.getByRole('heading', { name: '2 jobs found' })).toBeInTheDocument();
    expect(screen.getByText('$110,000 – $140,000')).toBeInTheDocument();
    expect(screen.getByText('Not disclosed')).toBeInTheDocument();
  });

  it('shows an empty state with a way out when nothing matches', async () => {
    signIn(USER);
    vi.mocked(jobApi.searchJobs).mockResolvedValue(pageOf([]));
    const user = userEvent.setup();
    renderWithProviders(<JobsPage />, '/jobs?keyword=zzz');

    expect(await screen.findByText('No jobs match these filters')).toBeInTheDocument();
    await user.click(screen.getAllByRole('button', { name: 'Clear filters' })[0] as HTMLElement);
    expect(currentLocation()).toBe('/jobs');
  });

  it('shows an error state with retry when the search fails', async () => {
    signIn(USER);
    vi.mocked(jobApi.searchJobs).mockRejectedValueOnce(apiError(0, 'NETWORK_ERROR', 'Could not reach the server.')).mockResolvedValueOnce(pageOf(JOBS));
    const user = userEvent.setup();
    renderWithProviders(<JobsPage />, '/jobs');

    expect(await screen.findByRole('alert')).toHaveTextContent('Jobs could not be loaded');
    await user.click(screen.getByRole('button', { name: 'Try again' }));
    expect(await screen.findByRole('link', { name: 'Backend Developer' })).toBeInTheDocument();
  });

  it('keeps the search usable when the skill list cannot be loaded', async () => {
    signIn(USER);
    vi.mocked(jobApi.getSkills).mockRejectedValue(apiError(500, 'INTERNAL_ERROR'));
    renderWithProviders(<JobsPage />, '/jobs?skill=Java');

    expect(await screen.findByRole('link', { name: 'Backend Developer' })).toBeInTheDocument();
    expect(await screen.findByText('Skills could not be loaded.')).toBeInTheDocument();
    expect(screen.getByLabelText(/Skill/)).toHaveValue('Java');
  });
});

describe('JobsPage: filters and pagination live in the URL', () => {
  it('sends the filters and page from the query string to the API', async () => {
    signIn(USER);
    renderWithProviders(<JobsPage />, '/jobs?keyword=backend&location=Sydney&skill=Java&minSalary=100000&employmentType=FULL_TIME&page=3');

    await screen.findByRole('link', { name: 'Backend Developer' });

    expect(lastSearch()).toEqual({
      keyword: 'backend',
      location: 'Sydney',
      skill: 'Java',
      minSalary: 100000,
      employmentType: 'FULL_TIME',
      page: 2,
      size: 20,
    });
    expect(screen.getByLabelText(/Keyword/)).toHaveValue('backend');
    expect(screen.getByLabelText(/Employment type/)).toHaveValue('FULL_TIME');
  });

  it('does not search on every keystroke: text is applied on submit', async () => {
    signIn(USER);
    const user = userEvent.setup();
    renderWithProviders(<JobsPage />, '/jobs');
    await screen.findByRole('link', { name: 'Backend Developer' });
    expect(jobApi.searchJobs).toHaveBeenCalledTimes(1);

    await user.type(screen.getByLabelText(/Keyword/), 'engineer');
    expect(jobApi.searchJobs).toHaveBeenCalledTimes(1);
    expect(currentLocation()).toBe('/jobs');

    await user.keyboard('{Enter}');

    await waitFor(() => {
      expect(jobApi.searchJobs).toHaveBeenCalledTimes(2);
    });
    expect(lastSearch()).toMatchObject({ keyword: 'engineer', page: 0 });
    expect(currentLocation()).toBe('/jobs?keyword=engineer');
  });

  it('applies a select as soon as it changes and returns to the first page', async () => {
    signIn(USER);
    const user = userEvent.setup();
    renderWithProviders(<JobsPage />, '/jobs?keyword=dev&page=4');
    await screen.findByRole('link', { name: 'Backend Developer' });

    await user.selectOptions(await screen.findByLabelText(/Skill/), 'Python');

    await waitFor(() => {
      expect(currentLocation()).toBe('/jobs?keyword=dev&skill=Python');
    });
    expect(lastSearch()).toMatchObject({ keyword: 'dev', skill: 'Python', page: 0 });
  });

  it('rejects a minimum salary that is not a number without searching', async () => {
    signIn(USER);
    const user = userEvent.setup();
    renderWithProviders(<JobsPage />, '/jobs');
    await screen.findByRole('link', { name: 'Backend Developer' });

    await user.type(screen.getByLabelText(/Minimum salary/), '90k');
    await user.click(screen.getByRole('button', { name: 'Search' }));

    expect(screen.getByLabelText(/Minimum salary/)).toBeInvalid();
    expect(jobApi.searchJobs).toHaveBeenCalledTimes(1);
  });

  it('links each page so it can be opened or shared, keeping the filters', async () => {
    signIn(USER);
    vi.mocked(jobApi.searchJobs).mockResolvedValue(pageOf(JOBS, { page: 1, totalElements: 95, totalPages: 5 }));
    renderWithProviders(<JobsPage />, '/jobs?skill=Java&page=2');

    const pagination = await screen.findByRole('navigation', { name: 'Pagination' });

    expect(pagination).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Page 2' })).toHaveAttribute('aria-current', 'page');
    expect(screen.getByRole('link', { name: 'Next' })).toHaveAttribute('href', '/jobs?skill=Java&page=3');
    expect(screen.getByRole('link', { name: 'Previous' })).toHaveAttribute('href', '/jobs?skill=Java');
    expect(screen.getByText('Page 2 of 5')).toBeInTheDocument();
  });
});

describe('JobsPage: admin controls', () => {
  it('shows "+ Add Job" and an Edit link per row to an ADMIN', async () => {
    signIn(ADMIN);
    renderWithProviders(<JobsPage />, '/jobs');

    expect(await screen.findByRole('link', { name: 'Edit Backend Developer' })).toHaveAttribute('href', '/jobs/12/edit');
    expect(screen.getByRole('link', { name: 'Edit Data Engineer' })).toHaveAttribute('href', '/jobs/45/edit');
    expect(screen.getByRole('link', { name: '+ Add Job' })).toHaveAttribute('href', '/jobs/new');
  });

  it('shows neither to a USER', async () => {
    signIn(USER);
    renderWithProviders(<JobsPage />, '/jobs');

    await screen.findByRole('link', { name: 'Backend Developer' });
    expect(screen.queryByRole('link', { name: '+ Add Job' })).not.toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /^Edit/ })).not.toBeInTheDocument();
  });
});
