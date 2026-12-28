const BYTES_PER_UNIT = 1024;
const UNITS = ['B', 'KB', 'MB', 'GB'];

/** @returns 「12.3 MB」のような、読みやすい大きさ */
export function formatBytes(bytes: number): string {
  let value = bytes;
  let unit = 0;
  while (value >= BYTES_PER_UNIT && unit < UNITS.length - 1) {
    value /= BYTES_PER_UNIT;
    unit++;
  }
  // 小数を出すのは、桁が少なくて差が分かりにくい値だけ
  return `${unit === 0 || value >= 100 ? Math.round(value) : value.toFixed(1)} ${UNITS[unit]}`;
}
