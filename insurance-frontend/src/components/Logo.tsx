export function Logo({ light }: { light?: boolean }) {
  return (
    <span className="inline-flex items-center gap-2">
      <svg viewBox="0 0 32 32" className="size-7" aria-hidden>
        <rect width="32" height="32" rx="7" fill={light ? '#F3F5F2' : '#0E3B3C'} />
        <path d="M16 6l8 3v6c0 5.2-3.4 9.3-8 11-4.6-1.7-8-5.8-8-11V9l8-3z" fill="none" stroke={light ? '#0E3B3C' : '#F3F5F2'} strokeWidth="2.2" strokeLinejoin="round" />
        <path d="M12.5 16l2.5 2.5 4.5-5" fill="none" stroke={light ? '#2F7D57' : '#7FD1AE'} strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" />
      </svg>
      <span className={light ? 'text-lg font-extrabold text-white' : 'text-lg font-extrabold text-ink'}>ClaimDesk</span>
    </span>
  );
}
