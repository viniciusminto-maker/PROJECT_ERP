/* Report tab (needs internet): movements of the last 30 days by type */
import { useEffect, useState } from 'react';
import { Pressable, StyleSheet, Text } from 'react-native';
import { fetchMovementsReport } from '@/api/warehouse';
import {
  MovementStatus,
  MovementType,
  type MovementSummary,
  type WarehouseContext,
} from '@/types/warehouse';
import { Notice, Card, colors, shared } from '@/components/base';
import { ChipGroup } from '@/components/ChipGroup';
import { isoDayFromNow } from '@/utils/dates';
import { movementStatusLabel, needsNetwork } from '@/utils/warehouse';

/** the movements report covers the last 30 days */
const REPORT_DAYS = 30;

const TYPE_OPTIONS = [
  { value: MovementType.Delivery, label: 'Entregas' },
  { value: MovementType.Return, label: 'Devoluções' },
  { value: MovementType.Disposal, label: 'Descartes' },
];

export function MovementsReport({
  context,
  onTerm,
}: {
  context: WarehouseContext;
  onTerm: (id: number) => void;
}) {
  const [type, setType] = useState<MovementType>(MovementType.Delivery);
  const [list, setList] = useState<MovementSummary[]>([]);
  const [message, setMessage] = useState('');
  useEffect(() => {
    const until = isoDayFromNow(0);
    const from = isoDayFromNow(-REPORT_DAYS);
    fetchMovementsReport(context, from, until, type)
      .then((movements) => {
        setList(movements);
        setMessage('');
      })
      .catch((error) => setMessage(needsNetwork(error)));
  }, [context, type]);
  const completed = list.filter((movement) => movement.status === MovementStatus.Completed);
  return (
    <>
      <ChipGroup options={TYPE_OPTIONS} value={type} onChange={setType} />
      <Notice text={message} />
      <Text style={shared.sub}>
        Últimos 30 dias · {completed.length} concluído(s) ·{' '}
        {completed.filter((movement) => movement.faceChecked === false).length} sem rosto conferido
      </Text>
      {list.map((movement) => (
        <Pressable
          key={String(movement.id)}
          onPress={() =>
            movement.status === MovementStatus.Completed && onTerm(Number(movement.id))
          }
        >
          <Card style={styles.card}>
            <Text style={styles.title}>
              {movement.name} <Text style={shared.sub}>{movement.code}</Text>
            </Text>
            <Text style={shared.sub}>{movement.items}</Text>
            <Text style={shared.sub}>
              {movementStatusLabel(movement.status)}
              {movement.similarity != null
                ? ` · rosto ${Math.round(Number(movement.similarity))}%`
                : ''}
              {movement.status === MovementStatus.Completed ? ' · toque para ver o termo' : ''}
            </Text>
          </Card>
        </Pressable>
      ))}
    </>
  );
}

const styles = StyleSheet.create({
  card: { gap: 4 },
  title: { fontWeight: '700', color: colors.text },
});
