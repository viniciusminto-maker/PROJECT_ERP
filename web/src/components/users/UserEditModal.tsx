import { Notice } from "../common/Notice";
import { Field } from "../common/Field";
import { Modal } from "../common/Modal";
import { toggleCompany, type Company, type Edit } from "../../utils/users/rules";

/** janela de novo usuário / acesso de um usuário (base, senha, papéis e empresas liberadas) */
export function UserEditModal({
  edit,
  setEdit,
  save,
  isMaster,
  bases,
  companies,
  msg,
}: {
  edit: Edit | null;
  setEdit: (e: Edit | null) => void;
  save: () => Promise<void>;
  isMaster: boolean;
  bases: Array<{ id: string; label: string }>;
  companies: Company[];
  msg: string;
}) {
  return (
    <Modal
      title={edit?.id ? `Acesso de ${edit.login}` : "Novo usuário"}
      isOpen={!!edit}
      onClose={() => setEdit(null)}
      footer={
        <>
          <button className="btn ghost" onClick={() => setEdit(null)}>
            Cancelar
          </button>
          <button className="btn primary" onClick={save}>
            Salvar
          </button>
        </>
      }
    >
      {edit ? (
        <>
          {!edit.id ? (
            <div className="fgrid">
              <Field label="Login">
                <input
                  value={edit.login}
                  onChange={(e) => setEdit({ ...edit, login: e.target.value })}
                  placeholder="ex.: joao.silva"
                  autoFocus
                />
              </Field>
              {isMaster && bases.length > 1 ? (
                <Field label="Base (cliente)">
                  <select
                    value={edit.tenant}
                    onChange={(e) => setEdit({ ...edit, tenant: e.target.value })}
                  >
                    {bases.map((b) => (
                      <option key={b.id} value={b.id}>
                        {b.label}
                      </option>
                    ))}
                  </select>
                </Field>
              ) : null}
              <Field label="Senha provisória (em branco = o sistema gera)" full>
                <input
                  type="password"
                  value={edit.password}
                  onChange={(e) => setEdit({ ...edit, password: e.target.value })}
                  autoComplete="new-password"
                  placeholder="8+ com maiúscula, minúscula, número e símbolo"
                />
              </Field>
            </div>
          ) : null}
          {isMaster ? (
            <>
              <label className="ck" style={{ margin: "8px 0" }}>
                <input
                  type="checkbox"
                  checked={edit.manageUsers}
                  onChange={(e) => setEdit({ ...edit, manageUsers: e.target.checked })}
                />{" "}
                Pode gerir usuários e aparelhos da base
              </label>
              <label className="ck" style={{ margin: "8px 0" }}>
                <input
                  type="checkbox"
                  checked={edit.master}
                  onChange={(e) => setEdit({ ...edit, master: e.target.checked })}
                />{" "}
                Administrador (todas as bases)
              </label>
            </>
          ) : null}
          <div className="adm-emps">
            <small>
              Empresas liberadas (nenhuma marcada = <b>todas</b>):
            </small>
            <div className="adm-chks">
              {companies.map((e) => (
                <label key={e.id}>
                  <input
                    type="checkbox"
                    checked={edit.companyIds.includes(e.id)}
                    onChange={(ev) =>
                      setEdit({
                        ...edit,
                        companyIds: toggleCompany(edit.companyIds, e.id, ev.target.checked),
                      })
                    }
                  />
                  {e.code} – {e.tradeName || e.legalName}
                </label>
              ))}
              {!companies.length ? <i>Base sem empresas.</i> : null}
            </div>
          </div>
          <Notice text={msg} />
        </>
      ) : null}
    </Modal>
  );
}
