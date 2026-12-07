/* Assistente simples de Parâmetros: topo, passos, corpo do passo e rodapé */
import { Fragment } from "react";
import { wizardBlocked, wizardSummary } from "../../utils/registrations/parameters";
import { ParameterWizardBody } from "./ParameterWizardSteps";
import { useParameterWizard } from "./useParameterWizard";

export function ParameterWizard({
  id,
  onClose,
  onSavedNew,
  onAdvanced,
}: {
  id: number | null;
  onClose: () => void;
  onSavedNew: (id: number) => void;
  onAdvanced: () => void;
}) {
  const w = useParameterWizard(id, onSavedNew);
  const { current, step, setStep, mode, pct, dsrBank, dsrComp, description } = w;
  const { saved, setSaved, saving, error, goNext } = w;
  if (error) return <div className="aviso">{error}</div>;
  if (!current) return <div className="empty-state">Carregando…</div>;
  const summary = wizardSummary(mode, pct, dsrBank, dsrComp);
  const blocks = wizardBlocked(step, mode, id, description, pct, saved);
  return (
    <div className="pw">
      <div className="pw-topo">
        <div>
          <small>Parâmetros de pagamento{id ? ` · código ${current.code}` : " · novo"}</small>
          <h2>{id ? current.description : "Novo parâmetro"}</h2>
          <p>Defina como as horas trabalhadas além da jornada serão tratadas.</p>
        </div>
        <div className="pw-acoes-topo">
          <button type="button" className="btn ghost" onClick={onAdvanced}>
            <i className="ti ti-adjustments" /> Configurações avançadas
          </button>
          <button type="button" className="btn ghost" onClick={onClose}>
            <i className="ti ti-arrow-left" /> Lista
          </button>
        </div>
      </div>
      <div className="pw-passos">
        {["Modalidade", "Regras", "Revisão"].map((t, i) => (
          <Fragment key={t}>
            {i ? <i className="pw-linha" /> : null}
            <div
              className={"pw-passo" + (i + 1 < step ? " feito" : i + 1 === step ? " atual" : "")}
            >
              <span>{i + 1 < step ? "✓" : i + 1}</span>
              {t}
            </div>
          </Fragment>
        ))}
      </div>
      <div className="pw-corpo">
        <ParameterWizardBody w={w} id={id} current={current} summary={summary} />
      </div>
      <div className="pw-rodape">
        <button
          type="button"
          className="btn ghost"
          style={step === 1 ? { visibility: "hidden" } : undefined}
          onClick={() => {
            setStep(Math.max(1, step - 1));
            setSaved(false);
          }}
        >
          Voltar
        </button>
        <button type="button" className="btn primary" disabled={blocks || saving} onClick={goNext}>
          {step === 3
            ? saved
              ? "Salvo"
              : saving
                ? "Salvando…"
                : "Salvar parâmetros"
            : "Continuar"}
        </button>
      </div>
    </div>
  );
}
