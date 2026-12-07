/* Bloco "Publicar para os colaboradores assinarem no app" das janelas de fechamento */
import { useState } from "react";
import { Field } from "../common/Field";
import type { Publish } from "./types";

const readDataUrl = (f: File) =>
  new Promise<string>((ok, error) => {
    const r = new FileReader();
    r.onload = () => ok(String(r.result));
    r.onerror = () => error(new Error("não foi possível ler " + f.name));
    r.readAsDataURL(f);
  });

export function usePublish() {
  const [timeCard, setTimeCard] = useState(true);
  const [files, setFiles] = useState<File[]>([]);
  const read = async (): Promise<Publish | null> => {
    const tooBig = files.find((f) => f.size > 15 * 1024 * 1024);
    if (tooBig) throw new Error(`O anexo ${tooBig.name} passa de 15 MB.`);
    const attachments = await Promise.all(
      files.map(async (f) => ({ name: f.name, base64: await readDataUrl(f) })),
    );
    return timeCard || attachments.length ? { timeCard, attachments } : null;
  };
  const block = (
    <div className="fp-pub">
      <b>
        <i className="ti ti-signature" /> Publicar para os colaboradores assinarem no app
      </b>
      <label className="ck">
        <input type="checkbox" checked={timeCard} onChange={(e) => setTimeCard(e.target.checked)} />{" "}
        Espelho de ponto do período de cada colaborador
      </label>
      <Field
        label="Anexar documentos (PDF, Word .docx, imagem ou HTML) — vão para os mesmos colaboradores"
        style={{ marginTop: 8 }}
      >
        <input
          type="file"
          multiple
          accept=".pdf,.docx,.jpg,.jpeg,.png,.html,.htm"
          style={{ height: "auto", padding: "6px 12px" }}
          onChange={(e) => setFiles([...(e.target.files ?? [])])}
        />
      </Field>
      <small>É publicado no fim do fechamento. Acompanhe em Publicações &gt; Documentos.</small>
    </div>
  );
  return { read, block };
}
