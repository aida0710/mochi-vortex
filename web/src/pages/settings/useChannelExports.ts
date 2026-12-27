import { useCallback, useEffect, useState } from 'react';
import { ApiError, deleteChannelExport, fetchChannelExports, requestChannelExport } from '../../api/client';
import type { ChannelExport, ChannelExportRequest, ChannelExports } from '../../api/types';

// 実行中のエクスポートの進み具合を取得し直す間隔
const PROGRESS_INTERVAL_MS = 3000;

export function isUnfinished(channelExport: ChannelExport): boolean {
  return channelExport.status === 'QUEUED' || channelExport.status === 'RUNNING';
}

function reasonOf(failure: unknown): string {
  return failure instanceof ApiError ? failure.message : String(failure);
}

/** サーバーのエクスポートの一覧と、その操作。完了していないエクスポートがある間は、進み具合を取得し続ける */
export function useChannelExports(guildId: string) {
  const [exports, setExports] = useState<ChannelExports | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  useEffect(() => {
    setExports(null);
    setLoadError(null);
    fetchChannelExports(guildId)
      .then(setExports)
      .catch((failure: unknown) => setLoadError(reasonOf(failure)));
  }, [guildId]);

  const hasUnfinished = exports?.exports.some(isUnfinished) ?? false;
  useEffect(() => {
    if (!hasUnfinished) return;
    const timer = setInterval(() => {
      // 一時的に取得できなくても、次の回でやり直すので、表示は変えない
      fetchChannelExports(guildId).then(setExports, () => {});
    }, PROGRESS_INTERVAL_MS);
    return () => clearInterval(timer);
  }, [guildId, hasUnfinished]);

  const apply = useCallback((action: Promise<ChannelExports>) => {
    setActionError(null);
    return action.then(setExports, (failure: unknown) => setActionError(reasonOf(failure)));
  }, []);

  return {
    exports,
    loadError,
    /** 直前の開始・削除が断られた理由。断られていなければ null */
    actionError,
    start: (exportRequest: ChannelExportRequest) => apply(requestChannelExport(guildId, exportRequest)),
    remove: (exportId: string) => apply(deleteChannelExport(guildId, exportId)),
  };
}
