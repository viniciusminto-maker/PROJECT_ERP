import { useEffect, useState } from 'react';
import { Animated, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import Svg, { Circle } from 'react-native-svg';
import { employmentLabel } from '@/utils/employment';
import { Button, ButtonType } from '@/components/base';
import { Radial } from '@/components/Gradient';
import { Icon } from '@/components/Icon';
import type { PunchConfirmation } from '@/hooks/useTimeClock';
import { WEEKDAYS, whenWas } from '@/utils/timeClock';
import { brDate, timeWithSeconds } from '@/utils/dates';
import { initials } from '@/utils/text';
import { CountdownResult } from '@/constants/timeClock';
import { useCountdown } from '@/hooks/useCountdown';

/** 4 s countdown before registering (like 2.x) */
const COUNTDOWN_S = 4;
/** the phone clock shown during the countdown refreshes this often */
const CLOCK_REFRESH_MS = 250;

/* ---------- #ov-cf: full-screen countdown ---------- */
const RING_RADIUS = 52;
const RING_LENGTH = 2 * Math.PI * RING_RADIUS;
const AnimatedCircle = Animated.createAnimatedComponent(Circle);

export function Countdown({
  c,
  onEnd,
}: {
  c: PunchConfirmation;
  onEnd: (result: CountdownResult) => void;
}) {
  const { top, bottom } = useSafeAreaInsets();
  const [now, setNow] = useState(() => new Date());
  // the recognition was already confirmed when the countdown opened: only Cancelar stops it
  const { remaining, fraction } = useCountdown(COUNTDOWN_S, () => onEnd(CountdownResult.Confirmed));
  const arc = fraction.interpolate({ inputRange: [0, 1], outputRange: [RING_LENGTH, 0] });
  useEffect(() => {
    // phone clock running during the countdown
    const clock = setInterval(() => setNow(new Date()), CLOCK_REFRESH_MS);
    return () => clearInterval(clock);
  }, []);
  const multiple = c.person.employments.length > 1;
  return (
    <View style={styles.cf}>
      <Radial
        id="fundoCf"
        stops={[
          ['#15344a', 0],
          ['#0f1624', 0.6],
          ['#0b111c', 1],
        ]}
      />
      <View style={[styles.cfBody, { paddingTop: 24 + top, paddingBottom: 24 + bottom }]}>
        <View style={styles.cfAvatarRing}>
          <View style={styles.cfAvatar}>
            <Text style={styles.cfAvatarText}>{initials(c.person.name)}</Text>
          </View>
        </View>
        <Text style={styles.cfName}>{c.person.name}</Text>
        <Text style={styles.cfEmployment}>
          {multiple ? employmentLabel(c.employment) : String(c.employment.company ?? '')}
        </Text>
        <View style={styles.cfClock}>
          <Text style={styles.cfTime}>{timeWithSeconds(now)}</Text>
          <Text style={styles.cfDate}>
            {WEEKDAYS[now.getDay()] + ', ' + brDate(now) + ' · horário do celular'}
          </Text>
        </View>
        <View style={styles.cfRing}>
          <Svg
            width={150}
            height={150}
            viewBox="0 0 120 120"
            style={{ transform: [{ rotate: '-90deg' }] }}
          >
            <Circle cx={60} cy={60} r={RING_RADIUS} stroke="#2a3650" strokeWidth={9} fill="none" />
            <AnimatedCircle
              cx={60}
              cy={60}
              r={RING_RADIUS}
              stroke="#1fc3a4"
              strokeWidth={9}
              strokeLinecap="round"
              fill="none"
              strokeDasharray={`${RING_LENGTH} ${RING_LENGTH}`}
              strokeDashoffset={arc}
            />
          </Svg>
          <Text style={styles.cfSec}>{remaining}</Text>
        </View>
        <Text style={styles.cfText}>Registrando seu ponto…</Text>
        <View style={styles.cfLast}>
          <Icon name="clock" size={18} color="#0f766e" />
          {c.latest ? (
            <Text style={styles.cfLastText}>
              Último ponto: <Text style={{ fontWeight: '700' }}>{whenWas(c.latest)}</Text>
            </Text>
          ) : (
            <Text style={styles.cfLastText}>Primeiro ponto registrado neste aparelho</Text>
          )}
        </View>
        {c.docs ? (
          <View style={styles.cfDocs}>
            <Icon name="doc" size={22} color="#d97706" />
            <Text style={styles.cfDocsText}>
              Você tem{' '}
              <Text style={{ fontWeight: '700' }}>
                {c.docs} documento{c.docs > 1 ? 's' : ''}
              </Text>{' '}
              para assinar. Depois do ponto, abra{' '}
              <Text style={{ fontWeight: '700' }}>Documentos</Text> no início.
            </Text>
          </View>
        ) : null}
        <View style={styles.cfButtons}>
          <Button
            title="Cancelar"
            type={ButtonType.Outline}
            onPress={() => onEnd(CountdownResult.Cancelled)}
            style={[styles.cfButton, { flex: 1 }]}
          />
          <Button
            title="Registrar agora"
            onPress={() => onEnd(CountdownResult.Confirmed)}
            style={[styles.cfButton, { flex: 1.3 }]}
          />
        </View>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  // #ov-cf: full-screen countdown
  cf: { ...StyleSheet.absoluteFill, zIndex: 80, backgroundColor: '#0f1624' },
  cfBody: { flex: 1, justifyContent: 'center', alignItems: 'center', paddingHorizontal: 22 },
  cfAvatarRing: {
    width: 114,
    height: 114,
    borderRadius: 57,
    borderWidth: 3,
    borderColor: '#1fc3a4',
    alignItems: 'center',
    justifyContent: 'center',
  },
  cfAvatar: {
    width: 108,
    height: 108,
    borderRadius: 54,
    borderWidth: 3,
    borderColor: '#0f1624',
    backgroundColor: 'rgba(31,195,164,0.14)',
    alignItems: 'center',
    justifyContent: 'center',
  },
  cfAvatarText: { color: '#0f766e', fontSize: 34, fontWeight: '800' },
  cfName: {
    fontSize: 22,
    fontWeight: '700',
    color: '#fff',
    marginTop: 12,
    marginBottom: 6,
    textAlign: 'center',
    maxWidth: 420,
  },
  cfEmployment: {
    color: '#9aa7bd',
    fontSize: 12.5,
    minHeight: 15,
    textAlign: 'center',
    maxWidth: 420,
  },
  cfClock: { marginTop: 14, marginBottom: 2, alignItems: 'center' },
  cfTime: {
    fontSize: 46,
    fontWeight: '800',
    letterSpacing: -1,
    color: '#fff',
    lineHeight: 48,
    fontVariant: ['tabular-nums'],
  },
  cfDate: { color: '#9aa7bd', fontSize: 12.5, marginTop: 4 },
  cfRing: {
    width: 150,
    height: 150,
    marginTop: 18,
    marginBottom: 8,
    alignItems: 'center',
    justifyContent: 'center',
  },
  cfSec: { position: 'absolute', fontSize: 52, fontWeight: '800', color: '#fff' },
  cfText: { color: '#9aa7bd', fontSize: 15, marginBottom: 10 },
  cfLast: {
    width: '100%',
    maxWidth: 420,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    backgroundColor: '#1b2538',
    borderRadius: 14,
    paddingVertical: 10,
    paddingHorizontal: 12,
    marginBottom: 14,
  },
  cfLastText: { fontSize: 13.5, color: '#e5eaf2' },
  cfDocs: {
    width: '100%',
    maxWidth: 420,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    backgroundColor: 'rgba(245,158,11,0.12)',
    borderWidth: 1,
    borderColor: 'rgba(245,158,11,0.4)',
    borderRadius: 14,
    paddingVertical: 10,
    paddingHorizontal: 12,
    marginTop: -4,
    marginBottom: 14,
  },
  cfDocsText: { flex: 1, fontSize: 13, lineHeight: 17.5, color: '#e5eaf2' },
  cfButtons: { width: '100%', maxWidth: 420, flexDirection: 'row', gap: 10, marginTop: 6 },
  cfButton: { minHeight: 54 },
});
