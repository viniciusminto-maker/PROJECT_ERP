/* Manutenção geral › Nova manutenção: 1) colaboradores (filtros ou lote salvo), 2) o que alterar */
import { Field } from "../common/Field";
import { Modal } from "../common/Modal";
import { QuestionDialog } from "../timesheet/Dialogs";
import {
  valueText,
  type MaintenanceItem as Item,
  type MaintenanceOption as Option,
  type SupportData,
} from "../../utils/routines/maintenance";
import {
  useMaintenanceNew,
  type ApplyResult as ApplyResultData,
  type PersonM,
} from "./useMaintenanceNew";
import { optionsOf } from "./maintenanceOptions";
import { ValueField } from "./MaintenanceValueField";

// grupos da lista "O que alterar" (os códigos são os do Saturno)
const GROUPS: Array<[string, number[]]> = [
  ["Cadastro", [0, 11, 1, 2, 3, 4, 5, 8]],
  ["Jornada", [9, 10, 20, 21, 22]],
  ["Tolerâncias e cálculo", [6, 7, 12, 15, 16, 17, 18, 19]],
  ["Salário", [13, 14]],
  ["Situação", [27, 26]],
  ["Aparelhos", [25]],
];

export function MaintenanceNew({ supportData }: { supportData: SupportData }) {
  const {
    toast,
    filter,
    setFilter,
    q,
    setQ,
    persons,
    checkedItems,
    setCheckedItems,
    batches,
    op,
    v,
    setV,
    res,
    confirmOpen,
    setConfirmOpen,
    batchName,
    setBatchName,
    question,
    setQuestion,
    option,
    l,
    inList,
    ok,
    chooseOption,
    apply,
    batch,
    askDeleteBatch,
    saveBatch,
  } = useMaintenanceNew(supportData);
  const sel = (k: string, caption: string, items: Item[], empty?: string) => (
    <Field label={caption}>
      <select
        value={filter[k] ?? ""}
        onChange={(e) => setFilter({ ...filter, [k]: e.target.value })}
      >
        {empty ? <option value="">{empty}</option> : null}
        {optionsOf(items)}
      </select>
    </Field>
  );
  return (
    <div className="mg-grid">
      <div className="panel-card">
        <h3 className="mg-h">
          <span>1</span> Colaboradores
        </h3>
        <div className="fgrid mg-filtros">
          {sel("companyId", "Empresa", supportData.lookups.companies ?? [], "Todas")}
          {sel("departmentId", "Departamento", supportData.lookups.departments ?? [], "Todos")}
          {sel("jobTitleId", "Cargo", supportData.lookups.jobTitles ?? [], "Todos")}
          {sel("costCenterId", "Centro de custo", supportData.lookups.costCenters ?? [], "Todos")}
          {sel("scheduleId", "Horário", supportData.lookups.schedules ?? [], "Todos")}
          {sel("rosterId", "Escala", supportData.rosters, "Todas")}
          {sel("parameterId", "Parâmetro", supportData.lookups.parameters ?? [], "Todos")}
          <Field label="Situação">
            <select
              value={filter.status ?? ""}
              onChange={(e) => setFilter({ ...filter, status: e.target.value })}
            >
              <option value="">Ativos</option>
              <option value="dismissed">Desligados</option>
              <option value="all">Todos</option>
            </select>
          </Field>
          <Field label="Lote salvo">
            <select
              value={filter.batchId ?? ""}
              onChange={(e) => setFilter({ ...filter, batchId: e.target.value })}
            >
              <option value="">—</option>
              {batches.map((x) => (
                <option key={x.id} value={String(x.id)}>
                  {x.name} ({x.personCount})
                </option>
              ))}
            </select>
          </Field>
          <Field label="Nome, crachá ou Folha">
            <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Buscar…" />
          </Field>
        </div>
        <div className="mg-barra">
          <label className="ck">
            <input
              type="checkbox"
              checked={l.length > 0 && inList === l.length}
              onChange={(e) => {
                const s = new Set(checkedItems);
                for (const p of l) {
                  if (e.target.checked) s.add(p.personId);
                  else s.delete(p.personId);
                }
                setCheckedItems(s);
              }}
            />{" "}
            Marcar todos da lista
          </label>
          <span className="muted" style={{ color: "var(--text-muted-fg)", fontSize: 12.5 }}>
            {checkedItems.size} marcado(s)
            {checkedItems.size !== inList
              ? ` (${checkedItems.size - inList} fora desta lista)`
              : ""}{" "}
            · {l.length} na lista
          </span>
          <span className="mg-esp" />
          <button
            className="btn ghost sm"
            title="Salva os marcados como um lote para usar de novo"
            onClick={() =>
              checkedItems.size
                ? setBatchName(batch?.name ?? "")
                : toast("Marque os colaboradores do lote.", "erro")
            }
          >
            <i className="ti ti-device-floppy" /> Salvar lote
          </button>
          <button
            className="btn ghost sm"
            disabled={!batch}
            title="Exclui o lote escolhido (os colaboradores não mudam)"
            onClick={askDeleteBatch}
          >
            <i className="ti ti-trash" /> Excluir lote
          </button>
        </div>
        <PersonsList persons={persons} checkedItems={checkedItems} onChecked={setCheckedItems} />
      </div>
      <div className="panel-card mg-lado">
        <h3 className="mg-h">
          <span>2</span> O que alterar
        </h3>
        <Field label="Campo">
          <select value={op} onChange={(e) => chooseOption(e.target.value)}>
            <option value="">— escolha —</option>
            {GROUPS.map(([g, codes]) => (
              <optgroup key={g} label={g}>
                {codes
                  .map((k) => supportData.options.find((o) => o.code === k))
                  .filter((o): o is Option => !!o)
                  .map((o) => (
                    <option key={o.code} value={String(o.code)}>
                      {o.name}
                    </option>
                  ))}
              </optgroup>
            ))}
          </select>
        </Field>
        <div>
          {option ? (
            <ValueField option={option} supportData={supportData} v={v} setV={setV} />
          ) : null}
        </div>
        <button
          className="btn primary"
          disabled={!ok}
          style={{ width: "100%", marginTop: 6 }}
          onClick={() => setConfirmOpen(true)}
        >
          <i className="ti ti-player-play" />{" "}
          <span>
            {checkedItems.size ? `Aplicar em ${checkedItems.size} colaborador(es)` : "Aplicar"}
          </span>
        </button>
        {res ? <ApplyResult res={res} /> : null}
      </div>
      <Modal
        title="Confirmar manutenção geral"
        isOpen={confirmOpen}
        onClose={() => setConfirmOpen(false)}
        width={640}
        footer={
          <>
            <button className="btn ghost" onClick={() => setConfirmOpen(false)}>
              Cancelar
            </button>
            <button
              className={"btn " + (option?.code === 26 ? "perigo" : "primary")}
              onClick={apply}
            >
              Aplicar
            </button>
          </>
        }
      >
        <div style={{ fontSize: 13.5, lineHeight: 1.5 }}>
          <b>{valueText(option, v, supportData)}</b>
          <br />
          em <b>{checkedItems.size} colaborador(es)</b>.<br />
          <small style={{ color: "var(--text-muted-fg)" }}>
            O valor anterior de cada um fica guardado; dá para desfazer no Histórico.
          </small>
        </div>
      </Modal>
      <Modal
        title="Salvar lote"
        isOpen={batchName !== null}
        onClose={() => setBatchName(null)}
        width={640}
        footer={
          <>
            <button className="btn ghost" onClick={() => setBatchName(null)}>
              Cancelar
            </button>
            <button className="btn primary" onClick={saveBatch}>
              Salvar
            </button>
          </>
        }
      >
        <div style={{ fontSize: 13.5, lineHeight: 1.5 }}>
          Os {checkedItems.size} colaborador(es) marcados viram um lote. Com o mesmo nome de um lote
          que já existe, a lista dele é substituída.
          <Field label="Nome do lote" style={{ marginTop: 8 }}>
            <input
              maxLength={30}
              value={batchName ?? ""}
              autoFocus
              onChange={(e) => setBatchName(e.target.value)}
            />
          </Field>
        </div>
      </Modal>
      <QuestionDialog p={question} onClose={() => setQuestion(null)} />
    </div>
  );
}

