import { Link } from 'react-router';

import { AuthLayout } from '@/features/auth/AuthLayout';
import { RegisterForm } from '@/features/auth/RegisterForm';
import { useDocumentTitle } from '@/hooks/useDocumentTitle';
import { paths } from '@/routes/paths';

export function RegisterPage() {
  useDocumentTitle('Create account');

  return (
    <AuthLayout
      title="Create your account"
      subtitle="It takes a minute. You will be signed in straight away."
      footer={
        <>
          Already have an account? <Link to={paths.login}>Sign in</Link>
        </>
      }
    >
      <RegisterForm />
    </AuthLayout>
  );
}
