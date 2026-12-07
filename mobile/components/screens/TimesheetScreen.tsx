/*
 * MY TIMESHEET (#scr-espelho of app 2.x) = the SAME calculation as the web timesheet maintenance (read only): current
 * period or the closed ones from the history (arrows and list), my requests to HR, hour bank (previous | credits |
 * debits | current), period totals, vacations/leaves, day by day (tap a day = the calculation; "Pedir ao RH" on days up
 * to today) and the PDF. Without internet it shows the last stored copy of the period.
 */
import { RefreshControl, ScrollView, Text, View } from 'react-native';
import { PeriodSource } from '@/api/timesheet';
import { brDateTime, localDay } from '@/utils/dates';
import { Button, shared, ButtonType } from '@/components/base';
import { PdfModal } from '@/components/PdfModal';
import { Gate, GateMode, CurrentEmployment } from '@/components/Gate';
import { toast } from '@/components/Toast';
import { useTimesheet } from '@/hooks/useTimesheet';
import { totalCards, toggled } from '@/utils/timesheet';
import { DayCard } from '@/components/timesheet/DayCard';
import { HourBankCard } from '@/components/timesheet/HourBankCard';
import { PeriodNav } from '@/components/timesheet/PeriodNav';
import { Situations, TotalsGrid } from '@/components/timesheet/PeriodTotals';
import { RequestTicket } from '@/components/timesheet/RequestTicket';
import { styles } from '@/components/timesheet/styles';

function Timesheet() {
  const {
    employee,
    idx,
    setIdx,
    data,
    cachedAt,
    msg,
    loading,
    expanded,
    setExpanded,
    requests,
    pdf,
    load,
    cancelRequest,
    periodList,
    openPdf,
  } = useTimesheet();

  if (!employee) return <Text style={shared.empty}>Identifique-se primeiro.</Text>;
  const periods = data?.periods ?? [];
  const days = data?.days ?? [];
  const history = data?.periodSource === PeriodSource.History;
  const cards = totalCards(data, days);
  const today = localDay();

  return (
    <ScrollView
      style={shared.screen}
      contentContainerStyle={styles.body}
      refreshControl={<RefreshControl refreshing={loading} onRefresh={load} />}
    >
      <CurrentEmployment onSwitch={load} />
      {cachedAt ? (
        <Text style={styles.info}>
          Sem conexão: mostrando a última cópia
          {cachedAt !== true ? ` (${brDateTime(cachedAt)})` : ''}.
        </Text>
      ) : null}
      {msg ? <Text style={styles.error}>{msg}</Text> : null}
      <PeriodNav data={data} idx={idx} count={periods.length} onIdx={setIdx} onList={periodList} />
      {data ? (
        <Text style={styles.origin}>
          {history
            ? `Período apurado — ${idx} de ${periods.length - 1} do histórico de fechamento`
            : 'Período atual (aberto, em apuração)'}
        </Text>
      ) : null}
      {!data && !loading ? (
        <Text style={styles.empty}>
          {'Offline e sem cópia deste período.\nConecte para carregar.'}
        </Text>
      ) : null}
      {!data && loading ? <Text style={styles.empty}>Carregando…</Text> : null}

      {requests.length ? (
        <>
          <Text style={styles.secH}>MEUS PEDIDOS AO RH</Text>
          {requests.map((request) => (
            <RequestTicket key={request.id} request={request} onCancel={cancelRequest} />
          ))}
        </>
      ) : null}

      {data?.hourBank ? (
        <HourBankCard hourBank={data.hourBank} period={data.period} history={history} />
      ) : null}

      {data ? (
        <>
          <TotalsGrid cards={cards} />
          {(data.situations ?? []).length ? <Situations items={data.situations ?? []} /> : null}
          <View style={styles.secHLine}>
            <Text style={styles.secH}>DIA A DIA</Text>
            <Text style={styles.secHint}>toque no dia para ver o cálculo</Text>
          </View>
          {days.map((day) => (
            <DayCard
              key={day.date}
              day={day}
              columns={data.columns ?? []}
              canRequest={day.date <= today && !history}
              open={expanded.has(day.date)}
              onPress={() => setExpanded((open) => toggled(open, day.date))}
            />
          ))}
          {!days.length ? <Text style={styles.empty}>Nenhum dia no período.</Text> : null}
          <Button
            title="Ver / baixar em PDF"
            icon="doc"
            type={ButtonType.Secondary}
            onPress={() =>
              cachedAt ? toast('Sem conexão: o PDF precisa de internet', 'warn') : openPdf()
            }
            style={{ marginTop: 10, marginBottom: 18 }}
          />
        </>
      ) : null}
      <PdfModal title="Espelho de ponto (PDF)" load={pdf.loader} onClose={pdf.close} />
    </ScrollView>
  );
}

export default function TimesheetScreen() {
  return (
    <Gate mode={GateMode.Timesheet}>
      <Timesheet />
    </Gate>
  );
}
