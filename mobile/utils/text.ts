/* Text helpers shared by every screen. */

export interface InitialsOptions {
  /** letters taken from a single-word name (default 2: "Ana" -> "AN") */
  singleWordLetters?: number;
  /** upper-case the result (default true) */
  upperCase?: boolean;
}

/**
 * Avatar initials: first letter of the first two words, or the first letters of a single word; "?" when empty.
 * The HR thumbnail keeps its historical look with `{ singleWordLetters: 1, upperCase: false }`.
 */
export function initials(name: string, options: InitialsOptions = {}): string {
  const { singleWordLetters = 2, upperCase = true } = options;
  const words = String(name || '?')
    .trim()
    .split(/\s+/);
  const first = words[0] || '?';
  const letters =
    words.length > 1
      ? (first[0] ?? '') + (words[1]?.[0] ?? '')
      : first.substring(0, singleWordLetters);
  return upperCase ? letters.toUpperCase() : letters;
}
