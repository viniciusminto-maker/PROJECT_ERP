/* Entrega para a pessoa aberta: estoque, motivo, itens marcados, catálogo, requisições pendentes e o registro */
import { useEffect, useMemo, useState } from "react";
import { ppeService } from "../../service/ppe";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import type { Question } from "../timesheet/Dialogs";
import { onlyActive } from "../../utils/ppe/materials";
import {
  checkedDeliveryItems,
  deliveryRows,
  initialWarehouse,
  itemState,
  type DeliverySelection,
} from "../../utils/ppe/delivery";
import type { ConfirmData, Material, PersonData, SupportData } from "../../model/ppe";
import { memory, todayIso } from "./deliveryMemory";
import { MS_PER_DAY } from "../../utils/constants";

export function useDeliverItems(
  D: PersonData,
  supportData: SupportData,
  register: (c: Record<string, unknown>, name: string) => void,
  onChanged: () => void,
) {
  const toast = useToast();
  const activeList = onlyActive(supportData);
  const [warehouse, setWarehouseState] = useState(() =>
    initialWarehouse(memory.warehouse, activeList),
  );
  const setWarehouse = (a: string) => {
    memory.warehouse = a;
    setWarehouseState(a);
  };
  const [reason, setReason] = useState("");
  const [extra, setExtra] = useState<Material[]>([]);
  const [tried, setTried] = useState(false);
  const [search, setSearch] = useState("");
  const [catalog, setCatalog] = useState<Material[] | null>(null);
  const [question, setQuestion] = useState<Question | null>(null);
  const [isPending, setIsPending] = useState<{
    id: number;
    warehouse: string;
    passo: "estoque" | "conf";
  } | null>(null);
  const [end, setEnd] = useState<{ title: string; text: string; term?: number } | null>(null);
  const mat = useMemo(
    () => new Map([...D.materials, ...extra].map((m) => [m.id, m])),
    [D.materials, extra],
  );
  const possession = useMemo(
    () => new Map(D.possession.map((x) => [x.materialId, x])),
    [D.possession],
  );
  const [today] = useState(todayIso);
  const [limit] = useState(() => new Date(Date.now() + 7 * MS_PER_DAY).toISOString().slice(0, 10));
  const rows = useMemo(
    () => deliveryRows(D.profile, extra, possession, mat, today, limit),
    [D.profile, extra, possession, mat, today, limit],
  );
  const [sel, setSel] = useState<DeliverySelection>({});
  const state = (id: number, initialChecked: boolean, q: number) =>
    itemState(sel, id, initialChecked, q);
  const checkedItems = checkedDeliveryItems(rows, sel);
  const controlled = checkedItems.filter((i) => mat.get(i.materialId)?.controlsStock !== false);
  const pendingItem = D.history.filter((x) => x.type === "DELIVERY" && x.status === "PENDING");
  const reasons = supportData.reasons.filter((m) => m.active && m.type === 0);

  useEffect(() => {
    if (!search.trim() || catalog) return;
    ppeService
      .materials()
      .then((r) => setCatalog(r))
      .catch(() => setCatalog([]));
  }, [search, catalog]);
  const matches =
    search.trim() && catalog
      ? catalog
          .filter((m) =>
            `${m.description} ${m.code} ${m.caNumber ?? ""}`
              .toLowerCase()
              .includes(search.trim().toLowerCase()),
          )
          .slice(0, 8)
      : [];

  const validate = () => {
    setTried(true);
    if (!warehouse) {
      toast("Escolha de qual estoque sai (no alto).", "erro");
      return false;
    }
    if (!reason) {
      toast("Escolha o motivo.", "erro");
      return false;
    }
    return true;
  };
  async function requestOnly() {
    if (!checkedItems.length) return toast("Marque os itens da requisição.", "erro");
    if (!validate()) return;
    try {
      await ppeService.createMovement({
        type: "DELIVERY",
        personId: D.employee.personId,
        warehouse,
        reasonId: Number(reason) || null,
        items: checkedItems,
      });
      toast("Requisição montada: entregue quando a pessoa vier retirar.");
      onChanged();
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  function deliver() {
    if (!checkedItems.length) return toast("Marque o que está sendo entregue.", "erro");
    if (!validate()) return;
    register(
      {
        type: "DELIVERY",
        personId: D.employee.personId,
        warehouse,
        reasonId: Number(reason) || null,
        items: checkedItems,
      },
      "Entrega",
    );
  }
  async function finishPending(confirmData: ConfirmData) {
    if (!isPending) return;
    const { id, warehouse: a } = isPending;
    setIsPending(null);
    try {
      const r = await ppeService.completeMovement(id, { ...confirmData, warehouse: a });
      setEnd({ title: "Entrega registrada", text: r.message ?? "", term: id });
      onChanged();
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  return {
    toast,
    activeList,
    warehouse,
    setWarehouse,
    reason,
    setReason,
    extra,
    setExtra,
    tried,
    search,
    setSearch,
    catalog,
    question,
    setQuestion,
    isPending,
    setIsPending,
    end,
    setEnd,
    mat,
    rows,
    sel,
    setSel,
    state,
    controlled,
    pendingItem,
    reasons,
    matches,
    requestOnly,
    deliver,
    finishPending,
  };
}
