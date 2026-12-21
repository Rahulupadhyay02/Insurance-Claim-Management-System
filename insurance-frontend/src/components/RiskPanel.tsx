import clsx from 'clsx';
import { AlertTriangle, Loader2, RefreshCw } from 'lucide-react';
import { actionLabel, money, riskLabel } from '../lib/format';
import type { Claim } from '../lib/types';
import { riskBg, riskText } from './claim-bits';
import { Button } from './ui';

const LOW_MAX = 35;
const HIGH_MIN = 70;

function tone(score: number) {
  return score >= HIGH_MIN ? 'HIGH' : score >= LOW_MAX ? 'MEDIUM' : 'LOW';
}

function FactorBar({ label, hint, value }: { label: string; hint: string; value: number }) {
  const t = tone(value);
  return (
    <div>
      <div className="flex items-baseline justify-between text-[13px]">
        <span className="font-semibold text-ink">{label}</span>
        <span className={clsx('tabular font-bold', riskText[t])}>{Math.round(value)}</span>
      </div>
      <div className="mt-1 h-1.5 overflow-hidden rounded-full bg-line">
        <div className={clsx('h-full rounded-full', riskBg[t])} style={{ width: `${Math.min(100, value)}%` }} />
      </div>
      <p className="mt-1 text-[12.5px] text-muted">{hint}</p>
    </div>
  );
}

/**
 * Shows WHY a claim got its score: the two branches, each factor, the flags,
 * and the LLM's reasoning. An adjuster should never have to trust a bare number.
 */
