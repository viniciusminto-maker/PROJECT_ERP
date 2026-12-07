/*
 * Requests to HR: include a forgotten punch or excuse the day (HR approves or refuses in the panel, in
 * Rotinas › Solicitações do app). Needs internet and the employee credential.
 * Medical certificate: photo with the back camera + how many days it covers.
 */
import { useEffect, useState } from 'react';
import {
  Image,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import * as ImagePicker from 'expo-image-picker';
import { useLocalSearchParams } from 'expo-router';
import { RequestStatus, RequestType } from '@/api/timesheet';
import { addDays, localDay, localDayFromNow, toBrDate } from '@/utils/dates';
import { REQUEST_LABEL, requestStatusTag } from '@/utils/timesheet';
import { useHrRequests, type ExcusableEvent } from '@/hooks/useHrRequests';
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

const REQUEST_TYPES = [RequestType.Punch, RequestType.Excuse, RequestType.MedicalCertificate];
const TIME = /^([01]\d|2[0-3]):[0-5]\d$/;
const ISO_DAY = /^\d{4}-\d{2}-\d{2}$/;
/** days offered in the day chips (today and the previous ones) */
const DAYS_TO_CHOOSE = 10;
/** a medical certificate covers at most this many days */
const MAX_CERTIFICATE_DAYS = 30;
const MIN_REASON_LENGTH = 3;
const PHOTO_QUALITY = 0.6;

export default function RequestsScreen() {
  const {
    employee,
    hasSession,
    list,
    loading,
    msg,
    setMsg,
    ok,
    setOk,
    load,
    excusableEvents,
    send: sendRequest,
    cancel,
  } = useHrRequests();
  // opened from a timesheet day ("Pedir ao RH"): comes with the type and the day
  const params = useLocalSearchParams<{ type?: string; day?: string }>();
  const [type, setType] = useState<RequestType>(
    params.type === RequestType.Excuse || params.type === RequestType.MedicalCertificate
      ? params.type
      : RequestType.Punch,
  );
  const [certificateDays, setCertificateDays] = useState(1);
  const [photo, setPhoto] = useState<string | null>(null);
  const [day, setDay] = useState(params.day && ISO_DAY.test(params.day) ? params.day : localDay());
  const [time, setTime] = useState('');
  const [reason, setReason] = useState('');
  const [events, setEvents] = useState<ExcusableEvent[]>([]);
  const [event, setEvent] = useState<number | null>(null);
  const [sending, setSending] = useState(false);

  const [days] = useState(() => {
    const recent = Array.from({ length: DAYS_TO_CHOOSE }, (_, i) => localDayFromNow(-i));
    return params.day && !recent.includes(params.day) ? [params.day, ...recent] : recent;
  });

  // changing the type or the day clears the chosen event (the events belong to the day)
  const switchType = (next: RequestType) => {
    setType(next);
    setEvent(null);
    setEvents([]);
  };
  const changeDay = (next: string) => {
    setDay(next);
    setEvent(null);
    setEvents([]);
  };

  // excuse: the employee picks which calculated event of the day to excuse
  useEffect(() => {
    if (type === RequestType.Punch) return;
    excusableEvents(day)
      .then((found) => {
        setEvents(found);
        if (found.length === 1 && found[0]) setEvent(found[0].id);
      })
      .catch(() => {});
  }, [type, day, excusableEvents]);

  async function send() {
    setMsg('');
    setOk('');
    if (!hasSession) return;
    if (reason.trim().length < MIN_REASON_LENGTH) return setMsg('Escreva o motivo.');
    if (type === RequestType.Punch && !TIME.test(time))
      return setMsg('Informe a hora que faltou (ex.: 12:30).');
    if (type === RequestType.Excuse && !event)
      return setMsg('Escolha o evento que você quer abonar.');
    if (type === RequestType.MedicalCertificate && events.length && !event)
      return setMsg('Escolha o evento que o atestado abona.');
    if (type === RequestType.MedicalCertificate && !photo)
      return setMsg('Tire a foto do atestado.');
    setSending(true);
    try {
      const sent = await sendRequest({
        type,
        day,
        reason: reason.trim(),
        time,
        eventId: event,
        until: addDays(day, certificateDays - 1),
        photo,
      });
      if (sent) {
        setReason('');
        setTime('');
        setPhoto(null);
      }
    } finally {
      setSending(false);
    }
  }

  async function takePhoto() {
    const permission = await ImagePicker.requestCameraPermissionsAsync();
    if (!permission.granted)
      return setMsg('Sem permissão da câmera: libere nas configurações do aparelho.');
    const picked = await ImagePicker.launchCameraAsync({
      mediaTypes: ['images'],
      quality: PHOTO_QUALITY,
      base64: true,
      cameraType: ImagePicker.CameraType.back,
    });
    const asset = picked.canceled ? null : picked.assets[0];
    if (asset?.base64) setPhoto('data:image/jpeg;base64,' + asset.base64);
  }

  if (!employee)
    return <Text style={shared.empty}>Faça o reconhecimento facial para fazer pedidos.</Text>;

  return (
    <ScrollView
      style={shared.screen}
      contentContainerStyle={shared.content}
      refreshControl={<RefreshControl refreshing={loading} onRefresh={load} />}
      keyboardShouldPersistTaps="handled"
    >
      <Card style={{ gap: 10 }}>
        <Text style={styles.section}>Novo pedido</Text>
        <View style={styles.chips}>
          {REQUEST_TYPES.map((option) => (
            <Pressable
              key={option}
              onPress={() => switchType(option)}
              style={[styles.chip, type === option && styles.chipOn]}
            >
              <Text style={[styles.chipText, type === option && shared.chipTextOn]}>
                {REQUEST_LABEL[option]}
              </Text>
            </Pressable>
          ))}
        </View>
        <Text style={shared.label}>Dia</Text>
        <ScrollView
          horizontal
          showsHorizontalScrollIndicator={false}
          contentContainerStyle={styles.chips}
        >
          {days.map((option) => (
            <Pressable
              key={option}
              onPress={() => changeDay(option)}
              style={[styles.chip, day === option && styles.chipOn]}
            >
              <Text style={[styles.chipText, day === option && shared.chipTextOn]}>
                {option === days[0] ? 'Hoje' : toBrDate(option).slice(0, 5)}
              </Text>
            </Pressable>
          ))}
        </ScrollView>
        {type === RequestType.Punch ? (
          <>
            <Text style={shared.label}>Hora que faltou</Text>
            <TextInput
              style={shared.field}
              value={time}
              onChangeText={(v) => setTime(v.replace(/[^\d:]/g, '').slice(0, 5))}
              placeholder="12:30"
              keyboardType="numbers-and-punctuation"
            />
          </>
        ) : (
          <>
            {type === RequestType.MedicalCertificate ? (
              <>
                <Text style={shared.label}>Dias de atestado</Text>
                <View style={{ flexDirection: 'row', alignItems: 'center', gap: 12 }}>
                  <Button
                    title="−"
                    type={ButtonType.Outline}
                    onPress={() => setCertificateDays(Math.max(1, certificateDays - 1))}
                    style={{ width: 54 }}
                  />
                  <Text style={{ fontSize: 16, fontWeight: '700', color: colors.text }}>
                    {certificateDays} dia(s) · até {toBrDate(addDays(day, certificateDays - 1))}
                  </Text>
                  <Button
                    title="+"
                    type={ButtonType.Outline}
                    onPress={() =>
                      setCertificateDays(Math.min(MAX_CERTIFICATE_DAYS, certificateDays + 1))
                    }
                    style={{ width: 54 }}
                  />
                </View>
                {photo ? (
                  <Image source={{ uri: photo }} style={styles.photo} resizeMode="contain" />
                ) : null}
                <Button
                  title={photo ? 'Tirar outra foto' : 'Tirar a foto do atestado'}
                  type={ButtonType.Outline}
                  onPress={takePhoto}
                />
              </>
            ) : null}
            <Text style={shared.label}>Evento a abonar</Text>
            {events.length ? (
              events.map((item) => (
                <Pressable
                  key={item.id}
                  onPress={() => setEvent(item.id)}
                  style={[styles.event, event === item.id && styles.eventOn]}
                >
                  <Text style={styles.eventText}>{item.description}</Text>
                  <Text style={styles.eventText}>{item.total}</Text>
                </Pressable>
              ))
            ) : (
              <Text style={shared.sub}>Nenhum evento para abonar neste dia.</Text>
            )}
          </>
        )}
        <Text style={shared.label}>Motivo</Text>
        <TextInput
          style={[shared.field, { minHeight: 70, textAlignVertical: 'top' }]}
          value={reason}
          onChangeText={setReason}
          multiline
          maxLength={500}
          placeholder={
            type === RequestType.Punch
              ? 'ex.: esqueci de bater na volta do almoço'
              : type === RequestType.MedicalCertificate
                ? 'ex.: consulta médica, atestado de 1 dia'
                : 'ex.: fui ao banco a pedido do gerente'
          }
        />
        <Notice text={msg} />
        <Notice text={ok} type={NoticeType.Ok} />
        <Button title="Enviar ao RH" onPress={send} busy={sending} />
      </Card>

      <Text style={styles.section}>Meus pedidos</Text>
      {list.map((request) => (
        <Card key={request.id} style={{ gap: 6 }}>
          <View style={{ flexDirection: 'row', justifyContent: 'space-between', gap: 8 }}>
            <Text style={styles.requestTitle}>
              {REQUEST_LABEL[request.type] ?? request.type} — {toBrDate(request.day)}
            </Text>
            <Badge
              text={requestStatusTag(request.status)[0]}
              badgeColor={requestStatusTag(request.status)[2]}
            />
          </View>
          {request.reason ? <Text style={shared.sub}>{request.reason}</Text> : null}
          {request.answer ? (
            <Text style={[shared.sub, { color: colors.text }]}>RH: {request.answer}</Text>
          ) : null}
          {request.status === RequestStatus.Pending ? (
            <Button
              title="Cancelar pedido"
              type={ButtonType.Outline}
              onPress={() => cancel(request.id)}
            />
          ) : null}
        </Card>
      ))}
      {!list.length && !loading ? (
        <Text style={shared.empty}>Nenhum pedido nos últimos dias.</Text>
      ) : null}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  section: shared.section,
  chips: shared.chips,
  chip: shared.chip,
  chipOn: shared.chipOn,
  chipText: shared.chipText,
  // .sl-ev: bordered row; the chosen one turns teal
  event: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: 10,
    paddingVertical: 10,
    paddingHorizontal: 12,
  },
  eventOn: { borderColor: colors.primary, backgroundColor: colors.primarySoft },
  eventText: { fontSize: 14, color: colors.text },
  photo: { width: '100%', height: 220, borderRadius: 12, backgroundColor: colors.dark },
  requestTitle: { fontSize: 14.5, fontWeight: '700', color: colors.title, flex: 1 },
});
