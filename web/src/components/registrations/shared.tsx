/* Peças comuns dos cadastros auxiliares (lista com pesquisa, cabeçalho do editor, hora HH:MM, erros por campo, quem usa) */
import { useCallback, useEffect, useState, type CSSProperties, type ReactNode } from "react";
import { ApiError } from "../../service/api";
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { download } from "../ppe/files";
import "../../assets/styles/registrations.css";
import { maskTime, normalizeTime } from "../../utils/registrations/rules";
import { listRegistrations } from "../../service/registrations";
export { hhmm, minutes } from "../../utils/registrations/rules";

/** evento da lista de apoio (EventDTO de GET /api/registrations/events) */
export interface EventItem {
  id: number;
  code: number | null;
  description: string;
  factor?: number | null;
}
let eventCache: Promise<EventItem[]> | null = null;
export function loadEvents(force = false) {
  if (force || !eventCache)
    eventCache = listRegistrations<EventItem[]>("events")
      .then((r) => (Array.isArray(r) ? r : []))
      .catch((e: unknown) => {
        eventCache = null;
        throw e;
      });
  return eventCache;
}
export function useEvents(force = false) {
  const [ev, setEv] = useState<EventItem[]>([]);
  useEffect(() => {
    loadEvents(force)
      .then(setEv)
      .catch(() => {});
  }, [force]);
  return ev;
}
export function EventSelect({
  value,
  onChange,
  events,
  empty = "— nenhum —",
  field,
  error,
}: {
  value: number | string | null | undefined;
  onChange: (v: number | null) => void;
  events: EventItem[];
  empty?: string;
  field?: string;
  error?: boolean;
}) {
  return (
    <select
      data-campo={field}
      className={error ? "erro" : undefined}
      value={value ? String(value) : ""}
      onChange={(e) => onChange(e.target.value ? Number(e.target.value) : null)}
    >
      <option value="">{empty}</option>
      {events.map((e) => (
        <option key={e.id} value={String(e.id)}>
          {e.code} – {e.description}
        </option>
      ))}
    </select>
  );
}
export const eventFactor = (ev: EventItem[], id: number | null | undefined) => {
  const e = ev.find((x) => x.id === id);
  return e && Number(e.factor) ? Number(e.factor).toFixed(2).replace(".", ",") : "";
};

/** campo HH:MM do painel antigo (input.hora): digita "0800" e vira "08:00" */
export function TimeInput({
  value,
  onChange,
  isLong,
  field,
  disabled,
  title,
  error,
}: {
  value: string | null | undefined;
  onChange: (v: string) => void;
  isLong?: boolean;
  field?: string;
  disabled?: boolean;
  title?: string;
  error?: boolean;
}) {
  const toast = useToast();
  const [invalid, setInvalid] = useState(false);
  return (
    <input
      className={"hora" + (invalid || error ? " erro" : "")}
      data-campo={field}
      inputMode="numeric"
      placeholder="__:__"
      maxLength={isLong ? 8 : 5}
      disabled={disabled}
      title={title}
      value={value ?? ""}
      onChange={(e) => onChange(maskTime(e.target.value, isLong))}
      onBlur={(e) => {
        const n = normalizeTime(e.target.value, isLong);
        if (n === null) {
          setInvalid(true);
          toast("Hora inválida: use HH:MM (ex.: 08:00)", "erro");
          return;
        }
        setInvalid(false);
        if (n !== e.target.value) onChange(n);
      }}
    />
  );
}

/* ---------- janela de confirmação/mensagem do painel antigo (.cad-dialog > .caixa) ---------- */
export function RegistrationDialog({
  title,
  icon,
  children,
  buttons,
  width,
  onClose,
}: {
  title: ReactNode;
  icon?: string;
  children: ReactNode;
  buttons: ReactNode;
  width?: number;
  onClose: () => void;
}) {
  return (
    <div
      className="cad-dialog aberto"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
      onKeyDown={(e) => {
        if (e.key === "Escape") onClose();
      }}
      role="dialog"
      aria-modal="true"
    >
      <div className="caixa" style={width ? { maxWidth: width } : undefined}>
        <h3>
          {icon ? <i className={"ti " + icon} /> : null} {title}
        </h3>
        {children}
        <div className="botoes">{buttons}</div>
      </div>
    </div>
  );
}

