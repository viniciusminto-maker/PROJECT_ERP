/* Peças do formulário de pessoa (mesma marcação do #form-novo do painel atual): rótulo, campo, tabela, tolerância e marcador */
import type { ReactNode } from "react";
import { Field } from "../common/Field";
import { NEW_ITEMS, lookupItem } from "../../utils/persons/person";
import type { PersonState } from "./usePerson";

export function personFormParts(p: PersonState) {
  const { record, lookups, txt, change, empty, setNewItem, setTolerance, toast } = p;
  const caption = (label: string, required: boolean): ReactNode =>
    required ? (
      <>
        {label}
        <span className="req">*</span>
      </>
    ) : (
      label
    );
  const cls = (k: string, required: boolean) =>
    required ? "obrig" + (empty(k) ? " campo-erro" : "") : undefined;
  const entry = (
    k: string,
    label: string,
    props: React.InputHTMLAttributes<HTMLInputElement> = {},
    required = false,
    full = false,
  ) => (
    <Field label={caption(label, required)} className={cls(k, required)} full={full}>
      <input
        name={k}
        required={required}
        value={txt(k)}
        onChange={(e) => change(k, e.target.value)}
        {...props}
      />
    </Field>
  );
  const table = (k: string, type: string, label: string, required: boolean, extra?: ReactNode) => (
    <Field label={caption(label, required)} className={cls(k, required)}>
      <div className="f-row">
        <select
          name={k}
          required={required}
          value={txt(k)}
          onChange={(e) => change(k, e.target.value)}
        >
          <option value="">{required ? "— escolha —" : "—"}</option>
          {(lookups[type] ?? []).map((it) => (
            <option key={it.id} value={String(it.code ?? it.id)}>
              {it.code} · {it.label}
            </option>
          ))}
        </select>
        {NEW_ITEMS[type] ? (
          <button
            type="button"
            className="btn-add"
            title={`Novo(a) ${NEW_ITEMS[type]}`}
            onClick={() => setNewItem(type)}
          >
            +
          </button>
        ) : null}
        {extra}
      </div>
    </Field>
  );
  const toleranceButtons = (field: string, type: "late" | "overtime") => (
    <>
      <button
        type="button"
        className="btn-add"
        title="Nova tolerância (abre a grade)"
        onClick={() => setTolerance({ type, field, id: null })}
      >
        +
      </button>
      <button
        type="button"
        className="btn-add"
        title="Editar a tolerância selecionada"
        onClick={() => {
          const it = lookupItem(
            lookups[type === "late" ? "lateTolerances" : "overtimeTolerances"],
            txt(field),
          );
          if (!it) return toast("Selecione uma tolerância para editar.", "erro");
          setTolerance({ type, field, id: it.id });
        }}
      >
        <i className="ti ti-pencil" />
      </button>
    </>
  );
  const marker = (k: "unhealthy" | "hazardous", label: string) => (
    <div className="f" style={{ justifyContent: "flex-end" }}>
      <label
        style={{ display: "flex", alignItems: "center", gap: 8, height: 36, cursor: "pointer" }}
      >
        <input
          type="checkbox"
          name={k}
          checked={!!record[k]}
          onChange={(e) => change(k, e.target.checked)}
          style={{ width: 15, height: 15, accentColor: "var(--orange)" }}
        />{" "}
        {label}
      </label>
    </div>
  );
  return { caption, cls, entry, table, toleranceButtons, marker };
}

export type PersonFormParts = ReturnType<typeof personFormParts>;
