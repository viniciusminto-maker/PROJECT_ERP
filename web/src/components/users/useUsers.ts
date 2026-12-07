import { useCallback, useEffect, useState } from "react";
import { usersService } from "../../service/users";
import { listRegistrations } from "../../service/registrations";
import { useSession } from "../../hooks/useSession";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { isWeakPassword } from "../account/Account";
import {
  companyLabel,
  type ApiUser,
  type Company,
  type Edit,
  type UserCreated,
  type UsersPage,
} from "../../utils/users/rules";

/** lista de usuários, bases e empresas; criar/alterar, ativar e desativar */
export function useUsers() {
  const { user } = useSession();
  const toast = useToast();
  const [list, setList] = useState<ApiUser[]>([]);
  const [bases, setTenants] = useState<Array<{ id: string; label: string }>>([]);
  const [companies, setCompanies] = useState<Company[]>([]);
  const [msg, setMsg] = useState("");
  const [edit, setEdit] = useState<Edit | null>(null);
  const [passwordOf, setPasswordOf] = useState<ApiUser | null>(null);

  const load = useCallback(async () => {
    try {
      const r = await usersService.list<UsersPage>();
      setList(r.items ?? []);
      setTenants(r.tenants ?? []);
      setMsg("");
    } catch (e) {
      setMsg(errorText(e));
    }
  }, []);

  useEffect(() => {
    const t = setTimeout(load, 0);
    listRegistrations<Company[]>("companies")
      .then((r) => setCompanies(Array.isArray(r) ? r : []))
      .catch(() => {});
    return () => clearTimeout(t);
  }, [load]);

  const companyName = (id: number) => companyLabel(companies, id);

  async function save() {
    if (!edit) return;
    if (!edit.login.trim()) return setMsg("Informe o login.");
    if (!edit.id && edit.password && isWeakPassword(edit.password))
      return setMsg("Senha fraca: 8+ caracteres com maiúscula, minúscula, número e símbolo.");
    try {
      if (edit.id) {
        await usersService.update(edit.id, {
          companyIds: edit.companyIds,
          ...(user?.master ? { master: edit.master, manageUsers: edit.manageUsers } : {}),
        });
        toast("Usuário alterado.");
      } else {
        const r = await usersService.create<UserCreated>({
          login: edit.login.trim(),
          tenant: edit.tenant,
          companyIds: edit.companyIds,
          manageUsers: edit.manageUsers,
          master: edit.master,
          ...(edit.password ? { password: edit.password } : {}),
        });
        toast(
          r.password
            ? `Usuário criado. Senha provisória: ${r.password} (troca no 1º acesso)`
            : "Usuário criado. Ele troca a senha no 1º acesso.",
        );
      }
      setEdit(null);
      load();
    } catch (e) {
      setMsg(errorText(e));
    }
  }

  async function active(u: ApiUser, enable: boolean) {
    try {
      if (enable) await usersService.reactivate(u.id);
      else await usersService.deactivate(u.id);
      toast(enable ? "Usuário reativado." : "Usuário desativado.");
      load();
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  return {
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
  };
}
