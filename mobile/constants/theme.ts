/*
 * Visual identity of app 2.x (ponto-mobile/www/index.html): always dark, navy + teal.
 * Values come from the old app CSS (:root variables of the "always dark" block, .hdr header, .mn-* menu, .btn buttons).
 * Every screen uses THIS module: change a color here and it applies to the whole app.
 */

export const colors = {
  // fundos
  background: '#0f1624', // --bg (escuro)
  dark: '#0b1220', // camera / QR reader
  menu: '#141c2e', // #scr-menu (radial #23324f → #141c2e → #0e1422)
  menuTop: '#1b2740',
  card: '#172033', // --card
  panel: '#1b2538', // --panel (campos)
  panel2: '#202b40', // --panel-2
  weekend: '#141c2c', // .dia.weekend
  // bordas
  border: '#2a3650', // --border
  border2: '#34425f', // --border-2
  // textos
  text: '#e5eaf2', // --text
  title: '#eef2f8', // --navy in the dark theme (titles)
  muted: '#9aa7bd', // --muted
  dim: '#6f7d95', // --dim
  // marca
  navy: '#1e2a44', // topo (.hdr: gradiente #1a2540 → #1e2a44 → #23365a)
  navy2: '#23365a',
  primary: '#1fc3a4', // --teal (buttons, highlight)
  primary2: '#0f9f86', // end of the button gradient
  primaryButton: '#17b195', // middle of the 135deg gradient #1fc3a4 → #0f9f86 (no native gradient)
  primaryText: '#5eead4', // teal text on dark background
  primarySoft: 'rgba(31,195,164,0.14)', // --primary-soft
  primarySoft2: 'rgba(31,195,164,0.24)', // --primary-soft-2
  primaryBorder: 'rgba(31,195,164,0.35)',
  onPrimary: '#0b111c', // text on teal (selected tabs)
  sky: '#38bdf8', // middle of the header strip
  logo: '#02CCCB',
  // status
  green: '#10b981',
  greenText: '#6ee7b7',
  greenSoft: 'rgba(16,185,129,0.14)',
  red: '#ef4444',
  redText: '#fca5a5',
  redSoft: 'rgba(239,68,68,0.14)',
  yellow: '#f59e0b',
  yellowText: '#fcd34d',
  yellowSoft: 'rgba(245,158,11,0.14)',
  orange: '#fb923c', // modo quiosque
  // glass (menu and buttons over the camera)
  glass: 'rgba(255,255,255,0.08)',
  glassBorder: 'rgba(255,255,255,0.1)',
  glassStrong: 'rgba(255,255,255,0.14)',
  glassDark: 'rgba(15,23,42,0.78)', // .cam-hint
} as const;

/** radii of the old CSS (--r:18px, .btn 14px, .inp 12px, pills 999px) */
export const radii = {
  card: 18,
  button: 14,
  field: 12,
  featherIcon: 14,
  tile: 18,
  notice: 10,
  camera: 28,
  sheet: 24,
  pill: 999,
} as const;

/** font sizes of the old CSS (base 15px) */
export const fontSizes = {
  headerTitle: 16.5, // .hdr h1
  headerSub: 11.5, // .hdr .sub
  title: 24, // .setup h2
  sub: 13.5, // .setup p
  body: 15,
  label: 11, // .lbl
  section: 11.5, // .sec-h
  button: 15, // .btn
  notice: 12.5, // .msg
} as const;

/** default card shadow (.card / dark box-shadow) */
export const shadows = {
  card: {
    shadowColor: '#000',
    shadowOpacity: 0.3,
    shadowRadius: 6,
    shadowOffset: { width: 0, height: 2 },
    elevation: 2,
  },
  button: {
    shadowColor: colors.primary,
    shadowOpacity: 0.32,
    shadowRadius: 12,
    shadowOffset: { width: 0, height: 8 },
    elevation: 6,
  },
  sheet: {
    shadowColor: '#000',
    shadowOpacity: 0.45,
    shadowRadius: 16,
    shadowOffset: { width: 0, height: 12 },
    elevation: 12,
  },
} as const;

/** translucent background of a #rrggbb color (badges/pills: 16% like the old CSS) */
export function soften(hex: string, alpha = 0.16): string {
  const hexDigits = /^#([0-9a-f]{6})$/i.exec(hex)?.[1];
  if (!hexDigits) return hex;
  const rgb = parseInt(hexDigits, 16);
  return `rgba(${(rgb >> 16) & 255},${(rgb >> 8) & 255},${rgb & 255},${alpha})`;
}
