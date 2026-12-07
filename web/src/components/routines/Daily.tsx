/* Rotinas › Ponto diário (um dia, todos os colaboradores) e Programação de abonos (como no legado) */
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { formatDateBr } from "../../utils/format";
import { QuestionDialog } from "../timesheet/Dialogs";
import { todayIso, companyName } from "../../utils/routines/format";
import { daySum } from "../../utils/routines/daily";
import { useDaily } from "./useDaily";
import { DailyRow } from "./DailyRow";
import { IncludeBatch, Excuse, RolloverModal, ErrorsModal } from "./DailyDialogs";

/* ================= PONTO DIÁRIO ================= */
export function Daily() {
  const {
    companies,
    error,
    effectiveCompany,
    setCompany,
    day,
    setDay,
    filter,
    setFilter,
    search,
    setSearch,
    data,
    listError,
    sel,
    setSel,
    toggle,
    inclusion,
    setInclusion,
    question,
    setQuestion,
    dialog,
    setDialog,
    rollover,
    setRollover,
    errors,
    setErrors,
    reload,
    items,
    vis,
    without,
    pendingItem,
    d0,
    everyone,
    include,
    storeInclusion,
    clockPunchAction,
    recalculateDay,
    excuse,
  } = useDaily();
  return (
    <>
      <PageHeader title="Ponto diário" text="Trata um dia de todos os colaboradores na mesma tela">
        <button className="btn ghost" onClick={reload}>
          <i className="ti ti-refresh" /> Atualizar
        </button>
      </PageHeader>
      <Notice text={error} />
      <div className="panel-card">
        <div className="pd-barra">
          <Field label="Empresa">
            <select
              value={String(effectiveCompany)}
              onChange={(e) => setCompany(Number(e.target.value))}
            >
              {(companies ?? []).map((x) => (
                <option key={x.id} value={String(x.id)}>
                  {companyName(x)}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Dia" className="pd-dia">
            <div className="pd-nav">
              <button
                className="btn ghost mini"
                title="Dia anterior"
                onClick={() => setDay(daySum(day, -1))}
              >
                <i className="ti ti-chevron-left" />
              </button>
              <input
                type="date"
                value={day}
                onChange={(e) => e.target.value && setDay(e.target.value)}
              />
              <button
                className="btn ghost mini"
                title="Próximo dia"
                onClick={() => setDay(daySum(day, 1))}
              >
                <i className="ti ti-chevron-right" />
              </button>
              <button className="btn ghost mini" onClick={() => setDay(todayIso())}>
                Hoje
              </button>
            </div>
          </Field>
          <Field label="Mostrar">
            <select value={filter} onChange={(e) => setFilter(e.target.value)}>
              <option value="todos">Todos</option>
              <option value="pend">Com pendência (falta / ímpar / F.M.)</option>
              <option value="sem">Sem batida</option>
              <option value="com">Com batida</option>
            </select>
          </Field>
          <Field label="Buscar">
            <input
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Nome, crachá ou departamento"
            />
          </Field>
        </div>
        <div className="pd-lote">
          <label className="ck">
            <input
              type="checkbox"
              checked={everyone}
              onChange={(e) => setSel(e.target.checked ? new Set(vis.map((x) => x.id)) : new Set())}
            />{" "}
            Selecionar todos
          </label>
          <span data-nsel="">{sel.size} selecionado(s)</span>
          <button
            className="btn ghost"
            disabled={!sel.size}
            onClick={() => setDialog({ t: "include", pks: [...sel] })}
          >
            <i className="ti ti-clock-plus" /> Incluir batidas
          </button>
          <button
            className="btn ghost"
            disabled={!sel.size}
            onClick={() => setDialog({ t: "excuse", pks: [...sel] })}
          >
            <i className="ti ti-file-certificate" /> Abonar
          </button>
          <button
            className="btn ghost"
            disabled={!sel.size}
            onClick={() => recalculateDay([...sel])}
          >
            <i className="ti ti-refresh" /> Recalcular
          </button>
        </div>
        {listError ? <div className="aviso">{listError}</div> : null}
        {data ? (
          <>
            <div className="pd-resumo">
              <b>
                {d0 ? d0.weekday + ", " : ""}
                {formatDateBr(day)}
              </b>{" "}
              · {items.length} colaborador(es) · {without} sem batida · {pendingItem} com pendência
              {data.future ? (
                <>
                  {" "}
                  · <span className="tag laranja">dia futuro: só batidas, sem cálculo</span>
                </>
              ) : null}
            </div>
            {vis.length ? (
              <div className="pd-tab">
                <table>
                  <thead>
                    <tr>
                      <th />
                      <th>Colaborador</th>
                      <th>Jornada</th>
                      <th>Batidas</th>
                      <th>Eventos</th>
                      <th>Situação</th>
                      <th />
                    </tr>
                  </thead>
                  <tbody>
                    {vis.map((x) => (
                      <DailyRow
                        key={x.id}
                        x={x}
                        checked={sel.has(x.id)}
                        onToggle={(checked) => toggle(x.id, checked)}
                        inclusion={inclusion[x.id]}
                        onInclusion={(v) => setInclusion({ ...inclusion, [x.id]: v })}
                        onInclude={() => include([x.id], inclusion[x.id] ?? "")}
                        onPunch={(m) => clockPunchAction(x.id, m)}
                        onExcuse={() => setDialog({ t: "excuse", pks: [x.id] })}
                        onRecalculate={() => recalculateDay([x.id])}
                      />
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <div className="empty-state">Ninguém neste filtro.</div>
            )}
          </>
        ) : !listError ? (
          <div className="empty-state">
            {effectiveCompany || !companies ? "Carregando o dia de todos…" : "Nenhuma empresa."}
          </div>
        ) : null}
      </div>
      {dialog?.t === "include" ? (
        <IncludeBatch
          n={dialog.pks.length}
          onClose={() => setDialog(null)}
          onOk={(t) => {
            const pks = dialog.pks;
            setDialog(null);
            include(pks, t);
          }}
        />
      ) : null}
      {dialog?.t === "excuse" ? (
        <Excuse
          title={`Abonar ${dialog.pks.length > 1 ? dialog.pks.length + " colaboradores" : (items.find((x) => x.id === dialog.pks[0])?.name ?? "")} em ${formatDateBr(day)}`}
          onClose={() => setDialog(null)}
          onOk={(r) => {
            const pks = dialog.pks;
            setDialog(null);
            excuse(pks, r);
          }}
        />
      ) : null}
      <RolloverModal
        isOpen={!!rollover}
        day={day}
        onClose={() => setRollover(null)}
        onChoose={(sameDay) => {
          const v = rollover;
          setRollover(null);
          if (v) void storeInclusion(v.pks, v.hours, sameDay);
        }}
      />
      <ErrorsModal errors={errors} onClose={() => setErrors([])} />
      <QuestionDialog p={question} onClose={() => setQuestion(null)} />
    </>
  );
}