export interface Question {
  title: string;
  text: ReactNode;
  ok: string;
  danger?: boolean;
  icon?: string;
  action: () => void;
}
/** pergunta "Cancelar / OK" (mesma do confirmar() do painel antigo) */
export function QuestionDialog({ p, onClose }: { p: Question | null; onClose: () => void }) {
  if (!p) return null;
  return (
    <RegistrationDialog
      title={p.title}
      icon={p.icon ?? "ti-alert-triangle"}
      onClose={onClose}
      buttons={
        <>
          <button className="btn ghost" onClick={onClose}>
            Cancelar
          </button>
          <button
            className={"btn " + (p.danger ? "perigo" : "primary")}
            autoFocus
            onClick={() => {
              onClose();
              p.action();
            }}
          >
            {p.ok}
          </button>
        </>
      }
    >
      <p>{p.text}</p>
    </RegistrationDialog>
  );
}

/* ---------- alterações não salvas ---------- */
export function useDirty() {
  const [dirty, setDirty] = useState(false);
  useEffect(() => {
    if (!dirty) return;
    const f = (e: BeforeUnloadEvent) => e.preventDefault();
    window.addEventListener("beforeunload", f);
    return () => window.removeEventListener("beforeunload", f);
  }, [dirty]);
  const canLeave = useCallback(
    () =>
      !dirty ||
      window.confirm(
        "Você alterou dados e ainda não salvou. Se sair agora, as alterações serão perdidas. Sair sem salvar?",
      ),
    [dirty],
  );
  return { sujo: dirty, setSujo: setDirty, podeSair: canLeave };
}

/* ---------- erro da API com os campos a destacar: 422 details.fields ou as chaves do 400 INVALID_FIELDS ---------- */
export function useFieldErrors() {
  const [fields, setFields] = useState<Set<string>>(new Set());
  const [msg, setMsg] = useState("");
  const show = useCallback((e: unknown) => {
    const l = e instanceof ApiError ? fieldsOfError(e) : [];
    setFields(new Set(l));
    setMsg(errorText(e));
    setTimeout(() => {
      const el = l.length ? document.querySelector<HTMLElement>(`[data-campo="${l[0]}"]`) : null;
      el?.scrollIntoView({ behavior: "smooth", block: "center" });
    }, 50);
  }, []);
  const clear = useCallback(() => {
    setFields(new Set());
    setMsg("");
  }, []);
  const has = (c: string) => fields.has(c);
  const dialog = msg ? (
    <RegistrationDialog
      title="Não foi possível salvar"
      icon="ti-alert-circle"
      onClose={() => setMsg("")}
      buttons={
        <button className="btn primary" autoFocus onClick={() => setMsg("")}>
          Entendi
        </button>
      }
    >
      <p>{msg}</p>
    </RegistrationDialog>
  ) : null;
  return { mostrar: show, limpar: clear, tem: has, campos: fields, janela: dialog };
}

/* ---------- cabeçalho fixo do editor (.cad-head, Salvar sempre visível) ---------- */
export function EditorHeader({
  title,
  dirty,
  onBack,
  onSave,
  onDelete,
  saving,
  extra,
}: {
  title: string;
  dirty: boolean;
  onBack: () => void;
  onSave?: () => void;
  onDelete?: () => void;
  saving?: boolean;
  extra?: ReactNode;
}) {
  return (
    <div className={"cad-head" + (dirty ? " alterado" : "")}>
      <button
        className="voltar"
        onClick={onBack}
        title="Voltar para a lista"
        aria-label="Voltar para a lista"
      >
        <i className="ti ti-arrow-left" />
      </button>
      <h2>{title}</h2>
      <span className="sujo">
        <i className="ti ti-point-filled" /> alterações não salvas
      </span>
      {extra}
      {onSave && onDelete ? (
        <button className="btn ghost" onClick={onDelete} title="Excluir" aria-label="Excluir">
          <i className="ti ti-trash" />
        </button>
      ) : null}
      {onSave ? (
        <button className="btn primary" onClick={onSave} disabled={saving}>
          <i className="ti ti-device-floppy" /> {saving ? "Salvando…" : "Salvar"}
        </button>
      ) : null}
    </div>
  );
}

/** seção do editor (.cad-sec): título com ícone e, opcionalmente, um texto/ação à direita (.dir) */
export function Section({
  icon,
  title,
  dir,
  children,
  style,
}: {
  icon?: string;
  title?: ReactNode;
  dir?: ReactNode;
  children: ReactNode;
  style?: CSSProperties;
}) {
  return (
    <div className="cad-sec" style={style}>
      {title ? (
        <h3>
          {icon ? <i className={"ti " + icon} /> : null} {title}
          {dir ? <span className="dir">{dir}</span> : null}
        </h3>
      ) : null}
      {children}
    </div>
  );
}

