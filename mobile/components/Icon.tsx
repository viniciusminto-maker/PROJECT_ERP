/*
 * App 2.x icons, with the SAME drawings (the SVG <symbol> of the old index.html): 2px stroke, round caps.
 * Use <Icon name="face" /> instead of Feather when the screen is the same as in the old app.
 */
import Svg, { Circle, Path, Rect } from 'react-native-svg';
import type { StyleProp, ViewStyle } from 'react-native';

/** one stroke of an icon: SVG path, circle [cx, cy, r] or rounded rectangle [x, y, width, height, rx] */
type Drawing =
  | string
  | { c: [number, number, number] }
  | { r: [number, number, number, number, number] };

const DRAWINGS = {
  clock: [{ c: [12, 12, 9] }, 'M12 7v5l3 2'],
  sync: ['M20 11a8 8 0 0 0-14.9-3M4 5v3h3M4 13a8 8 0 0 0 14.9 3M20 19v-3h-3'],
  menu: [{ c: [12, 5, 1.4] }, { c: [12, 12, 1.4] }, { c: [12, 19, 1.4] }],
  back: ['M15 5l-7 7 7 7'],
  next: ['M9 5l7 7-7 7'],
  home: ['M4 11l8-7 8 7v8a1 1 0 0 1-1 1h-4v-6h-6v6H5a1 1 0 0 1-1-1z'],
  cal: [{ r: [4, 5, 16, 15, 2] }, 'M16 3v4M8 3v4M4 10h16'],
  receipt: ['M6 3h12v18l-3-2-3 2-3-2-3 2z', 'M9 8h6M9 12h6M9 16h3'],
  qr: [
    { r: [4, 4, 6, 6, 1] },
    { r: [14, 4, 6, 6, 1] },
    { r: [4, 14, 6, 6, 1] },
    'M14 14h2v2h-2zM18 14h2M14 18h2M18 18h2v2M20 16v0',
  ],
  key: [{ c: [8, 15, 4] }, 'M11 12l8-8M16 7l2 2M14 9l2 2'],
  check: [{ c: [12, 12, 9] }, 'M8 12l3 3 5-6'],
  cloud: ['M7 18a4 4 0 0 1-.5-8A6 6 0 0 1 18 9a4.5 4.5 0 0 1-.5 9z', 'M12 12v5M10 15l2 2 2-2'],
  alert: ['M12 4l9 16H3z', 'M12 10v4M12 17v.5'],
  face: [
    'M4 8V6a2 2 0 0 1 2-2h2M16 4h2a2 2 0 0 1 2 2v2M20 16v2a2 2 0 0 1-2 2h-2M8 20H6a2 2 0 0 1-2-2v-2',
    'M9 10v1M15 10v1M9.5 15a3.5 3.5 0 0 0 5 0',
  ],
  swap: ['M7 7h12l-3-3M17 17H5l3 3'],
  logout: ['M14 4h4a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-4M10 16l-4-4 4-4M6 12h10'],
  server: [{ r: [4, 4, 16, 7, 2] }, { r: [4, 13, 16, 7, 2] }, 'M8 7.5v0M8 16.5v0'],
  doc: ['M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z', 'M14 3v5h5M9 13h6M9 17h4'],
  pen: ['M4 20l4-1 11-11-3-3L5 16z', 'M14 6l3 3M4 20c3-2 5 1 8-1'],
  building: [
    'M5 20V5a1 1 0 0 1 1-1h8a1 1 0 0 1 1 1v15M15 9h3a1 1 0 0 1 1 1v10M3 20h18M9 8h2M9 12h2M9 16h2',
  ],
  // PPE helmet (menu and Meus EPIs): 1.8 stroke
  ppe: ['M4 15a8 8 0 0 1 16 0v1H4zM12 7V4M9 7.5 8 5M15 7.5 16 5M3 17h18v2H3z'],
  ppePhoto: ['M4 15a8 8 0 0 1 16 0v1H4zM3 17h18v2H3z'],
  // menu status (network and GPS)
  wifi: [
    'M2 8.5a15 15 0 0 1 20 0M5 12a10.5 10.5 0 0 1 14 0M8.5 15.5a5.5 5.5 0 0 1 7 0',
    { c: [12, 19, 1.3] },
  ],
  gps: ['M12 21s-7-6.2-7-11.5A7 7 0 0 1 19 9.5C19 14.8 12 21 12 21z', { c: [12, 9.5, 2.6] }],
} satisfies Record<string, Drawing[]>;

export type IconName = keyof typeof DRAWINGS;

export function Icon({
  name,
  size = 22,
  color = '#e5eaf2',
  stroke,
  style,
}: {
  name: IconName;
  size?: number;
  color?: string;
  stroke?: number;
  style?: StyleProp<ViewStyle>;
}) {
  const strokeWidth = stroke ?? (name === 'ppe' || name === 'ppePhoto' ? 1.8 : 2);
  return (
    <Svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke={color}
      strokeWidth={strokeWidth}
      strokeLinecap="round"
      strokeLinejoin="round"
      style={style}
    >
      {(DRAWINGS[name] as Drawing[]).map((x, i) =>
        typeof x === 'string' ? (
          <Path key={i} d={x} />
        ) : 'c' in x ? (
          <Circle key={i} cx={x.c[0]} cy={x.c[1]} r={x.c[2]} />
        ) : (
          <Rect key={i} x={x.r[0]} y={x.r[1]} width={x.r[2]} height={x.r[3]} rx={x.r[4]} />
        ),
      )}
    </Svg>
  );
}
