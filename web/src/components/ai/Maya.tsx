/*
 * MAYA — assistente do PROJECT_ERP (chat com IA que roda no servidor). Contrato: docs/contrato/ai.md.
 * GET /api/ai/status e POST /api/ai/chat (resposta em pedaços, ndjson). Ela explica pelo manual, consulta dados com o seu
 * login, abre telas e PROPÕE alterações — que só são gravadas quando você clica em Confirmar. A conversa fica só nesta
 * aba (sessionStorage). Depois de um "como faço", oferece o passo a passo guiado (Passos.tsx).
 */
import { Fragment } from "react";
import { Steps } from "./Steps";
import { TUTORIALS } from "../../constants/tutorials";
import { STATUS_CLASS, SUGGESTIONS } from "../../utils/ai/maya";
import { Md } from "./MayaMarkdown";
import { useMaya } from "./useMaya";
import "../../assets/styles/maya.css";

export function Maya() {
  const {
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
  } = useMaya();
  const tutorialById = (id?: string | null) =>
    id ? TUTORIALS.find((x) => x.id === id) : undefined;
  return (
    <>
      {/* o botão fica na barra de cima: "Maya (IA)" */}
      {isOpen ? (
        <div className="ia-painel" role="dialog" aria-label="Maya, assistente">
          <header>
            <div>
              <b>
                <i className="ti ti-sparkles" /> Maya
              </b>
              <small>{status}</small>
            </div>
            <button
              type="button"
              title="Nova conversa"
              aria-label="Nova conversa"
              onClick={() => setConversation(() => [])}
            >
              <i className="ti ti-refresh" />
            </button>
            <button
              type="button"
              title="Fechar"
              aria-label="Fechar"
              onClick={() => setIsOpen(false)}
            >
              <i className="ti ti-x" />
            </button>
          </header>
          <div className="ia-msgs" ref={box}>
            {!conversation.length ? (
              <div className="ia-vazio">
                <i className="ti ti-sparkles" />
                <p>
                  Oi, eu sou a <b>Maya</b>, uma assistente de <b>inteligência artificial</b> que
                  roda neste servidor. Explico como usar o sistema, consulto dados (ponto, pessoas,
                  EPIs, estoque, fechamento), abro telas para você e preparo alterações — que só são
                  gravadas quando você confirma. Posso errar: confira as respostas. As conversas
                  ficam registradas para auditoria.
                </p>
              </div>
            ) : (
              conversation.map((m, i) => {
                if (m.role === "user")
                  return (
                    <div key={i} className="ia-m eu">
                      {m.content}
                    </div>
                  );
                const tu = tutorialById(m.tutorial);
                return (
                  <Fragment key={i}>
                    <div className="ia-m ia">
                      <Md t={m.content} />
                      {m.ia ? (
                        <small className="ia-rotulo">
                          <i className="ti ti-sparkles" /> Resposta gerada por IA: confira antes de
                          usar.
                        </small>
                      ) : null}
                    </div>
                    {tu ? (
                      <div className="ia-acao tut">
                        <b>
                          <i className="ti ti-route" /> Quer um passo a passo?
                        </b>
                        <p>
                          {tu.title} —{" "}
                          {tu.platform === "app"
                            ? "passos do app (no celular)"
                            : "eu mostro cada campo na tela"}
                          .
                        </p>
                        <div className="ia-acao-bts">
                          <button className="btn primary mini" onClick={() => startTutorial(tu.id)}>
                            <i className="ti ti-player-play" />{" "}
                            {tu.platform === "app" ? "Ver os passos" : "Mostrar na tela"}
                          </button>
                        </div>
                      </div>
                    ) : null}
                    {(m.actions ?? []).map((a, k) =>
                      a.type === "navigate" ? (
                        <div key={k} className="ia-acao nav">
                          <i className="ti ti-arrow-right" /> {a.description ?? ""}
                        </div>
                      ) : (
                        <div
                          key={k}
                          className={"ia-acao conf " + (a.status ? STATUS_CLASS[a.status] : "")}
                        >
                          <b>
                            <i className="ti ti-shield-check" /> Confirmar alteração
                          </b>
                          <p>{a.description ?? ""}</p>
                          <details>
                            <summary>Detalhes técnicos</summary>
                            <code>
                              {a.method ?? "POST"} {a.route}
                            </code>
                            <pre>{JSON.stringify(a.body, null, 2)}</pre>
                          </details>
                          {a.status ? (
                            <small>{a.status === "running" ? "Gravando…" : a.result}</small>
                          ) : (
                            <div className="ia-acao-bts">
                              <button
                                className="btn ghost mini"
                                onClick={() => void decide(i, k, false)}
                              >
                                Cancelar
                              </button>
                              <button
                                className="btn primary mini"
                                onClick={() => void decide(i, k, true)}
                              >
                                <i className="ti ti-check" /> Confirmar
                              </button>
                            </div>
                          )}
                        </div>
                      ),
                    )}
                  </Fragment>
                );
              })
            )}
            {busy ? (
              partial ? (
                <div className="ia-m ia">
                  <Md t={partial} />
                </div>
              ) : (
                <div className="ia-m ia ia-pensando">
                  <span />
                  <span />
                  <span />
                  <small>{stage ? `a Maya está ${stage}…` : "a Maya está pensando…"}</small>
                </div>
              )
            ) : null}
          </div>
          {!conversation.length ? (
            <div className="ia-sug">
              {SUGGESTIONS.map((s) => (
                <button key={s} type="button" onClick={() => void send(s)}>
                  {s}
                </button>
              ))}
            </div>
          ) : null}
          <form
            onSubmit={(e) => {
              e.preventDefault();
              void send(text);
            }}
          >
            <textarea
              ref={field}
              rows={1}
              value={text}
              placeholder="Pergunte ou peça algo… (ex.: como entrego EPI?)"
              onChange={(e) => setText(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === "Enter" && !e.shiftKey) {
                  e.preventDefault();
                  void send(text);
                }
              }}
            />
            <button type="submit" title="Enviar" aria-label="Enviar" disabled={busy}>
              <i className="ti ti-send" />
            </button>
          </form>
        </div>
      ) : null}
      {tutorial && tutorialById(tutorial) ? (
        <Steps
          t={tutorialById(tutorial)!}
          onEnd={(ok) => {
            const t = tutorialById(tutorial);
            setTutorial(null);
            if (ok && t) toast("Passo a passo concluído: " + t.title, "ok");
          }}
        />
      ) : null}
    </>
  );
}
