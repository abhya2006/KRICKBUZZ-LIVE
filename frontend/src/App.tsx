import { lazy, Suspense } from 'react';
import { Route, Routes } from 'react-router-dom';
import { Layout } from './components/Layout';
import { MatchCentre } from './pages/MatchCentre';
import { MatchRoute } from './components/MatchErrorBoundary';
import { ProtectedRoute } from './components/ProtectedRoute';
import { GuestOnlyRoute } from './components/GuestOnlyRoute';

const Home = lazy(() => import('./pages/Home').then((module) => ({ default: module.Home })));
const Login = lazy(() => import('./pages/Login').then((module) => ({ default: module.Login })));
const Signup = lazy(() => import('./pages/Signup').then((module) => ({ default: module.Signup })));
const NotFound = lazy(() => import('./pages/NotFound').then((module) => ({ default: module.NotFound })));
const AdminPanel = lazy(() => import('./pages/AdminPanel').then((module) => ({ default: module.AdminPanel })));
const AskMatchPage = lazy(() => import('./pages/AskMatchPage').then((module) => ({ default: module.AskMatchPage })));

function RouteLoading() {
  return <div className="mx-auto max-w-7xl px-4 py-10 text-sm text-slate-400" role="status">Opening match centre…</div>;
}

export default function App() {
  return (
    <Suspense fallback={<RouteLoading />}>
      <Routes>
        <Route element={<Layout />}>
          <Route path="/" element={<Home />} />
          <Route path="/login" element={<GuestOnlyRoute><Login /></GuestOnlyRoute>} />
          <Route path="/signup" element={<GuestOnlyRoute><Signup /></GuestOnlyRoute>} />
          <Route path="/match-centre" element={<MatchCentre />} />
          <Route path="/matches/:id" element={<MatchRoute />} />
          <Route path="/matches/:id/ask" element={<AskMatchPage />} />
          <Route path="/admin" element={<ProtectedRoute admin><AdminPanel /></ProtectedRoute>} />
          <Route path="*" element={<NotFound />} />
        </Route>
      </Routes>
    </Suspense>
  );
}
