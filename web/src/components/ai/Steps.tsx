/*
 * Passo a passo guiado: abre a tela do passo, destaca o alvo com um retângulo e mostra o balão com o que fazer
 * (Anterior / Próximo / Sair; Esc sai). Roteiros do app (celular) mostram só os passos em texto.
 */
import { useEffect, useRef, useState } from "react";
import { useLocation, useNavigate } from "react-router";
import { findTarget, type Tutorial } from "../../utils/ai/target";

export function Steps({ t, onEnd }: { t: Tutorial; onEnd: (finished: boolean) => void }) {
  const navigate = useNavigate();
  const place = useLocation();
  const [i, setI] = useState(0);
  const [notice, setNotice] = useState("");
  const [target, setTarget] = useState<HTMLElement | null>(null);
  const [box, setBox] = useState<{ l: number; t: number; w: number; h: number } | null>(null);
  const card = useRef<HTMLDivElement>(null);
  const [cardPos, setCardPos] = useState<{ left: number; top: number; width: number } | null>(null);
  const end = useRef(onEnd);
  useEffect(() => {
    end.current = onEnd;
  });
  const app = t.platform === "app";
  const p = t.steps[i];
  const path = useRef(place.pathname);
  useEffect(() => {
    path.current = place.pathname;
  }, [place.pathname]);

  // abre a tela do passo e espera o alvo aparecer (telas que carregam da API levam alguns segundos)
  useEffect(() => {
    if (!p || app) return;
    let alive = true;
    let wait: ReturnType<typeof setTimeout> | null = null;
    const start = () => {
      setTarget(null);
      if (p.route && path.current !== p.route) navigate(p.route);
      if (!p.target) {
        setNotice("");
        return;
      }
      setNotice("Procurando o campo na tela…");
      const limit = Date.now() + 6000 + (p.wait ? 15000 : 0);
      const retry = () => {
        if (!alive) return;
        const e = findTarget(p.target);
        if (e) {
          setTarget(e);
          setNotice("");
          e.scrollIntoView({ block: "center", behavior: "smooth" });
          return;
        }
        if (Date.now() > limit) {
          setNotice("Não achei esse campo na tela agora: siga pelo texto.");
          return;
        }
        if (p.wait && Date.now() > limit - 15000)
          setNotice("Faça a ação do passo anterior para continuar (eu espero).");
        wait = setTimeout(retry, 250);
      };
      wait = setTimeout(retry, p.route ? 400 : 0);
    };
    const t0 = setTimeout(start, 0);
    return () => {
      alive = false;
      clearTimeout(t0);
      if (wait) clearTimeout(wait);
    };
  }, [p, app, navigate]);

  // acompanha rolagem, abertura de menus e mudança de tamanho
  useEffect(() => {
    let raf = 0;
    const tweak = () => {
      const e = target && document.contains(target) ? target : null;
      const ch = card.current?.offsetHeight ?? 160;
      const cw = Math.min(340, window.innerWidth - 24);
      if (!e) {
        setBox(null);
        setCardPos(null);
      } else {
        const r = e.getBoundingClientRect(),
          m = 6;
        setBox((c) =>
          c &&
          c.l === r.left - m &&
          c.t === r.top - m &&
          c.w === r.width + 2 * m &&
          c.h === r.height + 2 * m
            ? c
            : { l: r.left - m, t: r.top - m, w: r.width + 2 * m, h: r.height + 2 * m },
        );
        let top = r.bottom + 14;
        if (top + ch > window.innerHeight - 8) top = Math.max(8, r.top - ch - 14);
        const left = Math.max(12, Math.min(window.innerWidth - cw - 12, r.left));
        setCardPos((c) =>
          c && c.left === left && c.top === top && c.width === cw ? c : { left, top, width: cw },
        );
      }
      raf = requestAnimationFrame(tweak);
    };
    raf = requestAnimationFrame(tweak);
    return () => cancelAnimationFrame(raf);
  }, [target]);

  useEffect(() => {
    const k = (e: KeyboardEvent) => {
      if (e.key === "Escape") end.current(false);
    };
    window.addEventListener("keydown", k);
    return () => window.removeEventListener("keydown", k);
  }, []);

  if (!p) return null;
  const last = i === t.steps.length - 1;
  return (
    <>
      {box ? (
        <div
          className="tut-alvo"
          style={{ left: box.l, top: box.t, width: box.w, height: box.h }}
        />
      ) : null}
      <div
        ref={card}
        className={"tut-card" + (cardPos ? "" : " meio")}
        style={cardPos ?? undefined}
        role="dialog"
        aria-label={`Passo a passo: ${t.title}`}
      >
        <div className="tut-topo">
          <b>{t.title}</b>
          <small>
            {app ? "No app (celular) · " : ""}passo {i + 1} de {t.steps.length}
          </small>
        </div>
        <p>{p.text}</p>
        {notice ? <small className="tut-aviso">{notice}</small> : null}
        {app ? (
          <ol className="tut-lista">
            {t.steps.map((x, k) => (
              <li key={k} className={k === i ? "on" : ""}>
                {x.text}
              </li>
            ))}
          </ol>
        ) : null}
        <div className="tut-bts">
          <button className="btn ghost mini" onClick={() => onEnd(false)}>
            Sair
          </button>
          <span />
          <button className="btn ghost mini" disabled={!i} onClick={() => setI(i - 1)}>
            Anterior
          </button>
          <button className="btn primary mini" onClick={() => (last ? onEnd(true) : setI(i + 1))}>
            {last ? "Concluir" : "Próximo"}
          </button>
        </div>
      </div>
    </>
  );
}
