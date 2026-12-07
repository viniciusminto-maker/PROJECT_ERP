/* Conversa da Maya: tipos (as ações ficam como a API manda), sugestões, padrões de "como faço" e a conversa guardada na aba (testados em maya.test.ts) */
/** an action as the API sends it (docs/contrato/ai.md): navigate opens a screen, confirm runs a route on Confirmar */
export interface ServerAction {
  type: "navigate" | "confirm" | string;
  screen?: string;
  description?: string;
  method?: string;
  route?: string;
  body?: unknown;
}

/** what happened to a proposed change (confirm) after the user decided */
export type ActionStatus = "running" | "done" | "error" | "cancelled";

/** the action as the conversation keeps it: the same fields the API sends, plus the outcome */
export interface Action extends ServerAction {
  status?: ActionStatus;
  result?: string;
}

/** a line of the streamed answer: text, clear, step, end or error */
export interface ChatEvent {
  type: string;
  value?: string;
  answer?: string;
  actions?: ServerAction[];
  message?: string;
}

export interface Msg {
  role: "user" | "assistant";
  content: string;
  actions?: Action[];
  ia?: boolean;
  tutorial?: string | null;
}

/** CSS class of each status (the stylesheet keeps the old names) */
export const STATUS_CLASS: Record<ActionStatus, string> = {
  running: "executando",
  done: "feita",
  error: "erro",
  cancelled: "cancelada",
};

/* conversations saved before the rename (same tab, older build) kept the action in Portuguese */
interface LegacyAction {
  tipo?: string;
  tela?: string;
  descricao?: string;
  metodo?: string;
  rota?: string;
  corpo?: unknown;
  estado?: string;
  resultado?: string;
}
const LEGACY_STATUS: Record<string, ActionStatus> = {
  executando: "running",
  feita: "done",
  erro: "error",
  cancelada: "cancelled",
};
/** an action read from the tab: the current shape passes through, the old Portuguese one is converted */
export const fromStored = (a: Action & LegacyAction): Action => {
  if (a.type || !a.tipo) return a;
  const out: Action = {
    type: a.tipo === "navegar" ? "navigate" : "confirm",
    screen: a.tela,
    description: a.descricao,
    method: a.metodo,
    route: a.rota,
    body: a.corpo,
    status: a.estado ? LEGACY_STATUS[a.estado] : undefined,
    result: a.resultado,
  };
  for (const k of Object.keys(out) as Array<keyof Action>) if (out[k] === undefined) delete out[k];
  return out;
};
const fromStoredMsg = (m: Msg & { acoes?: Array<Action & LegacyAction> }): Msg => {
  const { acoes, ...rest } = m;
  const actions = rest.actions ?? acoes;
  return actions ? { ...rest, actions: actions.map(fromStored) } : rest;
};

export const KEY = "maya_conversa";
export const SUGGESTIONS = [
  "Como entrego um EPI?",
  "Quem está com troca de EPI vencida?",
  "Como fecho o período?",
  "Abra o tratamento de ponto",
  "O que tem pendente no almoxarifado?",
];
export const HOW_TO =
  /^\s*(como|onde|cad[eê]|qual (o |a )?(caminho|tela)|em que tela|passo a passo|me (ensina|explica|mostra)|tem como|d[aá] pra|n[aã]o (consigo|sei|acho)|quero (saber|aprender)|tutorial)\b|passo a passo|tutorial|me mostr/i;
export const WANT_NOW = /passo a passo|tutorial|me mostr/i;

/** conversa guardada nesta aba (sessionStorage) */
export const read = (): Msg[] => {
  try {
    return (JSON.parse(sessionStorage.getItem(KEY) ?? "[]") as Msg[]).map(fromStoredMsg);
  } catch {
    return [];
  }
};
export const store = (c: Msg[]) => {
  try {
    sessionStorage.setItem(KEY, JSON.stringify(c.slice(-40)));
  } catch {
    /* sem armazenamento */
  }
};

/** troca o estado de uma ação proposta (mensagem i, ação k) sem mexer nas outras */
export const updateAction = (c: Msg[], i: number, k: number, n: Partial<Action>): Msg[] =>
  c.map((m, mi) =>
    mi !== i
      ? m
      : { ...m, actions: (m.actions ?? []).map((x, xi) => (xi === k ? { ...x, ...n } : x)) },
  );
