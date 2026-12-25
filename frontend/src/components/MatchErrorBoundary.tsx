import { Component, lazy, type ReactNode } from 'react';
import { Link, useParams } from 'react-router-dom';

const MatchDetail = lazy(() => import('../pages/MatchDetail').then((module) => ({ default: module.MatchDetail })));

class MatchErrorBoundary extends Component<{ children: ReactNode }, { failed: boolean }> {
  state = { failed: false };

  static getDerivedStateFromError() {
    return { failed: true };
  }

  render() {
    if (!this.state.failed) return this.props.children;
    return <section className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-12">
      <div className="surface space-y-4 p-6">
        <h1 className="text-xl font-semibold">Match could not be displayed</h1>
        <p role="alert">An error interrupted the match page.</p>
        <div className="flex flex-wrap gap-3">
          <button type="button" className="btn-ghost" onClick={() => this.setState({ failed: false })}>Try again</button>
          <Link className="btn-ghost" to="/match-centre">Match Centre</Link>
        </div>
      </div>
    </section>;
  }
}

export function MatchRoute() {
  const { id } = useParams();
  return <MatchErrorBoundary key={id}><MatchDetail /></MatchErrorBoundary>;
}
