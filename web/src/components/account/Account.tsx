/*
 * Minha conta: trocar a senha (política NOR-GA-001: 8+ com maiúscula, minúscula, número e símbolo; vence em 90 dias;
 * não repete as 5 últimas) e o autenticador (2º fator). "obrigatoria": senha vencida/provisória — a API só libera isto.
 * Visual do painel atual: na página, um panel-card para cada; quando é obrigatório, a janela (.modal.open > .box) sem fechar.
 */
import { useEffect, useState, type CSSProperties, type FormEvent, type ReactNode } from "react";
import QRCode from "qrcode";
import * as auth from "../../service/auth";
import { useSession } from "../../hooks/useSession";
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";

const RULE =
  "Pelo menos 8 caracteres, com letra maiúscula, letra minúscula, número e símbolo (ex.: ! @ # $ %).";
export const isWeakPassword = (s: string) =>
  s.length < 8 ||
  !/\p{Lu}/u.test(s) ||
  !/\p{Ll}/u.test(s) ||
  !/\d/.test(s) ||
  !/[^\p{L}\d]/u.test(s);

const TITLE: CSSProperties = { margin: "0 0 4px", fontSize: 17 };
const TEXT: CSSProperties = { margin: "0 0 14px", color: "var(--text-muted-fg)", fontSize: 12.5 };
const SPACE: CSSProperties = { marginBottom: 10 };

/** mensagem de erro do formulário, como no painel atual (linha vermelha abaixo dos campos) */
const Msg = ({ text }: { text: string }) => (
  <div
    role={text ? "alert" : undefined}
    style={{ fontSize: 12.5, minHeight: 18, color: "var(--red-fg)" }}
  >
    {text}
  </div>
);

/** casca de cada formulário: panel-card na página; .box da janela quando é obrigatório */
function Frame({
  dialog,
  onSubmit,
  children,
  buttons,
}: {
  dialog: boolean;
  onSubmit: (e: FormEvent) => void;
  children: ReactNode;
  buttons: ReactNode;
}) {
  if (dialog)
    return (
      <div className="modal open">
        <form className="box" style={{ maxWidth: 420 }} onSubmit={onSubmit}>
          <div style={{ padding: "20px 22px 6px" }}>{children}</div>
          <div className="box-foot">{buttons}</div>
        </form>
      </div>
    );
  return (
    <form className="panel-card" onSubmit={onSubmit}>
      {children}
      <div style={{ display: "flex", gap: 8, justifyContent: "flex-end", marginTop: 6 }}>
        {buttons}
      </div>
    </form>
  );
}

export function Account({
  mandatory = false,
  mfaRequired = false,
}: {
  mandatory?: boolean;
  mfaRequired?: boolean;
}) {
  const { user, signOut } = useSession();
  if (mandatory) return <ChangePassword mandatory onExit={signOut} user={user?.username} />;
  if (mfaRequired) return <Authenticator isMandatory onExit={signOut} user={user?.username} />;
  return (
    <>
      <PageHeader
        title="Minha conta"
        text={`Usuário ${user?.username ?? ""} · ${user?.companyName ?? ""}`}
      />
      <div style={{ maxWidth: 460 }}>
        <ChangePassword mandatory={false} />
        <Authenticator isMandatory={false} />
      </div>
    </>
  );
}

function ChangePassword({
  mandatory,
  onExit,
  user,
}: {
  mandatory: boolean;
  onExit?: () => void;
  user?: string;
}) {
  const { reload } = useSession();
  const toast = useToast();
  const [current, setCurrent] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [newPasswordRepeat, setNewPasswordRepeat] = useState("");
  const [msg, setMsg] = useState("");

  async function save(e: FormEvent) {
    e.preventDefault();
    if (!current || !newPassword) return setMsg("Preencha a senha atual e a nova.");
    if (newPassword !== newPasswordRepeat)
      return setMsg("A repetição não confere com a nova senha.");
    if (isWeakPassword(newPassword)) return setMsg(RULE);
    try {
      const j = await auth.changePassword(current, newPassword);
      toast(j.message ?? "Senha trocada.");
      setCurrent("");
      setNewPassword("");
      setNewPasswordRepeat("");
      setMsg("");
      if (mandatory) await reload();
    } catch (er) {
      setMsg(errorText(er));
    }
  }

  return (
    <Frame
      dialog={mandatory}
      onSubmit={save}
      buttons={
        <>
          {onExit ? (
            <button type="button" className="btn ghost" onClick={onExit}>
              Sair
            </button>
          ) : null}
          <button className="btn pink" type="submit">
            <i className="ti ti-device-floppy" /> Salvar
          </button>
        </>
      }
    >
      <h3 style={TITLE}>
        <i className="ti ti-key" />{" "}
        {mandatory ? "Troque sua senha para continuar" : "Trocar minha senha"}
      </h3>
      {mandatory ? (
        <p style={{ margin: "0 0 8px", fontSize: 12.5 }}>
          Sua senha venceu (vale 90 dias) ou é provisória. {user}
        </p>
      ) : null}
      <p style={TEXT}>{RULE} Não pode repetir as 5 últimas.</p>
      <Field label="Senha atual" style={SPACE}>
        <input
          type="password"
          value={current}
          onChange={(e) => setCurrent(e.target.value)}
          autoComplete="current-password"
        />
      </Field>
      <Field label="Nova senha" style={SPACE}>
        <input
          type="password"
          value={newPassword}
          onChange={(e) => setNewPassword(e.target.value)}
          autoComplete="new-password"
        />
      </Field>
      <Field label="Repita a nova senha" style={{ marginBottom: 6 }}>
        <input
          type="password"
          value={newPasswordRepeat}
          onChange={(e) => setNewPasswordRepeat(e.target.value)}
          autoComplete="new-password"
        />
      </Field>
      <Msg text={msg} />
    </Frame>
  );
}

