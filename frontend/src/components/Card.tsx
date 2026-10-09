import { useId, type ReactNode } from 'react';

import { cx } from '@/utils/classNames';

import styles from './Card.module.css';

interface CardProps {
  title?: string;
  description?: string;
  /** Controls shown at the right of the header. */
  actions?: ReactNode;
  footer?: ReactNode;
  className?: string;
  children: ReactNode;
}

/** A titled surface. With a title it is a labelled region, so it appears in landmark navigation. */
export function Card({ title, description, actions, footer, className, children }: CardProps) {
  const titleId = useId();

  return (
    <section className={cx(styles.card, className)} aria-labelledby={title ? titleId : undefined}>
      {(title || actions) && (
        <header className={styles.header}>
          <div>
            {title && (
              <h2 id={titleId} className={styles.title}>
                {title}
              </h2>
            )}
            {description && <p className={styles.description}>{description}</p>}
          </div>
          {actions}
        </header>
      )}
      <div className={styles.body}>{children}</div>
      {footer && <footer className={styles.footer}>{footer}</footer>}
    </section>
  );
}
