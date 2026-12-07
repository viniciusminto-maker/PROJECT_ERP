/*
 * Device pairing: reads the panel QR (Dispositivos) or takes a typed address + token.
 * Chooses the mode: personal (one phone per person) or kiosk (fixed tablet/phone used by everyone).
 */
import { errorMessage } from '@/utils/errors';
import { PairingReason } from '@/constants/routes';
import { useEffect, useRef, useState } from 'react';
import {
  Animated,
  Easing,
  KeyboardAvoidingView,
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { CameraView, useCameraPermissions, type BarcodeScanningResult } from 'expo-camera';
import { router, useLocalSearchParams } from 'expo-router';
import { SafeAreaView } from 'react-native-safe-area-context';
import { readQrContent } from '@/services/qr';
import { useApp } from '@/context/AppContext';
import { Mode } from '@/types/device';
import {
  Notice,
  Button,
  Card,
  Logo,
  colors,
  shared,
  ButtonType,
  NoticeType,
} from '@/components/base';
import { Radial } from '@/components/Gradient';
import { vibrateShort } from '@/services/sound';
import { toast } from '@/components/Toast';
import { HeaderButton } from '@/components/Header';

export default function PairingScreen() {
  const { connect, company } = useApp();
  const params = useLocalSearchParams<{ reason?: string }>();
  const [permission, requestPermission] = useCameraPermissions();
  const [reading, setReading] = useState(false);
  const [base, setBase] = useState('');
  const [token, setToken] = useState('');
  const [mode, setMode] = useState<Mode>(Mode.Personal);
  const [msg, setMsg] = useState(
    params.reason === PairingReason.Disconnected
      ? 'Aparelho desconectado. Leia o QR code para conectar de novo.'
      : '',
  );
  const [msgType, setMsgType] = useState<NoticeType>(
    params.reason === PairingReason.Disconnected ? NoticeType.Ok : NoticeType.Error,
  );
  const [qrMsg, setQrMsg] = useState('Aponte a câmera para o QR code do dispositivo.');
  const [busy, setBusy] = useState(false);
  const read = useRef(false);

  async function signIn(serverBase: string, deviceToken: string) {
    setMsg('Conectando em ' + (serverBase || '') + '…');
    setMsgType(NoticeType.Info);
    setBusy(true);
    try {
      await connect(serverBase, deviceToken, mode);
      setMsg('');
      toast('Conectado' + (company ? ': ' + company : ''));
      router.replace('/');
    } catch (error) {
      setMsgType(NoticeType.Error);
      setMsg(errorMessage(error));
    } finally {
      setBusy(false);
    }
  }

  async function openQr() {
    setMsg('');
    if (!permission?.granted) {
      const permissionResult = await requestPermission();
      setMsgType(NoticeType.Error);
      if (!permissionResult.granted)
        return setMsg(
          'Sem permissão da câmera: libere nas configurações do aparelho ou digite o endereço e o token.',
        );
    }
    read.current = false;
    setQrMsg('Aponte a câmera para o QR code do dispositivo.');
    setReading(true);
  }

  function onReadQr(scan: BarcodeScanningResult) {
    if (read.current) return;
    const pairing = readQrContent(scan.data);
    if (!pairing)
      return setQrMsg('Esse QR não é de dispositivo. Use o QR de Dispositivos (QR) do painel.');
    read.current = true;
    vibrateShort();
    setReading(false);
    const pairingBase = pairing.base || base;
    setBase(pairingBase);
    setToken(pairing.token);
    signIn(pairingBase, pairing.token);
  }

  if (reading)
    return (
      <View style={{ flex: 1, backgroundColor: colors.dark }}>
        <CameraView
          style={StyleSheet.absoluteFill}
          facing="back"
          barcodeScannerSettings={{ barcodeTypes: ['qr'] }}
          onBarcodeScanned={onReadQr}
        />
        <SafeAreaView style={styles.qrTop} edges={['top']}>
          <View style={{ flexDirection: 'row', alignItems: 'center', gap: 10 }}>
            <HeaderButton icon="back" label="Voltar" onPress={() => setReading(false)} />
            <View style={{ flex: 1 }}>
              <Text style={styles.qrTitle}>Ler QR code</Text>
              <Text style={styles.qrSub}>Painel web › Dispositivos (QR)</Text>
            </View>
          </View>
        </SafeAreaView>
        <QrFrame />
        <SafeAreaView style={styles.qrBase} edges={['bottom']}>
          <Text style={styles.qrText}>{qrMsg}</Text>
          <Button
            title="Digitar manualmente"
            type={ButtonType.Outline}
            onPress={() => setReading(false)}
            style={styles.qrButton}
            height={46}
          />
        </SafeAreaView>
      </View>
    );

  return (
    <SafeAreaView style={shared.screen}>
      <Radial
        id="fundoSetup"
        cx={0.5}
        cy={0}
        rx={1.2}
        ry={0.6}
        stops={[
          ['#15344a', 0],
          ['#0f1624', 0.7, 0],
        ]}
      />
      <KeyboardAvoidingView
        style={{ flex: 1 }}
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      >
        <ScrollView contentContainerStyle={styles.setup} keyboardShouldPersistTaps="handled">
          <View style={styles.logo}>
            <Logo size={84} />
          </View>
          <Text style={[shared.title, { textAlign: 'center', marginTop: 6 }]}>PROJECT_ERP</Text>
          <Text style={[shared.sub, { textAlign: 'center', maxWidth: 320 }]}>
            Conecte este aparelho lendo o <Text style={styles.bold}>QR code</Text> em{' '}
            <Text style={styles.bold}>Dispositivos (QR)</Text> no painel web.
          </Text>

          <View style={styles.max}>
            <Text style={shared.label}>Como este aparelho vai ser usado?</Text>
            <View style={{ flexDirection: 'row', gap: 8 }}>
              {[Mode.Personal, Mode.Kiosk].map((m) => (
                <Pressable
                  key={m}
                  onPress={() => setMode(m)}
                  style={[
                    shared.option,
                    styles.mode,
                    mode === m && (m === Mode.Kiosk ? styles.modeKiosk : shared.optionOn),
                  ]}
                  accessibilityRole="radio"
                  accessibilityState={{ selected: mode === m }}
                >
                  <Text style={styles.modeTitle}>
                    {m === Mode.Personal ? 'Celular pessoal' : 'Quiosque'}
                  </Text>
                  <Text style={styles.modeSub}>
                    {m === Mode.Personal
                      ? 'Uma pessoa. Fica logada até tocar em Sair.'
                      : 'Aparelho da empresa, usado por todos.'}
                  </Text>
                </Pressable>
              ))}
            </View>
            <Button title="Ler QR code" icon="qr" onPress={openQr} disabled={busy} />
            <Notice text={msg} type={msgType} />
          </View>

          <View style={styles.sep}>
            <View style={styles.sepLine} />
            <Text style={styles.sepText}>ou digite</Text>
            <View style={styles.sepLine} />
          </View>

          <Card style={[styles.max, { gap: 10 }]}>
            <Text style={shared.label}>Endereço do servidor</Text>
            <TextInput
              style={[shared.field, styles.mono]}
              placeholder="https://servidor:8443"
              placeholderTextColor={colors.dim}
              value={base}
              onChangeText={setBase}
              autoCapitalize="none"
              autoCorrect={false}
              keyboardType="url"
            />
            <Text style={[shared.label, { marginTop: 4 }]}>Token do dispositivo</Text>
            <TextInput
              style={[shared.field, styles.mono]}
              placeholder="dvc_..."
              placeholderTextColor={colors.dim}
              value={token}
              onChangeText={setToken}
              autoCapitalize="none"
              autoCorrect={false}
              onSubmitEditing={() => signIn(base, token)}
            />
            <Button
              title="Conectar"
              icon="key"
              type={ButtonType.Secondary}
              onPress={() => signIn(base, token)}
              disabled={busy}
              style={{ marginTop: 6 }}
            />
          </Card>

          <Text style={styles.hint}>
            Depois de conectado o app funciona <Text style={styles.bold}>offline</Text>: baixa as
            faces com internet e envia os pontos quando a rede voltar.
          </Text>
        </ScrollView>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

/* reader frame (.qr-frame): darkened surroundings, blue corners (#60a5fa) and the sweeping line (2 s, back and forth) */
function QrFrame() {
  const sweep = useState(() => new Animated.Value(0))[0];
  useEffect(() => {
    const loop = Animated.loop(
      Animated.sequence([
        Animated.timing(sweep, {
          toValue: 1,
          duration: 1000,
          easing: Easing.inOut(Easing.ease),
          useNativeDriver: true,
        }),
        Animated.timing(sweep, {
          toValue: 0,
          duration: 1000,
          easing: Easing.inOut(Easing.ease),
          useNativeDriver: true,
        }),
      ]),
    );
    loop.start();
    return () => loop.stop();
  }, [sweep]);
  const [side, setSide] = useState(0);
  return (
    <View
      style={StyleSheet.absoluteFill}
      pointerEvents="none"
      onLayout={(e) => setSide(Math.min(300, e.nativeEvent.layout.width * 0.68))}
    >
      {side ? (
        <View
          style={{
            position: 'absolute',
            left: 0,
            right: 0,
            top: '48%',
            alignItems: 'center',
            transform: [{ translateY: -side / 2 }],
          }}
        >
          {/* darkens around (box-shadow 0 0 0 9999px rgba(11,18,32,.55)) */}
          <View
            style={{
              position: 'absolute',
              width: side + 4000,
              height: side + 4000,
              top: -2000,
              borderWidth: 2000,
              borderColor: 'rgba(11,18,32,0.55)',
              borderRadius: 2024,
            }}
          />
          <View style={{ width: side, height: side, borderRadius: 24 }}>
            {/* top/bottom bars (without the 18% corners) and sides */}
            <View style={[styles.qrBarH, { top: -3, left: side * 0.18, right: side * 0.18 }]} />
            <View style={[styles.qrBarH, { bottom: -3, left: side * 0.18, right: side * 0.18 }]} />
            <View style={[styles.qrBarV, { left: -3, top: side * 0.18, bottom: side * 0.18 }]} />
            <View style={[styles.qrBarV, { right: -3, top: side * 0.18, bottom: side * 0.18 }]} />
            <Animated.View
              style={[
                styles.qrScan,
                {
                  transform: [
                    {
                      translateY: sweep.interpolate({
                        inputRange: [0, 1],
                        outputRange: [side * 0.1, side * 0.88],
                      }),
                    },
                  ],
                },
              ]}
            />
          </View>
        </View>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  // .setup of the old app: everything centered, max width 360
  setup: {
    alignItems: 'center',
    paddingHorizontal: 22,
    paddingTop: 28,
    paddingBottom: 28,
    gap: 14,
  },
  logo: {
    marginTop: 24,
    borderRadius: 42,
    backgroundColor: '#0f1624',
    shadowColor: colors.logo,
    shadowOpacity: 0.25,
    shadowRadius: 17,
    shadowOffset: { width: 0, height: 14 },
    elevation: 10,
  },
  bold: { fontWeight: '700', color: colors.text },
  max: { width: '100%', maxWidth: 360, gap: 10 },
  mode: { flex: 1, gap: 3 },
  modeKiosk: { borderColor: colors.orange, backgroundColor: 'rgba(251,146,60,0.16)' },
  modeTitle: { fontSize: 14, fontWeight: '700', color: colors.title },
  modeSub: { fontSize: 11.5, color: colors.muted, lineHeight: 15.5 },
  sep: { flexDirection: 'row', alignItems: 'center', gap: 10, width: '100%', maxWidth: 360 },
  sepLine: { flex: 1, height: 1, backgroundColor: colors.border2 },
  sepText: { color: colors.dim, fontSize: 11.5 },
  mono: { fontFamily: Platform.OS === 'ios' ? 'Menlo' : 'monospace', fontSize: 14 },
  hint: { fontSize: 11.5, color: colors.dim, maxWidth: 320, lineHeight: 17, textAlign: 'center' },
  // QR reader (#scr-qr)
  qrTop: {
    position: 'absolute',
    top: 0,
    left: 0,
    right: 0,
    zIndex: 3,
    paddingHorizontal: 14,
    paddingTop: 10,
    paddingBottom: 10,
    minHeight: 62,
    backgroundColor: 'rgba(11,18,32,0.6)',
  },
  qrTitle: { color: '#fff', fontSize: 16.5, fontWeight: '800' },
  qrSub: { color: '#cbd5e1', fontSize: 11.5, marginTop: 2 },
  qrBarH: { position: 'absolute', height: 3, backgroundColor: '#60a5fa', borderRadius: 2 },
  qrBarV: { position: 'absolute', width: 3, backgroundColor: '#60a5fa', borderRadius: 2 },
  qrScan: {
    position: 'absolute',
    left: '8%',
    right: '8%',
    top: 0,
    height: 2,
    backgroundColor: '#60a5fa',
    opacity: 0.9,
  },
  qrBase: {
    position: 'absolute',
    bottom: 0,
    left: 0,
    right: 0,
    paddingHorizontal: 16,
    paddingBottom: 24,
    gap: 12,
  },
  qrText: { color: '#e2e8f0', fontSize: 13.5, textAlign: 'center', lineHeight: 20 },
  qrButton: { minHeight: 46, backgroundColor: colors.glassStrong, borderWidth: 0 },
});
