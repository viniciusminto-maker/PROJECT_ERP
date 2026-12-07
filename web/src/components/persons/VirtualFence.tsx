/* Cerca virtual (src/js/cerca.js): várias cercas por colaborador (centro + raio), toque no mapa marca o centro */
import { useRef } from "react";
import { Field } from "../common/Field";
import { meters } from "../../utils/persons/extras";
import { useVirtualFence } from "./useVirtualFence";
import { formatDateTimeBr } from "../../utils/format";

/* ---------- cerca virtual ---------- */
export function VirtualFence({ pk }: { pk: number }) {
  const box = useRef<HTMLDivElement>(null);
  const {
    d,
    error,
    sel,
    form,
    setForm,
    center,
    mapError,
    choose,
    radius,
    ed,
    save,
    deactivate,
    pickLast,
  } = useVirtualFence(pk, box);
  if (error) return <div className="msg-vazio">{error}</div>;
  return (
    <div className="cerca-box">
      <div style={{ minWidth: 0 }}>
        {mapError ? <div className="msg-vazio">{mapError}</div> : null}
        <div className="cerca-mapa" ref={box} />
      </div>
      <div className="cerca-lado">
        <div className="cerca-lista">
          {d?.fences.map((c) => (
            <button
              key={c.id}
              type="button"
              className={"btn sm " + (c.id === sel ? "primary" : "ghost")}
              title={c.active ? "Ativa" : "Desativada"}
              onClick={() => choose(c.id)}
            >
              <i className={"ti " + (c.active ? "ti-circle-dashed" : "ti-circle-off")} />{" "}
              {c.name || "Cerca " + c.id} · {meters(c.radius)}
            </button>
          ))}
          <button
            type="button"
            className={"btn sm " + (sel === 0 ? "primary" : "ghost")}
            onClick={() => choose(0)}
          >
            <i className="ti ti-plus" /> Nova cerca
          </button>
        </div>
        <Field label="Nome do local (opcional)">
          <input
            maxLength={80}
            placeholder="Ex.: Matriz, Obra Centro"
            value={form.name}
            onChange={(e) => setForm({ ...form, name: e.target.value })}
          />
        </Field>
        <div className="f">
          <label htmlFor={"cerca-raio-" + pk}>Raio (metros, sem limite)</label>
          <input
            id={"cerca-raio-" + pk}
            type="number"
            min={1}
            step="any"
            value={form.radius}
            onChange={(e) => setForm({ ...form, radius: e.target.value })}
          />
          <small>{radius >= 1000 ? `= ${meters(radius)}` : ""}</small>
        </div>
        <label className="ck">
          <input
            type="checkbox"
            checked={form.active}
            onChange={(e) => setForm({ ...form, active: e.target.checked })}
          />{" "}
          Cerca ativa
        </label>
        <button
          type="button"
          className="btn ghost sm"
          disabled={!d?.lastLocation}
          title={
            d?.lastLocation
              ? "Última batida em " + formatDateTimeBr(d.lastLocation.at)
              : "Ainda sem batida com local"
          }
          onClick={pickLast}
        >
          <i className="ti ti-map-pin" /> Usar local da última batida
        </button>
        <button type="button" className="btn primary" onClick={() => void save()}>
          <i className="ti ti-device-floppy" /> {ed ? "Salvar cerca" : "Adicionar cerca"}
        </button>
        {ed?.active ? (
          <button type="button" className="btn ghost sm" onClick={() => void deactivate()}>
            <i className="ti ti-x" /> Desativar esta cerca
          </button>
        ) : null}
        <div className="cerca-info">
          {center
            ? `Centro: ${center.lat.toFixed(5)}, ${center.lng.toFixed(5)}`
            : "Toque no mapa para marcar o centro do novo local."}
        </div>
      </div>
    </div>
  );
}
