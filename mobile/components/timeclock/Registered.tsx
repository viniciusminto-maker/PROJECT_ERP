import { useEffect, useState } from 'react';
import { Animated, Easing, Text, View } from 'react-native';
import { FadeIn } from '@/components/timeclock/FadeIn';
import { overlayStyles as styles } from '@/components/timeclock/overlayStyles';
import type { PunchDone } from '@/hooks/useTimeClock';

/* ---------- #ov-ok: punch registered ---------- */
export function Registered({ f }: { f: PunchDone }) {
  const pop = useState(() => new Animated.Value(0.3))[0];
  useEffect(() => {
    Animated.timing(pop, {
      toValue: 1,
      duration: 450,
      easing: Easing.bezier(0.2, 0.9, 0.3, 1.4),
      useNativeDriver: true,
    }).start();
  }, [pop]);
  return (
    <View style={styles.ovBackground} pointerEvents="none">
      <FadeIn>
        <View style={[styles.ov, styles.ovOk]}>
          <Animated.View style={[styles.okIcon, { transform: [{ scale: pop }] }]}>
            <Text style={styles.okIconText}>✓</Text>
          </Animated.View>
          <Text style={styles.ovTitle}>Ponto registrado</Text>
          <Text style={styles.okTime}>{f.time}</Text>
          <Text style={styles.okDate}>{f.date}</Text>
          <Text style={styles.okName}>{f.name}</Text>
        </View>
      </FadeIn>
    </View>
  );
}
