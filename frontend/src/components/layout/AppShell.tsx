import { Link, NavLink, Outlet } from 'react-router';

import { Badge } from '@/components/Badge';
import { Button } from '@/components/Button';
import { useAuth } from '@/context/AuthContext';
import { paths } from '@/routes/paths';
import { cx } from '@/utils/classNames';

import styles from './AppShell.module.css';

const NAV_ITEMS = [
  { to: paths.dashboard, label: 'Dashboard' },
  { to: paths.jobs, label: 'Jobs' },
  { to: paths.compare, label: 'Compare' },
  { to: paths.favourites, label: 'Favourites' },
  { to: paths.history, label: 'History' },
] as const;

/** The frame around every signed-in page: top navigation, account controls, page content. */
export function AppShell() {
  const { user, isAdmin, logout } = useAuth();

  return (
    <>
      <a className={styles.skipLink} href="#main-content">
        Skip to content
      </a>

      <header className={styles.header}>
        <div className={styles.bar}>
          <Link className={styles.brand} to={paths.dashboard}>
            <svg width="24" height="24" viewBox="0 0 32 32" aria-hidden="true">
              <rect width="32" height="32" rx="8" fill="var(--color-accent)" />
              <rect x="7" y="17" width="4" height="8" rx="1.5" fill="#fff" />
              <rect x="14" y="12" width="4" height="13" rx="1.5" fill="#fff" />
              <rect x="21" y="7" width="4" height="18" rx="1.5" fill="#fff" />
            </svg>
            <span className={styles.brandName}>Job Skill Analysis</span>
          </Link>

          <nav className={styles.nav} aria-label="Main">
            <ul className={styles.navList}>
              {NAV_ITEMS.map((item) => (
                <li key={item.to}>
                  <NavLink
                    to={item.to}
                    className={({ isActive }) => cx(styles.navLink, isActive && styles.navLinkActive)}
                  >
                    {item.label}
                  </NavLink>
                </li>
              ))}
            </ul>
          </nav>

          <div className={styles.account}>
            {user && (
              <div className={styles.user}>
                <span className={styles.userName} title={user.email}>
                  {user.displayName}
                </span>
                <Badge tone={isAdmin ? 'accent' : 'neutral'}>{isAdmin ? 'Admin' : 'User'}</Badge>
              </div>
            )}
            <Button size="sm" onClick={logout}>
              Log out
            </Button>
          </div>
        </div>
      </header>

      <main id="main-content" className={styles.main} tabIndex={-1}>
        <Outlet />
      </main>
    </>
  );
}
