/* Styles of the face registration by the people manager. */
import { StyleSheet } from 'react-native';
import { colors, shared, shadows } from '@/components/base';

export const styles = StyleSheet.create({
  chip: shared.chip,
  chipOn: shared.chipOn,
  chipText: shared.chipText,
  // .fc-cel / .fc-thumb / .fc-dot of the old face registration
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    backgroundColor: colors.card,
    borderRadius: 16,
    borderWidth: 1,
    borderColor: colors.border,
    padding: 10,
    ...shadows.card,
  },
  thumb: {
    width: 48,
    height: 48,
    borderRadius: 14,
    backgroundColor: colors.panel2,
    overflow: 'hidden',
  },
  dot: { width: 12, height: 12, borderRadius: 6, borderWidth: 2, borderColor: colors.card },
  photo: { width: '100%', height: 260, borderRadius: 24, backgroundColor: colors.dark },
  camTop: {
    position: 'absolute',
    top: 0,
    left: 0,
    right: 0,
    padding: 16,
    gap: 4,
    backgroundColor: 'rgba(15,23,42,0.55)',
  },
  camBottom: { position: 'absolute', left: 0, right: 0, bottom: 0, padding: 16, gap: 8 },
});
