/* ---------- sobreaviso: várias datas num mini calendário, o mesmo horário em cada uma ---------- */
import { useEffect, useState } from "react";
import { timesheetService } from "../../service/timesheet";
import { Notice } from "../common/Notice";
import { Field } from "../common/Field";
import { errorText } from "../../utils/format";
import { normTime } from "../../utils/timesheet/hours";
import { readLS, storeLS } from "../../utils/timesheet/storage";
import { onCallHours } from "../../utils/timesheet/navigation";
import { Buttons, TimesheetModal } from "./TimesheetModal";
import { MiniCalendar } from "./MiniCalendar";
import type { Execute } from "./types";
import type { OnCallDTO } from "../../model/timesheet";

const fmt = (s: string) =>
  new Date(s).toLocaleString("pt-BR", {
    day: "2-digit",
    month: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
  });

function OnCallList({
  items,
  onRemove,
}: {
  items: OnCallDTO[] | null;
  onRemove: (id: number) => void;
}) {
  return (
    <div className="sa-lista">
      {items === null ? (
        <small>Carregando os sobreavisos do período…</small>
      ) : !items.length ? (
        <small>Nenhum sobreaviso no período.</small>
      ) : (
        <>
          <h5>Já lançados no período ({items.length})</h5>
          {items.map((x) => (
            <div key={x.id} className="sa-it">
              <span>
                {fmt(x.start)} → {fmt(x.end)}
              </span>
              <button
                type="button"
                className="btn ghost sm"
                title="Excluir este sobreaviso"
                onClick={() => onRemove(x.id)}
              >
                <i className="ti ti-trash" />
              </button>
            </div>
          ))}
        </>
      )}
    </div>
  );
}

export function OnCall({
  pk,
  name,
  selected,
  start,
  end,
  execute,
  call,
  onChanged,
  onClose,
}: {
  pk: number;
  name: string;
  selected: string[];
  start: string;
  end: string;
  execute: Execute;
  call: (url: string, body?: unknown) => Promise<unknown>;
  onChanged: () => void;
  onClose: () => void;
}) {
  const lastHours = onCallHours(readLS<unknown>("sobreaviso", null));
  const [hi, setHi] = useState(lastHours.start);
  const [hf, setHf] = useState(lastHours.end);
  const [chosen, setChosen] = useState(() => new Set(selected));
  const [items, setItems] = useState<OnCallDTO[] | null>(null);
  const [error, setError] = useState("");
  const [version, setVersion] = useState(0);

  useEffect(() => {
    let alive = true;
    timesheetService
      .onCall(pk, start, end)
      .then((j) => alive && setItems(j))
      .catch((e: unknown) => alive && setError(errorText(e)));
    return () => {
      alive = false;
    };
  }, [pk, start, end, version]);

  async function remove(id: number) {
    try {
      await call("/api/timesheet/onCall/delete", { employeeId: pk, ids: [id] });
      onChanged();
      setVersion((v) => v + 1);
    } catch (e) {
      setError(errorText(e));
    }
  }
  function include() {
    const a = normTime(hi);
    const b = normTime(hf);
    if (!a || !b) return setError("Informe o início e o fim no formato HH:MM.");
    if (!chosen.size) return setError("Escolha pelo menos uma data no calendário.");
    // inicio/fim also kept: a tab still on the previous panel version reads them
    storeLS("sobreaviso", { start: a, end: b, inicio: a, fim: b });
    onClose();
    execute("/api/timesheet/onCall", {
      employeeId: pk,
      start: a,
      end: b,
      dates: [...chosen].sort(),
    });
  }
  return (
    <TimesheetModal
      title="Sobreaviso"
      sub={`${name} · escolha as datas no calendário: o mesmo horário é lançado em cada uma (fim menor que o início = termina no dia seguinte).`}
      onClose={onClose}
      buttons={<Buttons onClose={onClose} ok="Incluir sobreaviso" onOk={include} />}
    >
      <div className="sa-linha">
        <Field label="Início">
          <input
            value={hi}
            maxLength={5}
            placeholder="18:00"
            onChange={(e) => setHi(e.target.value)}
            onBlur={() => setHi(normTime(hi) ?? hi)}
          />
        </Field>
        <Field label="Fim">
          <input
            value={hf}
            maxLength={5}
            placeholder="07:00"
            onChange={(e) => setHf(e.target.value)}
            onBlur={() => setHf(normTime(hf) ?? hf)}
          />
        </Field>
      </div>
      <MiniCalendar chosen={chosen} onChange={setChosen} initial={selected[0] ?? start} />
      <OnCallList items={items} onRemove={remove} />
      <Notice text={error} />
    </TimesheetModal>
  );
}
