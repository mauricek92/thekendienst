/**
 * Parse a money amount entered with comma or dot as decimal separator.
 * Rounds to 2 decimal places. Returns NaN for invalid input.
 */
export function parseMoney(value) {
  if (value === null || value === undefined || String(value).trim() === '') return NaN
  const normalized = String(value).trim().replace(',', '.')
  const n = Number(normalized)
  if (!Number.isFinite(n)) return NaN
  return Math.round(n * 100) / 100
}

/** Format an amount with exactly 2 decimal places. */
export function formatMoney(value) {
  return Number(value).toFixed(2)
}
