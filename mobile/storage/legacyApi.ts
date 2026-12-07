/*
 * Data written by app 3.1.0 in the FORMAT OF THE OLD API (JSON fields and codes in Portuguese): caches of answers,
 * the faces table and the warehouse bundle. The API no longer speaks this format (docs/contrato/*.md); these
 * converters exist only to read what is already stored on devices in the field. Nothing here is sent to the server.
 */
import {
  DayEventOrigin,
  DayStatus,
  PeriodSource,
  TimesheetPunchType,
  type DayEvent,
  type Period,
  type Situation,
  type TimesheetData,
  type TimesheetDay,
  type TimesheetPunch,
} from '../api/timesheet/mapper.ts';
import type { MyPpe } from '../api/ppe/index.ts';
import type { HrPerson } from '../api/hr/mapper.ts';
import type { HrMessage } from '../api/timeClock/mapper.ts';
import type { Employment } from '../types/face.ts';
import type { Receipt } from '../types/punch.ts';
import {
  ListedMovementType,
  MovementStatus,
  MovementType,
  type Bundle,
  type Holding,
  type Material,
  type MovementSummary,
  type PpePerson,
  type Profile,
  type SupportData,
} from '../types/warehouse.ts';
import { defined, type Json } from '../utils/object.ts';

const fromCode = (map: Record<string, string>, code: string | undefined): string | undefined =>
  code === undefined ? undefined : (map[code] ?? code);

/* ---------------- faces (vinculos) ---------------- */

export interface LegacyEmployment {
  pk: string | number;
  folha?: string | number | null;
  cracha?: string | number | null;
  empresa?: string | number | null;
  vinculo?: string | null;
  nr1?: boolean;
  cnpj?: string | null;
  cargo?: string | null;
}

export function employmentFromLegacy(item: LegacyEmployment): Employment {
  const employment: Employment = { pk: String(item.pk) };
  if (item.folha !== undefined) employment.payroll = item.folha;
  if (item.cracha !== undefined) employment.badge = item.cracha;
  if (item.empresa !== undefined) employment.company = item.empresa;
  if (item.vinculo !== undefined) employment.number = item.vinculo;
  if (item.nr1 !== undefined) employment.nr1 = item.nr1;
  if (item.cnpj !== undefined) employment.cnpj = item.cnpj;
  if (item.cargo !== undefined) employment.role = item.cargo;
  return employment;
}

/* ---------------- punch receipt ---------------- */

export interface LegacyReceipt {
  titulo?: string;
  marcacao?: string;
  nsr?: string | number;
  serie?: string;
  hash?: string;
  local?: string;
  inpi?: string;
  assinado?: boolean;
  empregador?: { nome?: string; doc?: string; cno?: string };
  trabalhador?: { nome?: string; cpf?: string };
}

export function receiptFromLegacy(receipt: LegacyReceipt): Receipt {
  return defined<Receipt>({
    title: receipt.titulo,
    punchedAt: receipt.marcacao,
    nsr: receipt.nsr,
    series: receipt.serie,
    hash: receipt.hash,
    location: receipt.local,
    inpi: receipt.inpi,
    signed: receipt.assinado,
    employer: receipt.empregador
      ? defined({
          name: receipt.empregador.nome,
          document: receipt.empregador.doc,
          cno: receipt.empregador.cno,
        })
      : undefined,
    worker: receipt.trabalhador
      ? defined({ name: receipt.trabalhador.nome, cpf: receipt.trabalhador.cpf })
      : undefined,
  });
}

/* ---------------- HR messages and people manager list ---------------- */

export interface LegacyHrMessage {
  id: number;
  texto: string;
  duracao?: number;
}

export const hrMessageFromLegacy = (message: LegacyHrMessage): HrMessage => ({
  id: message.id,
  text: message.texto,
  ...(message.duracao !== undefined ? { durationS: message.duracao } : {}),
});

export interface LegacyHrPerson {
  PK_ID_HS_TB_01170: number | string;
  NOME: string;
  CRACHA?: string | number;
  CARGO?: string;
  FOLHA?: string | number | null;
  HAS_FACE?: number | boolean;
  HAS_DESCRIPTOR?: number | boolean;
}

