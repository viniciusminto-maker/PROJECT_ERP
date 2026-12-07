import { unaccent } from "../format.ts";
/*
 * Passo a passo guiado da Maya: tipos dos roteiros e como achar o alvo de um passo na tela.
 * O alvo é descrito pelo que a pessoa vê (texto do botão, rótulo do campo, título da seção, item do menu), não por
 * seletor do HTML: assim o roteiro sobrevive a mudanças de layout. Se houver janela (modal) aberta, procura nela primeiro.
 */
export type Target =
  | { button: string } // <button> ou link com cara de botão cujo texto contém isto
  | { field: string } // campo com rótulo (label.campo) que começa com isto
  | { title: string } // seção (cartão) cujo título h2/h3 começa com isto
  | { menu: string } // item do menu lateral com este texto
  | { tab: string } // aba de grupo no topo com este texto
  | { sel: string }; // seletor CSS (último recurso)

export interface TutorialStep {
  /** rota do painel novo que o passo abre antes (ex.: '/persons') */
  route?: string;
  target?: Target;
  text: string;
  /** o alvo só aparece depois de uma ação do usuário: o motor espera até 15 s */
  wait?: boolean;
}
export interface Tutorial {
  id: string;
  title: string;
  platform: "site" | "app";
  /** frases que a pessoa costuma usar para pedir este passo a passo (sem acento, minúsculas) */
  keywords: string[];
  steps: TutorialStep[];
}

const norm = (s: string | null | undefined) =>
  unaccent(
    String(s ?? "")
      .replace(/\s+/g, " ")
      .trim()
      .toLowerCase(),
  );
const isVisible = (e: Element) => e.getClientRects().length > 0;

/** acha o elemento do alvo; null se não está na tela agora */
export function findTarget(a: Target | undefined, root: Document = document): HTMLElement | null {
  if (!a) return null;
  const modal = root.querySelector(".fundo-modal .modal");
  const scopes: ParentNode[] = modal ? [modal, root] : [root];
  for (const esc of scopes) {
    const e = doSearch(a, esc);
    if (e) return e;
  }
  return null;
}
function doSearch(a: Target, esc: ParentNode): HTMLElement | null {
  const everyone = (sel: string) => [...esc.querySelectorAll<HTMLElement>(sel)].filter(isVisible);
  if ("sel" in a) {
    try {
      return everyone(a.sel)[0] ?? null;
    } catch {
      return null;
    }
  }
  if ("button" in a) {
    const t = norm(a.button);
    const l = everyone("button, a.btn, label.btn");
    return (
      l.find((e) => norm(e.textContent) === t) ??
      l.find((e) => norm(e.textContent).includes(t)) ??
      null
    );
  }
  if ("field" in a) {
    const t = norm(a.field);
    return (
      everyone("label.campo, .campo").find((e) =>
        norm(e.querySelector("span")?.textContent).startsWith(t),
      ) ?? null
    );
  }
  if ("title" in a) {
    const t = norm(a.title);
    const h = everyone("h2, h3").find((e) => norm(e.textContent).startsWith(t));
    return (h?.closest("section, .cartao, .db-card, .cabeca") as HTMLElement | null) ?? h ?? null;
  }
  if ("menu" in a) {
    const t = norm(a.menu);
    return everyone(".lateral nav a").find((e) => norm(e.textContent).includes(t)) ?? null;
  }
  const t = norm(a.tab);
  return everyone(".abas-grupos button").find((e) => norm(e.textContent) === t) ?? null;
}

/* ---------- qual roteiro combina com a pergunta (mesma regra do painel atual) ---------- */
const STOP = new Set([
  "como",
  "faco",
  "fazer",
  "para",
  "onde",
  "qual",
  "que",
  "uma",
  "tela",
  "quero",
  "preciso",
  "posso",
  "consigo",
  "passo",
  "mostra",
  "mostre",
  "ensina",
  "tutorial",
  "pelo",
  "pela",
  "com",
  "dos",
  "das",
  "nao",
]);
export function findTutorial(text: string, list: Tutorial[]): Tutorial | null {
  const n = norm(text);
  const pal = new Set(n.split(/[^a-z0-9]+/).filter((w) => w.length > 2 && !STOP.has(w)));
  const wantsApp = /\b(app|aplicativo|celular|tablet|totem)\b/.test(n);
  // mesma raiz (gero/gerar, fecho/fechamento): palavra de 3 letras só igual; senão 3 ou 4 letras iguais no começo
  const root = (x: string, y: string) =>
    Math.min(x.length, y.length) === 3
      ? x === y
      : x.slice(0, 3) === y.slice(0, 3) &&
        (Math.min(x.length, y.length) <= 4 || x.slice(0, 4) === y.slice(0, 4));
  let best: Tutorial | null = null;
  let score = 0;
  for (const t of list) {
    let p = 0;
    for (const f of t.keywords) {
      if (n.includes(f)) p += 10 + f.length;
      else {
        const ws = f.split(/\s+/).filter((w) => w.length > 2 && !STOP.has(w));
        const has = ws.filter((w) => [...pal].some((x) => root(w, x))).length;
        if (ws.length && has === ws.length) p += 6 + has;
        else if (has && has * 2 >= ws.length) p += 2 + has;
      }
    }
    if (!p) continue;
    p += wantsApp === (t.platform === "app") ? 6 : -4;
    if (p > score) {
      score = p;
      best = t;
    }
  }
  return score >= 8 ? best : null;
}
