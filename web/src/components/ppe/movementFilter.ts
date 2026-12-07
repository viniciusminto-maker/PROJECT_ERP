/* Filtros da tela de movimentos (ficam enquanto a página estiver aberta; o painel pode pedir "pendentes") */
import { daysAgoIso as days } from "../../utils/ppe/dashboard";

/** filtros com os nomes dos parâmetros da API (status e type em inglês; from/to aaaa-mm-dd) */
export const initialFilter = () => ({ status: "", type: "", q: "", from: days(29), to: days(0) });
// os filtros ficam enquanto a página estiver aberta; o painel pode pedir "pendentes"
export const movementFilter = { atual: initialFilter() };
/** o painel abre os movimentos já filtrando os pendentes */
export function fetchPending() {
  movementFilter.atual = { ...movementFilter.atual, status: "PENDING" };
}
