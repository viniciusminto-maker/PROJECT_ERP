/*
 * Beep and vibration of app 2.x:
 *   punch registered — two rising tones (880 Hz → 1320 Hz) + vibration [60, 40, 60]
 *   cancelled        — falling low tone (392 Hz → 262 Hz, triangle wave) + 250 ms vibration
 *   QR read          — 60 ms vibration
 * The sounds are the same old WebAudio oscillators recorded as WAV (assets/sound).
 */
import { Vibration } from 'react-native';
import { createAudioPlayer, type AudioPlayer } from 'expo-audio';

const FILES = {
  beep: require('../assets/sound/beep.wav') as number,
  cancel: require('../assets/sound/beep-cancel.wav') as number,
};
const players: Partial<Record<keyof typeof FILES, AudioPlayer>> = {};

function play(name: keyof typeof FILES): void {
  try {
    let player = players[name];
    if (!player) player = players[name] = createAudioPlayer(FILES[name]);
    player.seekTo(0).catch(() => {});
    player.play();
  } catch {
    /* no sound: goes on with the vibration only */
  }
}

export function beep(): void {
  Vibration.vibrate([0, 60, 40, 60]);
  play('beep');
}

export function beepCancel(): void {
  play('cancel');
  Vibration.vibrate(250);
}

export function vibrateShort(): void {
  Vibration.vibrate(60);
}

/** prepares the players when the app opens (the 1st beep plays without delay) */
export function prepareSound(): void {
  try {
    for (const key of Object.keys(FILES) as (keyof typeof FILES)[])
      if (!players[key]) players[key] = createAudioPlayer(FILES[key]);
  } catch {
    /* ignora */
  }
}
