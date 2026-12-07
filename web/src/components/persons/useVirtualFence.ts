/* Estado, carga, mapa e gravação das cercas virtuais de um colaborador */
import { useCallback, useEffect, useRef, useState, type RefObject } from "react";
import type * as Leaflet from "leaflet";
import { personsService } from "../../service/persons";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { esc, useMap } from "../../hooks/useMap";
import { fenceTarget, meters } from "../../utils/persons/extras";

/** cerca de GET /api/persons/{personId}/geofence (FenceDTO) */
export interface PersonFence {
  id: number;
  lat: number;
  lng: number;
  radius: number;
  name?: string | null;
  active: boolean;
}
/** GET /api/persons/{personId}/geofence (PersonGeofenceDTO), com `fences` sempre preenchido */
export interface FenceData {
  fences: PersonFence[];
  lastLocation: { lat: number; lng: number; accuracy?: number | null; at: string } | null;
}

export function useVirtualFence(pk: number, box: RefObject<HTMLDivElement | null>) {
  const toast = useToast();
  const [d, setD] = useState<FenceData | null>(null);
  const [error, setError] = useState("");
  const [sel, setSel] = useState<number | undefined>(undefined); // undefined = a primeira; 0 = nova
  const [form, setForm] = useState({ name: "", radius: "200", active: true });
  const [center, setCenter] = useState<{ lat: number; lng: number } | null>(null);
  const { m, erro: mapError } = useMap(box);

  const load = useCallback(
    async (choose?: number) => {
      try {
        const r = await personsService.geofence<
          Partial<FenceData> & { fence?: PersonFence | null }
        >(pk);
        const fences = r.fences ?? (r.fence ? [r.fence] : []);
        setD({ fences, lastLocation: r.lastLocation ?? null });
        const target = fenceTarget(fences, choose);
        setSel(target ? target.id : 0);
        setForm({
          name: target?.name ?? "",
          radius: String(target?.radius ?? 200),
          active: target ? target.active : true,
        });
        setCenter(target ? { lat: target.lat, lng: target.lng } : null);
      } catch (e) {
        setError(errorText(e));
      }
    },
    [pk],
  );
  useEffect(() => {
    const t = setTimeout(() => void load(), 0);
    return () => clearTimeout(t);
  }, [load]);

  function choose(id: number) {
    const c = d?.fences.find((x) => x.id === id);
    setSel(c ? c.id : 0);
    setForm({ name: c?.name ?? "", radius: String(c?.radius ?? 200), active: c ? c.active : true });
    setCenter(c ? { lat: c.lat, lng: c.lng } : null);
  }
  const radius = Math.max(1, Number(form.radius) || 200);
  const ed = d?.fences.find((c) => c.id === sel) ?? null;

  // cercas que não estão em edição (cinza, clique escolhe) e a última batida; enquadra ao trocar de cerca
  const chooseRef = useRef(choose);
  useEffect(() => {
    chooseRef.current = choose;
  });
  useEffect(() => {
    if (!m || !d) return;
    const { L, mapa: map } = m;
    const layer = L.featureGroup().addTo(map);
    for (const c of d.fences.filter((x) => x.id !== sel)) {
      L.circle([c.lat, c.lng], {
        radius: c.radius,
        color: c.active ? "#64748b" : "#cbd5e1",
        weight: 1.5,
        dashArray: "4 6",
        fillOpacity: c.active ? 0.06 : 0.02,
      })
        .bindTooltip(
          `${esc(c.name || "Cerca " + c.id)} · ${meters(c.radius)}${c.active ? "" : " (desativada)"}`,
        )
        .on("click", () => chooseRef.current(c.id))
        .addTo(layer);
    }
    if (d.lastLocation)
      L.circleMarker([d.lastLocation.lat, d.lastLocation.lng], {
        radius: 6,
        color: "#6366f1",
        fillOpacity: 0.8,
      })
        .bindTooltip("Última batida")
        .addTo(layer);
    const current = d.fences.find((c) => c.id === sel);
    const b = L.latLngBounds([]);
    if (current) b.extend(L.latLng(current.lat, current.lng).toBounds(current.radius * 2)); // círculo fora do mapa não tem getBounds
    layer.eachLayer((l) => {
      if ("getBounds" in l) b.extend((l as Leaflet.Circle).getBounds());
    });
    if (b.isValid()) map.fitBounds(b, { padding: [20, 20], maxZoom: 17 });
    else if (d.lastLocation) map.setView([d.lastLocation.lat, d.lastLocation.lng], 16);
    return () => {
      layer.remove();
    };
  }, [m, d, sel]);
  // círculo em edição
  useEffect(() => {
    if (!m || !center) return;
    const c = m.L.circle([center.lat, center.lng], {
      radius: radius,
      color: "#c2c9d8",
      weight: 2,
      dashArray: "6 6",
      fillColor: "#1fc3a4",
      fillOpacity: 0.12,
    }).addTo(m.mapa);
    return () => {
      c.remove();
    };
  }, [m, center, radius]);
  // toque no mapa marca o centro
  useEffect(() => {
    if (!m) return;
    const h = (e: Leaflet.LeafletMouseEvent) => setCenter({ lat: e.latlng.lat, lng: e.latlng.lng });
    m.mapa.on("click", h);
    return () => {
      m.mapa.off("click", h);
    };
  }, [m]);

  async function save() {
    if (!center) {
      toast("Toque no mapa para marcar o centro da cerca.", "erro");
      return;
    }
    try {
      const j = await personsService.saveGeofence<{ message?: string; fences?: PersonFence[] }>(
        pk,
        {
          id: ed?.id,
          lat: center.lat,
          lng: center.lng,
          radius: radius,
          name: form.name,
          active: form.active,
        },
      );
      toast(j.message ?? "Cerca salva.", "ok");
      void load(ed ? ed.id : Math.max(...(j.fences ?? []).map((c) => c.id)));
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  async function deactivate() {
    if (!ed) return;
    try {
      await personsService.deactivateGeofence(pk, ed.id);
      toast("Cerca desativada.", "ok");
      void load(ed.id);
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  function pickLast() {
    if (!d?.lastLocation || !m) return;
    setCenter({ lat: d.lastLocation.lat, lng: d.lastLocation.lng });
    m.mapa.setView([d.lastLocation.lat, d.lastLocation.lng], 17);
  }
  return {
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
  };
}
