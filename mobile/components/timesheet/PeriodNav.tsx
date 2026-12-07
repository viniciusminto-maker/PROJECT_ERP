/* .month-nav: previous period | list of periods | most recent. */
import { toBrDate } from '@/utils/dates';
import { Pressable, Text } from 'react-native';
import { Card } from '@/components/base';
import { Icon } from '@/components/Icon';
import { type TimesheetData } from '@/utils/timesheet';
import { styles } from './styles';

export function PeriodNav({
  data,
  idx,
  count,
  onIdx,
  onList,
}: {
  data: TimesheetData | null;
  idx: number;
  count: number;
  onIdx: (i: number) => void;
  onList: () => void;
}) {
  return (
    <Card style={styles.nav}>
      <Pressable
        disabled={!data || idx >= count - 1}
        onPress={() => onIdx(Math.min(count - 1, idx + 1))}
        style={[styles.navButton, (!data || idx >= count - 1) && { opacity: 0.35 }]}
        accessibilityLabel="Período apurado anterior"
      >
        <Icon name="back" color="#0f766e" />
      </Pressable>
      <Pressable
        onPress={onList}
        style={styles.periodList}
        accessibilityRole="button"
        accessibilityLabel="Ver todos os períodos apurados"
      >
        <Text style={styles.period}>
          {data ? `${toBrDate(data.period.start)} a ${toBrDate(data.period.end)} ` : 'Período '}
        </Text>
        <Icon name="cal" size={16} color="#eef2f8" />
      </Pressable>
      <Pressable
        disabled={idx <= 0}
        onPress={() => onIdx(Math.max(0, idx - 1))}
        style={[styles.navButton, idx <= 0 && { opacity: 0.35 }]}
        accessibilityLabel="Período mais recente"
      >
        <Icon name="next" color="#0f766e" />
      </Pressable>
    </Card>
  );
}
