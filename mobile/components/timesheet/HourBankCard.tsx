/* HOUR BANK: previous | credits | debits | current. */
import { toBrDate } from '@/utils/dates';
import { StyleSheet, Text, View } from 'react-native';
import { Card } from '@/components/base';
import { GRADIENTS, Gradient } from '@/components/Gradient';
import { balanceColor, hoursMinutes, type HourBank, type Period } from '@/utils/timesheet';
import { styles } from './styles';

export function HourBankCard({
  hourBank,
  period,
  history,
}: {
  hourBank: HourBank;
  period: Period;
  history: boolean;
}) {
  return (
    <Card style={styles.hb}>
      <Gradient
        degrees={135}
        colors={GRADIENTS.hourBankCard}
        style={[StyleSheet.absoluteFill, { borderRadius: 18 }]}
      />
      <View style={styles.hbT}>
        <Text style={styles.hbTitle}>BANCO DE HORAS</Text>
        <Text style={styles.hbPeriod}>
          {toBrDate(period.start)} a {toBrDate(period.end)}
        </Text>
      </View>
      <View style={styles.hbG}>
        <HourBankItem
          label="Saldo anterior"
          v={hoursMinutes(hourBank.previous)}
          c={balanceColor(hourBank.previous)}
          sub="transferido"
        />
        <HourBankItem
          label="Créditos"
          v={hoursMinutes(Math.abs(hourBank.credit))}
          c="#34d399"
          sub="no período"
        />
        <HourBankItem
          label="Débitos"
          v={hoursMinutes(-Math.abs(hourBank.debit))}
          c="#f87171"
          sub="no período"
        />
        <HourBankItem
          label="Saldo atual"
          v={hoursMinutes(hourBank.balance)}
          c={hourBank.balance < 0 ? '#fca5a5' : hourBank.balance > 0 ? '#5eead4' : '#eef2f8'}
          sub={history ? 'no fechamento' : 'até hoje'}
          current={hourBank.balance < 0 ? 'neg' : 'pos'}
        />
      </View>
      <Text style={styles.hbCalc}>
        {hoursMinutes(hourBank.previous)} › {hoursMinutes(Math.abs(hourBank.credit))}{' '}
        {hoursMinutes(-Math.abs(hourBank.debit))} ={' '}
        <Text style={{ color: '#eef2f8', fontWeight: '700' }}>
          {hoursMinutes(hourBank.balance)}
        </Text>
      </Text>
    </Card>
  );
}

function HourBankItem({
  label,
  v,
  c,
  sub,
  current,
}: {
  label: string;
  v: string;
  c: string;
  sub: string;
  current?: 'pos' | 'neg';
}) {
  return (
    <View
      style={[
        styles.hbBox,
        current === 'pos' && styles.hbCurrent,
        current === 'neg' && styles.hbCurrentNeg,
      ]}
    >
      <Text style={styles.hbL} numberOfLines={1}>
        {label.toUpperCase()}
      </Text>
      <Text style={[styles.hbV, { color: c }]} numberOfLines={1}>
        {v}
      </Text>
      <Text style={styles.hbS}>{sub}</Text>
    </View>
  );
}
