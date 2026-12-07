import { Pressable, Text, View } from 'react-native';
import { styles } from '@/components/warehouse/styles';

/** − quantity + (from 0 to max) */
export function Quantity({
  v,
  max,
  onChange,
}: {
  v: number;
  max: number;
  onChange: (n: number) => void;
}) {
  return (
    <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
      <Pressable onPress={() => onChange(Math.max(0, v - 1))} style={styles.qtyButton}>
        <Text style={styles.qtyButtonText}>−</Text>
      </Pressable>
      <Text
        style={{
          minWidth: 28,
          textAlign: 'center',
          fontSize: 17,
          fontWeight: '800',
          color: '#fff',
          fontVariant: ['tabular-nums'],
        }}
      >
        {v}
      </Text>
      <Pressable onPress={() => onChange(Math.min(max, v + 1))} style={styles.qtyButton}>
        <Text style={styles.qtyButtonText}>+</Text>
      </Pressable>
    </View>
  );
}
