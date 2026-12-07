import { Field } from "../common/Field";
import { formatDateBr, formatDateTimeBr } from "../../utils/format";
import { Modal } from "../common/Modal";
import {
  requestDays,
  STATUS,
  statusClass,
  type AppRequest,
  type TimesheetOptions,
} from "../../utils/requests/rules";
import { useRequestCard } from "./useRequestCard";
import { AllowanceForm, MarkingForm } from "./RequestForms";

export function Card({
  x,
  opt,
  onDone,
  onPhoto,
}: {
  x: AppRequest;
  opt: TimesheetOptions;
  onDone: () => void;
  onPhoto: (url: string) => void;
}) {
  const {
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
  } = useRequestCard(x, onDone);
  const days = requestDays(x, formatDateBr);
  return (
    <div className={"panel-card solic-card" + (pendingItem ? "" : " feito")}>
      <div className="solic-cab">
        <span className={"tag " + typeColor}>
          <i className={"ti " + icon} /> {caption}
        </span>
        <b>{x.name}</b>
        <small className="muted">
          crachá {x.badge}
          {x.payrollCode ? " · Folha " + x.payrollCode : ""}
          {x.company ? " · " + x.company : ""}
        </small>
        <span className={"solic-st " + statusClass(x.status)}>{STATUS[x.status] ?? x.status}</span>
      </div>
      <div className="solic-corpo">
        {x.hasPhoto ? (
          <img
            src={thumbnail ?? undefined}
            alt="foto do atestado"
            title="Clique para ampliar"
            className="solic-foto"
            onClick={() => thumbnail && onPhoto(thumbnail)}
          />
        ) : null}
        <div>
          <div>
            <b>{x.type === "MEDICAL_CERTIFICATE" ? "Dias" : "Dia"}:</b> {days}
            {requestedHours.length ? (
              <>
                {" "}
                · <b>Hora(s):</b> {requestedHours.join(", ")}
              </>
            ) : null}
          </div>
          {x.sourceEventDescription ? (
            <div>
              <b>Evento a abonar:</b> {x.sourceEventDescription}
            </div>
          ) : null}
          <div>
            <b>Motivo:</b> {x.reason}
          </div>
          <small className="muted">
            pedido em {formatDateTimeBr(x.createdAt)}
            {x.decidedAt
              ? ` · respondido em ${formatDateTimeBr(x.decidedAt)} por ${x.decidedBy ?? ""}`
              : ""}
          </small>
          {x.result ? (
            <div className="muted">
              <i className="ti ti-check" /> {x.result}
            </div>
          ) : null}
          {x.answer ? (
            <div>
              <b>Resposta:</b> {x.answer}
            </div>
          ) : null}
        </div>
      </div>
      {pendingItem ? (
        <>
          {x.type === "MISSING_PUNCH" ? (
            <MarkingForm
              opt={opt}
              hours={hours}
              setHours={setHours}
              justItem={justItem}
              setJustItem={setJustItem}
              remaining={remaining}
            />
          ) : (
            <AllowanceForm
              x={x}
              opt={opt}
              origin={origin}
              setOrigin={setOrigin}
              destination={destination}
              setDestination={setDestination}
              justItem={justItem}
              setJustItem={setJustItem}
              fullDay={fullDay}
              setFullDay={setFullDay}
              allowanceHours={allowanceHours}
              setAllowanceHours={setAllowanceHours}
              remaining={remaining}
            />
          )}
          <div className="solic-bts">
            <button className="btn ghost" onClick={() => setRejection("")}>
              <i className="ti ti-x" /> Recusar
            </button>
            <button className="btn primary" onClick={approve} disabled={busy}>
              <i className="ti ti-check" /> {busy ? "Aplicando…" : "Aprovar e lançar"}
            </button>
          </div>
        </>
      ) : null}
      <Modal
        title="Recusar a solicitação"
        isOpen={rejection !== null}
        onClose={() => setRejection(null)}
        footer={
          <>
            <button className="btn ghost" onClick={() => setRejection(null)}>
              Cancelar
            </button>
            <button className="btn perigo" onClick={reject}>
              <i className="ti ti-x" /> Recusar
            </button>
          </>
        }
      >
        <Field label="Motivo da recusa (o colaborador vê no app)" full>
          <textarea
            rows={3}
            value={rejection ?? ""}
            onChange={(e) => setRejection(e.target.value)}
            autoFocus
          />
        </Field>
      </Modal>
    </div>
  );
}
