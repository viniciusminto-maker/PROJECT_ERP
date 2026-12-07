/* Common screen parts, with the look of app 2.x (colors and sizes in @/constants/theme) */
import type { ComponentProps, ReactNode } from 'react';
import {
  ActivityIndicator,
  Image,
  Pressable,
  StyleSheet,
  Text,
  View,
  type StyleProp,
  type TextStyle,
  type ViewStyle,
} from 'react-native';
import Feather from '@expo/vector-icons/Feather';
import { colors, fontSizes, radii, shadows, soften } from '@/constants/theme';
import { GRADIENTS, Gradient } from './Gradient';
import { Icon, type IconName } from './Icon';

export { colors, fontSizes, radii, shadows, soften } from '@/constants/theme';

/** stroke icons (the old app used 2px rounded stroke SVG: Feather is the closest set) */
export type FeatherIconName = ComponentProps<typeof Feather>['name'];

export function FeatherIcon({
  name,
  size = 22,
  iconColor = colors.text,
  style,
}: {
  name: FeatherIconName;
  size?: number;
  iconColor?: string;
  style?: StyleProp<TextStyle>;
}) {
  return <Feather name={name} size={size} color={iconColor} style={style} />;
}

const LOGO = require('../assets/logo.png') as number;

/** round PROJECT_ERP logo (img/logo.svg of the old app) */
export function Logo({ size = 42 }: { size?: number }) {
  return (
    <Image
      source={LOGO}
      style={{ width: size, height: size }}
      resizeMode="contain"
      accessibilityIgnoresInvertColors
    />
  );
}

/** look of a <Button/> (.btn.pri / .btn.lin / .btn.sec / .btn.dan of app 2.x) */
export const ButtonType = {
  Primary: 'primary',
  Outline: 'outline',
  Secondary: 'secondary',
  Danger: 'danger',
} as const;
export type ButtonType = (typeof ButtonType)[keyof typeof ButtonType];

/** kind of a <Notice/> (.msg err / info / ok of app 2.x) */
export const NoticeType = { Error: 'error', Info: 'info', Ok: 'ok' } as const;
export type NoticeType = (typeof NoticeType)[keyof typeof NoticeType];

export function Button({
  title,
  onPress,
  type = ButtonType.Primary,
  busy = false,
  disabled = false,
  featherIcon,
  icon,
  style,
  height,
}: {
  title: string;
  onPress: () => void;
  type?: ButtonType;
  busy?: boolean;
  disabled?: boolean;
  featherIcon?: FeatherIconName;
  /** app 2.x icon (SVG): prefer this one */
  icon?: IconName;
  style?: StyleProp<ViewStyle>;
  /** altura (.btn = 52) */
  height?: number;
}) {
  const blocked = disabled || busy;
  // old CSS colors in the dark theme: .btn.pri white; .btn.sec #0f766e; .btn.lin #eef2f8; .btn.dan #ef4444
  const textColor =
    type === ButtonType.Primary
      ? '#fff'
      : type === ButtonType.Danger
        ? colors.red
        : type === ButtonType.Secondary
          ? '#0f766e'
          : colors.title;
  const inner = busy ? (
    <ActivityIndicator color={textColor} />
  ) : (
    <>
      {icon ? (
        <Icon name={icon} size={22} color={textColor} />
      ) : featherIcon ? (
        <FeatherIcon name={featherIcon} size={20} iconColor={textColor} />
      ) : null}
      {title ? (
        <Text style={[shared.buttonText, { color: textColor }]} numberOfLines={2}>
          {title}
        </Text>
      ) : null}
    </>
  );
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={title || undefined}
      accessibilityState={{ disabled: blocked, busy }}
      onPress={blocked ? undefined : onPress}
      style={({ pressed }) => [
        shared.button,
        height ? { minHeight: height } : null,
        shared[type],
        blocked && shared.disabled,
        pressed && !blocked && shared.pressed,
        style,
      ]}
    >
      {type === ButtonType.Primary ? (
        <Gradient
          degrees={135}
          colors={GRADIENTS.button}
          style={[StyleSheet.absoluteFill, { borderRadius: radii.button }]}
        />
      ) : null}
      {inner}
    </Pressable>
  );
}

export function Card({ children, style }: { children: ReactNode; style?: StyleProp<ViewStyle> }) {
  return <View style={[shared.card, style]}>{children}</View>;
}

/** message (.msg err/ok/info of the old app) */
export function Notice({ text, type = NoticeType.Error }: { text: string; type?: NoticeType }) {
  if (!text) return null;
  const [background, border, txt] =
    type === NoticeType.Error
      ? [colors.redSoft, 'rgba(239,68,68,0.35)', colors.redText]
      : type === NoticeType.Ok
        ? [colors.greenSoft, 'rgba(16,185,129,0.35)', colors.greenText]
        : [colors.primarySoft, colors.primarySoft2, colors.primaryText];
  return (
    <View style={[shared.notice, { backgroundColor: background, borderColor: border }]}>
      <Text style={[shared.noticeText, { color: txt }]}>{text}</Text>
    </View>
  );
}

