/**
 * Ingredient scaling. Quantities are multiplied by (target / base servings) and displayed as
 * friendly kitchen fractions (½, ⅓, ¼ ...) where that is close enough.
 */
const FRACTIONS: [number, string][] = [
  [1 / 8, '⅛'], [1 / 4, '¼'], [1 / 3, '⅓'], [3 / 8, '⅜'], [1 / 2, '½'], [5 / 8, '⅝'], [2 / 3, '⅔'], [3 / 4, '¾'], [7 / 8, '⅞'],
];

export function scaleQuantity(quantity: number | null | undefined, baseServings: number, targetServings: number): number | null {
  if (quantity === null || quantity === undefined || !Number.isFinite(quantity)) return null;
  if (baseServings <= 0 || targetServings <= 0) return quantity;
  return (quantity * targetServings) / baseServings;
}

export function formatQuantity(value: number | null): string {
  if (value === null) return '';
  if (value >= 20) return String(Math.round(value));
  const whole = Math.floor(value);
  const frac = value - whole;
  if (frac < 0.04) return String(whole);
  if (frac > 0.96) return String(whole + 1);
  for (const [f, glyph] of FRACTIONS) {
    if (Math.abs(frac - f) < 0.04) return whole > 0 ? `${whole}${glyph}` : glyph;
  }
  return String(Math.round(value * 100) / 100);
}
