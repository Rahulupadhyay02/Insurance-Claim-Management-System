import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Search } from 'lucide-react';
import { useMemo, useState } from 'react';
import { toast } from 'sonner';
import { Button, Dialog, Empty, ErrorNote, Field, Input, PageHeader, Spinner } from '../../components/ui';
import { api } from '../../lib/api';
import { useAuth } from '../../lib/auth';
import { date } from '../../lib/format';
import type { Customer } from '../../lib/types';

/** For customer records created before logins existed: an admin creates the sign-in. */
function CreateLogin({ customer, onClose }: { customer: Customer | null; onClose: () => void }) {
  const qc = useQueryClient();
  const [password, setPassword] = useState('');
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);
  const strong = password.length >= 8 && /[a-z]/.test(password) && /[A-Z]/.test(password) && /\d/.test(password);

  async function submit() {
    if (!customer) return;
    setBusy(true); setError(null);
    try {
      await api.admin.createCustomerLogin(customer.id, password);
      toast.success(`${customer.fullName} can now sign in with ${customer.email}`);
      qc.invalidateQueries({ queryKey: ['customers'] });
      setPassword('');
      onClose();
    } catch (e) { setError(e); } finally { setBusy(false); }
  }

  return (
    <Dialog open={!!customer} onClose={onClose} title={`Create a login for ${customer?.fullName ?? ''}`}>
      <div className="space-y-4">
        {error ? <ErrorNote error={error} /> : null}
        <p className="text-sm">They will sign in with <span className="font-semibold">{customer?.email}</span>. Only do this after confirming who they are.</p>
        <Field label="Temporary password" htmlFor="tmp" hint="8+ characters with an uppercase letter, a lowercase letter and a number. Share it privately.">
          <Input id="tmp" type="password" autoComplete="new-password" value={password} onChange={(e) => setPassword(e.target.value)} />
        </Field>
        <div className="flex justify-end gap-2">
          <Button variant="ghost" onClick={onClose}>Cancel</Button>
          <Button onClick={submit} disabled={!strong} loading={busy}>Create login</Button>
        </div>
      </div>
    </Dialog>
  );
}

export function Customers() {
  const [q, setQ] = useState('');
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  const [loginFor, setLoginFor] = useState<Customer | null>(null);
  const { data, isLoading, error } = useQuery({ queryKey: ['customers'], queryFn: api.customers.list });
  const rows = useMemo(() => {
    const t = q.trim().toLowerCase();
    return (data ?? []).filter((c) => !t || `${c.fullName} ${c.email} ${c.phone}`.toLowerCase().includes(t));
  }, [data, q]);

  return (
    <>
      <PageHeader title="Customers" subtitle={data ? `${data.length} people` : undefined} />
      <div className="relative mb-4 max-w-md">
        <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted" aria-hidden />
        <Input className="pl-9" placeholder="Search by name, email or phone" value={q} onChange={(e) => setQ(e.target.value)} aria-label="Search customers" />
      </div>
      <div className="overflow-hidden rounded-lg border border-line bg-surface">
        {isLoading ? <Spinner /> : error ? <div className="p-5"><ErrorNote error={error} /></div> : !rows.length ? (
          <Empty title={q ? 'No one matches that search' : 'No customers yet'}>{q ? 'Check the spelling or try their email.' : 'Customers appear here when they sign up.'}</Empty>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[640px] text-sm">
              <thead className="border-b border-line bg-paper text-left text-[13px] text-muted">
                <tr><th className="px-5 py-2.5 font-semibold">Name</th><th className="px-3 py-2.5 font-semibold">Email</th><th className="px-3 py-2.5 font-semibold">Phone</th><th className="px-3 py-2.5 font-semibold">City / address</th><th className="px-3 py-2.5 font-semibold">Joined</th><th className="px-3 py-2.5 font-semibold">Sign-in</th></tr>
              </thead>
              <tbody className="divide-y divide-line">
                {rows.map((c) => (
                  <tr key={c.id}>
                    <td className="px-5 py-3 font-semibold text-ink">{c.fullName}</td>
                    <td className="px-3 py-3">{c.email}</td>
                    <td className="tabular px-3 py-3">{c.phone}</td>
                    <td className="px-3 py-3 text-muted">{c.address || '—'}</td>
                    <td className="px-3 py-3 text-muted">{date(c.createdAt)}</td>
                    <td className="px-3 py-3">
                      {c.hasLogin ? <span className="text-[13px] text-low font-semibold">Has a login</span>
                        : isAdmin ? <Button size="sm" variant="secondary" onClick={() => setLoginFor(c)}>Create login</Button>
                        : <span className="text-[13px] text-muted">No login</span>}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
      <CreateLogin customer={loginFor} onClose={() => setLoginFor(null)} />
    </>
  );
}
