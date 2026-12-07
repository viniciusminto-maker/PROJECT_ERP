/* EPI › Configurações: parâmetros (alertas, textos dos termos), gestores de materiais e salvar */
import { useEffect, useState } from "react";
import { ppeService } from "../../service/ppe";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import type { Manager, SupportData } from "../../model/ppe";
import { optionalNumber } from "../../utils/ppe/registrations";
import { loadSupportData } from "./useSupportData";

/** [campo dos parâmetros (apoio e corpo do POST), título, variáveis extras do texto] */
export const TEXTS: Array<
  ["deliveryText" | "returnText" | "transferText" | "disposalText", string, string]
> = [
  ["deliveryText", "Termo de entrega", ""],
  ["returnText", "Termo de devolução", ""],
  ["transferText", "Termo de transporte", ", {ORIGEM} e {DESTINO}"],
  ["disposalText", "Termo de descarte", " e {ORIGEM}"],
];

export function usePpeConfig() {
  const toast = useToast();
  const [supportData, setSupportData] = useState<SupportData | null>(null);
  const [c, setC] = useState<Record<string, string | boolean>>({});
  const [managers, setManagers] = useState<Manager[] | null>(null);
  const [error, setError] = useState("");
  useEffect(() => {
    loadSupportData(true)
      .then((a) => {
        setSupportData(a);
        const p = a.settings ?? {};
        setC({
          caAlertDays: String(p.caAlertDays ?? 30),
          replacementAlertDays: String(p.replacementAlertDays ?? 7),
          blocksWithoutStock: !!p.blocksWithoutStock,
          ...Object.fromEntries(TEXTS.map(([k]) => [k, String(p[k] ?? "")])),
        });
      })
      .catch((e: unknown) => setError(errorText(e)));
    ppeService
      .managers()
      .then((g) => setManagers(g))
      .catch(() => setManagers([]));
  }, []);
  async function save() {
    try {
      const r = await ppeService.saveParams({
        ...Object.fromEntries(TEXTS.map(([k]) => [k, String(c[k] ?? "")])),
        caAlertDays: optionalNumber(String(c.caAlertDays ?? "")),
        replacementAlertDays: optionalNumber(String(c.replacementAlertDays ?? "")),
        blocksWithoutStock: !!c.blocksWithoutStock,
      });
      toast(r.message ?? "Configurações salvas.");
      loadSupportData(true).catch(() => {});
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  return { supportData, c, setC, managers, error, save };
}
