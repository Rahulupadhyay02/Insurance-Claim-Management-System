import { lazy, Suspense, type ReactNode } from 'react';
import { createBrowserRouter, Navigate, RouterProvider, useLocation } from 'react-router';
import { Spinner } from './components/ui';
import { CustomerLayout } from './layouts/CustomerLayout';
import { homeFor, useAuth } from './lib/auth';
import type { Role } from './lib/types';
import { Login } from './pages/auth/Login';
import { Register } from './pages/auth/Register';
import { CustomerClaim } from './pages/customer/CustomerClaim';
import { CustomerHome } from './pages/customer/CustomerHome';
import { NewClaim } from './pages/customer/NewClaim';
import { Profile } from './pages/customer/Profile';
import { NotFound } from './pages/NotFound';

// Staff pages (and the chart library) load only when a staff member signs in.
const StaffLayout = lazy(() => import('./layouts/StaffLayout').then((m) => ({ default: m.StaffLayout })));
const AuditLogPage = lazy(() => import('./pages/staff/AuditLogPage').then((m) => ({ default: m.AuditLogPage })));
const ClaimReview = lazy(() => import('./pages/staff/ClaimReview').then((m) => ({ default: m.ClaimReview })));
const Customers = lazy(() => import('./pages/staff/Customers').then((m) => ({ default: m.Customers })));
const Overview = lazy(() => import('./pages/staff/Overview').then((m) => ({ default: m.Overview })));
const Policies = lazy(() => import('./pages/staff/Policies').then((m) => ({ default: m.Policies })));
const Queue = lazy(() => import('./pages/staff/Queue').then((m) => ({ default: m.Queue })));
const TeamAccounts = lazy(() => import('./pages/staff/TeamAccounts').then((m) => ({ default: m.TeamAccounts })));

/**
 * Hides pages from the wrong roles. This is for a clean experience only:
 * the real protection is on the server, which checks every request.
 */
function RequireRole({ roles, children }: { roles: Role[]; children: ReactNode }) {
  const { user, loading } = useAuth();
  const location = useLocation();
  if (loading) return <Spinner />;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  if (!roles.includes(user.role)) return <Navigate to={homeFor(user)} replace />;
  return <>{children}</>;
}

function Home() {
  const { user, loading } = useAuth();
  if (loading) return <Spinner />;
  return <Navigate to={user ? homeFor(user) : '/login'} replace />;
}

const router = createBrowserRouter([
  { path: '/', element: <Home /> },
  { path: '/login', element: <Login /> },
  { path: '/register', element: <Register /> },
  {
    path: '/app',
    element: <RequireRole roles={['CUSTOMER']}><CustomerLayout /></RequireRole>,
    children: [
      { index: true, element: <CustomerHome /> },
      { path: 'claims/new', element: <NewClaim /> },
      { path: 'claims/:id', element: <CustomerClaim /> },
      { path: 'profile', element: <Profile /> },
    ],
  },
  {
    path: '/staff',
    element: <RequireRole roles={['ADJUSTER', 'ADMIN']}><Suspense fallback={<Spinner />}><StaffLayout /></Suspense></RequireRole>,
    children: [
      { index: true, element: <Overview /> },
      { path: 'claims', element: <Queue /> },
      { path: 'claims/:id', element: <ClaimReview /> },
      { path: 'customers', element: <Customers /> },
      { path: 'policies', element: <Policies /> },
      { path: 'users', element: <RequireRole roles={['ADMIN']}><TeamAccounts /></RequireRole> },
      { path: 'audit', element: <RequireRole roles={['ADMIN']}><AuditLogPage /></RequireRole> },
    ],
  },
  { path: '*', element: <NotFound /> },
]);

export default function App() {
  return <RouterProvider router={router} />;
}
