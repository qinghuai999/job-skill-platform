import type { ReactNode } from 'react';

import styles from './AuthLayout.module.css';

interface AuthLayoutProps {
  title: string;
  subtitle: string;
  /** A message shown above the form, e.g. why the user was signed out. */
  notice?: ReactNode;
  /** The link to the other auth page. */
  footer: ReactNode;
  children: ReactNode;
}

/** The centred card shared by the login and register pages. */
export function AuthLayout({ title, subtitle, notice, footer, children }: AuthLayoutProps) {
  return (
    <main className={styles.page}>
      <div className={styles.panel}>
        <p className={styles.brand}>
          <svg width="28" height="28" viewBox="0 0 32 32" aria-hidden="true">
            <rect width="32" height="32" rx="8" fill="var(--color-accent)" />
            <rect x="7" y="17" width="4" height="8" rx="1.5" fill="#fff" />
            <rect x="14" y="12" width="4" height="13" rx="1.5" fill="#fff" />
            <rect x="21" y="7" width="4" height="18" rx="1.5" fill="#fff" />
          </svg>
          Job Skill Analysis
        </p>
        <div className={styles.card}>
          <h1 className={styles.title}>{title}</h1>
          <p className={styles.subtitle}>{subtitle}</p>
          {notice && <div className={styles.notice}>{notice}</div>}
          {children}
        </div>
        <p className={styles.footer}>{footer}</p>
      </div>
    </main>
  );
}
