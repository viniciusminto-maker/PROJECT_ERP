/*
 * Quick notice at the bottom of the screen (.toast of app 2.x): dark card, icon + bold text, disappears after 3.2 s.
 * Call toast('Mensagem', 'ok' | 'err' | 'warn') from anywhere; <ToastHost/> lives in the root layout.
 */
import { useEffect, useRef, useState } from 'react';
import { Animated, StyleSheet, Text } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { Icon } from './Icon';

export type ToastType = 'ok' | 'err' | 'warn';
type Listener = (msg: string, type: ToastType) => void;
let listener: Listener | null = null;

export function toast(msg: string, type: ToastType = 'ok'): void {
  listener?.(msg, type);
}

const COLOR: Record<ToastType, string> = { ok: '#6ee7b7', err: '#fca5a5', warn: '#fcd34d' };

export function ToastHost() {
  const { bottom } = useSafeAreaInsets();
  const [current, setCurrent] = useState<{ msg: string; type: ToastType } | null>(null);
  const anim = useState(() => new Animated.Value(0))[0];
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => {
    listener = (msg, type) => {
      setCurrent({ msg, type });
      Animated.timing(anim, { toValue: 1, duration: 250, useNativeDriver: true }).start();
      if (timer.current) clearTimeout(timer.current);
      timer.current = setTimeout(
        () => Animated.timing(anim, { toValue: 0, duration: 250, useNativeDriver: true }).start(),
        3200,
      );
    };
    return () => {
      listener = null;
      if (timer.current) clearTimeout(timer.current);
    };
  }, [anim]);

  if (!current) return null;
  const palette = COLOR[current.type];
  return (
    <Animated.View
      pointerEvents="none"
      style={[
        styles.toast,
        {
          bottom: 84 + bottom,
          opacity: anim,
          transform: [
            { translateY: anim.interpolate({ inputRange: [0, 1], outputRange: [20, 0] }) },
          ],
        },
      ]}
    >
      <Icon
        name={current.type === 'ok' ? 'check' : current.type === 'err' ? 'alert' : 'cloud'}
        size={18}
        color={palette}
      />
      <Text style={[styles.txt, { color: palette }]}>{current.msg}</Text>
    </Animated.View>
  );
}

const styles = StyleSheet.create({
  toast: {
    position: 'absolute',
    alignSelf: 'center',
    maxWidth: '90%',
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    paddingVertical: 12,
    paddingHorizontal: 18,
    backgroundColor: '#172033',
    borderWidth: 1,
    borderColor: '#2a3650',
    borderRadius: 14,
    zIndex: 9999,
    elevation: 20,
    shadowColor: '#0f172a',
    shadowOpacity: 0.18,
    shadowRadius: 15,
    shadowOffset: { width: 0, height: 10 },
  },
  txt: { fontSize: 13.5, fontWeight: '700', textAlign: 'center', flexShrink: 1 },
});
