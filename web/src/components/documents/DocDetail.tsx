/* ================= DETALHE ================= */

import { useCallback, useEffect, useState } from "react";
import { useNavigate, useParams } from "react-router";
import { Notice } from "../common/Notice";
import { formatDateBr, errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { QuestionDialog, type Question } from "../timesheet/Dialogs";
import { PhotoSignature, Situation, Shell } from "./DocParts";
import { pct, dh } from "../../utils/documents/format";
import type { DocDetail as DocDetailApi } from "../../model/documents";
import { openFile, viewSigned, downloadSigned } from "./files";
import { archiveDocument, deleteDocument, getDocument } from "../../service/documents";

export function DocDetail() {
  const { id } = useParams();
  const toast = useToast();
  const navigate = useNavigate();
  const [d, setD] = useState<DocDetailApi | null>(null);
  const [error, setError] = useState("");
  const [question, setQuestion] = useState<Question | null>(null);
  useEffect(() => {
    getDocument<DocDetailApi>(String(id))
      .then(setD)
      .catch((e: unknown) => setError(errorText(e)));
  }, [id]);
  const failure = useCallback((e: unknown) => toast(errorText(e), "erro"), [toast]);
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
  const doc = d.document;
  const a = d.signatures ?? [];
  const ok = a.filter((x) => x.status === "signed").length;
  return (
    <Shell>
      <div className="doc-card">
        <div className="doc-det-cab">
          <button
            className="btn ghost sm"
            onClick={() => navigate("/documents/list")}
            aria-label="Voltar"
          >
            <i className="ti ti-arrow-left" />
          </button>
          <div style={{ flex: 1 }}>
            <h3>{doc.title}</h3>
            <small>
              {doc.type === "pdf" ? "PDF" : "HTML"} ·{" "}
              {doc.source === "closure" ? "Fechamento" : "Manual"}
              {doc.periodStart
                ? ` · período ${formatDateBr(doc.periodStart)} a ${formatDateBr(doc.periodEnd)}`
                : ""}{" "}
              · publicado {dh(doc.createdAt)}
              {doc.createdBy ? " por " + doc.createdBy : ""}
            </small>
          </div>
          <button
            className="btn ghost"
            onClick={() => openFile(`/api/documents/${id}/original`).catch(failure)}
          >
            <i className="ti ti-eye" /> Ver original
          </button>
          <button
            className="btn ghost"
            title="Some das listas e do app (não apaga nada)"
            onClick={() =>
              setQuestion({
                title: "Arquivar documento",
                text: "Arquivar este documento? Ele some das listas e do app (as assinaturas continuam guardadas).",
                ok: "Arquivar",
                action: () =>
                  archiveDocument(String(id))
                    .then(() => {
                      toast("Documento arquivado.");
                      navigate("/documents/list");
                    })
                    .catch(failure),
              })
            }
          >
            <i className="ti ti-archive" /> Arquivar
          </button>
          <button
            className="btn ghost"
            style={{ color: "#dc2626" }}
            disabled={ok > 0}
            title={
              ok
                ? "Já tem assinatura: as assinaturas são prova e ficam guardadas. Use Arquivar."
                : "Apaga o documento (ninguém assinou ainda)"
            }
            onClick={() =>
              setQuestion({
                title: "Excluir documento",
                text: `Excluir o documento "${doc.title}"? Ele sai das listas e do app e não dá para desfazer (ninguém assinou ainda). A exclusão fica no log do sistema.`,
                ok: "Excluir",
                danger: true,
                action: () =>
                  deleteDocument(String(id), doc.title)
                    .then(() => {
                      toast("Documento excluído.");
                      navigate("/documents/list");
                    })
                    .catch(failure),
              })
            }
          >
            <i className="ti ti-trash" /> Excluir
          </button>
        </div>
        <div className="doc-linha" style={{ margin: "12px 0 4px" }}>
          <span>
            {ok} de {a.length} assinaram
          </span>
          <div className="doc-prog">
            <i style={{ width: pct(ok, a.length) + "%" }} />
          </div>
          <b>{pct(ok, a.length)}%</b>
        </div>
      </div>
      <div className="doc-card">
        <table className="doc-tab">
          <thead>
            <tr>
              <th style={{ width: 64 }}>Foto</th>
              <th>Colaborador</th>
              <th>Situação</th>
              <th>Abriu</th>
              <th>Assinou</th>
              <th>Rosto</th>
              <th>Local</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {a.map((x) => (
              <tr key={x.signatureId}>
                <td>
                  {x.hasPhoto ? (
                    <PhotoSignature aid={x.signatureId} mini />
                  ) : (
                    <span className="doc-semfoto">
                      <i className="ti ti-user" />
                    </span>
                  )}
                </td>
                <td>
                  <b>{x.name}</b>
                  <small>crachá {x.badge}</small>
                </td>
                <td>
                  <Situation status={x.status} seen={x.seenAt} />
                </td>
                <td>{dh(x.seenAt) || "—"}</td>
                <td>
                  {dh(x.signedAt) || "—"}
                  {x.device ? <small>{x.device}</small> : null}
                </td>
                <td>{x.similarity != null ? Math.round(x.similarity) + "%" : "—"}</td>
                <td>
                  {x.geo ? (
                    <a
                      href={
                        "https://www.google.com/maps?q=" +
                        encodeURIComponent(x.geo.replace(/\s*\(.*$/, ""))
                      }
                      target="_blank"
                      rel="noopener noreferrer"
                      title={x.geo}
                    >
                      📍 mapa
                    </a>
                  ) : (
                    "—"
                  )}
                </td>
                <td style={{ whiteSpace: "nowrap" }}>
                  {x.status === "signed" ? (
                    <>
                      <button
                        className="btn ghost sm"
                        title="Ver assinado"
                        aria-label="Ver assinado"
                        onClick={() => viewSigned(x.signatureId).catch(failure)}
                      >
                        <i className="ti ti-file-check" />
                      </button>{" "}
                      <button
                        className="btn ghost sm"
                        title="Baixar"
                        aria-label="Baixar"
                        onClick={() => downloadSigned(x.signatureId).catch(failure)}
                      >
                        <i className="ti ti-download" />
                      </button>
                    </>
                  ) : null}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <QuestionDialog p={question} onClose={() => setQuestion(null)} />
    </Shell>
  );
}
