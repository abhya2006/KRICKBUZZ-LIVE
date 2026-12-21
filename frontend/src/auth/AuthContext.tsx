import { createContext, useContext, useMemo, useState, type ReactNode } from 'react';

export interface AuthUser { id: string; name: string; email: string; role: 'FAN' | 'ADMIN' }
export interface AuthResponse { token: string; user: AuthUser }
interface AuthState { user: AuthUser | null; signIn: (response: AuthResponse) => void; signOut: () => void }
const AuthContext = createContext<AuthState | null>(null);
const USER_KEY = 'krickbuzz.user';

function storedUser(): AuthUser | null {
  try {
    const value = localStorage.getItem(USER_KEY);
    if (!value) return null;
    const user: AuthUser = JSON.parse(value);
    return user && typeof user.id === 'string' && (user.role === 'FAN' || user.role === 'ADMIN') ? user : null;
  } catch { return null; }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(storedUser);
  const value = useMemo<AuthState>(() => ({
    user,
    signIn: (response) => {
      localStorage.setItem('krickbuzz.token', response.token);
      localStorage.setItem(USER_KEY, JSON.stringify(response.user));
      setUser(response.user);
    },
    signOut: () => {
      localStorage.removeItem('krickbuzz.token');
      localStorage.removeItem(USER_KEY);
      setUser(null);
    },
  }), [user]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const value = useContext(AuthContext);
  if (!value) throw new Error('useAuth must be used inside AuthProvider');
  return value;
}
