import { Animated, Text, View } from 'react-native';
import { Button } from '@/components/base';
import { FadeIn } from '@/components/timeclock/FadeIn';
import { overlayStyles as styles } from '@/components/timeclock/overlayStyles';
import type { HrMessage } from '@/api/timeClock';
import { useCountdown } from '@/hooks/useCountdown';

/** the HR message closes by itself after its own time, kept between these limits (seconds) */
const MESSAGE_MIN_S = 3;
const MESSAGE_MAX_S = 120;
const MESSAGE_DEFAULT_S = 10;

/* ---------- #ov-msg: HR message (closes on OK or by itself after its own time, 3 to 120 s) ---------- */
export function MessageModal({
  message,
  onClose,
}: {
  message: HrMessage | null;
  onClose: () => void;
}) {
  const total = message
    ? Math.max(
        MESSAGE_MIN_S,
        Math.min(MESSAGE_MAX_S, Number(message.durationS) || MESSAGE_DEFAULT_S),
      )
    : 1;
  const { remaining, fraction: bar } = useCountdown(total, onClose, !!message, message);
  if (!message) return null;
  return (
    <View style={styles.ovBackground}>
      <FadeIn>
        <View style={styles.ov}>
          <View style={styles.ovIcon}>
            <Text style={{ fontSize: 26, color: '#0f766e' }}>✉</Text>
          </View>
          <Text style={styles.ovTitle}>Mensagem para você</Text>
          <Text style={styles.ovText}>{message.text}</Text>
          <View style={styles.ovBar}>
            <Animated.View
              style={[
                styles.ovBarFull,
                { width: bar.interpolate({ inputRange: [0, 1], outputRange: ['0%', '100%'] }) },
              ]}
            />
          </View>
          <Button title="OK, li a mensagem" onPress={onClose} />
          <Text style={styles.ovCount}>Fecha sozinha em {Math.max(0, remaining)} s</Text>
        </View>
      </FadeIn>
    </View>
  );
}
