import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router";
import { tenantsService } from "../../service/tenants";
import { useSession } from "../../hooks/useSession";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import type { Question } from "../timesheet/Dialogs";
import type { Activation, Base, Cancellation, Count } from "./types";

/** estado da lista de bases (com contagens, lixeira e ativações) e das janelas da tela */
export function useTenantsScreen() {
  const toast = useToast();
  const navigate = useNavigate();
  const { switchTenant } = useSession();
  const [list, setList] = useState<{
    bases: Base[];
    modelo?: string;
    cont: Map<string, Count>;
    total?: number;
  } | null>(null);
  const [error, setError] = useState("");
  const [canceled, setCanceled] = useState<{ c: Cancellation[]; a: Activation[] }>({
    c: [],
    a: [],
  });
  const [question, setQuestion] = useState<Question | null>(null);
  const [canceling, setCanceling] = useState<Base | null>(null);
  const [activating, setActivating] = useState<Cancellation | null>(null);
  const [newUser, setNewUser] = useState<Base | null>(null);

  const fetchList = useCallback(async () => {
    try {
      const [r, c] = await Promise.all([
        tenantsService.list(),
        tenantsService.count().catch(() => ({
          items: [] as Count[],
          totalActiveEmployees: 0,
        })),
      ]);
      setList({
        bases: r.items ?? [],
        modelo: r.templateTenant ?? undefined,
        cont: new Map((c.items ?? []).map((x) => [x.id, x])),
        total: c.totalActiveEmployees,
      });
      setError("");
      const [cc, aa] = await Promise.all([
        tenantsService.cancellations().catch(() => [] as Cancellation[]),
        tenantsService.activations().catch(() => [] as Activation[]),
      ]);
      setCanceled({ c: cc ?? [], a: aa ?? [] });
    } catch (e) {
      setError(errorText(e));
    }
  }, []);
  useEffect(() => {
    const t = setTimeout(() => void fetchList(), 0);
    return () => clearTimeout(t);
  }, [fetchList]);

  async function signIn(id: string) {
    try {
      await switchTenant(id);
      toast("Base trocada.", "ok");
      navigate("/");
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  const counts = list ? [...list.cont.values()] : [];
  return {
    list,
    error,
    canceled,
    question,
    setQuestion,
    canceling,
    setCanceling,
    activating,
    setActivating,
    newUser,
    setNewUser,
    fetchList,
    signIn,
    counts,
  };
}
