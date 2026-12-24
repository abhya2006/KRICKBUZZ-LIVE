import { Route, Routes } from 'react-router-dom';
import { Layout } from './components/Layout';
import { Home } from './pages/Home';
import { Login } from './pages/Login';
import { Signup } from './pages/Signup';
import { MatchCentre } from './pages/MatchCentre';
import { MatchRoute } from './components/MatchErrorBoundary';
import { NotFound } from './pages/NotFound';
import { ProtectedRoute } from './components/ProtectedRoute';
import { AdminPanel } from './pages/AdminPanel';
import { GuestOnlyRoute } from './components/GuestOnlyRoute';
import { AskMatchPage } from './pages/AskMatchPage';

export default function App() {
  return (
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
  );
}
