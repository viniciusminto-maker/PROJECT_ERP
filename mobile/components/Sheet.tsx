/*
 * Bottom sheet (.sheet of app 2.x), with the same API as the old abrirSheet(): it opens, the person taps an option or a
 * button and the promise returns the value (null = closed by tapping outside / back). It can have fields (login, CPF).
 *   const result = await openSheet({ title: 'Este aparelho', options: [...], buttons: [{ v: '', title: 'Fechar' }] });
 * <SheetHost/> lives in the root layout (components/screens/RootLayout.tsx).
 */
import { useEffect, useRef, useState, type ReactNode } from 'react';
import {
  Animated,
  Image,
  KeyboardAvoidingView,
  Modal,
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { Button, ButtonType, colors } from './base';
import { Icon, type IconName } from './Icon';

export interface SheetOption {
  /** returned value; no value = information-only row (default cursor) */
  v?: string;
  title: string;
  sub?: string | string[];
  icon?: IconName;
  /** text inside the square (e.g. employment number) instead of the icon */
  n?: string;
  sel?: boolean;
  danger?: boolean;
  arrow?: boolean;
}
export interface SheetField {
  id: string;
  placeholder?: string;
  label?: string;
  secure?: boolean;
  numeric?: boolean;
  cpf?: boolean;
  multiline?: boolean;
  value?: string;
  max?: number;
}
export interface SheetButton {
  v: string;
  title: string;
  type?: ButtonType;
  icon?: IconName;
}
/** "Cancelar" button of a sheet (returns '') */
export const CANCEL_BUTTON: SheetButton = { v: '', title: 'Cancelar', type: ButtonType.Outline };
/** "Fechar" button of a sheet (returns '') */
export const CLOSE_BUTTON: SheetButton = { v: '', title: 'Fechar', type: ButtonType.Outline };

export interface SheetConfig {
  title?: string;
  sub?: string;
  image?: string;
  options?: SheetOption[];
  fields?: SheetField[];
  buttons?: SheetButton[];
  content?: ReactNode;
  /** button (v) triggered by Enter on the last field */
  enter?: string;
}
export interface SheetResponse {
  v: string | null;
  fields: Record<string, string>;
}

type SheetRequest = { cfg: SheetConfig; res: (r: SheetResponse) => void };
let openHost: ((p: SheetRequest) => void) | null = null;
let closeHost: ((v: string | null) => void) | null = null;

export function openSheet(cfg: SheetConfig): Promise<SheetResponse> {
  return new Promise((res) => {
    if (!openHost) return res({ v: null, fields: {} });
    openHost({ cfg, res });
  });
}
/** closes the open sheet (inactivity, screen change) returning null */
export function closeSheet(): void {
  closeHost?.(null);
}

const maskCpf = (text: string) => {
  const digits = text.replace(/\D/g, '').slice(0, 11);
  return digits
    .replace(/(\d{3})(\d)/, '$1.$2')
    .replace(/(\d{3})(\d)/, '$1.$2')
    .replace(/(\d{3})(\d{1,2})$/, '$1-$2');
};

export function SheetHost() {
  const { bottom } = useSafeAreaInsets();
  const [request, setRequest] = useState<SheetRequest | null>(null);
  const [fields, setFields] = useState<Record<string, string>>({});
  const background = useState(() => new Animated.Value(0))[0];
  const rise = useState(() => new Animated.Value(0))[0];
  const current = useRef<SheetRequest | null>(null);
  const values = useRef<Record<string, string>>({});

  useEffect(() => {
    openHost = (request) => {
      current.current?.res({ v: null, fields: {} });
      current.current = request;
      const start: Record<string, string> = {};
      for (const field of request.cfg.fields ?? []) start[field.id] = field.value ?? '';
      values.current = start;
      setFields(start);
      setRequest(request);
      background.setValue(0);
      rise.setValue(0);
      Animated.parallel([
        Animated.timing(background, { toValue: 1, duration: 180, useNativeDriver: true }),
        Animated.timing(rise, { toValue: 1, duration: 220, useNativeDriver: true }),
      ]).start();
    };
    closeHost = (result) => {
      const pending = current.current;
      if (!pending) return;
      current.current = null;
      setRequest(null);
      pending.res({ v: result, fields: { ...values.current } });
    };
    return () => {
      openHost = null;
      closeHost = null;
    };
  }, [background, rise]);

  const close = (v: string | null) => closeHost?.(v);
  const change = (id: string, text: string) => {
    values.current = { ...values.current, [id]: text };
    setFields(values.current);
  };
  const cfg = request?.cfg;

  return (
    <Modal
      visible={!!request}
      transparent
      animationType="none"
      statusBarTranslucent
      onRequestClose={() => close(null)}
    >
      <KeyboardAvoidingView
        style={{ flex: 1 }}
        behavior={Platform.OS === 'ios' ? 'padding' : 'height'}
      >
        <Animated.View
          style={[StyleSheet.absoluteFill, styles.background, { opacity: background }]}
        >
          <Pressable
            style={StyleSheet.absoluteFill}
            onPress={() => close(null)}
            accessibilityLabel="Fechar"
          />
        </Animated.View>
        <View style={{ flex: 1, justifyContent: 'flex-end' }} pointerEvents="box-none">
          <Animated.View
            style={[
              styles.sheet,
              {
                paddingBottom: 18 + bottom,
                transform: [
                  { translateY: rise.interpolate({ inputRange: [0, 1], outputRange: [40, 0] }) },
                ],
              },
            ]}
          >
            <ScrollView keyboardShouldPersistTaps="handled" showsVerticalScrollIndicator={false}>
              <View style={styles.handle} />
              {cfg?.title ? <Text style={styles.h3}>{cfg.title}</Text> : null}
              {cfg?.sub ? (
                <Text style={styles.sub}>{cfg.sub}</Text>
              ) : (
                <View style={{ height: 10 }} />
              )}
              {cfg?.image ? (
                <Image source={{ uri: cfg.image }} style={styles.img} resizeMode="contain" />
              ) : null}
              {cfg?.content}
              {(cfg?.options ?? []).map((o, i) => (
                <Option
                  key={i}
                  o={o}
                  onPress={o.v !== undefined ? () => close(o.v ?? null) : undefined}
                />
              ))}
              {(cfg?.fields ?? []).map((c, i) => (
                <View key={c.id} style={{ marginTop: i ? 8 : 0 }}>
                  {c.label ? <Text style={styles.lbl}>{c.label}</Text> : null}
                  <TextInput
                    style={[styles.inp, c.cpf && styles.inpCpf, c.multiline && styles.inpMulti]}
                    placeholder={c.placeholder}
                    placeholderTextColor={colors.dim}
                    value={fields[c.id] ?? ''}
                    onChangeText={(t) => change(c.id, c.cpf ? maskCpf(t) : t)}
                    secureTextEntry={c.secure}
                    keyboardType={c.numeric || c.cpf ? 'number-pad' : 'default'}
                    autoCapitalize="none"
                    autoCorrect={false}
                    maxLength={c.cpf ? 14 : c.max}
                    multiline={c.multiline}
                    autoFocus={i === 0 && !c.multiline}
                    returnKeyType={i === (cfg?.fields?.length ?? 0) - 1 ? 'done' : 'next'}
                    onSubmitEditing={
                      i === (cfg?.fields?.length ?? 0) - 1 && cfg?.enter
                        ? () => close(cfg.enter ?? null)
                        : undefined
                    }
                  />
                </View>
              ))}
              {(cfg?.buttons ?? []).map((b, i) => (
                <Button
                  key={i}
                  title={b.title}
                  icon={b.icon}
                  type={
                    b.type ?? (b.v === '' || b.v === 'x' ? ButtonType.Outline : ButtonType.Primary)
                  }
                  onPress={() => close(b.v)}
                  style={{ marginTop: i === 0 ? 12 : 8 }}
                />
              ))}
            </ScrollView>
          </Animated.View>
        </View>
      </KeyboardAvoidingView>
    </Modal>
  );
}

/** card option (.op): square with icon or number, title and subtitles; .sel (teal) and .dan (red) */
export function Option({ o, onPress }: { o: SheetOption; onPress?: () => void }) {
  const subs = o.sub === undefined ? [] : Array.isArray(o.sub) ? o.sub : [o.sub];
  const countColor = o.sel ? '#0f1624' : o.danger ? colors.red : '#0f766e';
  return (
    <Pressable
      onPress={onPress}
      disabled={!onPress}
      style={({ pressed }) => [
        styles.op,
        o.sel && styles.opSel,
        pressed && { transform: [{ scale: 0.98 }] },
      ]}
      accessibilityRole={onPress ? 'button' : undefined}
    >
      <View style={[styles.n, o.sel && styles.nSel, o.danger && styles.nDan]}>
        {o.n !== undefined ? (
          <Text style={[styles.nText, { color: countColor }]}>{o.n}</Text>
        ) : o.icon ? (
          <Icon name={o.icon} size={22} color={countColor} />
        ) : null}
      </View>
      <View style={{ flex: 1, minWidth: 0 }}>
        <Text style={[styles.opT, o.danger && { color: colors.redText }]}>{o.title}</Text>
        {subs.map((x, i) => (
          <Text key={i} style={styles.opS}>
            {x}
          </Text>
        ))}
      </View>
      {o.arrow ? <Icon name="next" size={22} color={colors.dim} /> : null}
    </Pressable>
  );
}

const styles = StyleSheet.create({
  background: { backgroundColor: 'rgba(15,23,42,0.38)' },
  // .sheet: #172033 background, radius 24 on top, upward shadow
  sheet: {
    width: '100%',
    maxWidth: 520,
    alignSelf: 'center',
    maxHeight: '86%',
    backgroundColor: '#172033',
    borderTopLeftRadius: 24,
    borderTopRightRadius: 24,
    paddingHorizontal: 16,
    paddingTop: 10,
    shadowColor: '#000',
    shadowOpacity: 0.5,
    shadowRadius: 20,
    shadowOffset: { width: 0, height: -10 },
    elevation: 24,
  },
  handle: {
    alignSelf: 'center',
    width: 42,
    height: 5,
    borderRadius: 9,
    backgroundColor: colors.border2,
    marginBottom: 12,
  },
  h3: { fontSize: 17, fontWeight: '800', color: colors.title, marginBottom: 4 },
  sub: { fontSize: 12.5, color: colors.muted, marginBottom: 14, lineHeight: 18 },
  img: { width: '100%', height: 260, borderRadius: 10, marginBottom: 10, backgroundColor: '#000' },
  lbl: {
    fontSize: 11,
    fontWeight: '700',
    color: colors.muted,
    textTransform: 'uppercase',
    letterSpacing: 0.66,
    marginBottom: 6,
  },
  inp: {
    height: 48,
    paddingHorizontal: 14,
    fontSize: 14,
    backgroundColor: '#1b2538',
    borderWidth: 1.5,
    borderColor: '#34425f',
    borderRadius: 12,
    color: '#e5eaf2',
  },
  inpCpf: { textAlign: 'center', fontSize: 18, letterSpacing: 1.1 },
  inpMulti: { height: 'auto', minHeight: 80, paddingVertical: 10, textAlignVertical: 'top' },
  // .op
  op: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    padding: 14,
    borderWidth: 1.5,
    borderColor: '#2a3650',
    borderRadius: 16,
    backgroundColor: '#172033',
    marginBottom: 10,
  },
  opSel: { borderColor: '#1fc3a4', backgroundColor: 'rgba(31,195,164,0.16)' },
  n: {
    width: 40,
    height: 40,
    borderRadius: 12,
    backgroundColor: 'rgba(31,195,164,0.14)',
    alignItems: 'center',
    justifyContent: 'center',
  },
  nSel: { backgroundColor: '#1fc3a4' },
  nDan: { backgroundColor: 'rgba(239,68,68,0.14)' },
  nText: { fontWeight: '800', fontSize: 16 },
  opT: { fontSize: 14.5, fontWeight: '700', color: '#eef2f8' },
  opS: { fontSize: 12, color: colors.muted },
});
