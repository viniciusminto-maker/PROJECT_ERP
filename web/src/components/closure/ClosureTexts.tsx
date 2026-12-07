/* Textos das janelas de confirmação/aviso do fechamento */
import { formatDateBr } from "../../utils/format";
import { IconNotice } from "./IconNotice";
import type { ClosureHistory, Company, HistoryItem, HourBank, Job, Period } from "./types";

export function PreviousPeriodText({ e }: { e: Company }) {
  return (
    <>
      Voltar <b>{e.name}</b> para o período{" "}
      <b>
        {formatDateBr(e.previous.start)} a {formatDateBr(e.previous.end)}
      </b>
      ?<br />
      <br />
      <IconNotice>
        Depois de tratar o período anterior, será <b>obrigatório fazer um novo fechamento</b>, que
        recalcula e volta o período para {formatDateBr(e.start)} a {formatDateBr(e.end)}. Relatórios
        e folha só ficam corretos após o novo fechamento.
      </IconNotice>
    </>
  );
}

export function GoBackText({
  e,
  current,
  natural,
}: {
  e: Company;
  current: Period;
  natural: Period;
}) {
  return (
    <>
      <b>{e.name}</b> está reaberta para consulta em{" "}
      <b>
        {formatDateBr(current.start)} a {formatDateBr(current.end)}
      </b>
      .<br />
      <br />
      Voltar para o período aberto{" "}
      <b>
        {formatDateBr(natural.start)} a {formatDateBr(natural.end)}
      </b>{" "}
      sem recalcular nada?
      <br />
      <br />
      <IconNotice>
        Se você ALTEROU algo no período reaberto, não volte: feche o período de novo (novo
        fechamento, que substitui o anterior).
      </IconNotice>
    </>
  );
}

export function NoHourBankText({ e, hourBank }: { e: Company; hourBank: HourBank }) {
  return (
    <>
      Nenhum colaborador de <b>{e.name}</b> tem saldo de banco de horas em{" "}
      {formatDateBr(hourBank.period.end)}.
    </>
  );
}

/** resumo do lote: um só no fim, em vez de uma janela por empresa */
export function BatchSummary({
  items,
  errors,
}: {
  items: Array<{ name: string; job?: Job }>;
  errors: Array<{ name: string; error: string }>;
}) {
  return (
    <>
      {items.map((x, i) => (
        <div key={i} style={{ marginBottom: 6 }}>
          {x.job?.status === "ok" ? "✅" : "❌"} <b>{x.name}</b>: {x.job?.message}
        </div>
      ))}
      {errors.map((x, i) => (
        <div key={"e" + i} style={{ marginBottom: 6 }}>
          ❌ <b>{x.name}</b>: não começou — {x.error}
        </div>
      ))}
    </>
  );
}

export function BatchStartErrors({
  errors,
  started,
}: {
  errors: Array<{ name: string; error: string }>;
  started: number;
}) {
  return (
    <>
      {errors.map((x, i) => (
        <div key={i}>
          <b>{x.name}</b>: {x.error}
        </div>
      ))}
      {started ? <p>As outras {started} estão fechando.</p> : null}
    </>
  );
}

export function ReopenText({ x, h, after }: { x: HistoryItem; h: ClosureHistory; after: number }) {
  return (
    <>
      Reabrir{" "}
      <b>
        {formatDateBr(x.start)} a {formatDateBr(x.end)}
      </b>{" "}
      de <b>{h.company.name}</b> para <b>consulta</b>?<br />
      <br />• O fechamento e o banco de horas <b>não são desfeitos</b> (ninguém perde a
      transferência).
      <br />• Se não alterar nada, depois é só <b>Voltar ao período aberto</b> (
      {formatDateBr(h.natural.start)} a {formatDateBr(h.natural.end)}).
      <br />• Se alterar algo, <b>feche de novo</b>: será um NOVO fechamento, que substitui o
      anterior.
      {after ? (
        <>
          <br />
          <br />
          <IconNotice>
            Há {after} período(s) fechado(s) depois deste. Como o saldo do banco passa de um mês
            para o outro, se alterar algo feche também, em ordem, os períodos seguintes.
          </IconNotice>
        </>
      ) : null}
    </>
  );
}
