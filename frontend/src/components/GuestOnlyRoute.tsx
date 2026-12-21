import { Navigate } from 'react-router-dom';
import type { ReactNode } from 'react';
import { useAuth } from '../auth/AuthContext';

/** Keep signed-in fans out of the login and signup forms. */
export function GuestOnlyRoute({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  if (!user) return children;
  return <Navigate to={user.role === 'ADMIN' ? '/admin' : '/matches/demo'} replace />;
}
