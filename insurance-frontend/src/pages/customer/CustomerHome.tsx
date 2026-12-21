import { useQuery } from '@tanstack/react-query';
import { Plus } from 'lucide-react';
import { Link } from 'react-router';
import { ClaimProgress, StatusBadge } from '../../components/claim-bits';
import { Button, Empty, ErrorNote, Panel, Spinner } from '../../components/ui';
import { api } from '../../lib/api';
import { useAuth } from '../../lib/auth';
import { claimRef, date, money } from '../../lib/format';

export function CustomerHome() {
  const { user } = useAuth();
  const claims = useQuery({
    queryKey: ['claims', 'mine'],
    queryFn: () => api.claims.list({ size: 50 }),
    refetchInterval: (q) => (q.state.data?.content.some((c) => c.status === 'PENDING') ? 20_000 : false),
  });
  const policies = useQuery({ queryKey: ['policies'], queryFn: api.policies.list });
  const firstName = user?.fullName.split(' ')[0];
  const activePolicies = policies.data?.filter((p) => p.status === 'ACTIVE') ?? [];

  return (
    <div className="space-y-8">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-extrabold">Hello, {firstName}</h1>
          <p className="mt-1 text-muted">Your claims and policies in one place.</p>
        </div>
        {activePolicies.length > 0 && (
          <Link to="/app/claims/new"><Button icon={<Plus className="size-4" />}>File a claim</Button></Link>
        )}
      </div>

      <Panel title="Your claims" padded={false}>
        {claims.isLoading ? <Spinner /> : claims.error ? <div className="p-5"><ErrorNote error={claims.error} /></div>
          : !claims.data?.content.length ? (
            <Empty title="No claims yet"
              action={activePolicies.length ? <Link to="/app/claims/new"><Button variant="secondary">File your first claim</Button></Link> : undefined}>
              When you file a claim, you can follow each step here.
            </Empty>
          ) : (
            <ul className="divide-y divide-line">
              {claims.data.content.map((c) => (
                <li key={c.id}>
                  <Link to={`/app/claims/${c.id}`} className="block px-5 py-4 hover:bg-paper">
                    <div className="flex flex-wrap items-start justify-between gap-3">
                      <div className="min-w-0">
                        <p className="text-[13px] text-muted">{claimRef(c.id)} · {c.policy?.policyType.toLowerCase()} policy {c.policy?.policyNumber}</p>
                        <p className="mt-0.5 line-clamp-1 font-semibold text-ink">{c.description}</p>
                      </div>
                      <div className="text-right">
                        <p className="tabular font-bold text-ink">{money(c.claimAmount)}</p>
                        <p className="text-[12.5px] text-muted">Filed {date(c.createdAt)}</p>
                      </div>
                    </div>
                    <div className="mt-3 flex flex-wrap items-center justify-between gap-3">
                      <ClaimProgress status={c.status} />
                      <StatusBadge status={c.status} />
                    </div>
                  </Link>
                </li>
              ))}
            </ul>
          )}
      </Panel>

      <Panel title="Your policies" padded={false}>
        {policies.isLoading ? <Spinner /> : !policies.data?.length ? (
          <Empty title="No policies linked to your account">
            Once our team adds your policy, it will show here and you can file claims on it.
          </Empty>
        ) : (
          <div className="grid gap-px bg-line sm:grid-cols-2">
            {policies.data.map((p) => (
              <div key={p.id} className="bg-surface px-5 py-4">
                <div className="flex items-center justify-between">
                  <p className="font-semibold text-ink">{p.policyType.charAt(0) + p.policyType.slice(1).toLowerCase()} insurance</p>
                  <span className={p.status === 'ACTIVE' ? 'text-[12.5px] font-semibold text-low' : 'text-[12.5px] font-semibold text-muted'}>
                    {p.status === 'ACTIVE' ? 'Active' : p.status.toLowerCase()}
                  </span>
                </div>
                <p className="text-[13px] text-muted">{p.policyNumber}</p>
                <p className="mt-2 text-sm">Cover up to <span className="tabular font-bold text-ink">{money(p.coverageAmount)}</span></p>
                <p className="text-[13px] text-muted">{date(p.startDate)} to {date(p.endDate)}</p>
              </div>
            ))}
          </div>
        )}
      </Panel>
    </div>
  );
}
