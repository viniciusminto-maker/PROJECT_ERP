import { countText, dateTimeText, photoPercent } from "../../utils/tenants/format";
import type { Base, Count } from "./types";

/** tabela das bases existentes, com contagens e ações */
export function BasesTable({
  list,
  tenant,
  onNewUser,
  onSignIn,
  onCancel,
}: {
  list: { bases: Base[]; modelo?: string; cont: Map<string, Count> };
  tenant: string;
  onNewUser: (b: Base) => void;
  onSignIn: (id: string) => Promise<void>;
  onCancel: (b: Base) => void;
}) {
  return (
    <div className="rolagem">
      <table className="data-table">
        <thead>
          <tr>
            <th>Cliente</th>
            <th>Identificador</th>
            <th>Origem</th>
            <th title="Funcionários ativos (desligados)">Funcionários</th>
            <th>Com foto</th>
            <th>Empresas</th>
            <th>Usuários</th>
            <th>Aparelhos</th>
            <th>Última batida</th>
            <th />
          </tr>
        </thead>
        <tbody>
          {list.bases.map((b) => {
            const x = list.cont.get(b.id) ?? ({ id: b.id } as Count);
            return (
              <tr key={b.id}>
                <td style={{ fontWeight: 600 }}>
                  {b.label}
                  {b.id === tenant ? (
                    <>
                      {" "}
                      <span className="chip verde">em uso</span>
                    </>
                  ) : null}
                  {b.id === list.modelo ? (
                    <>
                      {" "}
                      <span className="chip">modelo</span>
                    </>
                  ) : null}
                </td>
                <td>{b.id}</td>
                <td>
                  <small style={{ color: "var(--text-muted-fg)" }}>
                    {b.fixed ? "dbconfig.js" : "criada aqui"}
                  </small>
                </td>
                {x.error ? (
                  <td colSpan={4}>
                    <span className="chip laranja" title={x.error}>
                      base inacessível
                    </span>
                  </td>
                ) : (
                  <>
                    <td>
                      <b>{countText(x.activeEmployees)}</b>
                      {x.dismissedEmployees ? (
                        <>
                          {" "}
                          <small style={{ color: "var(--text-muted-fg)" }}>
                            (+{countText(x.dismissedEmployees)} deslig.)
                          </small>
                        </>
                      ) : null}
                    </td>
                    <td>
                      {countText(x.employeesWithFace)}
                      {x.activeEmployees ? (
                        <>
                          {" "}
                          <small style={{ color: "var(--text-muted-fg)" }}>
                            {photoPercent(x.employeesWithFace ?? undefined, x.activeEmployees)}%
                          </small>
                        </>
                      ) : null}
                    </td>
                    <td>{countText(x.companies)}</td>
                    <td>{countText(x.users)}</td>
                  </>
                )}
                {x.error ? <td>{countText(x.users)}</td> : <td>{countText(x.devices)}</td>}
                <td style={{ fontSize: 12, color: "var(--text-muted-fg)" }}>
                  {dateTimeText(x.lastPunchAt)}
                </td>
                <td style={{ whiteSpace: "nowrap" }}>
                  <button
                    className="btn ghost mini"
                    title="Criar usuário nesta base"
                    onClick={() => onNewUser(b)}
                  >
                    <i className="ti ti-user-plus" /> Usuário
                  </button>{" "}
                  {b.id === tenant ? null : (
                    <>
                      <button className="btn ghost mini" onClick={() => void onSignIn(b.id)}>
                        <i className="ti ti-login-2" /> Entrar
                      </button>{" "}
                      <button
                        className="btn ghost mini lixeira-bt"
                        title="Cancelar: a base sai do ar (nada é apagado)"
                        aria-label={`Cancelar cliente ${b.label}`}
                        onClick={() => onCancel(b)}
                      >
                        <i className="ti ti-trash" />
                      </button>
                    </>
                  )}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
