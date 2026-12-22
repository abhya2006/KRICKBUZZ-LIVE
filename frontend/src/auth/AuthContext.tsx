import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';

export interface AuthUser { id: string; name: string; email: string; role: 'FAN' | 'ADMIN' }
export interface AuthResponse { token: string; user: AuthUser }
interface AuthState { user: AuthUser | null; signIn: (response: AuthResponse) => void; signOut: () => void }
const AuthContext = createContext<AuthState | null>(null);
const USER_KEY = 'krickbuzz.user';

function storedUser(): AuthUser | null {
  try {
    const value = localStorage.getItem(USER_KEY);
    const token = localStorage.getItem('krickbuzz.token');
    if (!value || !token) { clearStoredSession(); return null; }
    const payloadPart = token.split('.')[1];
    if (!payloadPart) { clearStoredSession(); return null; }
    const payload = JSON.parse(atob(payloadPart.replace(/-/g, '+').replace(/_/g, '/')));
    if (typeof payload.exp !== 'number' || payload.exp * 1000 <= Date.now()) { clearStoredSession(); return null; }
    const user: AuthUser = JSON.parse(value);
    return user && typeof user.id === 'string' && typeof user.name === 'string' && typeof user.email === 'string' && (user.role === 'FAN' || user.role === 'ADMIN') ? user : (clearStoredSession(), null);
  } catch { clearStoredSession(); return null; }
}

function clearStoredSession() {
  localStorage.removeItem('krickbuzz.token');
  localStorage.removeItem(USER_KEY);
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(storedUser);
  const signOut = useCallback(() => { clearStoredSession(); setUser(null); }, []);
  useEffect(() => {
    const onUnauthorized = () => signOut();
    const onStorage = (event: StorageEvent) => {
      if (event.key === 'krickbuzz.token' && !event.newValue) signOut();
      if (event.key === USER_KEY && !event.newValue) signOut();
    };
    window.addEventListener('krickbuzz:unauthorized', onUnauthorized);
    window.addEventListener('storage', onStorage);
    return () => { window.removeEventListener('krickbuzz:unauthorized', onUnauthorized); window.removeEventListener('storage', onStorage); };
  }, [signOut]);
  const value = useMemo<AuthState>(() => ({
    user,
    signIn: (response) => {
      if (!response?.token || !response.user || !['FAN', 'ADMIN'].includes(response.user.role)) throw new Error('The server returned an invalid account session.');
      localStorage.setItem('krickbuzz.token', response.token);
      localStorage.setItem(USER_KEY, JSON.stringify(response.user));
      setUser(response.user);
    },
    signOut,
  }), [user, signOut]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const value = useContext(AuthContext);
  if (!value) throw new Error('useAuth must be used inside AuthProvider');
  return value;
}
