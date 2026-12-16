/** id を一覧に足す、または一覧から外す */
export function toggled(ids: string[], id: string, include: boolean): string[] {
  return include ? [...ids, id] : ids.filter((existing) => existing !== id);
}
