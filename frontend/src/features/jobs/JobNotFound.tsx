import { Card } from '@/components/Card';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { paths } from '@/routes/paths';

/** Shown for a job id that is malformed or that the server does not know. */
export function JobNotFound() {
  return (
    <Card>
      <EmptyState
        title="Job not found"
        message="This job posting does not exist or is no longer available."
        action={
          <LinkButton variant="primary" to={paths.jobs}>
            Browse all jobs
          </LinkButton>
        }
      />
    </Card>
  );
}
