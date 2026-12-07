/** localização do aparelho para o termo (até 2,5 s; sem permissão = segue sem) */
export const geolocation = () =>
  new Promise<{ lat: number; lng: number } | null>((ok) => {
    if (!navigator.geolocation) return ok(null);
    const t = setTimeout(() => ok(null), 2500);
    navigator.geolocation.getCurrentPosition(
      (p) => {
        clearTimeout(t);
        ok({ lat: p.coords.latitude, lng: p.coords.longitude });
      },
      () => {
        clearTimeout(t);
        ok(null);
      },
      { timeout: 2400, maximumAge: 60_000 },
    );
  });