/** aviso com ícone, como no painel antigo: .aviso (amarelo) ou .aviso.info (azul) */
export function RegistrationNotice({
  info,
  icon,
  style,
  children,
}: {
  info?: boolean;
  icon?: string;
  style?: CSSProperties;
  children: ReactNode;
}) {
  return (
    <div className={"aviso" + (info ? " info" : "")} style={style}>
      <i className={"ti " + (icon ?? (info ? "ti-info-circle" : "ti-alert-triangle"))} />
      <span>{children}</span>
    </div>
  );
}

/** rótulo com o asterisco vermelho dos obrigatórios */
export const Req = ({ t }: { t: string }) => (
  <>
    {t}
    <span className="req">*</span>
  </>
);

/** campos que a API apontou no erro (nomes do contrato novo, os mesmos do data-campo da tela) */
function fieldsOfError(e: ApiError): string[] {
  const f = e.details.fields;
  if (Array.isArray(f)) return f.map(String);
  return e.code === "INVALID_FIELDS" ? Object.keys(e.errors) : [];
}

/* ---------- número de pessoas: clique baixa a planilha (Folha, nome e CPF) de quem usa ---------- */
export function WhoUses({
  type,
  id,
  n,
}: {
  type: "company" | "schedule" | "roster" | "parameter";
  id: number;
  n?: number | null;
}) {
  const toast = useToast();
  if (!n) return <span className="tag">0</span>;
  return (
    <button
      type="button"
      className="tag azul tag-baixar"
      title={`Baixar a lista dos ${n} colaborador(es) ativos (Folha, nome e CPF)`}
      onClick={(e) => {
        e.stopPropagation();
        download(`/api/registrations/usedBy/${type}/${id}`, "colaboradores.csv").catch(
          (x: unknown) => toast(errorText(x), "erro"),
        );
      }}
    >
      <i className="ti ti-download" /> {n}
    </button>
  );
}

/* ---------- lista com pesquisa (.page-head + .filter-bar + .cad-lista) ---------- */
export function RegistrationList<T extends { id: number }>({
  title,
  sub,
  columns,
  items,
  row,
  action,
  empty,
  onNewItem,
  onOpen,
  error,
  extra,
}: {
  title: string;
  sub: string;
  columns: string[];
  items: T[] | null;
  row: (x: T) => ReactNode[];
  /** última coluna (.acoes); sem ela, mostra a setinha */
  action?: (x: T) => ReactNode;
  empty: ReactNode;
  onNewItem?: () => void;
  onOpen: (x: T) => void;
  error?: string;
  extra?: ReactNode;
}) {
  const [q, setQ] = useState("");
  const t = q.trim().toLowerCase();
  const visible = (items ?? [])
    .map((x) => ({ x, cel: row(x) }))
    .filter(({ x }) => !t || JSON.stringify(x).toLowerCase().includes(t));
  return (
    <>
      <PageHeader title={title} text={sub}>
        {extra}
        {onNewItem ? (
          <button className="btn primary" onClick={onNewItem}>
            <i className="ti ti-plus" /> Novo
          </button>
        ) : null}
      </PageHeader>
      <Notice text={error} />
      {items === null ? (
        error ? null : (
          <div className="empty-state">Carregando…</div>
        )
      ) : (
        <>
          <div className="filter-bar">
            <div className="f" style={{ flex: "1 1 280px" }}>
              <label htmlFor="cad-filtro">Pesquisar</label>
              <input
                id="cad-filtro"
                type="search"
                value={q}
                onChange={(e) => setQ(e.target.value)}
                placeholder="Código ou descrição…"
              />
            </div>
          </div>
          <div className="cad-lista">
            <table>
              <thead>
                <tr>
                  {columns.map((c, i) => (
                    <th key={i}>{c}</th>
                  ))}
                  <th />
                </tr>
              </thead>
              <tbody>
                {visible.map(({ x, cel: cell }) => (
                  <tr key={x.id} onClick={() => onOpen(x)}>
                    {cell.map((c, i) => (
                      <td key={i} className={i === 0 ? "cod" : undefined}>
                        {c}
                      </td>
                    ))}
                    <td className="acoes">
                      {action ? action(x) : <i className="ti ti-chevron-right" />}
                    </td>
                  </tr>
                ))}
                {!items.length ? (
                  <tr>
                    <td
                      colSpan={columns.length + 1}
                      className="muted"
                      style={{ textAlign: "center", padding: 30 }}
                    >
                      {empty}
                    </td>
                  </tr>
                ) : null}
              </tbody>
            </table>
          </div>
        </>
      )}
    </>
  );
}

/** próximo código livre */
export const nextCode = (l: Array<{ code: number | string | null }>) =>
  Math.max(0, ...l.map((x) => Number(x.code) || 0)) + 1;
