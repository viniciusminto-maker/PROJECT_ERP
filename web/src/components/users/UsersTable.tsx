import { formatDateTimeBr } from "../../utils/format";
import { editOf, type ApiUser, type Edit } from "../../utils/users/rules";

const REACTIVATE = { background: "#16a34a", borderColor: "#16a34a", color: "#fff" };

/** tabela de usuários: acesso, empresas, último login, status e ações */
export function UsersTable({
  list,
  bases,
  companyName,
  setMsg,
  setEdit,
  setPasswordOf,
  active,
}: {
  list: ApiUser[];
  bases: Array<{ id: string; label: string }>;
  companyName: (id: number) => string;
  setMsg: (m: string) => void;
  setEdit: (e: Edit) => void;
  setPasswordOf: (u: ApiUser) => void;
  active: (u: ApiUser, enable: boolean) => Promise<void>;
}) {
  return (
    <div className="rolagem">
      <table className="data-table">
        <thead>
          <tr>
            <th>Login</th>
            <th>Base</th>
            <th>Acesso</th>
            <th>Empresas</th>
            <th>Último login</th>
            <th>Status</th>
            <th>Ações</th>
          </tr>
        </thead>
        <tbody>
          {list.map((u) => (
            <tr key={u.id}>
              <td style={{ fontWeight: 600 }}>{u.login}</td>
              <td>{bases.find((b) => b.id === u.tenant)?.label ?? u.tenant}</td>
              <td>
                {u.master ? (
                  <span className="chip laranja">
                    <i className="ti ti-crown" /> Administrador
                  </span>
                ) : u.manageUsers ? (
                  <span className="chip">
                    <i className="ti ti-users" /> Gerencia usuários
                  </span>
                ) : (
                  "Usuário"
                )}
              </td>
              <td>
                {u.companyIds?.length ? (
                  u.companyIds.map((id) => (
                    <span key={id} className="chip" style={{ marginRight: 4 }}>
                      {companyName(id)}
                    </span>
                  ))
                ) : (
                  <span className="chip azul">Todas</span>
                )}
              </td>
              <td style={{ color: "var(--text-muted-fg)", fontSize: 12 }}>
                {formatDateTimeBr(u.lastLoginAt) || "—"}
              </td>
              <td>
                <span className={"badge " + (u.active ? "with" : "old")}>
                  {u.active ? "ativo" : "inativo"}
                </span>
              </td>
              <td>
                <div style={{ display: "flex", gap: 6 }}>
                  {u.active ? (
                    <>
                      <button
                        className="btn-edit-row"
                        title="Editar (empresas liberadas e acesso)"
                        aria-label="Editar"
                        onClick={() => {
                          setMsg("");
                          setEdit(editOf(u));
                        }}
                      >
                        <i className="ti ti-building-community" />
                      </button>
                      <button
                        className="btn-edit-row"
                        title="Nova senha"
                        aria-label="Nova senha"
                        onClick={() => {
                          setMsg("");
                          setPasswordOf(u);
                        }}
                      >
                        <i className="ti ti-key" />
                      </button>
                      <button
                        className="btn-edit-row"
                        title="Desativar"
                        aria-label="Desativar"
                        onClick={() => active(u, false)}
                      >
                        <i className="ti ti-trash" />
                      </button>
                    </>
                  ) : (
                    <button
                      className="btn sm"
                      style={REACTIVATE}
                      title="Volta a entrar com a senha que tinha"
                      onClick={() => active(u, true)}
                    >
                      <i className="ti ti-user-check" /> Reativar
                    </button>
                  )}
                </div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
