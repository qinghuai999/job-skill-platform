import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import { describe, expect, it, vi } from 'vitest';

import { ROLES, SKILLS, apiError } from '@/test/fixtures';
import type { JobWriteRequest } from '@/types/api';

import { JobForm } from './JobForm';
import { emptyJobForm, type JobFormValues } from './jobFormModel';

const COMPANIES = [{ id: 7, name: 'ABC Technology', industry: 'Software' }];

const FILLED: JobFormValues = {
  roleId: '1',
  title: 'Backend Developer',
  companyName: 'ABC Technology',
  location: 'Sydney',
  salaryMin: '110000',
  salaryMax: '140000',
  employmentType: 'FULL_TIME',
  postedDate: '2026-10-01',
  description: 'Build things.',
  skillIds: [1],
};

function renderForm(initialValues: JobFormValues, onSubmit = vi.fn<(request: JobWriteRequest) => Promise<void>>().mockResolvedValue()) {
  render(
    <MemoryRouter>
      <JobForm
        initialValues={initialValues}
        roles={ROLES}
        skills={SKILLS}
        companies={COMPANIES}
        submitLabel="Create job"
        cancelTo="/jobs"
        onSubmit={onSubmit}
      />
    </MemoryRouter>,
  );
  return { onSubmit, user: userEvent.setup() };
}

