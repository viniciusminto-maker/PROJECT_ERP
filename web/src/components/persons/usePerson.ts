/* Estado, carga e ações da tela de cadastro de pessoa (novo ou edição) */
import { useCallback, useEffect, useRef, useState } from "react";
import { useLocation, useNavigate } from "react-router";
import { blobUrl, ApiError } from "../../service/api";
import { personsService } from "../../service/persons";
import { listLookups, listRegistrations } from "../../service/registrations";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import {
  isValidCpf,
  missing,
  EMPTY_RECORD,
  toRecord,
  saveBody,
  digitsOnly,
  doubleLinkText,
  type PersonDetail,
  type PersonRecord,
} from "../../utils/persons/rules";
import {
  BLOCKS,
  blocksWithAbsence,
  blockSummaries,
  isDirty,
  lookupItem,
  lookupLabel,
  missingInBlock,
  photoSource,
  suggestionRecord,
  type OtherCpfs,
  type PersonSuggestions,
  type Photo,
} from "../../utils/persons/person";
import { readFile, downscale } from "../../service/faceRecognition";
import type { Roster, Lookups } from "./Sections";
import { complements } from "./personComplements";

export function usePerson(pk: number | null) {
  const toast = useToast();
  const navigate = useNavigate();
  const place = useLocation();
  const [record, setRecord] = useState<PersonRecord>(EMPTY_RECORD);
  const [original, setOriginal] = useState<PersonRecord>(EMPTY_RECORD);
  const [loaded, setLoaded] = useState(false);
  const [lookups, setLookups] = useState<Lookups>({});
  const [rosters, setRosters] = useState<Roster[]>([]);
  const [msg, setMsg] = useState("");
  const [tried, setTried] = useState(false);
  const [saving, setSaving] = useState(false);
  const [alertMsg, setAlertMsg] = useState<string>(() =>
    ((place.state as { avisos?: string[] } | null)?.avisos ?? []).join("\n"),
  );
  const [currentPhoto, setCurrentPhoto] = useState<string | null>(null);
  const [photo, setPhoto] = useState<Photo>(null);
  const [camera, setCamera] = useState(false);
  const [newWorkday, setNewWorkday] = useState({ type: "H", rosterId: "" });
  const [newItem, setNewItem] = useState<string | null>(null);
  const [tolerance, setTolerance] = useState<{
    type: "late" | "overtime";
    field: string;
    id: number | null;
  } | null>(null);
  const [otherCpfs, setOtherCpfs] = useState<OtherCpfs | null>(null);
  const [workdayVersion, setWorkdayVersion] = useState(0);
  const [openItems, setOpenItems] = useState<Set<number>>(() => new Set([0]));
  const file = useRef<HTMLInputElement>(null);
  const lkRef = useRef(lookups);
  useEffect(() => {
    lkRef.current = lookups;
  }, [lookups]);

  const loadLookups = useCallback(() => listLookups<Lookups>().then(setLookups), []);

  useEffect(() => {
    loadLookups().catch((e: unknown) => setMsg("Tabelas do cadastro: " + errorText(e)));
    listRegistrations<Roster[]>("rosters")
      .then((r) => setRosters(Array.isArray(r) ? r : []))
      .catch(() => {});
    if (pk) {
      personsService
        .get<PersonDetail>(pk)
        .then((r) => {
          const f = toRecord(r);
          setRecord(f);
          setOriginal(f);
          setLoaded(true);
        })
        .catch((e: unknown) => setMsg(errorText(e)));
      let url = "";
      blobUrl(`/api/persons/${pk}/image?w=220`)
        .then((u) => {
          url = u;
          setCurrentPhoto(u);
        })
        .catch(() => {});
      return () => {
        if (url) URL.revokeObjectURL(url);
      };
    }
    // colaborador NOVO já vem com o próximo crachá livre e os valores mais usados da base
    personsService
      .suggestions<PersonSuggestions>()
      .then((r) => {
        const s = suggestionRecord(r);
        setRecord((f) => ({ ...f, ...s }));
      })
      .catch(() => {})
      .finally(() => setLoaded(true));
  }, [pk, loadLookups]);

  // a jornada mudou (vigência nova/excluída): o campo Horário passa a mostrar o horário vigente hoje
  const toWorkday = useCallback((scheduleId: number | null) => {
    const h = (lkRef.current.schedules ?? []).find((x) => x.id === scheduleId);
    if (!h) return;
    setRecord((f) => ({ ...f, scheduleCode: String(h.code) }));
    setOriginal((f) => ({ ...f, scheduleCode: String(h.code) }));
  }, []);

  const change = (k: string, v: string | boolean) => setRecord((f) => ({ ...f, [k]: v }));
  const txt = (k: string) => String(record[k] ?? "");
  const empty = (k: string) => tried && !txt(k).trim();
  const dirty = isDirty(record, original, photo);

  async function checkCpf() {
    setOtherCpfs(null);
    const cpf = digitsOnly(record.cpf).slice(-11);
    if (cpf.length !== 11 || record.dualLink) return;
    try {
      const r = await personsService.cpfLinks<OtherCpfs>(cpf, pk ?? 0);
      if (r.others?.length) setOtherCpfs(r);
    } catch {
      /* só um aviso: sem ele a API ainda recusa o CPF repetido */
    }
  }
  const markDouble = (n?: number | null) => {
    setRecord((f) => ({
      ...f,
      dualLink: true,
      linkNumber: n ? String(n) : String(f.linkNumber || "1"),
    }));
    setOtherCpfs(null);
  };

  /* ---------- foto ---------- */
  async function chooseFile(f: File | undefined) {
    if (!f) return;
    if (!/image\/(jpeg|png)/.test(f.type)) return toast("Escolha uma imagem JPG ou PNG.", "erro");
    if (f.size > 8 * 1024 * 1024) return toast("A imagem deve ter no máximo 8 MB.", "erro");
    try {
      setPhoto({ dataUrl: await downscale(await readFile(f)) });
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }

  async function save() {
    setTried(true);
    const absence = missing(record);
    if (absence.length) {
      // abre os blocos com campo faltando (como o painel atual)
      const withAbsence = blocksWithAbsence(record);
      setOpenItems((a) => new Set([...a, 0, ...withAbsence]));
      return setMsg("Preencha: " + absence.join(", ") + ".");
    }
    if (record.dualLink && digitsOnly(record.cpf).length !== 11)
      return setMsg("Duplo vínculo: informe o CPF (11 dígitos).");
    if (!pk && newWorkday.type === "E" && !newWorkday.rosterId)
      return setMsg("Escolha a escala da pessoa (ou mude o tipo de jornada para Horário).");
    setMsg("");
    setSaving(true);
    try {
      const body = saveBody(record);
      const r = await personsService.save(pk, body);
      const id = pk ?? r.id;
      const notices: string[] = r.warning ? [r.warning] : [];
      try {
        await complements(id, !pk, notices, { photo, newWorkday, record, original, lookups, txt });
      } catch (e) {
        notices.push("Pessoa salva, mas: " + errorText(e));
      }
      toast(pk ? "Alteração salva." : "Cadastro criado.");
      if (!pk) return navigate(`/persons/${id}`, { replace: true, state: { avisos: notices } });
      setOriginal(record);
      setPhoto(null);
      setWorkdayVersion((v) => v + 1);
      if (notices.length) setAlertMsg(notices.join("\n"));
      if (photo) {
        const u = await blobUrl(`/api/persons/${id}/image?w=220`).catch(() => null);
        setCurrentPhoto((old) => {
          if (old) URL.revokeObjectURL(old);
          return u;
        });
      }
    } catch (e) {
      if (e instanceof ApiError && e.details.field === "dualLink") void checkCpf();
      setMsg(errorText(e));
    } finally {
      setSaving(false);
    }
  }

  function goBack() {
    if (dirty && !window.confirm("Há alterações não salvas. Sair mesmo assim?")) return;
    navigate("/persons");
  }

  const dv = doubleLinkText(record);
  const teacher = record.category === "3"; // professor: horas-aula e aulas no lugar do horário e da jornada
  const photoImg = photoSource(photo, currentPhoto);

  /* ---------- blocos que recolhem/expandem (cadastro-facil.js): resumo e o que falta em cada um ---------- */
  const option = (k: string, type: string) => lookupLabel(lookupItem(lookups[type], txt(k)));
  const summaries = blockSummaries(txt, option);
  const badCpf = !!digitsOnly(record.cpf) && !isValidCpf(digitsOnly(record.cpf).slice(-11));
  const missingIn = (i: number) => missingInBlock(i, txt, teacher, pk, newWorkday);
  const everything = openItems.size === BLOCKS.length;
  const title = txt("name").trim() || (pk ? "Editar colaborador" : "Novo colaborador");

  return {
    pk,
    toast,
    record,
    setRecord,
    original,
    loaded,
    lookups,
    rosters,
    msg,
    tried,
    saving,
    alertMsg,
    setAlertMsg,
    currentPhoto,
    photo,
    setPhoto,
    camera,
    setCamera,
    newWorkday,
    setNewWorkday,
    newItem,
    setNewItem,
    tolerance,
    setTolerance,
    otherCpfs,
    setWorkdayVersion,
    workdayVersion,
    openItems,
    setOpenItems,
    file,
    loadLookups,
    toWorkday,
    change,
    txt,
    empty,
    dirty,
    checkCpf,
    markDouble,
    chooseFile,
    save,
    goBack,
    dv,
    teacher,
    photoImg,
    summaries,
    badCpf,
    missingIn,
    everything,
    title,
  };
}

export type PersonState = ReturnType<typeof usePerson>;
