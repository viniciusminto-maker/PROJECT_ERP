import { Field } from "../common/Field";
import type { Question } from "../timesheet/Dialogs";
import type { Base, ImportResult } from "./types";
import { importRows } from "../../utils/tenants/format";
import { OriginSelect } from "./OriginSelect";
import { useImportSaturno } from "./useImportSaturno";

/* ---------- importação de cadastro do Saturno numa base existente ---------- */
export function ImportSaturno({
  bases,
  tenant,
  setQuestion,
}: {
  bases: Base[];
  tenant: string;
  setQuestion: (p: Question) => void;
}) {
  const { orig, doSearch, v, setV, pad, res, ask, reasons } = useImportSaturno(
    bases,
    tenant,
    setQuestion,
  );
  return (
    <div className="panel-card">
      <h3>
        <i className="ti ti-users-plus" /> Importar do Saturno: empresas, horários e funcionários
      </h3>
      <p style={{ margin: "0 0 10px", color: "var(--text-muted-fg)", fontSize: 13 }}>
        Traz empresas (pelo CNPJ), departamentos, centros de custo, cargos, horários (pelo código) e
        funcionários com documentos para uma base existente. Quem já existe (mesmo crachá ou CPF) é
        pulado. Os funcionários recebem o <b>parâmetro padrão</b> escolhido; o horário é o importado
        ou, se não houver, o <b>horário padrão</b>. Use <b>Simular</b> antes: mostra o resultado sem
        gravar nada.
      </p>
      <div className="adm-form">
        <Field label="Servidor do SQL Server">
          <input
            value={v.servidor}
            placeholder="localhost (esta máquina)"
            onChange={(e) => setV({ ...v, servidor: e.target.value })}
          />
        </Field>
        <Field label="Banco do Saturno" style={{ flex: "2 1 220px" }}>
          <OriginSelect
            orig={orig}
            value={v.origem}
            onChange={(origin) => setV({ ...v, origem: origin })}
          />
        </Field>
        <button
          className="btn ghost"
          title="Buscar os bancos deste servidor"
          onClick={() => void doSearch(v.servidor.trim())}
        >
          <i className="ti ti-refresh" /> Buscar bancos
        </button>
      </div>
      <div className="adm-form">
        <Field label="Base de destino">
          <select value={v.base} onChange={(e) => setV({ ...v, base: e.target.value })}>
            {bases.map((b) => (
              <option key={b.id} value={b.id}>
                {b.label}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Parâmetro padrão" style={{ flex: "2 1 220px" }}>
          <select value={v.parametro} onChange={(e) => setV({ ...v, parametro: e.target.value })}>
            {!pad ? (
              <option value="">carregando…</option>
            ) : pad.erro ? (
              <option value="">Erro: {pad.erro}</option>
            ) : (
              pad.parametros.map((p) => (
                <option key={p.codigo} value={p.codigo}>
                  {p.codigo} – {p.descricao}
                </option>
              ))
            )}
          </select>
        </Field>
        <Field label="Horário padrão" style={{ flex: "2 1 220px" }}>
          <select value={v.horario} onChange={(e) => setV({ ...v, horario: e.target.value })}>
            {!pad ? (
              <option value="">carregando…</option>
            ) : pad.erro ? (
              <option value="">Erro: {pad.erro}</option>
            ) : (
              pad.horarios.map((h) => (
                <option key={h.codigo} value={h.codigo}>
                  {h.codigo} – {h.descricao}
                </option>
              ))
            )}
          </select>
        </Field>
      </div>
      <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
        <button className="btn ghost" disabled={!!res?.rodando} onClick={() => ask(true)}>
          <i className="ti ti-flask" /> Simular
        </button>
        <button className="btn primary" disabled={!!res?.rodando} onClick={() => ask(false)}>
          <i className="ti ti-database-import" /> Importar
        </button>
      </div>
      <div style={{ marginTop: 10 }}>
        {res?.rodando ? (
          <div className="adm-job rodando">
            <b>
              <i className="ti ti-loader-2" /> {res.rodando}… lendo o Saturno
            </b>
          </div>
        ) : null}
        {res?.erro ? (
          <div className="aviso">
            <i className="ti ti-alert-circle" />
            <span>{res.erro}</span>
          </div>
        ) : null}
        {res?.r ? <ImportResultPanel r={res.r} reasons={reasons} /> : null}
      </div>
    </div>
  );
}

/** resultado da simulação/importação, por passo */
function ImportResultPanel({ r, reasons }: { r: ImportResult; reasons: string[] }) {
  return (
    <div className="adm-job ok">
      <b>{r.simulated ? "🧪 Simulação (nada foi gravado)" : "✅ Importação concluída"}</b>
      <ol style={{ listStyle: "none", paddingLeft: 0 }}>
        {importRows(r).map(([name, text]) => (
          <li key={name}>
            <b>{name}:</b> {text}
          </li>
        ))}
      </ol>
      {reasons.length ? (
        <details>
          <summary>Funcionários pulados ({r.employees?.skipped ?? reasons.length})</summary>
          <ul>
            {reasons.map((m, i) => (
              <li key={i}>{m}</li>
            ))}
          </ul>
        </details>
      ) : null}
      {r.simulated ? (
        <div style={{ marginTop: 8, color: "var(--text-muted-fg)", fontSize: 12.5 }}>
          Conferiu? Clique em <b>Importar</b> para gravar.
        </div>
      ) : null}
    </div>
  );
}
