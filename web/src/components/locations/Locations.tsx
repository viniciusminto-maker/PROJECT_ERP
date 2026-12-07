/*
 * Relatórios › Locais de registro: todos os pontos do período por colaborador no mapa (GPS das batidas pelo app e das
 * assinaturas de documentos), a cerca virtual e os pontos fora dela. Rotas:
 * GET /api/locations/filters, /employees, /person/{personId} e /inconsistencies.csv (contrato novo).
 */
import { PageHeader } from "../common/PageHeader";
import "../../assets/styles/locations.css";
import { useLocations } from "./useLocations";
import { LocationsFilter } from "./LocationsFilter";
import { WorkerList } from "./WorkerList";
import { PersonClocks } from "./PersonPanel";
import { hasLocation } from "../../utils/locations/format";

export function Locations() {
  const {
    opt,
    f,
    setF,
    pk,
    setPk,
    exporting,
    box,
    mapError,
    current,
    outsideOnly,
    d,
    viewOnMap,
    query,
    exportData,
    items,
    withLocationCount,
    outside,
    byDay,
  } = useLocations();
  return (
    <>
      <PageHeader
        title="Locais de registro"
        text="Todos os pontos do período por colaborador, no mapa (local do GPS nas batidas pelo app e nas assinaturas de documentos)"
      />
      <LocationsFilter
        f={f}
        setF={setF}
        opt={opt}
        query={query}
        exporting={exporting}
        exportData={exportData}
      />
      <div className="loc-grid">
        <WorkerList
          items={items}
          outsideOnly={outsideOnly}
          withLocationCount={withLocationCount}
          outside={outside}
          pk={pk}
          setPk={setPk}
        />
        <div className="doc-card loc-mapa-card">
          <div className="loc-cab">
            {pk === null ? (
              <span className="doc-vazio" style={{ padding: 0 }}>
                Escolha um colaborador na lista
              </span>
            ) : current?.erro ? (
              <div className="aviso">{current.erro}</div>
            ) : !d ? (
              <span className="doc-vazio" style={{ padding: 0 }}>
                Carregando…
              </span>
            ) : (
              <>
                <div>
                  <b>{d.person.name}</b>
                  <small>
                    Crachá {d.person.badge} · Folha {d.person.payrollCode ?? "—"} ·{" "}
                    {d.person.company ?? ""}
                    {d.person.department ? " · " + d.person.department : ""}
                  </small>
                </div>
                <div className="loc-leg">
                  <span>
                    <i style={{ background: "#1fc3a4" }} /> ponto com local (
                    {d.points.filter(hasLocation).length})
                  </span>
                  <span>
                    <i style={{ background: "#303848" }} /> sem local (
                    {d.points.filter((x) => !hasLocation(x)).length})
                  </span>
                  <span>
                    <i style={{ background: "#6366f1" }} /> assinatura (
                    {d.signatures.filter(hasLocation).length})
                  </span>
                  {d.fence ? (
                    <>
                      <span>
                        <i style={{ background: "#ef4444" }} /> fora da cerca (
                        {d.points.filter((x) => x.outside).length})
                      </span>
                      <span className="loc-cerca-info">
                        <i className="ti ti-circle-dashed" /> cerca de {d.fence.radius} m
                        {d.fence.name ? " · " + d.fence.name : ""}
                      </span>
                    </>
                  ) : (
                    <span className="loc-cerca-info">
                      sem cerca virtual (defina no cadastro do colaborador)
                    </span>
                  )}
                </div>
              </>
            )}
          </div>
          {mapError ? <div className="aviso">{mapError}</div> : null}
          <div ref={box} id="loc-mapa" />
          <PersonClocks d={d} pk={pk} current={current} byDay={byDay} viewOnMap={viewOnMap} />
        </div>
      </div>
    </>
  );
}
