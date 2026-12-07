import { useEffect, useState } from "react";
import { tenantsService } from "../../service/tenants";
import { Field } from "../common/Field";
import { Modal } from "../common/Modal";
import { errorText } from "../../utils/format";
import type { Base } from "./types";

/* ---------- novo usuário numa base (senha em branco = gerada e mostrada uma vez) ---------- */
export function NewUser({ b, onClose }: { b: Base; onClose: (ok: boolean) => void }) {
  const [v, setV] = useState({ login: "", senha: "" });
  const [companyItems, setCompanyItems] = useState<Array<{
    id: number;
    code?: string | number | null;
    name: string;
  }> | null>(null);
  const [sel, setSel] = useState<Set<number>>(() => new Set());
  const [error, setError] = useState("");
  const [created, setCreated] = useState<{ login: string; password?: string | null } | null>(null);
  useEffect(() => {
    tenantsService
      .companies(b.id)
      .then((r) => setCompanyItems(r ?? []))
      .catch(() => setCompanyItems([]));
  }, [b.id]);
  async function ok() {
    const login = v.login.trim().toLowerCase();
    if (!login) {
      setError("Informe o login.");
      return;
    }
    try {
      const j = await tenantsService.createUser({
        login,
        tenant: b.id,
        master: false,
        companyIds: [...sel],
        ...(v.senha ? { password: v.senha } : {}),
      });

      setCreated(j);
    } catch (e) {
      setError(errorText(e));
    }
  }
  if (created) return <CreatedUser b={b} created={created} onClose={onClose} />;
  return (
    <Modal
      title={`Novo usuário — ${b.label}`}
      width={620}
      isOpen
      onClose={() => onClose(false)}
      footer={
        <>
          <button className="btn ghost" onClick={() => onClose(false)}>
            Cancelar
          </button>
          <button className="btn primary" onClick={ok}>
            Criar usuário
          </button>
        </>
      }
    >
      <div style={{ fontSize: 13.5, lineHeight: 1.5 }}>
        <div className="fgrid">
          <Field label="Login">
            <input
              value={v.login}
              autoFocus
              autoComplete="off"
              placeholder="ex.: rh.cliente"
              onChange={(e) => setV({ ...v, login: e.target.value })}
            />
          </Field>
          <Field label="Senha (em branco = gerar)">
            <input
              type="password"
              autoComplete="new-password"
              value={v.senha}
              placeholder="8+ com maiúscula, minúscula, número e símbolo"
              onChange={(e) => setV({ ...v, senha: e.target.value })}
            />
          </Field>
        </div>
        <div style={{ marginTop: 8 }}>
          {!companyItems ? (
            <small>Carregando empresas…</small>
          ) : (
            <small>
              Empresas liberadas (nenhuma marcada = <b>todas</b> as empresas da base):
            </small>
          )}
          {companyItems ? (
            <div className="adm-chks">
              {companyItems.length ? (
                companyItems.map((e) => (
                  <label key={e.id}>
                    <input
                      type="checkbox"
                      checked={sel.has(e.id)}
                      onChange={(x) =>
                        setSel((s) => {
                          const c = new Set(s);
                          if (x.target.checked) c.add(e.id);
                          else c.delete(e.id);
                          return c;
                        })
                      }
                    />{" "}
                    {e.code} – {e.name}
                  </label>
                ))
              ) : (
                <i>Base sem empresas.</i>
              )}
            </div>
          ) : null}
        </div>
        {error ? <div style={{ color: "var(--red-fg,#dc2626)", fontSize: 12.5 }}>{error}</div> : null}
      </div>
    </Modal>
  );
}

/** usuário criado: mostra o login e a senha gerada (uma vez só) */
function CreatedUser({
  b,
  created,
  onClose,
}: {
  b: Base;
  created: { login: string; password?: string | null };
  onClose: (ok: boolean) => void;
}) {
  return (
    <Modal
      title={`Usuário criado na base ${b.label}`}
      width={620}
      isOpen
      onClose={() => onClose(true)}
      footer={
        <button className="btn primary" onClick={() => onClose(true)}>
          Fechar
        </button>
      }
    >
      <p style={{ margin: 0 }}>
        Login: <b>{created.login}</b>
      </p>
      {created.password ? (
        <p style={{ margin: 0 }}>
          Senha: <b style={{ fontFamily: "monospace", fontSize: 16 }}>{created.password}</b>
          <br />
          <small style={{ color: "var(--text-muted-fg)" }}>
            Copie a senha agora: ela não será mostrada de novo.
          </small>
        </p>
      ) : (
        <p style={{ margin: 0 }}>Senha: a que você digitou.</p>
      )}
      <p style={{ margin: 0, color: "var(--text-muted-fg)" }}>
        A senha é provisória: no primeiro acesso o usuário cria a dele.
      </p>
    </Modal>
  );
}
