import { createContext, useCallback, useContext, useEffect, useMemo, type ReactNode } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { authApi } from '../../api/endpoints';
import { ApiError, onSessionExpired } from '../../api/client';
import type { User } from '../../types';

interface AuthState {
  user: User | null;
  loading: boolean;
  isAdmin: boolean;
  login: (email: string, password: string) => Promise<User>;
  register: (data: { email: string; displayName: string; password: string; confirmPassword: string }) => Promise<User>;
  logout: () => Promise<void>;
  setUser: (u: User) => void;
}

const AuthContext = createContext<AuthState | null>(null);
export const ME_KEY = ['auth', 'me'] as const;

/**
 * Session state comes from GET /auth/me. Tokens live only in HttpOnly cookies,
 * so the browser JavaScript never sees them.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const qc = useQueryClient();
  const me = useQuery({
    queryKey: ME_KEY,
    queryFn: async () => {
      try {
        return await authApi.me();
      } catch (e) {
        if (e instanceof ApiError && e.status === 401) return null;
        throw e;
      }
    },
    staleTime: 5 * 60_000,
    retry: false,
  });

  const setUser = useCallback((u: User | null) => qc.setQueryData(ME_KEY, u), [qc]);

  useEffect(() => onSessionExpired(() => {
    if (qc.getQueryData(ME_KEY)) {
      setUser(null);
      qc.removeQueries({ predicate: (q) => q.queryKey[0] !== 'auth' });
    }
  }), [qc, setUser]);

  const value = useMemo<AuthState>(() => ({
    user: me.data ?? null,
    loading: me.isPending,
    isAdmin: me.data?.role === 'ADMIN',
    login: async (email, password) => {
      const { user } = await authApi.login(email, password);
      qc.removeQueries({ predicate: (q) => q.queryKey[0] !== 'auth' });
      setUser(user);
      return user;
    },
    register: async (data) => {
      const { user } = await authApi.register(data);
      qc.removeQueries({ predicate: (q) => q.queryKey[0] !== 'auth' });
      setUser(user);
      return user;
    },
    logout: async () => {
      try {
        await authApi.logout();
      } finally {
        setUser(null);
        qc.removeQueries({ predicate: (q) => q.queryKey[0] !== 'auth' });
      }
    },
    setUser: (u) => setUser(u),
  }), [me.data, me.isPending, qc, setUser]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
