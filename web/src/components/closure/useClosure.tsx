/* Estado, carga e ações da tela de fechamento de período */
import { useCallback, useEffect, useRef, useState } from "react";
import { ApiError } from "../../service/api";
import { closureService } from "../../service/closure";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import type { Question } from "../timesheet/Dialogs";
import { settleMode, skipDetails } from "../../utils/closure/rules";
import { keepSelectable, runningJobIds, totalPeople } from "../../utils/closure/companies";
import {
  BatchStartErrors,
  BatchSummary,
  GoBackText,
  NoHourBankText,
  PreviousPeriodText,
} from "./ClosureTexts";
import type {
  AlertMsg,
  ClosureCompanies,
  ClosureTab,
  Company,
  Dialog,
  HourBank,
  Job,
  Period,
  Publish,
  SkipPrompt,
} from "./types";

export function useClosure() {
  const toast = useToast();
  const [data, setData] = useState<ClosureCompanies | null>(null);
  const [msg, setMsg] = useState("");
  const [tab, setTab] = useState<ClosureTab>("open");
  const [sel, setSel] = useState<Set<number>>(new Set());
  const [dialog, setDialog] = useState<Dialog | null>(null);
  const [question, setQuestion] = useState<Question | null>(null);
  const [alertMsg, setAlertMsg] = useState<AlertMsg | null>(null);
  const [skipPrompt, setSkipPrompt] = useState<SkipPrompt | null>(null);
  const [jobs, setJobs] = useState<Record<string, Job>>({});
  const [n, setN] = useState(0);
  const batch = useRef(new Map<string, { name: string; job?: Job }>());
  const batchErrors = useRef<Array<{ name: string; error: string }>>([]);

  const reload = useCallback(() => setN((x) => x + 1), []);
  useEffect(() => {
    let alive = true;
    closureService
      .companies()
      .then((d) => {
        if (!alive) return;
        setData(d);
        setMsg("");
        setSel((s) => keepSelectable(s, d.items));
      })
      .catch((e: unknown) => alive && setMsg(errorText(e)));
    return () => {
      alive = false;
    };
  }, [n]);

  /* ---------- acompanha os processamentos em andamento ---------- */
  const runningKey = runningJobIds(data?.items ?? []).join(",");
  useEffect(() => {
    if (!runningKey) return;
    const ids = runningKey.split(",");
    const t = setInterval(async () => {
      const r = await Promise.all(ids.map((id) => closureService.job(id).catch(() => null)));
      setJobs((o) => {
        const nn = { ...o };
        for (const j of r) if (j) nn[String(j.id)] = j;
        return nn;
      });
      const finished = r.filter((j): j is Job => !!j && j.status !== "running");
      if (!finished.length) return;
      for (const j of finished) {
        const batchEntry = batch.current.get(String(j.id));
        if (batchEntry) batchEntry.job = j;
        else if (j.type === "close" || !j.type)
          setAlertMsg({
            title: j.status === "ok" ? "Fechamento concluído" : "Fechamento com erro",
            text: j.message ?? "",
          });
      }
      // lote: um resumo só no fim, em vez de uma janela por empresa
      const batchItems = [...batch.current.values()];
      if (batchItems.length && batchItems.every((x) => x.job && x.job.status !== "running")) {
        const allOk =
          batchItems.every((x) => x.job?.status === "ok") && !batchErrors.current.length;
        setAlertMsg({
          title: allOk ? "Fechamento em lote concluído" : "Fechamento em lote terminou com erro",
          text: <BatchSummary items={batchItems} errors={batchErrors.current} />,
        });
        batch.current.clear();
        batchErrors.current = [];
      }
      reload();
    }, 1500);
    return () => clearInterval(t);
  }, [runningKey, reload]);

  /* ---------- envio: 409 SKIP_NOT_CONFIRMED (details = dias pulados) = pede a confirmação e reenvia ---------- */
  async function sendWithSkip<T>(
    send: (body: Record<string, unknown>) => Promise<T>,
    body: Record<string, unknown>,
    action: string,
    onDone: (j: T) => void,
  ) {
    try {
      onDone(await send(body));
    } catch (e) {
      const p = e instanceof ApiError ? skipDetails(e.status, e.code, e.details) : null;
      if (!(e instanceof ApiError) || !p) throw e;
      setSkipPrompt({
        text: e.message,
        ...p,
        action,
        retry: async () => {
          try {
            onDone(await send({ ...body, confirmSkip: true }));
          } catch (e2) {
            setAlertMsg({ title: "Não foi possível concluir", text: errorText(e2) });
          }
        },
      });
    }
  }

  const hourBankOf = (e: Company) =>
    closureService
      .hourBank(e.id)
      .then((d) => (d.items.length ? d : null))
      .catch(() => null);
  async function toggleOpen(e: Company) {
    setDialog({ t: "close", e, hourBank: await hourBankOf(e) });
  }
  async function openBatch() {
    const list = (data?.items ?? []).filter((e) => sel.has(e.id));
    if (!list.length) return;
    setDialog({ t: "batch", list, hourBanks: await Promise.all(list.map(hourBankOf)) });
  }
  async function openHourBank(e: Company) {
    try {
      const hourBank = await closureService.hourBank(e.id);
      if (!hourBank.items.length)
        return setAlertMsg({
          title: "Banco de horas",
          text: <NoHourBankText e={e} hourBank={hourBank} />,
        });
      setDialog({ t: "hourBank", e, hourBank });
    } catch (err) {
      toast(errorText(err), "erro");
    }
  }
  function openPrevious(e: Company) {
    setQuestion({
      title: "Abrir período anterior",
      text: <PreviousPeriodText e={e} />,
      ok: "Abrir período",
      danger: true,
      action: async () => {
        try {
          const j = await closureService.openPrevious(e.id);
          setAlertMsg({ title: "Período reaberto", text: j.message ?? "" });
          reload();
        } catch (err) {
          toast(errorText(err), "erro");
        }
      },
    });
  }
  function goBack(e: Company, current: Period, natural: Period) {
    setQuestion({
      title: "Voltar ao período aberto",
      text: <GoBackText e={e} current={current} natural={natural} />,
      ok: "Voltar ao período aberto",
      action: async () => {
        try {
          const j = await closureService.revert(e.id);
          toast(j.message ?? "Feito.");
          reload();
        } catch (err) {
          setAlertMsg({ title: "Não foi possível voltar", text: errorText(err) });
        }
      },
    });
  }

  /* ---------- envios das janelas ---------- */
  const closeOne = (body: Record<string, unknown>) =>
    sendWithSkip(closureService.close, body, "fechar", () => {
      setDialog(null);
      toast("Fechamento iniciado. Acompanhe o progresso no cartão da empresa.");
      reload();
    });

  async function closeBatch(
    list: Company[],
    hourBanks: Array<HourBank | null>,
    settle: ReturnType<typeof settleMode>,
    publish: Publish | null,
  ) {
    setDialog(null);
    // dispara todas juntas; uma empresa com erro não segura as outras
    const res = await Promise.all(
      list.map(async (e, i) => {
        try {
          const job = await closureService.close({
            companyId: e.id,
            periodStart: e.start,
            periodEnd: e.end,
            start: e.start,
            end: e.end,
            settle: hourBanks[i] ? settle : null,
            publish,
          });
          return { e, job };
        } catch (err) {
          return { e, error: errorText(err) };
        }
      }),
    );
    const started = res.filter((r) => r.job);
    batch.current.clear();
    for (const r of started) if (r.job) batch.current.set(String(r.job.id), { name: r.e.name });
    batchErrors.current = res
      .filter((r) => r.error)
      .map((r) => ({ name: r.e.name, error: r.error ?? "" }));
    if (batchErrors.current.length)
      setAlertMsg({
        title: "Algumas empresas não começaram",
        text: <BatchStartErrors errors={batchErrors.current} started={started.length} />,
      });
    else
      toast(`${started.length} fechamento(s) iniciado(s) ao mesmo tempo. Acompanhe nos cartões.`);
    if (!started.length) batchErrors.current = [];
    setSel(new Set());
    reload();
  }

  const changePeriod = (e: Company, start: string, end: string) =>
    sendWithSkip(
      closureService.changePeriod,
      { companyId: e.id, start, end },
      "alterar o período",
      (j) => {
        setDialog(null);
        setAlertMsg({ title: "Período alterado", text: j.message ?? "" });
        reload();
      },
    );

  function continueSkip() {
    if (!skipPrompt) return;
    const r = skipPrompt.retry;
    setSkipPrompt(null);
    void r();
  }

  function toggleSelected(id: number, checked: boolean) {
    setSel((s) => {
      const x = new Set(s);
      if (checked) x.add(id);
      else x.delete(id);
      return x;
    });
  }

  const items = data?.items ?? [];
  const selectable = items.filter((e) => e.job?.status !== "running");
  const all = selectable.length > 0 && selectable.every((e) => sel.has(e.id));
  const nSelected = items.filter((e) => sel.has(e.id));
  const toggleAll = () => setSel(all ? new Set() : new Set(selectable.map((e) => e.id)));

  return {
    data,
    msg,
    tab,
    setTab,
    sel,
    dialog,
    setDialog,
    question,
    setQuestion,
    alertMsg,
    setAlertMsg,
    skipPrompt,
    setSkipPrompt,
    jobs,
    reload,
    items,
    all,
    nSelected,
    selectedPeople: totalPeople(nSelected),
    toggleAll,
    toggleSelected,
    toggleOpen,
    openBatch,
    openHourBank,
    openPrevious,
    goBack,
    closeOne,
    closeBatch,
    changePeriod,
    continueSkip,
  };
}
