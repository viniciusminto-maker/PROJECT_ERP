/* Foto do material: rota protegida -> blob (uma vez por material enquanto a página estiver aberta) */
import { useEffect, useState } from "react";
import { ppeService } from "../../service/ppe";

const photos = new Map<number, Promise<string | null>>();
export const forgetPhoto = (id: number) => photos.delete(id);
function photoUrl(id: number) {
  let p = photos.get(id);
  if (!p) {
    p = ppeService
      .materialPhoto(id)
      .then((r) => r.blob())
      .then((b) => URL.createObjectURL(b))
      .catch(() => null);
    photos.set(id, p);
  }
  return p;
}
export function usePhoto(id: number | undefined, has: boolean | undefined) {
  const [url, setUrl] = useState<string | null>(null);
  useEffect(() => {
    if (!has || !id) return;
    let alive = true;
    photoUrl(id).then((u) => alive && setUrl(u));
    return () => {
      alive = false;
    };
  }, [id, has]);
  return has ? url : null;
}
