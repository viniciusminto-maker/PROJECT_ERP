import {
  day,
  hasLocation,
  NONE,
  time,
  type Clock,
  type PersonData,
} from "../../utils/locations/format";

type Current = { k: string; d?: PersonData; erro?: string } | null;

/** pontos por dia e assinaturas (clique para ver no mapa) */
export function PersonClocks({
  d,
  pk,
  current,
  byDay,
  viewOnMap,
}: {
  d: PersonData | null;
  pk: number | null;
  current: Current;
  byDay: Map<string, Array<Clock & { k: string }>>;
  viewOnMap: (k: string) => void;
}) {
  return (
    <>
      {d ? (
        <div className="loc-pontos">
          {d.points.length ? (
            <table className="doc-tab loc-tab">
              <thead>
                <tr>
                  <th>Dia</th>
                  <th>Pontos (clique para ver no mapa)</th>
                </tr>
              </thead>
              <tbody>
                {[...byDay.entries()].map(([k, l]) => {
                  const dd = new Date(k + "T12:00");
                  return (
                    <tr key={k}>
                      <td style={{ whiteSpace: "nowrap" }}>
                        <b>{day(dd)}</b>
                        <small>{NONE[dd.getDay()]}</small>
                      </td>
                      <td>
                        {l.map((x) => (
                          <button
                            key={x.k}
                            type="button"
                            className={
                              "loc-hr" + (hasLocation(x) ? " com" : "") + (x.outside ? " fora" : "")
                            }
                            disabled={!hasLocation(x)}
                            title={
                              hasLocation(x)
                                ? "Ver no mapa"
                                : "Sem local (relógio / web / GPS desligado)"
                            }
                            onClick={() => viewOnMap(x.k)}
                          >
                            {hasLocation(x) ? <i className="ti ti-map-pin" /> : null}
                            {time(x.at)}
                          </button>
                        ))}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          ) : (
            <div className="doc-vazio">Nenhum ponto no período.</div>
          )}
          {d.signatures.length ? (
            <>
              <div className="loc-tit" style={{ marginTop: 12 }}>
                Assinaturas de documentos
              </div>
              {d.signatures.map((a, i) => (
                <button
                  key={i}
                  type="button"
                  className={"loc-hr" + (hasLocation(a) ? " com ass" : "")}
                  disabled={!hasLocation(a)}
                  onClick={() => viewOnMap("a" + i)}
                >
                  ✍ {day(a.at)} {time(a.at)} · {a.title}
                </button>
              ))}
            </>
          ) : null}
        </div>
      ) : pk !== null && !current?.erro ? (
        <div className="loc-pontos">
          <div className="doc-vazio">Carregando…</div>
        </div>
      ) : null}
    </>
  );
}
