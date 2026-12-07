/* Dispositivos do ponto (celulares/tablets que entram pelo QR): chamadas de /api/devices */
import { api } from "./api";

/** item de GET /api/devices (DeviceDTO); companyIds vazio = todas */
export interface Device {
  id: number;
  name: string;
  tenant: string;
  location?: string | null;
  active: boolean;
  createdAt?: string | null;
  lastUsedAt?: string | null;
  companyIds?: number[] | null;
}
/** item de GET /api/registrations/companies (os campos que a tela de dispositivos usa) */
export interface DeviceCompany {
  id: number;
  code?: number | null;
  legalName?: string | null;
  tradeName?: string | null;
}
/** conteúdo do QR que o app lê */
export interface DeviceQr {
  v: number;
  base: string;
  deviceToken: string;
}
/** POST /api/devices (201) */
export interface DeviceCreated {
  id: number;
  name: string;
  tenant: string;
  location?: string | null;
  qr: DeviceQr;
}
/** corpo do POST /api/devices */
export interface DeviceCreate {
  name: string;
  location: string;
  companyIds: number[];
  tenant?: string;
}

export const devicesService = {
  list: () => api<Device[]>("/api/devices"),
  /** empresas para escolher quais rostos o aparelho recebe */
  companies: () => api<DeviceCompany[]>("/api/registrations/companies"),
  create: (body: DeviceCreate) => api<DeviceCreated>("/api/devices", { body }),
  /** gera de novo o QR do aparelho */
  qr: (id: number) => api<{ qr: DeviceQr }>(`/api/devices/${id}/qr`, { body: {} }),
  deactivate: (id: number) => api(`/api/devices/${id}`, { method: "DELETE" }),
  reactivate: (id: number) => api(`/api/devices/${id}/reactivate`, { body: {} }),
};
