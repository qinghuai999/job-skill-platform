import type { ReactNode } from 'react';
import { Link, useLocation } from 'react-router';

import { Alert } from '@/components/Alert';
import { useAuth } from '@/context/AuthContext';
import { AuthLayout } from '@/features/auth/AuthLayout';
import { LoginForm } from '@/features/auth/LoginForm';
import { useDocumentTitle } from '@/hooks/useDocumentTitle';
import { readFlash } from '@/routes/navigationState';
import { paths } from '@/routes/paths';

export function LoginPage() {
  useDocumentTitle('Sign in');
  const { sessionEndReason } = useAuth();
  const flash = readFlash(useLocation().state);

  let notice: ReactNode = null;
  if (flash) {
    notice = <Alert tone="success">{flash}</Alert>;
  } else if (sessionEndReason === 'expired') {
    notice = <Alert tone="info">Your session has expired. Please sign in again.</Alert>;
  }

  return (
    <AuthLayout
      title="Sign in"
      subtitle="Explore job market demand, trending roles and in-demand skills."
      notice={notice}
      footer={
        <>
          New here? <Link to={paths.register}>Create an account</Link>
        </>
      }
    >
      <LoginForm />
    </AuthLayout>
  );
}
