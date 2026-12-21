import { zodResolver } from '@hookform/resolvers/zod';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, Navigate, useNavigate } from 'react-router';
import { z } from 'zod';
import { Button, ErrorNote, Field, Input } from '../../components/ui';
import { api, ApiError } from '../../lib/api';
import { homeFor, useAuth } from '../../lib/auth';
import { AuthShell } from './AuthShell';

const schema = z.object({
  firstName: z.string().trim().min(1, 'Enter your first name').max(60),
  lastName: z.string().trim().min(1, 'Enter your last name').max(60),
  email: z.string().trim().email('Enter a valid email'),
  phone: z.string().regex(/^[0-9]{10}$/, 'Enter a 10-digit mobile number'),
  password: z.string()
    .min(8, 'Use at least 8 characters')
    .max(72, 'Use 72 characters or fewer')
    .regex(/[a-z]/, 'Add a lowercase letter')
    .regex(/[A-Z]/, 'Add an uppercase letter')
    .regex(/\d/, 'Add a number'),
  confirm: z.string(),
}).refine((d) => d.password === d.confirm, { message: 'Passwords do not match', path: ['confirm'] });
type Form = z.infer<typeof schema>;

export function Register() {
  const { user, signIn } = useAuth();
  const navigate = useNavigate();
  const [error, setError] = useState<unknown>(null);
  const { register, handleSubmit, setError: setFieldError, formState: { errors, isSubmitting } } =
    useForm<Form>({ resolver: zodResolver(schema) });

  if (user) return <Navigate to={homeFor(user)} replace />;

  const onSubmit = async ({ confirm: _c, ...data }: Form) => {
    setError(null);
    try {
      const res = await api.auth.register(data);
      signIn(res);
      navigate('/app', { replace: true });
    } catch (e) {
      if (e instanceof ApiError && e.fieldErrors) {
        Object.entries(e.fieldErrors).forEach(([k, v]) => setFieldError(k as keyof Form, { message: v }));
      }
      setError(e);
    }
  };

  return (
    <AuthShell>
      <h2 className="text-2xl font-extrabold">Create your account</h2>
      <p className="mt-1 text-muted">Already have one? <Link to="/login" className="font-semibold text-ink underline underline-offset-4">Sign in</Link></p>

      <form onSubmit={handleSubmit(onSubmit)} className="mt-8 space-y-4" noValidate>
        {error ? <ErrorNote error={error} /> : null}
        <div className="grid grid-cols-2 gap-3">
          <Field label="First name" htmlFor="firstName" error={errors.firstName?.message}>
            <Input id="firstName" autoComplete="given-name" aria-invalid={!!errors.firstName} {...register('firstName')} />
          </Field>
          <Field label="Last name" htmlFor="lastName" error={errors.lastName?.message}>
            <Input id="lastName" autoComplete="family-name" aria-invalid={!!errors.lastName} {...register('lastName')} />
          </Field>
        </div>
        <Field label="Email" htmlFor="email" error={errors.email?.message} hint="Use the email on your policy.">
          <Input id="email" type="email" autoComplete="email" aria-invalid={!!errors.email} {...register('email')} />
        </Field>
        <Field label="Mobile number" htmlFor="phone" error={errors.phone?.message}>
          <Input id="phone" inputMode="numeric" autoComplete="tel-national" aria-invalid={!!errors.phone} {...register('phone')} />
        </Field>
        <Field label="Password" htmlFor="password" error={errors.password?.message}
          hint="8+ characters with an uppercase letter, a lowercase letter and a number.">
          <Input id="password" type="password" autoComplete="new-password" aria-invalid={!!errors.password} {...register('password')} />
        </Field>
        <Field label="Confirm password" htmlFor="confirm" error={errors.confirm?.message}>
          <Input id="confirm" type="password" autoComplete="new-password" aria-invalid={!!errors.confirm} {...register('confirm')} />
        </Field>
        <Button type="submit" className="w-full" loading={isSubmitting}>Create account</Button>
      </form>
    </AuthShell>
  );
}
