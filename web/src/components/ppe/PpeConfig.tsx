/* ================= CONFIGURAÇÕES ================= */
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { TEXTS, usePpeConfig } from "./usePpeConfig";

export function PpeConfig() {
  const { supportData, c, setC, managers, error, save } = usePpeConfig();
  if (error) return <Notice text={error} type="warn" />;
  if (!supportData) return <div className="empty-state">Carregando…</div>;
  return (
    <>
      <PageHeader
        title="Configurações de materiais e EPIs"
        text="Textos dos termos, alertas e motivos"
      >
        <button className="btn primary" onClick={save}>
          <i className="ti ti-device-floppy" /> Salvar
        </button>
      </PageHeader>
      <div className="panel-card">
        <div className="fgrid">
          <Field label="Avisar CA vencendo com (dias)">
            <input
              type="number"
              value={String(c.caAlertDays ?? "")}
              onChange={(e) => setC({ ...c, caAlertDays: e.target.value })}
            />
          </Field>
          <Field label="Avisar troca com (dias)">
            <input
              type="number"
              value={String(c.replacementAlertDays ?? "")}
              onChange={(e) => setC({ ...c, replacementAlertDays: e.target.value })}
            />
          </Field>
          <div className="f" style={{ justifyContent: "flex-end" }}>
            <label className="ck">
              <input
                type="checkbox"
                checked={!!c.blocksWithoutStock}
                onChange={(e) => setC({ ...c, blocksWithoutStock: e.target.checked })}
              />{" "}
              Impedir entrega sem estoque{" "}
              <small className="muted">(desligado = roda liso, estoque pode ficar negativo)</small>
            </label>
          </div>
        </div>
      </div>
      {TEXTS.map(([k, l, extra]) => (
        <div key={k} className="panel-card">
          <h3>{l}</h3>
          <textarea
            rows={5}
            style={{ width: "100%" }}
            aria-label={l}
            value={String(c[k] ?? "")}
            onChange={(e) => setC({ ...c, [k]: e.target.value })}
          />
          <small className="muted">
            Use {"{EMPRESA}"}
            {extra} — trocado pelo nome na hora.
          </small>
        </div>
      ))}
      <div className="panel-card">
        <h3>
          <i className="ti ti-helmet" /> Gestores de materiais
        </h3>
        <div>
          {managers === null ? (
            <small className="muted">Carregando…</small>
          ) : managers.length ? (
            managers.map((g, i) => (
              <span key={i}>
                {i ? " " : null}
                <span className="tag azul">
                  {g.name} · {g.badge}
                </span>
              </span>
            ))
          ) : (
            <small className="muted">Nenhum gestor marcado ainda.</small>
          )}
        </div>
        <small className="muted">
          Só o site e os gestores fazem requisições. Para marcar um gestor: Cadastros › Pessoas ›
          abra a pessoa › "Gestor de materiais (EPI)". No app ele abre o almoxarifado em "Meus
          EPIs".
        </small>
      </div>
      <div className="panel-card">
        <h3>Motivos</h3>
        {supportData.reasons.map((m) => (
          <div key={m.id}>
            {m.code} — {m.description}{" "}
            <span className="tag">
              {["entrega", "devolução", "perda", "descarte"][m.type]}
              {m.type !== 0 ? (m.returnsToStock ? " · volta ao estoque" : " · não volta") : ""}
            </span>
          </div>
        ))}
      </div>
    </>
  );
}
