/* Tratamento coletivo › janela de cada ação em lote (sugestão, abono, atividade, lançamento) */
import { useEffect, useState, type ReactNode } from "react";
import { timesheetService } from "../../service/timesheet";
import { Field } from "../common/Field";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { TimesheetModal } from "../timesheet/Dialogs";
import { datesByEvent, groupBy, type PendingItem } from "../../utils/routines/collective";
import { timesheetOptions } from "./data";

export function ActionDialog({
  action,
  chosenItems,
  onClose,
  onExecute,
}: {
  action: "sugestao" | "abono" | "atividade" | "lancamento";
  chosenItems: PendingItem[];
  onClose: () => void;
  onExecute: (
    title: string,
    groups: Map<number, PendingItem[]>,
    fn: (pk: number, list: PendingItem[]) => Promise<unknown>,
  ) => void;
}) {
  const toast = useToast();
  const [op, setOp] = useState<Awaited<ReturnType<typeof timesheetOptions>> | null>(null);
  const [v, setV] = useState({
    target: "",
    justification: "",
    wholeDay: true,
    hours: "",
    activity: "",
    event: "",
  });
  useEffect(() => {
    timesheetOptions()
      .then((o) => {
        setOp(o);
        setV((x) => ({ ...x, activity: Object.keys(o.activities ?? {})[0] ?? "" }));
      })
      .catch((e: unknown) => toast(errorText(e), "erro"));
  }, [toast]);
  const ev = (op?.events ?? []).map((e) => (
    <option key={e.id} value={String(e.id)}>
      {e.code} –{e.description}
    </option>
  ));
  const days = new Set(chosenItems.map((i) => i.employeeId + i.date)).size;
  const personCount = groupBy(chosenItems).size;
  // janela igual ao "dialogo" do painel atual: título, corpo e Cancelar / ação
  const dialog = (title: string, ok: string, f: () => void, body: ReactNode) => (
    <TimesheetModal
      title={title}
      onClose={onClose}
      buttons={
        <>
          <button className="btn ghost" onClick={onClose}>
            Cancelar
          </button>
          <button className="btn primary" disabled={!op} onClick={f}>
            {ok}
          </button>
        </>
      }
    >
      {body}
    </TimesheetModal>
  );
  if (action === "sugestao") {
    const l = chosenItems.filter((i) => i.type === "missing_punch");
    return dialog(
      "Sugestão de inclusão",
      "Incluir batidas",
      () =>
        onExecute("Sugestão de inclusão", groupBy(l), async (pk, list) => {
          const dates = list.map((i) => i.date).sort();
          const s = await timesheetService.suggestions(pk, dates[0], dates[dates.length - 1]);
          const target = (s.suggestions ?? []).filter((x) => dates.includes(x.date));
          if (!target.length)
            throw new Error("sem sugestão possível (dia sem horário previsto ou sem batidas)");
          await timesheetService.approveSuggestions({
            employeeId: pk,
            items: target.map((x) => ({
              date: x.date,
              include: (x.include ?? []).map((h) => ({ time: h.time, dayOffset: h.dayOffset })),
              disregard: (x.disregard ?? []).map((d) => d.id),
            })),
          });
        }),
      <>
        Completar as batidas que faltam em <b>{l.length}</b> dia(s) de <b>{groupBy(l).size}</b>{" "}
        colaborador(es). Cada dia é <b>simulado com o cálculo</b> para fechar sem atraso e sem hora
        extra; batidas repetidas são desconsideradas.
        <br />
        <br />
        <small>
          Dias sem nenhuma batida não recebem sugestão (são falta). Para conferir antes, abra o
          colaborador no tratamento individual.
        </small>
      </>,
    );
  }
  if (action === "abono") {
    const l = chosenItems.filter((i) => i.eventId);
    return dialog(
      "Abonar",
      "Aplicar",
      () => {
        if (!v.target) return toast("Escolha o evento de abono.", "erro");
        onExecute("Abono", groupBy(l), async (pk, list) => {
          const byEvent = datesByEvent(list);
          for (const [originEvent, dates] of byEvent)
            await timesheetService.allowance({
              employeeId: pk,
              dates,
              sourceEventId: originEvent,
              targetEventId: Number(v.target),
              justificationId: Number(v.justification) || null,
              wholeDay: v.wholeDay,
              hours: v.hours || null,
            });
        });
      },
      <>
        Abonar <b>{l.length}</b> ocorrência(s) de <b>{groupBy(l).size}</b> colaborador(es). O evento
        de origem é o de cada linha (falta, atraso…).
        <br />
        <br />
        <Field label="Evento de abono (para onde vão as horas)">
          <select value={v.target} onChange={(e) => setV({ ...v, target: e.target.value })}>
            <option value="">Escolha…</option>
            {ev}
          </select>
        </Field>
        <Field label="Justificativa" style={{ marginTop: 8 }}>
          <select
            value={v.justification}
            onChange={(e) => setV({ ...v, justification: e.target.value })}
          >
            <option value="">(nenhuma)</option>
            {(op?.justifications ?? []).map((j) => (
              <option key={j.id} value={String(j.id)}>
                {j.code} –{j.description}
              </option>
            ))}
          </select>
        </Field>
        <label className="ck" style={{ marginTop: 8 }}>
          <input
            type="checkbox"
            checked={v.wholeDay}
            onChange={(e) => setV({ ...v, wholeDay: e.target.checked })}
          />{" "}
          Abonar o valor inteiro de cada ocorrência
        </label>
        <Field label="…ou só estas horas por dia (HH:MM)" style={{ marginTop: 6 }}>
          <input
            value={v.hours}
            placeholder="00:30"
            onChange={(e) => setV({ ...v, hours: e.target.value })}
          />
        </Field>
      </>,
    );
  }
  if (action === "atividade")
    return dialog(
      "Trocar atividade do dia",
      "Aplicar",
      () =>
        onExecute("Troca de atividade", groupBy(chosenItems), (pk, list) =>
          timesheetService.dayActivity({
            employeeId: pk,
            dates: [...new Set(list.map((i) => i.date))],
            value: Number(v.activity),
          }),
        ),
      <>
        Aplicar em <b>{days}</b> dia(s) de <b>{personCount}</b> colaborador(es).
        <br />
        <br />
        <Field label="Nova atividade">
          <select value={v.activity} onChange={(e) => setV({ ...v, activity: e.target.value })}>
            {Object.entries(op?.activities ?? {}).map(([k, t]) => (
              <option key={k} value={k}>
                {t}
              </option>
            ))}
          </select>
        </Field>
      </>,
    );
  return dialog(
    "Lançar evento",
    "Aplicar",
    () => {
      if (!v.event || !/^\d{1,3}:[0-5]\d$/.test(v.hours))
        return toast("Escolha o evento e informe as horas (HH:MM).", "erro");
      onExecute("Lançamento", groupBy(chosenItems), (pk, list) =>
        timesheetService.posting({
          employeeId: pk,
          dates: [...new Set(list.map((i) => i.date))],
          eventId: Number(v.event),
          hours: v.hours,
        }),
      );
    },
    <>
      Lançar em <b>{days}</b> dia(s) de <b>{personCount}</b> colaborador(es).
      <br />
      <br />
      <Field label="Evento">
        <select value={v.event} onChange={(e) => setV({ ...v, event: e.target.value })}>
          <option value="">Escolha…</option>
          {ev}
        </select>
      </Field>
      <Field label="Horas por dia (HH:MM)" style={{ marginTop: 8 }}>
        <input
          value={v.hours}
          placeholder="01:00"
          onChange={(e) => setV({ ...v, hours: e.target.value })}
        />
      </Field>
    </>,
  );
}
