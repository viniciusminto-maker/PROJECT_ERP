/*
 * Photo window with the face engine: camera (front or back), shutter button and the result message.
 * Document: requires 1 face (the server checks it against the enrollment). PPE: "free" goes on even without a face read.
 */
import { errorMessage } from '@/utils/errors';
import { useRef, useState } from 'react';
import { Modal, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useCameraPermissions } from 'expo-camera';
import { FaceEngine, type CameraSide, type Capture, type FaceEngineRef } from './FaceEngine';
import { Button, colors, ButtonType } from '@/components/base';

interface Props {
  open: boolean;
  title: string;
  hint?: string;
  side?: CameraSide;
  free?: boolean;
  /** "Pular" button (optional photo, e.g. photo of the item) */
  canSkip?: boolean;
  onClose: (capture: Capture | null, skipped?: boolean) => void;
}

export function PhotoModal({
  open,
  title,
  hint = 'Olhe para a câmera e toque no botão',
  side = 'user',
  free = false,
  canSkip = false,
  onClose,
}: Props) {
  const engine = useRef<FaceEngineRef>(null);
  const [permission, requestPermission] = useCameraPermissions();
  const [msg, setMsg] = useState('');
  const [busy, setBusy] = useState(false);
  const [ready, setReady] = useState(false);

  async function take() {
    if (!engine.current) return;
    setBusy(true);
    setMsg(free ? 'Tirando a foto…' : 'Conferindo o rosto…');
    try {
      const capture = await engine.current.capture({ free });
      setMsg('');
      onClose(capture);
    } catch (error) {
      setMsg(errorMessage(error));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal
      visible={open}
      animationType="slide"
      onRequestClose={() => onClose(null)}
      onShow={() => {
        setReady(false);
        setMsg('');
        if (!permission?.granted) requestPermission();
      }}
    >
      <View style={{ flex: 1, backgroundColor: colors.dark }}>
        {open && permission?.granted ? (
          <FaceEngine active={false} side={side} onReady={() => setReady(true)} ref={engine} />
        ) : null}
        <SafeAreaView style={styles.top} edges={['top']}>
          <Text style={styles.title}>{title}</Text>
          <Text style={styles.hint}>{msg || hint}</Text>
        </SafeAreaView>
        <SafeAreaView style={styles.base} edges={['bottom']}>
          <Button
            title={busy ? 'Aguarde…' : 'Tirar a foto'}
            onPress={take}
            busy={busy}
            disabled={!ready}
          />
          <View style={{ flexDirection: 'row', gap: 8 }}>
            {canSkip ? (
              <Button
                title="Pular"
                type={ButtonType.Outline}
                onPress={() => onClose(null, true)}
                style={[styles.row, { flex: 1 }]}
              />
            ) : null}
            <Button
              title="Cancelar"
              type={ButtonType.Outline}
              onPress={() => onClose(null)}
              style={[styles.row, { flex: 1 }]}
            />
          </View>
        </SafeAreaView>
      </View>
    </Modal>
  );
}

const styles = StyleSheet.create({
  // full-screen camera (.al-cam-box / .fc-cam of the old app)
  top: {
    position: 'absolute',
    top: 0,
    left: 0,
    right: 0,
    padding: 16,
    gap: 6,
    backgroundColor: 'rgba(15,23,42,0.55)',
  },
  title: { color: '#fff', fontSize: 17, fontWeight: '800', textAlign: 'center' },
  hint: { color: '#fff', fontSize: 14, fontWeight: '700', textAlign: 'center' },
  base: { position: 'absolute', left: 0, right: 0, bottom: 0, padding: 16, gap: 8 },
  row: { backgroundColor: colors.glassStrong, borderWidth: 0 },
});
