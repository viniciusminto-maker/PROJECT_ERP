/*
 * Administração › Usuários. Quem gerencia quem (03/11/2026): administrador (master) vê todas as bases e é o único que
 * cria/promove administrador; usuário com "gerir usuários" gerencia só a própria base (e, restrito, só as empresas dele).
 * Senha de terceiro: só com a própria senha de quem altera; a API não devolve senha digitada.
 * Visual do painel atual (admin.js): panel-card com data-table, chips de acesso, badge de status e btn-edit-row.
 */
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { useUsers } from "./useUsers";
import { UsersTable } from "./UsersTable";
import { UserEditModal } from "./UserEditModal";
import { NewPassword } from "./NewPassword";

export function Users() {
  const {
    user,
    list,
    bases,
    companies,
    msg,
    setMsg,
    edit,
    setEdit,
    passwordOf,
    setPasswordOf,
    load,
    companyName,
    save,
    active,
  } = useUsers();
  return (
    <>
      <PageHeader
        title="Usuários"
        text="Quem entra no painel. Usuário restrito a empresas só vê gente delas. Só o administrador cria ou promove administrador."
      >
        <button
          className="btn primary"
          onClick={() => {
            setMsg("");
            setEdit({
              login: "",
              tenant: user?.tenant ?? bases[0]?.id ?? "",
              companyIds: [],
              manageUsers: false,
              master: false,
              password: "",
            });
          }}
        >
          <i className="ti ti-plus" /> Novo usuário
        </button>
      </PageHeader>
      <Notice text={!edit && !passwordOf ? msg : ""} />
      <div className="panel-card">
        <h3>
          <i className="ti ti-users" /> Usuários
          <button
            type="button"
            className="h3-action"
            style={{ border: 0, background: "none", font: "inherit", padding: 0 }}
            onClick={load}
          >
            ↻ Atualizar
          </button>
        </h3>
        <UsersTable
          list={list}
          bases={bases}
          companyName={companyName}
          setMsg={setMsg}
          setEdit={setEdit}
          setPasswordOf={setPasswordOf}
          active={active}
        />
      </div>

      <UserEditModal
        edit={edit}
        setEdit={setEdit}
        save={save}
        isMaster={!!user?.master}
        bases={bases}
        companies={companies}
        msg={msg}
      />

      <NewPassword user={passwordOf} onClose={() => setPasswordOf(null)} />
    </>
  );
}
