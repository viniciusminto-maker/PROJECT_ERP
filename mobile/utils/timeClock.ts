/* pure rules of the PUNCH screen: on-screen dates and times and the face box on the camera */
import { DAY_MS } from '../constants/time.ts';
import { brDate, localTime } from './dates.ts';

/** face box as the engine sends it (video pixels) + the video size */
export interface FaceBox {
  x: number;
  y: number;
  w: number;
  h: number;
  vw: number;
  vh: number;
}

export interface ScreenBox {
  left: number;
  top: number;
  width: number;
  height: number;
}

/** clock (outside the component: the React Compiler rules do not accept Date.now in the body) */
export const nowMs = () => Date.now();

export const WEEKDAYS = [
  'domingo',
  'segunda-feira',
  'terça-feira',
  'quarta-feira',
  'quinta-feira',
  'sexta-feira',
  'sábado',
];

export function whenWas(iso: string, today: Date = new Date()): string {
  const date = new Date(iso);
  const time = localTime(date);
  const day = (x: Date) => new Date(x.getFullYear(), x.getMonth(), x.getDate()).getTime();
  const daysAgo = Math.round((day(today) - day(date)) / DAY_MS);
  return daysAgo === 0
    ? 'hoje às ' + time
    : daysAgo === 1
      ? 'ontem às ' + time
      : brDate(date) + ' às ' + time;
}

/**
 * box on screen: the video sits halfway between "contain" (whole image) and "cover" (full screen), mirrored.
 * BLEND must equal BLEND in components/face/faceEnginePage.ts
 */
export function screenBox(
  faceBox: FaceBox | null,
  size: { w: number; h: number },
): ScreenBox | null {
  let box: ScreenBox | null = null;
  if (faceBox && size.w && faceBox.vw) {
    const { vw, vh } = faceBox;
    const BLEND = 0.5;
    const cont = Math.min(size.w / vw, size.h / vh);
    const scale = cont + (Math.max(size.w / vw, size.h / vh) - cont) * BLEND;
    const offsetX = (size.w - vw * scale) / 2;
    const offsetY = (size.h - vh * scale) / 2;
    box = {
      left: size.w - (offsetX + (faceBox.x + faceBox.w) * scale),
      top: offsetY + faceBox.y * scale,
      width: faceBox.w * scale,
      height: faceBox.h * scale,
    };
  }
  return box;
}
