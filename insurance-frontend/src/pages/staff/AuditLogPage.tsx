import { keepPreviousData, useQuery } from '@tanstack/react-query';
import clsx from 'clsx';
import { useEffect, useState } from 'react';
import { Pagination } from '../../components/claim-bits';
import { Empty, ErrorNote, Input, PageHeader, Select, Spinner } from '../../components/ui';
import { api } from '../../lib/api';
import { dateTime } from '../../lib/format';

const ACTIONS = [
  'LOGIN_SUCCESS', 'LOGIN_FAILED', 'LOGIN_BLOCKED', 'ACCOUNT_LOCKED', 'USER_REGISTERED', 'USER_CREATED',
  'USER_DISABLED', 'USER_ENABLED', 'USER_UNLOCKED', 'CLAIM_SUBMITTED', 'RISK_SCORED', 'CLAIM_REVIEW_STARTED',
  'CLAIM_APPROVED', 'CLAIM_REJECTED', 'DOCUMENT_UPLOADED', 'DOCUMENT_DOWNLOADED', 'POLICY_CREATED', 'POLICY_STATUS_CHANGED',
];
const SECURITY = new Set(['LOGIN_FAILED', 'LOGIN_BLOCKED', 'ACCOUNT_LOCKED', 'USER_DISABLED']);
const pretty = (a: string) => a.charAt(0) + a.slice(1).toLowerCase().replace(/_/g, ' ');

export function AuditLogPage() {
  const [action, setAction] = useState('');
  const [actorInput, setActorInput] = useState('');
  const [actor, setActor] = useState('');
  const [page, setPage] = useState(0);
  useEffect(() => { const t = setTimeout(() => { setActor(actorInput); setPage(0); }, 300); return () => clearTimeout(t); }, [actorInput]);

  const { data, isLoading, error } = useQuery({
    queryKey: ['audit', action, actor, page],
    queryFn: () => api.admin.audit({ action, actor, page, size: 25 }),
    placeholderData: keepPreviousData,
  });

  return (
    <>
      <PageHeader title="Audit log" subtitle="Every sign-in, decision, upload and admin change. Entries cannot be edited or deleted." />
      <div className="mb-4 flex flex-wrap gap-3">
        <Select className="w-56" value={action} onChange={(e) => { setAction(e.target.value); setPage(0); }} aria-label="Action">
          <option value="">All actions</option>
          {ACTIONS.map((a) => <option key={a} value={a}>{pretty(a)}</option>)}
        </Select>
        <Input className="max-w-xs" placeholder="Filter by person (email)" value={actorInput} onChange={(e) => setActorInput(e.target.value)} aria-label="Person" />
      </div>
      <div className="overflow-hidden rounded-lg border border-line bg-surface">
        {isLoading ? <Spinner /> : error ? <div className="p-5"><ErrorNote error={error} /></div> : !data?.content.length ? (
          <Empty title="Nothing matches these filters" />
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="w-full min-w-[820px] text-sm">
                <thead className="border-b border-line bg-paper text-left text-[13px] text-muted">
                  <tr><th className="px-5 py-2.5 font-semibold">When</th><th className="px-3 py-2.5 font-semibold">Who</th><th className="px-3 py-2.5 font-semibold">What</th><th className="px-3 py-2.5 font-semibold">Record</th><th className="px-3 py-2.5 font-semibold">Details</th><th className="px-3 py-2.5 font-semibold">IP</th></tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {data.content.map((a) => (
                    <tr key={a.id} className={clsx(SECURITY.has(a.action) && 'bg-high-bg/50')}>
                      <td className="whitespace-nowrap px-5 py-2.5 text-muted">{dateTime(a.createdAt)}</td>
                      <td className="px-3 py-2.5"><p className="font-semibold">{a.actor}</p>{a.actorRole && <p className="text-[12px] text-muted">{a.actorRole.toLowerCase()}</p>}</td>
                      <td className={clsx('px-3 py-2.5 font-semibold', SECURITY.has(a.action) ? 'text-high' : 'text-ink')}>{pretty(a.action)}</td>
                      <td className="px-3 py-2.5 text-muted">{a.entityType ? `${a.entityType}${a.entityId ? ` #${a.entityId}` : ''}` : '—'}</td>
                      <td className="max-w-72 px-3 py-2.5">{a.details ?? '—'}</td>
                      <td className="tabular px-3 py-2.5 text-muted">{a.ipAddress ?? '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pagination page={page} totalPages={data.totalPages} onPage={setPage} />
          </>
        )}
      </div>
    </>
  );
}
