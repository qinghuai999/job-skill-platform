import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { useDocumentTitle } from '@/hooks/useDocumentTitle';
import { paths } from '@/routes/paths';

export function NotFoundPage() {
  useDocumentTitle('Page not found');

  return (
    <PageHeader
      title="Page not found"
      description="The page you are looking for does not exist or has moved."
      actions={
        <LinkButton variant="primary" to={paths.dashboard}>
          Go to the dashboard
        </LinkButton>
      }
    />
  );
}
