/* Estado do assistente de publicação (conteúdo, posição da assinatura, colaboradores) e o envio */
import { useState } from "react";
import { useNavigate } from "react-router";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import type { Converted, Position, PublishResult } from "../../model/documents";
import { publishDocument } from "../../service/documents";

const INITIAL_HTML =
  "<h2>Título do documento</h2><p>Escreva aqui o texto do documento.</p><p>{{ASSINATURA}}</p>";

/** os 3 passos da publicação: validação de cada passo e o POST /api/documents */
export function usePublishDocument() {
  const toast = useToast();
  const navigate = useNavigate();
  const [step, setStep] = useState(0);
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [source, setSource] = useState<"arquivo" | "escrever">("arquivo");
  const [file, setFile] = useState<{ nome: string; base64: string; conv: Converted } | null>(null);
  const [html, setHtml] = useState(INITIAL_HTML);
  const [pos, setPos] = useState<Position>({
    page: -1,
    x: 0.55,
    y: 0.84,
    w: 0.38,
    h: 0.09,
    html: "end",
  });
  const [choseHtml, setChoseHtml] = useState(false);
  const [persons, setPersons] = useState<Set<number>>(new Set());
  const [sending, setSending] = useState(false);

  const type: "pdf" | "html" = source === "escrever" ? "html" : (file?.conv.type ?? "html");
  const htmlContent = source === "escrever" ? html : (file?.conv.html ?? "");
  const hasMarker = htmlContent.includes("{{ASSINATURA}}");
  const posHtml: Position["html"] = !choseHtml && hasMarker ? "marker" : pos.html;

  function next() {
    if (step === 0) {
      if (!title.trim()) return toast("Informe o título do documento.", "erro");
      if (source === "arquivo" && !file) return toast("Envie o arquivo do documento.", "erro");
      if (source === "escrever" && !html.replace(/<[^>]+>/g, "").trim())
        return toast("Escreva o conteúdo do documento.", "erro");
    }
    setStep(step + 1);
  }
  async function publish() {
    if (!persons.size) return toast("Escolha pelo menos um colaborador.", "erro");
    setSending(true);
    try {
      const body: Record<string, unknown> = {
        title: title,
        description: description,
        personIds: [...persons],
        position: { ...pos, html: posHtml },
      };
      if (source === "escrever") body.html = html;
      else {
        body.fileName = file?.nome;
        body.base64 = file?.base64;
      }
      const j = await publishDocument<PublishResult>(body);
      toast(j.message ?? "Documento publicado.");
      navigate("/documents/" + j.id, { replace: true });
    } catch (e) {
      toast(errorText(e), "erro");
      setSending(false);
    }
  }
  return {
    navigate,
    step,
    setStep,
    title,
    setTitle,
    description,
    setDescription,
    source,
    setSource,
    file,
    setFile,
    html,
    setHtml,
    pos,
    setPos,
    setChoseHtml,
    persons,
    setPersons,
    sending,
    type,
    htmlContent,
    hasMarker,
    posHtml,
    next,
    publish,
  };
}
