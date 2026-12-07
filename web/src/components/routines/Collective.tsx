/*
 * Tratamento coletivo: inconsistências de vários colaboradores e ações em lote (sugestão de inclusão, abono, troca de
 * atividade, lançamento). As ações chamam os mesmos endpoints do tratamento individual, colaborador por colaborador.
 * Visual igual ao painel atual (src/js/coletivo.js): rel-filtros / rel-opcoes / col-resumo / col-barra / col-tab.
 */
import { useNavigate } from "react-router";
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { formatDateBr } from "../../utils/format";
import { progress } from "../../utils/closure/rules";
import { TimesheetModal } from "../timesheet/Dialogs";
import type { Filters } from "../../utils/routines/collective";
import { TYPES, color } from "./collectiveTypes";
import { useCollective } from "./useCollective";
import { CollectiveTable } from "./CollectiveTable";
import { ActionDialog } from "./CollectiveActionDialog";

export function Collective() {
  const navigate = useNavigate();
  const {
    F,
    error,
    f,
    setFl,
    types,
    setTypes,
    items,
    searched,
    sel,
    setSel,
    typeFilter,
    setTypeFilter,
    searching,
    action,
    setAction,
    progressInfo,
    errors,
    setErrors,
    period,
    doSearch,
    l,
    counter,
    vis,
    chosenItems,
    company,
    closed,
    inBatch,
    openAction,
    toggle,
  } = useCollective();
  const sl = (
    k: "companyId" | "departmentId" | "roleId",
    caption: string,
    list: Filters["departments"],
    t: string,
  ) => (
    <Field label={caption}>
      <select
        value={f[k]}
        onChange={(e) => {
          const n = { ...f, [k]: e.target.value };
          setFl(k === "companyId" && F ? { ...n, ...period(F, e.target.value) } : n);
        }}
      >
        <option value="">{t}</option>
        {list.map((x) => (
          <option key={x.id} value={String(x.id)}>
            {x.code} – {x.description}
          </option>
        ))}
      </select>
    </Field>
  );
  return (
    <>
      <PageHeader
        title="Tratamento coletivo"
        text="Encontre as inconsistências de vários colaboradores e trate em lote: sugestão de inclusão, abono, troca de atividade ou lançamento"
      />
      <Notice text={error} />
      {F ? (
        <div className="rel-filtros">
          <div className="linha">
            {sl("companyId", "Empresa", F.companies, "Todas")}
            {sl("departmentId", "Departamento", F.departments, "Todos")}
            {sl("roleId", "Cargo", F.jobTitles, "Todos")}
            <Field label="De" className="curto">
              <input
                type="date"
                value={f.start}
                onChange={(e) => setFl({ ...f, start: e.target.value })}
              />
            </Field>
            <Field label="Até" className="curto">
              <input
                type="date"
                value={f.end}
                onChange={(e) => setFl({ ...f, end: e.target.value })}
              />
            </Field>
            <button
              className="btn ghost"
              onClick={() => F && setFl({ ...f, ...period(F, f.companyId) })}
            >
              <i className="ti ti-calendar-event" /> Período da empresa
            </button>
            <div className="acoes">
              <button className="btn primary" disabled={searching} onClick={() => void doSearch()}>
                <i className="ti ti-search" /> Buscar inconsistências
              </button>
            </div>
          </div>
          <div className="rel-opcoes">
            {Object.entries(TYPES).map(([k, [name]]) => (
              <label key={k}>
                <input
                  type="checkbox"
                  checked={!!types[k]}
                  onChange={(e) => setTypes({ ...types, [k]: e.target.checked })}
                />{" "}
                {name}
              </label>
            ))}
            <label>
              Atraso/saída a partir de{" "}
              <input
                type="number"
                min={0}
                style={{ width: 60 }}
                value={f.minimumLateMinutes}
                onChange={(e) => setFl({ ...f, minimumLateMinutes: e.target.value })}
              />{" "}
              min
            </label>
          </div>
        </div>
      ) : !error ? (
        <div className="rel-saida">
          <div className="vazio">
            <i className="ti ti-loader-2" /> Carregando…
          </div>
        </div>
      ) : null}
      {searching && !progressInfo ? (
        <div className="rel-saida">
          <div className="vazio">
            <i className="ti ti-loader-2" /> Procurando…
          </div>
        </div>
      ) : items ? (
        <div>
          {closed && company ? (
            <div className="aviso">
              <i className="ti ti-lock" />
              <span>
                Parte do período escolhido já foi fechada (período aberto da empresa:{" "}
                {formatDateBr(company.start)} a {formatDateBr(company.end)}). Alterações ali exigem
                reabrir o período em <b>Rotinas › Fechamento de período</b> e fechar de novo.
              </span>
            </div>
          ) : null}
          <div className="col-resumo">
            <button
              className={"chip" + (!typeFilter ? " on" : "")}
              onClick={() => setTypeFilter("")}
            >
              Todas <b>{l.length}</b>
            </button>
            {Object.entries(TYPES)
              .filter(([k]) => counter[k])
              .map(([k, [name, ic, c]]) => (
                <button
                  key={k}
                  className={"chip" + (typeFilter === k ? " on" : "")}
                  style={color(c)}
                  onClick={() => setTypeFilter(k)}
                >
                  <i className={"ti " + ic} /> {name} <b>{counter[k]}</b>
                </button>
              ))}
            <span className="col-info">
              {new Set(l.map((i) => i.employeeId)).size} colaborador(es)
            </span>
          </div>
          <div className="col-barra">
            <span data-nsel>{sel.size} selecionada(s)</span>
            <button
              className="btn ghost"
              disabled={!!progressInfo}
              title="Completa as batidas que faltam com o horário previsto (só F.M.)"
              onClick={() => openAction("sugestao")}
            >
              <i className="ti ti-wand" /> Sugestão de inclusão
            </button>
            <button
              className="btn ghost"
              disabled={!!progressInfo}
              title="Abona faltas/atrasos/saídas selecionados"
              onClick={() => openAction("abono")}
            >
              <i className="ti ti-circle-check" /> Abonar
            </button>
            <button
              className="btn ghost"
              disabled={!!progressInfo}
              onClick={() => openAction("atividade")}
            >
              <i className="ti ti-calendar-cog" /> Trocar atividade do dia
            </button>
            <button
              className="btn ghost"
              disabled={!!progressInfo}
              onClick={() => openAction("lancamento")}
            >
              <i className="ti ti-plus" /> Lançar evento
            </button>
            {progressInfo ? (
              <div className="col-prog">
                <div className="barra">
                  <i style={{ width: progress(progressInfo.done, progressInfo.total) + "%" }} />
                </div>
                <small>
                  {progressInfo.title}: {progressInfo.done + 1}/{progressInfo.total} ·{" "}
                  {progressInfo.name}
                </small>
              </div>
            ) : null}
          </div>
          <CollectiveTable
            vis={vis}
            sel={sel}
            setSel={setSel}
            toggle={toggle}
            onOpen={(i) =>
              navigate("/timesheet", {
                state: { pk: i.employeeId, start: searched?.start, end: searched?.end },
              })
            }
          />
        </div>
      ) : F ? (
        <div className="rel-saida">
          <div className="vazio">
            Escolha os filtros e clique em <b>Buscar inconsistências</b>.
          </div>
        </div>
      ) : null}
      {action ? (
        <ActionDialog
          action={action}
          chosenItems={chosenItems}
          onClose={() => setAction(null)}
          onExecute={(title, groups, fn) => {
            setAction(null);
            void inBatch(title, groups, fn);
          }}
        />
      ) : null}
      {errors ? (
        <TimesheetModal
          title={errors.title}
          onClose={() => setErrors(null)}
          buttons={
            <>
              <button className="btn ghost" onClick={() => setErrors(null)}>
                Cancelar
              </button>
              <button className="btn primary" onClick={() => setErrors(null)}>
                Ok
              </button>
            </>
          }
        >
          <div style={{ maxHeight: 260, overflow: "auto", fontSize: 13 }}>
            {errors.l.map((x, k) => (
              <div key={k}>{x}</div>
            ))}
          </div>
        </TimesheetModal>
      ) : null}
    </>
  );
}
