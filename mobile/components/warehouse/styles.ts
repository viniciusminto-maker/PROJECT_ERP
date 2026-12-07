import { StyleSheet } from 'react-native';
import { colors, shared } from '@/components/base';

/** styles of the warehouse tabs (theme chips + item row and quantity buttons) */
export const styles = StyleSheet.create({
  chips: shared.chips,
  chip: shared.chip,
  chipOn: shared.chipOn,
  chipText: shared.chipText,
  // .ep-item / .ep-qtd of the old app
  item: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    backgroundColor: colors.card,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: colors.border,
    paddingVertical: 10,
    paddingHorizontal: 12,
  },
  qtyButton: {
    width: 38,
    height: 38,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: colors.border2,
    backgroundColor: colors.panel,
    alignItems: 'center',
    justifyContent: 'center',
  },
  qtyButtonText: { fontSize: 20, color: colors.title, fontWeight: '700' },
});
