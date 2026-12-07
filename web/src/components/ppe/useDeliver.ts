/* EPI › Entregar e devolver: a pessoa aberta e a busca pelo rosto (câmera -> reconhecimento -> escolha) */
import { useState } from "react";
import { clockingService } from "../../service/clocking";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import {
  faceLinks,
  faceOptions as buildFaceOptions,
  similarityPct,
  type FaceSearchResult,
} from "../../utils/ppe/delivery";
import { memory } from "./deliveryMemory";
import { useSupportData } from "./useSupportData";

export function useDeliver() {
  const toast = useToast();
  const { supportData, error } = useSupportData();
  const [pk, setPk] = useState<number | null>(memory.employeeId);
  const [face, setFace] = useState(false);
  const [faceOptions, setFaceOptions] = useState<{
    title: string;
    ops: Array<{ employeeId: number; name: string; detail: string }>;
  } | null>(null);

  async function toFace(d: number[] | null) {
    setFace(false);
    if (!d) return toast("Rosto não lido: de frente, com boa luz, e tente de novo.", "erro");
    try {
      const r = await clockingService.recognize<FaceSearchResult>(d, true);

      const empLink = faceLinks(r);
      if (r.matched && r.best && (!empLink || empLink.length === 1)) {
        toast(`Encontrado: ${r.best.name} (${similarityPct(r.best.distance)})`);
        return handleOpen(Number(empLink?.[0]?.employeeId ?? r.best.employeeId));
      }
      const ops = buildFaceOptions(r, empLink);
      if (!ops.length)
        return toast(
          "Ninguém parecido entre os rostos cadastrados. Busque pelo nome ou crachá.",
          "erro",
        );
      setFaceOptions({
        title: r.matched
          ? "Escolha o vínculo"
          : "Rostos mais parecidos — confira e escolha a pessoa",
        ops,
      });
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  const handleOpen = (n: number) => {
    memory.employeeId = n;
    setPk(n);
  };
  return { supportData, error, pk, face, setFace, faceOptions, setFaceOptions, toFace, handleOpen };
}
