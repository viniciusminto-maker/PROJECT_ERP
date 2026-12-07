import { useState } from "react";
import { usersService } from "../../service/users";
import { useSession } from "../../hooks/useSession";
import { Field } from "../common/Field";
import { errorText } from "../../utils/format";
import { Modal } from "../common/Modal";
import { useToast } from "../common/Toast";
import { isWeakPassword } from "../account/Account";
import type { ApiUser, NewPasswordResult } from "../../utils/users/rules";

/** nova senha provisória para outro usuário (confirmada com a senha de quem altera) */
export function NewPassword({ user: u, onClose }: { user: ApiUser | null; onClose: () => void }) {
  const { user } = useSession();
  const toast = useToast();
  const [password, setPassword] = useState("");
  const [mine, setMine] = useState("");
  const [msg, setMsg] = useState("");
  async function save() {
    if (!user?.master && !password) return setMsg("Digite a senha provisória.");
    if (password && isWeakPassword(password))
      return setMsg("Senha fraca: 8+ caracteres com maiúscula, minúscula, número e símbolo.");
    if (!mine) return setMsg("Confirme com a SUA senha.");
    try {
      const r = await usersService.newPassword<NewPasswordResult>(u?.id, {
        myPassword: mine,
        ...(password ? { password: password } : {}),
      });
      toast(r.password ? `Senha provisória: ${r.password}` : "Senha provisória definida.");
      setPassword("");
      setMine("");
      onClose();
    } catch (e) {
      setMsg(errorText(e));
    }
  }
  return (
    <Modal
      title={
        <>
          <i className="ti ti-key" /> Nova senha — {u?.login ?? ""}
        </>
      }
      subtitle="A pessoa troca a senha no próximo acesso."
      isOpen={!!u}
      onClose={onClose}
      width={420}
      footer={
        <>
          <button className="btn ghost" onClick={onClose}>
            Cancelar
          </button>
          <button className="btn pink" onClick={save}>
            <i className="ti ti-device-floppy" /> Definir
          </button>
        </>
      }
    >
      <Field
        label={user?.master ? "Senha provisória (em branco = o sistema gera)" : "Senha provisória"}
        style={{ marginBottom: 10 }}
      >
        <input
          type="password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          autoComplete="new-password"
        />
      </Field>
      <Field label="Sua senha (confirmação)" style={{ marginBottom: 6 }}>
        <input
          type="password"
          value={mine}
          onChange={(e) => setMine(e.target.value)}
          autoComplete="current-password"
        />
      </Field>
      <div
        role={msg ? "alert" : undefined}
        style={{ fontSize: 12.5, minHeight: 18, color: "var(--red-fg)", marginTop: 6 }}
      >
        {msg}
      </div>
    </Modal>
  );
}
