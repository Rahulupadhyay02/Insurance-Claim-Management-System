import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Check, ShieldAlert, X } from 'lucide-react';
import { useState } from 'react';
import { Link, useParams } from 'react-router';
import { toast } from 'sonner';
import { Stamp, StatusBadge } from '../../components/claim-bits';
import { Documents } from '../../components/Documents';
import { RiskPanel } from '../../components/RiskPanel';
import { Timeline } from '../../components/Timeline';
import { Button, ErrorNote, Field, Panel, Spinner, Textarea } from '../../components/ui';
import { api } from '../../lib/api';
import { useAuth } from '../../lib/auth';
import { claimRef, date, dateTime, money } from '../../lib/format';
import type { Claim } from '../../lib/types';

function Decision({ claim }: { claim: Claim }) {
  const { user } = useAuth();
  const qc = useQueryClient();
  const [notes, setNotes] = useState('');
  const [justDecided, setJustDecided] = useState(false);

  const refresh = (c: Claim) => {
    qc.setQueryData(['claim', c.id], c);
    qc.invalidateQueries({ queryKey: ['claims'] });
    qc.invalidateQueries({ queryKey: ['stats'] });
    qc.invalidateQueries({ queryKey: ['timeline', c.id] });
  };
  const onError = (e: Error) => toast.error(e.message);

  const startReview = useMutation({ mutationFn: () => api.claims.startReview(claim.id), onSuccess: (c) => { refresh(c); toast.success('Review started'); }, onError });
  const approve = useMutation({ mutationFn: () => api.claims.approve(claim.id, notes), onSuccess: (c) => { refresh(c); setJustDecided(true); toast.success('Claim approved'); }, onError });
  const reject = useMutation({ mutationFn: () => api.claims.reject(claim.id, notes), onSuccess: (c) => { refresh(c); setJustDecided(true); toast.success('Claim rejected'); }, onError });

  if (claim.status === 'APPROVED' || claim.status === 'REJECTED') {
    return (
      <Panel title="Decision">
        <div className="flex justify-center py-2"><Stamp status={claim.status} animate={justDecided} /></div>
        <p className="mt-4 text-sm">{claim.reviewNotes}</p>
        <p className="mt-2 text-[13px] text-muted">By {claim.reviewedBy} on {dateTime(claim.reviewedAt)}</p>
      </Panel>
    );
  }

  const scoring = claim.risk?.scoringStatus === 'PENDING';
  const highRisk = claim.risk?.level === 'HIGH';
  const needsAdmin = highRisk && user?.role !== 'ADMIN';
  const busy = approve.isPending || reject.isPending;

  return (
    <Panel title="Decision">
      {claim.status === 'PENDING' && (
        <div className="mb-4 flex items-center justify-between gap-3 rounded-md bg-paper px-3 py-2.5">
          <p className="text-[13px] text-muted">Mark it as in review so the customer and team know someone is on it.</p>
          <Button size="sm" variant="secondary" onClick={() => startReview.mutate()} loading={startReview.isPending}>Start review</Button>
        </div>
      )}
      <Field label="Reason for your decision" htmlFor="notes"
        hint="The customer sees this reason. Keep it clear and specific.">
        <Textarea id="notes" rows={4} value={notes} maxLength={1000} onChange={(e) => setNotes(e.target.value)}
          placeholder="For example: Hospital bills match the amount and the discharge summary confirms the dates." />
      </Field>
      {needsAdmin && (
        <p className="mt-3 flex gap-2 rounded-md bg-high-bg px-3 py-2 text-[13px] text-high">
          <ShieldAlert className="mt-0.5 size-4 shrink-0" aria-hidden />
          High-risk claims need an admin to approve them. You can still reject it or add your notes for the admin.
        </p>
      )}
      {scoring && <p className="mt-3 text-[13px] text-muted">You can decide once the automated check finishes.</p>}
      <div className="mt-4 grid grid-cols-2 gap-2">
        <Button variant="danger" icon={<X className="size-4" />} disabled={!notes.trim() || scoring || busy}
          loading={reject.isPending} onClick={() => reject.mutate()}>Reject</Button>
        <Button variant="approve" icon={<Check className="size-4" />} disabled={!notes.trim() || scoring || needsAdmin || busy}
          loading={approve.isPending} onClick={() => approve.mutate()}>Approve</Button>
      </div>
    </Panel>
  );
}

