import { useEffect, useRef, useState } from "react";
import { tenantsService } from "../../service/tenants";
import { errorText } from "../../utils/format";
import { slug } from "../../utils/tenants/format";
import { useToast } from "../common/Toast";
import type { Question } from "../timesheet/Dialogs";
import type { Job } from "./types";
import { useOrigins } from "./useOrigins";

/** formulário da nova base: campos, criação e acompanhamento do processamento */
export function useNewTenant(onCreatedItem: () => void, setQuestion: (p: Question) => void) {
  const toast = useToast();
  const [v, setV] = useState({
    label: "",
    id: "",
    schema: "",
    conteudo: "exemplo",
    servidor: "",
    origem: "",
  });
  const [wasEdited, setWasEdited] = useState({ id: false, schema: false });
  const { orig, search: doSearch } = useOrigins();
  const [job, setJob] = useState<Job | null>(null);
  const [error, setError] = useState("");
  const [running, setRunning] = useState(false);
  const [created, setCreated] = useState<{ id: string; label: string } | null>(null);
  const end = useRef(onCreatedItem);
  useEffect(() => {
    end.current = onCreatedItem;
  }, [onCreatedItem]);

  function changeLabel(label: string) {
    const id = wasEdited.id ? v.id : slug(label);
    setV({ ...v, label, id, schema: wasEdited.schema ? v.schema : ("projecterp_" + id).slice(0, 30) });
  }
  function changeId(id: string) {
    setWasEdited({ ...wasEdited, id: true });
    setV({ ...v, id, schema: wasEdited.schema ? v.schema : ("projecterp_" + id).slice(0, 30) });
  }
  function changeContent(content: string) {
    setV({ ...v, conteudo: content });
    if (content === "saturno" && !orig.sources.length && !orig.loading)
      void doSearch(v.servidor.trim());
  }
  function create() {
    const body: Record<string, unknown> = {
      label: v.label.trim(),
      id: v.id.trim(),
      schema: v.schema.trim(),
      sample: v.conteudo === "exemplo",
    };
    if (v.conteudo === "saturno") {
      if (!v.origem) {
        toast("Escolha o banco do Saturno a migrar.", "erro");
        return;
      }
      body.origin = v.origem;
      body.server = v.servidor.trim();
    }
    if (!body.label || !body.id) {
      toast("Informe o nome do cliente e o identificador.", "erro");
      return;
    }
    setQuestion({
      title: "Criar base",
      ok: "Criar base",
      text: (
        <>
          Criar a base <b>{String(body.label)}</b> no schema <b>{String(body.schema)}</b>? Isso cria
          um schema novo no PostgreSQL com toda a estrutura
          {body.origin
            ? ` e todos os dados do banco ${String(body.origin)} do Saturno (pode levar alguns minutos).`
            : body.sample
              ? " e dados de exemplo."
              : " e a configuração do modelo, sem exemplo."}
        </>
      ),
      action: async () => {
        setRunning(true);
        setError("");
        setJob(null);
        try {
          const r = await tenantsService.create(body);
          setCreated({ id: String(body.id), label: String(body.label) });
          follow(r.id);
        } catch (e) {
          setRunning(false);
          setError(errorText(e));
        }
      },
    });
  }
  function follow(id: string) {
    const t = setInterval(async () => {
      try {
        const j = await tenantsService.job(id);

        setJob({ ...j, steps: j.steps ?? [] });
        if (j.status === "running") return;
        clearInterval(t);
        setRunning(false);
        end.current();
      } catch {
        clearInterval(t);
        setRunning(false);
      }
    }, 1500);
  }
  return {
    v,
    setV,
    wasEdited,
    setWasEdited,
    orig,
    doSearch,
    job,
    error,
    running,
    created,
    changeLabel,
    changeId,
    changeContent,
    create,
  };
}
