/* Cadastro de pessoa: topo (voltar, título, tratamento de ponto, expandir/recolher e salvar) e o bloco que recolhe/expande */
import type { ReactNode } from "react";
import { Link } from "react-router";
import { BLOCKS } from "../../utils/persons/person";
import type { PersonState } from "./usePerson";

export function PersonHeader({ p }: { p: PersonState }) {
  const { pk, title, dirty, everything, setOpenItems, save, saving, loaded, goBack } = p;
  return (
    <div className="pw-topo cf-topo">
      <button type="button" className="cf-voltar" title="Voltar para a lista" onClick={goBack}>
        <i className="ti ti-arrow-left" />
      </button>
      <div className="cf-tit">
        <h2>{title}</h2>
        <small>
          {pk ? `Colaboradores · edição · #${pk}` : "Colaboradores · novo"}
          {dirty ? " · alterações não salvas" : ""}
        </small>
      </div>
      <div className="pw-acoes-topo">
        {pk ? (
          <Link
            className="btn ghost"
            style={{ height: 34, fontSize: 12.5, padding: "0 12px" }}
            to="/timesheet"
            state={{ pk }}
          >
            <i className="ti ti-clock-edit" /> Tratamento de ponto
          </Link>
        ) : null}
        <button
          type="button"
          className="btn ghost cf-tudo"
          title="Abrir ou recolher todos os blocos"
          onClick={() => setOpenItems(everything ? new Set([0]) : new Set(BLOCKS.map((_, i) => i)))}
        >
          <i className={"ti " + (everything ? "ti-arrows-minimize" : "ti-arrows-maximize")} />{" "}
          {everything ? "Recolher tudo" : "Expandir tudo"}
        </button>
        <button
          type="button"
          className="btn cf-salvar-topo"
          onClick={save}
          disabled={saving || !loaded}
        >
          <i className="ti ti-circle-check" /> {saving ? "Salvando…" : "Salvar"}
        </button>
      </div>
    </div>
  );
}

/** bloco do cadastro: cabeçalho com nº, resumo e o que falta; o corpo só aparece aberto */
export function PersonBlock({
  p,
  i,
  children,
}: {
  p: PersonState;
  i: number;
  children: ReactNode;
}) {
  const { openItems, setOpenItems, tried, summaries, missingIn, badCpf } = p;
  const b = BLOCKS[i] ?? { t: "", ico: "", sub: "" };
  const absence = missingIn(i);
  const bad = i === 0 && badCpf;
  return (
    <div
      className={"cf-bloco" + (openItems.has(i) ? " aberto" : "") + (tried ? " cf-validou" : "")}
      data-bloco={i}
    >
      <button
        type="button"
        className="cf-bloco-cab"
        onClick={() => i !== 0 && setOpenItems((a) => (a.has(i) ? new Set([0]) : new Set([0, i])))}
      >
        <span className="n">{i + 1}</span>
        <span className="tx">
          <b>
            <i className={"ti " + b.ico} /> {b.t}
          </b>
          <small>{summaries[i] || b.sub}</small>
        </span>
        <span className={"st " + (absence || bad ? "falta" : "ok")}>
          {absence ? `falta ${absence}` : bad ? "CPF inválido" : <i className="ti ti-check" />}
        </span>
        <i className="ti ti-chevron-down seta" />
      </button>
      <div className={"cf-bloco-corpo cf-g-" + i}>{children}</div>
    </div>
  );
}
