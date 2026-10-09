import { Link, type LinkProps } from 'react-router';

import { buttonClassName, type ButtonSize, type ButtonVariant } from './buttonStyles';

interface LinkButtonProps extends LinkProps {
  variant?: ButtonVariant;
  size?: ButtonSize;
}

/** Navigation that looks like a button. It is still a link: it goes somewhere, it does not act. */
export function LinkButton({ variant = 'secondary', size = 'md', className, ...rest }: LinkButtonProps) {
  return <Link className={buttonClassName(variant, size, typeof className === 'string' ? className : undefined)} {...rest} />;
}
