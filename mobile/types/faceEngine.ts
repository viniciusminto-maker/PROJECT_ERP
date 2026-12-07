/* What the camera + face engine (components/face/FaceEngine.tsx) hands to the hooks: readings, captures and its ref. */

export type CameraSide = 'user' | 'environment';

export interface FaceReading {
  descriptor: number[];
  score: number;
  box: { x: number; y: number; w: number; h: number };
  /** 68 face landmarks as x,y pairs (video pixels) */
  landmarks: number[];
  vw: number;
  vh: number;
}

export interface Capture {
  photo: string;
  /** null only with capture({ free: true }) when no face was read */
  descriptor: number[] | null;
}

export interface Enrollment {
  photo: string;
  samples: number[][];
}

export interface FaceEngineRef {
  capture: (options?: { free?: boolean }) => Promise<Capture>;
  enroll: (
    poses: string[],
    onProgress?: (text: string, vectors: number) => void,
  ) => Promise<Enrollment>;
  switchCamera: (side: CameraSide) => Promise<void>;
}
