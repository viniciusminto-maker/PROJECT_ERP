/* ================= PAINEL ================= */

import { useEffect, useState } from "react";
import { useNavigate } from "react-router";
import { Notice } from "../common/Notice";
import { formatDateBr, errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { PhotoSignature, Progress, Shell } from "./DocParts";
import { pct, dh, keyOpens } from "../../utils/documents/format";
import type { DashboardApi } from "../../model/documents";
import { viewSigned } from "./files";
import { documentsPanel } from "../../service/documents";

export function DocDashboard() {
  const toast = useToast();
  const navigate = useNavigate();
  const [d, setD] = useState<DashboardApi | null>(null);
  const [error, setError] = useState("");
  const [days14] = useState(() =>
    Array.from({ length: 14 }, (_, i) => {
      const x = new Date();
      x.setDate(x.getDate() - 13 + i);
      return x.toISOString().slice(0, 10);
    }),
  );
  useEffect(() => {
    documentsPanel<DashboardApi>()
      .then(setD)
      .catch((e: unknown) => setError(errorText(e)));
  }, []);
  if (error)
    return (
      <Shell>
        <Notice text={error} />
      </Shell>
    );
  if (!d)
    return (
      <Shell>
        <div className="empty-state">Carregando…</div>
      </Shell>
    );
  const t = d.totals;
  const p = pct(t.signed, t.total);
  const byDay = new Map(d.days.map((x) => [x.day, x.count]));
  const max = Math.max(1, ...d.days.map((x) => x.count));
  return (
    <Shell>
      <div className="doc-kpis">
        <div className="doc-kpi">
          <i className="ti ti-files" />
          <div>
            <small>Documentos publicados</small>
            <b>{t.documents}</b>
          </div>
        </div>
        <div className="doc-kpi ok">
          <i className="ti ti-signature" />
          <div>
            <small>Assinaturas feitas</small>
            <b>{t.signed}</b>
            <em>{t.last7Days} nos últimos 7 dias</em>
          </div>
        </div>
        <div className="doc-kpi warn">
          <i className="ti ti-hourglass" />
          <div>
            <small>Pendentes</small>
            <b>{t.pending}</b>
            <em>
              {t.pendingPersons} colaborador(es) · {t.seen} já abriram
            </em>
          </div>
        </div>
        <div className="doc-kpi info">
          <i className="ti ti-face-id" />
          <div>
            <small>Semelhança facial média</small>
            <b>{t.averageSimilarity != null ? t.averageSimilarity + "%" : "—"}</b>
            <em>foto × rosto cadastrado</em>
          </div>
        </div>
      </div>
      <div className="doc-grid">
        <div className="doc-card">
          <h4>Assinado × pendente</h4>
          <div className="doc-rosca" style={{ ["--p" as string]: p }}>
            <div>
              <b>{p}%</b>
              <small>assinado</small>
            </div>
          </div>
          <div className="doc-leg">
            <span className="ok" /> Assinados {t.signed} <span className="warn" /> Pendentes{" "}
            {t.pending}
          </div>
        </div>
        <div className="doc-card">
          <h4>Assinaturas nos últimos 14 dias</h4>
          <div className="doc-barras">
            {days14.map((k) => {
              const n = byDay.get(k) ?? 0;
              return (
                <div key={k} title={`${formatDateBr(k)}: ${n}`}>
                  <i style={{ height: Math.round((n * 100) / max) + "%" }} />
                  <small>{k.slice(8, 10)}</small>
                </div>
              );
            })}
          </div>
        </div>
        <div className="doc-card">
          <h4>Por período (fechamentos)</h4>
          {d.byPeriod.length ? (
            d.byPeriod.map((x, i) => (
              <Progress
                key={i}
                a={x.signed}
                t={x.total}
                caption={`${formatDateBr(x.periodStart)} a ${formatDateBr(x.periodEnd)}`}
              />
            ))
          ) : (
            <div className="doc-vazio">Nenhum documento de fechamento ainda.</div>
          )}
        </div>
        <div className="doc-card">
          <h4>Documentos recentes</h4>
          {d.byDocument.length ? (
            d.byDocument.map((x) => {
              const handleOpen = () => navigate("/documents/" + x.id);
              return (
                <div
                  key={x.id}
                  className="doc-linha link"
                  role="link"
                  tabIndex={0}
                  onClick={handleOpen}
                  onKeyDown={keyOpens(handleOpen)}
                >
                  <span>{x.title}</span>
                  <div className="doc-prog">
                    <i style={{ width: pct(x.signed, x.total) + "%" }} />
                  </div>
                  <b>
                    {x.signed}/{x.total}
                  </b>
                </div>
              );
            })
          ) : (
            <div className="doc-vazio">Nada publicado ainda. Clique em "Publicar documento".</div>
          )}
        </div>
        <div className="doc-card">
          <h4>Quem mais tem pendência</h4>
          {d.pending.length ? (
            d.pending.map((x, i) => (
              <div key={i} className="doc-linha">
                <span>
                  {x.name} <small>· crachá {x.badge}</small>
                </span>
                <b className="warn">{x.pending}</b>
              </div>
            ))
          ) : (
            <div className="doc-vazio">Ninguém com pendência. 🎉</div>
          )}
        </div>
        <div className="doc-card">
          <h4>Últimas assinaturas</h4>
          {d.recent.length ? (
            d.recent.map((x) => (
              <div key={x.signatureId} className="doc-rec">
                <PhotoSignature aid={x.signatureId} />
                <div>
                  <b>{x.name}</b>
                  <small>{x.title}</small>
                  <small>
                    {dh(x.signedAt)}
                    {x.similarity != null ? " · rosto " + Math.round(x.similarity) + "%" : ""}
                  </small>
                </div>
                <button
                  className="btn ghost sm"
                  title="Ver assinado"
                  aria-label="Ver assinado"
                  onClick={() =>
                    viewSigned(x.signatureId).catch((e: unknown) => toast(errorText(e), "erro"))
                  }
                >
                  <i className="ti ti-file-check" />
                </button>
              </div>
            ))
          ) : (
            <div className="doc-vazio">Nenhuma assinatura ainda.</div>
          )}
        </div>
      </div>
    </Shell>
  );
}
