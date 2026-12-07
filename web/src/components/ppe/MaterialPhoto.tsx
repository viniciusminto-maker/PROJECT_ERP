/* Foto do material (ou o ícone do tipo) e o selo do CA */
import { formatDateBr } from "../../utils/format";
import { materialIcon } from "../../utils/ppe/materials";
import type { Material } from "../../model/ppe";
import { usePhoto } from "./usePhoto";

/** ".epi-foto" (54 px) ou ".epi-foto pq" (40 px): a foto do material ou o ícone do tipo */
export function MaterialPhoto({
  m,
  pq,
}: {
  m: { id?: number; materialId?: number; hasPhoto?: boolean; type?: string };
  pq?: boolean;
}) {
  const url = usePhoto(m.id ?? m.materialId, m.hasPhoto);
  return (
    <span className={"epi-foto" + (pq ? " pq" : "")}>
      {url ? <img src={url} alt="" /> : <i className={"ti ti-" + materialIcon(m.type)} />}
    </span>
  );
}
/** conteúdo de ".epi-foto-grande": a foto ou "sem foto" */
export function LargePhoto({ id, has }: { id: number | null; has?: boolean }) {
  const url = usePhoto(id ?? undefined, !!id && has);
  if (id && has) return <span>{url ? <img src={url} alt="" /> : null}</span>;
  return (
    <>
      <i className="ti ti-photo-off" />
      <small>sem foto</small>
    </>
  );
}

export function TagCA({ m }: { m: Partial<Material> }) {
  if (!m.caNumber) return <span className="tag">sem CA</span>;
  const heading = "Validade " + formatDateBr(m.caValidUntil);
  if (m.caExpired)
    return (
      <span className="tag vermelho" title={heading}>
        CA {m.caNumber} vencido
      </span>
    );
  if (m.caDaysLeft !== null && m.caDaysLeft !== undefined && m.caDaysLeft <= 60)
    return (
      <span className="tag laranja" title={heading}>
        CA {m.caNumber} vence em {m.caDaysLeft} d
      </span>
    );
  return (
    <span className="tag verde" title={heading}>
      CA {m.caNumber}
      {m.caValidUntil ? " · " + formatDateBr(m.caValidUntil) : ""}
    </span>
  );
}
