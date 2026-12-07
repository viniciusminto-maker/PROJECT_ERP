/* EPI › Estoque: apoio, saldo e últimas movimentações do almoxarifado escolhido, janelas abertas e exportação */
import { useCallback, useEffect, useRef, useState } from "react";
import { ppeService } from "../../service/ppe";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import type { StockData, SupportData } from "../../model/ppe";
import { loadSupportData } from "./useSupportData";
import { useRegister } from "./useRegister";

export type StockDialog = "entrada" | "descarte" | "transporte" | "almox" | null;

export function useStock() {
  const toast = useToast();
  const [supportData, setSupportData] = useState<SupportData | null>(null);
  const [warehouse, setWarehouse] = useState("");
  const [data, setData] = useState<StockData | null>(null);
  const [error, setError] = useState("");
  const [dialog, setDialog] = useState<StockDialog>(null);
  const [inventory, setInventory] = useState<string | null>(null);
  const [n, setN] = useState(0);
  const reload = useCallback(() => setN((x) => x + 1), []);
  const { registrar: register, elemento: element } = useRegister(reload);
  const exportData = useRef<((v: Record<string, string> | null) => void) | null>(null);
  const [exportOptions, setExportOptions] = useState(false);

  useEffect(() => {
    let alive = true;
    loadSupportData(true)
      .then((a) => alive && setSupportData(a))
      .catch((e: unknown) => alive && setError(errorText(e)));
    ppeService
      .stock(warehouse)
      .then((r) => alive && setData({ items: r.items ?? [], transactions: r.transactions ?? [] }))
      .catch((e: unknown) => alive && setError(errorText(e)));
    return () => {
      alive = false;
    };
  }, [warehouse, n]);

  /** o download do relatório espera a escolha do escopo da exportação (null = cancelou) */
  const askExport = () =>
    new Promise<Record<string, string> | null>((ok) => {
      exportData.current = ok;
      setExportOptions(true);
    });
  const endExport = (v: Record<string, string> | null) => {
    setExportOptions(false);
    exportData.current?.(v);
    exportData.current = null;
  };

  return {
    toast,
    supportData,
    warehouse,
    setWarehouse,
    data,
    error,
    dialog,
    setDialog,
    inventory,
    setInventory,
    reload,
    register,
    element,
    askExport,
    exportOptions,
    endExport,
  };
}
