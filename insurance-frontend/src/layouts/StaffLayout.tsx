import clsx from 'clsx';
import { ClipboardList, FileStack, LayoutDashboard, LogOut, Menu, ScrollText, Users, UserCog, X } from 'lucide-react';
import { Suspense, useState } from 'react';
import { NavLink, Outlet } from 'react-router';
import { Logo } from '../components/Logo';
import { Spinner } from '../components/ui';
import { useAuth } from '../lib/auth';

export function StaffLayout() {
  const { user, signOut } = useAuth();
  const [open, setOpen] = useState(false);
  const isAdmin = user?.role === 'ADMIN';

  const nav = [
    { to: '/staff', label: 'Overview', icon: LayoutDashboard, end: true },
    { to: '/staff/claims', label: 'Review queue', icon: ClipboardList },
    { to: '/staff/customers', label: 'Customers', icon: Users },
    { to: '/staff/policies', label: 'Policies', icon: FileStack },
  ];
  const adminNav = [
    { to: '/staff/users', label: 'Team accounts', icon: UserCog },
    { to: '/staff/audit', label: 'Audit log', icon: ScrollText },
  ];

  const link = ({ isActive }: { isActive: boolean }) => clsx(
    'flex items-center gap-3 rounded-md px-3 py-2 text-sm font-semibold transition-colors',
    isActive ? 'bg-white/12 text-white' : 'text-white/70 hover:bg-white/8 hover:text-white');

  const sidebar = (
    <div className="flex h-full flex-col bg-ink px-4 py-5">
      <div className="px-2"><Logo light /></div>
      <nav className="mt-8 space-y-1" aria-label="Main">
        {nav.map((n) => (
          <NavLink key={n.to} to={n.to} end={n.end} className={link} onClick={() => setOpen(false)}>
            <n.icon className="size-4" aria-hidden />{n.label}
          </NavLink>
        ))}
      </nav>
      {isAdmin && (
        <nav className="mt-6 space-y-1 border-t border-white/10 pt-6" aria-label="Admin">
          {adminNav.map((n) => (
            <NavLink key={n.to} to={n.to} className={link} onClick={() => setOpen(false)}>
              <n.icon className="size-4" aria-hidden />{n.label}
            </NavLink>
          ))}
        </nav>
      )}
      <div className="mt-auto border-t border-white/10 px-2 pt-4">
        <p className="truncate text-sm font-semibold text-white">{user?.fullName}</p>
        <p className="text-[12.5px] text-white/60">{user?.role === 'ADMIN' ? 'Admin' : 'Claims adjuster'}</p>
        <button onClick={signOut} className="mt-3 inline-flex items-center gap-2 text-sm text-white/70 hover:text-white">
          <LogOut className="size-4" aria-hidden />Sign out
        </button>
      </div>
    </div>
  );

  return (
    <div className="min-h-dvh lg:grid lg:grid-cols-[240px_1fr]">
      <aside className="sticky top-0 hidden h-dvh lg:block">{sidebar}</aside>

      <div className="flex items-center justify-between bg-ink px-4 py-3 lg:hidden">
        <Logo light />
        <button onClick={() => setOpen(true)} className="text-white" aria-label="Open menu"><Menu /></button>
      </div>
      {open && (
        <div className="fixed inset-0 z-40 lg:hidden">
          <div className="absolute inset-0 bg-ink/50" onClick={() => setOpen(false)} />
          <div className="absolute inset-y-0 left-0 w-64">
            {sidebar}
            <button onClick={() => setOpen(false)} className="absolute right-3 top-4 text-white" aria-label="Close menu"><X /></button>
          </div>
        </div>
      )}

      <main className="min-w-0 px-4 py-6 sm:px-8 sm:py-8">
        <div className="mx-auto max-w-6xl"><Suspense fallback={<Spinner />}><Outlet /></Suspense></div>
      </main>
    </div>
  );
}
