import { useQuery } from '@tanstack/react-query';
import clsx from 'clsx';
import { api } from '../lib/api';
import { dateTime } from '../lib/format';
import { Spinner } from './ui';

const dot: Record<string, string> = {
  CLAIM_APPROVED: 'bg-low', CLAIM_REJECTED: 'bg-high', RISK_SCORING_FAILED: 'bg-medium',
};

export function Timeline({ claimId, staff, refreshKey }: { claimId: number; staff: boolean; refreshKey?: string }) {
  const { data, isLoading } = useQuery({
    queryKey: ['timeline', claimId, refreshKey],
    queryFn: () => api.claims.timeline(claimId),
  });
  if (isLoading) return <Spinner />;
  if (!data?.length) return <p className="text-sm text-muted">No activity yet.</p>;
  return (
    <ol className="relative space-y-4 border-l border-line pl-5">
      {data.map((e, i) => (
        <li key={i} className="relative">
          <span className={clsx('absolute -left-[25px] top-1.5 size-2.5 rounded-full ring-4 ring-surface', dot[e.action] ?? 'bg-ink')} />
          <p className="text-sm font-semibold text-ink">{e.label}</p>
          <p className="text-[12.5px] text-muted">
            {dateTime(e.at)}
            {staff && e.actor ? ` · ${e.actor}` : e.actorRole === 'SYSTEM' ? ' · automatic' : ''}
          </p>
          {e.details && <p className="mt-1 text-[13.5px]">{e.details}</p>}
        </li>
      ))}
    </ol>
  );
}
