import type { Dispatch, RefObject, SetStateAction } from "react";
import { Field } from "../common/Field";
import { formatDateBr } from "../../utils/format";
import { companyIdOf, type filterPersons, type Rep } from "../../utils/fiscal/files";

type Cfg = { inpi: string; responsibleCpf: string; location: string };

/** escolha opcional de colaboradores do AEJ (caixa com busca) */
export function PersonPicker({
  isOpen,
  setIsOpen,
  box,
  sel,
  setSel,
  search,
  setSearch,
  persons,
}: {
  isOpen: boolean;
  setIsOpen: (v: boolean) => void;
  box: RefObject<HTMLDivElement | null>;
  sel: Set<number>;
  setSel: Dispatch<SetStateAction<Set<number>>>;
  search: string;
  setSearch: (v: string) => void;
  persons: ReturnType<typeof filterPersons>;
}) {
  return (
    <div
      className={"f rel-pessoas" + (isOpen ? " aberta" : "")}
      style={{ flex: "2 1 260px" }}
      ref={box}
    >
      <label>Colaboradores (opcional)</label>
      <button
        type="button"
        className="btn ghost"
        style={{ width: "100%", justifyContent: "space-between", height: 40 }}
        aria-expanded={isOpen}
        onClick={() => setIsOpen(!isOpen)}
      >
        <span>{sel.size ? `${sel.size} colaborador(es)` : "Todos da empresa"}</span>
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
          {persons.map((p) => (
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
              <small style={{ color: "var(--text-muted-fg)" }}>
                {p.badge}
                {p.dismissed ? " · desligado" : ""}
              </small>
            </label>
          ))}
          {!persons.length ? <div style={{ padding: 8 }}>Nenhum.</div> : null}
        </div>
      ) : null}
    </div>
  );
}

/** configuração do REP-P desta base (INPI, CPF do responsável e local) */
export function RepConfig({
  cfg,
  setCfg,
  saveCfg,
}: {
  cfg: Cfg;
  setCfg: (c: Cfg) => void;
  saveCfg: () => Promise<void>;
}) {
  return (
    <div className="rel-filtros" style={{ marginTop: 10 }}>
      <div className="linha">
        <Field label="Nº de registro do REP-P no INPI (desta base)">
          <input
            value={cfg.inpi}
            maxLength={17}
            placeholder="só números"
            onChange={(e) => setCfg({ ...cfg, inpi: e.target.value })}
          />
        </Field>
        <Field label="CPF do responsável (registros 2 e 5)">
          <input
            value={cfg.responsibleCpf}
            maxLength={14}
            placeholder="000.000.000-00"
            onChange={(e) => setCfg({ ...cfg, responsibleCpf: e.target.value })}
          />
        </Field>
        <Field label="Local de prestação de serviços (registro 2)" style={{ flex: "2 1 260px" }}>
          <input
            value={cfg.location}
            maxLength={100}
            onChange={(e) => setCfg({ ...cfg, location: e.target.value })}
          />
        </Field>
        <div className="acoes">
          <button className="btn ghost" onClick={saveCfg}>
            <i className="ti ti-device-floppy" /> Salvar configuração
          </button>
        </div>
      </div>
      <small style={{ color: "var(--text-muted-fg)" }}>
        O NSR do REP-P é gerado no servidor (PostgreSQL), por estabelecimento, no momento em que a
        batida é gravada. O arquivo sai com o banco inteiro do estabelecimento (NSR 1 até o último),
        com um cabeçalho e um trailer.
      </small>
    </div>
  );
}

/** relógios físicos: NSR por aparelho e AFD reconstruído */
export function PhysicalReps({
  physical,
  generating,
  generate,
  company,
}: {
  physical: Rep[];
  generating: boolean;
  generate: (body: Record<string, unknown>, url: string) => Promise<void>;
  company: string;
}) {
  return (
    <div className="rel-filtros" style={{ marginTop: 10 }}>
      <b>
        <i className="ti ti-device-desktop" /> Relógios físicos — NSR por aparelho
      </b>
      <div className="rolagem">
        <table className="data-table" style={{ marginTop: 6 }}>
          <thead>
            <tr>
              <th>Série</th>
              <th>Tipo</th>
              <th>Marcações</th>
              <th>Último NSR</th>
              <th>Período</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {physical.map((x) => (
              <tr key={x.serial}>
                <td>{x.serial}</td>
                <td>
                  {x.type === "rep1510" ? "REP Portaria 1510" : "REP-C (Portaria 671)"}
                  {x.typeConfirmed ? null : (
                    <>
                      {" "}
                      <small className="muted">(pela série)</small>
                    </>
                  )}
                </td>
                <td>{x.punches}</td>
                <td>{x.nsr || "—"}</td>
                <td>{x.first ? `${formatDateBr(x.first)} a ${formatDateBr(x.last)}` : ""}</td>
                <td>
                  <button
                    className="btn ghost mini"
                    disabled={generating}
                    title="Reconstrói o AFD deste aparelho a partir das marcações importadas (empresa escolhida acima)"
                    onClick={() =>
                      void generate(
                        {
                          companyId: companyIdOf(company),
                          serial: x.serial,
                          start: x.first,
                          end: x.last,
                        },
                        "/api/fiscal/afd",
                      )
                    }
                  >
                    <i className="ti ti-file-download" /> AFD do aparelho
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <small style={{ color: "var(--text-muted-fg)" }}>
        REP-C e REP 1510 contam o NSR cada um no seu aparelho. O tipo vem do leiaute do AFD
        importado. O AFD oficial deles é o gravado no próprio relógio.
      </small>
    </div>
  );
}
