/* EPI › Perfis por cargo: tabela dos perfis (itens e cargos) e a dos cargos */
import type { JobTitle, Profile } from "../../model/ppe";

export function ProfileTables({
  data,
  onEdit,
}: {
  data: { profiles: Profile[]; jobTitles: JobTitle[] };
  onEdit: (p: Profile) => void;
}) {
  return (
    <>
      <div className="panel-card">
        <div className="rolagem">
          <table className="data-table">
            <thead>
              <tr>
                <th>Perfil</th>
                <th>Itens</th>
                <th>Cargos</th>
              </tr>
            </thead>
            <tbody>
              {data.profiles.map((x) => (
                <tr key={x.id} style={{ cursor: "pointer" }} onClick={() => onEdit(x)}>
                  <td>
                    <b>{x.description}</b>
                    <br />
                    <small className="muted">{x.code}</small>
                  </td>
                  <td>
                    {x.materials.length
                      ? x.materials.map((m, i) => (
                          <span key={i}>
                            {i ? <br /> : null}
                            {m.quantity}x {m.description}
                            {m.replacementDays ? (
                              <>
                                {" "}
                                <small className="muted">({m.replacementDays} d)</small>
                              </>
                            ) : null}
                          </span>
                        ))
                      : "—"}
                  </td>
                  <td>
                    {x.jobTitles.length ? (
                      x.jobTitles.map((c, i) => (
                        <span key={c.jobTitleId}>
                          {i ? " " : null}
                          <span className="tag azul">{c.description || c.jobTitleId}</span>
                        </span>
                      ))
                    ) : (
                      <small className="muted">nenhum</small>
                    )}
                  </td>
                </tr>
              ))}
              {!data.profiles.length ? (
                <tr>
                  <td colSpan={3}>Nenhum perfil. Clique em Novo perfil.</td>
                </tr>
              ) : null}
            </tbody>
          </table>
        </div>
      </div>
      <div className="panel-card">
        <h3>
          <i className="ti ti-briefcase" /> Cargos
        </h3>
        <div className="rolagem">
          <table className="data-table">
            <thead>
              <tr>
                <th>Cargo</th>
                <th>Pessoas</th>
                <th>Perfil</th>
              </tr>
            </thead>
            <tbody>
              {data.jobTitles.map((c) => (
                <tr key={c.id}>
                  <td>{c.description}</td>
                  <td>{c.activeEmployeeCount}</td>
                  <td>
                    {c.profiles ? c.profiles : <span className="tag laranja">sem perfil</span>}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </>
  );
}
