/* Número de solicitações pendentes, compartilhado entre o menu (Layout) e o Início (Home) */
import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import { pendingCount } from "../service/requests";

export interface PendingRequests {
  /** undefined enquanto não carregou (ou se a primeira leitura falhou) */
  pending: number | undefined;
  /** relê o número na API; mantém o anterior se falhar */
  refresh: () => Promise<void>;
  /** relê só se a última leitura (ou a que está em andamento) tiver mais de `maxAgeMs` */
  refreshIfStale: (maxAgeMs: number) => Promise<void>;
}

export const PendingRequestsContext = createContext<PendingRequests>({
  pending: undefined,
  refresh: async () => {},
  refreshIfStale: async () => {},
});

/** leitura com menos que isto é reaproveitada (Layout e Início abrindo juntos) */
export const FRESH_MS = 30_000;

/** lê o número compartilhado (dentro do Layout) */
export const usePendingRequests = () => useContext(PendingRequestsContext);

/** dono do número (o Layout): lê ao abrir e a cada `everyMs` (como o painel atual: 5 min) */
export function usePendingRequestsSource(everyMs = 5 * 60_000): PendingRequests {
  const [pending, setPending] = useState<number | undefined>(undefined);
  // leitura em andamento e quando ela começou: o Início reaproveita a leitura que o Layout acabou de fazer
  const last = useRef<{ at: number; run: Promise<void> } | null>(null);
  const refresh = useCallback(() => {
    const run = pendingCount()
      .then(setPending)
      .catch(() => {});
    last.current = { at: Date.now(), run };
    return run;
  }, []);
  const refreshIfStale = useCallback(
    (maxAgeMs: number) => {
      const l = last.current;
      return l && Date.now() - l.at < maxAgeMs ? l.run : refresh();
    },
    [refresh],
  );
  useEffect(() => {
    // primeira leitura: os efeitos dos filhos rodam antes, então se o Início acabou de ler, esta é pulada
    const t0 = setTimeout(() => void refreshIfStale(FRESH_MS), 0);
    const t = setInterval(refresh, everyMs);
    return () => {
      clearTimeout(t0);
      clearInterval(t);
    };
  }, [refresh, refreshIfStale, everyMs]);
  return useMemo(() => ({ pending, refresh, refreshIfStale }), [pending, refresh, refreshIfStale]);
}