/** pill badge (.st / .badge / .doc-st of the old app): translucent background of the color, text in the color */
export function Badge({ text, badgeColor = colors.muted }: { text: string; badgeColor?: string }) {
  return (
    <Text style={[shared.badge, { color: badgeColor, backgroundColor: soften(badgeColor) }]}>
      {text}
    </Text>
  );
}

export const shared = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.background },
  content: { paddingHorizontal: 16, paddingTop: 14, paddingBottom: 24, gap: 12 },
  title: { fontSize: fontSizes.title, fontWeight: '800', color: colors.title, letterSpacing: -0.4 },
  sub: { fontSize: fontSizes.sub, color: colors.muted, lineHeight: 20 },
  label: {
    fontSize: fontSizes.label,
    fontWeight: '700',
    color: colors.muted,
    textTransform: 'uppercase',
    letterSpacing: 0.66,
    marginBottom: 2,
  },
  section: {
    fontSize: fontSizes.section,
    fontWeight: '800',
    color: colors.muted,
    textTransform: 'uppercase',
    letterSpacing: 0.9,
    marginTop: 8,
  },
  field: {
    minHeight: 48,
    backgroundColor: colors.panel,
    borderWidth: 1.5,
    borderColor: colors.border2,
    borderRadius: radii.field,
    paddingHorizontal: 14,
    paddingVertical: 10,
    fontSize: 15,
    color: colors.text,
  },
  button: {
    minHeight: 52,
    borderRadius: radii.button,
    alignItems: 'center',
    justifyContent: 'center',
    flexDirection: 'row',
    gap: 10,
    paddingHorizontal: 16,
  },
  primary: { backgroundColor: colors.primaryButton, ...shadows.button },
  danger: { backgroundColor: colors.redSoft },
  secondary: { backgroundColor: colors.primarySoft },
  outline: { backgroundColor: colors.card, borderWidth: 1.5, borderColor: colors.border },
  disabled: { opacity: 0.55 },
  pressed: { opacity: 0.85, transform: [{ scale: 0.97 }] },
  buttonText: { fontSize: fontSizes.button, fontWeight: '700' },
  card: {
    backgroundColor: colors.card,
    borderRadius: radii.card,
    padding: 14,
    borderWidth: 1,
    borderColor: colors.border,
    ...shadows.card,
  },
  notice: {
    borderWidth: 1,
    borderRadius: radii.notice,
    paddingHorizontal: 12,
    paddingVertical: 10,
  },
  noticeText: { fontSize: fontSizes.notice, lineHeight: 18 },
  empty: {
    textAlign: 'center',
    color: colors.muted,
    fontSize: 13,
    lineHeight: 20,
    paddingVertical: 32,
    paddingHorizontal: 16,
    margin: 16,
    backgroundColor: colors.card,
    borderWidth: 1.5,
    borderStyle: 'dashed',
    borderColor: colors.border2,
    borderRadius: radii.card,
    overflow: 'hidden',
  },
  badge: {
    fontSize: 10.5,
    fontWeight: '800',
    textTransform: 'uppercase',
    letterSpacing: 0.3,
    borderRadius: radii.pill,
    paddingHorizontal: 9,
    paddingVertical: 3,
    overflow: 'hidden',
  },
  // pill tabs/filters (.al-abas / .seg)
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: 6 },
  chip: {
    borderWidth: 1,
    borderColor: 'rgba(255,255,255,0.12)',
    backgroundColor: 'rgba(255,255,255,0.05)',
    borderRadius: radii.pill,
    paddingHorizontal: 14,
    paddingVertical: 8,
  },
  chipOn: { backgroundColor: colors.primary, borderColor: colors.primary },
  chipText: { color: '#cbd5e1', fontSize: 13, fontWeight: '700' },
  chipTextOn: { color: colors.onPrimary },
  // selectable card option (.op / .modo-op)
  option: {
    borderWidth: 1.5,
    borderColor: colors.border2,
    backgroundColor: colors.card,
    borderRadius: 14,
    padding: 12,
  },
  optionOn: { borderColor: colors.primary, backgroundColor: 'rgba(31,195,164,0.16)' },
  // background of the bottom sheets (.sheet)
  sheetBackdrop: { flex: 1, justifyContent: 'flex-end', backgroundColor: 'rgba(15,23,42,0.55)' },
  sheet: {
    backgroundColor: colors.card,
    borderTopLeftRadius: radii.sheet,
    borderTopRightRadius: radii.sheet,
    paddingHorizontal: 16,
    paddingTop: 10,
    paddingBottom: 18,
    gap: 12,
    ...shadows.sheet,
  },
  handle: {
    alignSelf: 'center',
    width: 42,
    height: 5,
    borderRadius: 9,
    backgroundColor: colors.border2,
    marginBottom: 2,
  },
});
