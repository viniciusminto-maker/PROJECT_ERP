/* ================= PAINEL ================= */
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { formatDateBr, formatDateTimeBr, isoDateKey } from "../../utils/format";
import { ifTrue, upcomingSwaps } from "../../utils/ppe/dashboard";
import { DownloadReport } from "./DownloadReport";
import { MaterialPhoto, TagCA } from "./MaterialPhoto";
import { fetchPending } from "./movementFilter";
import { usePpeDashboard, type DashboardApi, type PossessionP } from "./usePpeDashboard";

export function PpeDashboard() {
  const { navigate, d, limit, error, search, setSearch, today, go, person } = usePpeDashboard();
  if (error) return <Notice text={error} type="warn" />;
  if (!d) return <div className="empty-state">Carregando…</div>;
  const t = d.totals;
  const card = (nn: number, l: string, cls: string, action: () => void) => (
    <button className={"epi-card" + (cls ? " " + cls : "")} onClick={action}>
      <b>{nn}</b>
      <span>{l}</span>
    </button>
  );
  const swaps = upcomingSwaps(d.possession, limit);
  return (
    <>
      <PageHeader
        title="Painel de materiais e EPIs"
        text="Validade dos CAs, trocas pela periodicidade, quem está com o quê, estoque e circulação"
      >
        <DownloadReport type="panel" />
        <button className="btn primary" onClick={() => navigate("/ppe/deliver")}>
          <i className="ti ti-package-export" /> Entregar
        </button>
      </PageHeader>
      <div className="epi-cards">
        {card(t.caExpired, "CAs vencidos", ifTrue(t.caExpired, "vermelho"), () => go("ca"))}
        {card(
          t.caExpiring,
          `CAs vencendo (${d.settings.caAlertDays} d)`,
          ifTrue(t.caExpiring, "laranja"),
          () => go("ca"),
        )}
        {card(
          t.possessionCaExpired,
          "Em uso com CA vencido",
          ifTrue(t.possessionCaExpired, "vermelho"),
          () => go("posse"),
        )}
        {card(
          t.replacementOverdue,
          "Trocas vencidas",
          ifTrue(t.replacementOverdue, "vermelho"),
          () => go("troca"),
        )}
        {card(
          t.replacementSoon,
          `Trocas em ${d.settings.replacementAlertDays} dias`,
          ifTrue(t.replacementSoon, "laranja"),
          () => go("troca"),
        )}
        {card(t.inCirculation, "Itens em circulação", "azul", () => go("posse"))}
        {card(t.stock, "Itens em estoque", "", () =>
          d.lowStock.length ? go("estoque") : navigate("/ppe/stock"),
        )}
        {card(t.lowStock, "Abaixo do mínimo", ifTrue(t.lowStock, "laranja"), () =>
          d.lowStock.length ? go("estoque") : navigate("/ppe/stock"),
        )}
        {card(
          t.pending + t.inTransit,
          "Pendentes / em trânsito",
          ifTrue(t.pending + t.inTransit, "laranja"),
          () => {
            fetchPending();
            navigate("/ppe/movements");
          },
        )}
      </div>
      <div className="epi-mat-grid">
        <CaValidity d={d} />
        <div className="panel-card" id="epi-sec-troca">
          <h3>
            <i className="ti ti-calendar-repeat" /> Trocas pela periodicidade
          </h3>
          {swaps.length ? (
            swaps.map((x, i) => (
              <button
                key={i}
                type="button"
                className="epi-pl epi-link"
                onClick={() => person(x.personId)}
              >
                <b>{x.name}</b>
                <span>{x.description}</span>
                <span
                  className={
                    "tag " +
                    (isoDateKey(x.nextReplacement) < isoDateKey(today) ? "vermelho" : "laranja")
                  }
                >
                  {formatDateBr(x.nextReplacement)}
                </span>
              </button>
            ))
          ) : (
            <small className="muted">Nenhuma troca vencida ou próxima.</small>
          )}
        </div>
      </div>
      <PossessionTable
        posse={d.possession}
        search={search}
        setSearch={setSearch}
        today={today}
        person={person}
      />
      {d.lowStock.length ? (
        <div className="panel-card" id="epi-sec-estoque">
          <h3>
            <i className="ti ti-alert-triangle" /> Abaixo do estoque mínimo
          </h3>
          {d.lowStock.map((m) => (
            <div key={m.id} className="epi-pl">
              <MaterialPhoto m={m} pq />
              <b>{m.description}</b>
              <span className="tag laranja">
                {m.stock} de {m.minimumStock}
              </span>
            </div>
          ))}
        </div>
      ) : null}
    </>
  );
}

