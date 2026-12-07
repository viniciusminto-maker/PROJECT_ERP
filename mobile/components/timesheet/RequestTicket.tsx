/* Card of one request to HR (MEUS PEDIDOS AO RH). */
import { toBrDate } from '@/utils/dates';
import { Text, View } from 'react-native';
import { Button, Card, ButtonType } from '@/components/base';
import { RequestStatus } from '@/api/timesheet';
import { REQUEST_LABEL, requestStatusTag, requestStripe, type HrRequest } from '@/utils/timesheet';
import { InfoRow } from './InfoRow';
import { styles } from './styles';

export function RequestTicket({
  request,
  onCancel,
}: {
  request: HrRequest;
  onCancel: (id: number) => void;
}) {
  const [statusLabel, background, color] = requestStatusTag(request.status);
  const stripe = requestStripe(request.status);
  const severalDays = !!request.until && request.until !== request.day;
  return (
    <Card style={styles.ticket}>
      <View style={[styles.ticketStripe, { backgroundColor: stripe }]} />
      <View style={styles.ticketTop}>
        <Text style={styles.ticketH}>{REQUEST_LABEL[request.type] ?? request.type}</Text>
        <Text style={[styles.badge, { backgroundColor: background, color }]}>{statusLabel}</Text>
      </View>
      <InfoRow
        r={severalDays ? 'Dias' : 'Dia'}
        v={
          toBrDate(request.day) +
          (severalDays ? ' a ' + toBrDate(request.until) : '') +
          (request.times?.length ? ' · ' + request.times.join(', ') : '')
        }
      />
      {request.eventDescription ? <InfoRow r="Evento" v={request.eventDescription} /> : null}
      <InfoRow r="Motivo" v={request.reason ?? ''} />
      {request.answer ? <InfoRow r="Resposta do RH" v={request.answer} /> : null}
      {request.status === RequestStatus.Pending ? (
        <Button
          title="Cancelar pedido"
          type={ButtonType.Outline}
          onPress={() => onCancel(request.id)}
          style={{ marginTop: 8 }}
        />
      ) : null}
    </Card>
  );
}
