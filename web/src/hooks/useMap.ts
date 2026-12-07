/* Mapa (Leaflet 1.9.4 + OpenStreetMap), carregado só quando uma tela com mapa abre. A CSP libera as imagens de *.tile.openstreetmap.org. */
import { useEffect, useState, type RefObject } from "react";
import type * as Leaflet from "leaflet";
import { errorText } from "../utils/format";

export type L = typeof Leaflet;
let loadPromise: Promise<L> | null = null;
export const leaflet = (): Promise<L> =>
  (loadPromise ??= Promise.all([import("leaflet"), import("leaflet/dist/leaflet.css")])
    .then(([m]) => m as unknown as L)
    .catch((e: unknown) => {
      loadPromise = null;
      throw e;
    }));

/** texto seguro para popups/tooltips do Leaflet (que recebem HTML) */
export const esc = (s: unknown) =>
  String(s ?? "").replace(
    /[&<>"']/g,
    (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c] ?? c,
  );
export const BRAZIL: [number, number] = [-15.8, -47.9];

/** cria o mapa dentro do elemento e o desfaz ao sair; acompanha o tamanho do elemento (acordeão, tela redimensionada) */
export function useMap(el: RefObject<HTMLDivElement | null>) {
  const [m, setM] = useState<{ L: L; mapa: Leaflet.Map } | null>(null);
  const [error, setError] = useState("");
  useEffect(() => {
    let alive = true;
    let map: Leaflet.Map | null = null;
    let obs: ResizeObserver | null = null;
    leaflet()
      .then((L) => {
        const target = el.current;
        if (!alive || !target) return;
        map = L.map(target, { worldCopyJump: true }).setView(BRAZIL, 4);
        L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
          maxZoom: 19,
          attribution: "&copy; OpenStreetMap",
        }).addTo(map);
        obs = new ResizeObserver(() => map?.invalidateSize());
        obs.observe(target);
        setM({ L, mapa: map });
      })
      .catch((e: unknown) => alive && setError("Mapa indisponível: " + errorText(e)));
    return () => {
      alive = false;
      obs?.disconnect();
      map?.remove();
    };
  }, [el]);
  return { m, erro: error };
}
