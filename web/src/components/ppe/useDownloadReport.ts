/* Menu de download do relatório da tela (Excel ou PDF): abre/fecha o menu e baixa o arquivo */
import { useEffect, useState } from "react";
import { errorText } from "../../utils/format";
import { filledQuery } from "../../utils/ppe/files";
import { useToast } from "../common/Toast";
import { download } from "./files";

export function useDownloadReport(
  type: string,
  params?: () => Record<string, string>,
  before?: () => Promise<Record<string, string> | null>,
) {
  const toast = useToast();
  const [menu, setMenu] = useState<{ top: number; right: number } | null>(null);
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    if (!menu) return;
    const close = () => setMenu(null);
    const t = setTimeout(() => document.addEventListener("click", close), 0);
    return () => {
      clearTimeout(t);
      document.removeEventListener("click", close);
    };
  }, [menu]);
  async function go(format: "xlsx" | "pdf") {
    setMenu(null);
    const extra = before ? await before() : {};
    if (!extra) return;
    setBusy(true);
    try {
      const q = filledQuery({ ...(params?.() ?? {}), ...extra, format });
      await download(`/api/ppe/report/${type}?${q}`, `epi-${type}.${format}`);
      toast("Relatório baixado.");
    } catch (e) {
      toast(errorText(e), "erro");
    } finally {
      setBusy(false);
    }
  }
  return { menu, setMenu, busy, go };
}
