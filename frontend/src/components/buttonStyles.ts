import { cx } from '@/utils/classNames';

import styles from './Button.module.css';

export type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'danger';
export type ButtonSize = 'sm' | 'md';

/** Shared by <Button> and <LinkButton> so a link can look like a button without being one. */
export function buttonClassName(variant: ButtonVariant, size: ButtonSize, extra?: string): string {
  return cx(styles.button, styles[variant], styles[size], extra);
}
