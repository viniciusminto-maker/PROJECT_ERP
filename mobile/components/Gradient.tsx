/*
 * Gradients of the app 2.x CSS: linear-gradient(<angle>, …) with expo-linear-gradient and
 * radial-gradient(…) drawn with react-native-svg (the native LinearGradient has no radial).
 */
import type { ReactNode } from 'react';
import { StyleSheet, View, type StyleProp, type ViewStyle } from 'react-native';
import { LinearGradient } from 'expo-linear-gradient';
import Svg, { Defs, RadialGradient, Rect, Stop } from 'react-native-svg';

type Colors = readonly [string, string, ...string[]];

/** CSS angle (0deg = up, 90deg = right) → LinearGradient start/end */
function points(degrees: number) {
  const radians = (degrees * Math.PI) / 180;
  const x = Math.sin(radians) / 2;
  const y = -Math.cos(radians) / 2;
  return { start: { x: 0.5 - x, y: 0.5 - y }, end: { x: 0.5 + x, y: 0.5 + y } };
}

export function Gradient({
  degrees,
  colors,
  locations,
  style,
  children,
}: {
  degrees: number;
  colors: Colors;
  locations?: readonly [number, number, ...number[]];
  style?: StyleProp<ViewStyle>;
  children?: ReactNode;
}) {
  const direction = points(degrees);
  return (
    <LinearGradient
      colors={colors}
      locations={locations}
      start={direction.start}
      end={direction.end}
      style={style}
    >
      {children}
    </LinearGradient>
  );
}

/**
 * radial-gradient(<rx>% <ry>% at <cx>% <cy>%, …) covering the parent (absolute position).
 * stops: [color, position 0..1, opacity?]
 */
export function Radial({
  id,
  cx = 0.5,
  cy = 0,
  rx = 1.2,
  ry = 0.7,
  stops,
}: {
  id: string;
  cx?: number;
  cy?: number;
  rx?: number;
  ry?: number;
  stops: [string, number, number?][];
}) {
  return (
    <View style={StyleSheet.absoluteFill} pointerEvents="none">
      <Svg width="100%" height="100%" preserveAspectRatio="none" viewBox="0 0 100 100">
        <Defs>
          {/* ellipse with the CSS radii (in % of the box): gradientTransform stretches the unit circle */}
          <RadialGradient
            id={id}
            cx={cx * 100}
            cy={cy * 100}
            r={100}
            gradientUnits="userSpaceOnUse"
            gradientTransform={`translate(${cx * 100} ${cy * 100}) scale(${rx} ${ry}) translate(${-cx * 100} ${-cy * 100})`}
          >
            {stops.map(([c, o, a], i) => (
              <Stop key={i} offset={o} stopColor={c} stopOpacity={a ?? 1} />
            ))}
          </RadialGradient>
        </Defs>
        <Rect x="0" y="0" width="100" height="100" fill={`url(#${id})`} />
      </Svg>
    </View>
  );
}

/* gradients repeated across screens (values of the old CSS) */
export const GRADIENTS = {
  /** .btn.pri / .nav ativo: 135deg #1fc3a4 → #0f9f86 */
  button: ['#1fc3a4', '#0f9f86'] as const,
  /** .btn-clock: 135deg #1fc3a4 0% → #12a58a 50% → #0f8f7a 100% */
  punch: ['#1fc3a4', '#12a58a', '#0f8f7a'] as const,
  /** .hdr: 120deg #1a2540 0% → #1e2a44 55% → #23365a 100% */
  top: ['#1a2540', '#1e2a44', '#23365a'] as const,
  /** .hdr::after: 90deg #1fc3a4 → #38bdf8 60% → #1fc3a4 */
  stripe: ['#1fc3a4', '#38bdf8', '#1fc3a4'] as const,
  /** .mn-tile / .mn-largo: 160deg branco 9% → branco 3,5% */
  glass: ['rgba(255,255,255,0.09)', 'rgba(255,255,255,0.035)'] as const,
  /** .load-barra i: 90deg #1fc3a4 → #02CCCB */
  loading: ['#1fc3a4', '#02CCCB'] as const,
  /** .esp-bh / .user-card: 135deg #172033 → #14283a */
  hourBankCard: ['#172033', '#14283a'] as const,
};
