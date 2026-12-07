/* Delivery / return / disposal tab (works offline: bundle + queue) */
import { StyleSheet, Text, TextInput, View } from 'react-native';
import {
  MovementType,
  WarehouseAccessType,
  type Completion,
  type WarehouseContext,
} from '@/types/warehouse';
import { Confirmation } from '@/components/ppe/Confirmation';
import { PersonPicker } from '@/components/ppe/PersonPicker';
import { Notice, Button, Card, colors, shared, ButtonType } from '@/components/base';
import { ChipGroup } from '@/components/ChipGroup';
import { Quantity } from '@/components/warehouse/Quantity';
import { styles as warehouseStyles } from '@/components/warehouse/styles';
import { useWarehouseMovement } from '@/hooks/useWarehouseMovement';

/** most rows rendered at once */
const ROWS_LIMIT = 80;

/** one text per movement type: [delivery, return, disposal] */
const byType = (type: MovementType, delivery: string, returned: string, disposal: string) =>
  type === MovementType.Delivery ? delivery : type === MovementType.Return ? returned : disposal;

export function Movement({
  context,
  type,
  onCompleted,
}: {
  context: WarehouseContext;
  type: MovementType;
  onCompleted: (completion: Completion) => void;
}) {
  const {
    person,
    setPerson,
    warehouse,
    setWarehouse,
    reason,
    setReason,
    rows,
    setRows,
    quantities,
    setQuantities,
    search,
    setSearch,
    message,
    confirm,
    setConfirm,
    busy,
    visible,
    validate,
    saveOnly,
    onConfirmClose,
    actives,
    reasons,
    fromEmployee,
    setFromEmployee,
  } = useWarehouseMovement(context, type, onCompleted);
  const isManagerDisposal =
    context.access.type === WarehouseAccessType.Manager &&
    type === MovementType.Disposal &&
    !fromEmployee;

  return (
    <>
      {type === MovementType.Disposal ? (
        <ChipGroup
          options={[
            { value: 'stock', label: 'Do estoque' },
            { value: 'employee', label: 'O item está com o colaborador' },
          ]}
          value={fromEmployee ? 'employee' : 'stock'}
          onChange={(value) => setFromEmployee(value === 'employee')}
        />
      ) : null}
      {!person ? (
        <PersonPicker
          context={context}
          title={byType(
            type,
            'Para quem é a entrega?',
            'Quem está devolvendo?',
            fromEmployee ? 'Quem está com o item?' : 'Responsável pelo descarte',
          )}
          onChoose={setPerson}
        />
      ) : (
        <Card style={styles.personCard}>
          <Text style={styles.personName}>{person.name}</Text>
          {isManagerDisposal ? null : (
            <Button
              title="Trocar"
              type={ButtonType.Outline}
              onPress={() => {
                setPerson(null);
                setRows([]);
                setQuantities({});
              }}
              style={styles.changeButton}
            />
          )}
        </Card>
      )}
      {actives.length > 1 ? (
        <>
          <Text style={shared.label}>
            {type === MovementType.Delivery ? 'De qual estoque sai?' : 'Almoxarifado'}
          </Text>
          <ChipGroup
            options={actives.map((item) => ({ value: item.code, label: item.description }))}
            value={warehouse}
            onChange={setWarehouse}
          />
        </>
      ) : null}
      {reasons.length ? (
        <>
          <Text style={shared.label}>Motivo</Text>
          <ChipGroup
            options={reasons.map((item) => ({
              value: item.id,
              label:
                item.description +
                (type === MovementType.Return && item.returnsToStock === false
                  ? ' (não volta ao estoque)'
                  : ''),
            }))}
            value={reason}
            onChange={setReason}
          />
        </>
      ) : null}
      {rows.length ? (
        <>
          <TextInput
            style={shared.field}
            placeholder="Procurar item"
            value={search}
            onChangeText={setSearch}
          />
          {type === MovementType.Return ? (
            <Button
              title="Devolver tudo"
              type={ButtonType.Outline}
              onPress={() =>
                setQuantities(Object.fromEntries(rows.map((row) => [row.id, row.max])))
              }
            />
          ) : null}
          {visible.slice(0, ROWS_LIMIT).map((row) => (
            <View key={row.id} style={warehouseStyles.item}>
              <View style={styles.grow}>
                <Text style={styles.description}>{row.description}</Text>
                {row.info ? <Text style={shared.sub}>{row.info}</Text> : null}
              </View>
              <Quantity
                v={quantities[row.id] ?? 0}
                max={row.max}
                onChange={(quantity) => setQuantities({ ...quantities, [row.id]: quantity })}
              />
            </View>
          ))}
        </>
      ) : person || type === MovementType.Disposal ? (
        <Text style={shared.empty}>
          {type === MovementType.Return
            ? 'Nada com esta pessoa.'
            : type === MovementType.Disposal && !warehouse
              ? 'Escolha o almoxarifado.'
              : 'Carregando…'}
        </Text>
      ) : null}
      <Notice text={message} />
      {person ? (
        <>
          <Button
            title={byType(type, 'Entregar agora', 'Confirmar devolução', 'Confirmar descarte')}
            onPress={() => validate() && setConfirm(true)}
            busy={busy}
          />
          {type === MovementType.Delivery ? (
            <Button
              title="Só salvar a requisição"
              type={ButtonType.Outline}
              onPress={saveOnly}
              busy={busy}
            />
          ) : null}
        </>
      ) : null}
      <Confirmation
        open={confirm}
        access={context.access}
        name={person?.name ?? ''}
        title={byType(type, 'Confirmar a entrega', 'Confirmar a devolução', 'Confirmar o descarte')}
        photoTitle={byType(
          type,
          'Foto de quem recebe',
          'Foto de quem devolve',
          'Foto do responsável',
        )}
        onClose={onConfirmClose}
      />
    </>
  );
}

const styles = StyleSheet.create({
  personCard: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  personName: { flex: 1, fontSize: 16, fontWeight: '800', color: colors.text },
  changeButton: { minHeight: 38 },
  grow: { flex: 1 },
  description: { fontSize: 15, fontWeight: '600', color: colors.text },
});
