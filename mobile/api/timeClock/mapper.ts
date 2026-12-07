/* Mapper of the time clock answers (contract docs/contrato/messages.md and documents.md). */

/** HR message shown before the punch countdown */
export interface HrMessage {
  id: number;
  text: string;
  /** seconds on screen, as set by HR */
  durationS?: number;
}

/** an item of GET /api/app/messages (AppMessageDTO) */
export interface HrMessageApi {
  id: number;
  text: string;
  /** once | always */
  mode?: string;
  durationSeconds?: number | null;
}

export const hrMessageFromApi = (message: HrMessageApi): HrMessage => ({
  id: message.id,
  text: message.text,
  ...(message.durationSeconds != null ? { durationS: message.durationSeconds } : {}),
});
