/* Editor completo de Parâmetros › aba "Banco de horas" (transferência, personalização e regras de crédito/débito) */
import { useState } from "react";
import { Field } from "../common/Field";
import type { HourBankRule, Param } from "../../utils/registrations/parameters";
import {
  TimeInput,
  QuestionDialog,
  Section,
  EventSelect,
  useFieldErrors,
  type EventItem,
  type Question,
} from "./shared";

export function ParameterHourBankTab({
  hourBank,
  setHourBank,
  events,
  errors,
}: {
  hourBank: Param["hourBank"];
  setHourBank: (k: string, v: unknown) => void;
  events: EventItem[];
  errors: ReturnType<typeof useFieldErrors>;
}) {
  const [question, setQuestion] = useState<Question | null>(null);
  const s = (k: string) =>
    hourBank[k] === null || hourBank[k] === undefined ? "" : String(hourBank[k]);
  const rules = (t: "credits" | "debits") => (
    <Section
      key={t}
      icon={t === "credits" ? "ti-plus" : "ti-minus"}
      title={t === "credits" ? "Créditos" : "Débitos"}
      dir={
        <button className="btn ghost" onClick={() => setHourBank(t, [...hourBank[t], {}])}>
          <i className="ti ti-plus" /> Adicionar linha
        </button>
      }
    >
      <div className="ajuda">
        Cada linha: o evento de <b>origem</b> apurado vai para o <b>destino</b> no banco; o que
        passar do limite vai para o <b>excedente</b>.
      </div>
      <div style={{ overflowX: "auto" }}>
        <table className="bh-tab">
          <thead>
            <tr>
              <th style={{ width: 40 }}>Ordem</th>
              <th>Origem</th>
              <th style={{ width: 90 }}>%</th>
              <th>Destino</th>
              <th>Excedente</th>
              <th style={{ width: 40 }} title="Mostrar na coluna de percentual">
                P
              </th>
              <th style={{ width: 40 }} />
            </tr>
          </thead>
          <tbody>
            {hourBank[t].map((r, i) => {
              const set = (p: Partial<HourBankRule>) =>
                setHourBank(
                  t,
                  hourBank[t].map((x, k) => (k === i ? { ...x, ...p } : x)),
                );
              return (
                <tr key={i}>
                  <td>{i + 1}</td>
                  <td>
                    <EventSelect
                      value={r.origin?.eventId}
                      onChange={(v) => set({ origin: v ? { eventId: v } : null })}
                      events={events}
                      empty="— escolha —"
                    />
                  </td>
                  <td>
                    <input
                      type="number"
                      step="0.01"
                      min={0}
                      aria-label="%"
                      value={String(r.percentage ?? 0)}
                      onChange={(e) => set({ percentage: e.target.value })}
                    />
                  </td>
                  <td>
                    <EventSelect
                      value={r.destination?.eventId}
                      onChange={(v) => set({ destination: v ? { eventId: v } : null })}
                      events={events}
                      empty="— escolha —"
                    />
                  </td>
                  <td>
                    <EventSelect
                      value={r.excess?.eventId}
                      onChange={(v) => set({ excess: v ? { eventId: v } : null })}
                      events={events}
                      empty="— escolha —"
                    />
                  </td>
                  <td>
                    <input
                      type="checkbox"
                      aria-label="Mostrar na coluna de percentual"
                      checked={!!r.showPercentage}
                      onChange={(e) => set({ showPercentage: e.target.checked })}
                    />
                  </td>
                  <td>
                    <button
                      className="icone btn ghost"
                      title="Remover linha"
                      aria-label="Remover linha"
                      onClick={() =>
                        setQuestion({
                          title: "Remover regra",
                          text: "Remover esta linha do banco de horas?",
                          ok: "Remover",
                          danger: true,
                          action: () =>
                            setHourBank(
                              t,
                              hourBank[t].filter((_, k) => k !== i),
                            ),
                        })
                      }
                    >
                      <i className="ti ti-trash" />
                    </button>
                  </td>
                </tr>
              );
            })}
            {!hourBank[t].length ? (
              <tr>
                <td colSpan={7} className="ajuda" style={{ textAlign: "center", padding: 14 }}>
                  Nenhuma regra. Clique em "Adicionar linha".
                </td>
              </tr>
            ) : null}
          </tbody>
        </table>
      </div>
    </Section>
  );
  const val = (k: string, tk: string, caption: string) => (
    <div className="f c6">
      <label htmlFor={"bh-" + k}>{caption}</label>
      <div className="ev-sel">
        <input
          id={"bh-" + k}
          type="number"
          min={0}
          style={{ maxWidth: 80 }}
          value={s(k)}
          onChange={(e) => setHourBank(k, e.target.value)}
        />
        <select
          aria-label={caption + " (unidade)"}
          value={s(tk)}
          onChange={(e) => setHourBank(tk, e.target.value)}
        >
          <option value="">—</option>
          <option value="D">dias</option>
          <option value="M">meses</option>
          <option value="A">anos</option>
        </select>
      </div>
    </div>
  );
  return (
    <>
      <div className="cad-grid">
        <div className="c6">
          <Section icon="ti-transfer" title="Transferência para o próximo mês">
            <table className="bh-tab">
              <thead>
                <tr>
                  <th />
                  <th>Transfere</th>
                  <th>% </th>
                  <th>Limite (horas)</th>
                </tr>
              </thead>
              <tbody>
                {(["credit", "debit"] as const).map((t) => (
                  <tr key={t}>
                    <td>{t === "credit" ? "Crédito" : "Débito"}</td>
                    <td>
                      <input
                        type="checkbox"
                        aria-label="Transfere"
                        checked={!!hourBank[t === "credit" ? "transferCredit" : "transferDebit"]}
                        onChange={(e) =>
                          setHourBank(
                            t === "credit" ? "transferCredit" : "transferDebit",
                            e.target.checked,
                          )
                        }
                      />
                    </td>
                    <td>
                      <input
                        type="number"
                        step="0.01"
                        min={0}
                        placeholder="tudo"
                        aria-label="%"
                        title="Vazio = transfere 100% (igual ao legado). Ex.: 50 = só metade vai para o próximo mês; o resto vai para o excedente."
                        value={s(t + "Percentage")}
                        onChange={(e) => setHourBank(t + "Percentage", e.target.value)}
                      />
                    </td>
                    <td>
                      <TimeInput
                        isLong
                        value={s(t + "Limit")}
                        onChange={(v) => setHourBank(t + "Limit", v)}
                      />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            <p className="ajuda" style={{ margin: "6px 0 0" }}>
              % vazio = transfere tudo (como no legado). Só preencha para limitar: 1 = só 1% das
              horas vai para o próximo mês.
            </p>
            <Field label="Tolerância (minutos)" style={{ marginTop: 10, maxWidth: 220 }}>
              <input
                type="number"
                min={0}
                max={1440}
                value={s("tolerance")}
                onChange={(e) => setHourBank("tolerance", e.target.value)}
              />
            </Field>
          </Section>
        </div>
        <div className="c6">
          <Section icon="ti-settings" title="Personalização">
            <div className="cad-grid">
              <Field label="Tipo" className="c6">
                <select
                  value={s("customization") || "A"}
                  onChange={(e) => setHourBank("customization", e.target.value)}
                >
                  <option value="A">Normal</option>
                  <option value="H">Banco de horas progressivo</option>
                </select>
              </Field>
              <Field
                label="Data inicial do ciclo"
                className={"c6" + (errors.tem("hourBank.cycleStart") ? " erro" : "")}
              >
                <input
                  type="date"
                  data-campo="hourBank.cycleStart"
                  value={s("cycleStart")}
                  onChange={(e) => setHourBank("cycleStart", e.target.value)}
                />
              </Field>
              {val("creditValidity", "creditValidityType", "Validade do crédito")}
              {val("debitValidity", "debitValidityType", "Validade do débito")}
              <Field label="Contabilizar vencimento" className="c12">
                <select
                  value={s("accountingType")}
                  onChange={(e) => setHourBank("accountingType", e.target.value)}
                >
                  <option value="">— padrão —</option>
                  <option value="D">A partir da data de ocorrência</option>
                  <option value="P">De acordo com o período de apuração</option>
                </select>
              </Field>
            </div>
          </Section>
        </div>
      </div>
      {rules("credits")}
      {rules("debits")}
      <QuestionDialog p={question} onClose={() => setQuestion(null)} />
    </>
  );
}