export function ClaimReview() {
  const id = Number(useParams().id);
  const qc = useQueryClient();
  const { data: c, isLoading, error } = useQuery({
    queryKey: ['claim', id],
    queryFn: () => api.claims.get(id),
    refetchInterval: (q) => (q.state.data?.risk?.scoringStatus === 'PENDING' ? 2500 : false),
  });
  const rescore = useMutation({
    mutationFn: () => api.claims.rescore(id),
    onSuccess: (claim) => { qc.setQueryData(['claim', id], claim); toast.success('Check started again'); },
    onError: (e: Error) => toast.error(e.message),
  });

  if (isLoading) return <Spinner />;
  if (error || !c) return <ErrorNote error={error ?? new Error('Claim not found')} />;
  const coverageUsed = c.policy ? Math.round((c.claimAmount / c.policy.coverageAmount) * 100) : null;

  return (
    <div className="space-y-6">
      <Link to="/staff/claims" className="inline-flex items-center gap-1.5 text-sm font-semibold text-ink"><ArrowLeft className="size-4" />Review queue</Link>

      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-[13px] text-muted">{claimRef(c.id)} · filed {dateTime(c.createdAt)}</p>
          <h1 className="mt-1 text-2xl font-extrabold">{c.customer?.name} <span className="font-semibold text-muted">claims</span> <span className="tabular">{money(c.claimAmount)}</span></h1>
        </div>
        <StatusBadge status={c.status} />
      </header>

      {/* Mobile order: claim, then decision + risk, then documents and history. */}
      <div className="grid gap-6 lg:grid-cols-[1fr_380px] lg:grid-rows-[auto_1fr]">
        <div>
          <Panel title="Claim">
            <p className="max-w-prose whitespace-pre-line">{c.description}</p>
            <dl className="mt-5 grid gap-x-6 gap-y-3 border-t border-line pt-4 text-sm sm:grid-cols-3">
              <div><dt className="text-[13px] text-muted">Incident date</dt><dd className="font-semibold">{date(c.incidentDate)}</dd></div>
              <div><dt className="text-[13px] text-muted">Policy</dt><dd className="font-semibold">{c.policy?.policyType.toLowerCase()} · {c.policy?.policyNumber}</dd></div>
              <div><dt className="text-[13px] text-muted">Share of coverage</dt><dd className="tabular font-semibold">{coverageUsed}% of {money(c.policy?.coverageAmount)}</dd></div>
              <div className="sm:col-span-3"><dt className="text-[13px] text-muted">Customer</dt><dd className="font-semibold">{c.customer?.name} · {c.customer?.email}</dd></div>
            </dl>
          </Panel>
        </div>

        <div className="space-y-6 lg:sticky lg:top-6 lg:col-start-2 lg:row-span-2 lg:row-start-1 lg:self-start">
          <Decision claim={c} />
          <RiskPanel claim={c} onRescore={() => rescore.mutate()} rescoring={rescore.isPending} />
        </div>

        <div className="space-y-6">
          <Panel title="Documents"><Documents claimId={c.id} canUpload={c.status === 'PENDING' || c.status === 'UNDER_REVIEW'} /></Panel>
          <Panel title="History"><Timeline claimId={c.id} staff refreshKey={`${c.updatedAt}-${c.risk?.scoringStatus}`} /></Panel>
        </div>
      </div>
    </div>
  );
}
