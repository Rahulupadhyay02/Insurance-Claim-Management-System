import clsx from 'clsx';
import { LogOut } from 'lucide-react';
import { Link, NavLink, Outlet } from 'react-router';
import { Logo } from '../components/Logo';
import { useAuth } from '../lib/auth';

export function CustomerLayout() {
  const { user, signOut } = useAuth();
  const link = ({ isActive }: { isActive: boolean }) => clsx(
    'rounded-md px-3 py-1.5 text-sm font-semibold', isActive ? 'bg-ink-faint text-ink' : 'text-muted hover:text-ink');
  return (
    <div className="min-h-dvh">
      <header className="border-b border-line bg-surface">
        <div className="mx-auto flex max-w-5xl flex-wrap items-center gap-4 px-4 py-3 sm:px-6">
          <Link to="/app" aria-label="ClaimDesk home"><Logo /></Link>
          <nav className="flex gap-1" aria-label="Main">
            <NavLink to="/app" end className={link}>My claims</NavLink>
            <NavLink to="/app/claims/new" className={link}>File a claim</NavLink>
            <NavLink to="/app/profile" className={link}>Profile</NavLink>
          </nav>
          <div className="ml-auto flex items-center gap-3">
            <span className="hidden text-sm text-muted sm:inline">{user?.fullName}</span>
            <button onClick={signOut} className="inline-flex items-center gap-1.5 text-sm font-semibold text-ink" aria-label="Sign out">
              <LogOut className="size-4" aria-hidden /><span className="hidden sm:inline">Sign out</span>
            </button>
          </div>
        </div>
      </header>
      <main className="mx-auto max-w-5xl px-4 py-8 sm:px-6"><Outlet /></main>
    </div>
  );
}
