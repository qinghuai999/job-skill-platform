import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import * as jobApi from '@/services/jobApi';
import { ROLES, apiError } from '@/test/fixtures';
import { LocationDisplay } from '@/test/render';
import type { RoleComparison } from '@/types/api';

import { ComparePage } from './ComparePage';

vi.mock('@/services/jobApi');

const COMPARISON: RoleComparison = {
  roles: [
    {
      roleId: 3,
      roleName: 'Data Engineer',
      jobCount: 1280,
      averageSalary: 135000,
      currentCount: 236,
      previousCount: 200,
      growthRate: 0.18,
      isNew: false,
      topSkills: [
        { skillId: 2, skillName: 'Python', jobCount: 1100 },
        { skillId: 5, skillName: 'SQL', jobCount: 980 },
        { skillId: 9, skillName: 'Spark', jobCount: 640 },
      ],
    },
    {
      roleId: 1,
      roleName: 'Backend Developer',
      jobCount: 14,
      averageSalary: null,
      currentCount: 14,
      previousCount: 0,
      growthRate: null,
      isNew: true,
      topSkills: [{ skillId: 1, skillName: 'Java', jobCount: 12 }],
    },
  ],
};

function renderCompare(route: string) {
  const user = userEvent.setup();
  render(
    <MemoryRouter initialEntries={[route]}>
      <ComparePage />
      <LocationDisplay />
    </MemoryRouter>,
  );
  return user;
}

const currentLocation = () => screen.getByTestId('location').textContent;
const cellsOf = (rowName: string) => within(screen.getByRole('row', { name: new RegExp(`^${rowName}`) })).getAllByRole('cell');

beforeEach(() => {
  vi.mocked(jobApi.getRoles).mockResolvedValue(ROLES);
  vi.mocked(jobApi.compareRoles).mockResolvedValue(COMPARISON);
});

describe('ComparePage', () => {
  it('asks for two roles before comparing anything', async () => {
    renderCompare('/compare');

    expect(await screen.findByLabelText('First role')).toBeInTheDocument();
    expect(screen.getByText('Choose two roles to compare')).toBeInTheDocument();
    expect(jobApi.compareRoles).not.toHaveBeenCalled();
  });

  it('keeps the selection in the query string and compares once both roles are chosen', async () => {
    const user = renderCompare('/compare');

    await user.selectOptions(await screen.findByLabelText('First role'), 'Data Engineer');
    expect(currentLocation()).toBe('/compare?a=3');
    expect(jobApi.compareRoles).not.toHaveBeenCalled();

    await user.selectOptions(screen.getByLabelText('Second role'), 'Backend Developer');
    expect(currentLocation()).toBe('/compare?a=3&b=1');
    expect(await screen.findByRole('table')).toBeInTheDocument();
    expect(jobApi.compareRoles).toHaveBeenCalledWith(3, 1, expect.any(AbortSignal));
  });

  it('prevents choosing the same role on both sides', async () => {
    renderCompare('/compare?a=3');

    const second = await screen.findByLabelText('Second role');
    expect(within(second).getByRole('option', { name: 'Data Engineer' })).toBeDisabled();
    expect(within(second).getByRole('option', { name: 'Backend Developer' })).toBeEnabled();
  });

  it('restores a shared comparison from the URL and shows every metric', async () => {
    renderCompare('/compare?a=3&b=1');

    expect(await screen.findByRole('columnheader', { name: 'Data Engineer' })).toBeInTheDocument();
    expect(screen.getByRole('columnheader', { name: 'Backend Developer' })).toBeInTheDocument();
    expect(await screen.findByLabelText('First role')).toHaveValue('3');

    expect(cellsOf('Job postings')[0]).toHaveTextContent('1,280');
    expect(cellsOf('Average salary')[0]).toHaveTextContent('$135,000');
    expect(cellsOf('30-day growth')[0]).toHaveTextContent('+18%');
    expect(cellsOf('30-day growth')[0]).toHaveTextContent('236 postings in the last 30 days, 200 in the 30 days before.');
    const topSkills = within(cellsOf('Top skills')[0] as HTMLElement).getAllByRole('listitem');
    expect(topSkills.map((item) => item.textContent)).toEqual(['Python1,100 jobs', 'SQL980 jobs', 'Spark640 jobs']);
  });

  it('handles a null average salary and a new role', async () => {
    renderCompare('/compare?a=3&b=1');
    await screen.findByRole('table');

    expect(cellsOf('Average salary')[1]).toHaveTextContent('Not available');
    expect(cellsOf('30-day growth')[1]).toHaveTextContent('New');
    expect(cellsOf('30-day growth')[1]).not.toHaveTextContent('%');
    expect(cellsOf('30-day growth')[1]).toHaveTextContent('none in the 30 days before');
    expect(within(cellsOf('Top skills')[1] as HTMLElement).getAllByRole('listitem')).toHaveLength(1);
  });

  it('swaps the two roles', async () => {
    const user = renderCompare('/compare?a=3&b=1');
    await screen.findByRole('table');

    await user.click(screen.getByRole('button', { name: /Swap/ }));

    expect(currentLocation()).toBe('/compare?a=1&b=3');
    expect(jobApi.compareRoles).toHaveBeenLastCalledWith(1, 3, expect.any(AbortSignal));
  });

  it('refuses to compare a role with itself when the URL says so', async () => {
    renderCompare('/compare?a=3&b=3');

    expect(await screen.findByText('Choose two different roles to compare.')).toBeInTheDocument();
    expect(jobApi.compareRoles).not.toHaveBeenCalled();
  });

  it('explains an unknown role and a failed comparison differently', async () => {
    vi.mocked(jobApi.compareRoles).mockRejectedValueOnce(apiError(404, 'ROLE_NOT_FOUND', 'Role 99 does not exist'));
    renderCompare('/compare?a=3&b=99');
    expect(await screen.findByText('Role not found')).toBeInTheDocument();
  });

  it('offers a retry when the comparison fails, and keeps the selectors usable', async () => {
    vi.mocked(jobApi.compareRoles).mockRejectedValueOnce(apiError(500, 'INTERNAL_ERROR')).mockResolvedValueOnce(COMPARISON);
    const user = renderCompare('/compare?a=3&b=1');

    expect(await screen.findByText('The comparison could not be loaded')).toBeInTheDocument();
    expect(screen.getByLabelText('First role')).toBeEnabled();

    await user.click(screen.getByRole('button', { name: 'Try again' }));
    expect(await screen.findByRole('table')).toBeInTheDocument();
  });

  it('shows an error with retry when the role list cannot be loaded', async () => {
    vi.mocked(jobApi.getRoles).mockRejectedValue(apiError(0, 'NETWORK_ERROR'));
    renderCompare('/compare');

    expect(await screen.findByText('Roles could not be loaded')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Try again' })).toBeInTheDocument();
  });
});
