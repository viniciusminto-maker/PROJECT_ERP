/*
 * Countdown shared by the HR message and the punch confirmation: ticks once a second, animates the fraction left
 * (1 -> 0, linear, one second per tick) and calls onEnd once when it reaches zero.
 */
import { useEffect, useRef, useState } from 'react';
import { Animated, Easing } from 'react-native';
import { SECOND_MS } from '@/constants/time';
import { countdownStep } from '@/utils/countdown';

/**
 * `seconds`: length; `running`: false keeps it stopped; `restartKey`: a new value starts it again from `seconds`.
 * Returns the whole seconds left and the animated fraction left.
 */
export function useCountdown(
  seconds: number,
  onEnd: () => void,
  running = true,
  restartKey: unknown = null,
) {
  const [remaining, setRemaining] = useState(seconds);
  const fraction = useState(() => new Animated.Value(1))[0];
  const end = useRef(onEnd);
  useEffect(() => {
    end.current = onEnd;
  });
  useEffect(() => {
    if (!running) return;
    let left = seconds;
    fraction.setValue(1);
    const reset = setTimeout(() => setRemaining(left), 0);
    const ticker = setInterval(() => {
      const step = countdownStep(left, seconds);
      left = step.remaining;
      setRemaining(step.remaining);
      Animated.timing(fraction, {
        toValue: step.fraction,
        duration: SECOND_MS,
        easing: Easing.linear,
        useNativeDriver: false,
      }).start();
      if (step.done) {
        clearInterval(ticker);
        end.current();
      }
    }, SECOND_MS);
    return () => {
      clearTimeout(reset);
      clearInterval(ticker);
    };
  }, [seconds, running, restartKey, fraction]);
  return { remaining, fraction };
}
