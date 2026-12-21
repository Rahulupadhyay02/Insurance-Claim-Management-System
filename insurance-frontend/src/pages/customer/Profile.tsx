import { zodResolver } from '@hookform/resolvers/zod';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { toast } from 'sonner';
import { z } from 'zod';
import { Button, ErrorNote, Field, Input, Spinner } from '../../components/ui';
import { api } from '../../lib/api';

const schema = z.object({
  firstName: z.string().trim().min(1, 'Enter your first name').max(60),
  lastName: z.string().trim().min(1, 'Enter your last name').max(60),
  phone: z.string().regex(/^[0-9]{10}$/, 'Enter a 10-digit mobile number'),
  address: z.string().max(300),
});
type Form = z.infer<typeof schema>;

export function Profile() {
  const qc = useQueryClient();
  const [error, setError] = useState<unknown>(null);
  const { data: me, isLoading } = useQuery({ queryKey: ['me', 'customer'], queryFn: api.customers.me });
  const { register, handleSubmit, reset, formState: { errors, isSubmitting, isDirty } } = useForm<Form>({ resolver: zodResolver(schema) });

  useEffect(() => {
    if (me) reset({ firstName: me.firstName, lastName: me.lastName, phone: me.phone, address: me.address ?? '' });
  }, [me, reset]);

  if (isLoading || !me) return <Spinner />;

  const onSubmit = async (f: Form) => {
    setError(null);
    try {
      const updated = await api.customers.update(me.id, { ...f, email: me.email });
      qc.setQueryData(['me', 'customer'], updated);
      reset(f);
      toast.success('Profile saved');
    } catch (e) {
      setError(e);
    }
  };

  return (
    <div className="mx-auto max-w-xl">
      <h1 className="text-2xl font-extrabold">Profile</h1>
      <p className="mt-1 text-muted">We use these details to contact you about your claims.</p>
      <form onSubmit={handleSubmit(onSubmit)} noValidate className="mt-8 space-y-5 rounded-lg border border-line bg-surface p-6">
        {error ? <ErrorNote error={error} /> : null}
        <div className="grid grid-cols-2 gap-3">
          <Field label="First name" htmlFor="firstName" error={errors.firstName?.message}><Input id="firstName" {...register('firstName')} /></Field>
          <Field label="Last name" htmlFor="lastName" error={errors.lastName?.message}><Input id="lastName" {...register('lastName')} /></Field>
        </div>
        <Field label="Email" htmlFor="email" hint="This is your sign-in email. Contact us to change it.">
          <Input id="email" value={me.email} disabled readOnly />
        </Field>
        <Field label="Mobile number" htmlFor="phone" error={errors.phone?.message}><Input id="phone" inputMode="numeric" {...register('phone')} /></Field>
        <Field label="Address" htmlFor="address" error={errors.address?.message}><Input id="address" {...register('address')} /></Field>
        <div className="flex justify-end"><Button type="submit" loading={isSubmitting} disabled={!isDirty}>Save changes</Button></div>
      </form>
    </div>
  );
}
