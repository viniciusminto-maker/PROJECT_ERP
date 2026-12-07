/*
 * Documents to sign (panel › Documentos): read to the end, sign with the finger and take the photo right away — the
 * server compares the photo with the registered face (65%) and keeps the signature, the photo, the location and the
 * device. Needs internet.
 */
import {
  DocumentFormat,
  DocumentStatus,
  fetchDocument,
  fetchDocuments,
  signDocument,
  type Document,
  type DocumentItem,
} from '@/api/documents';
import { MINUTE_MS } from '@/constants/time';
import { Mode } from '@/types/device';
import type { Geo } from '@/types/punch';
import { brDateTime, toBrDate } from '@/utils/dates';
import { errorMessage } from '@/utils/errors';
import { useCallback, useState } from 'react';
import {
  Modal,
  Platform,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import type { ComponentType } from 'react';
import { SafeAreaView } from 'react-native-safe-area-context';
import * as Location from 'expo-location';
import { WebView as RawWebView, type WebViewProps } from 'react-native-webview';
import { useApp } from '@/context/AppContext';
import { PhotoModal } from '@/components/face/PhotoModal';
import type { Capture } from '@/components/face/FaceEngine';
import {
  Notice,
  Button,
  Card,
  Badge,
  colors,
  shared,
  ButtonType,
  NoticeType,
} from '@/components/base';
import { PdfModal, type Pdf } from '@/components/PdfModal';
import { Icon } from '@/components/Icon';
import { Gate, GateMode, CurrentEmployment } from '@/components/Gate';
import { useSubtitle } from '@/hooks/useSubtitle';
import { toast } from '@/components/Toast';
import { SignaturePad } from '@/components/webview/SignaturePad';
import { saveFile } from '@/components/webview/PdfViewer';
import { useDeferredLoad } from '@/hooks/useDeferredLoad';

const WebView = RawWebView as unknown as ComponentType<WebViewProps>;

/** steps after reading: the signature, then the photo */
const SignStep = { Closing: 'closing', Signature: 'signature', Photo: 'photo' } as const;
type SignStep = (typeof SignStep)[keyof typeof SignStep];

/** iOS does not open a modal while another one is closing: wait for the animation */
const MODAL_ANIMATION_MS = 400;
/** a known location up to this old goes with the signature */
const LOCATION_MAX_AGE_MS = MINUTE_MS;

function Documents() {
  const { api, employee, device } = useApp();
  const pk = employee?.employment.pk ?? '';
  useSubtitle(employee?.person.name);
  const [items, setItems] = useState<DocumentItem[]>([]);
  const [msg, setMsg] = useState('');
  const [loading, setLoading] = useState(false);
  const [doc, setDoc] = useState<Document | null>(null);
  const [openPdf, setOpenPdf] = useState<(() => Promise<Pdf>) | null>(null);
  const [step, setStep] = useState<SignStep | null>(null);
  const [png, setPng] = useState<string | null>(null);
  const [sending, setSending] = useState(false);

  const load = useCallback(async () => {
    if (!api || !pk) return;
    setLoading(true);
    try {
      setItems(await fetchDocuments(api, pk));
      setMsg('');
    } catch (error) {
      setMsg(errorMessage(error));
    } finally {
      setLoading(false);
    }
  }, [api, pk]);

  useDeferredLoad(load);

  async function openDoc(id: number) {
    if (!api) return;
    try {
      const opened = await fetchDocument(api, pk, id);
      setDoc(opened);
      if (opened.format === DocumentFormat.Pdf && opened.pdfBase64) {
        const base64 = opened.pdfBase64;
        const signed = opened.status === DocumentStatus.Signed;
        setOpenPdf(() => async () => ({
          base64,
          name: `${opened.title}${signed ? ' - assinado' : ''}.pdf`,
          sub: signed
            ? 'Assinado em ' + brDateTime(opened.signedAt ?? '')
            : 'Leia até o fim e assine',
        }));
      }
    } catch (error) {
      setMsg(errorMessage(error));
    }
  }

  function closeDoc() {
    setDoc(null);
    setOpenPdf(null);
  }

  async function send(capture: Capture) {
    if (!api || !doc || !png) return;
    setSending(true);
    try {
      let geo: Geo | null = null;
      try {
        if ((await Location.getForegroundPermissionsAsync()).granted) {
          const position = await Location.getLastKnownPositionAsync({
            maxAge: LOCATION_MAX_AGE_MS,
          });
          if (position)
            geo = {
              lat: position.coords.latitude,
              lng: position.coords.longitude,
              accuracy: position.coords.accuracy ?? null,
            };
        }
      } catch {
        /* no location: signs without it */
      }
      const message = await signDocument(api, pk, doc.id, {
        signature: png,
        photo: capture.photo,
        descriptor: capture.descriptor,
        geo,
        deviceLabel: `App 3${device?.mode === Mode.Kiosk ? ' (quiosque)' : ''} · ${Platform.OS} ${Platform.Version}`,
      });
      toast(message || 'Documento assinado');
      closeDoc();
      load();
    } catch (error) {
      setMsg(errorMessage(error));
    } finally {
      setSending(false);
      setPng(null);
    }
  }

  if (!employee) return <Text style={shared.empty}>Identifique-se primeiro.</Text>;
  const pending = items.filter((item) => item.status !== DocumentStatus.Signed);
  const done = items.filter((item) => item.status === DocumentStatus.Signed);
  const canSign = doc && doc.status !== DocumentStatus.Signed;
  // iOS does not open a modal while another is open: close the reader, wait, then open the signature
  const after = (next: () => void) => setTimeout(next, MODAL_ANIMATION_MS);
  const signButtonLabel = canSign ? (
    <Button
      title="Assinar"
      busy={sending}
      onPress={() => {
        setOpenPdf(null);
        setStep(SignStep.Closing);
        after(() => setStep(SignStep.Signature));
      }}
    />
  ) : null;

  return (
    <ScrollView
      style={shared.screen}
      contentContainerStyle={shared.content}
      refreshControl={<RefreshControl refreshing={loading} onRefresh={load} />}
    >
      <CurrentEmployment onSwitch={load} />
      <Notice text={msg} />
      {pending.length ? (
        <Text style={styles.section}>Para assinar ({pending.length})</Text>
      ) : items.length ? (
        <Notice type={NoticeType.Info} text="Tudo assinado. 👍" />
      ) : null}
      {pending.map((item) => (
        <DocRow key={item.id} item={item} onPress={() => openDoc(item.id)} />
      ))}
      {done.length ? <Text style={styles.section}>Assinados</Text> : null}
      {done.map((item) => (
        <DocRow key={item.id} item={item} onPress={() => openDoc(item.id)} />
      ))}
      {!items.length && !loading && !msg ? (
        <Text style={shared.empty}>Nenhum documento para você.</Text>
      ) : null}

      <PdfModal
        title={doc?.title ?? ''}
        load={openPdf}
        onClose={closeDoc}
        extra={() => signButtonLabel}
      />

      <Modal
        visible={!!doc && doc.format === DocumentFormat.Html && !step}
        animationType="slide"
        onRequestClose={closeDoc}
      >
        <SafeAreaView style={{ flex: 1, backgroundColor: colors.background, padding: 12, gap: 10 }}>
          <View style={{ flexDirection: 'row', alignItems: 'center', gap: 10 }}>
            <Text style={[shared.title, { flex: 1, fontSize: 18 }]} numberOfLines={2}>
              {doc?.title}
            </Text>
            <Button title="Fechar" type={ButtonType.Outline} onPress={closeDoc} />
          </View>
          <View style={{ flex: 1, borderRadius: 12, overflow: 'hidden', backgroundColor: '#fff' }}>
            {doc?.html ? (
              <WebView
                source={{ html: doc.html }}
                originWhitelist={['about:*']}
                javaScriptEnabled={false}
              />
            ) : null}
          </View>
          <Button
            title="Salvar / compartilhar"
            type={ButtonType.Outline}
            onPress={() =>
              doc?.html &&
              saveFile(doc.html, doc.title + '.html', { base64: false, mime: 'text/html' }).catch(
                (e: Error) => setMsg(e.message),
              )
            }
          />
          {signButtonLabel}
        </SafeAreaView>
      </Modal>

      <SignaturePad
        open={step === SignStep.Signature}
        title="Sua assinatura"
        button="Continuar: foto"
        onClose={(signature) => {
          setPng(signature);
          setStep(signature ? SignStep.Closing : null);
          if (signature) after(() => setStep(SignStep.Photo));
          else setDoc(null);
        }}
      />
      <PhotoModal
        open={step === SignStep.Photo}
        title="Foto para assinar"
        hint="Olhe para a câmera e toque no botão para assinar"
        onClose={(capture) => {
          setStep(null);
          if (capture) send(capture);
          else {
            setPng(null);
            setDoc(null);
          }
        }}
      />
    </ScrollView>
  );
}

function DocRow({ item, onPress }: { item: DocumentItem; onPress: () => void }) {
  const ok = item.status === DocumentStatus.Signed;
  return (
    <Pressable onPress={onPress} accessibilityRole="button">
      {/* .doc-it: icon, title, dates and the pending/signed tag */}
      <Card style={styles.item}>
        <View style={styles.ic}>
          <Icon name={ok ? 'check' : 'doc'} color="#12a58a" />
        </View>
        <View style={{ flex: 1, minWidth: 0, gap: 2 }}>
          <Text style={styles.itemTitle}>{item.title}</Text>
          <Text style={styles.sub}>
            {item.start ? `Período ${toBrDate(item.start)} a ${toBrDate(item.end)} · ` : ''}
            {ok
              ? 'assinado em ' + toBrDate(item.signedAt)
              : 'publicado em ' + toBrDate(item.publishedAt)}
          </Text>
          {item.description ? <Text style={styles.sub}>{item.description}</Text> : null}
        </View>
        <Badge text={ok ? 'Assinado' : 'Assinar'} badgeColor={ok ? colors.green : colors.yellow} />
      </Card>
    </Pressable>
  );
}

export default function DocumentsScreen() {
  return (
    <Gate mode={GateMode.Documents}>
      <Documents />
    </Gate>
  );
}

const styles = StyleSheet.create({
  section: shared.section,
  item: { flexDirection: 'row', alignItems: 'center', gap: 12, padding: 12 },
  ic: {
    width: 42,
    height: 42,
    borderRadius: 12,
    backgroundColor: colors.primarySoft,
    alignItems: 'center',
    justifyContent: 'center',
  },
  itemTitle: { fontSize: 14, fontWeight: '700', color: colors.text },
  sub: { fontSize: 12, color: colors.muted },
});
