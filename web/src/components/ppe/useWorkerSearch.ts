/* Busca de colaborador (nome ou crachá) com espera de 250 ms entre as teclas */
import { useEffect, useId, useState } from "react";
import { ppeService } from "../../service/ppe";
import type { Worker } from "../../model/ppe";

export function useWorkerSearch(
  value: string | undefined,
  label: string | undefined,
  onChoose: (c: Worker) => void,
) {
  const [q, setQ] = useState(value ?? "");
  const [list, setList] = useState<Worker[] | null>(null);
  const id = useId();
  useEffect(() => {
    const v = q.trim();
    if (v.length < 2 || v === value) return;
    let alive = true;
    const t = setTimeout(() => {
      ppeService
        .searchEmployees(v)
        .then((r) => alive && setList(r ?? []))
        .catch(() => alive && setList([]));
    }, 250);
    return () => {
      alive = false;
      clearTimeout(t);
    };
  }, [q, value]);
  const choose = (p: Worker) => {
    setList(null);
    setQ(label ? p.name : "");
    onChoose(p);
  };
  return { q, setQ, list, setList, id, choose };
}
