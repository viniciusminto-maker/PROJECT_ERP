import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from "react";

/* ---------- toast (canto inferior direito, borda colorida à esquerda) ---------- */
type Toast = (msg: string, type?: "ok" | "erro" | "warn") => void;
const ToastCtx = createContext<Toast>(() => {});
export function ToastProvider({ children }: { children: ReactNode }) {
  const [t, setT] = useState<{ msg: string; tipo: "ok" | "erro" | "warn"; n: number } | null>(null);
  const show = useCallback<Toast>(
    (msg, type = "ok") => setT((a) => ({ msg, tipo: type, n: (a?.n ?? 0) + 1 })),
    [],
  );
  useEffect(() => {
    if (!t) return;
    const id = setTimeout(() => setT(null), 3600);
    return () => clearTimeout(id);
  }, [t]);
  return (
    <ToastCtx.Provider value={show}>
      {children}
      {t ? (
        <div
          key={t.n}
          className={"toast show " + (t.tipo === "erro" ? "err" : t.tipo)}
          role="status"
        >
          {t.msg}
        </div>
      ) : null}
    </ToastCtx.Provider>
  );
}
export const useToast = () => useContext(ToastCtx);
