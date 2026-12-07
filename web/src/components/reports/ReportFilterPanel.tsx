import type { CSSProperties } from "react";
import { Field } from "../common/Field";
import { useReport } from "./useReport";
import {
  type ReportType,
  type Item,
  type Filters,
  OCCURRENCE_TYPES,
  EVENT_SHORTCUTS,
  periodOf,
} from "../../utils/reports/reportConfig";

/** filtros do relatório: empresa, departamento, cargo, colaboradores, período, opções e os botões Gerar / Imprimir / CSV */
export function ReportFilterPanel({
  type,
  data,
  report,
}: {
  type: ReportType;
  data: { filters: Filters; events: Item[] };
  report: ReturnType<typeof useReport>;
}) {
  const {
    v,
    setV,
    types,
    setTypes,
    events,
    setEvents,
    sel,
    setSel,
    search,
    setSearch,
    isOpen,
    setIsOpen,
    generating,
    output,
    box,
    filtered,
    filteredWithoutSearch,
    changeFilter,
    generate,
    printPage,
    download,
  } = report;
  const opt = (l: Item[]) =>
    l.map((x) => (
      <option key={x.id} value={String(x.id)}>
        {x.code} – {x.description}
      </option>
    ));
  const ck = (
    k: "includeDismissed" | "showZeros" | "subtotals" | "summaryOnly" | "payrollOnly",
    label: string,
    className?: string,
    style?: CSSProperties,
  ) => (
    <label className={className} style={style}>
      <input
        type="checkbox"
        checked={v[k]}
        onChange={(e) =>
          k === "includeDismissed"
            ? changeFilter(k, e.target.checked)
            : setV({ ...v, [k]: e.target.checked })
        }
      />{" "}
      {label}
    </label>
  );

  return (
    <div className="rel-filtros">
      <div className="linha">
        <Field label="Empresa">
          <select value={v.companyId} onChange={(e) => changeFilter("companyId", e.target.value)}>
            <option value="">Todas</option>
            {opt(data.filters.companies)}
          </select>
        </Field>
        <Field label="Departamento">
          <select
            value={v.departmentId}
            onChange={(e) => changeFilter("departmentId", e.target.value)}
          >
            <option value="">Todos</option>
            {opt(data.filters.departments)}
          </select>
        </Field>
        <Field label="Cargo">
          <select value={v.jobTitleId} onChange={(e) => changeFilter("jobTitleId", e.target.value)}>
            <option value="">Todos</option>
            {opt(data.filters.jobTitles)}
          </select>
        </Field>
        <div
          className={"f rel-pessoas" + (isOpen ? " aberta" : "")}
          style={{ flex: "2 1 260px" }}
          ref={box}
        >
          <label>Colaboradores</label>
          <button
            type="button"
            className="btn ghost"
            style={{ width: "100%", justifyContent: "space-between", height: 40 }}
            aria-expanded={isOpen}
            onClick={() => setIsOpen(!isOpen)}
          >
            <span>
              {sel.size
                ? `${sel.size} colaborador(es) selecionado(s)`
                : `Todos os filtrados (${filteredWithoutSearch.length})`}
            </span>
            <i className="ti ti-chevron-down" />
          </button>
          {isOpen ? (
            <div className="caixa">
              <input
                type="search"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Buscar nome ou crachá…"
                autoFocus
              />
              <label>
                <input
                  type="checkbox"
                  checked={filtered.length > 0 && filtered.every((p) => sel.has(p.id))}
                  onChange={(e) =>
                    setSel((s) => {
                      const n = new Set(s);
                      for (const p of filtered) {
                        if (e.target.checked) n.add(p.id);
                        else n.delete(p.id);
                      }
                      return n;
                    })
                  }
                />{" "}
                <b>Marcar/desmarcar todos os filtrados</b>
              </label>
              {filtered.slice(0, 400).map((p) => (
                <label key={p.id}>
                  <input
                    type="checkbox"
                    checked={sel.has(p.id)}
                    onChange={(e) =>
                      setSel((s) => {
                        const n = new Set(s);
                        if (e.target.checked) n.add(p.id);
                        else n.delete(p.id);
                        return n;
                      })
                    }
                  />{" "}
                  {p.name}{" "}
                  <small style={{ color: "var(--text-muted)" }}>
                    {p.badge}
                    {p.dismissed ? " · desligado" : ""}
                  </small>
                </label>
              ))}
              {!filtered.length ? (
                <div style={{ padding: 8, color: "var(--text-muted)" }}>Nenhum colaborador.</div>
              ) : null}
            </div>
          ) : null}
        </div>
      </div>
      <div className="linha" style={{ marginTop: 10 }}>
        {type === "closure" ? (
          <Field label="Mês de referência" className="curto">
            <input
              type="date"
              value={v.referenceDate}
              onChange={(e) => setV({ ...v, referenceDate: e.target.value })}
            />
          </Field>
        ) : (
          <>
            <Field label="De" className="curto">
              <input
                type="date"
                value={v.start}
                onChange={(e) => setV({ ...v, start: e.target.value })}
              />
            </Field>
            <Field label="Até" className="curto">
              <input
                type="date"
                value={v.end}
                onChange={(e) => setV({ ...v, end: e.target.value })}
              />
            </Field>
          </>
        )}
        <button
          className="btn ghost"
          title="Usa o período de apuração da empresa selecionada"
          onClick={() => {
            const p = periodOf(data.filters, v.companyId);
            setV({ ...v, start: p.start, end: p.end, referenceDate: p.start });
          }}
        >
          <i className="ti ti-calendar-event" /> Período da empresa
        </button>
        {ck("includeDismissed", "Incluir desligados", "ck", { alignSelf: "center" })}
        <div className="acoes">
          <button className="btn primary" onClick={generate} disabled={generating}>
            <i className="ti ti-player-play" /> {generating ? "Gerando…" : "Gerar"}
          </button>
          <button className="btn ghost" onClick={printPage} disabled={!output}>
            <i className="ti ti-printer" /> Imprimir / PDF
          </button>
          <button className="btn ghost" onClick={download} disabled={!output?.csv}>
            <i className="ti ti-file-spreadsheet" /> Excel (CSV)
          </button>
        </div>
      </div>
      {type === "occurrences" ? (
        <div className="rel-opcoes">
          {OCCURRENCE_TYPES.map(([k, l]) => (
            <label key={k}>
              <input
                type="checkbox"
                checked={!!types[k]}
                onChange={(e) => setTypes({ ...types, [k]: e.target.checked })}
              />{" "}
              {l}
            </label>
          ))}
          <label>
            Atraso a partir de{" "}
            <input
              type="number"
              min={0}
              value={v.minimumLateness}
              style={{ width: 60 }}
              onChange={(e) => setV({ ...v, minimumLateness: e.target.value })}
            />{" "}
            min
          </label>
          <label>
            Hora extra a partir de{" "}
            <input
              type="number"
              min={0}
              value={v.minimumOvertime}
              style={{ width: 60 }}
              onChange={(e) => setV({ ...v, minimumOvertime: e.target.value })}
            />{" "}
            min
          </label>
        </div>
      ) : null}
      {type === "totals" ? (
        <>
          <div className="rel-opcoes" style={{ alignItems: "center" }}>
            <b>Eventos:</b>
            {EVENT_SHORTCUTS.map(([t, re]) => (
              <button
                key={t}
                type="button"
                className="btn ghost"
                onClick={() =>
                  setEvents((s) =>
                    re
                      ? new Set([
                          ...s,
                          ...data.events.filter((e) => re.test(e.description)).map((e) => e.id),
                        ])
                      : new Set(),
                  )
                }
              >
                {t}
              </button>
            ))}
            {ck("showZeros", "Mostrar colaboradores zerados")}
            {ck("subtotals", "Subtotais por departamento")}
          </div>
          <div className="tot-eventos">
            {data.events.map((e) => (
              <label key={e.id}>
                <input
                  type="checkbox"
                  checked={events.has(e.id)}
                  onChange={(x) =>
                    setEvents((s) => {
                      const n = new Set(s);
                      if (x.target.checked) n.add(e.id);
                      else n.delete(e.id);
                      return n;
                    })
                  }
                />{" "}
                {e.code} – {e.description}
              </label>
            ))}
          </div>
        </>
      ) : null}
      {type === "closure" ? (
        <div className="rel-opcoes">
          {ck("summaryOnly", "Somente eventos que geram resumo")}
          {ck("payrollOnly", "Somente eventos que vão para a folha")}
        </div>
      ) : null}
    </div>
  );
}
