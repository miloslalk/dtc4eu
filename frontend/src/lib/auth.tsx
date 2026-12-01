import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { api } from './api';
import i18n, { changeLanguage, initialSwitch, isSupportedLanguage, rememberSignedOutChoice, takeSignedOutChoice } from './i18n';
import { tokenStore } from './tokenStore';
import { ChangePasswordPage } from '../features/auth/ChangePasswordPage';
import type { MeResponse, RoleCode, ScopeInfo, TokenResponse, UserInfo } from './types';

interface AuthContextValue {
  user: UserInfo | null;
  scope: ScopeInfo | null;
  initializing: boolean;
  login: (username: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
  /** clears the forced-change state after a successful password change */
  passwordChanged: () => void;
  hasAnyRole: (...roles: RoleCode[]) => boolean;
  /** switches the interface language; saved on the account when signed in */
  chooseLanguage: (lng: string) => Promise<void>;
}

async function saveLanguage(lng: string) {
  try {
    await api.put('/auth/me/language', { language: lng });
  } catch {
    // best effort — the browser keeps the choice either way
  }
}

/**
 * At sign-in the account's saved language wins, so a shared computer does not carry
 * the previous person's choice; a language picked on the sign-in screen is saved instead.
 */
async function syncLanguage(account: UserInfo): Promise<string> {
  await initialSwitch;
  if (takeSignedOutChoice() || !isSupportedLanguage(account.preferredLang)) {
    await saveLanguage(i18n.language);
    return i18n.language;
  }
  if (account.preferredLang !== i18n.language) {
    await changeLanguage(account.preferredLang);
  }
  return account.preferredLang;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserInfo | null>(null);
  const [scope, setScope] = useState<ScopeInfo | null>(null);
  const [initializing, setInitializing] = useState(() => tokenStore.getAccess() !== null);

  // Revalidate the session on mount when a token is present.
  useEffect(() => {
    if (!tokenStore.getAccess()) {
      return;
    }
    api
      .get<MeResponse>('/auth/me')
      .then(async ({ data }) => {
        const preferredLang = await syncLanguage(data.user);
        setUser({ ...data.user, preferredLang });
        setScope(data.scope);
      })
      .catch(() => tokenStore.clear())
      .finally(() => setInitializing(false));
  }, []);

  const login = useCallback(async (username: string, password: string) => {
    const { data } = await api.post<TokenResponse>('/auth/login', { username, password });
    tokenStore.set(data.accessToken, data.refreshToken);
    const preferredLang = await syncLanguage(data.user);
    setUser({ ...data.user, preferredLang });
    const me = await api.get<MeResponse>('/auth/me');
    setScope(me.data.scope);
  }, []);

  const logout = useCallback(async () => {
    try {
      await api.post('/auth/logout');
    } catch {
      // best effort — tokens are cleared regardless
    }
    tokenStore.clear();
    setUser(null);
    setScope(null);
  }, []);

  const hasAnyRole = useCallback(
    (...roles: RoleCode[]) => user !== null && roles.some((role) => user.roles.includes(role)),
    [user],
  );

  const passwordChanged = useCallback(
    () => setUser((current) => (current ? { ...current, mustChangePassword: false } : current)),
    [],
  );

  const signedIn = user !== null;
  const chooseLanguage = useCallback(
    async (lng: string) => {
      await changeLanguage(lng);
      if (signedIn) {
        await saveLanguage(lng);
        setUser((current) => (current ? { ...current, preferredLang: lng } : current));
      } else {
        rememberSignedOutChoice();
      }
    },
    [signedIn],
  );

  const value = useMemo(
    () => ({ user, scope, initializing, login, logout, passwordChanged, hasAnyRole, chooseLanguage }),
    [user, scope, initializing, login, logout, passwordChanged, hasAnyRole, chooseLanguage],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return ctx;
}

/** Route guard: unauthenticated users are sent to the login screen. */
export function RequireAuth({ children }: { children: ReactNode }) {
  const { user, initializing } = useAuth();
  const location = useLocation();
  if (initializing) {
    return null;
  }
  if (!user) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }
  if (user.mustChangePassword) {
    return <ChangePasswordPage forced />;
  }
  return <>{children}</>;
}

/** Route guard for role-restricted areas; out-of-role users see the dashboard. */
export function RequireRole({ roles, children }: { roles: RoleCode[]; children: ReactNode }) {
  const { hasAnyRole } = useAuth();
  if (!hasAnyRole(...roles)) {
    return <Navigate to="/" replace />;
  }
  return <>{children}</>;
}
