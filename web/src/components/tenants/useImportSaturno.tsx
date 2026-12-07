import { useEffect, useState } from "react";
import { tenantsService } from "../../service/tenants";
import { errorText } from "../../utils/format";
import type { Question } from "../timesheet/Dialogs";
import type { Base, ImportResult } from "./types";
import { useOrigins } from "./useOrigins";

/** importação de cadastro do Saturno: campos, padrões da base de destino e execução */
export function useImportSaturno(
  bases: Base[],
  tenant: string,
  setQuestion: (p: Question) => void,
) {
  const { orig, search: doSearch } = useOrigins();
  const [v, setV] = useState({
    servidor: "",
    origem: "",
    base: tenant,
    parametro: "",
    horario: "",
  });
  const [defaults, setDefaults] = useState<{
    base: string;
    erro?: string;
    parametros: Array<{ codigo: string; descricao: string }>;
    horarios: Array<{ codigo: string; descricao: string }>;
  } | null>(null);
  const [res, setRes] = useState<{ r?: ImportResult; erro?: string; rodando?: string } | null>(
    null,
  );
  useEffect(() => {
    void doSearch("");
  }, [doSearch]);
  useEffect(() => {
    if (!v.base) return;
    let alive = true;
    tenantsService
      .importDefaults(v.base)
      .then((r) => {
        if (!alive) return;
        const opt = (l: Array<{ code: number; description: string }> | undefined) =>
          (l ?? []).map((x) => ({ codigo: String(x.code), descricao: x.description }));
        const parameters = opt(r.parameters),
          schedules = opt(r.schedules);
        setDefaults({ base: v.base, parametros: parameters, horarios: schedules });
        setV((x) => ({
          ...x,
          parametro: String(parameters[0]?.codigo ?? ""),
          horario: String(schedules[0]?.codigo ?? ""),
        }));
      })
      .catch(
        (e: unknown) =>
          alive && setDefaults({ base: v.base, erro: errorText(e), parametros: [], horarios: [] }),
      );
    return () => {
      alive = false;
    };
  }, [v.base]);
  const pad = defaults?.base === v.base ? defaults : null;
  async function run(simulate: boolean) {
    setRes({ rodando: simulate ? "Simulando" : "Importando" });
    try {
      const r = await tenantsService.importRegistration({
        origin: v.origem,
        server: v.servidor.trim(),
        tenant: v.base,
        parameterCode: v.parametro ? Number(v.parametro) : null,
        scheduleCode: v.horario ? Number(v.horario) : null,
        simulate,
      });

      setRes({ r });
    } catch (e) {
      setRes({ erro: errorText(e) });
    }
  }
  function ask(simulate: boolean) {
    if (!v.origem) {
      setRes({ erro: "Escolha o banco do Saturno." });
      return;
    }
    if (simulate) {
      void run(true);
      return;
    }
    setQuestion({
      title: "Importar do Saturno",
      ok: "Importar",
      text: (
        <>
          Importar do <b>{v.origem}</b> para a base{" "}
          <b>{bases.find((b) => b.id === v.base)?.label ?? v.base}</b>? Empresas, horários e
          funcionários novos serão gravados. Rode “Simular” antes para conferir.
        </>
      ),
      action: () => void run(false),
    });
  }
  const reasons = res?.r?.employees?.reasons ?? [];
  return { orig, doSearch, v, setV, pad, res, ask, reasons };
}
