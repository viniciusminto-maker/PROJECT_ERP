import { useEffect, useState } from "react";
import { errorText } from "../../utils/format";
import { RegistrationList } from "./shared";
import type { ClassHour } from "./othersTypes";
import { EditClassHour } from "./EditClassHour";
import { listRegistrations } from "../../service/registrations";

/* ================= HORA-AULA ================= */
export function ClassHours() {
  const [items, setItems] = useState<ClassHour[] | null>(null);
  const [error, setError] = useState("");
  const [edit, setEdit] = useState<number | "novo" | null>(null);
  const [n, setN] = useState(0);
  useEffect(() => {
    listRegistrations<ClassHour[]>("classHours")
      .then((r) => setItems(Array.isArray(r) ? r : []))
      .catch((e: unknown) => setError(errorText(e)));
  }, [n]);
  if (edit !== null && items)
    return (
      <EditClassHour
        id={edit === "novo" ? null : edit}
        list={items}
        onClose={() => {
          setEdit(null);
          setN((x) => x + 1);
        }}
        onSaved={(isNew) => {
          setEdit(isNew);
          setN((x) => x + 1);
        }}
      />
    );
  return (
    <RegistrationList
      title="Hora-aula"
      sub="Períodos de aula dos professores: horário, quanto vale, tolerâncias e os eventos de aula dada, não dada e falta"
      columns={["Código", "Descrição", "Horário", "Vale", "Professores"]}
      items={items}
      error={error}
      empty={
        <>
          Nenhuma hora-aula cadastrada. Clique em <b>Novo</b>.
        </>
      }
      onNewItem={() => setEdit("novo")}
      onOpen={(h) => setEdit(h.id)}
      row={(h) => [
        h.code,
        <b key="d">{h.description}</b>,
        `${h.start} às ${h.end}`,
        `${h.minutes} min`,
        <span
          key="p"
          className={"tag" + (h.teacherCount ? " azul" : "")}
          title="Professores com esta aula de hoje em diante"
        >
          {h.teacherCount ?? 0}
        </span>,
      ]}
    />
  );
}