/** lista de colaboradores com a marcação de cada um */
function PersonsList({
  persons,
  checkedItems,
  onChecked,
}: {
  persons: PersonM[] | null;
  checkedItems: Set<number>;
  onChecked: (s: Set<number>) => void;
}) {
  const l = persons ?? [];
  return (
    <div className="mg-lista">
      {persons === null ? (
        <div className="empty-state">Carregando…</div>
      ) : l.length ? (
        <table className="data-table mg-tab">
          <thead>
            <tr>
              <th />
              <th>Colaborador</th>
              <th>Folha</th>
              <th>Empresa</th>
              <th>Departamento</th>
              <th>Horário / escala</th>
            </tr>
          </thead>
          <tbody>
            {l.map((p) => (
              <tr key={p.personId} className={p.dismissed ? "mg-desl" : ""}>
                <td>
                  <input
                    type="checkbox"
                    checked={checkedItems.has(p.personId)}
                    onChange={(e) => {
                      const s = new Set(checkedItems);
                      if (e.target.checked) s.add(p.personId);
                      else s.delete(p.personId);
                      onChecked(s);
                    }}
                  />
                </td>
                <td>
                  <b>{p.name}</b>
                  {p.dismissed ? (
                    <>
                      {" "}
                      <small className="tag">desligado</small>
                    </>
                  ) : null}
                </td>
                <td>{p.payrollCode}</td>
                <td>{p.company}</td>
                <td>{p.department}</td>
                <td>{p.workday}</td>
              </tr>
            ))}
          </tbody>
        </table>
      ) : (
        <div className="empty-state">Nenhum colaborador com esses filtros.</div>
      )}
    </div>
  );
}

/** resultado da última manutenção: mensagem, quem ficou de fora e avisos */
function ApplyResult({ res }: { res: ApplyResultData }) {
  return (
    <div style={{ marginTop: 12 }}>
      <div className="aviso info">
        <i className="ti ti-circle-check" />
        <span>{res.message}</span>
      </div>
      {res.ignored.length ? (
        <details className="fp-erros" open>
          <summary>{res.ignored.length} ficaram de fora</summary>
          {res.ignored.map((x, i) => (
            <div key={i}>
              <b>{x.name}</b>: {x.reason}
            </div>
          ))}
        </details>
      ) : null}
      {(res.warnings ?? []).map((a, i) => (
        <div key={i} className="aviso warn" style={{ marginTop: 6 }}>
          <i className="ti ti-alert-triangle" />
          <span>{a}</span>
        </div>
      ))}
    </div>
  );
}
