import { zodResolver } from '@hookform/resolvers/zod';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useNavigate } from 'react-router';
import { toast } from 'sonner';
import { z } from 'zod';
import { Button, Empty, ErrorNote, Field, Input, Panel, Select, Spinner, Textarea } from '../../components/ui';
import { api, ApiError } from '../../lib/api';
import { money } from '../../lib/format';

const today = () => new Date().toISOString().slice(0, 10);

const schema = z.object({
  policyId: z.string().min(1, 'Choose the policy this claim is for'),
  claimAmount: z.string().regex(/^\d+(\.\d{1,2})?$/, 'Enter an amount in rupees, like 25000'),
  incidentDate: z.string().min(1, 'Enter the date it happened').refine((d) => d <= today(), 'The date cannot be in the future'),
  description: z.string().trim().min(10, 'Describe what happened in a bit more detail').max(2000, 'Keep it under 2000 characters'),
});
type Form = z.infer<typeof schema>;

export function NewClaim() {
  const navigate = useNavigate();
  const qc = useQueryClient();
  const [error, setError] = useState<unknown>(null);
  const policies = useQuery({ queryKey: ['policies'], queryFn: api.policies.list });
  const active = policies.data?.filter((p) => p.status === 'ACTIVE') ?? [];

  const { register, handleSubmit, watch, setError: setFieldError, formState: { errors, isSubmitting } } =
    useForm<Form>({ resolver: zodResolver(schema), defaultValues: { policyId: '' } });
  const selected = active.find((p) => String(p.id) === watch('policyId'));
  const descLength = watch('description')?.length ?? 0;

  const onSubmit = async (f: Form) => {
    const amount = Number(f.claimAmount);
    if (selected && amount > selected.coverageAmount) {
      setFieldError('claimAmount', { message: `This policy covers up to ${money(selected.coverageAmount)}` });
      return;
    }
    setError(null);
    try {
      const claim = await api.claims.submit({
        policyId: Number(f.policyId), claimAmount: amount, description: f.description.trim(),
        incidentDate: `${f.incidentDate}T12:00:00`,
      });
      qc.invalidateQueries({ queryKey: ['claims'] });
      toast.success('Claim submitted. You can add documents now.');
      navigate(`/app/claims/${claim.id}`);
    } catch (e) {
      if (e instanceof ApiError && e.fieldErrors) {
        Object.entries(e.fieldErrors).forEach(([k, v]) => setFieldError(k as keyof Form, { message: v }));
      }
      setError(e);
    }
  };

  if (policies.isLoading) return <Spinner />;
  if (!active.length) {
    return (
      <Panel>
        <Empty title="You need an active policy to file a claim" action={<Link to="/app"><Button variant="secondary">Back to my claims</Button></Link>}>
          None of your policies are active right now. Contact us if you think this is wrong.
        </Empty>
      </Panel>
    );
  }

  return (
    <div className="mx-auto max-w-2xl">
      <h1 className="text-2xl font-extrabold">File a claim</h1>
      <p className="mt-1 text-muted">Tell us what happened. After you submit, you can attach bills, reports or photos.</p>

      <form onSubmit={handleSubmit(onSubmit)} noValidate className="mt-8 space-y-5 rounded-lg border border-line bg-surface p-6">
        {error ? <ErrorNote error={error} /> : null}
        <Field label="Policy" htmlFor="policyId" error={errors.policyId?.message}
          hint={selected ? `Covers up to ${money(selected.coverageAmount)}` : undefined}>
          <Select id="policyId" aria-invalid={!!errors.policyId} {...register('policyId')}>
            <option value="">Choose a policy</option>
            {active.map((p) => <option key={p.id} value={p.id}>{p.policyType.charAt(0) + p.policyType.slice(1).toLowerCase()} · {p.policyNumber}</option>)}
          </Select>
        </Field>
        <div className="grid gap-5 sm:grid-cols-2">
          <Field label="Amount you're claiming (₹)" htmlFor="claimAmount" error={errors.claimAmount?.message}>
            <Input id="claimAmount" inputMode="decimal" placeholder="25000" aria-invalid={!!errors.claimAmount} {...register('claimAmount')} />
          </Field>
          <Field label="Date it happened" htmlFor="incidentDate" error={errors.incidentDate?.message}>
            <Input id="incidentDate" type="date" max={today()} aria-invalid={!!errors.incidentDate} {...register('incidentDate')} />
          </Field>
        </div>
        <Field label="What happened?" htmlFor="description" error={errors.description?.message}
          hint={`Include where, when, and who treated or repaired it. ${descLength}/2000`}>
          <Textarea id="description" rows={6} aria-invalid={!!errors.description}
            placeholder="For example: I was admitted to City Hospital on 3 March with a fractured wrist. Dr. Iyer treated me and I was discharged after 2 days."
            {...register('description')} />
        </Field>
        <div className="flex justify-end gap-2">
          <Link to="/app"><Button type="button" variant="ghost">Cancel</Button></Link>
          <Button type="submit" loading={isSubmitting}>Submit claim</Button>
        </div>
      </form>
    </div>
  );
}
