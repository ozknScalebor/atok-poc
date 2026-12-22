import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { get, setUnauthorizedHandler, tokenStore } from '../api/client';
import type { UserView } from '../api/types';

interface AuthState {
  user: UserView | null;
  ready: boolean;
  signedIn: (token: string, user: UserView) => void;
  signOut: () => void;
  isOperator: boolean;
  isAdmin: boolean;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserView | null>(null);
  const [ready, setReady] = useState(() => tokenStore.get() === null);

  const signOut = useCallback(() => {
    tokenStore.set(null);
    setUser(null);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(signOut);
    if (tokenStore.get()) {
      get<UserView>('/api/me')
        .then(setUser)
        .catch(signOut)
        .finally(() => setReady(true));
    }
    return () => setUnauthorizedHandler(null);
  }, [signOut]);

  const signedIn = useCallback((token: string, u: UserView) => {
    tokenStore.set(token);
    setUser(u);
  }, []);

  const value = useMemo<AuthState>(() => {
    const roles = user?.roles ?? [];
    return {
      user,
      ready,
      signedIn,
      signOut,
      isOperator: roles.some((r) => r.startsWith('AYM_')),
      isAdmin: roles.includes('AYM_ADMIN'),
    };
  }, [user, ready, signedIn, signOut]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth outside AuthProvider');
  return ctx;
}
