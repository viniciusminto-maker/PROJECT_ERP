import type { useOrigins } from "./useOrigins";

export function OriginSelect({
  orig,
  value,
  onChange,
}: {
  orig: ReturnType<typeof useOrigins>["orig"];
  value: string;
  onChange: (v: string) => void;
}) {
  return (
    <select value={value} onChange={(e) => onChange(e.target.value)}>
      {orig.loading ? (
        <option value="">— buscando bancos… —</option>
      ) : orig.error ? (
        <option value="">Erro: {orig.error}</option>
      ) : orig.sources.length ? (
        <>
          <option value="">— escolha o banco —</option>
          {orig.sources.map((b) => (
            <option key={b.name} value={b.name}>
              {b.name} — {b.employeeCount} funcionário(s)
            </option>
          ))}
        </>
      ) : (
        <option value="">Nenhum banco do Saturno neste servidor</option>
      )}
    </select>
  );
}
