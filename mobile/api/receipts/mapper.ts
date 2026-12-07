/* Mapper of the punch receipt (Portaria 671, art. 79) as the server sends it (ReceiptDataDTO, docs/contrato/fiscal.md). */
import type { Receipt } from '../../types/punch.ts';
import { defined } from '../../utils/object.ts';

/** employer (name, CNPJ/CPF, CNO/CAEPF) or worker (name, CPF in "doc"; cno null) */
interface ReceiptPartyApi {
  name?: string;
  doc?: string;
  cno?: string | null;
}

export interface ReceiptApi {
  title?: string;
  serial?: string;
  nsr?: string | number;
  employer?: ReceiptPartyApi | null;
  location?: string;
  worker?: ReceiptPartyApi | null;
  /** "dd/mm/yyyy hh:mm:ss" */
  punchTime?: string;
  recordedAt?: string;
  inpi?: string;
  hash?: string;
  signed?: boolean;
}

export function receiptFromApi(receipt: ReceiptApi): Receipt {
  return defined<Receipt>({
    title: receipt.title,
    punchedAt: receipt.punchTime,
    nsr: receipt.nsr,
    series: receipt.serial,
    hash: receipt.hash,
    location: receipt.location,
    inpi: receipt.inpi,
    signed: receipt.signed,
    employer: receipt.employer
      ? defined({
          name: receipt.employer.name,
          document: receipt.employer.doc,
          cno: receipt.employer.cno ?? undefined,
        })
      : undefined,
    worker: receipt.worker
      ? defined({ name: receipt.worker.name, cpf: receipt.worker.doc })
      : undefined,
  });
}
