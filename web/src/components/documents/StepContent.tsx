/* ---------- passo 1: título + arquivo ou editor ---------- */
import { useEffect, useRef, useState } from "react";
import { Field } from "../common/Field";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import type { Converted } from "../../model/documents";
import { readDataUrl } from "./files";
import { convertDocument } from "../../service/documents";

export function StepContent(p: {
  title: string;
  setTitle: (v: string) => void;
  description: string;
  setDescription: (v: string) => void;
  source: "arquivo" | "escrever";
  setSource: (v: "arquivo" | "escrever") => void;
  file: { nome: string; base64: string; conv: Converted } | null;
  onFile: (a: { nome: string; base64: string; conv: Converted }) => void;
  html: string;
  setHtml: (v: string) => void;
}) {
  const toast = useToast();
  const [msg, setMsg] = useState("");
  const [dragOver, setDragOver] = useState(false);
  const [viewHtml, setViewHtml] = useState(false);
  const editor = useRef<HTMLDivElement>(null);
  const initialHtml = useRef(p.html);
  useEffect(() => {
    if (editor.current && !viewHtml) editor.current.innerHTML = initialHtml.current;
  }, [viewHtml, p.source]);
  async function pick(f: File | undefined) {
    if (!f) return;
    if (f.size > 15 * 1024 * 1024) return setMsg("O arquivo passa de 15 MB.");
    setMsg("Lendo o arquivo…");
    try {
      const base64 = await readDataUrl(f);
      const converted = await convertDocument<Converted>(f.name, base64);
      p.onFile({ nome: f.name, base64, conv: converted });
      setMsg("");
    } catch (e) {
      setMsg(errorText(e));
      toast(errorText(e), "erro");
    }
  }
  const cmd = (c: string, arg?: string) => {
    // execCommand: o editor de texto simples do painel atual (negrito, títulos, listas)
    document.execCommand(c, false, arg);
    const h = editor.current?.innerHTML ?? "";
    initialHtml.current = h;
    p.setHtml(h);
    editor.current?.focus();
  };
  return (
    <>
      <div className="fgrid">
        <Field label="Título *" style={{ gridColumn: "1/-1" }}>
          <input
            value={p.title}
            onChange={(e) => p.setTitle(e.target.value)}
            placeholder="Ex.: Aviso de férias coletivas"
          />
        </Field>
        <Field label="Descrição (aparece para o colaborador)" style={{ gridColumn: "1/-1" }}>
          <input
            value={p.description}
            onChange={(e) => p.setDescription(e.target.value)}
            placeholder="Opcional"
          />
        </Field>
      </div>
      <div className="doc-fonte">
        <button
          type="button"
          className={p.source === "arquivo" ? "ativo" : ""}
          onClick={() => p.setSource("arquivo")}
        >
          <i className="ti ti-upload" />
          <b>Enviar arquivo</b>
          <small>PDF, Word (.docx), JPG, PNG ou HTML</small>
        </button>
        <button
          type="button"
          className={p.source === "escrever" ? "ativo" : ""}
          onClick={() => p.setSource("escrever")}
        >
          <i className="ti ti-edit" />
          <b>Escrever o documento</b>
          <small>Editor de texto ou HTML</small>
        </button>
      </div>
      {p.source === "arquivo" ? (
        <label
          className={"doc-drop" + (dragOver ? " sobre" : "")}
          onDragOver={(e) => {
            e.preventDefault();
            setDragOver(true);
          }}
          onDragLeave={() => setDragOver(false)}
          onDrop={(e) => {
            e.preventDefault();
            setDragOver(false);
            void pick(e.dataTransfer.files[0]);
          }}
        >
          <input
            type="file"
            accept=".pdf,.docx,.doc,.jpg,.jpeg,.png,.html,.htm"
            hidden
            onChange={(e) => {
              void pick(e.target.files?.[0]);
              e.target.value = "";
            }}
          />
          <i className="ti ti-cloud-upload" />
          <b>{p.file ? p.file.nome : "Clique ou arraste o arquivo aqui"}</b>
          <small>
            {msg ||
              (p.file
                ? p.file.conv.type === "pdf"
                  ? "Pronto: será mostrado como PDF"
                  : "Pronto: convertido para texto (HTML)"
                : "Até 15 MB")}
          </small>
        </label>
      ) : (
        <>
          <div className="doc-edit-barra">
            <button
              type="button"
              onMouseDown={(e) => e.preventDefault()}
              onClick={() => cmd("bold")}
              title="Negrito"
              aria-label="Negrito"
            >
              <i className="ti ti-bold" />
            </button>
            <button
              type="button"
              onMouseDown={(e) => e.preventDefault()}
              onClick={() => cmd("italic")}
              title="Itálico"
              aria-label="Itálico"
            >
              <i className="ti ti-italic" />
            </button>
            <button
              type="button"
              onMouseDown={(e) => e.preventDefault()}
              onClick={() => cmd("underline")}
              title="Sublinhado"
              aria-label="Sublinhado"
            >
              <i className="ti ti-underline" />
            </button>
            <button
              type="button"
              onMouseDown={(e) => e.preventDefault()}
              onClick={() => cmd("formatBlock", "h2")}
              title="Título"
              aria-label="Título"
            >
              <i className="ti ti-h-2" />
            </button>
            <button
              type="button"
              onMouseDown={(e) => e.preventDefault()}
              onClick={() => cmd("formatBlock", "p")}
              title="Parágrafo"
              aria-label="Parágrafo"
            >
              <i className="ti ti-pilcrow" />
            </button>
            <button
              type="button"
              onMouseDown={(e) => e.preventDefault()}
              onClick={() => cmd("insertUnorderedList")}
              title="Lista"
              aria-label="Lista"
            >
              <i className="ti ti-list" />
            </button>
            <button
              type="button"
              onMouseDown={(e) => e.preventDefault()}
              onClick={() => cmd("justifyCenter")}
              title="Centralizar"
              aria-label="Centralizar"
            >
              <i className="ti ti-align-center" />
            </button>
            <button
              type="button"
              onMouseDown={(e) => e.preventDefault()}
              onClick={() => {
                editor.current?.focus();
                cmd("insertText", "{{ASSINATURA}}");
              }}
              title="Onde a assinatura vai aparecer"
            >
              <i className="ti ti-signature" /> Marcar lugar da assinatura
            </button>
            <span style={{ flex: 1 }} />
            <button
              type="button"
              onClick={() => {
                if (viewHtml) initialHtml.current = p.html;
                setViewHtml(!viewHtml);
              }}
              title="Escrever ou colar HTML"
            >
              <i className="ti ti-code" /> {viewHtml ? "Editor" : "HTML"}
            </button>
          </div>
          {viewHtml ? (
            <textarea
              className="doc-html"
              spellCheck={false}
              value={p.html}
              onChange={(e) => p.setHtml(e.target.value)}
            />
          ) : (
            <div
              ref={editor}
              className="doc-editor"
              contentEditable
              suppressContentEditableWarning
              onInput={(e) => {
                const h = e.currentTarget.innerHTML;
                initialHtml.current = h;
                p.setHtml(h);
              }}
            />
          )}
        </>
      )}
    </>
  );
}
