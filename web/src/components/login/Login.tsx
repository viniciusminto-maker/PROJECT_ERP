/*
 * Entrar no painel (usuário, senha e, com o autenticador ligado, o código de 6 dígitos).
 * Tela escura, SEM imagem, dividida em duas: a apresentação à esquerda (só CSS) e a caixa de login à direita — login.css.
 */
import { useState, type FormEvent } from "react";
import { useSession } from "../../hooks/useSession";
import { errorText } from "../../utils/format";
import "../../assets/styles/login.css";

// nome da empresa do ambiente: config.js do ambiente (environments/<env>/config.js, carregado no index.html)
const companyName =
  (window as unknown as { APP_CONFIG?: { NOME_EMPRESA?: string } }).APP_CONFIG?.NOME_EMPRESA ||
  "Gestão";

export function Login() {
  const { signIn } = useSession();
  const [user, setUser] = useState("");
  const [password, setPassword] = useState("");
  const [code, setCode] = useState("");
  const [asksCode, setAsksCode] = useState(false);
  const [msg, setMsg] = useState("");
  const [busy, setBusy] = useState(false);

  async function send(e: FormEvent) {
    e.preventDefault();
    if (!user.trim() || !password) return setMsg("Informe usuário e senha.");
    setBusy(true);
    setMsg("");
    try {
      if ((await signIn(user, password, asksCode ? code : undefined)) === "mfa") {
        setAsksCode(true);
        setMsg("Digite o código de 6 dígitos do aplicativo autenticador.");
      }
    } catch (er) {
      setMsg(errorText(er));
    } finally {
      setBusy(false);
    }
  }

  const info = asksCode && msg.startsWith("Digite");
  return (
    <div className="login-screen entrada-dark">
      <div className="ld-palco">
        {/* lado esquerdo: apresentação (só CSS, sem imagem) */}
        <section className="ld-hero">
          <div className="ld-aurora" aria-hidden="true" />
          <div className="ld-grade" aria-hidden="true" />
          <div className="ld-relogio" aria-hidden="true" />
          <div className="ld-hero-texto">
            <div className="ld-selo">
              <span className="ld-marca">
                <i className="ti ti-clock-hour-4" />
              </span>
              PROJECT_ERP
            </div>
            <h1>
              Gestão de ponto, <em>do registro ao fechamento</em>.
            </h1>
            <p>Marcação, tratamento, banco de horas, relatórios e EPI em um só painel.</p>
            <ul className="ld-pontos">
              <li>
                <i className="ti ti-face-id" /> Registro por reconhecimento facial
              </li>
              <li>
                <i className="ti ti-calendar-stats" /> Tratamento e fechamento do período
              </li>
              <li>
                <i className="ti ti-shield-check" /> Arquivos fiscais da Portaria 671
              </li>
            </ul>
          </div>
        </section>

        {/* lado direito: a caixa de login */}
        <div className="ld-lado">
          <form className="login-card" onSubmit={send}>
            <div className="lg-top">
              <div className="ld-marca" aria-hidden="true">
                <i className="ti ti-clock-hour-4" />
              </div>
              <div>
                <h3>PROJECT_ERP</h3>
                <p>{companyName} · Acesso restrito</p>
              </div>
            </div>
            <label htmlFor="login-user">Usuário</label>
            <input
              id="login-user"
              value={user}
              onChange={(e) => setUser(e.target.value)}
              autoComplete="username"
              autoFocus
            />
            <label htmlFor="login-pass">Senha</label>
            <input
              id="login-pass"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete="current-password"
            />
            {asksCode ? (
              <div id="login-mfa">
                <label htmlFor="login-codigo">Código do autenticador</label>
                <input
                  id="login-codigo"
                  value={code}
                  onChange={(e) => setCode(e.target.value.replace(/\D/g, "").slice(0, 6))}
                  inputMode="numeric"
                  autoComplete="one-time-code"
                  placeholder="6 dígitos"
                  maxLength={6}
                  autoFocus
                />
              </div>
            ) : null}
            {msg ? (
              <div
                id="login-err"
                className={"login-err" + (info ? " info" : "")}
                role={info ? "status" : "alert"}
              >
                {msg}
              </div>
            ) : null}
            <button
              id="login-btn"
              className="btn pink"
              disabled={busy}
              type="submit"
              style={{ width: "100%", height: 46, fontSize: 14 }}
            >
              <i className="ti ti-login" /> {busy ? "Entrando…" : "Entrar"}
          </button>
          </form>
          <p className="ld-rodape">
            <i className="ti ti-shield-lock" /> Software de ponto
          </p>
        </div>
      </div>
    </div>
  );
}
