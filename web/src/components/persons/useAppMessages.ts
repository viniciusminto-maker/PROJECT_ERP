/* Estado, carga e gravação das mensagens para o app de um colaborador */
import { useCallback, useEffect, useState } from "react";
import { personsService } from "../../service/persons";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";

/** mensagem de GET /api/persons/{personId}/messages (MessageDTO) */
export interface Message {
  id: number;
  text: string;
  mode: "once" | "always";
  start?: string | null;
  end?: string | null;
  active: boolean;
  createdAt?: string | null;
  createdBy?: string | null;
  readAt?: string | null;
  views?: number | null;
  durationSeconds?: number | null;
}

export function useAppMessages(pk: number) {
  const toast = useToast();
  const [list, setList] = useState<Message[] | null>(null);
  const [error, setError] = useState("");
  const [v, setV] = useState({
    text: "",
    mode: "always",
    durationSeconds: "10",
    start: "",
    end: "",
  });
  const load = useCallback(() => {
    personsService
      .messages<Message[]>(pk)
      .then((j) => setList(Array.isArray(j) ? j : []))
      .catch((e: unknown) => setError(errorText(e)));
  }, [pk]);
  useEffect(load, [load]);
  async function add() {
    if (!v.text.trim()) {
      toast("Escreva a mensagem.", "erro");
      return;
    }
    try {
      const j = await personsService.addMessage<{ item?: Message; message?: string }>(pk, {
        ...v,
        durationSeconds: Number(v.durationSeconds) || null,
      });
      toast(j.message ?? "Mensagem adicionada.", "ok");
      setV({ ...v, text: "" });
      load();
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  async function deactivate(id: number) {
    try {
      await personsService.deactivateMessage(id);
      load();
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  return { list, error, v, setV, add, deactivate };
}
