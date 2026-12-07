/* Corpo de cada passo do assistente de Parâmetros (Modalidade → Regras → Revisão) */
import { Field } from "../common/Field";
import { pctOk } from "../../utils/registrations/rules";
import {
  MODES,
  OP_BANK,
  OP_COMP,
  PERCENT_FIELDS,
  type Simple,
} from "../../utils/registrations/parameters";
import { RegistrationNotice } from "./shared";
import type { ParameterWizardState } from "./useParameterWizard";

const option = (
  o: { id: string; titulo: string; desc: string; ex?: string },
  on: boolean,
  f: () => void,
) => (
  <button
    key={o.id}
    type="button"
    className={"pw-opc" + (on ? " on" : "")}
    aria-pressed={on}
    onClick={f}
  >
    <span className="pw-dot" />
    <span>
      <b>{o.titulo}</b>
      <small>{o.desc}</small>
      {o.ex ? <em>{o.ex}</em> : null}
    </span>
  </button>
);

export function ParameterWizardBody({
  w,
  id,
  current,
  summary,
}: {
  w: ParameterWizardState;
  id: number | null;
  current: Simple;
  summary: Array<[string, string]>;
}) {
  const { step, mode, setMode, pct, setPct, dsrBank, setDsrBank, dsrComp, setDsrComp } = w;
  const { description, setDescription, saved, setSaved } = w;
  if (step === 1)
    return (
      <>
        {!id ? (
          <Field label="Nome do parâmetro" style={{ maxWidth: 420, marginBottom: 14 }}>
            <input
              value={description}
              placeholder="Ex.: BANCO DE HORAS LOJA"
              onChange={(e) => setDescription(e.target.value)}
            />
          </Field>
        ) : null}
        {current.mode === "other" ? (
          <RegistrationNotice icon="ti-info-circle">
            Este parâmetro usa uma configuração personalizada (
            {current.currentDescription || "ex.: cascata"}). Escolha uma modalidade abaixo para
            substituí-la, ou use as <b>configurações avançadas</b>.
          </RegistrationNotice>
        ) : null}
        <h3 className="pw-q">Qual modalidade sua empresa utiliza?</h3>
        <p className="pw-sub">Escolha uma opção. Você poderá alterá-la depois.</p>
        <div className="pw-modos">
          {MODES.map((m) => (
            <button
              key={m.id}
              type="button"
              className={"pw-modo" + (mode === m.id ? " on" : "")}
              aria-pressed={mode === m.id}
              onClick={() => {
                setMode(m.id);
                setSaved(false);
              }}
            >
              <small>{m.tag}</small>
              <b>{m.titulo}</b>
              <span>{m.desc}</span>
            </button>
          ))}
        </div>
      </>
    );
  if (step === 2 && mode === "bank")
    return (
      <>
        <h3 className="pw-q">Banco de horas — como tratar horas em domingos e feriados?</h3>
        <p className="pw-sub">
          De segunda a sábado, as horas excedentes vão para o banco na proporção 1:1.
        </p>
        <div className="pw-opcs">
          {OP_BANK.map((o) => option(o, dsrBank === o.id, () => setDsrBank(o.id)))}
        </div>
      </>
    );
  if (step === 2 && mode === "compensation")
    return (
      <>
        <h3 className="pw-q">Compensação mensal — como tratar horas em domingos e feriados?</h3>
        <p className="pw-sub">
          De segunda a sábado, créditos e débitos são compensados dentro do próprio mês.
        </p>
        <div className="pw-opcs">
          {OP_COMP.map((o) => option(o, dsrComp === o.id, () => setDsrComp(o.id)))}
        </div>
      </>
    );
  if (step === 2)
    return (
      <>
        <h3 className="pw-q">Hora extra — qual percentual você paga em cada dia?</h3>
        <p className="pw-sub">
          Informe apenas o número do adicional. A CLT exige no mínimo 50%; confira também a
          convenção coletiva da sua categoria.
        </p>
        <div className="pw-pcts">
          {PERCENT_FIELDS.map((c) => {
            const v = pct[c.k] ?? "";
            const inv = !pctOk(v);
            return (
              <div key={c.k} className={"pw-pct" + (inv ? " inv" : "")}>
                <label>
                  <b>{c.rot}</b>
                  <small>{c.dica}</small>
                </label>
                <div className="pw-in">
                  <input
                    inputMode="numeric"
                    value={v}
                    onChange={(e) => setPct({ ...pct, [c.k]: e.target.value.replace(/\D/g, "") })}
                    aria-label={c.rot}
                  />
                  <span>%</span>
                </div>
                <div className="pw-rap">
                  {c.rapidos.map((q) => (
                    <button
                      key={q}
                      type="button"
                      className={v === q ? "on" : ""}
                      onClick={() => setPct({ ...pct, [c.k]: q })}
                    >
                      {q}%
                    </button>
                  ))}
                </div>
                {inv ? <small className="pw-erro">Informe um valor entre 50% e 300%.</small> : null}
              </div>
            );
          })}
        </div>
      </>
    );
  return (
    <>
      <h3 className="pw-q">Confira antes de salvar</h3>
      <p className="pw-sub">
        Essas regras valem para todos os colaboradores com este parâmetro
        {current.activeEmployeeCount ? ` (${current.activeEmployeeCount} ativo(s))` : ""}.
      </p>
      <div className="pw-resumo">
        {summary.map(([a, b]) => (
          <div key={a}>
            <span>{a}</span>
            <b>{b}</b>
          </div>
        ))}
      </div>
      {saved ? (
        <RegistrationNotice info icon="ti-circle-check">
          Parâmetros salvos com sucesso. Recalcule os períodos abertos no tratamento/fechamento.
        </RegistrationNotice>
      ) : null}
    </>
  );
}