function Authenticator({
  isMandatory,
  onExit,
  user,
}: {
  isMandatory: boolean;
  onExit?: () => void;
  user?: string;
}) {
  const { reload } = useSession();
  const toast = useToast();
  const [active, setActive] = useState<boolean | null>(null);
  const [password, setPassword] = useState("");
  const [code, setCode] = useState("");
  const [qr, setQr] = useState<{ image: string; secret: string } | null>(null);
  const [msg, setMsg] = useState("");

  useEffect(() => {
    auth
      .mfaStatus()
      .then((m) => setActive(!!m.enabled))
      .catch((e) => setMsg(errorText(e)));
  }, []);

  async function proceed(e: FormEvent) {
    e.preventDefault();
    setMsg("");
    try {
      if (active) {
        const j = await auth.disableMfa(password, code);
        toast(j.message ?? "Autenticador desligado.");
        setActive(false);
      } else if (!qr) {
        const j = await auth.startMfa(password);
        setQr({
          image: await QRCode.toDataURL(j.uri, { width: 200, errorCorrectionLevel: "M" }),
          secret: j.secret.replace(/(.{4})/g, "$1 ").trim(),
        });
      } else {
        const j = await auth.activateMfa(code);
        toast(j.message ?? "Autenticador ligado.");
        setActive(true);
        setQr(null);
        if (isMandatory) await reload();
      }
      setPassword("");
      setCode("");
    } catch (er) {
      setMsg(errorText(er));
    }
  }

  return (
    <Frame
      dialog={isMandatory}
      onSubmit={proceed}
      buttons={
        <>
          {onExit ? (
            <button type="button" className="btn ghost" onClick={onExit}>
              Sair
            </button>
          ) : null}
          <button className="btn pink" type="submit" disabled={active === null}>
            {active ? (
              <>
                <i className="ti ti-shield-off" /> Desligar
              </>
            ) : qr ? (
              <>
                <i className="ti ti-check" /> Ligar
              </>
            ) : (
              <>
                <i className="ti ti-arrow-right" /> Continuar
              </>
            )}
          </button>
        </>
      }
    >
      <h3 style={TITLE}>
        <i className="ti ti-shield-lock" /> Autenticador (2 fatores)
      </h3>
      <p style={TEXT}>
        {active ? (
          "Ligado: o login pede a senha e o código de 6 dígitos do aplicativo."
        ) : (
          <>
            {isMandatory ? (
              <>
                <b>Obrigatório para o usuário administrador.</b>{" "}
              </>
            ) : null}
            Use um aplicativo autenticador no celular (Google Authenticator, Microsoft
            Authenticator, Authy…).
          </>
        )}
        {isMandatory && user ? " " + user : null}
      </p>
      {qr ? (
        <>
          <p style={{ fontSize: 12.5, margin: "0 0 8px" }}>
            1. No aplicativo, leia o QR (ou digite a chave).
          </p>
          <div style={{ display: "flex", justifyContent: "center", marginBottom: 8 }}>
            <img src={qr.image} alt="QR do autenticador" width={200} height={200} />
          </div>
          <div
            style={{
              fontFamily: "monospace",
              fontSize: 12,
              textAlign: "center",
              wordBreak: "break-all",
              marginBottom: 12,
            }}
          >
            {qr.secret}
          </div>
          <Field label="2. Código que aparece no aplicativo" style={SPACE}>
            <input
              value={code}
              onChange={(e) => setCode(e.target.value.replace(/\D/g, "").slice(0, 6))}
              inputMode="numeric"
              autoComplete="one-time-code"
            />
          </Field>
        </>
      ) : (
        <>
          <Field label="Sua senha" style={SPACE}>
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete="current-password"
            />
          </Field>
          {active ? (
            <Field label="Código do autenticador" style={SPACE}>
              <input
                value={code}
                onChange={(e) => setCode(e.target.value.replace(/\D/g, "").slice(0, 6))}
                inputMode="numeric"
                autoComplete="one-time-code"
              />
            </Field>
          ) : null}
        </>
      )}
      <Msg text={msg} />
    </Frame>
  );
}
