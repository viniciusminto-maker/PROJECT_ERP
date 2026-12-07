/* Mensagens para o app (src/js/mensagens.js): aparecem no app antes da confirmação do ponto */
import { Field } from "../common/Field";
import { br, messageSeen as seen } from "../../utils/persons/extras";
import { useAppMessages } from "./useAppMessages";

/* ---------- mensagens para o app ---------- */
export function AppMessages({ pk }: { pk: number }) {
  const { list, error, v, setV, add, deactivate } = useAppMessages(pk);
  return (
    <>
      <div className="msg-nova">
        <div className="f" style={{ gridColumn: "1/-1" }}>
          <label htmlFor={"msg-texto-" + pk}>
            Mensagem (aparece no app antes de confirmar o ponto)
          </label>
          <textarea
            id={"msg-texto-" + pk}
            rows={2}
            maxLength={600}
            value={v.text}
            placeholder="Ex.: Traga o atestado amanhã no RH."
            onChange={(e) => setV({ ...v, text: e.target.value })}
          />
        </div>
        <Field label="Mostrar">
          <select value={v.mode} onChange={(e) => setV({ ...v, mode: e.target.value })}>
            <option value="always">Toda vez que bater o ponto</option>
            <option value="once">Só uma vez (até dar OK)</option>
          </select>
        </Field>
        <Field label="Fica aberta (segundos)">
          <input
            type="number"
            min={3}
            max={120}
            value={v.durationSeconds}
            onChange={(e) => setV({ ...v, durationSeconds: e.target.value })}
          />
        </Field>
        <Field label="De">
          <input
            type="date"
            value={v.start}
            onChange={(e) => setV({ ...v, start: e.target.value })}
          />
        </Field>
        <Field label="Até">
          <input type="date" value={v.end} onChange={(e) => setV({ ...v, end: e.target.value })} />
        </Field>
        <div className="f msg-bt">
          <button type="button" className="btn primary" onClick={() => void add()}>
            <i className="ti ti-send" /> Adicionar
          </button>
        </div>
      </div>
      <div>
        {error ? (
          <div className="msg-vazio">{error}</div>
        ) : !list ? (
          <div className="msg-vazio">Carregando…</div>
        ) : !list.length ? (
          <div className="msg-vazio">Nenhuma mensagem para este colaborador.</div>
        ) : (
          list.map((m) => (
            <div key={m.id} className={"msg-it" + (m.active ? "" : " off")}>
              <div>
                <b>{m.text}</b>
                <small>
                  {m.mode === "once" ? "Só uma vez" : "Toda vez que bater o ponto"} · aberta{" "}
                  {m.durationSeconds || 10} s
                  {m.start || m.end
                    ? ` · ${m.start ? "de " + br(m.start) : ""} ${m.end ? "até " + br(m.end) : ""}`
                    : ""}{" "}
                  · {seen(m)}
                </small>
              </div>
              {m.active ? (
                <button
                  type="button"
                  className="btn ghost sm"
                  title="Desativar"
                  aria-label="Desativar mensagem"
                  onClick={() => void deactivate(m.id)}
                >
                  <i className="ti ti-x" />
                </button>
              ) : null}
            </div>
          ))
        )}
      </div>
    </>
  );
}
