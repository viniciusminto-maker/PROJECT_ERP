import type { CodeItem } from "../../model/timesheet";
import { codeLabel } from "../../utils/timesheet/dayFields";

/** select de motivo da batida com o "+" para criar um novo ali mesmo */
export function JustificationSelect({
  value,
  onChange,
  reasons,
  onNew,
  id,
}: {
  value: string;
  onChange: (v: string) => void;
  reasons: CodeItem[];
  onNew: () => Promise<string | null>;
  id?: string;
}) {
  return (
    <div className="f-row">
      <select id={id} value={value} onChange={(e) => onChange(e.target.value)} style={{ flex: 1 }}>
        <option value="">— escolha a justificativa —</option>
        {reasons.map((j) => (
          <option key={j.id} value={String(j.id ?? 0)}>
            {codeLabel(j)}
          </option>
        ))}
      </select>
      <button
        type="button"
        className="btn-add"
        title="Nova justificativa"
        onClick={async () => {
          const n = await onNew();
          if (n) onChange(n);
        }}
      >
        +
      </button>
    </div>
  );
}
