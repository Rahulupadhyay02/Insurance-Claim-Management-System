import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link } from 'react-router';
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { RiskMeter } from '../../components/claim-bits';
import { Empty, ErrorNote, PageHeader, Panel, Spinner, Stat } from '../../components/ui';
import { api } from '../../lib/api';
import { useAuth } from '../../lib/auth';
import { claimRef, money, moneyCompact, relative } from '../../lib/format';
import type { Stats } from '../../lib/types';

// Chart colours (checked with the colour-blindness validator):
// "Other claims" is a muted context teal, "High risk" is the highlighted red.
const OTHER = '#2A8C88';
const HIGH = '#C9372C';

function MonthlyChart({ data }: { data: Stats['monthly'] }) {
  const [asTable, setAsTable] = useState(false);
  const rows = data.map((m) => ({ ...m, other: m.claims - m.highRisk }));
  return (
    <Panel title="Claims filed per month"
      action={<button className="text-[13px] font-semibold text-ink underline underline-offset-4" onClick={() => setAsTable(!asTable)}>
        {asTable ? 'Show chart' : 'Show as table'}</button>}>
      {asTable ? (
        <table className="w-full text-sm">
          <thead><tr className="text-left text-muted"><th className="py-1 font-semibold">Month</th><th className="font-semibold text-right">Claims</th><th className="font-semibold text-right">High risk</th><th className="font-semibold text-right">Amount</th></tr></thead>
          <tbody className="tabular">{data.map((m) => (
            <tr key={m.month} className="border-t border-line"><td className="py-1.5">{m.month}</td><td className="text-right">{m.claims}</td><td className="text-right">{m.highRisk}</td><td className="text-right">{money(m.amount)}</td></tr>
          ))}</tbody>
        </table>
      ) : (
        <>
          <div className="mb-3 flex gap-4 text-[13px]">
            <span className="inline-flex items-center gap-1.5"><span className="size-2.5 rounded-sm" style={{ background: OTHER }} />Other claims</span>
            <span className="inline-flex items-center gap-1.5"><span className="size-2.5 rounded-sm" style={{ background: HIGH }} />High risk</span>
          </div>
          <div className="h-56">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={rows} margin={{ top: 4, right: 4, left: -20, bottom: 0 }} barCategoryGap="35%">
                <CartesianGrid vertical={false} stroke="#E6EBE8" />
                <XAxis dataKey="month" tickLine={false} axisLine={{ stroke: '#DCE2DE' }} tick={{ fill: '#5C6B66', fontSize: 12 }} />
                <YAxis allowDecimals={false} tickLine={false} axisLine={false} tick={{ fill: '#5C6B66', fontSize: 12 }} />
                <Tooltip cursor={{ fill: '#0E3B3C0D' }}
                  content={({ active, payload, label }) => {
                    if (!active || !payload?.length) return null;
                    const m = payload[0].payload as (typeof rows)[number];
                    return (
                      <div className="rounded-md border border-line bg-surface px-3 py-2 text-[13px] shadow-lg">
                        <p className="font-semibold text-ink">{label}</p>
                        <p className="tabular">{m.claims} claims · {money(m.amount)}</p>
                        <p className="tabular text-muted">{m.highRisk} high risk</p>
                      </div>
                    );
                  }} />
                <Bar dataKey="other" stackId="a" fill={OTHER} stroke="#fff" strokeWidth={2} radius={[0, 0, 4, 4]} />
                <Bar dataKey="highRisk" stackId="a" fill={HIGH} stroke="#fff" strokeWidth={2} radius={[4, 4, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </>
      )}
    </Panel>
  );
}

function RiskMix({ s }: { s: Stats }) {
  const scored = s.lowRisk + s.mediumRisk + s.highRisk;
  const parts = [
    { key: 'Low', n: s.lowRisk, cls: 'bg-low', text: 'text-low' },
    { key: 'Medium', n: s.mediumRisk, cls: 'bg-medium', text: 'text-medium' },
    { key: 'High', n: s.highRisk, cls: 'bg-high', text: 'text-high' },
  ];
  return (
    <Panel title="Risk mix">
      {scored === 0 ? <p className="text-sm text-muted">No scored claims yet.</p> : (
        <>
          <div className="flex h-3 gap-0.5 overflow-hidden rounded-full" role="img"
            aria-label={parts.map((p) => `${p.key} ${p.n}`).join(', ')}>
            {parts.filter((p) => p.n > 0).map((p) => <div key={p.key} className={p.cls} style={{ width: `${(p.n / scored) * 100}%` }} />)}
          </div>
          <dl className="mt-4 grid grid-cols-3 gap-3">
            {parts.map((p) => (
              <div key={p.key}>
                <dt className="text-[13px] text-muted">{p.key} risk</dt>
                <dd className="tabular text-xl font-bold text-ink">{p.n}<span className="ml-1 text-[13px] font-semibold text-muted">{Math.round((p.n / scored) * 100)}%</span></dd>
              </div>
            ))}
          </dl>
          {s.scoringPending > 0 && <p className="mt-3 text-[13px] text-muted">{s.scoringPending} still being checked.</p>}
        </>
      )}
    </Panel>
  );
}

export function Overview() {
  const { user } = useAuth();
  const stats = useQuery({ queryKey: ['stats'], queryFn: api.stats.staff });
  const urgent = useQuery({
    queryKey: ['claims', 'urgent'],
    queryFn: () => api.claims.list({ status: 'PENDING', sort: 'riskScore', direction: 'desc', size: 6 }),
  });

  if (stats.isLoading) return <Spinner />;
  if (stats.error || !stats.data) return <ErrorNote error={stats.error} />;
  const s = stats.data;
  const open = s.pending + s.underReview;

  return (
    <>
      <PageHeader title={`Good to see you, ${user?.fullName.split(' ')[0]}`}
        subtitle={open === 0 ? 'Nothing waiting for a decision.' : `${open} claims are waiting for a decision.`} />

      <div className="grid gap-px overflow-hidden rounded-lg border border-line bg-line sm:grid-cols-4">
        <div className="bg-surface p-5"><Stat label="Waiting for a decision" value={open} /></div>
        <div className="bg-surface p-5"><Stat label="High risk" value={s.highRisk} tone={s.highRisk ? 'high' : undefined} /></div>
        <div className="bg-surface p-5"><Stat label="Approved so far" value={moneyCompact(s.totalApproved)} /></div>
        <div className="bg-surface p-5"><Stat label="Active policies" value={s.activePolicies} /></div>
      </div>

      <div className="mt-6 grid gap-6 lg:grid-cols-[1.5fr_1fr]">
        <MonthlyChart data={s.monthly} />
        <RiskMix s={s} />
      </div>

      <Panel className="mt-6" padded={false} title="Riskiest new claims"
        action={<Link to="/staff/claims" className="text-[13px] font-semibold text-ink underline underline-offset-4">Open the queue</Link>}>
        {urgent.isLoading ? <Spinner /> : !urgent.data?.content.length ? (
          <Empty title="No new claims">New submissions will show up here, riskiest first.</Empty>
        ) : (
          <ul className="divide-y divide-line">
            {urgent.data.content.map((c) => (
              <li key={c.id}>
                <Link to={`/staff/claims/${c.id}`} className="grid grid-cols-[1fr_auto] items-center gap-4 px-5 py-3 hover:bg-paper sm:grid-cols-[110px_1fr_120px_130px]">
                  <span className="hidden text-[13px] text-muted sm:block">{claimRef(c.id)}</span>
                  <span className="min-w-0">
                    <span className="block truncate font-semibold text-ink">{c.customer?.name}</span>
                    <span className="block truncate text-[13px] text-muted">{c.description}</span>
                  </span>
                  <span className="tabular hidden text-right font-semibold sm:block">{money(c.claimAmount)}</span>
                  <span className="flex flex-col items-end gap-1"><RiskMeter risk={c.risk} /><span className="text-[12px] text-muted">{relative(c.createdAt)}</span></span>
                </Link>
              </li>
            ))}
          </ul>
        )}
      </Panel>
    </>
  );
}
