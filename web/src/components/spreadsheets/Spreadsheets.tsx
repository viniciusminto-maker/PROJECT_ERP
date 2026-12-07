/*
 * Configurações › Planilhas de cadastro (docs/contrato/spreadsheets.md): GET /api/spreadsheets,
 * /api/spreadsheets/{key}/template e /export (xlsx) e POST /api/spreadsheets/{key}/import { file, checkOnly }.
 * Importar confere primeiro (o que vai criar, alterar e o que tem erro) e só grava ao confirmar.
 */
import { useEffect, useRef, useState } from "react";
import { spreadsheetsService } from "../../service/spreadsheets";
import { PageHeader } from "../common/PageHeader";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { download } from "../ppe/files";
import {
  CHECK_LABEL,
  resultText,
  type ImportResult,
  type ImportRow,
} from "../../utils/spreadsheets/rows";

/** um cadastro de GET /api/spreadsheets */
interface Template {
  key: string;
  group: string;
  title: string;
  about: string;
  columns: { title: string; required: boolean }[];
  imports: boolean;
}
type Verification = ImportResult;

let cache: Promise<Template[]> | null = null;
const readFile = (f: File) =>
  new Promise<string>((ok, ko) => {
    const r = new FileReader();
    r.onload = () => ok(String(r.result));
    r.onerror = () => ko(new Error("Não foi possível ler o arquivo."));
    r.readAsDataURL(f);
  });

type State =
  | { phase: "checking"; m: Template; name: string }
  | {
      phase: "checked";
      m: Template;
      name: string;
      file: string;
      c: Verification;
      saving?: boolean;
    }
  | { phase: "saved"; m: Template; r: Verification }
  | { phase: "error"; text: string };

export function Spreadsheets() {
  const toast = useToast();
  const [list, setList] = useState<Template[] | null>(null);
  const [error, setError] = useState("");
  const [generating, setGenerating] = useState("");
  const [state, setState] = useState<State | null>(null);
  const topEdge = useRef<HTMLDivElement>(null);
  useEffect(() => {
    cache ??= spreadsheetsService
      .list<Template>()
      .then((r) => (r ?? []).map((x) => ({ ...x, columns: x.columns ?? [] })))
      .catch((e: unknown) => {
        cache = null;
        throw e;
      });
    cache.then(setList).catch((e: unknown) => setError(errorText(e)));
  }, []);

  async function generate(id: string, path: string, name: string) {
    setGenerating(id);
    try {
      await download(path, name);
    } catch (e) {
      toast(errorText(e), "erro");
    } finally {
      setGenerating("");
    }
  }
  async function importFile(m: Template, f: File) {
    setState({ phase: "checking", m, name: f.name });
    topEdge.current?.scrollIntoView({ behavior: "smooth", block: "start" });
    try {
      const file = await readFile(f);
      const c = await spreadsheetsService.importFile<Verification>(m.key, file, true);
      setState({
        phase: "checked",
        m,
        name: f.name,
        file,
        c: { ...c, rows: c.rows ?? [] },
      });
    } catch (e) {
      setState({ phase: "error", text: `${m.title} — ${errorText(e)}` });
    }
  }
  async function store() {
    if (state?.phase !== "checked") return;
    setState({ ...state, saving: true });
    try {
      const r = await spreadsheetsService.importFile<Verification>(state.m.key, state.file, false);

      setState({ phase: "saved", m: state.m, r: { ...r, rows: r.rows ?? [] } });
      toast(
        r.errors ? (r.message ?? "Importado.") : "✅ " + (r.message ?? "Importado."),
        r.errors ? "warn" : "ok",
      );
    } catch (e) {
      setState({ phase: "error", text: errorText(e) });
    }
  }

  const groups = list ? [...new Set(list.map((x) => x.group))] : [];
  const generatingText = (
    <>
      <i className="ti ti-loader-2 girando" /> Gerando…
    </>
  );
  if (error) return <div className="aviso">{error}</div>;
  if (!list) return <div className="empty-state">Carregando…</div>;
  return (
    <>
      <PageHeader
        title="Planilhas de cadastro"
        text="Baixe a planilha modelo de qualquer cadastro, exporte o que já está cadastrado ou importe uma planilha preenchida. Para alterar em massa, exporte, mude o que precisar e importe de volta: a chave (código, crachá…) diz se a linha cria ou altera."
      />
      <div ref={topEdge}>
        {state ? <Result state={state} onStore={store} onClose={() => setState(null)} /> : null}
      </div>
      {groups.map((g) => (
        <div key={g}>
          <div className="sec-titulo">{g}</div>
          <div className="plan-grade">
            {list
              .filter((x) => x.group === g)
              .map((x) => (
                <div key={x.key} className="panel-card plan-card">
                  <div className="plan-cab">
                    <b>{x.title}</b>
                    <small className="muted">
                      {x.columns.length} colunas{x.imports ? "" : " · só exportação"}
                    </small>
                  </div>
                  <p className="plan-sobre">{x.about}</p>
                  <div className="plan-bts">
                    {x.imports ? (
                      <button
                        className="btn ghost mini"
                        disabled={!!generating}
                        onClick={() =>
                          void generate(
                            x.key + ":m",
                            `/api/spreadsheets/${x.key}/template`,
                            `modelo-${x.key}.xlsx`,
                          )
                        }
                      >
                        {generating === x.key + ":m" ? (
                          generatingText
                        ) : (
                          <>
                            <i className="ti ti-file-download" /> Planilha modelo
                          </>
                        )}
                      </button>
                    ) : null}
                    <button
                      className="btn ghost mini"
                      disabled={!!generating}
                      onClick={() =>
                        void generate(
                          x.key + ":e",
                          `/api/spreadsheets/${x.key}/export`,
                          `cadastro-${x.key}.xlsx`,
                        )
                      }
                    >
                      {generating === x.key + ":e" ? (
                        generatingText
                      ) : (
                        <>
                          <i className="ti ti-file-export" /> Exportar
                        </>
                      )}
                    </button>
                    {x.imports ? (
                      <label className="btn primary mini plan-imp">
                        <i className="ti ti-file-import" /> Importar
                        <input
                          type="file"
                          hidden
                          accept=".xlsx,.csv,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,text/csv"
                          onChange={(e) => {
                            const f = e.target.files?.[0];
                            e.target.value = "";
                            if (f) void importFile(x, f);
                          }}
                        />
                      </label>
                    ) : null}
                  </div>
                </div>
              ))}
          </div>
        </div>
      ))}
    </>
  );
}

