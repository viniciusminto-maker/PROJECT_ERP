import { errorText, formatDateBr } from "../../utils/format";
import { dateTimeText, REASONS, TENANT_STATUS } from "../../utils/tenants/format";
import { useToast } from "../common/Toast";
import { download } from "../ppe/files";
import type { Activation, Cancellation } from "./types";

/* ---------- lixeira (clientes cancelados) e ativações ---------- */
export function Trash({
  c,
  a,
  onActivate,
}: {
  c: Cancellation[];
  a: Activation[];
  onActivate: (x: Cancellation) => void;
}) {
  if (!c.length && !a.length) return null;
  return (
    <>
      {c.length ? <CancellationsList c={c} onActivate={onActivate} /> : null}
      {a.length ? <ActivationsList a={a} /> : null}
    </>
  );
}

/** lixeira: clientes cancelados */
function CancellationsList({
  c,
  onActivate,
}: {
  c: Cancellation[];
  onActivate: (x: Cancellation) => void;
}) {
  return (
    <>
      <h4 style={{ margin: "18px 0 8px" }}>
        <i className="ti ti-trash" /> Lixeira{" "}
        <small style={{ fontWeight: 400, color: "var(--text-muted-fg)" }}>clientes cancelados</small>
      </h4>
      <div className="rolagem">
        <table className="data-table">
          <thead>
            <tr>
              <th>Cliente</th>
              <th>Cancelado em</th>
              <th>Motivo</th>
              <th>Registrado por</th>
              <th>Situação</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {c.map((x) => {
              const s = TENANT_STATUS[x.status ?? ""] ?? ["", x.status ?? ""];
              return (
                <tr key={x.id}>
                  <td style={{ fontWeight: 600 }}>
                    {x.label}
                    <br />
                    <small style={{ color: "var(--text-muted-fg)" }}>{x.id}</small>
                  </td>
                  <td>{formatDateBr(x.date)}</td>
                  <td style={{ maxWidth: 320, fontSize: 12.5 }}>{x.reason}</td>
                  <td style={{ fontSize: 12 }}>
                    {x.by}
                    <br />
                    <small style={{ color: "var(--text-muted-fg)" }}>
                      {dateTimeText(x.registeredAt)}
                    </small>
                  </td>
                  <td>
                    <span className={"chip " + s[0]} title={x.result ?? ""}>
                      {s[1]}
                    </span>
                    {x.processedAt ? (
                      <>
                        <br />
                        <small style={{ color: "var(--text-muted-fg)" }}>
                          {dateTimeText(x.processedAt)}
                        </small>
                      </>
                    ) : null}
                  </td>
                  <td>
                    <button
                      className="btn ghost mini"
                      title="A base volta ao ar (com motivo e documentação)"
                      onClick={() => onActivate(x)}
                    >
                      <i className="ti ti-player-play" /> Ativar
                    </button>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
      <small style={{ color: "var(--text-muted-fg)" }}>
        O cancelamento só tira a base do ar: <b>nada é apagado</b>. Guardar em zip e descartar
        rosto, NR-1 e GPS são feitos à mão pelo responsável, no servidor (termo em
        docs/conformidade/TERMO-cancelamento-manual.md).
      </small>
    </>
  );
}

/** ativações: bases que voltaram ao ar */
function ActivationsList({ a }: { a: Activation[] }) {
  const toast = useToast();
  return (
    <>
      <h4 style={{ margin: "18px 0 8px" }}>
        <i className="ti ti-history" /> Ativações{" "}
        <small style={{ fontWeight: 400, color: "var(--text-muted-fg)" }}>
          bases que voltaram ao ar
        </small>
      </h4>
      <div className="rolagem">
        <table className="data-table">
          <thead>
            <tr>
              <th>Cliente</th>
              <th>Quando</th>
              <th>Por</th>
              <th>Motivo</th>
              <th>Documentação</th>
            </tr>
          </thead>
          <tbody>
            {a.map((x) => (
              <tr key={x.id}>
                <td style={{ fontWeight: 600 }}>{x.label}</td>
                <td style={{ fontSize: 12 }}>{dateTimeText(x.at)}</td>
                <td style={{ fontSize: 12 }}>{x.by}</td>
                <td>{REASONS[x.reason] ?? x.reason}</td>
                <td style={{ maxWidth: 340, fontSize: 12.5 }}>
                  {x.document}
                  {x.attachmentName ? (
                    <>
                      {" "}
                      <button
                        type="button"
                        className="link"
                        title="Baixar o anexo"
                        onClick={() =>
                          download(
                            `/api/admin/tenants/activations/${x.id}/attachment`,
                            x.attachmentName ?? "anexo",
                          ).catch((e: unknown) => toast(errorText(e), "erro"))
                        }
                      >
                        <i className="ti ti-paperclip" /> {x.attachmentName}
                      </button>
                    </>
                  ) : null}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}
