import { Component, type ErrorInfo, type ReactNode } from 'react';

import { Button } from './Button';
import styles from './StatePanel.module.css';

interface ErrorBoundaryProps {
  children: ReactNode;
}

interface ErrorBoundaryState {
  failed: boolean;
}

/**
 * Last line of defence against a blank screen: if rendering throws (a bug, or a response that
 * does not match the contract), show a message and a way out instead of an empty page.
 */
export class ErrorBoundary extends Component<ErrorBoundaryProps, ErrorBoundaryState> {
  override state: ErrorBoundaryState = { failed: false };

  static getDerivedStateFromError(): ErrorBoundaryState {
    return { failed: true };
  }

  override componentDidCatch(error: Error, info: ErrorInfo): void {
    console.error('Unhandled rendering error', error, info.componentStack);
  }

  override render(): ReactNode {
    if (!this.state.failed) {
      return this.props.children;
    }
    return (
      <div className={styles.panel} role="alert">
        <p className={styles.title}>Something went wrong</p>
        <p className={styles.message}>The page could not be displayed. Reloading usually fixes this.</p>
        <div className={styles.action}>
          <Button
            variant="primary"
            onClick={() => {
              window.location.reload();
            }}
          >
            Reload page
          </Button>
        </div>
      </div>
    );
  }
}
