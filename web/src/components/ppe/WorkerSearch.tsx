/* Busca de colaborador (nome ou crachá) */
import type { ReactNode } from "react";
import type { Worker } from "../../model/ppe";
import { useWorkerSearch } from "./useWorkerSearch";

/**
 * Sem rótulo: a busca grande da tela de entrega (".panel-card.epi-busca-pessoa", lupa, campo redondo e o botão extra).
 * Com rótulo: ".f.epi-trans-pessoa" (responsável pelo descarte, transportador). As sugestões ficam em ".epi-sug".
 */
export function WorkerSearch({
  label,
  placeholder,
  onChoose,
  value,
  extra,
}: {
  label?: string;
  placeholder?: string;
  onChoose: (c: Worker) => void;
  value?: string;
  extra?: ReactNode;
}) {
  const { q, setQ, list, setList, id, choose } = useWorkerSearch(value, label, onChoose);
  const entry = (
    <input
      id={id}
      value={q}
      placeholder={placeholder ?? (label ? undefined : "Nome ou crachá do colaborador")}
      autoComplete="off"
      onChange={(e) => {
        setQ(e.target.value);
        if (e.target.value.trim().length < 2) setList(null);
      }}
      onKeyDown={(e) => {
        const p = list?.[0];
        if (e.key === "Enter" && p) {
          e.preventDefault();
          choose(p);
        }
      }}
    />
  );
  const suggestions = list ? (
    <div className="epi-sug">
      {list.length ? (
        list.map((p) => (
          <button type="button" key={p.personId} onClick={() => choose(p)}>
            <b>{p.name}</b>
            <small>
              {p.badge} · {p.jobTitle || (label ? "" : "sem cargo")}
              {!label && p.hasFace === false ? (
                <>
                  {" "}
                  · <span style={{ color: "#f3b165" }}>sem face</span>
                </>
              ) : null}
            </small>
          </button>
        ))
      ) : (
        <div className="vazio">{label ? "Ninguém." : "Ninguém encontrado."}</div>
      )}
    </div>
  ) : null;
  if (label)
    return (
      <div className="f epi-trans-pessoa">
        <label htmlFor={id}>{label}</label>
        {entry}
        {suggestions}
      </div>
    );
  return (
    <div className="panel-card epi-busca-pessoa">
      <i className="ti ti-search" />
      {entry}
      {extra}
      {suggestions}
    </div>
  );
}
