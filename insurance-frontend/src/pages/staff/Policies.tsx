import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus } from 'lucide-react';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { toast } from 'sonner';
import { z } from 'zod';
import { Button, Dialog, Empty, ErrorNote, Field, Input, PageHeader, Select, Spinner } from '../../components/ui';
import { api } from '../../lib/api';
import { useAuth } from '../../lib/auth';
import { date, money } from '../../lib/format';
import type { PolicyStatus } from '../../lib/types';

const TYPES = ['HEALTH', 'AUTO', 'HOME', 'LIFE', 'TRAVEL'];
const amount = z.string().regex(/^\d+(\.\d{1,2})?$/, 'Enter an amount in rupees');
const schema = z.object({
  customerId: z.string().min(1, 'Choose a customer'),
  policyNumber: z.string().trim().min(3, 'Enter a policy number').max(40),
  policyType: z.string().min(1, 'Choose a type'),
  coverageAmount: amount,
  premiumAmount: amount,
  startDate: z.string().min(1, 'Enter a start date'),
  endDate: z.string().min(1, 'Enter an end date'),
}).refine((d) => !d.startDate || !d.endDate || d.endDate > d.startDate, { message: 'End date must be after the start date', path: ['endDate'] });
type Form = z.infer<typeof schema>;

function NewPolicy({ open, onClose }: { open: boolean; onClose: () => void }) {
  const qc = useQueryClient();
  const [error, setError] = useState<unknown>(null);
  const customers = useQuery({ queryKey: ['customers'], queryFn: api.customers.list, enabled: open });
  const { register, handleSubmit, reset, formState: { errors, isSubmitting } } = useForm<Form>({
    resolver: zodResolver(schema), defaultValues: { policyType: 'HEALTH', customerId: '' },
  });

  const onSubmit = async (f: Form) => {
    setError(null);
    try {
      const p = await api.policies.create({ ...f, customerId: Number(f.customerId),
        coverageAmount: Number(f.coverageAmount), premiumAmount: Number(f.premiumAmount) });
      toast.success(`Policy ${p.policyNumber} created`);
      qc.invalidateQueries({ queryKey: ['policies'] });
      reset();
      onClose();
    } catch (e) {
      setError(e);
    }
  };

  return (
    <Dialog open={open} onClose={onClose} title="New policy">
      <form onSubmit={handleSubmit(onSubmit)} noValidate className="space-y-4">
        {error ? <ErrorNote error={error} /> : null}
        <Field label="Customer" htmlFor="customerId" error={errors.customerId?.message}>
          <Select id="customerId" {...register('customerId')}>
            <option value="">Choose a customer</option>
            {customers.data?.map((c) => <option key={c.id} value={c.id}>{c.fullName} · {c.email}</option>)}
          </Select>
        </Field>
        <div className="grid grid-cols-2 gap-3">
          <Field label="Policy number" htmlFor="policyNumber" error={errors.policyNumber?.message}><Input id="policyNumber" placeholder="HLT-2026-0010" {...register('policyNumber')} /></Field>
          <Field label="Type" htmlFor="policyType" error={errors.policyType?.message}>
            <Select id="policyType" {...register('policyType')}>{TYPES.map((t) => <option key={t} value={t}>{t.charAt(0) + t.slice(1).toLowerCase()}</option>)}</Select>
          </Field>
          <Field label="Coverage (₹)" htmlFor="coverageAmount" error={errors.coverageAmount?.message}><Input id="coverageAmount" inputMode="decimal" {...register('coverageAmount')} /></Field>
          <Field label="Yearly premium (₹)" htmlFor="premiumAmount" error={errors.premiumAmount?.message}><Input id="premiumAmount" inputMode="decimal" {...register('premiumAmount')} /></Field>
          <Field label="Starts" htmlFor="startDate" error={errors.startDate?.message}><Input id="startDate" type="date" {...register('startDate')} /></Field>
          <Field label="Ends" htmlFor="endDate" error={errors.endDate?.message}><Input id="endDate" type="date" {...register('endDate')} /></Field>
        </div>
        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="ghost" onClick={onClose}>Cancel</Button>
          <Button type="submit" loading={isSubmitting}>Create policy</Button>
        </div>
      </form>
    </Dialog>
  );
}