describe('JobForm', () => {
  it('blocks an empty submit, shows an error next to each required field and focuses the first', async () => {
    const { onSubmit, user } = renderForm(emptyJobForm(''));

    await user.click(screen.getByRole('button', { name: 'Create job' }));

    expect(onSubmit).not.toHaveBeenCalled();
    expect(screen.getByLabelText('Job title')).toHaveAccessibleDescription('Enter a job title.');
    expect(screen.getByLabelText('Role')).toHaveAccessibleDescription(expect.stringContaining('Choose a role.'));
    expect(screen.getByLabelText('Company')).toHaveAccessibleDescription(expect.stringContaining('Enter a company name.'));
    expect(screen.getByLabelText('Location')).toHaveAccessibleDescription('Enter a location.');
    expect(screen.getByLabelText('Employment type')).toHaveAccessibleDescription('Choose an employment type.');
    expect(screen.getByLabelText('Posted date')).toHaveAccessibleDescription('Choose the date the job was posted.');
    expect(screen.getByLabelText('Job title')).toBeInvalid();
    expect(screen.getByLabelText('Job title')).toHaveFocus();
  });

  it('rejects a maximum salary below the minimum', async () => {
    const { onSubmit, user } = renderForm({ ...FILLED, salaryMin: '140000', salaryMax: '110000' });

    await user.click(screen.getByRole('button', { name: 'Create job' }));

    expect(onSubmit).not.toHaveBeenCalled();
    expect(screen.getByLabelText(/Maximum salary/)).toBeInvalid();
    expect(screen.getByLabelText(/Maximum salary/)).toHaveAccessibleDescription(
      expect.stringContaining('Maximum salary must be at least the minimum salary.'),
    );
    expect(screen.getByLabelText(/Minimum salary/)).not.toBeInvalid();
  });

  it('submits what was entered as the request body from the contract', async () => {
    const { onSubmit, user } = renderForm(emptyJobForm('2026-10-01'));

    await user.type(screen.getByLabelText('Job title'), 'Data Engineer');
    await user.selectOptions(screen.getByLabelText('Role'), 'Data Engineer');
    await user.type(screen.getByLabelText('Company'), 'Brand New Pty Ltd');
    await user.type(screen.getByLabelText('Location'), 'Melbourne');
    await user.selectOptions(screen.getByLabelText('Employment type'), 'Contract');
    await user.type(screen.getByLabelText(/Minimum salary/), '120,000');
    await user.click(screen.getByRole('checkbox', { name: 'Python' }));
    await user.click(screen.getByRole('checkbox', { name: 'Spring Boot' }));
    await user.click(screen.getByRole('button', { name: 'Create job' }));

    expect(onSubmit).toHaveBeenCalledTimes(1);
    expect(onSubmit).toHaveBeenCalledWith({
      roleId: 3,
      title: 'Data Engineer',
      companyName: 'Brand New Pty Ltd',
      location: 'Melbourne',
      salaryMin: 120000,
      salaryMax: null,
      employmentType: 'CONTRACT',
      postedDate: '2026-10-01',
      description: null,
      skillIds: [2, 11],
    });
  });

  it('offers existing companies as suggestions while allowing free text', () => {
    renderForm(FILLED);
    const company = screen.getByLabelText('Company');
    const listId = company.getAttribute('list');

    expect(listId).toBeTruthy();
    expect(document.getElementById(listId ?? '')?.querySelector('option')).toHaveValue('ABC Technology');
  });

  it('groups skills by category and starts with the job’s skills selected', async () => {
    const { user } = renderForm(FILLED);

    const languages = within(screen.getByRole('group', { name: 'Programming language' }));
    expect(languages.getByRole('checkbox', { name: 'Java' })).toBeChecked();
    expect(languages.getByRole('checkbox', { name: 'Python' })).not.toBeChecked();
    expect(within(screen.getByRole('group', { name: 'Framework' })).getByRole('checkbox', { name: 'Spring Boot' })).not.toBeChecked();
    expect(screen.getByText('1 skill selected.')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Clear selection' }));
    expect(languages.getByRole('checkbox', { name: 'Java' })).not.toBeChecked();
  });

  it('maps server fieldErrors onto the fields they name', async () => {
    const onSubmit = vi.fn<(request: JobWriteRequest) => Promise<void>>().mockRejectedValue(
      apiError(400, 'VALIDATION_ERROR', 'Request is invalid', [
        { field: 'title', message: 'must not be blank' },
        { field: 'skillIds[0]', message: 'skill 999 does not exist' },
      ]),
    );
    const { user } = renderForm(FILLED, onSubmit);

    await user.click(screen.getByRole('button', { name: 'Create job' }));

    expect(await screen.findByText('Must not be blank')).toBeInTheDocument();
    expect(screen.getByLabelText('Job title')).toBeInvalid();
    expect(screen.getByLabelText('Job title')).toHaveFocus();
    expect(screen.getByRole('group', { name: 'Required skills' })).toHaveAccessibleDescription('Skill 999 does not exist');
    expect(screen.getByRole('button', { name: 'Create job' })).toBeEnabled();
  });

  it('shows a validation error that names no field at form level', async () => {
    const onSubmit = vi.fn<(request: JobWriteRequest) => Promise<void>>().mockRejectedValue(
      apiError(400, 'VALIDATION_ERROR', 'Role 99 does not exist'),
    );
    const { user } = renderForm(FILLED, onSubmit);

    await user.click(screen.getByRole('button', { name: 'Create job' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Role 99 does not exist');
  });

  it('explains a 403 clearly instead of failing silently', async () => {
    const onSubmit = vi.fn<(request: JobWriteRequest) => Promise<void>>().mockRejectedValue(apiError(403, 'FORBIDDEN', 'Access denied'));
    const { user } = renderForm(FILLED, onSubmit);

    await user.click(screen.getByRole('button', { name: 'Create job' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(/only administrators can do this/i);
    expect(screen.getByRole('button', { name: 'Create job' })).toBeEnabled();
  });

  it('disables the submit button while saving', async () => {
    const onSubmit = vi.fn<(request: JobWriteRequest) => Promise<void>>().mockReturnValue(new Promise(() => undefined));
    const { user } = renderForm(FILLED, onSubmit);

    await user.click(screen.getByRole('button', { name: 'Create job' }));

    expect(screen.getByRole('button', { name: 'Saving…' })).toBeDisabled();
    expect(onSubmit).toHaveBeenCalledTimes(1);
  });
});
