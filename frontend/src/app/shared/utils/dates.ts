/** Today, `offset` days later (-1 = yesterday), as "yyyy-MM-dd". */
export function dayFromToday(offset: number): string {
  const d = new Date();
  d.setDate(d.getDate() + offset);
  return d.toISOString().slice(0, 10);
}
