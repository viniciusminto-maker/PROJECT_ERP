/* HTTP timeouts (ms). Short ones keep the camera flow moving when the network is slow; long ones cover big payloads. */

/** default for calls made with the device token */
export const DEVICE_REQUEST_TIMEOUT_MS = 12_000;
/** default for calls made with a panel (Bearer) session */
export const SESSION_REQUEST_TIMEOUT_MS = 20_000;

/** /api/health on the periodic sync */
export const HEALTH_TIMEOUT_MS = 4_000;
export const SYNC_HEALTH_TIMEOUT_MS = 8_000;
/** /api/health while pairing (first contact with the server) */
export const PAIRING_HEALTH_TIMEOUT_MS = 6_000;
/** /api/auth/me while pairing */
export const PAIRING_ME_TIMEOUT_MS = 8_000;
/** /api/auth/me on the periodic sync */
export const ME_TIMEOUT_MS = 5_000;
/** admin password check (panel login) before falling back to the offline check */
export const ADMIN_LOGIN_TIMEOUT_MS = 6_000;

/** HR message and pending documents before the punch countdown */
export const TIME_CLOCK_LOOKUP_TIMEOUT_MS = 3_500;
/** full face list download */
export const FACES_DOWNLOAD_TIMEOUT_MS = 60_000;
/** face registration (photo + descriptors) and punch batches */
export const UPLOAD_TIMEOUT_MS = 30_000;

/** HR manager grant */
export const HR_MANAGER_TIMEOUT_MS = 15_000;
/** HR people list */
export const HR_PEOPLE_TIMEOUT_MS = 30_000;
/** HR people thumbnail */
export const HR_PHOTO_TIMEOUT_MS = 20_000;

/** timesheet calculation */
export const TIMESHEET_TIMEOUT_MS = 20_000;
/** PDF generated on the server (timesheet, receipts, documents) */
export const PDF_TIMEOUT_MS = 60_000;
/** warehouse offline bundle download */
export const WAREHOUSE_BUNDLE_TIMEOUT_MS = 60_000;
/** PPE term PDF, movement completion and document signature */
export const SIGNATURE_TIMEOUT_MS = 40_000;
