// a pessoa aberta e o estoque escolhido continuam ao voltar para a tela (como no painel atual)
export const memory: {
  employeeId: number | null;
  warehouse: string;
  mode: "deliver" | "return" | "history";
} = { employeeId: null, warehouse: "", mode: "deliver" };
export function openInDelivery(pk: number) {
  memory.employeeId = pk;
  memory.mode = "deliver";
}
export const todayIso = () => new Date().toISOString().slice(0, 10);
