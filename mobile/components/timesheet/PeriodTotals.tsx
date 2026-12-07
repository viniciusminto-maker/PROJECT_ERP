/* PERIOD TOTALS and VACATIONS, LEAVES AND MEDICAL CERTIFICATES. */
import { toBrDate } from '@/utils/dates';
import { Text, View } from 'react-native';
import { Card } from '@/components/base';
import { TotalTone, type Situation, type TotalCard } from '@/utils/timesheet';
import { styles } from './styles';

const NO_TOTALS: TotalCard[] = [{ label: 'Eventos', value: '—' }];

export function TotalsGrid({ cards }: { cards: TotalCard[] }) {
  return (
    <>
      <Text style={styles.secH}>TOTAIS DO PERÍODO</Text>
      <View style={styles.totGrid}>
        {(cards.length ? cards : NO_TOTALS).map((card, i) => (
          <View
            key={i}
            style={[
              styles.tot,
              card.tone === TotalTone.Positive && styles.totPos,
              card.tone === TotalTone.Negative && styles.totNeg,
              card.tone === TotalTone.Blue && styles.totBlue,
            ]}
          >
            <Text style={styles.totL} numberOfLines={1}>
              {card.label.toUpperCase()}
            </Text>
            <Text
              style={[
                styles.totV,
                card.tone === TotalTone.Positive && { color: '#34d399' },
                card.tone === TotalTone.Negative && { color: '#f87171' },
                card.tone === TotalTone.Blue && { color: '#5eead4' },
              ]}
            >
              {card.value}
            </Text>
          </View>
        ))}
      </View>
    </>
  );
}

export function Situations({ items }: { items: Situation[] }) {
  return (
    <>
      <Text style={[styles.secH, { marginTop: 4 }]}>FÉRIAS, AFASTAMENTOS E ATESTADOS</Text>
      {items.map((situation, i) => (
        <Card key={i} style={styles.situation}>
          <Text style={{ color: '#eef2f8', fontWeight: '700' }}>{situation.type}</Text>
          <Text style={{ color: '#9aa7bd', fontSize: 12.5 }}>
            {situation.start ? toBrDate(situation.start) + ' a ' : 'em '}
            {toBrDate(situation.end)}
          </Text>
          {situation.reason || situation.note ? (
            <Text style={{ width: '100%', color: '#9aa7bd', fontSize: 11.5 }}>
              {situation.reason || situation.note}
            </Text>
          ) : null}
        </Card>
      ))}
    </>
  );
}
