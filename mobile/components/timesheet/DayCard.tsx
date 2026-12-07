/* One day of the timesheet (tap = the calculation; "Pedir ao RH" on days up to today). */
import { Pressable, Text, View } from 'react-native';
import { router } from 'expo-router';
import { Button, ButtonType } from '@/components/base';
import { Icon } from '@/components/Icon';
import { DayEventOrigin, RequestType, TimesheetPunchType } from '@/api/timesheet';
import {
  NO_WORK_STATUSES,
  STATUS,
  isExcusedDay,
  punchOrigin,
  type Tag,
  type TimesheetDay,
} from '@/utils/timesheet';
import { DetailLine } from './InfoRow';
import { styles } from './styles';

const SUNDAY = 0;
const SATURDAY = 6;
const EXCUSED_TAG: Tag = ['Abonado', 'rgba(16,185,129,0.16)', '#6ee7b7'];

export function DayCard({
  day,
  columns,
  canRequest,
  open,
  onPress,
}: {
  day: TimesheetDay;
  columns: string[];
  canRequest: boolean;
  open: boolean;
  onPress: () => void;
}) {
  const tag = isExcusedDay(day) ? EXCUSED_TAG : STATUS[day.status ?? ''];
  const punches = day.punches.filter((punch) => punch.type !== TimesheetPunchType.Disregarded);
  const noPunch = !punches.length && !NO_WORK_STATUSES.includes(day.status ?? '');
  const request = (type: RequestType) =>
    router.push({ pathname: '/requests', params: { type, day: day.date } });
  return (
    <Pressable
      onPress={onPress}
      style={[
        styles.day,
        (day.weekdayIndex === SUNDAY || day.weekdayIndex === SATURDAY) && {
          backgroundColor: '#141c2c',
        },
        !!day.excuse && styles.dayExcused,
        open && styles.dayOpen,
      ]}
      accessibilityRole="button"
    >
      <View style={styles.dayLine}>
        <View style={{ width: 40, alignItems: 'center' }}>
          <Text style={styles.dayNumber}>{day.date.split('-')[2]}</Text>
          <Text style={styles.dayWeekday}>{String(day.weekday ?? '').slice(0, 3)}</Text>
        </View>
        <View style={{ flex: 1, minWidth: 0 }}>
          <View style={styles.punches}>
            {punches.length ? (
              punches.map((punch, i) => (
                <Text
                  key={i}
                  style={[
                    styles.punch,
                    punch.type === TimesheetPunchType.Included && styles.punchIn,
                    punch.type === TimesheetPunchType.Missing && styles.punchOut,
                  ]}
                >
                  {punch.type === TimesheetPunchType.Missing ? 'F.M.' : punch.time}
                  {punch.dayShift ? (punch.dayShift > 0 ? '⁺¹' : '⁻¹') : ''}
                </Text>
              ))
            ) : noPunch ? (
              day.excuse ? (
                <Text style={[styles.punch, styles.punchExcused]}>ABONADO</Text>
              ) : (
                <Text style={[styles.punch, styles.punchEmpty]}>sem marcação</Text>
              )
            ) : (
              <Text style={[styles.punch, styles.punchEmpty]}>—</Text>
            )}
          </View>
          <Text style={styles.workday}>{day.workday}</Text>
          {(day.events ?? []).length ? (
            <View style={styles.events}>
              {(day.events ?? []).map((event, i) => (
                <Text key={i} style={styles.event}>
                  {event.description} <Text style={{ fontWeight: '700' }}>{event.total}</Text>
                </Text>
              ))}
            </View>
          ) : null}
        </View>
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 4 }}>
          {tag ? (
            <Text style={[styles.st, { backgroundColor: tag[1], color: tag[2] }]}>
              {tag[0].toUpperCase()}
            </Text>
          ) : (
            <Text
              style={[styles.st, { backgroundColor: 'rgba(31,195,164,0.12)', color: '#5eead4' }]}
            >
              OK
            </Text>
          )}
          <Icon
            name="next"
            size={18}
            color={open ? '#12a58a' : '#6f7d95'}
            style={open ? { transform: [{ rotate: '90deg' }] } : undefined}
          />
        </View>
      </View>
      {day.excuse ? (
        <View style={styles.excused}>
          <Icon name="check" size={16} color="#6ee7b7" />
          <Text
            style={{ color: '#6ee7b7', fontWeight: '700', letterSpacing: 0.75, fontSize: 12.5 }}
          >
            ABONADO
          </Text>
          <Text style={{ color: '#a7f3d0', fontSize: 12.5, flex: 1 }}>
            {day.excuse.total}
            {day.excuse.reason ? ' · ' + day.excuse.reason : ''}
          </Text>
        </View>
      ) : null}
      {open ? (
        <View style={styles.detail}>
          {columns.some((_, i) => day.columnValues?.[i]) ? (
            <>
              <Text style={styles.h5}>COLUNAS DO ESPELHO</Text>
              {columns.map((column, i) =>
                day.columnValues?.[i] ? (
                  <DetailLine key={i} a={column} b={day.columnValues[i] ?? ''} />
                ) : null,
              )}
            </>
          ) : null}
          <Text style={styles.h5}>EVENTOS CALCULADOS</Text>
          {(day.events ?? []).length ? (
            (day.events ?? []).map((event, i) => (
              <DetailLine
                key={i}
                a={`${event.code ?? ''} – ${event.description}${event.origin === DayEventOrigin.Excuse ? ' (abono)' : event.origin === DayEventOrigin.Entry ? ' (lançamento)' : ''}`}
                b={event.total}
              />
            ))
          ) : (
            <DetailLine a="Nenhum evento calculado" empty />
          )}
          {day.excuse ? (
            <>
              <Text style={styles.h5}>ABONO</Text>
              <DetailLine
                a={'ABONADO' + (day.excuse.reason ? ' · ' + day.excuse.reason : '')}
                b={day.excuse.total}
              />
            </>
          ) : null}
          <Text style={styles.h5}>BATIDAS</Text>
          {day.punches.length ? (
            day.punches.map((punch, i) => (
              <DetailLine
                key={i}
                a={`${punch.type === TimesheetPunchType.Missing ? 'F.M.' : (punch.time ?? '')}${punch.dayShift ? (punch.dayShift > 0 ? ' (dia seguinte)' : ' (dia anterior)') : ''}`}
                b={punchOrigin(punch.type, punch.clockName)}
              />
            ))
          ) : (
            <DetailLine a="Sem batidas" empty />
          )}
          <Text style={styles.h5}>DIA</Text>
          <DetailLine a="Jornada" b={day.workday ?? ''} />
          <DetailLine a="Horário" b={String(day.schedule ?? '—')} />
          <DetailLine a="Atividade" b={String(day.activityName || day.activity || '—')} />
          <DetailLine a="Parâmetro" b={String(day.parameter ?? '—')} />
          {canRequest ? (
            <>
              <Text style={styles.h5}>PEDIR AO RH</Text>
              <View style={styles.request}>
                <Button
                  title="Incluir marcação"
                  icon="clock"
                  type={ButtonType.Outline}
                  height={40}
                  onPress={() => request(RequestType.Punch)}
                  style={styles.requestButton}
                />
                <Button
                  title="Abonar o dia"
                  icon="check"
                  type={ButtonType.Outline}
                  height={40}
                  onPress={() => request(RequestType.Excuse)}
                  style={styles.requestButton}
                />
                <Button
                  title="Atestado (foto)"
                  icon="doc"
                  type={ButtonType.Outline}
                  height={40}
                  onPress={() => request(RequestType.MedicalCertificate)}
                  style={styles.requestButton}
                />
              </View>
            </>
          ) : null}
        </View>
      ) : null}
    </Pressable>
  );
}
