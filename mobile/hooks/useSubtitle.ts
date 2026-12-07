/* Header subtitle of the screen (the employee name, like 2.x). */
import { useEffect } from 'react';
import { useNavigation } from 'expo-router';

export function useSubtitle(sub: string | undefined): void {
  const nav = useNavigation();
  useEffect(() => {
    if (sub) nav.setOptions({ sub } as object);
  }, [nav, sub]);
}
