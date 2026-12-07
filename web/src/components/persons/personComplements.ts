/* Cadastro de pessoa: o que se grava depois que a pessoa existe (foto/rosto e jornada) */
import { ApiError } from "../../service/api";
import { personsService } from "../../service/persons";
import { todayIso, type PersonRecord } from "../../utils/persons/rules";
import type { Photo } from "../../utils/persons/person";
import { descriptors } from "../../service/faceRecognition";
import type { Lookups } from "./Sections";

export interface ComplementsInput {
  photo: Photo;
  newWorkday: { type: string; rosterId: string };
  record: PersonRecord;
  original: PersonRecord;
  lookups: Lookups;
  txt: (k: string) => string;
}

/** foto: os descritores do rosto são calculados aqui; rosto parecido com o de outra pessoa = 409 e o RH confirma */
async function savePhoto(id: number, isNew: boolean, photo: Photo, notices: string[]) {
  if (photo && "remover" in photo && !isNew) await personsService.removeFace(id);
  if (photo && "dataUrl" in photo) {
    let ds: number[][] | null = null;
    let engineFailed = false;
    try {
      ds = await descriptors(photo.dataUrl);
    } catch {
      engineFailed = true;
    }
    const body = { imageBase64: photo.dataUrl, descriptors: ds ?? undefined };
    try {
      await personsService.saveFace(id, body);
    } catch (e) {
      if (!(e instanceof ApiError && e.status === 409 && e.code === "FACE_DUPLICATED")) throw e;
      if (
        !window.confirm(
          e.message +
            "\n\nSalvar esta foto mesmo assim? (só se forem pessoas diferentes, ex.: gêmeos)",
        )
      )
        throw new Error("foto NÃO salva: " + e.message, { cause: e });
      await personsService.saveFace(id, { ...body, force: true });
    }
    if (engineFailed)
      notices.push(
        "A foto foi gravada, mas o leitor de rosto não carregou neste navegador: o reconhecimento facial não vai funcionar com ela. Tente salvar a foto de novo.",
      );
    else if (!ds)
      notices.push(
        "A foto foi gravada, mas nenhum rosto foi detectado nela: o reconhecimento facial não vai funcionar com essa foto.",
      );
  }
}

// depois que a pessoa existe: foto e jornada
export async function complements(
  id: number,
  isNew: boolean,
  notices: string[],
  { photo, newWorkday, record, original, lookups, txt }: ComplementsInput,
) {
  await savePhoto(id, isNew, photo, notices);
  // jornada: cadastro novo com escala -> vigência desde a admissão; troca pelo campo "Horário" -> vigência a partir de hoje
  if (isNew && newWorkday.type === "E") {
    await personsService.setWorkday(id, {
      type: "E",
      rosterId: Number(newWorkday.rosterId),
      start: txt("admissionDate") || todayIso(),
    });
  } else if (!isNew && record.scheduleCode && record.scheduleCode !== original.scheduleCode) {
    const h = (lookups.schedules ?? []).find((x) => String(x.code) === record.scheduleCode);
    if (h) {
      const j = await personsService.setWorkday(id, {
        type: "H",
        scheduleId: h.id,
        start: todayIso(),
      });
      notices.push(
        `O horário foi trocado a partir de hoje; para outra data use a seção Jornada.${j.alerts?.length ? " " + j.alerts.join(" ") : ""}`,
      );
    }
  }
}
