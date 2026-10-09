import { useState, type FormEvent } from 'react';

import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { TextField } from '@/components/Field';
import { useAuth } from '@/context/AuthContext';
import { useFocusFirstInvalid } from '@/hooks/useFocusFirstInvalid';
import { asApiError } from '@/services/apiError';
import { describeError } from '@/utils/errorMessages';
import { mapFieldErrors } from '@/utils/fieldErrors';

import styles from './AuthLayout.module.css';
import { LOGIN_FIELDS, validateLogin, type LoginErrors, type LoginValues } from './authValidation';

/**
 * Signs the user in. On success nothing else happens here: the session appears in the auth
 * context and the route guard around this page moves the user on.
 */
export function LoginForm() {
  const { login } = useAuth();
  const [values, setValues] = useState<LoginValues>({ email: '', password: '' });
  const [errors, setErrors] = useState<LoginErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const { formRef, focusFirstInvalid } = useFocusFirstInvalid();

  const setField = (field: keyof LoginValues, value: string) => {
    setValues((current) => ({ ...current, [field]: value }));
  };

  async function submit() {
    setSubmitting(true);
    setFormError(null);
    try {
      await login({ email: values.email.trim(), password: values.password });
    } catch (error) {
      const apiError = asApiError(error);
      if (apiError.code === 'INVALID_CREDENTIALS') {
        setFormError('Incorrect email or password. Check both and try again.');
      } else if (apiError.fieldErrors) {
        const mapped = mapFieldErrors(apiError.fieldErrors, LOGIN_FIELDS);
        setErrors(mapped.fields);
        setFormError(mapped.unmatched.length > 0 ? mapped.unmatched.join(' ') : null);
        focusFirstInvalid();
      } else {
        setFormError(describeError(apiError));
      }
      setSubmitting(false);
    }
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const validation = validateLogin(values);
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
        autoComplete="current-password"
        value={values.password}
        error={errors.password}
        onChange={(event) => {
          setField('password', event.target.value);
        }}
      />
      <Button type="submit" variant="primary" className={styles.submit} loading={submitting}>
        {submitting ? 'Signing in…' : 'Sign in'}
      </Button>
    </form>
  );
}
