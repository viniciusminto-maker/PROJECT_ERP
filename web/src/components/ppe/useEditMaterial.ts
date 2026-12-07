/* Cadastro de um material: carrega, consulta o CA na base oficial, salva e guarda a foto (arquivo, link, arraste ou câmera) */
import { useCallback, useEffect, useState } from "react";
import { ApiError } from "../../service/api";
import { ppeService } from "../../service/ppe";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import {
  droppedPhotoLink,
  firstUriLine,
  isCaOutsideRegistry,
  materialBody,
  materialForm,
  nextMaterialCode,
  type MaterialForm,
} from "../../utils/ppe/registrations";
import type { Material, OfficialCa } from "../../model/ppe";
import { readImage } from "./files";
import { forgetPhoto } from "./usePhoto";

export function useEditMaterial(
  id: number | null,
  list: Material[],
  onSaved: (id: number) => void,
) {
  const toast = useToast();
  const [m, setM] = useState<Material | null>(null);
  const [f, setF] = useState<MaterialForm>({
    code: id ? "" : nextMaterialCode(list),
    description: "",
    type: "EPI",
    caNumber: "",
    replacementDays: "",
    minimumStock: "0",
    unitPrice: "",
    controlsStock: true,
    active: true,
  });
  const [ca, setCa] = useState<{ x?: OfficialCa; error?: string; loading?: boolean } | null>(null);
  const [outsideBase, setOutsideBase] = useState<string | null>(null);
  const [url, setUrl] = useState("");
  const [camera, setCamera] = useState(false);
  const [dragOver, setDragOver] = useState(false);
  const [photoVersion, setPhotoVersion] = useState(0);
  const [today] = useState(() => new Date().toISOString().slice(0, 10));

  useEffect(() => {
    if (!id) return;
    ppeService
      .material(id)
      .then((r) => {
        const x = r.material;
        setM(x);
        setF(materialForm(x));
      })
      .catch((e: unknown) => toast(errorText(e), "erro"));
  }, [id, toast]);

  const queryCa = useCallback(async (value: string) => {
    const n = value.replace(/\D/g, "");
    if (!n) return setCa(null);
    setCa({ loading: true });
    try {
      const r = await ppeService.officialCa(n);
      setCa({ x: r.ca });
      setF((x) =>
        x.description.trim() ? x : { ...x, description: (r.ca.equipment ?? "").toUpperCase() },
      );
    } catch (e) {
      setCa({ error: errorText(e) });
    }
  }, []);
  useEffect(() => {
    if (m?.caNumber) {
      const t = setTimeout(() => void queryCa(m.caNumber ?? ""), 0);
      return () => clearTimeout(t);
    }
  }, [m?.caNumber, queryCa]);

  async function save(manualCa = false) {
    try {
      const r = await ppeService.saveMaterial(id, materialBody(f, manualCa));
      toast(r.message ?? "Salvo.");
      setOutsideBase(null);
      onSaved(r.id);
    } catch (e) {
      if (e instanceof ApiError && isCaOutsideRegistry(e, f, manualCa))
        return setOutsideBase(e.message);
      toast(errorText(e), "erro");
    }
  }
  async function savePhoto(body: Record<string, unknown>) {
    if (!id) return;
    try {
      const r = await ppeService.saveMaterialPhoto(id, body);
      toast(r.message ?? "Foto salva.");
      forgetPhoto(id);
      setM((x) => (x ? { ...x, hasPhoto: true } : x));
      setPhotoVersion((v) => v + 1);
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  async function release(e: React.DragEvent) {
    e.preventDefault();
    setDragOver(false);
    const fileObj = e.dataTransfer.files?.[0];
    if (fileObj) return savePhoto({ dataUrl: await readImage(fileObj) });
    const u = firstUriLine(
      e.dataTransfer.getData("text/uri-list") || e.dataTransfer.getData("text/plain") || "",
    );
    const link = droppedPhotoLink(u, e.dataTransfer.getData("text/html") || "");
    if (link) void savePhoto({ url: link });
    else toast("Arraste a foto do equipamento (não o link da página).", "erro");
  }
  const caExpired = !!ca?.x?.validUntil && ca.x.validUntil < today;
  const num = f.caNumber.replace(/\D/g, "");
  return {
    m,
    f,
    setF,
    ca,
    outsideBase,
    setOutsideBase,
    url,
    setUrl,
    camera,
    setCamera,
    dragOver,
    setDragOver,
    photoVersion,
    queryCa,
    save,
    savePhoto,
    release,
    caExpired,
    num,
  };
}
