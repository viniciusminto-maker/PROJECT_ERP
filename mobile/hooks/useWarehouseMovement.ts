/*
 * State of the delivery / return / disposal tab: person, warehouse, reason, possible items, quantities, validation
 * and sending (directly or queued by warehouseService).
 */
import { useEffect, useState } from 'react';
import { isoDayFromNow } from '@/utils/dates';
import { errorMessage } from '@/utils/errors';
import * as warehouseService from '@/services/ppe/warehouseService';
import {
  MovementType,
  ReasonType,
  WarehouseAccessType,
  type CompleteBody,
  type Completion,
  type MovementBody,
  type PpePerson,
  type SupportData,
  type WarehouseContext,
} from '@/types/warehouse';
import { initialQuantities, movementItems, visibleRows, type CountRow } from '@/utils/warehouse';

/** delivery pre-fills the items whose exchange is due within this many days */
const EXCHANGE_SOON_DAYS = 7;
/** most units of one item in a delivery / disposal */
const MAX_DELIVERY_QUANTITY = 50;
const MAX_DISPOSAL_QUANTITY = 999;

const reasonTypeOf = (type: MovementType): number | null =>
  type === MovementType.Return
    ? ReasonType.Return
    : type === MovementType.Disposal
      ? ReasonType.Disposal
      : null;

