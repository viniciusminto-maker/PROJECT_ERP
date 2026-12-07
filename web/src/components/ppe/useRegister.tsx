/*
 * Registrar um movimento (entrega, devolução, descarte, transporte): confirma (fotos ou senha + assinatura), cria e
 * conclui. Recusado na conclusão: entrega fica como requisição pendente; os outros são cancelados (nada fica pela metade).
 */
import { useState } from "react";
import { ppeService } from "../../service/ppe";
import { errorText } from "../../utils/format";
import type { ConfirmData, MovementCreated } from "../../model/ppe";
import { Confirmation } from "./Confirmation";
import { geolocation } from "./geolocation";
import { Result } from "./Result";

export function useRegister(onFinish: () => void) {
  const [request, setRequest] = useState<{ body: Record<string, unknown>; name: string } | null>(
    null,
  );
  const [end, setEnd] = useState<{ title: string; text: string; term?: number } | null>(null);
  const register = (body: Record<string, unknown>, name: string) => setRequest({ body, name });
  async function finish(confirmData: ConfirmData) {
    if (!request) return;
    const { body, name } = request;
    setRequest(null);
    let mov: MovementCreated;
    try {
      mov = await ppeService.createMovement(body);
    } catch (e) {
      return setEnd({ title: "Não foi possível", text: errorText(e) });
    }
    const geo = await geolocation();
    try {
      const r = await ppeService.completeMovement(mov.id, { ...confirmData, geo });
      setEnd({ title: `${name} registrada`, text: r.message ?? "Pronto.", term: mov.id });
    } catch (e) {
      if (body.type !== "DELIVERY") {
        await ppeService
          .cancelMovement(mov.id, { reason: "Confirmação não concluída: " + errorText(e) })
          .catch(() => {});
        setEnd({
          title: "Não foi possível concluir",
          text: errorText(e) + "\n\nNada foi registrado: corrija e faça de novo.",
        });
      } else
        setEnd({
          title: "Não foi possível concluir",
          text:
            errorText(e) +
            "\n\nA requisição ficou pendente em EPI › Movimentos para entregar depois.",
        });
    }
    onFinish();
  }
  const element = (
    <>
      {request ? (
        <Confirmation
          title={request.name}
          onCancel={() => setRequest(null)}
          onReady={(c) => void finish(c)}
        />
      ) : null}
      <Result r={end} onClose={() => setEnd(null)} />
    </>
  );
  return { registrar: register, elemento: element };
}
