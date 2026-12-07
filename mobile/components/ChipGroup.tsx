/* Options as chips (theme .chip / .chip.on): one tap chooses an option. Same look everywhere it is used. */
import type { ReactNode } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { shared } from '@/components/base';

export interface ChipOption<T> {
  value: T;
  label: ReactNode;
}

interface Props<T> {
  options: readonly ChipOption<T>[];
  /** selected value (null = none highlighted, e.g. chips that act as buttons) */
  value: T | null;
  onChange: (value: T) => void;
}

export function ChipGroup<T extends string | number>({ options, value, onChange }: Props<T>) {
  return (
    <View style={styles.chips}>
      {options.map((option) => {
        const selected = option.value === value;
        return (
          <Pressable
            key={String(option.value)}
            onPress={() => onChange(option.value)}
            style={[styles.chip, selected && styles.chipOn]}
          >
            <Text style={[styles.chipText, selected && styles.chipTextOn]}>{option.label}</Text>
          </Pressable>
        );
      })}
    </View>
  );
}

const styles = StyleSheet.create({
  chips: shared.chips,
  chip: shared.chip,
  chipOn: shared.chipOn,
  chipText: shared.chipText,
  chipTextOn: shared.chipTextOn,
});
