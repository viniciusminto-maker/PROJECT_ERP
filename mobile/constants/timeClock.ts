/* Times of the punch flow (camera screen, countdown, CPF confirmation, menu). */
import { MINUTE_MS, SECOND_MS } from './time.ts';

/** how the punch countdown ended */
export const CountdownResult = { Confirmed: 'confirmed', Cancelled: 'cancelled' } as const;
export type CountdownResult = (typeof CountdownResult)[keyof typeof CountdownResult];

/** what the subtitle of the punch screen says: just information, or that the face was recognized (single employment) */
export const SubtitleStatus = { Info: 'info', Recognized: 'recognized' } as const;
export type SubtitleStatus = (typeof SubtitleStatus)[keyof typeof SubtitleStatus];

/** after a cancelled punch (or no employment chosen) the same face does not start a new one for this long */
export const CANCEL_COOLDOWN_MS = 15 * SECOND_MS;
/** cancelled punch: back to the menu after this delay */
export const CANCEL_RETURN_DELAY_MS = 1_200;
/** "Ponto registrado" stays on screen this long */
export const REGISTERED_NOTICE_MS = 2_200;
/** registered punch: back to the menu after this delay */
export const REGISTERED_RETURN_DELAY_MS = 2_300;
/**
 * before the confirmation the HR messages and the pending documents are asked to the server at the same time and
 * waited for at most this long; slower than that, the device copy is used (the answer still updates the copy, for the
 * next punch). Without it a slow network held the confirmation for up to 2 x the request timeout.
 */
export const CONFIRMATION_LOOKUP_WAIT_MS = 1_500;
/** a punch is still valid this long after the recognition (the 2.x confirmation can take long) */
export const PUNCH_TIMEOUT_MS = 5 * MINUTE_MS;
/** readings further apart than this start a new retry sequence */
export const RETRY_WINDOW_MS = 2 * SECOND_MS;
/** NR-1 samples the face expression at most this often during the countdown */
export const NR1_SAMPLE_INTERVAL_MS = 300;
/** NR-1 keeps the latest this many samples */
export const NR1_MAX_SAMPLES = 12;
/** a face recognition counts as "right now" for this long (the gate reuses it; the punch screen keeps the person) */
export const RECOGNIZED_MS = 5 * SECOND_MS;
/** the gate shows "Olhe para a câmera…" after this long without a face reading */
export const LOOK_AT_CAMERA_HINT_MS = 3 * SECOND_MS;
/** the camera screen checks "nobody recognized" this often */
export const RECOGNITION_CHECK_MS = SECOND_MS;
/** the menu clock ticks this often */
export const MENU_CLOCK_MS = SECOND_MS;
/** the menu checks the location permission this often */
export const GPS_CHECK_INTERVAL_MS = 10 * SECOND_MS;
/** a second "back" within this time leaves the app */
export const DOUBLE_BACK_MS = 2 * SECOND_MS;
