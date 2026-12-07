/* Perfil por cargo em edição: itens (com quantidade e troca), cargos marcados, busca de material e salvar */
import { useEffect, useState } from "react";
import { ppeService } from "../../service/ppe";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import type { Material, Profile } from "../../model/ppe";
import { optionalNumber } from "../../utils/ppe/registrations";

export function useEditProfile(p: Profile, onSaved: () => void) {
  const toast = useToast();
  const [mats, setMats] = useState<Material[]>([]);
  const [code, setCode] = useState(p.code);
  const [description, setDescription] = useState(p.description);
  const [rows, setRows] = useState(() =>
    p.materials.map((m) => ({
      materialId: m.materialId,
      quantity: String(m.quantity),
      replacementDays: m.replacementDays != null ? String(m.replacementDays) : "",
    })),
  );
  const [sel, setSel] = useState(() => new Set(p.jobTitles.map((c) => c.jobTitleId)));
  const [search, setSearch] = useState("");
  const [fc, setFc] = useState("");
  useEffect(() => {
    ppeService
      .materials()
      .then((r) => setMats(r))
      .catch(() => {});
  }, []);
  const matches = search.trim()
    ? mats
        .filter((m) =>
          `${m.description} ${m.code} ${m.caNumber ?? ""}`
            .toLowerCase()
            .includes(search.trim().toLowerCase()),
        )
        .slice(0, 8)
    : [];
  async function save() {
    try {
      const r = await ppeService.saveProfile({
        id: p.id,
        code,
        description,
        materials: rows.map((l) => ({
          materialId: l.materialId,
          quantity: Number(l.quantity) || 1,
          replacementDays: optionalNumber(l.replacementDays),
        })),
        jobTitleIds: [...sel],
      });
      toast(r.message ?? "Perfil salvo.");
      onSaved();
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  return {
    mats,
    code,
    setCode,
    description,
    setDescription,
    rows,
    setRows,
    sel,
    setSel,
    search,
    setSearch,
    fc,
    setFc,
    matches,
    save,
  };
}
