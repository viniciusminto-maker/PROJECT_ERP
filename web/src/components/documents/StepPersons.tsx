/* ---------- passo 3: colaboradores ---------- */
import { useEffect, useMemo, useState } from "react";
import { Notice } from "../common/Notice";
import { Field } from "../common/Field";
import { errorText } from "../../utils/format";
import { unaccent } from "../../utils/format";
import type { PersonDoc } from "../../model/documents";
import { documentPersons } from "../../service/documents";

export function StepPersons({
  sel,
  setSel,
}: {
  sel: Set<number>;
  setSel: (s: Set<number>) => void;
}) {
  const [list, setList] = useState<PersonDoc[] | null>(null);
  const [error, setError] = useState("");
  const [f, setF] = useState({ q: "", emp: "", dep: "", cargo: "" });
  useEffect(() => {
    documentPersons<PersonDoc[]>()
      .then((r) => setList(Array.isArray(r) ? r : []))
      .catch((e: unknown) => setError(errorText(e)));
  }, []);
  const L = useMemo(() => list ?? [], [list]);
  const options = (k: "company" | "department" | "jobTitle") =>
    [...new Set(L.map((x) => x[k]).filter((v): v is string => !!v))].sort();
  const filteredItems = L.filter(
    (x) =>
      (!f.emp || x.company === f.emp) &&
      (!f.dep || x.department === f.dep) &&
      (!f.cargo || x.jobTitle === f.cargo) &&
      (!f.q ||
        unaccent(x.name + " " + (x.badge ?? ""))
          .toLowerCase()
          .includes(unaccent(f.q).toLowerCase())),
  );
  const chosenItems = L.filter((x) => sel.has(x.personId));
  const modify = (pks: number[], toggle: boolean) => {
    const n = new Set(sel);
    for (const pk of pks) {
      if (toggle) n.add(pk);
      else n.delete(pk);
    }
    setSel(n);
  };
  if (error) return <Notice text={error} />;
  if (!list) return <div className="empty-state">Carregando colaboradores…</div>;
  const sl = (
    k: "emp" | "dep" | "cargo",
    field: "company" | "department" | "jobTitle",
    t: string,
  ) => (
    <select value={f[k]} onChange={(e) => setF({ ...f, [k]: e.target.value })}>
      <option value="">{t}</option>
      {options(field).map((v) => (
        <option key={v}>{v}</option>
      ))}
    </select>
  );
  return (
    <div className="doc-sel">
      <div>
        <div className="fgrid doc-filtros">
          <Field label="Buscar">
            <input
              value={f.q}
              onChange={(e) => setF({ ...f, q: e.target.value })}
              placeholder="Nome ou crachá"
            />
          </Field>
          <Field label="Empresa">{sl("emp", "company", "Todas")}</Field>
          <Field label="Departamento">{sl("dep", "department", "Todos")}</Field>
          <Field label="Cargo">{sl("cargo", "jobTitle", "Todos")}</Field>
        </div>
        <div className="doc-sel-acoes">
          <button
            className="btn ghost sm"
            onClick={() =>
              modify(
                filteredItems.map((x) => x.personId),
                true,
              )
            }
          >
            <i className="ti ti-checks" /> Marcar os filtrados
          </button>
          <button
            className="btn ghost sm"
            onClick={() =>
              modify(
                filteredItems.map((x) => x.personId),
                false,
              )
            }
          >
            Desmarcar os filtrados
          </button>
          <small>{filteredItems.length} na busca</small>
        </div>
        <div className="doc-sel-lista">
          {filteredItems.slice(0, 400).map((x) => (
            <label key={x.personId} className={"doc-pes" + (sel.has(x.personId) ? " sel" : "")}>
              <input
                type="checkbox"
                checked={sel.has(x.personId)}
                onChange={(e) => modify([x.personId], e.target.checked)}
              />
              <span>
                <b>{x.name}</b>
                <small>
                  crachá {x.badge} · {x.company}
                  {x.department ? " · " + x.department : ""}
                </small>
              </span>
              {x.hasFace ? null : (
                <em title="Sem rosto cadastrado: não consegue assinar até o RH cadastrar">
                  sem rosto
                </em>
              )}
            </label>
          ))}
          {!filteredItems.length ? <div className="doc-vazio">Ninguém com esse filtro.</div> : null}
        </div>
      </div>
      <div className="doc-sel-dir">
        <h4>
          Colaboradores selecionados <b>{chosenItems.length}</b>
        </h4>
        {chosenItems.length ? (
          chosenItems.map((x) => (
            <span key={x.personId} className="doc-chip">
              {x.name}
              <i
                className="ti ti-x"
                role="button"
                tabIndex={0}
                aria-label={"Tirar " + x.name}
                onClick={() => modify([x.personId], false)}
                onKeyDown={(e) => {
                  if (e.key === "Enter" || e.key === " ") {
                    e.preventDefault();
                    modify([x.personId], false);
                  }
                }}
              />
            </span>
          ))
        ) : (
          <div className="doc-vazio">
            Nenhum colaborador selecionado
            <br />
            <small>Use os filtros ao lado para selecionar</small>
          </div>
        )}
      </div>
    </div>
  );
}
