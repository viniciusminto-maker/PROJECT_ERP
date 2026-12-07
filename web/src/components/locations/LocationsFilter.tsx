import { Field } from "../common/Field";
import type { Filter, LocationFilters, Option } from "../../utils/locations/format";

/** filtros da tela (colaborador, empresa, departamento, período, só fora da cerca) e exportação */
export function LocationsFilter({
  f,
  setF,
  opt,
  query,
  exporting,
  exportData,
}: {
  f: Filter;
  setF: (f: Filter) => void;
  opt: LocationFilters;
  query: (n: Filter) => void;
  exporting: boolean;
  exportData: () => Promise<void>;
}) {
  const options = (l: Option[]) =>
    l.map((x) => (
      <option key={x.id} value={x.id}>
        {x.name}
      </option>
    ));
  return (
    <form
      className="doc-card"
      onSubmit={(e) => {
        e.preventDefault();
        query(f);
      }}
    >
      <div className="fgrid loc-f">
        <Field label="Colaborador">
          <input
            value={f.q}
            placeholder="Nome, crachá ou folha"
            onChange={(e) => setF({ ...f, q: e.target.value })}
          />
        </Field>
        <Field label="Empresa">
          <select value={f.companyId} onChange={(e) => setF({ ...f, companyId: e.target.value })}>
            <option value="">Todas</option>
            {options(opt.companies)}
          </select>
        </Field>
        <Field label="Departamento">
          <select
            value={f.departmentId}
            onChange={(e) => setF({ ...f, departmentId: e.target.value })}
          >
            <option value="">Todos</option>
            {options(opt.departments)}
          </select>
        </Field>
        <Field label="De">
          <input
            type="date"
            value={f.from}
            onChange={(e) => setF({ ...f, from: e.target.value })}
          />
        </Field>
        <Field label="Até">
          <input
            type="date"
            value={f.until}
            onChange={(e) => setF({ ...f, until: e.target.value })}
          />
        </Field>
        <div className="f loc-bt">
          <label className="ck loc-fora">
            <input
              type="checkbox"
              checked={f.outside}
              onChange={(e) => query({ ...f, outside: e.target.checked })}
            />{" "}
            Só fora da cerca
          </label>
        </div>
        <div className="f loc-bt">
          <button className="btn primary" type="submit">
            <i className="ti ti-search" /> Pesquisar
          </button>
          <button
            className="btn ghost"
            type="button"
            disabled={exporting}
            title="Planilha com os pontos fora da cerca virtual do filtro"
            onClick={() => void exportData()}
          >
            <i className="ti ti-file-spreadsheet" /> Exportar inconsistências
          </button>
        </div>
      </div>
    </form>
  );
}
