/* Datas, filtro inicial e agrupamentos da tela Locais de registro (testados em format.test.ts) */

export const pad = (n: number) => String(n).padStart(2, "0");
export const isoD = (d: Date) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
export const day = (s: string | Date) => {
  const d = new Date(s);
  return `${pad(d.getDate())}/${pad(d.getMonth() + 1)}/${d.getFullYear()}`;
};
export const time = (s: string) => {
  const d = new Date(s);
  return `${pad(d.getHours())}:${pad(d.getMinutes())}`;
};
export const NONE = ["Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"];

/* Tipos das respostas de /api/locations/... (espelham os DTOs de dtos/locations) */
export interface Option {
  id: number;
  name: string;
}
/** GET /api/locations/filters */
export interface LocationFilters {
  companies: Option[];
  departments: Option[];
}
/** item de GET /api/locations/employees */
export interface LocalWorker {
  personId: number;
  name: string;
  badge: number | null;
  payrollCode?: string | null;
  company?: string | null;
  department?: string | null;
  punches: number;
  withLocation: number;
  outside?: number | null;
  lastPunch?: string | null;
  hasFence?: boolean | null;
}
/** GET /api/locations/employees */
export interface LocationEmployees {
  from: string;
  until: string;
  items: LocalWorker[];
}
/** `points[]` do relatório (local e avaliação ausentes quando não há) */
export interface Clock {
  at: string;
  type?: string | null;
  clock?: string | null;
  lat?: number | null;
  lng?: number | null;
  accuracy?: number | null;
  distance?: number | null;
  outside?: boolean | null;
  location?: string | null;
  radius?: number | null;
}
/** `signatures[]` do relatório */
export interface Signer {
  at: string;
  title: string;
  lat?: number | null;
  lng?: number | null;
  accuracy?: number | null;
  distance?: number | null;
  outside?: boolean | null;
  location?: string | null;
  radius?: number | null;
}
/** cerca virtual (FenceDTO) */
export interface Fence {
  id?: number | null;
  lat: number;
  lng: number;
  radius: number;
  name?: string | null;
  active?: boolean | null;
}
/** GET /api/locations/person/{personId} */
export interface PersonData {
  from?: string;
  until?: string;
  person: {
    personId?: number;
    name: string;
    badge: number | null;
    payrollCode?: string | null;
    company?: string | null;
    department?: string | null;
  };
  points: Clock[];
  signatures: Signer[];
  fence?: Fence | null;
  fences?: Fence[] | null;
}
/** filtros da tela, com os nomes dos parâmetros de GET /api/locations/employees */
export interface Filter {
  q: string;
  companyId: string;
  departmentId: string;
  outside: boolean;
  from: string;
  until: string;
}

/** filtro inicial: do dia 1 do mês até hoje */
export const initialFilter = (): Filter => {
  const h = new Date();
  return {
    q: "",
    companyId: "",
    departmentId: "",
    outside: false,
    from: isoD(new Date(h.getFullYear(), h.getMonth(), 1)),
    until: isoD(h),
  };
};

/** só os pontos e assinaturas fora da cerca (quando pedido) */
export const outsideFilter = (current: { d?: PersonData } | null, outsideOnly: boolean) =>
  current?.d
    ? {
        ...current.d,
        points: outsideOnly ? current.d.points.filter((x) => x.outside) : current.d.points,
        signatures: outsideOnly
          ? current.d.signatures.filter((x) => x.outside)
          : current.d.signatures,
      }
    : null;

/** pontos agrupados por dia (AAAA-MM-DD), com a chave do marcador no mapa */
export function clocksByDay(points: Clock[] | undefined) {
  const byDay = new Map<string, Array<Clock & { k: string }>>();
  points?.forEach((x, i) => {
    const k = isoD(new Date(x.at));
    const l = byDay.get(k) ?? [];
    l.push({ ...x, k: "p" + i });
    byDay.set(k, l);
  });
  return byDay;
}
/** ponto/assinatura tem local (GPS) */
export const hasLocation = (x: { lat?: number | null }) => x.lat !== null && x.lat !== undefined;
