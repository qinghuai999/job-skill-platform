/**
 * Client-side checks for the auth forms. They mirror docs/API_CONTRACT.md so users get instant
 * feedback, but the server validates again and has the final say.
 */

export const EMAIL_MAX_LENGTH = 255;
export const PASSWORD_MIN_LENGTH = 8;
export const PASSWORD_MAX_LENGTH = 72;
export const DISPLAY_NAME_MAX_LENGTH = 100;

/**
 * Deliberately loose (something@something): the server decides what a valid address is, and a
 * stricter pattern here could reject an address the server accepts.
 */
const EMAIL_SHAPE = /^[^\s@]+@[^\s@]+$/;

export interface LoginValues {
  email: string;
  password: string;
}

export type LoginErrors = Partial<Record<keyof LoginValues, string>>;

export const LOGIN_FIELDS = ['email', 'password'] as const satisfies readonly (keyof LoginValues)[];

/** Login only checks that both fields are filled in; anything more would leak the rules. */
export function validateLogin(values: LoginValues): LoginErrors {
  const errors: LoginErrors = {};
  if (values.email.trim() === '') {
    errors.email = 'Enter your email address.';
  }
  if (values.password === '') {
    errors.password = 'Enter your password.';
  }
  return errors;
}

export interface RegisterValues {
  displayName: string;
  email: string;
  password: string;
}

export type RegisterErrors = Partial<Record<keyof RegisterValues, string>>;

export const REGISTER_FIELDS = ['displayName', 'email', 'password'] as const satisfies readonly (keyof RegisterValues)[];

export function validateRegister(values: RegisterValues): RegisterErrors {
  const errors: RegisterErrors = {};

  const displayName = values.displayName.trim();
  if (displayName === '') {
    errors.displayName = 'Enter a display name.';
  } else if (displayName.length > DISPLAY_NAME_MAX_LENGTH) {
    errors.displayName = `Display name must be ${DISPLAY_NAME_MAX_LENGTH} characters or fewer.`;
  }

  const email = values.email.trim();
  if (email === '') {
    errors.email = 'Enter your email address.';
  } else if (!EMAIL_SHAPE.test(email)) {
    errors.email = 'Enter a valid email address, like name@example.com.';
  } else if (email.length > EMAIL_MAX_LENGTH) {
    errors.email = `Email must be ${EMAIL_MAX_LENGTH} characters or fewer.`;
  }

  if (values.password === '') {
    errors.password = 'Choose a password.';
  } else if (values.password.length < PASSWORD_MIN_LENGTH) {
    errors.password = `Password must be at least ${PASSWORD_MIN_LENGTH} characters.`;
  } else if (values.password.length > PASSWORD_MAX_LENGTH) {
    errors.password = `Password must be ${PASSWORD_MAX_LENGTH} characters or fewer.`;
  }

  return errors;
}
