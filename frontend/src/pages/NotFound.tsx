import { Link } from 'react-router-dom';
import { ArrowLeft, Home as HomeIcon } from 'lucide-react';

export function NotFound() {
  return (
    <section className="relative mx-auto flex max-w-3xl flex-col items-center px-4 py-24 text-center sm:px-6">
      <p className="font-display text-[120px] font-extrabold leading-none text-gradient-pitch sm:text-[160px]">404</p>
      <h1 className="font-display mt-2 text-3xl font-extrabold uppercase text-white sm:text-4xl">Outside the boundary</h1>
      <p className="mt-3 max-w-md text-sm text-slate-400">
        That page is not part of the field. Head back to the pavilion and pick up the action from there.
      </p>
      <div className="mt-8 flex flex-col gap-3 sm:flex-row">
        <Link to="/" className="btn-primary">
          <HomeIcon className="h-4 w-4" />
          Back to Home
        </Link>
        <Link to="/match-centre" className="btn-ghost">
          <ArrowLeft className="h-4 w-4" />
          Match Centre
        </Link>
      </div>
    </section>
  );
}
