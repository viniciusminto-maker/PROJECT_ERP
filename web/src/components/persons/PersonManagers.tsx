/* Cadastro de pessoa: marcações que gravam na hora (gestor de pessoas e gestor de materiais/EPI) */
import { useEffect, useState } from "react";
import {
  getPeopleManager,
  getPpeManager,
  setPeopleManager,
  setPpeManager,
} from "../../service/persons";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";

/**
 * marcação "Gestor de pessoas" (PE-13): grava na hora. Quem é gestor altera pessoas pelo app (cadastra, troca ou remove a
 * foto/rosto dos colaboradores) entrando pelo PRÓPRIO rosto, conferido no servidor — sem a senha do site. Desmarcar cancela as
 * liberações que ele já tinha nos aparelhos.
 */
export function PeopleManager({ pk }: { pk: number }) {
  const toast = useToast();
  const [g, setG] = useState<boolean | null>(null);
  useEffect(() => {
    let alive = true;
    getPeopleManager(pk)
      .then((r) => alive && setG(!!r.manager))
      .catch(() => {});
    return () => {
      alive = false;
    };
  }, [pk]);
  if (g === null) return null;
  async function change(v: boolean) {
    setG(v);
    try {
      const r = await setPeopleManager(pk, v);
      toast(r.message ?? "Salvo.");
    } catch (e) {
      setG(!v);
      toast(errorText(e), "erro");
    }
  }
  return (
    <div className="epi-gestor-ck">
      <label className="ck">
        <input
          type="checkbox"
          className="sem-switch"
          checked={g}
          onChange={(e) => void change(e.target.checked)}
        />
        <span>
          <b>
            <i className="ti ti-users" /> Gestor de pessoas
          </b>
          <small className="muted">
            {" "}
            — altera fotos e rostos dos colaboradores pelo app (entra pelo próprio rosto, em
            &quot;Mais opções › Editar fotos&quot;). Grava na hora.
          </small>
        </span>
      </label>
    </div>
  );
}

/** marcação "Gestor de materiais (EPI)": grava na hora (requisições só pelo site ou por gestor, que usa o app) */
export function PpeManager({ pk }: { pk: number }) {
  const toast = useToast();
  const [g, setG] = useState<boolean | null>(null);
  useEffect(() => {
    let alive = true;
    getPpeManager(pk)
      .then((r) => alive && setG(!!r.manager))
      .catch(() => {});
    return () => {
      alive = false;
    };
  }, [pk]);
  if (g === null) return null;
  async function change(v: boolean) {
    setG(v);
    try {
      const r = await setPpeManager(pk, v);
      toast(r.message ?? "Salvo.");
    } catch (e) {
      setG(!v);
      toast(errorText(e), "erro");
    }
  }
  return (
    <div className="epi-gestor-ck">
      <label className="ck">
        <input
          type="checkbox"
          className="sem-switch"
          checked={g}
          onChange={(e) => void change(e.target.checked)}
        />
        <span>
          <b>
            <i className="ti ti-helmet" /> Gestor de materiais (EPI)
          </b>
          <small className="muted">
            {" "}
            — faz requisições e entregas de EPI pelo app (reconhecido pelo rosto, em &quot;Meus
            EPIs&quot;). Grava na hora.
          </small>
        </span>
      </label>
    </div>
  );
}
