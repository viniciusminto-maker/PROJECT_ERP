import { Text, View } from 'react-native';
import { styles } from './styles';

export function InfoRow({ r, v }: { r: string; v: string }) {
  return (
    <View style={styles.row}>
      <Text style={styles.rowR}>{r}</Text>
      <Text style={styles.rowV}>{v}</Text>
    </View>
  );
}

export function DetailLine({ a, b, empty }: { a: string; b?: string; empty?: boolean }) {
  return (
    <View style={styles.line}>
      <Text style={[styles.lineA, empty && { color: '#6f7d95' }]}>{a}</Text>
      {b !== undefined ? <Text style={styles.lineB}>{b}</Text> : null}
    </View>
  );
}
