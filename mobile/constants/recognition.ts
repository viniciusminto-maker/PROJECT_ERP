/*
 * Face recognition thresholds: the SAME rules as app 2.x. Measured with the registered faces: same person ~0.26,
 * different people ~0.48 (Euclidean distance between normalized 128-number descriptors; % = (1 - distance) x 100).
 */

/** 75%: the face is recognized directly */
export const RECOGNIZE_THRESHOLD = 0.25;
/** 64%: face similar enough to ask for the CPF (face + CPF together) */
export const CPF_THRESHOLD = 0.36;
/** the best match must be at least this much closer than the second one */
export const MIN_MARGIN = 0.06;
/** tie: the second match is within this absolute distance ... */
export const TIE_ABSOLUTE_GAP = 0.08;
/** ... and within this ratio of the best one */
export const TIE_RATIO = 1.3;
/** smallest distance used as divisor in the tie ratio (avoids infinity) */
export const MIN_DIVISOR = 0.01;
/** look-alikes (e.g. twins) are considered only within this distance */
export const SIMILAR_MAX_DISTANCE = 0.5;
/** most candidates offered for the CPF confirmation */
export const MAX_CPF_CANDIDATES = 6;
/** consecutive readings of the same person before recognizing */
export const CONFIRM_FRAMES = 2;
/** readings further apart than this do not count as consecutive */
export const CONFIRM_WINDOW_MS = 2_500;
/** minimum confidence of the face detection */
export const MIN_QUALITY = 0.6;
/** a small / far face gives a bad reading */
export const FACE_MIN_PX = 75;
/** numbers in a face descriptor */
export const DIMENSION = 128;
