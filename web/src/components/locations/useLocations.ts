import { useEffect, useMemo, useRef, useState } from "react";
import type * as Leaflet from "leaflet";
import { employeesQuery, locationsService } from "../../service/locations";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { useMap } from "../../hooks/useMap";
import {
  clocksByDay,
  initialFilter,
  outsideFilter,
  type Filter,
  type LocationEmployees,
  type LocationFilters,
  type PersonData,
} from "../../utils/locations/format";
import { drawPerson } from "./drawPerson";

let keep: Filter | null = null;

/** filtros, lista de colaboradores, pontos do escolhido, mapa e exportação */
export function useLocations() {
  const toast = useToast();
  const [opt, setOpt] = useState<LocationFilters>({ companies: [], departments: [] });
  const [f, setF] = useState<Filter>(() => keep ?? initialFilter());
  const [search, setSearch] = useState(f);
  const [list, setList] = useState<{
    k: string;
    items?: LocationEmployees["items"];
    erro?: string;
  } | null>(null);
  const [pk, setPk] = useState<number | null>(null);
  const [data, setData] = useState<{ k: string; d?: PersonData; erro?: string } | null>(null);
  const [exporting, setExporting] = useState(false);
  const box = useRef<HTMLDivElement>(null);
  const { m, erro: mapError } = useMap(box);
  const punches = useRef(new Map<string, Leaflet.Marker>());

  useEffect(() => {
    locationsService
      .filters()
      .then((o) => setOpt({ companies: o.companies ?? [], departments: o.departments ?? [] }))
      .catch(() => {});
  }, []);

  // "outside" só vai quando marcado (como o antigo fora=1)
  const listKey = employeesQuery(search);
  useEffect(() => {
    let alive = true;
    locationsService
      .employees(listKey)
      .then((d) => {
        if (!alive) return;
        const items = d.items ?? [];
        setList({ k: listKey, items });
        setPk((p) =>
          p !== null && items.some((x) => x.personId === p)
            ? p
            : items.length === 1
              ? (items[0]?.personId ?? null)
              : p,
        );
      })
      .catch((e: unknown) => alive && setList({ k: listKey, erro: errorText(e) }));
    return () => {
      alive = false;
    };
  }, [listKey]);

  const personKey = pk === null ? "" : `${pk}|${search.from}|${search.until}`;
  useEffect(() => {
    if (pk === null) return;
    let alive = true;
    locationsService
      .person(pk, search.from, search.until)
      .then(
        (d) =>
          alive &&
          setData({
            k: personKey,
            d: { ...d, points: d.points ?? [], signatures: d.signatures ?? [] },
          }),
      )
      .catch((e: unknown) => alive && setData({ k: personKey, erro: errorText(e) }));
    return () => {
      alive = false;
    };
  }, [personKey, pk, search.from, search.until]);

  const current = data?.k === personKey ? data : null;
  const outsideOnly = search.outside;
  const d = useMemo(() => outsideFilter(current, outsideOnly), [current, outsideOnly]);

  // desenha no mapa os pontos, assinaturas e cercas do colaborador escolhido
  useEffect(() => {
    if (!m) return;
    const { L, mapa: map } = m;
    const layer = L.layerGroup().addTo(map);
    punches.current.clear();
    if (d) drawPerson(L, map, layer, d, punches.current);
    return () => {
      layer.remove();
    };
  }, [m, d]);

  function viewOnMap(k: string) {
    const mk = punches.current.get(k);
    if (mk && m) {
      m.mapa.setView(mk.getLatLng(), 17);
      mk.openPopup();
    }
  }
  const query = (n: Filter) => {
    keep = n;
    setF(n);
    setSearch(n);
  };
  async function exportData() {
    setExporting(true);
    try {
      const r = await locationsService.inconsistencies(search);

      const n = Number(r.headers.get("x-lines")) || 0;
      if (!n) {
        toast("Nenhum ponto fora da cerca no período.");
        return;
      }
      const name =
        /filename="([^"]+)"/.exec(r.headers.get("content-disposition") ?? "")?.[1] ??
        "inconsistencias.csv";
      const a = document.createElement("a");
      a.href = URL.createObjectURL(await r.blob());
      a.download = name;
      a.click();
      setTimeout(() => URL.revokeObjectURL(a.href), 60_000);
      toast(`Planilha baixada: ${n} ponto(s) fora da cerca.`, "ok");
    } catch (e) {
      toast(errorText(e), "erro");
    } finally {
      setExporting(false);
    }
  }

  const items = list?.k === listKey ? list : null;
  const withLocationCount = items?.items?.filter((x) => x.withLocation).length ?? 0;
  const outside = items?.items?.reduce((s, x) => s + (x.outside ?? 0), 0) ?? 0;
  const byDay = clocksByDay(d?.points);
  return {
    opt,
    f,
    setF,
    pk,
    setPk,
    exporting,
    box,
    mapError,
    current,
    outsideOnly,
    d,
    viewOnMap,
    query,
    exportData,
    items,
    withLocationCount,
    outside,
    byDay,
  };
}