export function hrPersonFromLegacy(person: LegacyHrPerson): HrPerson {
  const mapped: HrPerson = {
    id: String(person.PK_ID_HS_TB_01170),
    name: person.NOME,
    hasFace: !!person.HAS_FACE,
    hasDescriptor: !!person.HAS_DESCRIPTOR,
  };
  if (person.CRACHA !== undefined) mapped.badge = person.CRACHA;
  if (person.CARGO !== undefined) mapped.role = person.CARGO;
  if (person.FOLHA !== undefined) mapped.payroll = person.FOLHA;
  return mapped;
}

/* ---------------- timesheet ---------------- */

const LEGACY_DAY_STATUS: Record<string, DayStatus> = {
  falta: DayStatus.Absence,
  alerta: DayStatus.Alert,
  folga: DayStatus.DayOff,
  feriado: DayStatus.Holiday,
  ferias: DayStatus.Vacation,
  afastamento: DayStatus.Leave,
  desligado: DayStatus.Terminated,
  nao_calculado: DayStatus.NotCalculated,
};

const LEGACY_PUNCH_TYPE: Record<string, TimesheetPunchType> = {
  O: TimesheetPunchType.Clock,
  I: TimesheetPunchType.Included,
  F: TimesheetPunchType.Missing,
  D: TimesheetPunchType.Disregarded,
};

const LEGACY_EVENT_ORIGIN: Record<string, DayEventOrigin> = {
  abono: DayEventOrigin.Excuse,
  lancamento: DayEventOrigin.Entry,
};

const LEGACY_PERIOD_SOURCE: Record<string, PeriodSource> = { historico: PeriodSource.History };

interface LegacyPeriod {
  ini: string;
  fim: string;
}

export interface LegacyTimesheetDay {
  data: string;
  diaSemana?: string;
  dsm?: number;
  status?: string;
  jornada?: string;
  marcas?: {
    id?: number | string;
    dtMarc?: string;
    tipo?: string;
    excluida?: boolean;
    hora?: string;
    deslocamento?: number;
    relogio?: string;
  }[];
  eventosDia?: {
    id?: number;
    codigo?: string;
    descricao: string;
    total: string;
    origem?: string;
  }[];
  abono?: { total: string; motivo?: string } | null;
  eventos?: string[];
  horario?: string | null;
  atividade?: string | null;
  atividadeNome?: string | null;
  parametro?: string | number | null;
}

export interface LegacyTimesheet {
  periodo: LegacyPeriod;
  periodos?: LegacyPeriod[];
  origemPeriodo?: string;
  colunas?: string[];
  totais?: string[];
  dias?: LegacyTimesheetDay[];
  bh?: { anterior: number; credito: number; debito: number; saldo: number } | null;
  outrosTotais?: { descricao: string; total: string }[];
  situacoes?: { tipo: string; inicio?: string; fim?: string; motivo?: string; obs?: string }[];
}

const periodFromLegacy = (period: LegacyPeriod | undefined): Period => ({
  start: period?.ini ?? '',
  end: period?.fim ?? '',
});

function timesheetDayFromLegacy(day: LegacyTimesheetDay): TimesheetDay {
  return defined<TimesheetDay>({
    date: day.data,
    weekday: day.diaSemana,
    weekdayIndex: day.dsm,
    status: fromCode(LEGACY_DAY_STATUS, day.status),
    workday: day.jornada,
    punches: (day.marcas ?? []).map((punch) =>
      defined<TimesheetPunch>({
        id: punch.id,
        punchedAt: punch.dtMarc,
        type: fromCode(LEGACY_PUNCH_TYPE, punch.tipo),
        deleted: punch.excluida,
        time: punch.hora,
        dayShift: punch.deslocamento,
        clockName: punch.relogio,
      }),
    ),
    events: day.eventosDia?.map((event) =>
      defined<DayEvent>({
        id: event.id,
        code: event.codigo,
        description: event.descricao,
        total: event.total,
        origin: fromCode(LEGACY_EVENT_ORIGIN, event.origem),
      }),
    ),
    excuse:
      day.abono === undefined
        ? undefined
        : day.abono && defined({ total: day.abono.total, reason: day.abono.motivo }),
    columnValues: day.eventos,
    schedule: day.horario,
    activity: day.atividade,
    activityName: day.atividadeNome,
    parameter: day.parametro,
  });
}

