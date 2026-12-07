/* Editor completo de Parâmetros › aba "Cálculos" (intervalos, hora extra, dias livres, adicional noturno, outros) */
import type { ReactNode } from "react";
import { Field } from "../common/Field";
import { fieldText, type Param } from "../../utils/registrations/parameters";
import { TimeInput, Req, Section, EventSelect } from "./shared";
import type { ParameterEditorState } from "./useParameterEditor";

export function ParameterCalcsTab({ editor, p }: { editor: ParameterEditorState; p: Param }) {
  const { errors, events, overtimeTables, refresh, setCalc, switchTable } = editor;
  const c = p.calculations;
  const ck = (k: string, t: string) => (
    <label key={k} className="ck">
      <input type="checkbox" checked={!!c[k]} onChange={(e) => setCalc(k, e.target.checked)} />{" "}
      <span>{t}</span>
    </label>
  );
  const hr = (k: string, caption: ReactNode, cls = "c3") => (
    <Field label={caption} className={cls}>
      <TimeInput
        value={fieldText(c, k)}
        onChange={(v) => setCalc(k, v)}
        field={"calculations." + k}
        error={errors.tem("calculations." + k)}
      />
    </Field>
  );
  const tabOpts = (type: "D" | "N") =>
    overtimeTables
      .filter((t) => t.type === type)
      .map((t) => (
        <option key={t.id} value={String(t.id)}>
          {t.code} – {t.description}
        </option>
      ));
  return (
    <>
      <Section icon="ti-tools-kitchen-2" title="Intervalos">
        <div className="cad-grid">
          <div className="c8">
            {ck("freeDayBreakTracking", "Aponta horário de intervalos em dias livres")}
            {ck("preCalculationFm", "Pré-cálculo quando tiver F.M (falta de marcação)")}
            {ck(
              "fullBreakPayment",
              "Caso não cumpra o tempo total de refeição, gerar pagamento integral do intervalo",
            )}
            {ck("automaticBreak", "Intervalo automático (pré-assinalado)")}
            <Field label="Complemento de refeição (evento)" style={{ marginTop: 6 }}>
              <EventSelect
                value={p.events.mealComplement?.eventId}
                onChange={(v) =>
                  refresh((x) => ({
                    ...x,
                    events: {
                      ...x.events,
                      mealComplement: v ? { eventId: v } : null,
                    },
                  }))
                }
                events={events}
              />
            </Field>
          </div>
          {hr("cltBreakDeductionAbove", "CLT – desconta intervalo acima de", "c4")}
        </div>
      </Section>
      <Section icon="ti-clock-plus" title="Hora extra">
        <div className="radios">
          {(
            [
              // prettier-ignore
              [
                "entryDay",
                <>
                  Aponta horas extras excedentes à jornada de trabalho pelo dia da{" "}
                  <b>entrada</b>.
                </>,
              ],
              // prettier-ignore
              [
                "punchDay",
                <>
                  Aponta horas extras excedentes à jornada de trabalho pelo dia da{" "}
                  <b>marcação</b>.
                </>,
              ],
              [
                "wholeFreeDay",
                <>
                  Aponta horas extras pelo início/término do dia (00:00), considerando{" "}
                  <b>todas as horas trabalhadas no dia livre como extras</b>.
                </>,
              ],
            ] as const
          ).map(([v, t]) => (
            <label key={v} className="ck">
              <input
                type="radio"
                name="tipoHE"
                checked={(c.overtimeType || "entryDay") === v}
                onChange={() => setCalc("overtimeType", v)}
              />{" "}
              <span>{t}</span>
            </label>
          ))}
        </div>
        <div className="cad-grid" style={{ marginTop: 10 }}>
          <div className={"f c6" + (errors.tem("dayOvertimeTable") ? " erro" : "")}>
            <label htmlFor="par-tabd">
              <Req t="Tabela de HE diurna" />
            </label>
            <select
              id="par-tabd"
              data-campo="dayOvertimeTable"
              value={fieldText(c, "dayOvertimeTableId")}
              onChange={(e) => void switchTable("D", e.target.value)}
            >
              <option value="">— nenhuma —</option>
              {tabOpts("D")}
            </select>
            <div className="ajuda">Edite as faixas na aba "Tabela de HE diurna".</div>
          </div>
          <div className="f c6">
            <label htmlFor="par-tabn">Tabela de HE noturna</label>
            <select
              id="par-tabn"
              value={fieldText(c, "nightOvertimeTableId")}
              onChange={(e) => void switchTable("N", e.target.value)}
            >
              <option value="">— nenhuma —</option>
              {tabOpts("N")}
            </select>
            <div className="ajuda">Sem tabela noturna, a HE noturna usa a tabela diurna.</div>
          </div>
        </div>
      </Section>
      <Section icon="ti-calendar-off" title="Dias livres">
        <div className="cad-grid">
          {hr("freeDayMinimum", "Mínimo de HE / adicional noturno em dias livres")}
          {hr("freeDayBreakAboveA", "Intervalo em dia livre (A): acima de")}
          {hr("freeDayBreakDeductA", "desconta")}
          <div className="c3" />
          {hr("freeDayBreakAboveB", "Intervalo em dia livre (B): acima de")}
          {hr("freeDayBreakDeductB", "desconta")}
        </div>
      </Section>
      <Section icon="ti-moon-stars" title="Adicional noturno">
        <div className="cad-grid">
          {hr("nightPremiumStart", <Req t="Início" />, "c2")}
          {hr("nightPremiumEnd", <Req t="Fim" />, "c2")}
          {hr("nightPremiumTolerance", "Tolerância", "c2")}
          <Field label="Desconto de intervalo no adicional" className="c6">
            <select
              value={fieldText(c, "nightPremiumBreakDeductionType") || "1"}
              onChange={(e) => setCalc("nightPremiumBreakDeductionType", Number(e.target.value))}
            >
              <option value="1">Baseado nos registros (batidas)</option>
              <option value="2">Baseado no horário de trabalho</option>
            </select>
          </Field>
          <div className="c6">
            {ck("nightPremiumOnOvertime", "Calcula adicional noturno sobre a hora extra noturna")}
            {ck("nightPremiumDeductsBreak", "Desconta intervalo")}
            {ck("nightPremiumToleranceAtEnds", "Considera tolerância nas extremidades")}
          </div>
          <div className="c6">
            {ck("nightPremiumUntilWorkdayEnd", "Considerar adicional noturno até o fim da jornada")}
            <Field label="Horário limite de entrada para calcular até o fim da jornada">
              <select
                value={fieldText(c, "nightPremiumWorkdayEndLimitHour") || "0"}
                onChange={(e) => setCalc("nightPremiumWorkdayEndLimitHour", Number(e.target.value))}
              >
                {Array.from({ length: 24 }, (_, i) => (
                  <option key={i} value={String(i)}>
                    {String(i).padStart(2, "0")}:00
                  </option>
                ))}
              </select>
            </Field>
          </div>
        </div>
      </Section>
      <Section icon="ti-adjustments" title="Outros">
        <div className="cad-grid">
          <div className="c6">
            {ck("workedWeeklyRest", "Apresenta DSR e afastamento quando trabalhado")}
            {ck("rest11h", "Aponta intervalo de 11:00 h (interjornada)")}
          </div>
          <div className="c6">
            {ck("rest35h", "Aponta intervalo de 35 horas")}
            <Field label="Condição para o apontamento do intervalo de 35 h">
              <select
                value={fieldText(c, "rest35hCondition")}
                onChange={(e) =>
                  setCalc("rest35hCondition", e.target.value === "" ? null : Number(e.target.value))
                }
              >
                <option value="">— não configurado —</option>
                <option value="0">DSR do horário</option>
                <option value="1">Troca de escala</option>
              </select>
            </Field>
          </div>
        </div>
      </Section>
    </>
  );
}
