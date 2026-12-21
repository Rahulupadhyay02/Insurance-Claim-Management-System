import { zodResolver } from '@hookform/resolvers/zod';
import { useForm } from 'react-hook-form';
import { Link, Navigate, useLocation, useNavigate } from 'react-router';
import { z } from 'zod';
import { useState } from 'react';
import { Button, ErrorNote, Field, Input } from '../../components/ui';
import { api } from '../../lib/api';
import { homeFor, useAuth } from '../../lib/auth';
import { AuthShell } from './AuthShell';

const schema = z.object({
  email: z.string().trim().min(1, 'Enter your email').email('Enter a valid email'),
  password: z.string().min(1, 'Enter your password'),
});
type Form = z.infer<typeof schema>;

const showDemo = import.meta.env.VITE_SHOW_DEMO_LOGINS !== 'false';
const demoAccounts = [
  { label: 'Customer', who: 'Priya Sharma', email: 'priya@demo.icms', password: 'Customer@1234' },
  { label: 'Adjuster', who: 'Vikram', email: 'adjuster@demo.icms', password: 'Adjuster@1234' },
  { label: 'Admin', who: 'Aisha', email: 'admin@demo.icms', password: 'Admin@1234' },
];

export function Login() {
  const { user, signIn } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [error, setError] = useState<unknown>(null);
  const { register, handleSubmit, setValue, formState: { errors, isSubmitting } } = useForm<Form>({ resolver: zodResolver(schema) });

  if (user) return <Navigate to={homeFor(user)} replace />;

  const onSubmit = async (f: Form) => {
    setError(null);
    try {
      const res = await api.auth.login(f.email, f.password);
      signIn(res);
      const from = (location.state as { from?: string } | null)?.from;
      navigate(from && from.startsWith(homeFor(res.user)) ? from : homeFor(res.user), { replace: true });
    } catch (e) {
      setError(e);
    }
  };

  return (
    <AuthShell>
      <h2 className="text-2xl font-extrabold">Sign in</h2>
      <p className="mt-1 text-muted">New here? <Link to="/register" className="font-semibold text-ink underline underline-offset-4">Create an account</Link></p>

      <form onSubmit={handleSubmit(onSubmit)} className="mt-8 space-y-4" noValidate>
        {error ? <ErrorNote error={error} /> : null}
        <Field label="Email" htmlFor="email" error={errors.email?.message}>
          <Input id="email" type="email" autoComplete="email" aria-invalid={!!errors.email} {...register('email')} />
        </Field>
        <Field label="Password" htmlFor="password" error={errors.password?.message}>
          <Input id="password" type="password" autoComplete="current-password" aria-invalid={!!errors.password} {...register('password')} />
        </Field>
        <Button type="submit" className="w-full" loading={isSubmitting}>Sign in</Button>
      </form>

      {showDemo && (
        <div className="mt-10 rounded-lg border border-line bg-surface p-4">
          <p className="text-sm font-semibold text-ink">Try a demo account</p>
          <p className="mt-0.5 text-[13px] text-muted">Fills in the form. Each role sees a different part of the app.</p>
          <div className="mt-3 grid grid-cols-3 gap-2">
            {demoAccounts.map((d) => (
              <button key={d.email} type="button"
                onClick={() => { setValue('email', d.email); setValue('password', d.password); }}
                className="rounded-md border border-line px-2 py-2 text-left hover:border-ink/40">
                <span className="block text-[13px] font-semibold text-ink">{d.label}</span>
                <span className="block text-[12px] text-muted">{d.who}</span>
              </button>
            ))}
          </div>
        </div>
      )}
    </AuthShell>
  );
}
