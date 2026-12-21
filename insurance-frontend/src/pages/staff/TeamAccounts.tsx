import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus } from 'lucide-react';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { toast } from 'sonner';
import { z } from 'zod';
import { Button, Dialog, ErrorNote, Field, Input, PageHeader, Select, Spinner } from '../../components/ui';
import { api } from '../../lib/api';
import { useAuth } from '../../lib/auth';
import { relative } from '../../lib/format';
import type { User } from '../../lib/types';

const schema = z.object({
  fullName: z.string().trim().min(1, 'Enter their name').max(120),
  email: z.string().trim().email('Enter a valid email'),
  password: z.string().min(8, 'Use at least 8 characters').max(72)
    .regex(/[a-z]/, 'Add a lowercase letter').regex(/[A-Z]/, 'Add an uppercase letter').regex(/\d/, 'Add a number'),
  role: z.enum(['ADJUSTER', 'ADMIN']),
});
type Form = z.infer<typeof schema>;

const roleName = { CUSTOMER: 'Customer', ADJUSTER: 'Adjuster', ADMIN: 'Admin' } as const;

function AddMember({ open, onClose }: { open: boolean; onClose: () => void }) {
  const qc = useQueryClient();
  const [error, setError] = useState<unknown>(null);
  const { register, handleSubmit, reset, formState: { errors, isSubmitting } } = useForm<Form>({
    resolver: zodResolver(schema), defaultValues: { role: 'ADJUSTER' },
  });
  const onSubmit = async (f: Form) => {
    setError(null);
    try {
      const u = await api.admin.createUser(f);
      toast.success(`${u.fullName} can now sign in`);
      qc.invalidateQueries({ queryKey: ['users'] });
      reset();
      onClose();
    } catch (e) { setError(e); }
  };
  return (
    <Dialog open={open} onClose={onClose} title="Add a team member">
      <form onSubmit={handleSubmit(onSubmit)} noValidate className="space-y-4">
        {error ? <ErrorNote error={error} /> : null}
        <Field label="Full name" htmlFor="fullName" error={errors.fullName?.message}><Input id="fullName" {...register('fullName')} /></Field>
        <Field label="Work email" htmlFor="email" error={errors.email?.message}><Input id="email" type="email" {...register('email')} /></Field>
        <Field label="Temporary password" htmlFor="password" error={errors.password?.message} hint="Share it privately and ask them to keep it safe.">
          <Input id="password" type="password" autoComplete="new-password" {...register('password')} />
        </Field>
        <Field label="Role" htmlFor="role" hint="Adjusters review claims. Admins also approve high-risk claims and manage the team.">
          <Select id="role" {...register('role')}><option value="ADJUSTER">Adjuster</option><option value="ADMIN">Admin</option></Select>
        </Field>
        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="ghost" onClick={onClose}>Cancel</Button>
          <Button type="submit" loading={isSubmitting}>Add member</Button>
        </div>
      </form>
    </Dialog>
  );
}

export function TeamAccounts() {
  const { user: me } = useAuth();
  const qc = useQueryClient();
  const [open, setOpen] = useState(false);
  const { data, isLoading, error } = useQuery({ queryKey: ['users'], queryFn: api.admin.users });
  const onDone = (u: User, msg: string) => { toast.success(msg); qc.setQueryData<User[]>(['users'], (old) => old?.map((x) => (x.id === u.id ? u : x))); };
  const toggle = useMutation({
    mutationFn: (u: User) => api.admin.setEnabled(u.id, !u.enabled),
    onSuccess: (u) => onDone(u, u.enabled ? `${u.fullName} can sign in again` : `${u.fullName} can no longer sign in`),
    onError: (e: Error) => toast.error(e.message),
  });
  const unlock = useMutation({
    mutationFn: (u: User) => api.admin.unlock(u.id),
    onSuccess: (u) => onDone(u, `${u.fullName} is unlocked`),
    onError: (e: Error) => toast.error(e.message),
  });

  return (
    <>
      <PageHeader title="Team accounts" subtitle="Everyone who can sign in. Customers create their own accounts."
        actions={<Button icon={<Plus className="size-4" />} onClick={() => setOpen(true)}>Add team member</Button>} />
      <div className="overflow-hidden rounded-lg border border-line bg-surface">
        {isLoading ? <Spinner /> : error ? <div className="p-5"><ErrorNote error={error} /></div> : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[720px] text-sm">
              <thead className="border-b border-line bg-paper text-left text-[13px] text-muted">
                <tr><th className="px-5 py-2.5 font-semibold">Name</th><th className="px-3 py-2.5 font-semibold">Role</th><th className="px-3 py-2.5 font-semibold">Last sign-in</th><th className="px-3 py-2.5 font-semibold">Access</th><th className="px-3 py-2.5" /></tr>
              </thead>
              <tbody className="divide-y divide-line">
                {data?.map((u) => (
                  <tr key={u.id}>
                    <td className="px-5 py-3"><p className="font-semibold text-ink">{u.fullName}</p><p className="text-[12.5px] text-muted">{u.email}</p></td>
                    <td className="px-3 py-3">{roleName[u.role]}</td>
                    <td className="px-3 py-3 text-muted">{u.lastLoginAt ? relative(u.lastLoginAt) : 'Never'}</td>
                    <td className="px-3 py-3">
                      {!u.enabled ? <span className="font-semibold text-high">Turned off</span>
                        : u.locked ? <span className="font-semibold text-medium">Locked after failed sign-ins</span>
                        : <span className="text-low font-semibold">Can sign in</span>}
                    </td>
                    <td className="px-3 py-3 text-right">
                      <div className="flex justify-end gap-2">
                        {u.locked && <Button size="sm" variant="secondary" onClick={() => unlock.mutate(u)}>Unlock</Button>}
                        {u.id !== me?.id && (
                          <Button size="sm" variant={u.enabled ? 'ghost' : 'secondary'} onClick={() => toggle.mutate(u)}>
                            {u.enabled ? 'Turn off access' : 'Turn on access'}
                          </Button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
      <AddMember open={open} onClose={() => setOpen(false)} />
    </>
  );
}