export function useWarehouseMovement(
  context: WarehouseContext,
  type: MovementType,
  onCompleted: (completion: Completion) => void,
) {
  const access = context.access;
  const [person, setPerson] = useState<PpePerson | null>(
    access.type === WarehouseAccessType.Manager && type === MovementType.Disposal
      ? { pk: Number(access.pk), name: access.name }
      : null,
  );
  const [support, setSupport] = useState<SupportData | null>(null);
  const [warehouse, setWarehouse] = useState('');
  const [reason, setReason] = useState<number | null>(null);
  const [rows, setRows] = useState<CountRow[]>([]);
  const [quantities, setQuantities] = useState<Record<number, number>>({});
  const [search, setSearch] = useState('');
  const [message, setMessage] = useState('');
  const [confirm, setConfirm] = useState(false);
  const [busy, setBusy] = useState(false);
  // disposal of an item that is with the employee: the list is what the person holds, the stock does not change
  const [fromEmployee, setFromEmployeeState] = useState(false);
  const reasonType = reasonTypeOf(type);
  const managerOnly =
    access.type === WarehouseAccessType.Manager
      ? { pk: Number(access.pk), name: access.name }
      : null;

  /** switches between a disposal from the stock and one of an item with the employee (who has to be chosen) */
  function setFromEmployee(value: boolean) {
    setFromEmployeeState(value);
    setRows([]);
    setQuantities({});
    setPerson(value ? null : type === MovementType.Disposal ? managerOnly : null);
  }

  useEffect(() => {
    warehouseService
      .support(context)
      .then((result) => {
        setSupport(result.data);
        const actives = result.data.warehouses.filter((item) => item.active !== false);
        if (actives.length === 1 && actives[0]) setWarehouse(actives[0].code);
        const reasons = result.data.reasons.filter(
          (item) => item.type === reasonType && item.active !== false,
        );
        if (reasons.length)
          setReason(
            (type === MovementType.Disposal ? (reasons[1] ?? reasons[0]) : reasons[0])?.id ?? null,
          );
      })
      .catch((error: Error) => setMessage(error.message));
  }, [context, type, reasonType]);

  // possible items: delivery = materials (role profile pre-filled); return = what the person holds; disposal = stock
  useEffect(() => {
    let alive = true;
    (async () => {
      try {
        if (type === MovementType.Disposal && !fromEmployee) {
          if (!warehouse) return;
          const inventory = (await warehouseService.inventory(context, warehouse)).data;
          if (alive)
            setRows(
              inventory.items
                .filter((item) => item.quantity > 0)
                .map((item) => ({
                  id: item.id,
                  description: item.description,
                  max: MAX_DISPOSAL_QUANTITY,
                  info: `estoque ${item.quantity}`,
                })),
            );
          return;
        }
        if (!person) return;
        const record = (await warehouseService.employee(context, person.pk)).data;
        if (type === MovementType.Return || type === MovementType.Disposal) {
          if (alive)
            setRows(
              record.holdings.map((holding) => ({
                id: holding.materialId,
                description: holding.description ?? String(holding.materialId),
                max: holding.balance,
                info: `com ele: ${holding.balance}`,
              })),
            );
          return;
        }
        const materials = (await warehouseService.materials(context)).data.filter(
          (material) => material.active !== false,
        );
        const initial = initialQuantities(
          record.profiles,
          record.holdings,
          isoDayFromNow(EXCHANGE_SOON_DAYS),
        );
        if (!alive) return;
        setQuantities(initial);
        const fromProfile = new Set(record.profiles.map((profile) => profile.materialId));
        setRows(
          materials
            .sort((a, b) => Number(fromProfile.has(b.id)) - Number(fromProfile.has(a.id)))
            .map((material) => ({
              id: material.id,
              description: material.description,
              max: MAX_DELIVERY_QUANTITY,
              info: `${fromProfile.has(material.id) ? 'do cargo · ' : ''}${material.ca ? 'CA ' + material.ca : ''}`,
            })),
        );
      } catch (error) {
        if (alive) setMessage(errorMessage(error));
      }
    })();
    return () => {
      alive = false;
    };
  }, [context, type, person, warehouse, fromEmployee]);

  const items = movementItems(quantities, reason, reasonType);
  const body = (): MovementBody | null =>
    person && warehouse && items.length
      ? {
          type,
          personId: person.pk,
          warehouse,
          items,
          ...(type === MovementType.Disposal ? { fromEmployee } : {}),
        }
      : null;
  const visible = visibleRows(rows, search, quantities);

  function validate(): MovementBody | null {
    setMessage('');
    if (!person)
      return (
        setMessage(
          type === MovementType.Disposal && !fromEmployee
            ? 'Escolha o responsável.'
            : 'Escolha o colaborador.',
        ),
        null
      );
    if (!warehouse)
      return (
        setMessage(
          type === MovementType.Delivery ? 'De qual estoque sai?' : 'Escolha o almoxarifado.',
        ),
        null
      );
    if (reasonType && !reason) return (setMessage('Escolha o motivo.'), null);
    const movement = body();
    if (!movement) setMessage('Informe a quantidade de pelo menos um item.');
    return movement;
  }

  async function saveOnly() {
    const movement = validate();
    if (!movement || !person) return;
    setBusy(true);
    try {
      const result = await warehouseService.createRequest(context, movement, person.name);
      onCompleted({
        offline: result.offline,
        message: result.offline
          ? 'Requisição guardada no aparelho.'
          : 'Requisição salva: entregue em Pendentes.',
      });
      setQuantities({});
    } catch (error) {
      setMessage(errorMessage(error));
    } finally {
      setBusy(false);
    }
  }

  /** the confirmation (face/photo) closed: completes the movement */
  async function onConfirmClose(completeBody: CompleteBody | null) {
    setConfirm(false);
    const movement = body();
    if (!completeBody || !movement || !person) return;
    setBusy(true);
    try {
      onCompleted(
        await warehouseService.complete(
          context,
          { create: { body: movement, name: person.name } },
          completeBody,
        ),
      );
      setQuantities({});
      if (type !== MovementType.Disposal) setPerson(null);
    } catch (error) {
      setMessage(errorMessage(error));
    } finally {
      setBusy(false);
    }
  }

  const actives = (support?.warehouses ?? []).filter((item) => item.active !== false);
  const reasons = (support?.reasons ?? []).filter(
    (item) => item.type === reasonType && item.active !== false,
  );

  return {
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
  };
}
