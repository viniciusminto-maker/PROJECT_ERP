/* ================= BUSCAR E BAIXAR EM LOTE ================= */

import { Notice } from "../common/Notice";
import { Field } from "../common/Field";
import { formatDateBr, errorText } from "../../utils/format";
import { FILTER0, useDocSearch } from "./useDocSearch";
import { dh } from "../../utils/documents/format";
import { viewSigned, downloadSigned } from "./files";
import { Situation, Shell } from "./DocParts";

export function DocSearch() {
  const {
    toast,
    options,
    f,
    setF,
    res,
    sel,
    setSel,
    pendingItem,
    setPendingItem,
    searching,
    downloading,
    error,
    doSearch,
    batch,
  } = useDocSearch();
  const it = res.itens ?? [];
  const everyone = it.length > 0 && it.every((x) => sel.has(x.signatureId));
  const sl = (
    k: "companyId" | "departmentId" | "jobTitleId",
    l: Array<{ id: number; name: string }> | undefined,
    t: string,
  ) => (
    <select value={f[k]} onChange={(e) => setF({ ...f, [k]: e.target.value })}>
      <option value="">{t}</option>
      {(l ?? []).map((x) => (
        <option key={x.id} value={String(x.id)}>
          {x.name}
        </option>
      ))}
    </select>
  );
  const enter = (e: React.KeyboardEvent) => e.key === "Enter" && void doSearch(f);
  return (
    <Shell>
      <div className="doc-card">
        <div className="fgrid doc-busca-f">
          <Field label="Colaborador">
            <input
              value={f.person}
              onChange={(e) => setF({ ...f, person: e.target.value })}
              onKeyDown={enter}
              placeholder="Nome ou crachá"
            />
          </Field>
          <Field label="Empresa">{sl("companyId", options?.companies, "Todas")}</Field>
          <Field label="Departamento">{sl("departmentId", options?.departments, "Todos")}</Field>
          <Field label="Cargo">{sl("jobTitleId", options?.jobTitles, "Todos")}</Field>
          <Field label="Documento">
            <input
              value={f.document}
              onChange={(e) => setF({ ...f, document: e.target.value })}
              onKeyDown={enter}
              placeholder="Título (ex.: espelho)"
            />
          </Field>
          <Field label="Situação">
            <select value={f.status} onChange={(e) => setF({ ...f, status: e.target.value })}>
              <option value="">Todas</option>
              <option value="signed">Assinados</option>
              <option value="pending">Pendentes</option>
            </select>
          </Field>
          <Field label="Origem">
            <select value={f.source} onChange={(e) => setF({ ...f, source: e.target.value })}>
              <option value="">Todas</option>
              <option value="closure">Fechamento</option>
              <option value="manual">Manual</option>
            </select>
          </Field>
          <Field label="Período de">
            <input
              type="date"
              value={f.from}
              onChange={(e) => setF({ ...f, from: e.target.value })}
            />
          </Field>
          <Field label="até">
            <input type="date" value={f.to} onChange={(e) => setF({ ...f, to: e.target.value })} />
          </Field>
          <div className="f doc-busca-bt">
            <button className="btn primary" onClick={() => void doSearch(f)} disabled={searching}>
              <i className="ti ti-search" /> {searching ? "Buscando…" : "Buscar"}
            </button>
            <button
              className="btn ghost"
              onClick={() => {
                setF({ ...FILTER0 });
                setSel(new Set());
                void doSearch({ ...FILTER0 });
              }}
            >
              Limpar
            </button>
          </div>
        </div>
      </div>
      <div className="doc-card">
        <div className="doc-busca-acoes">
          <span>
            <b>
              {it.length}
              {res.mais ? "+" : ""}
            </b>{" "}
            resultado(s) · {it.filter((x) => x.status === "signed").length} assinado(s) ·{" "}
            <b>{sel.size}</b> selecionado(s)
          </span>
          <label className="ck">
            <input
              type="checkbox"
              checked={pendingItem}
              onChange={(e) => setPendingItem(e.target.checked)}
            />{" "}
            Incluir pendentes (original sem assinatura)
          </label>
          <button
            className="btn ghost sm"
            onClick={() => setSel(everyone ? new Set() : new Set(it.map((x) => x.signatureId)))}
          >
            <i className="ti ti-checks" /> {everyone ? "Desmarcar todos" : "Marcar todos"}
          </button>
          <button
            className="btn primary sm"
            disabled={!sel.size || downloading}
            onClick={() => void batch({ signatureIds: [...sel] })}
          >
            <i className="ti ti-download" /> Baixar selecionados{sel.size ? ` (${sel.size})` : ""}
          </button>
          <button
            className="btn ghost sm"
            disabled={downloading}
            onClick={() => void batch({ filter: { ...f } })}
          >
            <i className="ti ti-file-zip" /> Baixar tudo do filtro
          </button>
        </div>
        <Notice text={error} />
        {res.itens === null ? (
          <div className="doc-vazio">
            {searching ? "Buscando…" : "Use os filtros e clique em Buscar."}
          </div>
        ) : it.length ? (
          <>
            <table className="doc-tab">
              <thead>
                <tr>
                  <th style={{ width: 30 }}>
                    <input
                      type="checkbox"
                      aria-label="Marcar todos"
                      checked={everyone}
                      onChange={(e) =>
                        setSel(e.target.checked ? new Set(it.map((x) => x.signatureId)) : new Set())
                      }
                    />
                  </th>
                  <th>Colaborador</th>
                  <th>Empresa / departamento</th>
                  <th>Documento</th>
                  <th>Período</th>
                  <th>Situação</th>
                  <th>Assinado em</th>
                  <th>Rosto</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {it.map((x) => (
                  <tr key={x.signatureId}>
                    <td>
                      <input
                        type="checkbox"
                        aria-label={"Selecionar " + x.name}
                        checked={sel.has(x.signatureId)}
                        onChange={(e) =>
                          setSel((s) => {
                            const k = new Set(s);
                            if (e.target.checked) k.add(x.signatureId);
                            else k.delete(x.signatureId);
                            return k;
                          })
                        }
                      />
                    </td>
                    <td>
                      <b>{x.name}</b>
                      <small>
                        crachá {x.badge}
                        {x.jobTitle ? " · " + x.jobTitle : ""}
                      </small>
                    </td>
                    <td>
                      {x.company || "—"}
                      <small>{x.department}</small>
                    </td>
                    <td>
                      {x.title}
                      <small>
                        {x.source === "closure" ? "Fechamento" : "Manual"} ·{" "}
                        {x.type === "pdf" ? "PDF" : "HTML"}
                      </small>
                    </td>
                    <td>
                      {x.periodStart
                        ? `${formatDateBr(x.periodStart)} a ${formatDateBr(x.periodEnd)}`
                        : "—"}
                    </td>
                    <td>
                      <Situation status={x.status} seen={x.seenAt} short />
                    </td>
                    <td>{dh(x.signedAt) || "—"}</td>
                    <td>{x.similarity != null ? Math.round(x.similarity) + "%" : "—"}</td>
                    <td style={{ whiteSpace: "nowrap" }}>
                      <button
                        className="btn ghost sm"
                        title="Ver"
                        aria-label="Ver"
                        onClick={() =>
                          viewSigned(x.signatureId).catch((e: unknown) =>
                            toast(errorText(e), "erro"),
                          )
                        }
                      >
                        <i className="ti ti-eye" />
                      </button>{" "}
                      <button
                        className="btn ghost sm"
                        title="Baixar"
                        aria-label="Baixar"
                        onClick={() =>
                          downloadSigned(x.signatureId).catch((e: unknown) =>
                            toast(errorText(e), "erro"),
                          )
                        }
                      >
                        <i className="ti ti-download" />
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {res.mais ? (
              <div className="doc-vazio">
                Mostrando os 3.000 primeiros: filtre mais para ver o resto.
              </div>
            ) : null}
          </>
        ) : (
          <div className="doc-vazio">Nada encontrado com esses filtros.</div>
        )}
      </div>
    </Shell>
  );
}
