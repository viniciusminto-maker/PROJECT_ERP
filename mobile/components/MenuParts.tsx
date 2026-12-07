/* Parts of the start menu and the PPE menu (#scr-menu / #scr-epimenu of app 2.x) */
import { useRef } from 'react';
import { Pressable, StyleSheet, Text, View, type GestureResponderEvent } from 'react-native';
import { GRADIENTS, Gradient, Radial } from './Gradient';
import { Icon, type IconName } from './Icon';

/** fundo: radial-gradient(120% 70% at 50% 0%, #23324f 0%, #141c2e 55%, #0e1422 100%) */
export function MenuBackground() {
  return (
    <Radial
      id="fundoMenu"
      stops={[
        ['#23324f', 0],
        ['#141c2e', 0.55],
        ['#0e1422', 1],
      ]}
    />
  );
}

/** square grid button (.mn-tile): 160deg glass, teal icon in a square, optional red badge */
export function Tile({
  title,
  sub,
  icon,
  onPress,
  badge,
  low,
}: {
  title: string;
  sub: string;
  icon: IconName;
  onPress: () => void;
  badge?: number;
  low?: boolean;
}) {
  return (
    <Pressable
      onPress={onPress}
      style={({ pressed }) => [styles.tile, low && { aspectRatio: 1.5 }, pressed && styles.pressed]}
      accessibilityRole="button"
      accessibilityLabel={title}
    >
      {({ pressed }) => (
        <>
          {!pressed ? (
            <Gradient
              degrees={160}
              colors={GRADIENTS.glass}
              style={[StyleSheet.absoluteFill, { borderRadius: 18 }]}
            />
          ) : null}
          <View style={styles.ic}>
            <Icon name={icon} size={28} color="#1fc3a4" />
          </View>
          <Text style={styles.tileTitle} numberOfLines={2}>
            {title}
          </Text>
          <Text style={styles.tileSub} numberOfLines={1}>
            {sub}
          </Text>
          {badge ? (
            <View style={styles.bdg}>
              <Text style={styles.bdgTxt}>{badge > 9 ? '9+' : badge}</Text>
            </View>
          ) : null}
        </>
      )}
    </Pressable>
  );
}

/** wide button (.mn-largo); ppe = .mn-epi (teal border and background, #5eead4 icon) */
export function WideTile({
  title,
  sub,
  icon,
  onPress,
  ppe,
  style,
}: {
  title: string;
  sub: string;
  icon: IconName;
  onPress: () => void;
  ppe?: boolean;
  style?: object;
}) {
  return (
    <Pressable
      onPress={onPress}
      style={({ pressed }) => [
        styles.wide,
        ppe && styles.widePpe,
        style,
        pressed && styles.pressed,
      ]}
      accessibilityRole="button"
      accessibilityLabel={title}
    >
      {({ pressed }) => (
        <>
          {!pressed && !ppe ? (
            <Gradient
              degrees={160}
              colors={GRADIENTS.glass}
              style={[StyleSheet.absoluteFill, { borderRadius: 18 }]}
            />
          ) : null}
          <View style={[styles.ic, styles.icLargo]}>
            <Icon name={icon} size={22} color={ppe ? '#5eead4' : '#1fc3a4'} />
          </View>
          <Text style={styles.wideTitle}>{title}</Text>
          <Text style={styles.wideSub}>{sub}</Text>
        </>
      )}
    </Pressable>
  );
}

export const SwipeSide = { Left: 'left', Right: 'right' } as const;
export type SwipeSide = (typeof SwipeSide)[keyof typeof SwipeSide];

const SWIPE_MIN_DX = 70;
const SWIPE_MAX_DY = 60;
const SWIPE_MAX_DURATION_MS = 700;

/** Horizontal finger swipe, same thresholds as the 2.x touchstart/touchend handler. */
export function useSwipe(onSwipe: (side: SwipeSide) => void) {
  const start = useRef<{ x: number; y: number; t: number } | null>(null);
  return {
    onTouchStart: (event: GestureResponderEvent) => {
      start.current = { x: event.nativeEvent.pageX, y: event.nativeEvent.pageY, t: Date.now() };
    },
    onTouchEnd: (event: GestureResponderEvent) => {
      const origin = start.current;
      start.current = null;
      if (!origin) return;
      const dx = event.nativeEvent.pageX - origin.x;
      const dy = event.nativeEvent.pageY - origin.y;
      if (
        Math.abs(dx) > SWIPE_MIN_DX &&
        Math.abs(dy) < SWIPE_MAX_DY &&
        Date.now() - origin.t < SWIPE_MAX_DURATION_MS
      )
        onSwipe(dx < 0 ? SwipeSide.Left : SwipeSide.Right);
    },
  };
}

const shadows = {
  shadowColor: '#000',
  shadowOpacity: 0.22,
  shadowRadius: 12,
  shadowOffset: { width: 0, height: 10 },
  elevation: 4,
} as const;

const styles = StyleSheet.create({
  tile: {
    width: '48%',
    aspectRatio: 1.18,
    paddingVertical: 14,
    paddingHorizontal: 10,
    borderRadius: 18,
    borderWidth: 1,
    borderColor: 'rgba(255,255,255,0.1)',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    backgroundColor: 'rgba(20,28,46,0.5)',
    ...shadows,
  },
  pressed: {
    transform: [{ scale: 0.97 }],
    backgroundColor: 'rgba(31,195,164,0.14)',
    borderColor: 'rgba(31,195,164,0.5)',
  },
  ic: {
    width: 52,
    height: 52,
    borderRadius: 16,
    backgroundColor: 'rgba(31,195,164,0.12)',
    borderWidth: 1,
    borderColor: 'rgba(31,195,164,0.35)',
    alignItems: 'center',
    justifyContent: 'center',
  },
  icLargo: { width: 44, height: 44, borderRadius: 14 },
  tileTitle: { fontSize: 15, fontWeight: '700', color: '#fff', textAlign: 'center' },
  tileSub: { fontSize: 11.5, color: '#8a97ad', marginTop: -4, textAlign: 'center' },
  bdg: {
    position: 'absolute',
    top: 10,
    right: 12,
    minWidth: 22,
    height: 22,
    borderRadius: 11,
    backgroundColor: '#ef4444',
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 6,
  },
  bdgTxt: { color: '#fff', fontSize: 11.5, fontWeight: '800' },
  wide: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 14,
    marginTop: 12,
    paddingVertical: 14,
    paddingHorizontal: 16,
    minHeight: 72,
    borderRadius: 18,
    borderWidth: 1,
    borderColor: 'rgba(255,255,255,0.1)',
    backgroundColor: 'rgba(20,28,46,0.5)',
    ...shadows,
  },
  widePpe: { borderColor: 'rgba(31,195,164,0.45)', backgroundColor: 'rgba(31,195,164,0.08)' },
  wideTitle: { fontSize: 15, fontWeight: '700', color: '#fff' },
  wideSub: { flex: 1, textAlign: 'right', fontSize: 12, color: '#8a97ad' },
});
