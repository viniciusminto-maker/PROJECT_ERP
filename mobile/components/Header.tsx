/*
 * Screen header, like .hdr of app 2.x: navy gradient (120deg #1a2540 → #1e2a44 → #23365a), 3px teal/blue strip at
 * the bottom, translucent rounded-square back button, bold white title and grey subtitle.
 * The menu and the PPE menu use the .mn-hdr header (MenuHeader).
 */
import { useEffect, useState, type ReactNode } from 'react';
import { Animated, Easing, Pressable, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { Logo } from './base';
import { GRADIENTS, Gradient } from './Gradient';
import { Icon, type IconName } from './Icon';
import { fontSizes } from '@/constants/theme';

export interface HeaderProps {
  options: { title?: string };
  back?: unknown;
  navigation: { goBack: () => void };
}

export function Header({
  options,
  back,
  navigation,
  sub,
  right,
  title,
  onBack,
}: HeaderProps & { sub?: string; right?: ReactNode; title?: ReactNode; onBack?: () => void }) {
  const { top } = useSafeAreaInsets();
  return (
    <View style={styles.shadow}>
      <Gradient
        degrees={120}
        colors={GRADIENTS.top}
        locations={[0, 0.55, 1]}
        style={{ paddingTop: top }}
      >
        <View style={styles.row}>
          {back || onBack ? (
            <HeaderButton icon="back" label="Voltar" onPress={onBack ?? navigation.goBack} />
          ) : null}
          <View style={{ flex: 1, minWidth: 0 }}>
            {title ?? (
              <Text style={styles.title} numberOfLines={1}>
                {options.title}
              </Text>
            )}
            {sub ? (
              <Text style={styles.sub} numberOfLines={1}>
                {sub}
              </Text>
            ) : null}
          </View>
          {right}
        </View>
        <Stripe />
      </Gradient>
    </View>
  );
}

/** 3px strip under the header: 90deg gradient #1fc3a4 → #38bdf8 (60%) → #1fc3a4 */
export function Stripe() {
  return (
    <Gradient
      degrees={90}
      colors={GRADIENTS.stripe}
      locations={[0, 0.6, 1]}
      style={styles.stripe}
    />
  );
}

/** square header button (.icon-btn: 40px, radius 14, 8% white background); spinning = .spin (syncing) */
export function HeaderButton({
  icon,
  label,
  onPress,
  spinning,
}: {
  icon: IconName;
  label: string;
  onPress: () => void;
  spinning?: boolean;
}) {
  const spin = useState(() => new Animated.Value(0))[0];
  useEffect(() => {
    if (!spinning) {
      spin.stopAnimation();
      spin.setValue(0);
      return;
    }
    const loop = Animated.loop(
      Animated.timing(spin, {
        toValue: 1,
        duration: 1000,
        easing: Easing.linear,
        useNativeDriver: true,
      }),
    );
    loop.start();
    return () => loop.stop();
  }, [spinning, spin]);
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityLabel={label}
      style={({ pressed }) => [styles.button, pressed && styles.buttonOn]}
    >
      <Animated.View
        style={{
          transform: [
            { rotate: spin.interpolate({ inputRange: [0, 1], outputRange: ['0deg', '360deg'] }) },
          ],
        }}
      >
        <Icon name={icon} color="#fff" />
      </Animated.View>
    </Pressable>
  );
}

/** header of the start menu and the PPE menu (.mn-hdr): centered title, logo/back/⋮ on the sides */
export function MenuHeader({
  title,
  sub,
  left,
  right,
}: {
  title: string;
  sub?: string;
  left: ReactNode;
  right: ReactNode;
}) {
  const { top } = useSafeAreaInsets();
  return (
    <View style={[styles.menu, { paddingTop: top + 10 }]}>
      <View style={styles.side}>{left}</View>
      <View style={styles.menuMiddle}>
        <Text style={styles.menuTitle} numberOfLines={1}>
          {title}
        </Text>
        {sub ? (
          <Text style={styles.menuSub} numberOfLines={1}>
            {sub}
          </Text>
        ) : null}
      </View>
      <View style={styles.side}>{right}</View>
    </View>
  );
}

/** .mn-ic.mn-logo: the 42px round logo */
export function MenuLogo() {
  return <Logo size={42} />;
}

/** .mn-kebab: button without background (42px) */
export function KebabButton({
  icon,
  label,
  onPress,
}: {
  icon: IconName;
  label: string;
  onPress: () => void;
}) {
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityLabel={label}
      style={({ pressed }) => [
        styles.kebab,
        pressed && { backgroundColor: 'rgba(255,255,255,0.08)' },
      ]}
    >
      <Icon name={icon} color="#fff" />
    </Pressable>
  );
}

const styles = StyleSheet.create({
  shadow: {
    backgroundColor: '#1e2a44',
    shadowColor: '#0f172a',
    shadowOpacity: 0.18,
    shadowRadius: 12,
    shadowOffset: { width: 0, height: 8 },
    elevation: 6,
    zIndex: 2,
  },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    paddingHorizontal: 14,
    paddingVertical: 10,
    minHeight: 62,
  },
  title: {
    fontSize: fontSizes.headerTitle,
    fontWeight: '800',
    color: '#fff',
    letterSpacing: -0.2,
    lineHeight: 19,
  },
  sub: { fontSize: fontSizes.headerSub, color: '#b8c4d8', marginTop: 2 },
  stripe: { height: 3 },
  button: {
    width: 40,
    height: 40,
    borderRadius: 14,
    backgroundColor: 'rgba(255,255,255,0.08)',
    alignItems: 'center',
    justifyContent: 'center',
  },
  buttonOn: { backgroundColor: 'rgba(255,255,255,0.2)', transform: [{ scale: 0.92 }] },
  menu: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    paddingHorizontal: 14,
    paddingBottom: 10,
    borderBottomWidth: 1,
    borderBottomColor: 'rgba(255,255,255,0.08)',
  },
  side: { width: 42, height: 42, alignItems: 'center', justifyContent: 'center' },
  menuMiddle: { flex: 1, minWidth: 0, alignItems: 'center' },
  menuTitle: { fontSize: 17, fontWeight: '700', letterSpacing: 0.2, color: '#e8edf5' },
  menuSub: { fontSize: 12, color: '#8a97ad', marginTop: 2 },
  kebab: {
    width: 42,
    height: 42,
    borderRadius: 12,
    alignItems: 'center',
    justifyContent: 'center',
  },
});
