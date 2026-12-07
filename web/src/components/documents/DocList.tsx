/* ================= LISTA ================= */

import { useEffect, useState } from "react";
import { useNavigate } from "react-router";
import { Notice } from "../common/Notice";
import { formatDateBr, errorText } from "../../utils/format";
import { Progress, Shell } from "./DocParts";
import { dh, keyOpens } from "../../utils/documents/format";
import type { DocItem } from "../../model/documents";
import { listDocuments } from "../../service/documents";

export function DocList() {
  const navigate = useNavigate();
  const [l, setL] = useState<DocItem[] | null>(null);
  const [error, setError] = useState("");
  useEffect(() => {
    listDocuments<DocItem[]>()
      .then((r) => setL(Array.isArray(r) ? r : []))
      .catch((e: unknown) => setError(errorText(e)));
  }, []);
  return (
    <Shell>
      <Notice text={error} />
      {l ? (
        l.length ? (
          <div className="doc-card">
            <table className="doc-tab">
              <thead>
                <tr>
                  <th>Documento</th>
                  <th>Origem</th>
                  <th>Período</th>
                  <th>Publicado</th>
                  <th style={{ width: 220 }}>Assinaturas</th>
                </tr>
              </thead>
              <tbody>
                {l.map((x) => {
                  const handleOpen = () => navigate("/documents/" + x.id);
                  return (
                    <tr
                      key={x.id}
                      className="link"
                      tabIndex={0}
                      onClick={handleOpen}
                      onKeyDown={keyOpens(handleOpen)}
                    >
                      <td>
                        <b>{x.title}</b>
                        <small>
                          {x.type === "pdf" ? "PDF" : "HTML"}
                          {x.description ? " · " + x.description : ""}
                        </small>
                      </td>
                      <td>
                        {x.source === "closure" ? (
                          <span className="tag azul">Fechamento</span>
                        ) : (
                          <span className="tag">Manual</span>
                        )}
                      </td>
                      <td>
                        {x.periodStart
                          ? `${formatDateBr(x.periodStart)} a ${formatDateBr(x.periodEnd)}`
                          : "—"}
                      </td>
                      <td>
                        {dh(x.createdAt)}
                        <small>{x.createdBy}</small>
                      </td>
                      <td>
                        <Progress a={x.signed} t={x.total} />
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        ) : (
          <div className="doc-card">
            <div className="doc-vazio">
              Nenhum documento publicado. Clique em "Publicar documento".
            </div>
          </div>
        )
      ) : !error ? (
        <div className="empty-state">Carregando…</div>
      ) : null}
    </Shell>
  );
}
