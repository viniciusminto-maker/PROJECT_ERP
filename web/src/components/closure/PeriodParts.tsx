/* Partes comuns das janelas de fechamento: datas De/Até com aviso e quitação do banco */
import { Field } from "../common/Field";
import { formatDateBr } from "../../utils/format";
import { periodHint } from "../../utils/closure/rules";
import { IconNotice } from "./IconNotice";

/* ---------- datas De/Até com aviso ao vivo ---------- */
export function PeriodFields({
  startOpen,
  start,
  end,
  onStart,
  onEnd,
}: {
  startOpen: string;
  start: string;
  end: string;
  onStart: (v: string) => void;
  onEnd: (v: string) => void;
}) {
  const d = periodHint(startOpen, start, end, formatDateBr);
  return (
    <>
      <div className="fgrid fp-datas">
        <Field label="De">
          <input type="date" value={start} onChange={(e) => onStart(e.target.value)} />
        </Field>
        <Field label="Até">
          <input type="date" value={end} onChange={(e) => onEnd(e.target.value)} />
        </Field>
      </div>
      <div className="fp-dica">
        {d ? (
          d.type === "ok" ? (
            <small>{d.text}</small>
          ) : d.type === "redo" ? (
            <IconNotice info>{d.text}</IconNotice>
          ) : (
            <div className="aviso">
              <i
                className={"ti " + (d.type === "error" ? "ti-alert-circle" : "ti-alert-triangle")}
              />
              <span>{d.text}</span>
            </div>
          )
        ) : null}
      </div>
    </>
  );
}

export function Settle({
  pos,
  neg,
  onPos,
  onNeg,
  totals,
  noParameter,
}: {
  pos: boolean;
  neg: boolean;
  onPos: (v: boolean) => void;
  onNeg: (v: boolean) => void;
  totals?: { positive: number; negative: number };
  noParameter?: string[];
}) {
  return (
    <div className="fp-bh">
      <b>Quitar banco de horas</b>
      <small style={{ display: "block", marginBottom: 6 }}>
        Sem quitar, o saldo segue como <b>verba de banco</b> para o próximo mês. Marque só se quiser{" "}
        <b>quitar</b>: aí vira hora extra / atraso e zera o saldo.
      </small>
      <label className="ck">
        <input type="checkbox" checked={pos} onChange={(e) => onPos(e.target.checked)} /> Quitar
        saldos <b>positivos</b> (vira hora extra)
        {totals ? ` — ${totals.positive} colaborador(es)` : ""}
      </label>
      <label className="ck">
        <input type="checkbox" checked={neg} onChange={(e) => onNeg(e.target.checked)} /> Quitar
        saldos <b>negativos</b> (vira atraso)
        {totals ? ` — ${totals.negative} colaborador(es)` : ""}
      </label>
      <small>
        Quitando, todo o saldo vai para o <b>evento excedente</b> de cada linha do banco no{" "}
        <b>parâmetro cadastrado</b> de cada colaborador (ex.: hora extra / atraso), igual ao
        vencimento do banco no legado, e zera o saldo.
      </small>
      {noParameter?.length ? (
        <IconNotice style={{ marginTop: 8 }}>
          Não serão quitados (o parâmetro não tem banco de horas configurado):{" "}
          {noParameter.slice(0, 6).join(", ")}
          {noParameter.length > 6 ? "…" : ""}.
        </IconNotice>
      ) : null}
    </div>
  );
}
