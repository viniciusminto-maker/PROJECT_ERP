import type * as Leaflet from "leaflet";
import { BRAZIL, esc, type L as LeafletModule } from "../../hooks/useMap";
import { day, time, type PersonData } from "../../utils/locations/format";

/** desenha no mapa os pontos, assinaturas e cercas do colaborador escolhido */
export function drawPerson(
  L: LeafletModule,
  map: Leaflet.Map,
  layer: Leaflet.LayerGroup,
  d: PersonData,
  punches: Map<string, Leaflet.Marker>,
) {
  const name = d.person.name;
  const icon = (color: string, txt: string) =>
    L.divIcon({
      className: "loc-ic",
      html: `<span style="background:${color}"><b>${esc(txt)}</b></span>`,
      iconSize: [28, 28],
      iconAnchor: [14, 28],
      popupAnchor: [0, -26],
    });
  const b: Array<[number, number]> = [];
  for (const c of d.fences ?? (d.fence ? [d.fence] : [])) {
    L.circle([c.lat, c.lng], {
      radius: c.radius,
      color: "#1e2a44",
      weight: 2,
      dashArray: "6 6",
      fillColor: "#1fc3a4",
      fillOpacity: 0.07,
    })
      .bindTooltip(`${esc(c.name || "Cerca virtual")} · raio ${esc(c.radius)} m`)
      .addTo(layer);
    b.push([c.lat, c.lng]);
  }
  d.points.forEach((x, i) => {
    if (x.lat === null || x.lat === undefined || x.lng === null || x.lng === undefined) return;
    const mk = L.marker([x.lat, x.lng], {
      icon: icon(x.outside ? "#ef4444" : "#1fc3a4", time(x.at).slice(0, 2)),
    }).bindPopup(
      `<b>Ponto ${day(x.at)} ${time(x.at)}</b><br>${esc(name)}${x.accuracy ? `<br>Precisão ±${esc(x.accuracy)} m` : ""}${x.distance !== null && x.distance !== undefined ? `<br>${x.outside ? '<b style="color:#dc2626">FORA da cerca</b>' : "Dentro da cerca"} · ${esc(x.distance)} m do centro${x.location ? " de " + esc(x.location) : ""}` : ""}<br><a href="https://www.google.com/maps?q=${esc(x.lat)},${esc(x.lng)}" target="_blank" rel="noopener">Abrir no Google Maps</a>`,
    );
    mk.addTo(layer);
    punches.set("p" + i, mk);
    b.push([x.lat, x.lng]);
    if (x.accuracy && x.accuracy < 2000)
      L.circle([x.lat, x.lng], {
        radius: x.accuracy,
        color: "#1fc3a4",
        weight: 1,
        fillOpacity: 0.08,
      }).addTo(layer);
  });
  d.signatures.forEach((a, i) => {
    if (a.lat === null || a.lat === undefined || a.lng === null || a.lng === undefined) return;
    const mk = L.marker([a.lat, a.lng], { icon: icon("#6366f1", "✍") }).bindPopup(
      `<b>Assinatura ${day(a.at)} ${time(a.at)}</b><br>${esc(a.title)}`,
    );
    mk.addTo(layer);
    punches.set("a" + i, mk);
    b.push([a.lat, a.lng]);
  });
  map.invalidateSize();
  if (b.length) map.fitBounds(b, { padding: [40, 40], maxZoom: 17 });
  else map.setView(BRAZIL, 4);
}
