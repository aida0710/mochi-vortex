/** id を一覧に足す、または一覧から外す */
export function toggled<T>(ids: T[], id: T, include: boolean): T[] {
  return include ? [...ids, id] : ids.filter((existing) => existing !== id);
}