const statusTone: Record<PolicyStatus, string> = {
  ACTIVE: 'text-low', EXPIRED: 'text-muted', CANCELLED: 'text-high', SUSPENDED: 'text-medium',
};

export function Policies() {
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  const qc = useQueryClient();
  const [open, setOpen] = useState(false);
  const { data, isLoading, error } = useQuery({ queryKey: ['policies'], queryFn: api.policies.list });
  const setStatus = useMutation({
    mutationFn: ({ id, status }: { id: number; status: PolicyStatus }) => api.policies.setStatus(id, status),
    onSuccess: (p) => { toast.success(`${p.policyNumber} is now ${p.status.toLowerCase()}`); qc.invalidateQueries({ queryKey: ['policies'] }); },
    onError: (e: Error) => toast.error(e.message),
  });

  return (
    <>
      <PageHeader title="Policies" subtitle={data ? `${data.filter((p) => p.status === 'ACTIVE').length} active of ${data.length}` : undefined}
        actions={isAdmin && <Button icon={<Plus className="size-4" />} onClick={() => setOpen(true)}>New policy</Button>} />
      <div className="overflow-hidden rounded-lg border border-line bg-surface">
        {isLoading ? <Spinner /> : error ? <div className="p-5"><ErrorNote error={error} /></div> : !data?.length ? (
          <Empty title="No policies yet" action={isAdmin && <Button variant="secondary" onClick={() => setOpen(true)}>Create the first policy</Button>} />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[760px] text-sm">
              <thead className="border-b border-line bg-paper text-left text-[13px] text-muted">
                <tr><th className="px-5 py-2.5 font-semibold">Policy</th><th className="px-3 py-2.5 font-semibold">Holder</th><th className="px-3 py-2.5 text-right font-semibold">Coverage</th><th className="px-3 py-2.5 text-right font-semibold">Premium</th><th className="px-3 py-2.5 font-semibold">Period</th><th className="px-3 py-2.5 font-semibold">Status</th></tr>
              </thead>
              <tbody className="divide-y divide-line">
                {data.map((p) => (
                  <tr key={p.id}>
                    <td className="px-5 py-3"><p className="font-semibold text-ink">{p.policyNumber}</p><p className="text-[12.5px] text-muted">{p.policyType.toLowerCase()}</p></td>
                    <td className="px-3 py-3">{p.customerName}</td>
                    <td className="tabular px-3 py-3 text-right font-semibold">{money(p.coverageAmount)}</td>
                    <td className="tabular px-3 py-3 text-right">{money(p.premiumAmount)}</td>
                    <td className="px-3 py-3 text-[13px] text-muted">{date(p.startDate)} – {date(p.endDate)}</td>
                    <td className="px-3 py-3">
                      {isAdmin ? (
                        <Select className={`h-8 w-36 text-[13px] font-semibold ${statusTone[p.status]}`} value={p.status} aria-label={`Status of ${p.policyNumber}`}
                          onChange={(e) => setStatus.mutate({ id: p.id, status: e.target.value as PolicyStatus })}>
                          <option value="ACTIVE">Active</option><option value="SUSPENDED">Suspended</option>
                          <option value="CANCELLED">Cancelled</option><option value="EXPIRED">Expired</option>
                        </Select>
                      ) : <span className={`text-[13px] font-semibold ${statusTone[p.status]}`}>{p.status.charAt(0) + p.status.slice(1).toLowerCase()}</span>}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
      {isAdmin && <NewPolicy open={open} onClose={() => setOpen(false)} />}
    </>
  );
}