export function timesheetFromLegacy(answer: LegacyTimesheet): TimesheetData {
  return defined<TimesheetData>({
    period: periodFromLegacy(answer.periodo),
    periods: answer.periodos?.map(periodFromLegacy),
    periodSource: fromCode(LEGACY_PERIOD_SOURCE, answer.origemPeriodo),
    columns: answer.colunas,
    totals: answer.totais,
    days: answer.dias?.map(timesheetDayFromLegacy),
    hourBank:
      answer.bh === undefined
        ? undefined
        : answer.bh && {
            previous: answer.bh.anterior,
            credit: answer.bh.credito,
            debit: answer.bh.debito,
            balance: answer.bh.saldo,
          },
    otherTotals: answer.outrosTotais?.map((total) => ({
      description: total.descricao,
      total: total.total,
    })),
    situations: answer.situacoes?.map((situation) =>
      defined<Situation>({
        type: situation.tipo,
        start: situation.inicio,
        end: situation.fim,
        reason: situation.motivo,
        note: situation.obs,
      }),
    ),
  });
}

/* ---------------- my PPE ---------------- */

const LEGACY_PPE_TYPE: Record<string, ListedMovementType> = {
  ENTREGA: ListedMovementType.Delivery,
  DEVOLUCAO: ListedMovementType.Return,
  TRANSPORTE: ListedMovementType.Transport,
  DESCARTE: ListedMovementType.Disposal,
};

/**
 * movement status written in Portuguese: by app 3.1.0 (old API codes) and by the app 3.x versions that kept the
 * status as screen text (PENDENTE, EM_TRANSITO, CONCLUIDO, CANCELADO) in the offline bundle
 */
const LEGACY_MOVEMENT_STATUS: Record<string, MovementStatus> = {
  PENDENTE: MovementStatus.Pending,
  EM_TRANSITO: MovementStatus.InTransit,
  CONCLUIDO: MovementStatus.Completed,
  CANCELADO: MovementStatus.Cancelled,
};

/** Portuguese status -> app value (unknown values pass through) */
export const movementStatusFromLegacy = (
  status: string | undefined,
): MovementStatus | string | undefined => fromCode(LEGACY_MOVEMENT_STATUS, status);

export interface LegacyMyPpe {
  colaborador: { pk: number; nome: string; cargo?: string };
  gestor: boolean;
  posse?: {
    material_id: number;
    descricao: string;
    ca?: string | null;
    saldo: number;
    ultima_entrega?: string | null;
    proxima_troca?: string | null;
  }[];
  requisicoes?: {
    id: number;
    codigo?: string;
    tipo: string;
    status: string;
    criado_em?: string;
    concluido_em?: string | null;
    itens?: string;
  }[];
}

export const myPpeFromLegacy = (answer: LegacyMyPpe): MyPpe => ({
  employee: {
    pk: answer.colaborador?.pk,
    name: answer.colaborador?.nome,
    role: answer.colaborador?.cargo,
  },
  isManager: answer.gestor === true,
  holdings: (answer.posse ?? []).map((holding) => ({
    materialId: holding.material_id,
    description: holding.descricao,
    ca: holding.ca,
    balance: holding.saldo,
    lastDeliveryAt: holding.ultima_entrega,
    nextReplacementAt: holding.proxima_troca,
  })),
  movements: (answer.requisicoes ?? []).map((movement) => ({
    id: movement.id,
    code: movement.codigo,
    type: movement.tipo ? (fromCode(LEGACY_PPE_TYPE, movement.tipo) ?? '') : '',
    status: fromCode(LEGACY_MOVEMENT_STATUS, movement.status) ?? '',
    createdAt: movement.criado_em,
    completedAt: movement.concluido_em,
    items: movement.itens,
  })),
});

/* ---------------- warehouse ---------------- */

const LEGACY_MOVEMENT_TYPE: Record<string, MovementType> = {
  ENTREGA: MovementType.Delivery,
  DEVOLUCAO: MovementType.Return,
  DESCARTE: MovementType.Disposal,
};

/** 3.1.0 movement type code -> app value (unknown codes pass through) */
export const movementTypeFromLegacy = (
  code: string | undefined,
): MovementType | string | undefined =>
  code === undefined ? undefined : (LEGACY_MOVEMENT_TYPE[code] ?? code);

/** type of a listed movement in Portuguese (3.1.0 codes, TRANSPORTE of the app 3.x bundle) -> app value */
export const listedMovementTypeFromLegacy = (
  code: string | undefined,
): ListedMovementType | string | undefined => fromCode(LEGACY_PPE_TYPE, code);

