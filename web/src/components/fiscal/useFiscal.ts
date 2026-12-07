import { useEffect, useMemo, useRef, useState } from "react";
import { fiscalService } from "../../service/fiscal";
import { reportsService } from "../../service/reports";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import {
  companyIdOf,
  companyPeriod,
  filterPersons,
  physicalReps,
  reppOf,
  type Certificate,
  type Filters,
  type Rep,
  type Result,
} from "../../utils/fiscal/files";
import { downloadResult } from "./download";

let filterCache: Promise<Filters> | null = null;

/** filtros, configuração do REP-P, certificado e geração dos arquivos */
export function useFiscal(aej: boolean) {
  const toast = useToast();
  const [F, setF] = useState<Filters | null>(null);
  const [reps, setReps] = useState<Rep[]>([]);
  const [cfg, setCfg] = useState({ inpi: "", responsibleCpf: "", location: "" });
  const [cert, setCert] = useState<Certificate | null>(null);
  const [error, setError] = useState("");
  const [company, setCompany] = useState("");
  const [start, setStart] = useState("");
  const [end, setEnd] = useState("");
  const [sel, setSel] = useState<Set<number>>(new Set());
  const [search, setSearch] = useState("");
  const [isOpen, setIsOpen] = useState(false);
  const [generating, setGenerating] = useState(false);
  const [output, setOutput] = useState<{ ok?: Result; resumo?: string; erro?: string } | null>(
    null,
  );
  const box = useRef<HTMLDivElement>(null);

  useEffect(() => {
    filterCache ??= reportsService.filters<Filters>().catch((e: unknown) => {
      filterCache = null;
      throw e;
    });
    filterCache
      .then((f) => {
        setF(f);
        const id = String(f.companies[0]?.id ?? "");
        setCompany(id);
        const p = companyPeriod(f, id);
        setStart(p.start);
        setEnd(p.end);
      })
      .catch((e: unknown) => setError(errorText(e)));
    if (!aej)
      fiscalService
        .reps()
        .then((j) => {
          setReps(j.items ?? []);
          setCfg({
            inpi: j.config?.inpi ?? "",
            responsibleCpf: j.config?.responsibleCpf ?? "",
            location: j.config?.location ?? "",
          });
        })
        .catch((e: unknown) => setError(errorText(e)));
    fiscalService
      .certificate()
      .then((j) => setCert(j))
      .catch(() => {});
  }, [aej]);
  useEffect(() => {
    if (!isOpen) return;
    const f = (e: MouseEvent) =>
      box.current && !box.current.contains(e.target as Node) && setIsOpen(false);
    document.addEventListener("mousedown", f);
    return () => document.removeEventListener("mousedown", f);
  }, [isOpen]);

  const repp = reppOf(reps, company);
  const physical = physicalReps(reps);
  const persons = useMemo(() => filterPersons(F, company, search), [F, company, search]);

  function switchCompany(id: string) {
    setCompany(id);
    setSel(new Set());
    if (F) {
      const p = companyPeriod(F, id);
      setStart(p.start);
      setEnd(p.end);
    }
  }
  async function generate(body: Record<string, unknown>, url: string) {
    setGenerating(true);
    setOutput({ resumo: "Gerando…" });
    try {
      const j = await fiscalService.generate(url, body);
      downloadResult(j);
      setOutput({ ok: j });
    } catch (e) {
      setOutput({ erro: errorText(e) });
    } finally {
      setGenerating(false);
    }
  }
  function generateMain() {
    if (!company) return toast("Escolha a empresa.", "erro");
    if (aej) {
      if (!start || !end || start > end)
        return toast("Confira o período (a data inicial não pode ser maior que a final).", "erro");
      return void generate(
        { companyId: companyIdOf(company), start, end, employeeIds: [...sel] },
        "/api/fiscal/aej",
      );
    }
    void generate(
      { companyId: companyIdOf(company), serial: repp?.serial ?? "" },
      "/api/fiscal/afd",
    );
  }
  async function saveCfg() {
    try {
      const j = await fiscalService.saveConfig(cfg);

      setCfg({
        inpi: j.inpi ?? cfg.inpi,
        responsibleCpf: j.responsibleCpf ?? cfg.responsibleCpf,
        location: j.location ?? cfg.location,
      });
      toast("Configuração do REP-P salva para esta base.");
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  return {
    F,
    cfg,
    setCfg,
    cert,
    error,
    company,
    start,
    setStart,
    end,
    setEnd,
    sel,
    setSel,
    search,
    setSearch,
    isOpen,
    setIsOpen,
    generating,
    output,
    box,
    repp,
    physical,
    persons,
    switchCompany,
    generate,
    generateMain,
    saveCfg,
  };
}
