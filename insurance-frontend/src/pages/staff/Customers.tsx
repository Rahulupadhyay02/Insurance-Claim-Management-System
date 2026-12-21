import { useQuery } from '@tanstack/react-query';
import { Search } from 'lucide-react';
import { useMemo, useState } from 'react';
import { Empty, ErrorNote, Input, PageHeader, Spinner } from '../../components/ui';
import { api } from '../../lib/api';
import { date } from '../../lib/format';

export function Customers() {
  const [q, setQ] = useState('');
  const { data, isLoading, error } = useQuery({ queryKey: ['customers'], queryFn: api.customers.list });
  const rows = useMemo(() => {
    const t = q.trim().toLowerCase();
    return (data ?? []).filter((c) => !t || `${c.fullName} ${c.email} ${c.phone}`.toLowerCase().includes(t));
  }, [data, q]);

  return (
    <>
      <PageHeader title="Customers" subtitle={data ? `${data.length} people` : undefined} />
      <div className="relative mb-4 max-w-md">
        <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted" aria-hidden />
        <Input className="pl-9" placeholder="Search by name, email or phone" value={q} onChange={(e) => setQ(e.target.value)} aria-label="Search customers" />
      </div>
      <div className="overflow-hidden rounded-lg border border-line bg-surface">
        {isLoading ? <Spinner /> : error ? <div className="p-5"><ErrorNote error={error} /></div> : !rows.length ? (
          <Empty title={q ? 'No one matches that search' : 'No customers yet'}>{q ? 'Check the spelling or try their email.' : 'Customers appear here when they sign up.'}</Empty>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[640px] text-sm">
              <thead className="border-b border-line bg-paper text-left text-[13px] text-muted">
                <tr><th className="px-5 py-2.5 font-semibold">Name</th><th className="px-3 py-2.5 font-semibold">Email</th><th className="px-3 py-2.5 font-semibold">Phone</th><th className="px-3 py-2.5 font-semibold">City / address</th><th className="px-3 py-2.5 font-semibold">Joined</th></tr>
              </thead>
              <tbody className="divide-y divide-line">
                {rows.map((c) => (
                  <tr key={c.id}>
                    <td className="px-5 py-3 font-semibold text-ink">{c.fullName}</td>
                    <td className="px-3 py-3">{c.email}</td>
                    <td className="tabular px-3 py-3">{c.phone}</td>
                    <td className="px-3 py-3 text-muted">{c.address || '—'}</td>
                    <td className="px-3 py-3 text-muted">{date(c.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </>
  );
}