const list = (value: unknown): Json[] =>
  Array.isArray(value)
    ? value.filter((item): item is Json => !!item && typeof item === 'object')
    : [];
const str = (value: unknown): string | undefined => (value == null ? undefined : String(value));

const materialFromLegacy = (item: Json): Material => ({
  id: item.id as number,
  code: item.codigo as string | undefined,
  description: item.descricao as string,
  kind: item.tipo as string | undefined,
  ca: item.ca as string | null | undefined,
  caExpiresAt: item.ca_validade as string | null | undefined,
  caExpired: item.ca_vencido as boolean | undefined,
  hasPhoto: item.tem_foto as boolean | undefined,
  exchangeDays: item.troca_dias as number | null | undefined,
  tracksStock: item.controla_estoque as boolean | undefined,
  stock: item.estoque as number | undefined,
  stockByWarehouse: item.estoque_almox as Record<string, number> | undefined,
  minimumStock: item.estoque_minimo as number | null | undefined,
  active: item.ativo as boolean | undefined,
});

const personFromLegacy = (item: Json): PpePerson => ({
  pk: item.pk as number,
  name: item.nome as string,
  badge: item.cracha as string | number | undefined,
  role: item.cargo as string | undefined,
  roleId: item.cargo_id as number | null | undefined,
  company: item.empresa as string | undefined,
  hasFace: item.tem_face as boolean | undefined,
});

const holdingFromLegacy = (item: Json): Holding => ({
  personId: item.pessoa as number | undefined,
  materialId: item.material_id as number,
  description: item.descricao as string | undefined,
  ca: item.ca as string | null | undefined,
  balance: item.saldo as number,
  lastDeliveryAt: item.ultima_entrega as string | null | undefined,
  nextExchangeAt: item.proxima_troca as string | null | undefined,
});

const profileFromLegacy = (item: Json): Profile => ({
  roleId: item.cargo_id as number | undefined,
  materialId: item.material_id as number,
  quantity: item.quantidade as number,
  exchangeDays: item.troca_dias as number | null | undefined,
});

const movementFromLegacy = (item: Json): MovementSummary => ({
  id: item.id as number | string,
  code: item.codigo as string | undefined,
  type: listedMovementTypeFromLegacy(str(item.tipo)),
  status: movementStatusFromLegacy(str(item.status)),
  personId: item.pessoa as number | undefined,
  name: item.nome as string | undefined,
  badge: item.cracha as string | number | undefined,
  warehouse: item.almox as string | null | undefined,
  createdAt: item.criado_em as string | undefined,
  createdBy: item.criado_por as string | undefined,
  completedAt: item.concluido_em as string | null | undefined,
  similarity: item.similaridade as number | null | undefined,
  faceChecked: item.rosto_conferido as boolean | null | undefined,
  items: item.itens as string | undefined,
});

const supportFromLegacy = (item: unknown): SupportData => {
  const support = (item && typeof item === 'object' ? item : {}) as Json;
  return {
    warehouses: list(support.almox).map((row) => ({
      code: row.codigo as string,
      description: row.descricao as string,
      active: row.ativo as boolean | undefined,
    })),
    reasons: list(support.motivos).map((row) => ({
      id: row.id as number,
      code: row.codigo as string | undefined,
      description: row.descricao as string,
      type: row.tipo as number,
      returnsToStock: row.volta_estoque as boolean | undefined,
      active: row.ativo as boolean | undefined,
    })),
  };
};

/** offline bundle of 3.1.0 (the old /api/ppe/offline answer) -> Bundle */
export const bundleFromLegacyApi = (item: Json): Bundle => ({
  generatedAt: item.geradoEm as string | undefined,
  materials: list(item.materiais).map(materialFromLegacy),
  people: list(item.pessoas).map(personFromLegacy),
  profiles: list(item.perfis).map(profileFromLegacy),
  holdings: list(item.posse).map(holdingFromLegacy),
  pending: list(item.pendentes).map(movementFromLegacy),
  stock: list(item.estoque).map((entry) => ({
    warehouse: entry.almox as string,
    materialId: entry.material_id as number,
    quantity: entry.quantidade as number,
  })),
  support: supportFromLegacy(item.apoio),
});
