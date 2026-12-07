/*
 * Filtros das telas de log: o estado da tela já usa os nomes dos parâmetros da API (docs/contrato/log.md).
 */

/** filtros do log de alterações (GET /api/log) + o nome do colaborador escolhido, que só a tela usa */
export interface ChangeLogFilter {
  from: string;
  to: string;
  module: string;
  user: string;
  action: string;
  personId: string;
  personName: string;
  q: string;
  page: number;
}

/** filtros do log do sistema (GET /api/log/system) */
export interface SystemLogFilter {
  from: string;
  to: string;
  type: string;
  table: string;
  observation: string;
  login: string;
  ip: string;
  user: string;
  id: string;
  page: number;
}

/** query string do log de alterações: o filtro sem o nome do colaborador */
export const changeLogQuery = ({ personName: _personName, ...f }: ChangeLogFilter) => f;

/** query string do log do sistema: o filtro com o Nº sem espaços */
export const systemLogQuery = (f: SystemLogFilter) => ({ ...f, id: f.id.trim() });
