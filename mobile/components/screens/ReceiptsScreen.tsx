/*
 * Receipts of the punches made on THIS device (Portaria 671, art. 79): the items come from the server when the punch
 * gets its NSR; the signed PDF (ICP-Brasil) is generated on the server and needs internet.
 */
import { useCallback, useState } from 'react';
import { Platform, RefreshControl, ScrollView, StyleSheet, Text, View } from 'react-native';
import { fetchReceiptPdf } from '@/api/receipts';
import { readPunch, savePunch, punchesOf, PunchStatus, type Punch } from '@/storage/database';
import { useApp } from '@/context/AppContext';
import { Button, Card, Badge, colors, shared, ButtonType } from '@/components/base';
import { PdfModal, type Pdf } from '@/components/PdfModal';
import type { DeviceSession } from '@/api/session';
import { usePdfLoader } from '@/hooks/usePdfLoader';
import { Gate, GateMode, CurrentEmployment } from '@/components/Gate';
import { employmentLabel } from '@/utils/employment';
import { brDate, localTime } from '@/utils/dates';
import { useDeferredLoad } from '@/hooks/useDeferredLoad';

/** "HH:MM:SS" inside the receipt date-time ("YYYY-MM-DD HH:MM:SS") */
const RECEIPT_TIME_START = 11;
const RECEIPT_TIME_END = 19;

function Receipts() {
  const { employee } = useApp();
  const pk = employee?.employment.pk ?? '';
  const [list, setList] = useState<Punch[]>([]);
  const [loading, setLoading] = useState(false);
  const receiptPdf = usePdfLoader();

  const load = useCallback(async () => {
    if (!pk) return;
    setLoading(true);
    try {
      setList(await punchesOf(pk));
    } finally {
      setLoading(false);
    }
  }, [pk]);

  useDeferredLoad(load);

  const pdfOf =
    (localId: string) =>
    async (session: DeviceSession): Promise<Pdf> => {
      const punch = await readPunch(localId);
      if (!punch) throw new Error('Batida não encontrada');
      const stored = punch.receipt ?? null;
      const file = await fetchReceiptPdf(
        session,
        punch.pk,
        String(stored?.nsr ?? punch.nsr ?? ''),
        stored,
      );
      if (!stored && file.receipt) await savePunch({ ...punch, receipt: file.receipt });
      return {
        base64: file.base64,
        name: file.name,
        sub: `NSR ${file.receipt?.nsr}${file.receipt?.signed ? ' · assinado (ICP-Brasil)' : ' · sem assinatura'}`,
      };
    };

  if (!employee) return <Text style={shared.empty}>Identifique-se primeiro.</Text>;
  const multiple = employee.person.employments.length > 1;

  return (
    <ScrollView
      style={shared.screen}
      contentContainerStyle={shared.content}
      refreshControl={<RefreshControl refreshing={loading} onRefresh={load} />}
    >
      <CurrentEmployment onSwitch={load} />
      {list.map((punch) => {
        const receipt = punch.receipt ?? null;
        const status = receipt
          ? 'NSR ' + receipt.nsr
          : punch.status === PunchStatus.Ok
            ? punch.nsr != null
              ? 'NSR ' + punch.nsr
              : 'ENVIADO'
            : punch.status === PunchStatus.Error
              ? 'FALHA'
              : 'PENDENTE';
        const statusColor =
          receipt || punch.status === PunchStatus.Ok
            ? colors.green
            : punch.status === PunchStatus.Error
              ? colors.red
              : colors.yellow;
        return (
          <Card key={punch.localId} style={styles.ticket}>
            <View style={[styles.stripe, { backgroundColor: statusColor }]} />
            {receipt ? <Text style={styles.itemTitle}>{receipt.title}</Text> : null}
            <View style={styles.top}>
              <Text style={styles.time}>
                {receipt
                  ? String(receipt.punchedAt ?? '').slice(RECEIPT_TIME_START, RECEIPT_TIME_END) ||
                    localTime(punch.punchedAt)
                  : localTime(punch.punchedAt)}
              </Text>
              <Badge text={status} badgeColor={statusColor} />
            </View>
            {receipt ? (
              <>
                <InfoRow r="Data e hora" v={receipt.punchedAt} />
                <InfoRow r="Empregador" v={receipt.employer?.name} />
                <InfoRow r="CNPJ/CPF" v={receipt.employer?.document} />
                {receipt.employer?.cno ? <InfoRow r="CNO/CAEPF" v={receipt.employer.cno} /> : null}
                <InfoRow r="Local" v={receipt.location || 'Não informado'} />
                <InfoRow r="Trabalhador" v={receipt.worker?.name} />
                <InfoRow r="CPF" v={receipt.worker?.cpf} />
                <InfoRow r="Registro INPI" v={receipt.inpi || 'Não informado'} />
                <InfoRow r="Hash SHA-256" v={receipt.hash} small />
              </>
            ) : (
              <>
                <InfoRow r="Data" v={brDate(punch.punchedAt)} />
                <InfoRow r="Colaborador" v={punch.name} />
                {multiple ? (
                  <InfoRow
                    r="Vínculo"
                    v={employmentLabel(
                      employee.person.employments.find((v) => v.pk === punch.pk) ??
                        employee.employment,
                    )}
                  />
                ) : null}
                <InfoRow r="Chave local" v={punch.localId} small />
                {punch.message ? <InfoRow r="Mensagem" v={punch.message} error /> : null}
                {punch.status !== PunchStatus.Ok ? (
                  <InfoRow r="Comprovante" v="sai com o NSR, ao enviar" />
                ) : null}
              </>
            )}
            {punch.status === PunchStatus.Ok && (receipt?.nsr ?? punch.nsr) ? (
              <Button
                title={
                  receipt ? (receipt.signed ? 'PDF assinado' : 'PDF') : 'Comprovante completo (PDF)'
                }
                icon="doc"
                type={ButtonType.Outline}
                style={{ marginTop: 10 }}
                onPress={() => receiptPdf.open(pdfOf(punch.localId))}
              />
            ) : null}
          </Card>
        );
      })}
      {!list.length && !loading ? (
        <Text style={[shared.empty, { margin: 0 }]}>
          {'Nenhum comprovante deste vínculo neste aparelho.\nRegistre um ponto.'}
        </Text>
      ) : null}
      <PdfModal
        title="Comprovante de registro de ponto"
        load={receiptPdf.loader}
        onClose={() => {
          receiptPdf.close();
          load();
        }}
      />
    </ScrollView>
  );
}

