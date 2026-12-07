/* barra das sugestões de inclusão (aprovar / recusar) */
import { suggestionTotals, type Sugs } from "../../utils/timesheet/grid";

export function SuggestionsBar({
  sugs,
  onApprove,
  onReject,
}: {
  sugs: Sugs;
  onApprove: (checkedOnly: boolean) => void;
  onReject: () => void;
}) {
  const { nb, nd, zeroed, surplus } = suggestionTotals([...sugs.values()]);
  return (
    <div className="tr-sugbar">
      <i className="ti ti-bulb" />
      <span>
        <b>{nb} batida(s) sugerida(s)</b>
        {nd ? (
          <>
            {" "}
            e <b>{nd} repetida(s)</b> para desconsiderar
          </>
        ) : null}{" "}
        em {sugs.size} dia(s). Cada dia foi <b>simulado com o cálculo</b>: {zeroed} fecha(m) sem
        atraso e sem hora extra
        {surplus
          ? `; ${surplus} ainda fica(m) com desvio que vem das batidas existentes (passe o mouse no dia)`
          : ""}
        .
      </span>
      <button className="btn primary" onClick={() => onApprove(false)}>
        <i className="ti ti-check" /> Aprovar todas
      </button>
      <button
        className="btn ghost"
        onClick={() => onApprove(true)}
        title="Aprova só os dias marcados na caixinha"
      >
        <i className="ti ti-checkbox" /> Aprovar dias marcados
      </button>
      <button className="btn ghost" onClick={onReject}>
        <i className="ti ti-x" /> Recusar
      </button>
    </div>
  );
}
