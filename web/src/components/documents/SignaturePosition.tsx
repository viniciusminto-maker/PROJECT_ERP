/* ---------- passo 2 (HTML): no fim ou no marcador ---------- */
import { useEffect, useRef, useState } from "react";
import type { PDFDocumentProxy } from "pdfjs-dist";
import { Notice } from "../common/Notice";
import { errorText } from "../../utils/format";
import type { Position } from "../../model/documents";

export function HtmlPosition({
  html,
  hasMarker,
  value,
  onChange,
}: {
  html: string;
  hasMarker: boolean;
  value: Position["html"];
  onChange: (v: Position["html"]) => void;
}) {
  const block =
    '<div style="border:2px dashed #14b8a6;border-radius:8px;padding:14px;color:#0f766e;text-align:center;margin:16px 0">✍ Assinatura do colaborador</div>';
  let h = html.split("{{ASSINATURA}}").join(value === "marker" ? block : "");
  if (value === "end") h += block;
  return (
    <>
      <div className="doc-pos-html">
        <label className="ck">
          <input type="radio" checked={value === "end"} onChange={() => onChange("end")} />{" "}
          <b>No fim do documento</b>
        </label>
        <label className="ck">
          <input
            type="radio"
            disabled={!hasMarker}
            checked={value === "marker"}
            onChange={() => onChange("marker")}
          />{" "}
          <span>
            <b>Onde está o marcador {"{{ASSINATURA}}"}</b>{" "}
            {hasMarker ? null : (
              <small>
                (o documento não tem o marcador — use "Marcar lugar da assinatura" no editor)
              </small>
            )}
          </span>
        </label>
      </div>
      <iframe
        className="doc-prev"
        sandbox=""
        title="Prévia do documento"
        srcDoc={`<style>body{font-family:Arial;padding:18px;font-size:13px}table{border-collapse:collapse}td,th{border:1px solid #ccc;padding:4px}img{max-width:100%}</style>${h}`}
      />
    </>
  );
}

/* ---------- passo 2 (PDF): mostra a página e deixa desenhar o retângulo da assinatura ---------- */
export function PdfPosition({
  base64,
  pos,
  setPos,
}: {
  base64: string;
  pos: Position;
  setPos: (p: Position) => void;
}) {
  const cv = useRef<HTMLCanvasElement>(null);
  const [pdf, setPdf] = useState<PDFDocumentProxy | null>(null);
  const [page, setPage] = useState(1);
  const [error, setError] = useState("");
  const start = useRef<{ x: number; y: number } | null>(null);
  const initialPage = useRef(pos.page); // o PDF abre uma vez, na página da posição salva
  useEffect(() => {
    let alive = true;
    (async () => {
      const pdfjs = await import("pdfjs-dist");
      const worker = (await import("pdfjs-dist/build/pdf.worker.min.mjs?url")).default;
      pdfjs.GlobalWorkerOptions.workerSrc = worker;
      const data = Uint8Array.from(atob(base64), (c) => c.charCodeAt(0));
      const doc = await pdfjs.getDocument({ data: data, isEvalSupported: false }).promise;
      if (!alive) return;
      setPdf(doc);
      const p0 = initialPage.current;
      setPage(p0 === -1 ? doc.numPages : Math.min(Math.max(1, p0), doc.numPages));
    })().catch((e: unknown) => alive && setError("Não foi possível abrir o PDF: " + errorText(e)));
    return () => {
      alive = false;
    };
  }, [base64]);
  useEffect(() => {
    if (!pdf || !cv.current) return;
    let alive = true;
    let task: { cancel: () => void } | null = null;
    pdf
      .getPage(page)
      .then((pg) => {
        if (!alive || !cv.current) return;
        const vp0 = pg.getViewport({ scale: 1 });
        const vp = pg.getViewport({ scale: Math.min(1.6, 760 / vp0.width) });
        const c = cv.current;
        c.width = vp.width;
        c.height = vp.height;
        c.style.width = vp.width + "px";
        const ctx = c.getContext("2d");
        if (!ctx) return;
        const t = pg.render({ canvasContext: ctx, viewport: vp });
        task = t;
        t.promise.catch(() => {});
      })
      .catch(() => {});
    return () => {
      alive = false;
      task?.cancel();
    };
  }, [pdf, page]);
  const n = pdf?.numPages ?? 1;
  const clock = (e: React.PointerEvent) => {
    const r = cv.current?.getBoundingClientRect();
    if (!r) return { x: 0, y: 0 };
    return {
      x: Math.max(0, Math.min(1, (e.clientX - r.left) / r.width)),
      y: Math.max(0, Math.min(1, (e.clientY - r.top) / r.height)),
    };
  };
  return (
    <>
      <div className="doc-pdf-barra">
        <button
          className="btn ghost sm"
          onClick={() => {
            const pg = Math.max(1, page - 1);
            setPage(pg);
            if (pos.page !== -1) setPos({ ...pos, page: pg });
          }}
          aria-label="Página anterior"
        >
          <i className="ti ti-chevron-left" />
        </button>
        <span>
          Página {page} de {n}
        </span>
        <button
          className="btn ghost sm"
          onClick={() => {
            const pg = Math.min(n, page + 1);
            setPage(pg);
            if (pos.page !== -1) setPos({ ...pos, page: pg });
          }}
          aria-label="Próxima página"
        >
          <i className="ti ti-chevron-right" />
        </button>
        <label className="ck" style={{ marginLeft: 14 }}>
          <input
            type="checkbox"
            checked={pos.page === -1}
            onChange={(e) => {
              setPos({ ...pos, page: e.target.checked ? -1 : page });
              if (e.target.checked) setPage(n);
            }}
          />{" "}
          Sempre na última página
        </label>
        <small style={{ marginLeft: "auto" }}>
          Arraste na página para desenhar onde a assinatura vai ficar
        </small>
      </div>
      <Notice text={error} />
      <div className="doc-pdf-area">
        <div
          className="doc-pdf-pag"
          onPointerDown={(e) => {
            e.currentTarget.setPointerCapture(e.pointerId);
            start.current = clock(e);
            e.preventDefault();
          }}
          onPointerMove={(e) => {
            const a = start.current;
            if (!a) return;
            const b = clock(e);
            setPos({
              ...pos,
              page: pos.page === -1 ? -1 : page,
              x: Math.min(a.x, b.x),
              y: Math.min(a.y, b.y),
              w: Math.max(0.08, Math.abs(b.x - a.x)),
              h: Math.max(0.035, Math.abs(b.y - a.y)),
            });
          }}
          onPointerUp={() => {
            start.current = null;
          }}
        >
          <canvas ref={cv} />
          {pdf ? (
            <div
              className="doc-box"
              style={{
                left: pos.x * 100 + "%",
                top: pos.y * 100 + "%",
                width: pos.w * 100 + "%",
                height: pos.h * 100 + "%",
              }}
            >
              <span>✍ Assinatura</span>
            </div>
          ) : (
            <div className="empty-state">Abrindo o PDF…</div>
          )}
        </div>
      </div>
    </>
  );
}
