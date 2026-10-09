import { PageHeader } from '@/components/PageHeader';
import { useAuth } from '@/context/AuthContext';
import { Dashboard } from '@/features/dashboard/Dashboard';
import { useDocumentTitle } from '@/hooks/useDocumentTitle';

export function DashboardPage() {
  useDocumentTitle('Dashboard');
  const { user } = useAuth();

  return (
    <>
      <PageHeader
        title="Dashboard"
        description={`${user ? `Welcome back, ${user.displayName}. ` : ''}Here is what the job market looks like right now.`}
      />
      <Dashboard />
    </>
  );
}