export function RiskPanel({ claim, onRescore, rescoring }: { claim: Claim; onRescore?: () => void; rescoring?: boolean }) {
  const risk = claim.risk;
  if (!risk) return null;

  if (risk.scoringStatus === 'PENDING') {
    return (
      <div className="rounded-lg border border-line bg-surface p-5">
        <div className="flex items-center gap-2 text-muted"><Loader2 className="size-4 animate-spin" aria-hidden />
          Running history and description checks. This usually takes a few seconds.</div>
      </div>
    );
  }
  if (risk.scoringStatus === 'FAILED' || risk.score == null || !risk.level) {
    return (
      <div className="rounded-lg border border-medium/40 bg-medium-bg p-5 text-medium">
        <p className="font-semibold">The automated check could not finish.</p>
        <p className="mt-1 text-sm">Review this claim manually, or run the check again.</p>
        {onRescore && <Button className="mt-3" size="sm" variant="secondary" onClick={onRescore} loading={rescoring}
          icon={<RefreshCw className="size-3.5" />}>Run check again</Button>}
      </div>
    );
  }

  const a = risk.anomalyBreakdown;
  const l = risk.llmDetails;
  const flags = [...(l?.semanticFlags ?? []), ...(a?.flags ?? [])];
  // coverageRatio is already a percentage (e.g. 97.5)
  const coverageUsed = a?.coverageRatio != null ? Math.round(a.coverageRatio) : null;
  const plural = (n: number | null, word: string) => `${n ?? 0} ${word}${n === 1 ? '' : 's'}`;

  return (
    <div className="rounded-lg border border-line bg-surface">
      <div className="border-b border-line p-5">
        <div className="flex items-start justify-between gap-4">
          <div>
            <p className="text-[13px] text-muted">Risk score</p>
            <p className={clsx('tabular text-5xl font-extrabold leading-none mt-1', riskText[risk.level])}>
              {risk.score}<span className="text-lg font-semibold text-muted">/100</span>
            </p>
          </div>
          <div className="text-right">
            <p className={clsx('text-sm font-bold', riskText[risk.level])}>{riskLabel[risk.level]} risk</p>
            {risk.recommendedAction && <p className="text-[13px] text-muted">Suggested: {actionLabel[risk.recommendedAction]}</p>}
          </div>
        </div>

        <div className="relative mt-4" aria-hidden>
          <div className="flex h-2 overflow-hidden rounded-full">
            <div className="bg-low/25" style={{ width: `${LOW_MAX}%` }} />
            <div className="bg-medium/25" style={{ width: `${HIGH_MIN - LOW_MAX}%` }} />
            <div className="bg-high/25 flex-1" />
          </div>
          <div className={clsx('absolute -top-1 h-4 w-1 rounded-full', riskBg[risk.level])} style={{ left: `calc(${risk.score}% - 2px)` }} />
          <div className="mt-1 flex justify-between text-[11.5px] text-muted tabular">
            <span>0</span><span style={{ marginLeft: `${LOW_MAX - 6}%` }}>{LOW_MAX}</span><span style={{ marginLeft: `${HIGH_MIN - LOW_MAX - 8}%` }}>{HIGH_MIN}</span><span className="ml-auto">100</span>
          </div>
        </div>

        <div className="mt-4 grid grid-cols-2 gap-3 text-sm">
          <div className="rounded-md bg-paper px-3 py-2">
            <p className="text-[12.5px] text-muted">Customer history · 45%</p>
            <p className="tabular font-bold text-ink">{Math.round(risk.anomalyScore ?? 0)}</p>
          </div>
          <div className="rounded-md bg-paper px-3 py-2">
            <p className="text-[12.5px] text-muted">Description check · 55%</p>
            <p className="tabular font-bold text-ink">{Math.round(risk.llmScore ?? 0)}</p>
          </div>
        </div>
      </div>

      {flags.length > 0 && (
        <div className="border-b border-line p-5">
          <h3 className="text-sm font-bold">What raised the score</h3>
          <ul className="mt-2 space-y-1.5">
            {flags.map((f) => (
              <li key={f} className="flex gap-2 text-[13.5px]">
                <AlertTriangle className="mt-0.5 size-3.5 shrink-0 text-medium" aria-hidden />{f}
              </li>
            ))}
          </ul>
        </div>
      )}

      {a && (
        <div className="space-y-4 border-b border-line p-5">
          <h3 className="text-sm font-bold">History factors</h3>
          <FactorBar label="Claim frequency" value={a.frequencyScore}
            hint={`${plural(a.recentClaims30d, 'claim')} in 30 days, ${a.recentClaims90d ?? 0} in 90 days, ${a.priorClaimsCount ?? 0} in total before this one`} />
          <FactorBar label="Amount" value={a.amountPatternScore}
            hint={`${coverageUsed ?? '—'}% of coverage${a.historicalAverageAmount ? `; past average ${money(a.historicalAverageAmount)}` : ''}`} />
          <FactorBar label="Timing" value={a.timePatternScore}
            hint={`${a.daysSincePolicyStart ?? '—'} days after policy start, reported ${a.reportingLagDays ?? '—'} days after the incident`} />
          <FactorBar label="Treatment pattern" value={a.treatmentPatternScore} hint="Repeats of similar claim types" />
        </div>
      )}

      {(l || risk.llmEvidence) && (
        <div className="p-5">
          <h3 className="text-sm font-bold">Description review</h3>
          {l && <p className="mt-1 text-[13px] text-muted">Credibility: <span className="font-semibold text-ink">{l.credibility.toLowerCase()}</span> · {l.sentimentAnalysis}</p>}
          <p className="mt-2 text-[13.5px] leading-relaxed">{l?.evidenceSummary || risk.llmEvidence}</p>
          {l?.modelUsed && <p className="mt-2 text-[12px] text-muted">Checked by {l.modelUsed}</p>}
          {onRescore && claim.status !== 'APPROVED' && claim.status !== 'REJECTED' && (
            <Button className="mt-3" size="sm" variant="ghost" onClick={onRescore} loading={rescoring}
              icon={<RefreshCw className="size-3.5" />}>Run check again</Button>
          )}
        </div>
      )}
    </div>
  );
}
