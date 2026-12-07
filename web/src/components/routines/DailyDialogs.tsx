/* Janelas do Ponto diário: incluir batidas em lote, abonar, virada da meia-noite e erros do lote */
import { useEffect, useState } from "react";
import { Field } from "../common/Field";
import { formatDateBr, errorText } from "../../utils/format";
import { Modal } from "../common/Modal";
import { useToast } from "../common/Toast";
import { hm } from "../../utils/routines/daily";
import { timesheetOptions } from "./data";
import type { ExcuseResult } from "./useDaily";

export function IncludeBatch({
  n,
  onOk,
  onClose,
}: {
  n: number;
  onOk: (t: string) => void;
  onClose: () => void;
}) {
  const [t, setT] = useState("");
  return (
    <Modal
      title={`Incluir batidas em ${n} colaborador(es)`}
      isOpen
      onClose={onClose}
      width={640}
      footer={
        <>
          <button className="btn ghost" onClick={onClose}>
            Cancelar
          </button>
          <button className="btn primary" disabled={!t.trim()} onClick={() => onOk(t)}>
            Continuar
          </button>
        </>
      }
    >
      <Field label="Horas (separe por espaço, ex.: 08:00 12:00 13:00 17:00)">
        <input
          value={t}
          autoFocus
          autoComplete="off"
          onChange={(e) => setT(e.target.value)}
          onKeyDown={(e) => e.key === "Enter" && t.trim() && onOk(t)}
        />
      </Field>
    </Modal>
  );
}

export function Excuse({
  title,
  onOk,
  onClose,
}: {
  title: string;
  onOk: (r: ExcuseResult) => void;
  onClose: () => void;
}) {
  const toast = useToast();
  const [op, setOp] = useState<Awaited<ReturnType<typeof timesheetOptions>> | null>(null);
  const [f, setF] = useState({ source: "", target: "", justification: "", hours: "" });
  useEffect(() => {
    timesheetOptions()
      .then(setOp)
      .catch((e: unknown) => toast(errorText(e), "erro"));
  }, [toast]);
  const ev = (op?.events ?? []).map((e) => (
    <option key={e.id} value={String(e.id)}>
      {e.code} – {e.description}
    </option>
  ));
  return (
    <Modal
      title={title}
      isOpen
      onClose={onClose}
      width={640}
      footer={
        <>
          <button className="btn ghost" onClick={onClose}>
            Cancelar
          </button>
          <button
            className="btn primary"
            onClick={() => {
              if (!f.source || !f.target)
                return toast("Escolha o evento a abonar e o evento de abono.", "erro");
              if (f.hours && hm(f.hours) === null)
                return toast("Horas inválidas: use HH:MM.", "erro");
              onOk({
                source: Number(f.source),
                target: Number(f.target),
                justification: f.justification ? Number(f.justification) : null,
                hours: f.hours,
              });
            }}
          >
            Abonar
          </button>
        </>
      }
    >
      <div className="fgrid">
        <Field label="Evento a abonar (ex.: Faltas, Atrasos)">
          <select value={f.source} onChange={(e) => setF({ ...f, source: e.target.value })}>
            <option value="">— escolha —</option>
            {ev}
          </select>
        </Field>
        <Field label="Evento de abono (para onde vão as horas)">
          <select value={f.target} onChange={(e) => setF({ ...f, target: e.target.value })}>
            <option value="">— escolha —</option>
            {ev}
          </select>
        </Field>
        <Field label="Justificativa">
          <select
            value={f.justification}
            onChange={(e) => setF({ ...f, justification: e.target.value })}
          >
            <option value="">—</option>
            {(op?.justifications ?? []).map((j) => (
              <option key={j.id} value={String(j.id)}>
                {j.description}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Horas (vazio = o dia inteiro)">
          <input
            value={f.hours}
            placeholder="HH:MM"
            onChange={(e) => setF({ ...f, hours: e.target.value })}
          />
        </Field>
      </div>
    </Modal>
  );
}

/** batida menor que a anterior: pergunta se pertence ao mesmo dia ou vira para o seguinte */
export function RolloverModal({
  isOpen,
  day,
  onClose,
  onChoose,
}: {
  isOpen: boolean;
  day: string;
  onClose: () => void;
  onChoose: (sameDay: boolean) => void;
}) {
  return (
    <Modal
      title="Batida depois da meia-noite?"
      isOpen={isOpen}
      onClose={onClose}
      width={640}
      footer={
        <>
          <button className="btn ghost" onClick={onClose}>
            Cancelar
          </button>
          <button className="btn ghost" onClick={() => onChoose(true)}>
            Mesmo dia (sem virada)
          </button>
          <button className="btn primary" onClick={() => onChoose(false)}>
            Ao dia {formatDateBr(day)}, virando para o dia seguinte
          </button>
        </>
      }
    >
      <div style={{ fontSize: 13.5, color: "var(--text-fg)", lineHeight: 1.5 }}>
        Há batida menor que a anterior do dia. Ela pertence a qual dia?
      </div>
    </Modal>
  );
}

/** falhas do processamento em lote (um por colaborador) */
export function ErrorsModal({ errors, onClose }: { errors: string[]; onClose: () => void }) {
  return (
    <Modal
      title="Alguns não foram feitos"
      isOpen={errors.length > 0}
      onClose={onClose}
      width={640}
      footer={
        <button className="btn primary" onClick={onClose}>
          Entendi
        </button>
      }
    >
      <div
        style={{
          fontSize: 13.5,
          color: "var(--text-fg)",
          lineHeight: 1.5,
          maxHeight: 300,
          overflow: "auto",
        }}
      >
        {errors.map((x, i) => (
          <div key={i}>{x}</div>
        ))}
      </div>
    </Modal>
  );
}
