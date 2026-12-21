import { Link } from 'react-router';
import { Logo } from '../components/Logo';

export function NotFound() {
  return (
    <div className="grid min-h-dvh place-items-center px-6 text-center">
      <div>
        <Logo />
        <h1 className="mt-8 text-2xl font-extrabold">This page doesn't exist</h1>
        <p className="mt-2 text-muted">The link may be old, or the address may have a typo.</p>
        <Link to="/" className="mt-6 inline-block font-semibold text-ink underline underline-offset-4">Go to your home page</Link>
      </div>
    </div>
  );
}
