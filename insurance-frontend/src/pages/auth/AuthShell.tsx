import type { ReactNode } from 'react';
import { Logo } from '../../components/Logo';
import { Stamp } from '../../components/claim-bits';

/** Left: what the product does, shown as a real claim slip. Right: the form. */
export function AuthShell({ children }: { children: ReactNode }) {
  return (
    <div className="grid min-h-dvh lg:grid-cols-[1.05fr_1fr]">
      <aside className="relative hidden overflow-hidden bg-ink px-12 py-10 text-white lg:flex lg:flex-col">
        <Logo light />
        <div className="my-auto max-w-md">
          <h1 className="text-[2.6rem] font-extrabold leading-[1.08] tracking-tight text-white">
            File a claim in minutes. Know where it stands every day after.
          </h1>
          <p className="mt-4 text-white/70">
            Every claim gets an automated history and description check, and a person makes the final call with the reasons in front of them.
          </p>

          <div className="mt-10 rounded-lg bg-paper p-5 text-text shadow-[0_18px_40px_-12px_rgba(0,0,0,.45)]" aria-hidden>
            <div className="flex justify-between text-[13px] text-muted"><span>CLM-00042</span><span>Health · HLT-2026-0001</span></div>
            <p className="mt-2 font-semibold text-ink">Hospital stay, 3 days, dengue fever</p>
            <div className="mt-4 flex items-end justify-between gap-4">
              <dl className="flex gap-8">
                <div>
                  <dt className="text-[12px] text-muted">Claimed</dt>
                  <dd className="tabular text-xl font-bold text-ink">₹42,000</dd>
                </div>
                <div>
                  <dt className="text-[12px] text-muted">Risk</dt>
                  <dd className="tabular text-xl font-bold text-low">20<span className="text-sm text-muted">/100</span></dd>
                </div>
              </dl>
              <div className="mb-1"><Stamp status="APPROVED" /></div>
            </div>
          </div>
        </div>
        <p className="text-[13px] text-white/50">A portfolio project by Rahul Kumar.</p>
      </aside>

      <main className="flex flex-col px-6 py-10 sm:px-12">
        <div className="lg:hidden"><Logo /></div>
        <div className="mx-auto my-auto w-full max-w-sm py-10">{children}</div>
      </main>
    </div>
  );
}
