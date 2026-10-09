import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router';

import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { TextField } from '@/components/Field';
import { useAuth } from '@/context/AuthContext';
import { useFocusFirstInvalid } from '@/hooks/useFocusFirstInvalid';
import { asApiError, type ApiError } from '@/services/apiError';
import * as authApi from '@/services/authApi';
import { flashState } from '@/routes/navigationState';
import { paths } from '@/routes/paths';
import { describeError } from '@/utils/errorMessages';
import { mapFieldErrors } from '@/utils/fieldErrors';

import styles from './AuthLayout.module.css';
import {
  PASSWORD_MAX_LENGTH,
  PASSWORD_MIN_LENGTH,
  REGISTER_FIELDS,
  validateRegister,
  type RegisterErrors,
  type RegisterValues,
} from './authValidation';

/**
 * Creates an account and then signs in with the same credentials, because registering returns
 * the user but no token. If that sign-in fails the account still exists, so the user is sent
 * to the login page rather than shown a registration error.
 */
export function RegisterForm() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [values, setValues] = useState<RegisterValues>({ displayName: '', email: '', password: '' });
  const [errors, setErrors] = useState<RegisterErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const { formRef, focusFirstInvalid } = useFocusFirstInvalid();

  const setField = (field: keyof RegisterValues, value: string) => {
    setValues((current) => ({ ...current, [field]: value }));
  };

  function showRegistrationError(apiError: ApiError) {
    if (apiError.code === 'EMAIL_ALREADY_REGISTERED') {
      setErrors({ email: 'An account with this email already exists. Sign in instead, or use another email.' });
      focusFirstInvalid();
    } else if (apiError.fieldErrors) {
      const mapped = mapFieldErrors(apiError.fieldErrors, REGISTER_FIELDS);
      setErrors(mapped.fields);
      setFormError(mapped.unmatched.length > 0 ? mapped.unmatched.join(' ') : null);
      focusFirstInvalid();
    } else {
      setFormError(describeError(apiError));
    }
  }

  async function submit() {
    setSubmitting(true);
    setFormError(null);

    const email = values.email.trim();
    try {
      await authApi.register({ email, password: values.password, displayName: values.displayName.trim() });
    } catch (error) {
      showRegistrationError(asApiError(error));
      setSubmitting(false);
      return;
    }

    try {
      // The guest-only route guard takes the user to the dashboard once the session exists.
      await login({ email, password: values.password });
    } catch {
      void navigate(paths.login, { state: flashState('Your account was created. Sign in to continue.') });
    }
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const validation = validateRegister(values);
    setErrors(validation);
    if (Object.keys(validation).length > 0) {
      focusFirstInvalid();
      return;
    }
    void submit();
  }

  return (
    <form ref={formRef} className={styles.form} onSubmit={handleSubmit} noValidate>
      {formError && <Alert tone="error">{formError}</Alert>}
      <TextField
        label="Display name"
        name="displayName"
        autoComplete="name"
        value={values.displayName}
        error={errors.displayName}
        onChange={(event) => {
          setField('displayName', event.target.value);
        }}
      />
      <TextField
        label="Email"
        name="email"
        type="email"
        autoComplete="email"
        value={values.email}
        error={errors.email}
        onChange={(event) => {
          setField('email', event.target.value);
        }}
      />
      <TextField
        label="Password"
        name="password"
        type="password"
        autoComplete="new-password"
        hint={`${PASSWORD_MIN_LENGTH} to ${PASSWORD_MAX_LENGTH} characters.`}
        value={values.password}
        error={errors.password}
        onChange={(event) => {
          setField('password', event.target.value);
        }}
      />
      <Button type="submit" variant="primary" className={styles.submit} loading={submitting}>
        {submitting ? 'Creating account…' : 'Create account'}
      </Button>
    </form>
  );
}