/** CAs vencidos e vencendo, e a situação da base oficial de CA */
function CaValidity({ d }: { d: DashboardApi }) {
  return (
    <div className="panel-card" id="epi-sec-ca">
      <h3>
        <i className="ti ti-certificate" /> Validade dos CAs
      </h3>
      {[...d.caExpired, ...d.caExpiring].length ? (
        [...d.caExpired, ...d.caExpiring].map((m) => (
          <div key={m.id} className="epi-pl">
            <MaterialPhoto m={m} pq />
            <b>{m.description}</b>
            <TagCA m={m} />
            <small className="muted">
              {m.inCirculation} em uso · {m.stock} em estoque
            </small>
          </div>
        ))
      ) : (
        <small className="muted">Todos os CAs dentro da validade.</small>
      )}
      <small className="muted epi-caepi">
        Base oficial de CA:{" "}
        {d.caRegistry?.caCount
          ? `${d.caRegistry.caCount.toLocaleString("pt-BR")} CAs · atualizada ${formatDateTimeBr(d.caRegistry.updatedAt)}`
          : "ainda não baixada"}{" "}
        · atualiza sozinha todo dia às 03:15
      </small>
    </div>
  );
}

/** quem está com o quê (filtrável); clicar abre a pessoa na entrega */
function PossessionTable({
  posse,
  search,
  setSearch,
  today,
  person,
}: {
  posse: PossessionP[];
  search: string;
  setSearch: (v: string) => void;
  today: string;
  person: (pk: number) => void;
}) {
  const v = search.trim().toLowerCase();
  return (
    <div className="panel-card" id="epi-sec-posse">
      <h3>
        <i className="ti ti-users" /> Quem está com o quê
      </h3>
      <input
        value={search}
        onChange={(e) => setSearch(e.target.value)}
        placeholder="Filtrar por pessoa, cargo ou item"
        style={{ width: "100%", maxWidth: 420, marginBottom: 10 }}
      />
      <div className="rolagem">
        <table className="data-table">
          <thead>
            <tr>
              <th>Colaborador</th>
              <th>Item</th>
              <th>Qtd</th>
              <th>Recebeu</th>
              <th>Próxima troca</th>
            </tr>
          </thead>
          <tbody>
            {posse
              .filter(
                (x) =>
                  !v || `${x.name} ${x.jobTitle ?? ""} ${x.description}`.toLowerCase().includes(v),
              )
              .map((x, i) => (
                <tr key={i} className="epi-link" onClick={() => person(x.personId)}>
                  <td>
                    <b>{x.name}</b>
                    <br />
                    <small className="muted">{x.jobTitle}</small>
                  </td>
                  <td>
                    {x.description}
                    {x.caNumber ? (
                      <>
                        {" "}
                        <small className="muted">CA {x.caNumber}</small>
                      </>
                    ) : null}
                  </td>
                  <td>{x.balance}</td>
                  <td>{formatDateBr(x.lastDelivery) || "—"}</td>
                  <td>
                    {x.nextReplacement ? (
                      <span
                        className={
                          "tag" +
                          (isoDateKey(x.nextReplacement) < isoDateKey(today) ? " vermelho" : "")
                        }
                      >
                        {formatDateBr(x.nextReplacement)}
                      </span>
                    ) : (
                      "—"
                    )}
                  </td>
                </tr>
              ))}
            {!posse.length ? (
              <tr>
                <td colSpan={5}>Ninguém com itens ainda.</td>
              </tr>
            ) : null}
          </tbody>
        </table>
      </div>
    </div>
  );
}
