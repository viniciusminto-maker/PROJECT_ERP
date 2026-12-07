/* Sessão do painel: quem está logado (/api/auth/me), entrar (com 2º fator), sair e trocar de base (master) */
import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from "react";
import { ApiError, onSessionExpired } from "../service/api";
import * as auth from "../service/auth";
import type { MfaStatus, User } from "../model/user";

interface Ctx {
  user: User | null;
  loading: boolean;
  signIn: (user: string, password: string, code?: string) => Promise<"ok" | "mfa">;
  signOut: () => Promise<void>;
  reload: () => Promise<void>;
  switchTenant: (tenant: string) => Promise<void>;
}

const SessionContext = createContext<Ctx | null>(null);

export function SessionProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [loading, setLoading] = useState(true);

  const reload = useCallback(async () => {
    try {
      const u = await auth.me();
      const m = await auth.mfaStatus().catch(() => ({}) as MfaStatus);
      setUser({ ...u, mfaPending: !!m.required && !m.enabled });
    } catch {
      setUser(null);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    const t = setTimeout(reload, 0);
    const unsubscribe = onSessionExpired(() => setUser(null));
    return () => {
      clearTimeout(t);
      unsubscribe();
    };
  }, [reload]);

  const signIn = useCallback(
    async (u: string, password: string, code?: string): Promise<"ok" | "mfa"> => {
      try {
        await auth.login({
          username: u.trim(),
          password,
          ...(code ? { code: code.trim() } : {}),
        });
      } catch (e) {
        // 401 MFA_CODE_REQUIRED: falta o código de 6 dígitos (MFA_CODE_INVALID mostra a mensagem)
        if (e instanceof ApiError && e.code === "MFA_CODE_REQUIRED" && !code) return "mfa";
        throw e;
      }
      await reload();
      return "ok";
    },
    [reload],
  );

  const signOut = useCallback(async () => {
    await auth.logout().catch(() => {});
    setUser(null);
  }, []);

  const switchTenant = useCallback(
    async (tenant: string) => {
      await auth.switchTenant(tenant);
      await reload();
    },
    [reload],
  );

  return (
    <SessionContext.Provider value={{ user, loading, signIn, signOut, reload, switchTenant }}>
      {children}
    </SessionContext.Provider>
  );
}

export function useSession(): Ctx {
  const c = useContext(SessionContext);
  if (!c) throw new Error("useSessao fora do SessaoProvider");
  return c;
}
