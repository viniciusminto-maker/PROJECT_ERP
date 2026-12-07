/* Inventário de um almoxarifado: carrega os itens e o histórico, guarda a contagem e conclui (gera o termo) */
import { useEffect, useState } from "react";
import { ppeService } from "../../service/ppe";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { warehouseName } from "../../utils/ppe/stock";
import type { InventoryScreen, SupportData } from "../../model/ppe";
import { openPdf } from "./files";

export type { InventoryHistory } from "../../model/ppe";

export function useInventory(supportData: SupportData, initialWarehouse: string) {
  const toast = useToast();
  const [warehouse, setWarehouse] = useState(initialWarehouse);
  const [data, setData] = useState<InventoryScreen | null>(null);
  const [counter, setCounter] = useState<Record<number, string>>({});
  const [obs, setObs] = useState("");
  const [filter, setFilter] = useState("");
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [end, setEnd] = useState<{ text: string; id: number } | null>(null);
  const [n, setN] = useState(0);
  useEffect(() => {
    let alive = true;
    ppeService
      .inventory(warehouse)
      .then((r) => {
        if (alive) {
          setData({ items: r.items ?? [], history: r.history ?? [] });
          setCounter({});
        }
      })
      .catch((e: unknown) => toast(errorText(e), "erro"));
    return () => {
      alive = false;
    };
  }, [warehouse, n, toast]);
  const name = warehouseName(supportData, warehouse);
  const counted = (data?.items ?? []).filter((m) => (counter[m.id] ?? "") !== "");
  const withDiff = counted.filter((m) => Number(counter[m.id]) !== m.quantity).length;
  async function finish() {
    setConfirmOpen(false);
    try {
      const x = await ppeService.saveInventory({
        warehouse,
        items: counted.map((m) => ({ materialId: m.id, counted: Number(counter[m.id]) })),
        notes: obs,
      });
      setEnd({ text: x.message ?? "Inventário concluído.", id: x.id });
      setN((k) => k + 1);
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  const term = (id: number) =>
    openPdf(`/api/ppe/inventory/${id}/term`).catch((e: unknown) => toast(errorText(e), "erro"));
  return {
    toast,
    warehouse,
    setWarehouse,
    data,
    counter,
    setCounter,
    obs,
    setObs,
    filter,
    setFilter,
    confirmOpen,
    setConfirmOpen,
    end,
    setEnd,
    name,
    counted,
    withDiff,
    finish,
    term,
  };
}
