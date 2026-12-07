/* Pending tab: requests waiting for delivery (works offline with the bundle + queue) */
import { useCallback, useState } from 'react';
import { StyleSheet, Text } from 'react-native';
import * as warehouseService from '@/services/ppe/warehouseService';
import type { Completion, MovementSummary, Warehouse, WarehouseContext } from '@/types/warehouse';
import { Confirmation } from '@/components/ppe/Confirmation';
import { ChipGroup } from '@/components/ChipGroup';
import { Notice, Button, Card, colors, shared, NoticeType } from '@/components/base';
import { errorMessage } from '@/utils/errors';
import { useDeferredLoad } from '@/hooks/useDeferredLoad';

/** warehouse used when the request has none and the support data has none either */
const FALLBACK_WAREHOUSE = '1';

export function PendingList({
  context,
  onCompleted,
}: {
  context: WarehouseContext;
  onCompleted: (completion: Completion) => void;
}) {
  const [list, setList] = useState<MovementSummary[]>([]);
  const [offline, setOffline] = useState(false);
  const [message, setMessage] = useState('');
  const [warehouses, setWarehouses] = useState<Warehouse[]>([]);
  const [target, setTarget] = useState<{ movement: MovementSummary; warehouse: string } | null>(
    null,
  );

  const load = useCallback(() => {
    warehouseService
      .pending(context)
      .then((result) => {
        setList(result.data);
        setOffline(result.offline);
      })
      .catch((error: Error) => setMessage(error.message));
    warehouseService
      .support(context)
      .then((result) =>
        setWarehouses(result.data.warehouses.filter((item) => item.active !== false)),
      )
      .catch(() => {});
  }, [context]);
  useDeferredLoad(load);

  const warehouseOptions = warehouses.map((item) => ({
    value: item.code,
    label: <>Entregar de {item.description}</>,
  }));

  return (
    <>
      {offline ? (
        <Notice type={NoticeType.Info} text="Sem internet: lista guardada no aparelho." />
      ) : null}
      <Notice text={message} />
      {list.map((movement) => (
        <Card key={String(movement.id)} style={styles.card}>
          <Text style={styles.title}>
            {movement.name} <Text style={shared.sub}>{movement.code}</Text>
          </Text>
          <Text style={shared.sub}>{movement.items}</Text>
          {warehouses.length > 1 ? (
            <ChipGroup
              options={warehouseOptions}
              value={null}
              onChange={(warehouse) => setTarget({ movement, warehouse })}
            />
          ) : (
            <Button
              title="Entregar"
              onPress={() =>
                setTarget({
                  movement,
                  warehouse: movement.warehouse || warehouses[0]?.code || FALLBACK_WAREHOUSE,
                })
              }
            />
          )}
        </Card>
      ))}
      {!list.length ? <Text style={shared.empty}>Nenhuma requisição pendente.</Text> : null}
      <Confirmation
        open={!!target}
        access={context.access}
        name={target?.movement.name ?? ''}
        title="Confirmar a entrega"
        onClose={async (body) => {
          const chosen = target;
          setTarget(null);
          if (!body || !chosen) return;
          try {
            onCompleted(
              await warehouseService.complete(
                context,
                { id: String(chosen.movement.id) },
                { ...body, warehouse: chosen.warehouse },
              ),
            );
            load();
          } catch (error) {
            setMessage(errorMessage(error));
          }
        }}
      />
    </>
  );
}

const styles = StyleSheet.create({
  card: { gap: 6 },
  title: { fontSize: 15, fontWeight: '700', color: colors.text },
});