function InfoRow({
  r,
  v,
  small,
  error,
}: {
  r: string;
  v?: string | number | null;
  small?: boolean;
  error?: boolean;
}) {
  return (
    <View style={styles.row}>
      <Text style={styles.r}>{r}</Text>
      <Text
        style={[
          styles.v,
          error && { color: colors.red },
          small && {
            fontSize: 10.5,
            fontWeight: '500',
            fontFamily: Platform.OS === 'ios' ? 'Menlo' : 'monospace',
          },
        ]}
        selectable
      >
        {v ?? '—'}
      </Text>
    </View>
  );
}

export default function ReceiptsScreen() {
  return (
    <Gate mode={GateMode.Receipts}>
      <Receipts />
    </Gate>
  );
}

const styles = StyleSheet.create({
  // .ticket: 4px stripe on the left in the status color
  ticket: { gap: 4, paddingVertical: 14, paddingHorizontal: 16, overflow: 'hidden' },
  stripe: { position: 'absolute', left: 0, top: 0, bottom: 0, width: 4 },
  top: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 8,
  },
  time: {
    fontSize: 22,
    fontWeight: '800',
    letterSpacing: -0.5,
    color: colors.title,
    fontVariant: ['tabular-nums'],
  },
  itemTitle: {
    fontSize: 10.5,
    fontWeight: '800',
    textTransform: 'uppercase',
    letterSpacing: 0.4,
    color: colors.muted,
    marginBottom: 4,
  },
  row: { flexDirection: 'row', justifyContent: 'space-between', gap: 10, paddingVertical: 4 },
  r: { fontSize: 12.5, color: colors.muted },
  v: { flex: 1, fontSize: 12.5, color: colors.text, fontWeight: '600', textAlign: 'right' },
});
