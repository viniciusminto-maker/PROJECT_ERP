/* Estado da Maya: janela, conversa (guardada na aba), envio com resposta em pedaços (ndjson) e ações propostas */
import { useEffect, useRef, useState } from "react";
import { useLocation, useNavigate } from "react-router";
import { aiService } from "../../service/ai";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { findTutorial } from "../../utils/ai/target";
import { SCREEN_ROUTE, screenFromRoute } from "../../utils/ai/screens";
import { TUTORIALS } from "../../constants/tutorials";
import {
  type Action,
  type ChatEvent,
  type Msg,
  HOW_TO,
  WANT_NOW,
  read,
  store,
  updateAction,
} from "../../utils/ai/maya";

/** a conversa com a Maya e as ações (abrir, enviar, confirmar/cancelar alteração, passo a passo) */
export function useMaya() {
  const toast = useToast();
  const navigate = useNavigate();
  const place = useLocation();
  const [isOpen, setIsOpen] = useState(false);
  const [conversation, setRawConversation] = useState<Msg[]>(read);
  const [busy, setBusy] = useState(false);
  const [partial, setPartial] = useState("");
  const [stage, setStage] = useState("");
  const [status, setStatus] = useState("sua assistente no PROJECT_ERP");
  const [text, setText] = useState("");
  const [tutorial, setTutorial] = useState<string | null>(null);
  const box = useRef<HTMLDivElement>(null);
  const field = useRef<HTMLTextAreaElement>(null);
  const setConversation = (f: (c: Msg[]) => Msg[]) =>
    setRawConversation((c) => {
      const n = f(c);
      store(n);
      return n;
    });

  useEffect(() => {
    const el = box.current;
    if (el) el.scrollTop = el.scrollHeight;
  }, [conversation, partial, stage, isOpen]);

  function handleOpen() {
    const n = !isOpen;
    setIsOpen(n);
    if (!n) return;
    aiService
      .status()
      .then((r) =>
        setStatus(
          r.ready ? "sua assistente no PROJECT_ERP" : (r.warning ?? "indisponível no momento"),
        ),
      )
      .catch(() => setStatus("indisponível no momento"));
    setTimeout(() => field.current?.focus(), 50);
  }
  // o botão "Maya (IA)" da barra de cima abre e fecha a janela
  const openRef = useRef<() => void>(() => {});
  useEffect(() => {
    openRef.current = handleOpen;
  });
  useEffect(() => {
    const h = () => openRef.current();
    window.addEventListener("maya:alternar", h);
    return () => window.removeEventListener("maya:alternar", h);
  }, []);

  function goTo(screen?: string) {
    const r = screen ? SCREEN_ROUTE[screen] : undefined;
    if (r) navigate(r);
  }
  function startTutorial(id: string) {
    setIsOpen(false);
    setTutorial(id);
  }

  async function send(t0: string) {
    const t = t0.trim();
    if (!t || busy) return;
    const history: Msg[] = [...conversation, { role: "user", content: t }];
    setConversation(() => history);
    setText("");
    setBusy(true);
    setPartial("");
    setStage("");
    let part = "";
    try {
      const r = await aiService.chat({
        screen: screenFromRoute(place.pathname),
        origin: "site",
        messages: history.map((m) => ({ role: m.role, content: m.content })),
      });
      if (!/ndjson/.test(r.headers.get("content-type") ?? "") || !r.body) {
        const j = (await r.json().catch(() => ({}))) as { message?: string };
        throw new Error(j.message ?? "Resposta inesperada do servidor.");
      }
      // a resposta chega aos pedaços: o texto aparece enquanto a Maya escreve
      const reader = r.body.getReader();
      const dec = new TextDecoder();
      let rest = "";
      let end: { answer: string; actions: Action[] } | null = null;
      for (;;) {
        const { value, done } = await reader.read();
        if (done) break;
        rest += dec.decode(value, { stream: true });
        let i;
        while ((i = rest.indexOf("\n")) >= 0) {
          const l = rest.slice(0, i).trim();
          rest = rest.slice(i + 1);
          if (!l) continue;
          let o: ChatEvent;
          try {
            o = JSON.parse(l) as ChatEvent;
          } catch {
            continue;
          }
          if (o.type === "text") {
            part += o.value ?? "";
            setPartial(part);
          } else if (o.type === "clear") {
            part = "";
            setPartial("");
          } else if (o.type === "step") {
            setStage(o.value ?? "");
            part = "";
            setPartial("");
          } else if (o.type === "error") throw new Error(o.message ?? "Erro na resposta.");
          else if (o.type === "end")
            end = { answer: o.answer ?? "", actions: (o.actions ?? []) as Action[] };
        }
      }
      if (!end) throw new Error("A conexão caiu antes do fim da resposta. Tente de novo.");
      const actions = end.actions;
      // pergunta de "como fazer" com roteiro: oferece o passo a passo (e já começa se pediu "passo a passo"/"me mostra")
      const tu =
        HOW_TO.test(t) && !actions.some((a) => a.type !== "navigate")
          ? findTutorial(t, TUTORIALS)
          : null;
      setConversation((c) => [
        ...c,
        {
          role: "assistant",
          content: end?.answer ?? "",
          actions,
          ia: true,
          tutorial: tu?.id ?? null,
        },
      ]);
      for (const a of actions) if (a.type === "navigate") goTo(a.screen);
      if (tu && WANT_NOW.test(t)) setTimeout(() => startTutorial(tu.id), 600);
    } catch (e) {
      setConversation((c) => [...c, { role: "assistant", content: "⚠️ " + errorText(e) }]);
    } finally {
      setBusy(false);
      setPartial("");
      setStage("");
    }
  }

  // alteração proposta: só grava com o "Confirmar" (pela API, com o seu login e as suas permissões)
  async function decide(i: number, k: number, yes: boolean) {
    const a = conversation[i]?.actions?.[k];
    if (!a || a.status || !a.route) return;
    const change = (n: Partial<Action>) => setConversation((c) => updateAction(c, i, k, n));
    if (!yes) {
      change({ status: "cancelled", result: "Cancelada: nada foi gravado." });
      return;
    }
    change({ status: "running" });
    try {
      // a rota responde { message } (um erro vira ApiError com a mensagem)
      const j = await aiService.runAction(
        a.route,
        (a.method as "POST" | "PUT" | "DELETE" | undefined) ?? "POST",
        a.body ?? {},
      );

      const message = j?.message;
      change({ status: "done", result: "✅ " + (message ?? "Feito.") });
      setConversation((c) => [
        ...c,
        {
          role: "assistant",
          content: `Ação confirmada e gravada: ${a.description ?? ""}. ${message ?? ""}`,
        },
      ]);
      toast(message ?? "Feito.", "ok");
    } catch (e) {
      change({ status: "error", result: "❌ " + errorText(e) });
    }
  }
  return {
    isOpen,
    setIsOpen,
    conversation,
    setConversation,
    busy,
    partial,
    stage,
    status,
    text,
    setText,
    tutorial,
    setTutorial,
    box,
    field,
    toast,
    startTutorial,
    send,
    decide,
  };
}
