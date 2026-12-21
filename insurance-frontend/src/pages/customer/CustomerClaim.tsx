import { useQuery } from '@tanstack/react-query';
import { ArrowLeft } from 'lucide-react';
import { Link, useParams } from 'react-router';
import { ClaimProgress, Stamp, StatusBadge } from '../../components/claim-bits';
import { Documents } from '../../components/Documents';
import { Timeline } from '../../components/Timeline';
import { ErrorNote, Panel, Spinner } from '../../components/ui';
import { api } from '../../lib/api';
import { claimRef, date, money } from '../../lib/format';

const nextStep: Record<string, string> = {
  PENDING: 'We are running our standard checks. An adjuster will pick up your claim next.',
  UNDER_REVIEW: 'An adjuster is reviewing your claim. Adding documents now can speed this up.',
  APPROVED: 'Your claim was approved. Payment is usually made within 7 working days.',
  REJECTED: 'Your claim was not approved. The reason is below. Contact us if you want to appeal.',
};

export function CustomerClaim() {
  const id = Number(useParams().id);
  const { data: c, isLoading, error } = useQuery({
    queryKey: ['claim', id],
    queryFn: () => api.claims.get(id),
    refetchInterval: (q) => (q.state.data && (q.state.data.status === 'PENDING' || q.state.data.status === 'UNDER_REVIEW') ? 20_000 : false),
  });

  if (isLoading) return <Spinner />;
  if (error || !c) return <ErrorNote error={error ?? new Error('Claim not found')} />;
  const decided = c.status === 'APPROVED' || c.status === 'REJECTED';

  return (
    <div className="space-y-6">
      <Link to="/app" className="inline-flex items-center gap-1.5 text-sm font-semibold text-ink"><ArrowLeft className="size-4" />My claims</Link>

      <section className="relative overflow-hidden rounded-lg border border-line bg-surface p-6">
        <p className="text-[13px] text-muted">{claimRef(c.id)} · filed {date(c.createdAt)}</p>
        <div className="mt-1 flex flex-wrap items-center gap-3">
          <h1 className="text-2xl font-extrabold tabular">{money(c.claimAmount)}</h1>
          <StatusBadge status={c.status} />
        </div>
        <p className="mt-1 text-muted">{c.policy?.policyType.charAt(0)}{c.policy?.policyType.slice(1).toLowerCase()} policy {c.policy?.policyNumber}</p>
        <div className="mt-5"><ClaimProgress status={c.status} /></div>
        <p className="mt-4 max-w-prose text-sm">{nextStep[c.status]}</p>
        {decided && <div className="absolute right-8 top-8 hidden sm:block"><Stamp status={c.status as 'APPROVED' | 'REJECTED'} /></div>}
      </section>

      {decided && c.reviewNotes && (
        <Panel title={c.status === 'APPROVED' ? 'Note from our team' : 'Why it was not approved'}>
          <p className="max-w-prose">{c.reviewNotes}</p>
          <p className="mt-2 text-[13px] text-muted">Decided on {date(c.reviewedAt)}</p>
        </Panel>
      )}

      <div className="grid gap-6 lg:grid-cols-[1.4fr_1fr]">
        <div className="space-y-6">
          <Panel title="What you told us">
            <p className="max-w-prose whitespace-pre-line">{c.description}</p>
            <p className="mt-3 text-[13px] text-muted">Incident date: {date(c.incidentDate)}</p>
          </Panel>
          <Panel title="Documents">
            <Documents claimId={c.id} canUpload={!decided} />
          </Panel>
        </div>
        <Panel title="History">
          <Timeline claimId={c.id} staff={false} refreshKey={c.updatedAt} />
        </Panel>
      </div>
    </div>
  );
}