const RowsTable = ({ rows, col }: { rows: ImportRow[]; col: "vai" | "erro" | "resultado" }) => (
  <div className="plan-tab">
    <table className="data-table">
      <thead>
        <tr>
          <th>Linha</th>
          <th>Chave</th>
          {col === "vai" ? (
            <>
              <th>Vai</th>
              <th>Observação</th>
            </>
          ) : (
            <th>{col === "erro" ? "Erro" : "Resultado"}</th>
          )}
        </tr>
      </thead>
      <tbody>
        {rows.map((l, i) => (
          <tr
            key={i}
            className={l.action === "error" && col !== "resultado" ? "plan-err" : undefined}
          >
            <td>{l.row}</td>
            <td>{l.key}</td>
            {col === "vai" ? (
              <>
                <td>
                  <span className={"tag " + (CHECK_LABEL[l.action]?.[1] ?? "")}>
                    {CHECK_LABEL[l.action]?.[0] ?? l.action}
                  </span>
                </td>
                <td>{l.message}</td>
              </>
            ) : col === "erro" ? (
              <td>{l.message}</td>
            ) : (
              <td>{resultText(l)}</td>
            )}
          </tr>
        ))}
      </tbody>
    </table>
  </div>
);

function Result({
  state,
  onStore,
  onClose,
}: {
  state: State;
  onStore: () => void;
  onClose: () => void;
}) {
  if (state.phase === "error")
    return (
      <div className="aviso">
        {state.text}{" "}
        <button type="button" className="link" onClick={onClose}>
          Fechar
        </button>
      </div>
    );
  if (state.phase === "checking")
    return (
      <div className="panel-card">
        <div className="empty-state">Conferindo {state.name}…</div>
      </div>
    );
  if (state.phase === "checked") {
    const { c } = state;
    const can = c.created + c.updated;
    return (
      <div className="panel-card plan-res">
        <div className="plan-cab">
          <b>
            Importar {state.m.title} — {state.name}
          </b>
          <small>
            {c.total} linha(s): <b className="pos">{c.created} para criar</b> ·{" "}
            <b>{c.updated} para alterar</b>
            {c.errors ? (
              <>
                {" "}
                · <b className="neg">{c.errors} com erro</b>
              </>
            ) : null}
          </small>
        </div>
        <p className="muted" style={{ margin: "6px 0 10px" }}>
          Nada foi gravado ainda. Confira e confirme: as linhas com erro ficam de fora; corrija na
          planilha e importe de novo.
        </p>
        <RowsTable rows={c.rows} col="vai" />
        <div className="plan-bts" style={{ marginTop: 12 }}>
          <button className="btn ghost" onClick={onClose}>
            Cancelar
          </button>
          <button className="btn primary" disabled={!can || state.saving} onClick={onStore}>
            {state.saving ? (
              <>
                <i className="ti ti-loader-2 girando" /> Importando…
              </>
            ) : (
              <>
                <i className="ti ti-check" /> Importar {can} linha(s)
              </>
            )}
          </button>
        </div>
      </div>
    );
  }
  const errors = state.r.rows.filter((l) => l.action === "error");
  return (
    <div className="panel-card plan-res">
      <div className="plan-cab">
        <b>
          <i className="ti ti-circle-check" style={{ color: "#74eca0" }} /> {state.r.message}
        </b>
        <small>{state.r.total} linha(s) lida(s)</small>
      </div>
      {errors.length ? (
        <>
          <p className="neg" style={{ margin: "8px 0" }}>
            Linhas com erro (corrija na planilha e importe de novo só elas):
          </p>
          <RowsTable rows={errors} col="erro" />
        </>
      ) : null}
      <details style={{ marginTop: 10 }}>
        <summary>Ver todas as linhas</summary>
        <RowsTable rows={state.r.rows} col="resultado" />
      </details>
      <div className="plan-bts" style={{ marginTop: 12 }}>
        <button className="btn ghost" onClick={onClose}>
          Fechar
        </button>
      </div>
    </div>
  );
}
