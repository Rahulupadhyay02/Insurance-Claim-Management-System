import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Download, FileText, Upload } from 'lucide-react';
import { useRef } from 'react';
import { toast } from 'sonner';
import { api, downloadDocument } from '../lib/api';
import { date, fileSize } from '../lib/format';
import { Spinner } from './ui';

const MAX_BYTES = 5 * 1024 * 1024;

export function Documents({ claimId, canUpload }: { claimId: number; canUpload: boolean }) {
  const qc = useQueryClient();
  const input = useRef<HTMLInputElement>(null);
  const { data, isLoading } = useQuery({ queryKey: ['documents', claimId], queryFn: () => api.claims.documents(claimId) });

  const upload = useMutation({
    mutationFn: (file: File) => api.claims.upload(claimId, file),
    onSuccess: (doc) => {
      toast.success(`${doc.fileName} uploaded`);
      qc.invalidateQueries({ queryKey: ['documents', claimId] });
      qc.invalidateQueries({ queryKey: ['timeline', claimId] });
    },
    onError: (e: Error) => toast.error(e.message),
  });

  function pick(files: FileList | null) {
    const file = files?.[0];
    if (!file) return;
    if (file.size > MAX_BYTES) {
      toast.error('That file is over 5 MB. Please upload a smaller one.');
      return;
    }
    upload.mutate(file);
    if (input.current) input.current.value = '';
  }

  return (
    <div>
      {isLoading ? <Spinner /> : !data?.length ? (
        <p className="text-sm text-muted">No documents yet.{canUpload && ' Bills, reports and photos help us decide faster.'}</p>
      ) : (
        <ul className="divide-y divide-line">
          {data.map((d) => (
            <li key={d.id} className="flex items-center gap-3 py-2.5">
              <FileText className="size-4 shrink-0 text-muted" aria-hidden />
              <div className="min-w-0 flex-1">
                <p className="truncate text-sm font-semibold text-ink">{d.fileName}</p>
                <p className="text-[12.5px] text-muted">{fileSize(d.sizeBytes)} · {date(d.uploadedAt)}</p>
              </div>
              <button className="rounded-md p-1.5 text-ink hover:bg-ink-faint" aria-label={`Download ${d.fileName}`}
                onClick={() => downloadDocument(d).catch((e: Error) => toast.error(e.message))}>
                <Download className="size-4" />
              </button>
            </li>
          ))}
        </ul>
      )}
      {canUpload && (
        <label className="mt-3 flex cursor-pointer items-center justify-center gap-2 rounded-md border border-dashed border-ink/30 px-4 py-3 text-sm font-semibold text-ink hover:bg-ink-faint">
          <Upload className="size-4" aria-hidden />
          {upload.isPending ? 'Uploading…' : 'Add a document (PDF, PNG or JPG, up to 5 MB)'}
          <input ref={input} type="file" className="sr-only" accept=".pdf,.png,.jpg,.jpeg,application/pdf,image/png,image/jpeg"
            onChange={(e) => pick(e.target.files)} disabled={upload.isPending} />
        </label>
      )}
    </div>
  );
}
