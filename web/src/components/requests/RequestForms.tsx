import { Field } from "../common/Field";
import type { AppRequest, Option, TimesheetOptions } from "../../utils/requests/rules";

function List({
  l,
  value,
  empty,
  onChange,
  missing,
}: {
  l?: Option[];
  value: string;
  empty: string;
  onChange: (v: string) => void;
  missing?: boolean;
}) {
  return (
    <select
      value={value}
      onChange={(e) => onChange(e.target.value)}
      className={missing ? "campo-vazio" : undefined}
    >
      <option value="">{empty}</option>
      {(l ?? []).map((o) => (
        <option key={o.id ?? o.code ?? o.description} value={String(o.id ?? "")}>
          {o.code != null && o.code !== "" ? `${o.code} – ` : ""}
          {o.description}
        </option>
      ))}
    </select>
  );
}

/** marcação esquecida: horas a incluir e justificativa */
export function MarkingForm({
  opt,
  hours,
  setHours,
  justItem,
  setJustItem,
  remaining,
}: {
  opt: TimesheetOptions;
  hours: string;
  setHours: (v: string) => void;
  justItem: string;
  setJustItem: (v: string) => void;
  remaining: string[];
}) {
  return (
    <div className="solic-form">
      <Field label="Hora(s) a incluir">
        <input
          value={hours}
          onChange={(e) => setHours(e.target.value)}
          placeholder="08:00, 12:00"
        />
      </Field>
      <Field label="Justificativa da inclusão *" style={{ flex: 2 }}>
        <List
          l={opt.punchReasons}
          value={justItem}
          empty="— escolha —"
          onChange={setJustItem}
          missing={remaining.includes("just")}
        />
      </Field>
    </div>
  );
}

/** abono/atestado: evento a abonar, evento de abono, justificativa e horas */
export function AllowanceForm({
  x,
  opt,
  origin,
  setOrigin,
  destination,
  setDestination,
  justItem,
  setJustItem,
  fullDay,
  setFullDay,
  allowanceHours,
  setAllowanceHours,
  remaining,
}: {
  x: AppRequest;
  opt: TimesheetOptions;
  origin: string;
  setOrigin: (v: string) => void;
  destination: string;
  setDestination: (v: string) => void;
  justItem: string;
  setJustItem: (v: string) => void;
  fullDay: boolean;
  setFullDay: (v: boolean) => void;
  allowanceHours: string;
  setAllowanceHours: (v: string) => void;
  remaining: string[];
}) {
  return (
    <div className="solic-form">
      <Field
        label={
          <>
            Evento a abonar *
            {x.sourceEventId ? (
              <>
                {" "}
                <small className="muted">(escolhido pelo colaborador)</small>
              </>
            ) : null}
          </>
        }
      >
        <List
          l={opt.events}
          value={origin}
          empty="— ex.: Faltas, Atrasos —"
          onChange={setOrigin}
          missing={remaining.includes("origem")}
        />
      </Field>
      <Field label="Evento de abono *">
        <List
          l={opt.events}
          value={destination}
          empty="— para onde vão as horas —"
          onChange={setDestination}
          missing={remaining.includes("destino")}
        />
      </Field>
      <Field label="Justificativa">
        <List l={opt.justifications} value={justItem} empty="— escolha —" onChange={setJustItem} />
      </Field>
      <label className="ck" style={{ alignSelf: "flex-end" }}>
        <input type="checkbox" checked={fullDay} onChange={(e) => setFullDay(e.target.checked)} />{" "}
        Dia inteiro
      </label>
      {!fullDay ? (
        <Field label="Horas" className="curto">
          <input
            value={allowanceHours}
            onChange={(e) => setAllowanceHours(e.target.value)}
            placeholder="02:00"
          />
        </Field>
      ) : null}
    </div>
  );
}
