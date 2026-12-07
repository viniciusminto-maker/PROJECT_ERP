/* PDF window: loads (async function), shows it in the viewer with zoom and offers save/share and extra actions */
import { errorMessage } from '@/utils/errors';
import { useEffect, useState, type ReactNode } from 'react';
import { Modal, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { PdfViewer, saveFile } from '@/components/webview/PdfViewer';
import type { Pdf } from '@/types/pdf';
import { Notice, Button, colors, ButtonType } from './base';

export type { Pdf } from '@/types/pdf';

interface Props {
  title: string;
  load: (() => Promise<Pdf>) | null;
  onClose: () => void;
  extra?: (pdf: Pdf) => ReactNode;
}

export function PdfModal({ title, load, onClose, extra }: Props) {
  const [pdf, setPdf] = useState<Pdf | null>(null);
  const [error, setError] = useState('');
  const [zoom, setZoom] = useState(1);

  useEffect(() => {
    if (!load) return;
    let alive = true;
    load()
      .then((p) => alive && (setPdf(p), setError('')))
      .catch((e: unknown) => alive && setError(errorMessage(e)));
    return () => {
      alive = false;
      setPdf(null);
      setZoom(1);
    };
  }, [load]);

  return (
    <Modal visible={!!load} animationType="slide" onRequestClose={onClose}>
      <SafeAreaView style={styles.screen}>
        <View style={styles.top}>
          <View style={{ flex: 1 }}>
            <Text style={styles.title} numberOfLines={2}>
              {title}
            </Text>
            {pdf?.sub ? <Text style={styles.sub}>{pdf.sub}</Text> : null}
          </View>
          <Button title="Fechar" type={ButtonType.Outline} onPress={onClose} />
        </View>
        <View style={{ flex: 1 }}>
          {pdf ? (
            <PdfViewer base64={pdf.base64} zoom={zoom} mark={pdf.mark} />
          ) : error ? (
            <Notice text={error} />
          ) : (
            <Text style={styles.sub}>Gerando o PDF…</Text>
          )}
        </View>
        {pdf ? (
          <View style={styles.footer}>
            <Button
              title="−"
              type={ButtonType.Outline}
              onPress={() => setZoom(Math.max(1, zoom - 0.5))}
              style={styles.zoom}
            />
            <Button
              title="+"
              type={ButtonType.Outline}
              onPress={() => setZoom(Math.min(3, zoom + 0.5))}
              style={styles.zoom}
            />
            <Button
              title="Salvar / compartilhar"
              type={ButtonType.Outline}
              onPress={() =>
                saveFile(pdf.base64, pdf.name).catch((e: Error) => setError(e.message))
              }
              style={{ flex: 1 }}
            />
          </View>
        ) : null}
        {pdf && extra ? extra(pdf) : null}
      </SafeAreaView>
    </Modal>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.background, padding: 12, gap: 10 },
  top: { flexDirection: 'row', alignItems: 'center', gap: 10 },
  title: { fontSize: 18, fontWeight: '800', color: colors.text },
  sub: { fontSize: 13, color: colors.muted },
  footer: { flexDirection: 'row', gap: 8 },
  zoom: { width: 54 },
});
