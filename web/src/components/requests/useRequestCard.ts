import { useEffect, useState } from "react";
import { blobUrl } from "../../service/api";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import {
  allowanceApproval,
  missingAllowanceFields,
  missingPunchApproval,
  TYPE,
  type AppRequest,
} from "../../utils/requests/rules";
import { remember } from "./remember";
import { approveRequest, rejectRequest } from "../../service/requests";

/** estado de uma solicitação: campos para aprovar, foto, aprovar e recusar */
export function useRequestCard(x: AppRequest, onDone: () => void) {
  const toast = useToast();
  const pendingItem = x.status === "PENDING";
  const requestedHours = Array.isArray(x.hours) ? x.hours : [];
  const [hours, setHours] = useState(requestedHours.join(", "));
  const [justItem, setJustItem] = useState(() =>
    remember(x.type === "MISSING_PUNCH" ? "motivo" : "just"),
  );
  const [origin, setOrigin] = useState(() => String(x.sourceEventId ?? remember("origem")));
  const [destination, setDestination] = useState(() => remember("destino"));
  const [fullDay, setFullDay] = useState(true);
  const [allowanceHours, setAllowanceHours] = useState("");
  const [remaining, setRemaining] = useState<string[]>([]);
  const [busy, setBusy] = useState(false);
  const [thumbnail, setThumbnail] = useState<string | null>(null);
  const [rejection, setRejection] = useState<string | null>(null);
  const [caption, icon, typeColor] = TYPE[x.type] ?? [x.type, "ti-help", ""];

  useEffect(() => {
    if (!x.hasPhoto) return;
    let url = "";
    blobUrl(`/api/solicitations/${x.id}/photo`)
      .then((u) => setThumbnail((url = u)))
      .catch(() => {});
    return () => {
      if (url) URL.revokeObjectURL(url);
    };
  }, [x.id, x.hasPhoto]);

  async function approve() {
    let body: Record<string, unknown>;
    if (x.type === "MISSING_PUNCH") {
      if (!justItem)
        return (
          setRemaining(["just"]),
          toast("Escolha a justificativa da inclusão (Portaria 671).", "erro")
        );
      body = missingPunchApproval(justItem, hours);
      remember("motivo", justItem);
    } else {
      const f = missingAllowanceFields(origin, destination);
      if (f.length)
        return (setRemaining(f), toast("Escolha o evento a abonar e o evento de abono.", "erro"));
      body = allowanceApproval(origin, destination, justItem, fullDay, allowanceHours);
      if (!x.sourceEventId) remember("origem", origin);
      remember("destino", destination);
      if (justItem) remember("just", justItem);
    }
    setBusy(true);
    try {
      const r = await approveRequest(x.id, body);
      toast(r.message ?? "Aprovada.");
      onDone();
    } catch (e) {
      toast(errorText(e), "erro");
    } finally {
      setBusy(false);
    }
  }

  async function reject() {
    if (!rejection?.trim()) return toast("Escreva o motivo da recusa.", "erro");
    try {
      const r = await rejectRequest(x.id, rejection.trim());
      toast(r.message ?? "Recusada.");
      setRejection(null);
      onDone();
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  return {
    pendingItem,
    requestedHours,
    hours,
    setHours,
    justItem,
    setJustItem,
    origin,
    setOrigin,
    destination,
    setDestination,
    fullDay,
    setFullDay,
    allowanceHours,
    setAllowanceHours,
    remaining,
    busy,
    thumbnail,
    rejection,
    setRejection,
    caption,
    icon,
    typeColor,
    approve,
    reject,
  };
}
