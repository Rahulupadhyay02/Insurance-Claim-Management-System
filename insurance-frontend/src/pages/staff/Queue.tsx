import { keepPreviousData, useQuery } from '@tanstack/react-query';
import clsx from 'clsx';
import { ArrowDown, ArrowUp, Search } from 'lucide-react';
import { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router';
import { Pagination, RiskMeter, StatusBadge } from '../../components/claim-bits';
import { Empty, ErrorNote, Input, PageHeader, Select, Spinner } from '../../components/ui';
import { api } from '../../lib/api';
import { actionLabel, claimRef, date, money } from '../../lib/format';
import type { ClaimStatus, RiskLevel } from '../../lib/types';

type SortKey = 'createdAt' | 'claimAmount' | 'riskScore';

/** Filters live in the URL, so a filtered view can be bookmarked or shared. */
export function Queue() {
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();
  const status = (params.get('status') ?? 'OPEN') as ClaimStatus | 'OPEN' | '';
  const risk = (params.get('risk') ?? '') as RiskLevel | '';
  const sort = (params.get('sort') ?? 'riskScore') as SortKey;
  const direction = (params.get('dir') ?? 'desc') as 'asc' | 'desc';
  const page = Number(params.get('page') ?? 0);
  const [q, setQ] = useState(params.get('q') ?? '');

  function update(next: Record<string, string>) {
    const p = new URLSearchParams(params);
    Object.entries(next).forEach(([k, v]) => (v ? p.set(k, v) : p.delete(k)));
    if (!('page' in next)) p.delete('page');
    setParams(p, { replace: true });
  }

  useEffect(() => {
    const t = setTimeout(() => { if ((params.get('q') ?? '') !== q) update({ q }); }, 300);
    return () => clearTimeout(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [q]);

  const query = useQuery({
    queryKey: ['claims', 'queue', status, risk, params.get('q'), sort, direction, page],
    placeholderData: keepPreviousData,
    refetchInterval: 30_000,
    queryFn: () => api.claims.list({ status, risk, q: params.get('q') ?? '', sort, direction, page, size: 15 }),
  });

  function SortHeader({ k, children, className }: { k: SortKey; children: string; className?: string }) {
    const active = sort === k;
    const Icon = direction === 'asc' ? ArrowUp : ArrowDown;
    return (
      <th className={clsx('px-3 py-2.5 font-semibold', className)} aria-sort={active ? (direction === 'asc' ? 'ascending' : 'descending') : 'none'}>
        <button className={clsx('inline-flex items-center gap-1', active && 'text-ink')}
          onClick={() => update({ sort: k, dir: active && direction === 'desc' ? 'asc' : 'desc' })}>
          {children}{active && <Icon className="size-3.5" aria-hidden />}
        </button>
      </th>
    );
  }

  return (
    <>
      <PageHeader title="Review queue" subtitle="Riskiest claims first. Open a claim to see why it scored the way it did." />

      <div className="mb-4 flex flex-wrap gap-3">
        <div className="relative min-w-60 flex-1">
          <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted" aria-hidden />
          <Input className="pl-9" placeholder="Search by customer, policy number or description" value={q}
            onChange={(e) => setQ(e.target.value)} aria-label="Search claims" />
        </div>
        <Select className="w-44" value={status} onChange={(e) => update({ status: e.target.value })} aria-label="Status">
          <option value="OPEN">Open claims</option>
          <option value="PENDING">Submitted</option>
          <option value="UNDER_REVIEW">In review</option>
          <option value="APPROVED">Approved</option>
          <option value="REJECTED">Rejected</option>
          <option value="">All statuses</option>
        </Select>
        <Select className="w-40" value={risk} onChange={(e) => update({ risk: e.target.value })} aria-label="Risk">
          <option value="">Any risk</option>
          <option value="HIGH">High risk</option>
          <option value="MEDIUM">Medium risk</option>
          <option value="LOW">Low risk</option>
        </Select>
      </div>

      <div className="overflow-hidden rounded-lg border border-line bg-surface">
        {query.isLoading ? <Spinner /> : query.error ? <div className="p-5"><ErrorNote error={query.error} /></div>
          : !query.data?.content.length ? <Empty title="No claims match these filters">Try another status or clear the search.</Empty> : (
          <>
            <div className="overflow-x-auto">
              <table className="w-full min-w-[760px] text-sm">
                <thead className="border-b border-line bg-paper text-left text-[13px] text-muted">
                  <tr>
                    <th className="px-5 py-2.5 font-semibold">Claim</th>
                    <th className="px-3 py-2.5 font-semibold">Customer</th>
                    <SortHeader k="claimAmount" className="text-right">Amount</SortHeader>
                    <SortHeader k="riskScore">Risk</SortHeader>
                    <th className="px-3 py-2.5 font-semibold">Suggested</th>
                    <th className="px-3 py-2.5 font-semibold">Status</th>
                    <SortHeader k="createdAt">Filed</SortHeader>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {query.data.content.map((c) => (
                    <tr key={c.id} className="cursor-pointer hover:bg-paper" onClick={() => navigate(`/staff/claims/${c.id}`)}>
                      <td className="px-5 py-3">
                        <a href={`/staff/claims/${c.id}`} className="font-semibold text-ink" onClick={(e) => { e.preventDefault(); navigate(`/staff/claims/${c.id}`); }}>{claimRef(c.id)}</a>
                        <p className="max-w-56 truncate text-[12.5px] text-muted">{c.description}</p>
                      </td>
                      <td className="px-3 py-3">
                        <p className="font-semibold">{c.customer?.name}</p>
                        <p className="text-[12.5px] text-muted">{c.policy?.policyType.toLowerCase()} · {c.policy?.policyNumber}</p>
                      </td>
                      <td className="tabular px-3 py-3 text-right font-semibold">{money(c.claimAmount)}</td>
                      <td className="px-3 py-3"><RiskMeter risk={c.risk} /></td>
                      <td className="px-3 py-3 text-[13px]">{c.risk?.recommendedAction ? actionLabel[c.risk.recommendedAction] : '—'}</td>
                      <td className="px-3 py-3"><StatusBadge status={c.status} /></td>
                      <td className="px-3 py-3 text-[13px] text-muted">{date(c.createdAt)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pagination page={page} totalPages={query.data.totalPages} onPage={(p) => update({ page: String(p) })} />
          </>
        )}
      </div>
    </>
  );
}
