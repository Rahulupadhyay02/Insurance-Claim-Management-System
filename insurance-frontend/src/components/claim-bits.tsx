import clsx from 'clsx';
import { Loader2 } from 'lucide-react';
import { riskLabel, statusLabel } from '../lib/format';
import type { ClaimStatus, Risk, RiskLevel } from '../lib/types';

const statusStyle: Record<ClaimStatus, string> = {
  PENDING: 'bg-ink-faint text-ink',
  UNDER_REVIEW: 'bg-medium-bg text-medium',
  APPROVED: 'bg-low-bg text-low',
  REJECTED: 'bg-high-bg text-high',
};

export function StatusBadge({ status }: { status: ClaimStatus }) {
  return (
    <span className={clsx('inline-flex items-center rounded-full px-2.5 py-0.5 text-[12.5px] font-semibold', statusStyle[status])}>
      {statusLabel[status]}
    </span>
  );
}

export const riskText: Record<RiskLevel, string> = { LOW: 'text-low', MEDIUM: 'text-medium', HIGH: 'text-high' };
export const riskBg: Record<RiskLevel, string> = { LOW: 'bg-low', MEDIUM: 'bg-medium', HIGH: 'bg-high' };

/** Compact score + bar used in tables. */
export function RiskMeter({ risk }: { risk: Risk | null }) {
  if (!risk) return null;
  if (risk.scoringStatus === 'PENDING') {
    return <span className="inline-flex items-center gap-1.5 text-[13px] text-muted"><Loader2 className="size-3.5 animate-spin" aria-hidden />Checking</span>;
  }
  if (risk.scoringStatus === 'FAILED' || risk.score == null || !risk.level) {
    return <span className="text-[13px] text-medium">Check failed</span>;
  }
  return (
    <div className="flex items-center gap-2.5" aria-label={`Risk ${risk.score} of 100, ${riskLabel[risk.level]}`}>
      <span className={clsx('tabular w-7 text-right text-sm font-bold', riskText[risk.level])}>{risk.score}</span>
      <span className="relative h-1.5 w-20 overflow-hidden rounded-full bg-line">
        <span className={clsx('absolute inset-y-0 left-0 rounded-full', riskBg[risk.level])} style={{ width: `${risk.score}%` }} />
      </span>
    </div>
  );
}

export function Stamp({ status, animate }: { status: 'APPROVED' | 'REJECTED'; animate?: boolean }) {
  return (
    <span className={clsx('stamp text-xl', animate && 'stamp-in', status === 'APPROVED' ? 'text-low' : 'text-high')}>
      {status === 'APPROVED' ? 'Approved' : 'Rejected'}
    </span>
  );
}

/** Where a claim is in its journey. These steps really are a sequence. */
export function ClaimProgress({ status, scoring }: { status: ClaimStatus; scoring?: boolean }) {
  const decided = status === 'APPROVED' || status === 'REJECTED';
  const steps = [
    { label: 'Submitted', done: true },
    { label: 'Checks', done: !scoring },
    { label: 'Review', done: status !== 'PENDING' },
    { label: decided ? statusLabel[status] : 'Decision', done: decided },
  ];
  return (
    <ol className="flex items-center gap-1.5" aria-label="Claim progress">
      {steps.map((s, i) => (
        <li key={s.label} className="flex items-center gap-1.5">
          <span className={clsx('size-2 rounded-full',
            s.done ? (i === 3 && status === 'REJECTED' ? 'bg-high' : i === 3 ? 'bg-low' : 'bg-ink') : 'bg-line')} />
          <span className={clsx('text-[12.5px]', s.done ? 'text-ink font-semibold' : 'text-muted')}>{s.label}</span>
          {i < steps.length - 1 && <span className="mx-0.5 h-px w-4 bg-line" aria-hidden />}
        </li>
      ))}
    </ol>
  );
}

export function Pagination({ page, totalPages, onPage }: { page: number; totalPages: number; onPage: (p: number) => void }) {
  if (totalPages <= 1) return null;
  return (
    <nav className="flex items-center justify-between border-t border-line px-5 py-3 text-sm" aria-label="Pages">
      <span className="text-muted">Page {page + 1} of {totalPages}</span>
      <div className="flex gap-2">
        <button className="rounded-md border border-line px-3 py-1 disabled:opacity-40" disabled={page === 0} onClick={() => onPage(page - 1)}>Previous</button>
        <button className="rounded-md border border-line px-3 py-1 disabled:opacity-40" disabled={page + 1 >= totalPages} onClick={() => onPage(page + 1)}>Next</button>
      </div>
    </nav>
  );
}
