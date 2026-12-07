/* Pessoa aberta na entrega: dados (itens do cargo, posse, histórico), foto e o modo (entregar/devolver/histórico) */
import { useCallback, useEffect, useState } from "react";
import { blobUrl } from "../../service/api";
import { ppeService } from "../../service/ppe";
import { errorText } from "../../utils/format";
import type { PersonData } from "../../model/ppe";
import { memory } from "./deliveryMemory";
import { useRegister } from "./useRegister";

export function useDeliveryPerson(pk: number) {
  const [D, setD] = useState<PersonData | null>(null);
  const [error, setError] = useState("");
  const [n, setN] = useState(0);
  const [mode, setMode] = useState(memory.mode);
  const [photo, setPhoto] = useState<string | null>(null);
  const reload = useCallback(() => setN((x) => x + 1), []);
  const { registrar: register, elemento: element } = useRegister(reload);

  useEffect(() => {
    let alive = true;
    ppeService
      .employee(pk)
      .then((r) => alive && setD(r))
      .catch((e: unknown) => alive && setError(errorText(e)));
    return () => {
      alive = false;
    };
  }, [pk, n]);
  useEffect(() => {
    let url = "";
    blobUrl(`/api/persons/${pk}/image?w=120`)
      .then((u) => {
        url = u;
        setPhoto(u);
      })
      .catch(() => {});
    return () => {
      if (url) URL.revokeObjectURL(url);
    };
  }, [pk]);

  const changeMode = (m: typeof mode) => {
    memory.mode = m;
    setMode(m);
  };
  return { D, error, mode, changeMode, photo, reload, register, element };
}
